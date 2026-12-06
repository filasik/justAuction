package me.skerik.justauction;

import io.papermc.paper.plugin.lifecycle.event.types.LifecycleEvents;
import java.sql.SQLException;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.logging.Level;
import me.skerik.justauction.command.JaCommand;
import me.skerik.justauction.config.ConfigUpdater;
import me.skerik.justauction.config.Messages;
import me.skerik.justauction.config.Settings;
import me.skerik.justauction.economy.EconomySelector;
import me.skerik.justauction.gui.MenuListener;
import me.skerik.justauction.gui.MenuManager;
import me.skerik.justauction.notify.OfflineNotices;
import me.skerik.justauction.notify.Settlements;
import me.skerik.justauction.papi.PapiExpansion;
import me.skerik.justauction.service.AuctionService;
import me.skerik.justauction.service.ClaimService;
import me.skerik.justauction.service.RecoveryLog;
import me.skerik.justauction.storage.Database;
import me.skerik.justauction.storage.Migrations;
import me.skerik.justauction.storage.SqlListingStore;
import me.skerik.justauction.util.Banner;
import me.skerik.justauction.util.Stats;
import me.skerik.justauction.util.UpdateChecker;
import org.bukkit.Bukkit;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.bukkit.event.player.PlayerJoinEvent;
import org.bukkit.plugin.java.JavaPlugin;
import org.jspecify.annotations.Nullable;

public final class JustAuctionPlugin extends JavaPlugin implements Listener {

    private volatile Settings settings;
    private volatile Messages messages;
    private volatile @Nullable Context context;
    private @Nullable Database database;
    private @Nullable UpdateChecker updater;
    private Scheduler scheduler;
    private final java.util.List<Runnable> timers = new java.util.concurrent.CopyOnWriteArrayList<>();
    private volatile boolean shuttingDown;
    private long enableStarted;
    private int schemaVersion;

    @Override
    public void onEnable() {
        enableStarted = System.nanoTime();
        saveDefaultConfig();
        if (ConfigUpdater.update(this) > 0) reloadConfig();
        settings = Settings.load(getConfig(), getLogger());
        messages = Messages.load(this, settings.locale());
        scheduler = new PaperScheduler(this);

        List<String> aliases = settings.aliases().stream().map(String::strip).filter(a -> !a.isEmpty()).toList();
        getLifecycleManager().registerEventHandler(LifecycleEvents.COMMANDS, event ->
                event.registrar().register(new JaCommand(this).build(), "Open the auction house", aliases));
        Bukkit.getPluginManager().registerEvents(new MenuListener(this), this);
        Bukkit.getPluginManager().registerEvents(this, this);

        // Startup order: DB open + migrations off the main thread, then (on the main thread, after every
        // plugin finished enabling) look up the economy and build the services.
        scheduler.runAsync(this::openDatabase);
    }

    private void openDatabase() {
        try {
            Database db = new Database(settings.dbConfig(getDataFolder().toPath()));
            int version = Migrations.migrate(db);
            database = db;
            schemaVersion = version;
            scheduler.runGlobal(this::finishStartup);
        } catch (SQLException | RuntimeException e) {
            String hint = String.valueOf(e.getMessage()).contains("Self signed")
                    ? " Hint: set storage.mariadb.ssl-mode to \"trust\" in config.yml (MySQL with a self-signed certificate)."
                    : "";
            getLogger().log(Level.SEVERE, "Cannot open the database: " + e.getMessage()
                    + ". Check storage settings in config.yml." + hint + " JustAuction is disabling itself.", e);
            scheduler.runGlobal(() -> Bukkit.getPluginManager().disablePlugin(this));
        }
    }

    /** Runs on the first tick: every economy plugin has enabled by now. */
    private void finishStartup() {
        if (shuttingDown) return;
        var selected = EconomySelector.select(settings.economyBackend(), getName(), getLogger());
        if (selected == null) {
            getLogger().severe("No Vault economy provider found. Install an economy plugin (EssentialsX, CMI, ...) "
                    + "together with Vault or VaultUnlocked. JustAuction is disabling itself.");
            Bukkit.getPluginManager().disablePlugin(this);
            return;
        }
        var economy = selected.bridge();
        var store = new SqlListingStore(database);
        var recovery = new RecoveryLog.File(getDataFolder().toPath().resolve("recovery"));
        var service = new AuctionService(store, economy, scheduler, recovery, getLogger(), System::currentTimeMillis,
                JaCommand::nameOf, () -> settings.service());
        service.hooks(new BukkitHooks());
        var menus = new MenuManager(scheduler);
        var claims = new ClaimService(store, scheduler, getLogger());
        context = new Context(this, scheduler, service, economy, claims, menus, settings, messages);

        service.recoverStuck(0).whenComplete((actions, t) -> {
            if (t != null) getLogger().log(Level.SEVERE, "Startup recovery failed", t);
            else if (!actions.isEmpty()) getLogger().warning("Startup recovery handled " + actions.size() + " stuck purchase(s): " + actions);
        });
        startTimers(service, store, menus);
        if (settings.updateCheck()) {
            updater = new UpdateChecker(getPluginMeta().getVersion(), getLogger());
            scheduler.runAsync(updater::check);
            timers.add(scheduler.runAsyncTimer(updater::check, 12L * 60 * 60 * 20, 12L * 60 * 60 * 20));
        }
        String economyName = selected.providerName();
        boolean stats = Stats.start(this, settings, economyName);
        if (!stats) getLogger().fine("bStats not started (disabled in config.yml or no bStats id in this build)");
        if (Bukkit.getPluginManager().isPluginEnabled("PlaceholderAPI")) {
            if (new PapiExpansion(this).register()) getLogger().info("PlaceholderAPI expansion registered (%justauction_...%)");
        }
        store.browse(null, null, me.skerik.justauction.model.Sort.NEWEST, System.currentTimeMillis(), 0, 1)
                .whenComplete((page, t) -> Banner.print(getComponentLogger(), new Banner.Info(
                        getPluginMeta().getVersion(), Bukkit.getMinecraftVersion(), selected.api(), economyName,
                        settings.storageType().equals("sqlite") ? "SQLite" : "MariaDB", schemaVersion, settings.locale(),
                        t == null ? page.total() : -1, (System.nanoTime() - enableStarted) / 1_000_000, settings.updateCheck())));
    }

    private void startTimers(AuctionService service, SqlListingStore store, MenuManager menus) {
        // Expire due listings, tell online owners
        timers.add(scheduler.runAsyncTimer(() -> store.expireDue(System.currentTimeMillis(), 200).whenComplete((list, t) -> {
            if (t != null) {
                getLogger().log(Level.WARNING, "Expiry sweep failed", t);
                return;
            }
            Map<UUID, Integer> perOwner = new HashMap<>();
            for (var e : list) perOwner.merge(e.owner(), 1, Integer::sum);
            perOwner.forEach((owner, count) -> {
                Player p = Bukkit.getPlayer(owner);
                if (p != null) {
                    scheduler.runForEntity(p, () -> p.sendMessage(messages.get("expired.notice",
                            Messages.text("count", Integer.toString(count)))), null);
                }
            });
        }), 100, 600));
        // Ended auctions with a winner: pay the seller, deliver the item, tell everybody
        timers.add(scheduler.runAsyncTimer(() -> service.settleDue(50).whenComplete((results, t) -> {
            Context ctx = context;
            if (t != null) getLogger().log(Level.WARNING, "Auction settlement sweep failed", t);
            else if (ctx != null) results.forEach(r -> Settlements.announce(ctx, r));
        }), 100, 200));
        // Outbid money that could not be paid back immediately (crash, economy unavailable)
        service.processRefunds(0).whenComplete((n, t) -> {
            if (t != null) getLogger().log(Level.WARNING, "Startup refund sweep failed", t);
            else if (n > 0) getLogger().warning("Paid " + n + " pending refund(s) from the ledger");
        });
        timers.add(scheduler.runAsyncTimer(() -> service.processRefunds(30_000).whenComplete((n, t) -> {
            if (t != null) getLogger().log(Level.WARNING, "Refund sweep failed", t);
            else if (n > 0) getLogger().info("Paid " + n + " pending refund(s) from the ledger");
        }), 1200, 1200));
        // Purchases that got stuck while the server kept running
        timers.add(scheduler.runAsyncTimer(() -> service.recoverStuck(120_000).whenComplete((a, t) -> {
            if (t != null) getLogger().log(Level.WARNING, "Recovery sweep failed", t);
        }), 1200, 1200));
        // Retention purges: unclaimed items, old unread notices, and (if configured) old history rows
        timers.add(scheduler.runAsyncTimer(() -> {
            long now = System.currentTimeMillis();
            int claimDays = settings.claimRetentionDays();
            if (claimDays > 0) {
                store.purgeClaims(now - claimDays * 86_400_000L).whenComplete((n, t) -> {
                    if (t != null) getLogger().log(Level.WARNING, "Claim purge failed", t);
                    else if (n > 0) getLogger().info("Deleted " + n + " unclaimed item(s) older than " + claimDays + " days");
                });
            }
            int noticeDays = settings.noticeRetentionDays();
            if (noticeDays > 0) {
                store.purgeNotices(now - noticeDays * 86_400_000L).whenComplete((n, t) -> {
                    if (t != null) getLogger().log(Level.WARNING, "Notice purge failed", t);
                    else if (n > 0) getLogger().info("Deleted " + n + " unread offline notice(s) older than " + noticeDays + " days");
                });
            }
            int historyDays = settings.historyRetentionDays();
            if (historyDays > 0) {
                store.purgeHistory(now - historyDays * 86_400_000L).whenComplete((n, t) -> {
                    if (t != null) getLogger().log(Level.WARNING, "History purge failed", t);
                    else if (n > 0) getLogger().info("Deleted " + n + " history entry(s) older than " + historyDays + " days");
                });
            }
        }, 200, 72_000));
        // Open menus reload while (and only while) someone has them open
        timers.add(scheduler.runGlobalTimer(() -> {
            if (menus.hasOpenMenus()) menus.tick();
        }, settings.refreshTicks(), settings.refreshTicks()));
    }

    @EventHandler
    public void onJoin(PlayerJoinEvent event) {
        if (context == null) return;
        Player player = event.getPlayer();
        // Delay ~2 seconds so offline market notices and update hints do not vanish under MOTD / join messages
        scheduler.runLater(() -> {
            Context ctx = context;
            if (ctx == null || !player.isOnline()) return;
            OfflineNotices.deliverOnJoin(ctx, player);
            UpdateChecker u = updater;
            if (u != null && u.newerVersion() != null && player.hasPermission("justauction.admin")) {
                scheduler.runForEntity(player, () -> player.sendMessage(messages.get("update.available",
                        Messages.text("version", u.newerVersion()), Messages.text("url", String.valueOf(u.url())))), null);
            }
        }, 40L);
    }

    /** /ja reload: config.yml values and messages. Storage settings and command aliases need a restart. */
    public void reloadSettings() {
        reloadConfig();
        settings = Settings.load(getConfig(), getLogger());
        messages = Messages.load(this, settings.locale());
        Context ctx = context;
        if (ctx != null) ctx.update(settings, messages);
    }

    public @Nullable Context context() {
        return context;
    }

    public Messages messages() {
        return messages;
    }

    @Override
    public void onDisable() {
        shuttingDown = true;
        timers.forEach(Runnable::run);
        timers.clear();
        Context ctx = context;
        if (ctx != null) ctx.menus.closeAll();
        context = null;
        if (database != null) database.close();
        getComponentLogger().info(net.kyori.adventure.text.Component.text("JustAuction disabled. Goodbye!", net.kyori.adventure.text.format.NamedTextColor.GRAY));
    }
}
