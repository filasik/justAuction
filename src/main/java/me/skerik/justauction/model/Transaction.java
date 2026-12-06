package me.skerik.justauction.model;

import java.util.UUID;
import org.jspecify.annotations.Nullable;

/** Completed trade. {@code item} is null for transactions recorded before schema v3 (1.2.0). */
public record Transaction(
        long id, long listingId, UUID seller, String sellerName, UUID buyer, String buyerName,
        String material, int amount, long price, long fee, long createdAt, byte @Nullable [] item) {
}
