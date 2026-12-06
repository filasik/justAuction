package me.skerik.justauction.model;

/** Kind of offline event recorded in {@code ja_notices} for the join summary. */
public enum NoticeKind {
    /** One of the player's listings or auctions sold while they were offline; {@code amount} is net earnings. */
    SALE,
    /** The player won an auction while offline; {@code amount} is the winning bid. */
    AUCTION_WON,
    /** The player was outbid on an auction while offline; {@code amount} is the refunded bid. */
    OUTBID
}
