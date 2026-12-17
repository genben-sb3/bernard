package dev.bernard.server;

import io.papermc.paper.datacomponent.DataComponentTypes;
import io.papermc.paper.datacomponent.item.ItemLore;
import java.util.ArrayList;
import java.util.List;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;
import net.kyori.adventure.text.format.TextDecoration;
import org.bukkit.Bukkit;
import org.bukkit.Material;
import org.bukkit.command.Command;
import org.bukkit.command.CommandExecutor;
import org.bukkit.command.CommandSender;
import org.bukkit.entity.Player;
import org.bukkit.entity.Villager;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.bukkit.event.inventory.InventoryClickEvent;
import org.bukkit.event.inventory.InventoryDragEvent;
import org.bukkit.event.player.PlayerInteractEntityEvent;
import org.bukkit.inventory.Inventory;
import org.bukkit.inventory.InventoryHolder;
import org.bukkit.inventory.ItemStack;

/**
 * Der Markt: ein Fenster mit allen Waren der Preisliste, nach Seiten. Linksklick kauft, Rechtsklick verkauft,
 * mit Shift jeweils das Vierfache. Öffnen: /markt oder Rechtsklick auf den Händler „Markt“ am Spawn.
 */
final class Markt implements Listener, CommandExecutor {

    static final String HAENDLER_NAME = "Markt";
    private static final int PRO_SEITE = 45;

    private final Geld geld;
    private Bauwerke bauwerke;

    Markt(Geld geld) {
        this.geld = geld;
    }

    void bauwerke(Bauwerke b) {
        this.bauwerke = b;
    }

    /** Was im Markt steht: zuerst die Bauwerke, dann die Waren. */
    private List<Object> angebot() {
        List<Object> alles = new ArrayList<>();
        if (bauwerke != null) for (Bauwerke.Bauwerk b : Bauwerke.ANGEBOT) if (bauwerke.vorhanden(b)) alles.add(b);
        alles.addAll(Preisliste.WAREN);
        return alles;
    }

    private static final class Fenster implements InventoryHolder {
        final int seite;
        Inventory inventar;

        Fenster(int seite) {
            this.seite = seite;
        }

        @Override
        public Inventory getInventory() {
            return inventar;
        }
    }

    int seiten() {
        return (angebot().size() + PRO_SEITE - 1) / PRO_SEITE;
    }

    void oeffne(Player p, int seite) {
        Fenster f = new Fenster(seite);
        Inventory inv = Bukkit.createInventory(f, 54, Component.text("Markt – Seite " + (seite + 1) + "/" + seiten()));
        f.inventar = inv;
        List<Object> alles = angebot();
        for (int i = 0; i < PRO_SEITE && seite * PRO_SEITE + i < alles.size(); i++) {
            Object a = alles.get(seite * PRO_SEITE + i);
            inv.setItem(i, a instanceof Bauwerke.Bauwerk b ? anzeige(b) : anzeige((Preisliste.Ware) a));
        }
        inv.setItem(45, knopf(Material.ARROW, "« Zurück"));
        inv.setItem(49, knopf(Material.GOLD_INGOT, "Dein Geld: " + Geld.muenzen(geld.stand(p.getUniqueId()))));
        inv.setItem(53, knopf(Material.ARROW, "Weiter »"));
        p.openInventory(inv);
    }

    private static ItemStack knopf(Material m, String text) {
        ItemStack k = ItemStack.of(m);
        k.setData(DataComponentTypes.ITEM_NAME, Component.text(text, NamedTextColor.YELLOW));
        return k;
    }

    /** Bauwerk im Markt: gut erkennbar (leuchtet, lila Name), beim Drüberfahren steht, was es macht und kostet. */
    private ItemStack anzeige(Bauwerke.Bauwerk b) {
        ItemStack i = ItemStack.of(b.symbol());
        i.setData(DataComponentTypes.ITEM_NAME, Component.text("Bauwerk: " + b.name(), NamedTextColor.LIGHT_PURPLE, TextDecoration.BOLD));
        i.setData(DataComponentTypes.ENCHANTMENT_GLINT_OVERRIDE, true);
        List<Component> zeilen = new ArrayList<>();
        for (String z : b.beschreibung()) zeilen.add(Component.text(bauwerke.beschreibungsZeile(z), NamedTextColor.GRAY).decoration(TextDecoration.ITALIC, false));
        zeilen.add(Component.empty());
        zeilen.add(Component.text("Preis: " + Geld.muenzen(b.preis()), NamedTextColor.GOLD, TextDecoration.BOLD).decoration(TextDecoration.ITALIC, false));
        zeilen.add(Component.text("Linksklick: Bauplan kaufen", NamedTextColor.GREEN).decoration(TextDecoration.ITALIC, false));
        i.setData(DataComponentTypes.LORE, ItemLore.lore(zeilen));
        return i;
    }

    private static ItemStack anzeige(Preisliste.Ware w) {
        ItemStack i = ItemStack.of(Material.valueOf(w.material()), w.menge());
        List<Component> zeilen = new ArrayList<>();
        zeilen.add(Component.text(w.kategorie(), NamedTextColor.DARK_GRAY).decoration(TextDecoration.ITALIC, false));
        if (w.kaufen() > 0) zeilen.add(Component.text("Linksklick: kaufen für " + Geld.muenzen(w.kaufen()), NamedTextColor.GREEN).decoration(TextDecoration.ITALIC, false));
        if (w.verkaufen() > 0) zeilen.add(Component.text("Rechtsklick: verkaufen für " + Geld.muenzen(w.verkaufen()), NamedTextColor.GOLD).decoration(TextDecoration.ITALIC, false));
        zeilen.add(Component.text("Mit Shift: 4×", NamedTextColor.GRAY).decoration(TextDecoration.ITALIC, false));
        i.setData(DataComponentTypes.LORE, ItemLore.lore(zeilen));
        return i;
    }

    @EventHandler
    public void klick(InventoryClickEvent e) {
        if (!(e.getView().getTopInventory().getHolder() instanceof Fenster f) || !(e.getWhoClicked() instanceof Player p)) return;
        e.setCancelled(true);
        if (e.getClickedInventory() != e.getView().getTopInventory()) return;
        int slot = e.getSlot();
        if (slot == 45 && f.seite > 0) oeffne(p, f.seite - 1);
        else if (slot == 53 && f.seite + 1 < seiten()) oeffne(p, f.seite + 1);
        if (slot >= PRO_SEITE) return;
        int index = f.seite * PRO_SEITE + slot;
        List<Object> alles = angebot();
        if (index >= alles.size()) return;
        if (alles.get(index) instanceof Bauwerke.Bauwerk b) {
            if (e.isLeftClick()) kaufe(p, b);
            e.getView().getTopInventory().setItem(49, knopf(Material.GOLD_INGOT, "Dein Geld: " + Geld.muenzen(geld.stand(p.getUniqueId()))));
            return;
        }
        Preisliste.Ware w = (Preisliste.Ware) alles.get(index);
        int mal = e.isShiftClick() ? 4 : 1;
        if (e.isLeftClick()) kaufe(p, w, mal);
        else if (e.isRightClick()) verkaufe(p, w, mal);
        e.getView().getTopInventory().setItem(49, knopf(Material.GOLD_INGOT, "Dein Geld: " + Geld.muenzen(geld.stand(p.getUniqueId()))));
    }

    @EventHandler
    public void ziehen(InventoryDragEvent e) {
        if (e.getView().getTopInventory().getHolder() instanceof Fenster) e.setCancelled(true);
    }

    void kaufe(Player p, Bauwerke.Bauwerk b) {
        if (p.getInventory().firstEmpty() < 0) {
            Reise.sag(p, "Dein Inventar ist zu voll.", false);
            return;
        }
        if (!geld.abbuchen(p.getUniqueId(), b.preis())) {
            Reise.sag(p, b.name() + " kostet " + Geld.muenzen(b.preis()) + ", du hast " + Geld.muenzen(geld.stand(p.getUniqueId())) + ".", false);
            return;
        }
        p.getInventory().addItem(bauwerke.bauplan(b));
        Reise.sag(p, "Bauplan „" + b.name() + "“ gekauft! Rechtsklick auf den Boden zeigt, wo es hinkommt.", true);
    }

    void kaufe(Player p, Preisliste.Ware w, int mal) {
        if (w.kaufen() <= 0) return;
        long preis = w.kaufen() * mal;
        Material m = Material.valueOf(w.material());
        int anzahl = w.menge() * mal;
        if (!platzFuer(p, m, anzahl)) {
            Reise.sag(p, "Dein Inventar ist zu voll.", false);
            return;
        }
        if (!geld.abbuchen(p.getUniqueId(), preis)) {
            Reise.sag(p, "Das kostet " + Geld.muenzen(preis) + ", du hast " + Geld.muenzen(geld.stand(p.getUniqueId())) + ".", false);
            return;
        }
        p.getInventory().addItem(ItemStack.of(m, anzahl));
        p.sendActionBar(Component.text(anzahl + "× " + m.name().toLowerCase() + " gekauft für " + Geld.muenzen(preis), NamedTextColor.GREEN));
    }

    void verkaufe(Player p, Preisliste.Ware w, int mal) {
        if (w.verkaufen() <= 0) return;
        Material m = Material.valueOf(w.material());
        int anzahl = w.menge() * mal;
        // nur unveränderte Items (keine verzauberten, umbenannten, beschädigten …)
        int vorhanden = 0;
        for (ItemStack i : p.getInventory().getStorageContents()) if (i != null && i.isSimilar(ItemStack.of(m))) vorhanden += i.getAmount();
        if (vorhanden < anzahl) {
            Reise.sag(p, "Du brauchst " + anzahl + "× " + m.name().toLowerCase() + " (hast " + vorhanden + ").", false);
            return;
        }
        p.getInventory().removeItem(ItemStack.of(m, anzahl));
        long erloes = w.verkaufen() * mal;
        geld.gutschreiben(p.getUniqueId(), erloes);
        p.sendActionBar(Component.text(anzahl + "× " + m.name().toLowerCase() + " verkauft für " + Geld.muenzen(erloes), NamedTextColor.GOLD));
    }

    private static boolean platzFuer(Player p, Material m, int anzahl) {
        int frei = 0;
        for (ItemStack i : p.getInventory().getStorageContents()) {
            if (i == null || i.isEmpty()) frei += m.getMaxStackSize();
            else if (i.isSimilar(ItemStack.of(m))) frei += m.getMaxStackSize() - i.getAmount();
        }
        return frei >= anzahl;
    }

    @EventHandler(ignoreCancelled = true)
    public void haendler(PlayerInteractEntityEvent e) {
        if (e.getRightClicked() instanceof Villager v && v.customName() != null
            && HAENDLER_NAME.equals(net.kyori.adventure.text.serializer.plain.PlainTextComponentSerializer.plainText().serialize(v.customName()))) {
            e.setCancelled(true);
            oeffne(e.getPlayer(), 0);
        }
    }

    @Override
    public boolean onCommand(CommandSender sender, Command command, String label, String[] args) {
        if (sender instanceof Player p) oeffne(p, 0);
        return true;
    }
}
