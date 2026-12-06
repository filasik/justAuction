package me.skerik.justauction.gui;

import io.papermc.paper.dialog.Dialog;
import io.papermc.paper.registry.data.dialog.ActionButton;
import io.papermc.paper.registry.data.dialog.DialogBase;
import io.papermc.paper.registry.data.dialog.action.DialogAction;
import io.papermc.paper.registry.data.dialog.body.DialogBody;
import io.papermc.paper.registry.data.dialog.input.DialogInput;
import io.papermc.paper.registry.data.dialog.type.DialogType;
import java.time.Duration;
import java.util.ArrayList;
import java.util.List;
import me.skerik.justauction.Context;
import me.skerik.justauction.config.Messages;
import me.skerik.justauction.economy.Money;
import me.skerik.justauction.model.Listing;
import me.skerik.justauction.model.ListingFilter;
import me.skerik.justauction.model.Sort;
import me.skerik.justauction.service.SellHandler;
import me.skerik.justauction.util.ItemCodec;
import me.skerik.justauction.util.TimeFormat;
import me.skerik.justauction.util.Ui;
import net.kyori.adventure.text.event.ClickCallback;
import org.bukkit.entity.Player;
import org.bukkit.inventory.ItemStack;
import org.jspecify.annotations.NullMarked;
import org.jspecify.annotations.Nullable;

/**
 * Optional Paper native Dialog screens (enabled only when {@code gui.dialogs: true} in config.yml).
 * Every callback dispatches back onto the player's entity thread and delegates to the normal service flows.
 */
@NullMarked
public final class Dialogs {

    private static final ClickCallback.Options ONCE = ClickCallback.Options.builder()
            .uses(1)
            .lifetime(Duration.ofMinutes(5))
            .build();

    private Dialogs() {
    }

    public static void search(Context ctx, Player player, Sort sort, ListingFilter filter, @Nullable String current) {
        Messages m = ctx.messages();
        ActionButton confirm = ActionButton.builder(m.get("dialog.search.confirm"))
                .action(DialogAction.customClick((view, audience) -> {
                    if (!(audience instanceof Player p)) return;
                    String query = view.getText("query");
                    String cleaned = query == null || query.isBlank() ? null : query.strip();
                    ctx.scheduler.runForEntity(p, () -> BrowseMenu.open(ctx, p, 0, sort, filter, cleaned), null);
                }, ONCE))
                .build();
        ActionButton cancel = ActionButton.builder(m.get("dialog.cancel"))
                .action(DialogAction.customClick((view, audience) -> {
                    if (!(audience instanceof Player p)) return;
                    ctx.scheduler.runForEntity(p, () -> BrowseMenu.open(ctx, p, 0, sort, filter, current), null);
                }, ONCE))
                .build();
        Dialog dialog = Dialog.create(factory -> factory.empty()
                .base(DialogBase.builder(m.get("dialog.search.title"))
                        .body(List.of(DialogBody.plainMessage(m.get("dialog.search.body"))))
                        .inputs(List.of(DialogInput.text("query", m.get("dialog.search.input"))
                                .initial(current == null ? "" : current)
                                .maxLength(80)
                                .width(220)
                                .build()))
                        .canCloseWithEscape(true)
                        .afterAction(DialogBase.DialogAfterAction.CLOSE)
                        .build())
                .type(DialogType.confirmation(confirm, cancel)));
        player.showDialog(dialog);
    }

    public static void customBid(Context ctx, Player player, Listing listing, Runnable back) {
        Messages m = ctx.messages();
        long minBid = ctx.service.minBid(listing);
        ItemStack item = ItemCodec.decode(listing.item());
        List<DialogBody> body = new ArrayList<>();
        body.add(DialogBody.item(item)
                .description(DialogBody.plainMessage(m.get("dialog.bid.body",
                        Messages.text("next", ctx.economy.format(minBid)),
                        Messages.text("id", Long.toString(listing.id())))))
                .showDecorations(true)
                .showTooltip(true)
                .build());
        if (listing.buyout() != null) {
            body.add(DialogBody.plainMessage(m.get("dialog.bid.buyout-hint",
                    Messages.text("buyout", ctx.economy.format(listing.buyout())))));
        }
        ActionButton confirm = ActionButton.builder(m.get("dialog.bid.confirm"))
                .action(DialogAction.customClick((view, audience) -> {
                    if (!(audience instanceof Player p)) return;
                    String raw = view.getText("amount");
                    ctx.scheduler.runForEntity(p, () -> {
                        if (raw == null || raw.isBlank()) {
                            BidMenu.open(ctx, p, listing, back);
                            return;
                        }
                        long amount;
                        try {
                            amount = Money.parse(raw);
                        } catch (NumberFormatException e) {
                            p.sendMessage(ctx.messages().get("sell.invalid-price", Messages.text("input", raw)));
                            Ui.error(p, ctx.settings().sounds());
                            BidMenu.open(ctx, p, listing, back);
                            return;
                        }
                        Bids.bid(ctx, p, listing.id(), amount, false, back);
                    }, null);
                }, ONCE))
                .build();
        ActionButton cancel = ActionButton.builder(m.get("dialog.cancel"))
                .action(DialogAction.customClick((view, audience) -> {
                    if (!(audience instanceof Player p)) return;
                    ctx.scheduler.runForEntity(p, () -> BidMenu.open(ctx, p, listing, back), null);
                }, ONCE))
                .build();
        Dialog dialog = Dialog.create(factory -> factory.empty()
                .base(DialogBase.builder(m.get("dialog.bid.title"))
                        .body(body)
                        .inputs(List.of(DialogInput.text("amount", m.get("dialog.bid.input"))
                                .initial(Money.toInput(minBid))
                                .maxLength(32)
                                .width(200)
                                .build()))
                        .canCloseWithEscape(true)
                        .afterAction(DialogBase.DialogAfterAction.CLOSE)
                        .build())
                .type(DialogType.confirmation(confirm, cancel)));
        player.showDialog(dialog);
    }

    /**
     * Opens either the fixed-price Sell Dialog or the Timed Auction Dialog for the item in the player's main hand.
     * Pre-validates permission, Creative guard, non-empty hand and blacklist before showing the dialog.
     */
    public static void sell(Context ctx, Player player, boolean auction, @Nullable Runnable onCancel) {
        ItemStack hand = SellHandler.validateForSell(ctx, player, auction);
        if (hand == null) return;
        Messages m = ctx.messages();
        var cfg = ctx.settings().service();
        long duration = auction ? cfg.auctionDurationMs() : cfg.durationMs();
        List<DialogBody> body = List.of(
                DialogBody.item(hand)
                        .description(DialogBody.plainMessage(m.get(auction ? "dialog.auction.body" : "dialog.sell.body",
                                Messages.text("time", TimeFormat.left(m, duration)),
                                Messages.text("percent", cfg.feePercent().stripTrailingZeros().toPlainString()))))
                        .showDecorations(true)
                        .showTooltip(true)
                        .build());

        List<DialogInput> inputs = new ArrayList<>();
        if (hand.getAmount() > 1) {
            inputs.add(DialogInput.numberRange("amount", m.get("dialog.sell.amount-input"), 1f, (float) hand.getAmount())
                    .initial((float) hand.getAmount())
                    .step(1f)
                    .width(200)
                    .build());
        }
        inputs.add(DialogInput.text("price", m.get(auction ? "dialog.auction.start-input" : "dialog.sell.price-input"))
                .maxLength(32)
                .width(200)
                .build());
        if (auction) {
            inputs.add(DialogInput.text("buyout", m.get("dialog.auction.buyout-input"))
                    .maxLength(32)
                    .width(200)
                    .build());
        }

        int maxAmount = hand.getAmount();
        ActionButton confirm = ActionButton.builder(m.get(auction ? "dialog.auction.confirm" : "dialog.sell.confirm"))
                .action(DialogAction.customClick((view, audience) -> {
                    if (!(audience instanceof Player p)) return;
                    String price = view.getText("price");
                    String buyout = auction ? view.getText("buyout") : null;
                    Float rawAmount = maxAmount > 1 ? view.getFloat("amount") : null;
                    int amount = rawAmount == null ? maxAmount : Math.max(1, Math.min(maxAmount, Math.round(rawAmount)));
                    ctx.scheduler.runForEntity(p, () -> {
                        if (price == null || price.isBlank()) {
                            p.sendMessage(ctx.messages().get("sell.invalid-price", Messages.text("input", "")));
                            Ui.error(p, ctx.settings().sounds());
                            return;
                        }
                        if (auction) {
                            String cleanBuyout = buyout == null || buyout.isBlank() ? null : buyout.strip();
                            SellHandler.auction(ctx, p, price.strip(), cleanBuyout, amount);
                        } else {
                            SellHandler.sell(ctx, p, price.strip(), amount);
                        }
                    }, null);
                }, ONCE))
                .build();
        ActionButton cancel = ActionButton.builder(m.get("dialog.cancel"))
                .action(DialogAction.customClick((view, audience) -> {
                    if (!(audience instanceof Player p) || onCancel == null) return;
                    ctx.scheduler.runForEntity(p, onCancel, null);
                }, ONCE))
                .build();

        Dialog dialog = Dialog.create(factory -> factory.empty()
                .base(DialogBase.builder(m.get(auction ? "dialog.auction.title" : "dialog.sell.title"))
                        .body(body)
                        .inputs(inputs)
                        .canCloseWithEscape(true)
                        .afterAction(DialogBase.DialogAfterAction.CLOSE)
                        .build())
                .type(DialogType.confirmation(confirm, cancel)));
        player.showDialog(dialog);
    }
}
