package me.skerik.justauction.gui;

import java.util.List;
import java.util.logging.Level;
import me.skerik.justauction.Context;
import me.skerik.justauction.config.Messages;
import me.skerik.justauction.model.Listing;
import me.skerik.justauction.util.ItemCodec;
import me.skerik.justauction.util.Ui;
import org.bukkit.Material;
import org.bukkit.entity.Player;
import org.bukkit.event.inventory.ClickType;
import org.bukkit.inventory.ItemStack;
import org.jspecify.annotations.NullMarked;
import org.jspecify.annotations.Nullable;

@NullMarked
public final class MyListingsMenu extends Menu {

    private static final int MAX = 45, BACK_CLASSIC = 49, BACK_DIALOGS = 45, SELL = 48, AUCTION = 50;

    private final @Nullable Listing[] shown = new Listing[MAX];
    private volatile boolean loading;

    private MyListingsMenu(Context ctx, Player player) {
        super(ctx, player, 6, ctx.messages().get("gui.mine.title"));
    }

    public static void open(Context ctx, Player player) {
        new MyListingsMenu(ctx, player).load(true);
    }

    private void load(boolean openAfter) {
        if (loading) return;
        loading = true;
        ctx.service.store().activeOf(player.getUniqueId()).whenComplete((list, err) -> {
            loading = false;
            if (err != null) {
                ctx.log.log(Level.WARNING, "My listings query failed", err);
                return;
            }
            ctx.scheduler.runForEntity(player, () -> {
                if (!openAfter && !isViewing()) return;
                render(list);
                if (openAfter) player.openInventory(inventory);
            }, null);
        });
    }

    private void render(List<Listing> list) {
        Messages m = ctx.messages();
        for (int i = 0; i < MAX; i++) {
            shown[i] = i < list.size() ? list.get(i) : null;
            inventory.setItem(i, shown[i] == null ? null : ListingItems.listing(ctx, shown[i],
                    shown[i].isAuction() ? (shown[i].bidder() != null ? "gui.hint.auction-has-bids" : "gui.hint.cancel-auction")
                            : "gui.hint.cancel",
                    "gui.hint.preview-browse"));
        }
        for (int i = 45; i < 54; i++) inventory.setItem(i, Ui.filler());
        boolean dialogs = ctx.settings().dialogs();
        int backSlot = dialogs ? BACK_DIALOGS : BACK_CLASSIC;
        inventory.setItem(backSlot, Ui.button(Material.ARROW, m.get("gui.button.back"), m.list("gui.button.back-lore")));
        if (dialogs && player.hasPermission("justauction.sell")) {
            inventory.setItem(SELL, Ui.button(Material.EMERALD, m.get("gui.button.sell-fixed"),
                    m.list("gui.button.sell-fixed-lore")));
            if (ctx.settings().service().auctionsEnabled() && player.hasPermission("justauction.auction")) {
                inventory.setItem(AUCTION, Ui.button(Material.GOLD_INGOT, m.get("gui.button.sell-auction"),
                        m.list("gui.button.sell-auction-lore")));
            }
        }
    }

    @Override
    public void click(int slot, ClickType click) {
        boolean snd = ctx.settings().sounds();
        boolean dialogs = ctx.settings().dialogs();
        int backSlot = dialogs ? BACK_DIALOGS : BACK_CLASSIC;
        if (slot == backSlot) {
            Ui.click(player, snd);
            BrowseMenu.open(ctx, player);
            return;
        }
        if (dialogs && slot == SELL && player.hasPermission("justauction.sell")) {
            Ui.click(player, snd);
            Dialogs.sell(ctx, player, false, () -> open(ctx, player));
            return;
        }
        if (dialogs && slot == AUCTION && player.hasPermission("justauction.sell")
                && ctx.settings().service().auctionsEnabled() && player.hasPermission("justauction.auction")) {
            Ui.click(player, snd);
            Dialogs.sell(ctx, player, true, () -> open(ctx, player));
            return;
        }
        if (slot >= MAX || shown[slot] == null) return;
        Listing l = shown[slot];
        if (click == ClickType.RIGHT) {
            ItemStack decoded = ItemCodec.decode(l.item());
            if (ItemCodec.isContainer(decoded)) {
                Ui.click(player, snd);
                PreviewMenu.open(ctx, player, decoded, () -> open(ctx, player));
                return;
            }
        }
        shown[slot] = null;                       // a second click on the same slot cannot cancel twice
        inventory.setItem(slot, null);
        Purchases.cancel(ctx, player, l, () -> load(false));
    }

    @Override
    public void refresh() {
        load(false);
    }
}
