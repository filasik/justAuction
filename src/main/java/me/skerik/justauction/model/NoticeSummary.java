package me.skerik.justauction.model;

import java.util.List;

/** Aggregated view of a player's offline notices, shown as a compact summary on join. */
public record NoticeSummary(
        int salesCount, long salesEarned,
        int wonCount,
        int outbidCount, long outbidRefunded,
        long maxNoticeId) {

    public boolean isEmpty() {
        return salesCount == 0 && wonCount == 0 && outbidCount == 0;
    }

    public static NoticeSummary aggregate(List<Notice> notices) {
        int sales = 0;
        long earned = 0;
        int won = 0;
        int outbid = 0;
        long refunded = 0;
        long maxId = 0;
        for (Notice n : notices) {
            if (n.id() > maxId) maxId = n.id();
            switch (n.kind()) {
                case SALE -> {
                    sales++;
                    earned += n.amount();
                }
                case AUCTION_WON -> won++;
                case OUTBID -> {
                    outbid++;
                    refunded += n.amount();
                }
            }
        }
        return new NoticeSummary(sales, earned, won, outbid, refunded, maxId);
    }
}
