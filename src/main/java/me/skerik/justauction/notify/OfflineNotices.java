package me.skerik.justauction.notify;

import java.util.List;
import java.util.UUID;
import java.util.concurrent.CompletableFuture;
import java.util.logging.Level;
import me.skerik.justauction.Context;
import me.skerik.justauction.config.Messages;
import me.skerik.justauction.model.Notice;
import me.skerik.justauction.model.NoticeKind;
import me.skerik.justauction.model.NoticeSummary;
import org.bukkit.entity.Player;

/** Records offline market events and delivers a compact join summary shortly after login. */
public final class OfflineNotices {

    private OfflineNotices() {
    }

    public static void record(Context ctx, UUID player, NoticeKind kind, long amount, long listingId) {
        ctx.service.store().addNotice(player, kind, amount, listingId, ctx.clock.getAsLong())
                .whenComplete((v, err) -> {
                    if (err != null) {
                        ctx.log.log(Level.WARNING, "Could not save offline notice (" + kind + ") for " + player, err);
                    }
                });
    }

    /** Queries pending notices and claim count off-thread, then delivers on the player's thread. */
    public static void deliverOnJoin(Context ctx, Player player) {
        if (!player.isOnline()) return;
        UUID id = player.getUniqueId();
        CompletableFuture<List<Notice>> noticesFuture = ctx.settings().joinSummary()
                ? ctx.service.store().listNotices(id)
                : CompletableFuture.completedFuture(List.of());
        CompletableFuture<Integer> claimsFuture = ctx.service.store().claimCount(id);

        noticesFuture.thenCombine(claimsFuture, (notices, claims) -> new Object[]{notices, claims})
                .whenComplete((data, err) -> {
                    if (err != null) {
                        ctx.log.log(Level.WARNING, "Could not load join notices for " + player.getName(), err);
                        return;
                    }
                    @SuppressWarnings("unchecked")
                    List<Notice> notices = (List<Notice>) data[0];
                    int claimCount = (Integer) data[1];
                    NoticeSummary summary = NoticeSummary.aggregate(notices);
                    if (summary.isEmpty() && claimCount <= 0) return;

                    ctx.scheduler.runForEntity(player, () -> {
                        Messages m = ctx.messages();
                        if (summary.salesCount() > 0) {
                            player.sendMessage(m.get("notices.sold",
                                    Messages.text("count", Integer.toString(summary.salesCount())),
                                    Messages.text("earned", ctx.economy.format(summary.salesEarned()))));
                        }
                        if (summary.wonCount() > 0) {
                            player.sendMessage(m.get("notices.won",
                                    Messages.text("count", Integer.toString(summary.wonCount()))));
                        }
                        if (summary.outbidCount() > 0) {
                            player.sendMessage(m.get("notices.outbid",
                                    Messages.text("count", Integer.toString(summary.outbidCount())),
                                    Messages.text("refunded", ctx.economy.format(summary.outbidRefunded()))));
                        }
                        if (claimCount > 0) {
                            player.sendMessage(m.get("claims.join-notice",
                                    Messages.text("count", Integer.toString(claimCount))));
                        }
                        if (!summary.isEmpty()) {
                            ctx.service.store().deleteNoticesUpTo(id, summary.maxNoticeId())
                                    .whenComplete((deleted, delErr) -> {
                                        if (delErr != null) {
                                            ctx.log.log(Level.WARNING, "Could not clear delivered notices for " + id, delErr);
                                        }
                                    });
                        }
                    }, null);
                });
    }
}
