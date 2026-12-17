package dev.bernard.server;

import io.papermc.paper.datacomponent.DataComponentTypes;
import io.papermc.paper.registry.RegistryAccess;
import io.papermc.paper.registry.RegistryKey;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;
import org.bukkit.Bukkit;
import org.bukkit.Material;
import org.bukkit.command.Command;
import org.bukkit.command.CommandExecutor;
import org.bukkit.command.CommandSender;
import org.bukkit.enchantments.Enchantment;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.bukkit.event.inventory.InventoryClickEvent;
import org.bukkit.event.inventory.InventoryDragEvent;
import org.bukkit.inventory.Inventory;
import org.bukkit.inventory.InventoryHolder;
import org.bukkit.inventory.ItemStack;

/**
 * /verzaubern: Verzaubern ist gratis und geht überall. Das Fenster zeigt alle Verzauberungen, die zum Item in der Hand
 * passen (ohne Flüche, ohne solche, die sich mit vorhandenen beißen). Ein Klick setzt die höchste Stufe.
 */
final class Verzaubern implements Listener, CommandExecutor {

    private static final class Fenster implements InventoryHolder {
        final List<Enchantment> angebot = new ArrayList<>();
        Inventory inventar;

        @Override
        public Inventory getInventory() {
            return inventar;
        }
    }

    static List<Enchantment> passende(ItemStack item) {
        List<Enchantment> liste = new ArrayList<>();
        for (Enchantment ench : RegistryAccess.registryAccess().getRegistry(RegistryKey.ENCHANTMENT)) {
            if (ench.isCursed() || !ench.canEnchantItem(item)) continue;
            if (item.getEnchantmentLevel(ench) >= ench.getMaxLevel()) continue;
            boolean beisst = item.getEnchantments().keySet().stream().anyMatch(v -> !v.equals(ench) && v.conflictsWith(ench));
            if (!beisst) liste.add(ench);
        }
        liste.sort(Comparator.comparing(en -> en.getKey().getKey()));
        return liste;
    }

    void oeffne(Player p) {
        ItemStack hand = p.getInventory().getItemInMainHand();
        if (hand.isEmpty() || hand.getType() == Material.BOOK) {
            Reise.sag(p, "Nimm das Item, das du verzaubern willst, in die Hand.", false);
            return;
        }
        Fenster f = new Fenster();
        f.angebot.addAll(passende(hand));
        if (f.angebot.isEmpty()) {
            Reise.sag(p, "Für dieses Item gibt es nichts (mehr) zu verzaubern.", false);
            return;
        }
        Inventory inv = Bukkit.createInventory(f, 54, Component.text("Verzaubern (gratis)"));
        f.inventar = inv;
        for (int i = 0; i < f.angebot.size() && i < 54; i++) {
            Enchantment ench = f.angebot.get(i);
            ItemStack buch = ItemStack.of(Material.ENCHANTED_BOOK);
            buch.setData(DataComponentTypes.ITEM_NAME, ench.displayName(ench.getMaxLevel()).color(NamedTextColor.AQUA));
            inv.setItem(i, buch);
        }
        p.openInventory(inv);
    }

    @EventHandler
    public void klick(InventoryClickEvent e) {
        if (!(e.getView().getTopInventory().getHolder() instanceof Fenster f) || !(e.getWhoClicked() instanceof Player p)) return;
        e.setCancelled(true);
        if (e.getClickedInventory() != e.getView().getTopInventory() || e.getSlot() >= f.angebot.size()) return;
        Enchantment ench = f.angebot.get(e.getSlot());
        ItemStack hand = p.getInventory().getItemInMainHand();
        if (hand.isEmpty() || !passende(hand).contains(ench)) {
            p.closeInventory();
            return;
        }
        hand.addEnchantment(ench, ench.getMaxLevel());
        p.sendActionBar(ench.displayName(ench.getMaxLevel()).color(NamedTextColor.AQUA).append(Component.text(" hinzugefügt", NamedTextColor.GRAY)));
        oeffne(p); // aktualisieren: was sich jetzt beißt, verschwindet
    }

    @EventHandler
    public void ziehen(InventoryDragEvent e) {
        if (e.getView().getTopInventory().getHolder() instanceof Fenster) e.setCancelled(true);
    }

    @Override
    public boolean onCommand(CommandSender sender, Command command, String label, String[] args) {
        if (sender instanceof Player p) oeffne(p);
        return true;
    }
}
