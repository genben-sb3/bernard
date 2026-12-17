package dev.bernard.server;

import io.papermc.paper.datacomponent.DataComponentTypes;
import io.papermc.paper.datacomponent.item.ItemLore;
import java.util.List;
import java.util.concurrent.ThreadLocalRandom;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;
import net.kyori.adventure.text.format.TextDecoration;
import org.bukkit.Bukkit;
import org.bukkit.NamespacedKey;
import org.bukkit.Sound;
import org.bukkit.enchantments.Enchantment;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.inventory.ClickType;
import org.bukkit.event.inventory.InventoryClickEvent;
import org.bukkit.event.inventory.InventoryType;
import org.bukkit.event.inventory.PrepareItemCraftEvent;
import org.bukkit.inventory.CraftingInventory;
import org.bukkit.inventory.ItemStack;
import org.bukkit.persistence.PersistentDataType;
import org.bukkit.plugin.Plugin;

/**
 * Der Zufalls-Verzauberungsplatz im Inventar: Legt man eine unverzauberte Waffe, ein Werkzeug oder ein Rüstungsteil
 * allein ins 2×2-Craftingfeld des eigenen Inventars, zeigt das Ergebnisfeld „Zufällige Verzauberung“. Nimmt man es
 * heraus, bekommt das Item eine zufällige passende Verzauberung in zufälliger Stufe. Gewürfelt wird erst beim Nehmen,
 * deshalb kann man nicht neu würfeln (das Item ist danach ja verzaubert).
 */
final class Zufallsverzauberung implements Listener {

    private static final NamespacedKey VORSCHAU = new NamespacedKey("bernard", "zufallsverzauberung");

    private final Plugin plugin;

    Zufallsverzauberung(Plugin plugin) {
        this.plugin = plugin;
    }

    /** Taugt das Item für den Platz? Unverzaubert, einzeln, und es gibt mindestens eine passende Verzauberung. */
    static boolean geeignet(ItemStack item) {
        return item != null && !item.isEmpty() && item.getAmount() == 1 && item.getEnchantments().isEmpty()
            && item.getType() != org.bukkit.Material.BOOK && item.getType() != org.bukkit.Material.ENCHANTED_BOOK
            && !Verzaubern.passende(item).isEmpty();
    }

    /** Das einzige Item im Craftingfeld, oder null, wenn es leer ist oder mehr als ein Platz belegt ist. */
    private static ItemStack einzeln(CraftingInventory inv) {
        ItemStack gefunden = null;
        for (ItemStack i : inv.getMatrix()) {
            if (i == null || i.isEmpty()) continue;
            if (gefunden != null) return null;
            gefunden = i;
        }
        return gefunden;
    }

    @EventHandler(priority = EventPriority.HIGH)
    public void vorbereiten(PrepareItemCraftEvent e) {
        CraftingInventory inv = e.getInventory();
        if (inv.getType() != InventoryType.CRAFTING || e.getRecipe() != null) return; // nur das 2×2-Feld im Inventar
        ItemStack item = einzeln(inv);
        if (!geeignet(item)) return;
        ItemStack vorschau = item.clone();
        vorschau.setData(DataComponentTypes.ENCHANTMENT_GLINT_OVERRIDE, true);
        vorschau.setData(DataComponentTypes.LORE, ItemLore.lore(List.of(
            Component.text("✦ Zufällige Verzauberung ✦", NamedTextColor.LIGHT_PURPLE).decoration(TextDecoration.ITALIC, false),
            Component.text("Herausnehmen zum Würfeln", NamedTextColor.GRAY).decoration(TextDecoration.ITALIC, false))));
        vorschau.editPersistentDataContainer(pdc -> pdc.set(VORSCHAU, PersistentDataType.BYTE, (byte) 1));
        inv.setResult(vorschau);
    }

    private static boolean istVorschau(ItemStack item) {
        return item != null && !item.isEmpty() && item.getPersistentDataContainer().has(VORSCHAU);
    }

    /** Das Ergebnisfeld gehört zu keinem echten Rezept, also nehmen wir das Herausnehmen selbst in die Hand. */
    @EventHandler(priority = EventPriority.HIGH)
    public void nehmen(InventoryClickEvent e) {
        if (!(e.getClickedInventory() instanceof CraftingInventory inv) || inv.getType() != InventoryType.CRAFTING) return;
        if (e.getSlotType() != InventoryType.SlotType.RESULT || !istVorschau(e.getCurrentItem())) return;
        e.setCancelled(true);
        if (!(e.getWhoClicked() instanceof Player p)) return;
        ItemStack item = einzeln(inv);
        if (!geeignet(item)) {
            inv.setResult(null);
            return;
        }
        boolean insInventar = e.getClick() == ClickType.SHIFT_LEFT || e.getClick() == ClickType.SHIFT_RIGHT;
        ItemStack cursor = p.getItemOnCursor();
        if (!insInventar && cursor != null && !cursor.isEmpty()) return; // Hand voll: nichts tun, wie bei Vanilla

        ItemStack ergebnis = item.clone();
        Enchantment ench = wuerfle(ergebnis);
        if (ench == null) return;
        inv.setMatrix(new ItemStack[inv.getMatrix().length]);
        inv.setResult(null);
        if (insInventar) {
            p.getInventory().addItem(ergebnis).values().forEach(rest -> p.getWorld().dropItem(p.getLocation(), rest));
        } else {
            p.setItemOnCursor(ergebnis);
        }
        int stufe = ergebnis.getEnchantmentLevel(ench);
        boolean maximal = stufe >= ench.getMaxLevel();
        p.playSound(p.getLocation(), Sound.BLOCK_ENCHANTMENT_TABLE_USE, 1f, maximal ? 1.4f : 1f);
        if (maximal) p.playSound(p.getLocation(), Sound.ENTITY_PLAYER_LEVELUP, 0.6f, 1.6f);
        p.sendActionBar(Component.text("✦ ", NamedTextColor.LIGHT_PURPLE).append(ench.displayName(stufe).color(NamedTextColor.AQUA))
            .append(Component.text(maximal ? " – Höchststufe!" : "", NamedTextColor.GOLD)));
        Bukkit.getScheduler().runTask(plugin, p::updateInventory);
    }

    /** Setzt eine zufällige passende Verzauberung in zufälliger Stufe (höhere Stufen etwas seltener). */
    static Enchantment wuerfle(ItemStack item) {
        List<Enchantment> moeglich = Verzaubern.passende(item);
        if (moeglich.isEmpty()) return null;
        ThreadLocalRandom r = ThreadLocalRandom.current();
        Enchantment ench = moeglich.get(r.nextInt(moeglich.size()));
        int max = ench.getMaxLevel();
        // Jede Stufe ab 2 mit 60 % Chance: Stufe 1 bleibt häufig, die Höchststufe ist ein kleiner Glücksfall
        int stufe = 1;
        while (stufe < max && r.nextDouble() < 0.6) stufe++;
        item.addEnchantment(ench, stufe);
        return ench;
    }
}
