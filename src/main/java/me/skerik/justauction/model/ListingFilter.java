package me.skerik.justauction.model;

import org.jspecify.annotations.Nullable;

/** Browse filter for listing type: all, fixed-price only, or timed auctions only. */
public enum ListingFilter {
    ALL(null),
    FIXED(ListingKind.FIXED),
    AUCTION(ListingKind.AUCTION);

    private final @Nullable ListingKind kind;

    ListingFilter(@Nullable ListingKind kind) {
        this.kind = kind;
    }

    public @Nullable ListingKind kind() {
        return kind;
    }

    public ListingFilter next() {
        ListingFilter[] all = values();
        return all[(ordinal() + 1) % all.length];
    }
}
