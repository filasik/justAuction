package me.skerik.justauction.gui;

import java.time.Instant;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import java.util.List;
import java.util.logging.Level;
import me.skerik.justauction.Context;
import me.skerik.justauction.config.Messages;
import me.skerik.justauction.model.HistoryFilter;
import me.skerik.justauction.model.Page;
import me.skerik.justauction.model.Transaction;
import me.skerik.justauction.util.ItemCodec;
import me.skerik.justauction.util.Ui;
import net.kyori.adventure.text.Component;
import org.bukkit.Material;
import org.bukkit.entity.Player;
import org.bukkit.event.inventory.ClickType;
import org.bukkit.inventory.ItemStack;
import org.jspecify.annotations.NullMarked;
import org.jspecify.annotations.Nullable;

/** Paginated transaction history GUI (All / Sold / Bought) with full item snapshots and container preview. */
@NullMarked
public final class HistoryMenu extends Menu {

    private static final DateTimeFormatter TIME = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm").withZone(ZoneId.systemDefault());
    private static final int PER_PAGE = 45;
    private static final int PREV = 45, FILTER = 46, BACK = 49, NEXT = 53;

    private int page;
    private HistoryFilter filter;
    private final Runnable back;
    private final @Nullable Transaction[] shown = new Transaction[PER_PAGE];
    private int pages = 1;
    private volatile boolean loading;

    private HistoryMenu(Context ctx, Player player, int page, HistoryFilter filter, Runnable back) {
        super(ctx, player, 6, titleFor(ctx, page + 1, 1));
        this.page = page;
        this.filter = filter;
        this.back = back;
    }

    public static void open(Context ctx, Player player) {
        open(ctx, player, 0, HistoryFilter.ALL, () -> BrowseMenu.open(ctx, player));
    }

    public static void open(Context ctx, Player player, int page, HistoryFilter filter, Runnable back) {
        new HistoryMenu(ctx, player, page, filter, back).load(true);
    }

    private static Component titleFor(Context ctx, int pageNum, int pageCount) {
        return ctx.messages().get("gui.history.title",
                Messages.text("page", Integer.toString(pageNum)),
                Messages.text("pages", Integer.toString(pageCount)));
    }

    private void load(boolean openAfter) {
        if (loading) return;
        loading = true;
        ctx.service.store().historyPage(player.getUniqueId(), filter, page * PER_PAGE, PER_PAGE)
                .whenComplete((pg, err) -> {
                    loading = false;
                    if (err != null) {
                        ctx.log.log(Level.WARNING, "History query failed", err);
                        ctx.scheduler.runForEntity(player, () -> player.sendMessage(ctx.messages().get("error.generic")), null);
                        return;
                    }
                    ctx.scheduler.runForEntity(player, () -> applyPage(pg, openAfter), null);
                });
    }

    private void applyPage(Page<Transaction> pg, boolean openAfter) {
        pages = Math.max(1, (pg.total() + PER_PAGE - 1) / PER_PAGE);
        if (page >= pages) {
            page = pages - 1;
            load(openAfter);
            return;
        }
        boolean viewing = openAfter || isViewing();
        if (!viewing) return;
        boolean replaced = updateTitle(titleFor(ctx, page + 1, pages));
        render(pg.items());
        if (openAfter || replaced) player.openInventory(inventory);
    }

    private void render(List<Transaction> items) {
        Messages m = ctx.messages();
        for (int i = 0; i < PER_PAGE; i++) {
            if (i < items.size()) {
                Transaction tx = items.get(i);
                shown[i] = tx;
                String formatted = TIME.format(Instant.ofEpochMilli(tx.createdAt()));
                inventory.setItem(i, ListingItems.transaction(ctx, tx, player.getUniqueId(), formatted));
            } else {
                shown[i] = null;
                inventory.setItem(i, null);
            }
        }
        if (items.isEmpty()) {
            inventory.setItem(22, Ui.button(Material.PAPER, m.get("gui.history.empty-item"),
                    m.list("gui.history.empty-item-lore")));
        }
        for (int i = 45; i < 54; i++) inventory.setItem(i, Ui.filler());
        if (page > 0) inventory.setItem(PREV, Ui.button(Material.ARROW, m.get("gui.button.prev"), m.list("gui.button.prev-lore")));
        if (page < pages - 1) inventory.setItem(NEXT, Ui.button(Material.ARROW, m.get("gui.button.next"), m.list("gui.button.next-lore")));
        inventory.setItem(FILTER, Ui.button(Material.HOPPER, m.get("gui.button.history-filter"),
                m.list("gui.button.history-filter-lore",
                        Messages.comp("filter", m.get("gui.history-filter." + filter.name())))));
        inventory.setItem(BACK, Ui.button(Material.ARROW, m.get("gui.button.back"), m.list("gui.button.back-lore")));
    }

    @Override
    public void click(int slot, ClickType click) {
        boolean snd = ctx.settings().sounds();
        if (slot < PER_PAGE) {
            Transaction tx = shown[slot];
            if (tx == null || tx.item() == null) return;
            ItemStack item = ItemCodec.decode(tx.item());
            if (ItemCodec.isContainer(item)) {
                Ui.click(player, snd);
                PreviewMenu.open(ctx, player, item, () -> open(ctx, player, page, filter, back));
            }
            return;
        }
        switch (slot) {
            case PREV -> {
                if (page > 0) { page--; Ui.click(player, snd); load(false); }
            }
            case NEXT -> {
                if (page < pages - 1) { page++; Ui.click(player, snd); load(false); }
            }
            case FILTER -> { filter = filter.next(); page = 0; Ui.click(player, snd); load(false); }
            case BACK -> { Ui.click(player, snd); back.run(); }
            default -> { }
        }
    }
}
