package me.skerik.justauction.gui;

import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import me.skerik.justauction.Context;
import me.skerik.justauction.config.Messages;
import me.skerik.justauction.model.Claim;
import me.skerik.justauction.model.Listing;
import me.skerik.justauction.model.Transaction;
import me.skerik.justauction.util.ItemCodec;
import me.skerik.justauction.util.TimeFormat;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.TextDecoration;
import org.bukkit.Material;
import org.bukkit.inventory.ItemStack;
import org.jspecify.annotations.Nullable;

/** Builds the display stacks: the real item with price / seller / time lore appended. */
final class ListingItems {

    private ListingItems() {
    }

    static ItemStack listing(Context ctx, Listing l, String hintKey) {
        return listing(ctx, l, hintKey, null);
    }

    static ItemStack listing(Context ctx, Listing l, String hintKey, @Nullable String previewHintKey) {
        Messages m = ctx.messages();
        ItemStack item = ItemCodec.decode(l.item());
        long left = l.expiresAt() - ctx.clock.getAsLong();
        List<Component> extra;
        if (l.isAuction()) {
            extra = auctionLore(ctx, l, hintKey, left);
        } else {
            extra = new ArrayList<>(m.list("gui.listing-lore",
                    Messages.text("price", ctx.economy.format(l.price())),
                    Messages.text("seller", l.sellerName()),
                    Messages.text("time", TimeFormat.left(m, left)),
                    Messages.comp("hint", m.get(hintKey))));
        }
        if (previewHintKey != null && ItemCodec.isContainer(item)) {
            extra.add(m.get(previewHintKey).decorationIfAbsent(TextDecoration.ITALIC, TextDecoration.State.FALSE));
        }
        return withLore(item, extra);
    }

    private static List<Component> auctionLore(Context ctx, Listing l, String hintKey, long left) {
        Messages m = ctx.messages();
        boolean hasBid = l.bid() != null;
        var tags = net.kyori.adventure.text.minimessage.tag.resolver.TagResolver.resolver(
                Messages.text("id", Long.toString(l.id())),
                Messages.text("bids", Integer.toString(l.bidCount())),
                Messages.text("bid", hasBid ? ctx.economy.format(l.bid()) : ""),
                Messages.text("bidder", l.bidderName() == null ? "" : l.bidderName()),
                Messages.text("next", ctx.economy.format(ctx.service.minBid(l))),
                Messages.text("seller", l.sellerName()),
                Messages.text("time", TimeFormat.left(m, left)),
                Messages.comp("hint", m.get(hintKey)));
        List<Component> lines = new ArrayList<>(m.list(hasBid ? "gui.auction-lore" : "gui.auction-lore-nobid", tags));
        if (l.buyout() != null) {
            // the buyout line goes above the trailing blank line + hint
            lines.addAll(Math.max(0, lines.size() - 2), m.list("gui.auction-lore-buyout",
                    Messages.text("buyout", ctx.economy.format(l.buyout()))));
        }
        return lines;
    }

    static ItemStack claim(Context ctx, Claim c) {
        Messages m = ctx.messages();
        ItemStack item = ItemCodec.decode(c.item());
        return withLore(item, m.list("gui.claim-lore",
                Messages.comp("reason", m.get("gui.reason." + c.reason().name())),
                Messages.comp("hint", m.get("gui.hint.claim"))));
    }

    static ItemStack transaction(Context ctx, Transaction tx, UUID viewer, String formattedTime) {
        Messages m = ctx.messages();
        boolean sold = tx.seller().equals(viewer);
        ItemStack item;
        boolean container = false;
        if (tx.item() != null) {
            item = ItemCodec.decode(tx.item());
            container = ItemCodec.isContainer(item);
        } else {
            Material mat = Material.matchMaterial(tx.material());
            item = new ItemStack(mat != null ? mat : Material.PAPER, Math.max(1, Math.min(64, tx.amount())));
        }
        List<Component> extra = new ArrayList<>(m.list(sold ? "gui.history-sold-lore" : "gui.history-bought-lore",
                Messages.text("time", formattedTime),
                Messages.text("other", sold ? tx.buyerName() : tx.sellerName()),
                Messages.text("amount", Integer.toString(tx.amount())),
                Messages.text("price", ctx.economy.format(tx.price())),
                Messages.text("earned", ctx.economy.format(tx.price() - tx.fee())),
                Messages.text("fee", ctx.economy.format(tx.fee()))));
        if (container) {
            extra.add(m.get("gui.hint.preview-history").decorationIfAbsent(TextDecoration.ITALIC, TextDecoration.State.FALSE));
        }
        return withLore(item, extra);
    }

    static ItemStack withLore(ItemStack item, List<Component> extra) {
        List<Component> lore = new ArrayList<>();
        List<Component> existing = item.lore();
        if (existing != null) lore.addAll(existing);
        lore.addAll(extra);
        item.lore(lore);
        return item;
    }
}
