package me.skerik.justauction.gui;

import java.util.List;
import java.util.logging.Level;
import me.skerik.justauction.Context;
import me.skerik.justauction.config.Messages;
import me.skerik.justauction.model.HistoryFilter;
import me.skerik.justauction.model.Listing;
import me.skerik.justauction.model.ListingFilter;
import me.skerik.justauction.model.Page;
import me.skerik.justauction.model.Sort;
import me.skerik.justauction.util.ItemCodec;
import me.skerik.justauction.util.Ui;
import net.kyori.adventure.text.Component;
import org.bukkit.Material;
import org.bukkit.entity.Player;
import org.bukkit.event.inventory.ClickType;
import org.bukkit.inventory.ItemStack;
import org.jspecify.annotations.NullMarked;
import org.jspecify.annotations.Nullable;

@NullMarked
public final class BrowseMenu extends Menu {

    private static final int PER_PAGE = 45;
    private static final int PREV = 45, SORT = 46, FILTER = 47, MINE = 48, CENTER = 49,
            CLAIMS = 50, HISTORY = 51, SEARCH = 52, NEXT = 53;

    private int page;
    private Sort sort;
    private ListingFilter filter;
    private @Nullable String search;
    private final @Nullable Listing[] shown = new Listing[PER_PAGE];
    private int pages = 1;
    private int claimCount;
    private volatile boolean loading;

    private BrowseMenu(Context ctx, Player player, int page, Sort sort, ListingFilter filter, @Nullable String search) {
        super(ctx, player, 6, titleFor(ctx, page + 1, 1));
        this.page = page;
        this.sort = sort;
        this.filter = ctx.settings().service().auctionsEnabled() ? filter : ListingFilter.ALL;
        this.search = search == null || search.isBlank() ? null : search.strip();
    }

    public static void open(Context ctx, Player player) {
        open(ctx, player, 0, Sort.NEWEST, ListingFilter.ALL, null);
    }

    public static void open(Context ctx, Player player, int page, Sort sort, @Nullable String search) {
        open(ctx, player, page, sort, ListingFilter.ALL, search);
    }

    public static void open(Context ctx, Player player, int page, Sort sort, ListingFilter filter, @Nullable String search) {
        BrowseMenu menu = new BrowseMenu(ctx, player, page, sort, filter, search);
        menu.load(true);
    }

    private static Component titleFor(Context ctx, int pageNum, int pageCount) {
        return ctx.messages().get("gui.browse.title-paged",
                Messages.text("page", Integer.toString(pageNum)),
                Messages.text("pages", Integer.toString(pageCount)));
    }

    /** Queries the database off-thread, then renders on the player's thread. */
    private void load(boolean openAfter) {
        if (loading) return;
        loading = true;
        ListingFilter activeFilter = ctx.settings().service().auctionsEnabled() ? filter : ListingFilter.ALL;
        ctx.service.store().browse(search, null, activeFilter.kind(), sort, ctx.clock.getAsLong(), page * PER_PAGE, PER_PAGE)
                .thenCombine(ctx.service.store().claimCount(player.getUniqueId()), (pg, claims) -> new Object[]{pg, claims})
                .whenComplete((data, err) -> {
                    loading = false;
                    if (err != null) {
                        ctx.log.log(Level.WARNING, "Browse query failed", err);
                        ctx.scheduler.runForEntity(player, () -> player.sendMessage(ctx.messages().get("error.generic")), null);
                        return;
                    }
                    @SuppressWarnings("unchecked")
                    Page<Listing> pg = (Page<Listing>) data[0];
                    int claims = (Integer) data[1];
                    ctx.scheduler.runForEntity(player, () -> {
                        pages = Math.max(1, (pg.total() + PER_PAGE - 1) / PER_PAGE);
                        if (page >= pages) {          // the last page emptied (items sold meanwhile)
                            page = pages - 1;
                            load(openAfter);
                            return;
                        }
                        if (!openAfter && !isViewing()) return;
                        claimCount = claims;
                        boolean replaced = updateTitle(titleFor(ctx, page + 1, pages));
                        render(pg.items(), pg.total());
                        if (openAfter || replaced) player.openInventory(inventory);
                    }, null);
                });
    }

    private void render(List<Listing> items, int total) {
        Messages m = ctx.messages();
        boolean auctionsEnabled = ctx.settings().service().auctionsEnabled();
        boolean dialogs = ctx.settings().dialogs();
        for (int i = 0; i < PER_PAGE; i++) {
            if (i < items.size()) {
                Listing l = items.get(i);
                shown[i] = l;
                boolean own = l.seller().equals(player.getUniqueId());
                String hint = l.isAuction() ? (own ? "gui.hint.own-auction" : "gui.hint.bid") : (own ? "gui.hint.own" : "gui.hint.buy");
                inventory.setItem(i, ListingItems.listing(ctx, l, hint, "gui.hint.preview-browse"));
            } else {
                shown[i] = null;
                inventory.setItem(i, null);
            }
        }
        for (int i = 45; i < 54; i++) inventory.setItem(i, Ui.filler());
        if (page > 0) inventory.setItem(PREV, Ui.button(Material.ARROW, m.get("gui.button.prev"), m.list("gui.button.prev-lore")));
        if (page < pages - 1) inventory.setItem(NEXT, Ui.button(Material.ARROW, m.get("gui.button.next"), m.list("gui.button.next-lore")));
        inventory.setItem(SORT, Ui.button(Material.HOPPER, m.get("gui.button.sort"),
                m.list("gui.button.sort-lore", Messages.comp("sort", m.get("gui.sort." + sort.name())))));
        if (auctionsEnabled) {
            inventory.setItem(FILTER, Ui.button(Material.COMPARATOR, m.get("gui.button.filter"),
                    m.list("gui.button.filter-lore", Messages.comp("filter", m.get("gui.filter." + filter.name())))));
        }
        inventory.setItem(MINE, Ui.button(Material.CHEST, m.get("gui.button.mine"), m.list("gui.button.mine-lore")));
        if (dialogs && player.hasPermission("justauction.sell")) {
            boolean canAuction = auctionsEnabled && player.hasPermission("justauction.auction");
            inventory.setItem(CENTER, Ui.button(Material.EMERALD, m.get("gui.button.sell"),
                    m.list(canAuction ? "gui.button.sell-lore" : "gui.button.sell-fixed-lore")));
        } else {
            inventory.setItem(CENTER, Ui.button(Material.PAPER, m.get("gui.button.page",
                    Messages.text("page", Integer.toString(page + 1)), Messages.text("pages", Integer.toString(pages)),
                    Messages.text("total", Integer.toString(total))), List.of()));
        }
        inventory.setItem(CLAIMS, Ui.button(claimCount > 0 ? Material.ENDER_CHEST : Material.ENDER_EYE, m.get("gui.button.claims"),
                m.list("gui.button.claims-lore", Messages.text("count", Integer.toString(claimCount)))));
        inventory.setItem(HISTORY, Ui.button(Material.BOOK, m.get("gui.button.history"), m.list("gui.button.history-lore")));
        String searchLoreKey;
        if (search == null) {
            searchLoreKey = dialogs ? "gui.button.search-dialog-lore" : "gui.button.search-lore";
        } else {
            searchLoreKey = dialogs ? "gui.button.search-active-dialog-lore" : "gui.button.search-active-lore";
        }
        inventory.setItem(SEARCH, Ui.button(search == null ? Material.COMPASS : Material.BARRIER,
                m.get(search == null ? "gui.button.search" : "gui.button.search-active",
                        Messages.text("search", search == null ? "" : search)),
                m.list(searchLoreKey)));
    }

    @Override
    public void click(int slot, ClickType click) {
        boolean snd = ctx.settings().sounds();
        Runnable back = () -> open(ctx, player, page, sort, filter, search);
        if (slot < PER_PAGE) {
            Listing l = shown[slot];
            if (l == null) return;
            if (click == ClickType.RIGHT) {
                ItemStack decoded = ItemCodec.decode(l.item());
                if (ItemCodec.isContainer(decoded)) {
                    Ui.click(player, snd);
                    PreviewMenu.open(ctx, player, decoded, back);
                    return;
                }
            }
            Ui.click(player, snd);
            if (l.seller().equals(player.getUniqueId())) {
                player.sendMessage(ctx.messages().get("browse.own-listing"));
                return;
            }
            if (l.isAuction()) BidMenu.open(ctx, player, l, back);
            else ConfirmMenu.open(ctx, player, l, back);
            return;
        }
        switch (slot) {
            case PREV -> {
                if (page > 0) { page--; Ui.click(player, snd); load(false); }
            }
            case NEXT -> {
                if (page < pages - 1) { page++; Ui.click(player, snd); load(false); }
            }
            case SORT -> { sort = sort.next(); page = 0; Ui.click(player, snd); load(false); }
            case FILTER -> {
                if (ctx.settings().service().auctionsEnabled()) {
                    filter = filter.next();
                    page = 0;
                    Ui.click(player, snd);
                    load(false);
                }
            }
            case MINE -> { Ui.click(player, snd); MyListingsMenu.open(ctx, player); }
            case CENTER -> {
                if (ctx.settings().dialogs() && player.hasPermission("justauction.sell")) {
                    boolean auction = click == ClickType.RIGHT
                            && ctx.settings().service().auctionsEnabled()
                            && player.hasPermission("justauction.auction");
                    Ui.click(player, snd);
                    Dialogs.sell(ctx, player, auction, back);
                }
            }
            case CLAIMS -> { Ui.click(player, snd); ClaimMenu.open(ctx, player); }
            case HISTORY -> { Ui.click(player, snd); HistoryMenu.open(ctx, player, 0, HistoryFilter.ALL, back); }
            case SEARCH -> {
                if (ctx.settings().dialogs()) {
                    Ui.click(player, snd);
                    if (search != null && click == ClickType.RIGHT) {
                        search = null;
                        page = 0;
                        load(false);
                    } else {
                        Dialogs.search(ctx, player, sort, filter, search);
                    }
                } else if (search != null) {
                    search = null;
                    page = 0;
                    Ui.click(player, snd);
                    load(false);
                }
            }
            default -> { }
        }
    }

    @Override
    public void refresh() {
        load(false);
    }
}
