package me.skerik.justauction;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;

import java.nio.file.Path;
import java.sql.PreparedStatement;
import java.util.UUID;
import me.skerik.justauction.model.HistoryFilter;
import me.skerik.justauction.model.ListingKind;
import me.skerik.justauction.model.ListingStatus;
import me.skerik.justauction.model.NoticeKind;
import me.skerik.justauction.storage.Database;
import me.skerik.justauction.storage.DbConfig;
import me.skerik.justauction.storage.Migrations;
import me.skerik.justauction.storage.SqlListingStore;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

/** Older databases (schema v1 / v2) with live listings and history must survive upgrades intact. */
class UpgradeTest {

    @TempDir Path dir;

    @Test
    void version1ListingsSurviveAsFixedPriceListings() throws Exception {
        Database db = new Database(DbConfig.sqlite(dir.resolve("old.db"), 2));
        assertEquals(1, Migrations.migrate(db, 1));
        UUID seller = UUID.randomUUID();
        db.call(c -> {
            try (PreparedStatement ps = c.prepareStatement("INSERT INTO ja_listings (seller, seller_name, item, material, "
                    + "amount, search_text, price, status, stage, created_at, expires_at) "
                    + "VALUES (?, 'old', x'0102', 'DIAMOND', 2, 'diamond', 5000, 'ACTIVE', 0, 1000, 9999999999999)")) {
                ps.setString(1, seller.toString());
                ps.executeUpdate();
            }
            return null;
        });
        assertEquals(Migrations.latestVersion(), Migrations.migrate(db));

        var l = new SqlListingStore(db).get(1).join().orElseThrow();
        assertEquals(ListingKind.FIXED, l.kind());
        assertEquals(ListingStatus.ACTIVE, l.status());
        assertEquals(5000, l.price());
        assertEquals(5000, l.finalPrice());
        assertNull(l.bid());
        assertNull(l.bidder());
        assertNull(l.buyout());
        assertEquals(0, l.bidCount());
        db.close();
    }

    @Test
    void version2TransactionsSurviveWithNullItemAndVersion3FeaturesWork() throws Exception {
        Database db = new Database(DbConfig.sqlite(dir.resolve("v2.db"), 2));
        assertEquals(2, Migrations.migrate(db, 2));
        UUID seller = UUID.randomUUID();
        UUID buyer = UUID.randomUUID();
        db.call(c -> {
            try (PreparedStatement ps = c.prepareStatement("INSERT INTO ja_transactions (listing_id, seller, seller_name, "
                    + "buyer, buyer_name, material, amount, price, fee, created_at) "
                    + "VALUES (1, ?, 'seller', ?, 'buyer', 'DIAMOND_PICKAXE', 1, 2500, 125, 1000)")) {
                ps.setString(1, seller.toString());
                ps.setString(2, buyer.toString());
                ps.executeUpdate();
            }
            return null;
        });
        assertEquals(Migrations.latestVersion(), Migrations.migrate(db));

        SqlListingStore store = new SqlListingStore(db);
        var oldPage = store.historyPage(seller, HistoryFilter.SOLD, 0, 10).join();
        assertEquals(1, oldPage.total());
        assertEquals("DIAMOND_PICKAXE", oldPage.items().get(0).material());
        assertNull(oldPage.items().get(0).item(), "pre-v3 transactions keep null item snapshot");

        // New notices and item-backed transactions work on the upgraded DB
        store.addNotice(seller, NoticeKind.SALE, 2375, 1, 2000).join();
        assertEquals(1, store.listNotices(seller).join().size());
        var l = store.insert(new me.skerik.justauction.storage.ListingStore.NewListing(
                seller, "seller", new byte[]{7, 8}, "EMERALD", 2, "emerald", 1000, 2000, 9999999999999L), 10)
                .join().orElseThrow();
        store.reserve(l.id(), buyer, 2000).join();
        store.complete(l.id(), buyer, "buyer", 50, 2100).join();
        var updated = store.historyPage(seller, HistoryFilter.SOLD, 0, 10).join();
        assertEquals(2, updated.total());
        assertArrayEquals(new byte[]{7, 8}, updated.items().get(0).item());
        db.close();
    }
}
