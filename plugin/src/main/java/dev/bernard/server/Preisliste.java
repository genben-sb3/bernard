package dev.bernard.server;

import java.util.List;

/**
 * Was der Markt verkauft und ankauft. Preise in Münzen für die angegebene Menge. Ankauf ist etwa die Hälfte des
 * Kaufpreises (0 = kauft der Markt nicht an). PvP-Sachen sind absichtlich teuer, damit Kämpfe Einsatz kosten.
 */
final class Preisliste {

    record Ware(String kategorie, String material, int menge, long kaufen, long verkaufen) {
    }

    private Preisliste() {
    }

    static final List<Ware> WAREN = List.of(
        // Blöcke
        new Ware("Blöcke", "OAK_LOG", 16, 20, 8),
        new Ware("Blöcke", "SPRUCE_LOG", 16, 20, 8),
        new Ware("Blöcke", "STONE", 64, 24, 0),
        new Ware("Blöcke", "STONE_BRICKS", 64, 40, 0),
        new Ware("Blöcke", "GLASS", 16, 24, 0),
        new Ware("Blöcke", "BRICKS", 16, 40, 0),
        new Ware("Blöcke", "WHITE_WOOL", 16, 32, 12),
        new Ware("Blöcke", "TORCH", 16, 10, 0),
        new Ware("Blöcke", "LANTERN", 4, 30, 0),
        // Essen
        new Ware("Essen", "BREAD", 8, 20, 6),
        new Ware("Essen", "COOKED_BEEF", 8, 40, 14),
        new Ware("Essen", "BAKED_POTATO", 8, 24, 8),
        new Ware("Essen", "GOLDEN_CARROT", 8, 120, 40),
        new Ware("Essen", "APPLE", 8, 30, 10),
        // Rohstoffe
        new Ware("Rohstoffe", "COAL", 16, 40, 16),
        new Ware("Rohstoffe", "IRON_INGOT", 8, 96, 48),
        new Ware("Rohstoffe", "GOLD_INGOT", 8, 120, 60),
        new Ware("Rohstoffe", "COPPER_INGOT", 16, 48, 20),
        new Ware("Rohstoffe", "REDSTONE", 16, 30, 12),
        new Ware("Rohstoffe", "LAPIS_LAZULI", 16, 30, 12),
        new Ware("Rohstoffe", "DIAMOND", 1, 250, 120),
        new Ware("Rohstoffe", "EMERALD", 1, 60, 30),
        new Ware("Rohstoffe", "NETHERITE_INGOT", 1, 4000, 1500),
        new Ware("Rohstoffe", "WHEAT", 32, 32, 16),
        new Ware("Rohstoffe", "SUGAR_CANE", 32, 32, 16),
        new Ware("Rohstoffe", "PUMPKIN", 8, 32, 16),
        new Ware("Rohstoffe", "ROTTEN_FLESH", 32, 0, 8),
        new Ware("Rohstoffe", "BONE", 16, 24, 12),
        new Ware("Rohstoffe", "STRING", 16, 32, 16),
        new Ware("Rohstoffe", "GUNPOWDER", 16, 60, 30),
        // Werkzeuge
        new Ware("Werkzeuge", "IRON_PICKAXE", 1, 60, 0),
        new Ware("Werkzeuge", "IRON_AXE", 1, 50, 0),
        new Ware("Werkzeuge", "IRON_SHOVEL", 1, 30, 0),
        new Ware("Werkzeuge", "DIAMOND_PICKAXE", 1, 900, 0),
        new Ware("Werkzeuge", "SHEARS", 1, 30, 0),
        new Ware("Werkzeuge", "BUCKET", 1, 40, 0),
        new Ware("Werkzeuge", "FISHING_ROD", 1, 25, 0),
        // Redstone
        new Ware("Redstone", "REPEATER", 4, 40, 0),
        new Ware("Redstone", "COMPARATOR", 2, 50, 0),
        new Ware("Redstone", "PISTON", 4, 60, 0),
        new Ware("Redstone", "STICKY_PISTON", 4, 90, 0),
        new Ware("Redstone", "OBSERVER", 4, 80, 0),
        new Ware("Redstone", "HOPPER", 1, 60, 0),
        new Ware("Redstone", "REDSTONE_LAMP", 4, 40, 0),
        // PvP (teurer)
        new Ware("PvP", "DIAMOND_SWORD", 1, 1200, 0),
        new Ware("PvP", "DIAMOND_HELMET", 1, 1500, 0),
        new Ware("PvP", "DIAMOND_CHESTPLATE", 1, 2400, 0),
        new Ware("PvP", "DIAMOND_LEGGINGS", 1, 2100, 0),
        new Ware("PvP", "DIAMOND_BOOTS", 1, 1200, 0),
        new Ware("PvP", "SHIELD", 1, 200, 0),
        new Ware("PvP", "BOW", 1, 150, 0),
        new Ware("PvP", "CROSSBOW", 1, 250, 0),
        new Ware("PvP", "ARROW", 32, 80, 0),
        new Ware("PvP", "ENDER_PEARL", 4, 300, 0),
        new Ware("PvP", "GOLDEN_APPLE", 1, 400, 0),
        new Ware("PvP", "TOTEM_OF_UNDYING", 1, 8000, 0),
        new Ware("PvP", "ENCHANTED_GOLDEN_APPLE", 1, 15000, 0),
        // Sonstiges
        new Ware("Sonstiges", "NAME_TAG", 1, 150, 0),
        new Ware("Sonstiges", "SADDLE", 1, 120, 0),
        new Ware("Sonstiges", "EXPERIENCE_BOTTLE", 8, 100, 0),
        new Ware("Sonstiges", "BOOKSHELF", 4, 80, 0),
        new Ware("Sonstiges", "GOLDEN_SHOVEL", 1, 20, 0));
}
