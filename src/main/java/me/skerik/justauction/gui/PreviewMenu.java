package me.skerik.justauction.gui;

import java.util.List;
import me.skerik.justauction.Context;
import me.skerik.justauction.config.Messages;
import me.skerik.justauction.util.ItemCodec;
import me.skerik.justauction.util.Ui;
import org.bukkit.Material;
import org.bukkit.entity.Player;
import org.bukkit.event.inventory.ClickType;
import org.bukkit.inventory.ItemStack;
import org.jspecify.annotations.NullMarked;
import org.jspecify.annotations.Nullable;

/** Read-only inspector for Shulker Boxes, Bundles, and other container items. Supports nested containers. */
@NullMarked
public final class PreviewMenu extends Menu {

    private static final int MAX_DEPTH = 8;
    private static final int MAX_CONTENT_SLOTS = 45;

    private final ItemStack container;
    private final Runnable back;
    private final int depth;
    private final int page;
    private final int pages;
    private final int contentSlots;
    private final int backSlot;
    private final int prevSlot;
    private final int nextSlot;
    private final @Nullable ItemStack[] shown;

    private PreviewMenu(Context ctx, Player player, ItemStack container, ItemCodec.ContainerView view,
                        Runnable back, int depth, int page, int contentRows) {
        super(ctx, player, contentRows + 1, ctx.messages().get("gui.preview.title",
                Messages.comp("item", container.effectiveName())));
        this.container = container.clone();
        this.back = back;
        this.depth = depth;
        this.contentSlots = contentRows * 9;
        this.shown = new ItemStack[contentSlots];
        int totalItems = view.items().size();
        this.pages = view.slotted() ? 1 : Math.max(1, (totalItems + contentSlots - 1) / contentSlots);
        this.page = Math.max(0, Math.min(page, this.pages - 1));
        int base = contentSlots;
        this.backSlot = base;
        this.prevSlot = base + 3;
        this.nextSlot = base + 5;
        render(view);
    }

    public static void open(Context ctx, Player player, ItemStack container, Runnable back) {
        open(ctx, player, container, back, 0, 0);
    }

    private static void open(Context ctx, Player player, ItemStack container, Runnable back, int depth, int page) {
        ItemCodec.ContainerView view = ItemCodec.contents(container);
        int contentRows;
        if (view.slotted()) {
            contentRows = Math.max(1, Math.min(5, (view.items().size() + 8) / 9));
        } else {
            contentRows = view.items().size() > 27 ? 5 : 3;
        }
        PreviewMenu menu = new PreviewMenu(ctx, player, container, view, back, depth, page, contentRows);
        player.openInventory(menu.inventory);
    }

    private void render(ItemCodec.ContainerView view) {
        Messages m = ctx.messages();
        List<@Nullable ItemStack> items = view.items();
        int nonEmpty = 0;
        for (ItemStack item : items) {
            if (item != null && !item.isEmpty()) nonEmpty++;
        }
        int offset = view.slotted() ? 0 : page * contentSlots;
        for (int i = 0; i < contentSlots; i++) {
            int idx = offset + i;
            ItemStack item = idx < items.size() ? items.get(idx) : null;
            if (item != null && !item.isEmpty()) {
                shown[i] = item.clone();
                ItemStack display = item.clone();
                if (depth < MAX_DEPTH && ItemCodec.isContainer(display)) {
                    display = ListingItems.withLore(display, List.of(m.get("gui.hint.preview-nested")));
                }
                inventory.setItem(i, display);
            } else {
                shown[i] = null;
                inventory.setItem(i, null);
            }
        }
        int base = contentSlots;
        for (int i = base; i < base + 9; i++) inventory.setItem(i, Ui.filler());
        inventory.setItem(backSlot, Ui.button(Material.ARROW, m.get("gui.button.back"), m.list("gui.button.back-lore")));
        if (page > 0) {
            inventory.setItem(prevSlot, Ui.button(Material.ARROW, m.get("gui.button.prev"), m.list("gui.button.prev-lore")));
        }
        ItemStack center = container.clone();
        List<net.kyori.adventure.text.Component> infoLore = nonEmpty == 0
                ? m.list("gui.preview.empty-lore")
                : m.list("gui.preview.info-lore", Messages.text("count", Integer.toString(nonEmpty)));
        inventory.setItem(base + 4, ListingItems.withLore(center, infoLore));
        if (page < pages - 1) {
            inventory.setItem(nextSlot, Ui.button(Material.ARROW, m.get("gui.button.next"), m.list("gui.button.next-lore")));
        }
    }

    @Override
    public void click(int slot, ClickType click) {
        boolean snd = ctx.settings().sounds();
        if (slot == backSlot) {
            Ui.click(player, snd);
            back.run();
            return;
        }
        if (slot == prevSlot && page > 0) {
            Ui.click(player, snd);
            open(ctx, player, container, back, depth, page - 1);
            return;
        }
        if (slot == nextSlot && page < pages - 1) {
            Ui.click(player, snd);
            open(ctx, player, container, back, depth, page + 1);
            return;
        }
        if (slot < contentSlots && slot < MAX_CONTENT_SLOTS && depth < MAX_DEPTH) {
            ItemStack inner = shown[slot];
            if (inner != null && ItemCodec.isContainer(inner)) {
                Ui.click(player, snd);
                open(ctx, player, inner, () -> open(ctx, player, container, back, depth, page), depth + 1, 0);
            }
        }
    }
}
