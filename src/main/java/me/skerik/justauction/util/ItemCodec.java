package me.skerik.justauction.util;

import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Set;
import me.skerik.justauction.service.ItemNode;
import net.kyori.adventure.text.serializer.plain.PlainTextComponentSerializer;
import org.bukkit.Material;
import org.bukkit.block.BlockState;
import org.bukkit.block.Container;
import org.bukkit.enchantments.Enchantment;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.BlockStateMeta;
import org.bukkit.inventory.meta.BundleMeta;
import org.bukkit.inventory.meta.EnchantmentStorageMeta;
import org.bukkit.inventory.meta.ItemMeta;
import org.jspecify.annotations.Nullable;

/** Everything that turns an ItemStack into storable / searchable / checkable data. */
public final class ItemCodec {

    private static final int SEARCH_MAX_DEPTH = 4;

    /**
     * Read-only view of a container item's contents.
     *
     * @param slotted true when positions match an inventory grid (e.g. 27-slot shulker box, nulls for empty slots);
     *                false when items are an unslotted list (e.g. a bundle)
     */
    public record ContainerView(boolean slotted, List<@Nullable ItemStack> items) {

        public boolean isEmpty() {
            for (ItemStack item : items) {
                if (item != null && !item.isEmpty()) return false;
            }
            return true;
        }
    }

    private ItemCodec() {
    }

    public static byte[] encode(ItemStack item) {
        return item.serializeAsBytes();
    }

    public static ItemStack decode(byte[] data) {
        return ItemStack.deserializeBytes(data);
    }

    /**
     * Lowercase deduplicated words: material, display name, enchantments, and (for shulker boxes / bundles)
     * the unique words of their contents. Outer item tokens always come first so truncation never drops them.
     */
    public static String searchText(ItemStack item) {
        Set<String> tokens = new LinkedHashSet<>();
        collectSearchTokens(item, 0, tokens);
        return String.join(" ", tokens);
    }

    /** Pure token deduplicator (lowercased, whitespace-split, order-preserving). */
    public static String deduplicateTokens(List<String> phrases) {
        Set<String> tokens = new LinkedHashSet<>();
        for (String phrase : phrases) addWords(phrase, tokens);
        return String.join(" ", tokens);
    }

    private static void collectSearchTokens(ItemStack item, int depth, Set<String> tokens) {
        addWords(item.getType().name().replace('_', ' '), tokens);
        addWords(PlainTextComponentSerializer.plainText().serialize(item.effectiveName()), tokens);
        for (Enchantment e : item.getEnchantments().keySet()) addWords(enchantName(e), tokens);
        ItemMeta meta = item.getItemMeta();
        if (meta instanceof EnchantmentStorageMeta stored) {
            for (Enchantment e : stored.getStoredEnchants().keySet()) addWords(enchantName(e), tokens);
        }
        if (depth >= SEARCH_MAX_DEPTH || meta == null) return;
        for (ItemStack inner : directChildren(meta)) {
            collectSearchTokens(inner, depth + 1, tokens);
        }
    }

    private static void addWords(String text, Set<String> tokens) {
        if (text == null || text.isBlank()) return;
        for (String word : text.toLowerCase(Locale.ROOT).strip().split("\\s+")) {
            if (!word.isEmpty()) tokens.add(word);
        }
    }

    /** True for shulker boxes, bundles, or any block-state item carrying a container inventory. */
    public static boolean isContainer(ItemStack item) {
        if (item.isEmpty()) return false;
        if (isShulker(item.getType())) return true;
        ItemMeta meta = item.getItemMeta();
        if (meta instanceof BundleMeta) return true;
        return meta instanceof BlockStateMeta blockMeta && blockMeta.hasBlockState()
                && blockMeta.getBlockState() instanceof Container;
    }

    /** Extracts a cloned, safe view of the contents of a container item (empty view if not a container). */
    public static ContainerView contents(ItemStack item) {
        if (item.isEmpty()) return new ContainerView(false, List.of());
        ItemMeta meta = item.getItemMeta();
        if (meta instanceof BlockStateMeta blockMeta && blockMeta.hasBlockState()
                && blockMeta.getBlockState() instanceof Container container) {
            ItemStack[] raw = container.getSnapshotInventory().getContents();
            List<@Nullable ItemStack> copy = new ArrayList<>(raw.length);
            for (ItemStack slot : raw) {
                copy.add(slot == null || slot.isEmpty() ? null : slot.clone());
            }
            return new ContainerView(true, Collections.unmodifiableList(copy));
        }
        if (isShulker(item.getType())) {
            return new ContainerView(true, Collections.nCopies(27, null));
        }
        if (meta instanceof BundleMeta bundle) {
            List<@Nullable ItemStack> copy = new ArrayList<>();
            for (ItemStack inner : bundle.getItems()) {
                if (!inner.isEmpty()) copy.add(inner.clone());
            }
            return new ContainerView(false, Collections.unmodifiableList(copy));
        }
        return new ContainerView(false, List.of());
    }

    private static boolean isShulker(Material material) {
        return material.name().endsWith("SHULKER_BOX");
    }

    private static List<ItemStack> directChildren(ItemMeta meta) {
        List<ItemStack> out = new ArrayList<>();
        if (meta instanceof BlockStateMeta blockMeta && blockMeta.hasBlockState()) {
            BlockState state = blockMeta.getBlockState();
            if (state instanceof Container container) {
                for (ItemStack inner : container.getSnapshotInventory().getContents()) {
                    if (inner != null && !inner.isEmpty()) out.add(inner);
                }
            }
        }
        if (meta instanceof BundleMeta bundle) {
            for (ItemStack inner : bundle.getItems()) {
                if (!inner.isEmpty()) out.add(inner);
            }
        }
        return out;
    }

    /** DIAMOND_SWORD -> Diamond Sword (for history lines, where only the material name was stored). */
    public static String prettyMaterial(String material) {
        StringBuilder sb = new StringBuilder();
        for (String word : material.toLowerCase(Locale.ROOT).split("_")) {
            if (word.isEmpty()) continue;
            if (!sb.isEmpty()) sb.append(' ');
            sb.append(Character.toUpperCase(word.charAt(0))).append(word.substring(1));
        }
        return sb.toString();
    }

    private static String enchantName(Enchantment e) {
        return e.getKey().getKey().replace('_', ' ');
    }

    /** Item with everything it contains (shulker boxes, bundles), for the blacklist. */
    public static ItemNode node(ItemStack item) {
        List<ItemNode> contents = new ArrayList<>();
        ItemMeta meta = item.getItemMeta();
        if (meta != null) {
            for (ItemStack inner : directChildren(meta)) {
                contents.add(node(inner));
            }
        }
        return new ItemNode(item.getType().name(), contents);
    }
}
