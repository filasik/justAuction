package me.skerik.justauction.model;

import java.util.UUID;

/** An offline market event queued for a player until their next login. */
public record Notice(long id, UUID player, NoticeKind kind, long amount, long listingId, long createdAt) {
}
