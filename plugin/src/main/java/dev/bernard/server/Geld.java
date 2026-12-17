package dev.bernard.server;

import io.papermc.paper.datacomponent.DataComponentTypes;
import java.io.File;
import java.io.IOException;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;
import org.bukkit.Bukkit;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.NamespacedKey;
import org.bukkit.OfflinePlayer;
import org.bukkit.command.Command;
import org.bukkit.command.CommandExecutor;
import org.bukkit.command.CommandSender;
import org.bukkit.configuration.file.YamlConfiguration;
import org.bukkit.entity.Item;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.bukkit.event.block.Action;
import org.bukkit.event.entity.EntityPickupItemEvent;
import org.bukkit.event.inventory.InventoryPickupItemEvent;
import org.bukkit.event.player.PlayerInteractEvent;
import org.bukkit.inventory.ItemStack;
import org.bukkit.persistence.PersistentDataType;
import org.bukkit.plugin.Plugin;

/**
 * Münzen: Kontostand pro Spieler (geld.yml). Beim Tod fällt ein Teil als Münzbeutel auf den Boden; wer ihn aufhebt,
 * bekommt das Geld gutgeschrieben. /geld zeigt den Stand, /zahlen &lt;spieler&gt; &lt;betrag&gt; überweist.
 */
final class Geld implements Listener, CommandExecutor {

    static final NamespacedKey WERT = new NamespacedKey("bernard", "muenzen");

    private final Plugin plugin;
    private final File datei;
    private final Map<UUID, Long> konten = new HashMap<>();
    private final long startguthaben;

    Geld(Plugin plugin, long startguthaben) {
        this.plugin = plugin;
        this.startguthaben = startguthaben;
        this.datei = new File(plugin.getDataFolder(), "geld.yml");
        YamlConfiguration daten = YamlConfiguration.loadConfiguration(datei);
        for (String id : daten.getKeys(false)) konten.put(UUID.fromString(id), daten.getLong(id));
    }

    long stand(UUID id) {
        return konten.computeIfAbsent(id, k -> startguthaben);
    }

    void gutschreiben(UUID id, long betrag) {
        konten.put(id, stand(id) + betrag);
        speichere();
    }

    /** Zieht ab, wenn genug da ist. */
    boolean abbuchen(UUID id, long betrag) {
        if (betrag < 0 || stand(id) < betrag) return false;
        konten.put(id, stand(id) - betrag);
        speichere();
        return true;
    }

    void speichere() {
        YamlConfiguration daten = new YamlConfiguration();
        konten.forEach((id, betrag) -> daten.set(id.toString(), betrag));
        try {
            daten.save(datei);
        } catch (IOException e) {
            plugin.getLogger().warning("geld.yml nicht gespeichert: " + e.getMessage());
        }
    }

    static String muenzen(long betrag) {
        return betrag + (betrag == 1 ? " Münze" : " Münzen");
    }

    static ItemStack beutel(long betrag) {
        ItemStack b = ItemStack.of(Material.GOLD_NUGGET);
        b.setData(DataComponentTypes.ITEM_NAME, Component.text("Münzbeutel: " + muenzen(betrag), NamedTextColor.GOLD));
        b.setData(DataComponentTypes.MAX_STACK_SIZE, 1);
        b.editPersistentDataContainer(pdc -> pdc.set(WERT, PersistentDataType.LONG, betrag));
        return b;
    }

    static long wert(ItemStack item) {
        if (item == null || item.isEmpty()) return 0;
        Long w = item.getPersistentDataContainer().get(WERT, PersistentDataType.LONG);
        return w == null ? 0 : w;
    }

    void lasseFallen(Location ort, long betrag) {
        if (betrag > 0) ort.getWorld().dropItemNaturally(ort, beutel(betrag));
    }

    @EventHandler(ignoreCancelled = true)
    public void aufheben(EntityPickupItemEvent e) {
        long w = wert(e.getItem().getItemStack());
        if (w <= 0 || !(e.getEntity() instanceof Player p)) return;
        e.setCancelled(true);
        e.getItem().remove();
        gutschreiben(p.getUniqueId(), w);
        p.sendActionBar(Component.text("+" + muenzen(w) + " (jetzt " + stand(p.getUniqueId()) + ")", NamedTextColor.GOLD));
    }

    @EventHandler(ignoreCancelled = true)
    public void trichter(InventoryPickupItemEvent e) {
        if (wert(e.getItem().getItemStack()) > 0) e.setCancelled(true); // Münzbeutel nur für Spieler
    }

    /** Ein Beutel im Inventar (z. B. aus einer Kiste) lässt sich per Rechtsklick einlösen. */
    @EventHandler
    public void einloesen(PlayerInteractEvent e) {
        if (e.getAction() != Action.RIGHT_CLICK_AIR && e.getAction() != Action.RIGHT_CLICK_BLOCK || e.getItem() == null) return;
        long w = wert(e.getItem());
        if (w <= 0) return;
        e.setCancelled(true);
        e.getItem().setAmount(0);
        gutschreiben(e.getPlayer().getUniqueId(), w);
        e.getPlayer().sendActionBar(Component.text("+" + muenzen(w), NamedTextColor.GOLD));
    }

    @Override
    public boolean onCommand(CommandSender sender, Command command, String label, String[] args) {
        if (command.getName().equals("geld")) {
            if (args.length == 3 && sender.isOp() && List.of("geben", "nehmen", "setzen").contains(args[0].toLowerCase())) {
                OfflinePlayer o = Bukkit.getOfflinePlayer(args[1]);
                long betrag;
                try {
                    betrag = Long.parseLong(args[2]);
                } catch (NumberFormatException e) {
                    betrag = -1;
                }
                if (betrag < 0 || !o.hasPlayedBefore() && !o.isOnline()) {
                    sender.sendMessage(Component.text("/geld geben|nehmen|setzen <spieler, der schon mal da war> <betrag ≥ 0>", NamedTextColor.RED));
                    return true;
                }
                switch (args[0].toLowerCase()) {
                    case "geben" -> gutschreiben(o.getUniqueId(), betrag);
                    case "nehmen" -> konten.put(o.getUniqueId(), Math.max(0, stand(o.getUniqueId()) - betrag));
                    default -> konten.put(o.getUniqueId(), betrag);
                }
                speichere();
                sender.sendMessage(Component.text(args[1] + " hat jetzt " + muenzen(stand(o.getUniqueId())) + ".", NamedTextColor.GOLD));
                if (o.getPlayer() != null && o.getPlayer() != sender) o.getPlayer().sendActionBar(Component.text("Dein Kontostand: " + muenzen(stand(o.getUniqueId())), NamedTextColor.GOLD));
                return true;
            }
            if (args.length == 1 && sender.isOp()) {
                OfflinePlayer o = Bukkit.getOfflinePlayer(args[0]);
                sender.sendMessage(Component.text(args[0] + ": " + muenzen(stand(o.getUniqueId())), NamedTextColor.GOLD));
            } else if (sender instanceof Player p) {
                p.sendMessage(Component.text("Du hast " + muenzen(stand(p.getUniqueId())) + ".", NamedTextColor.GOLD));
            }
            return true;
        }
        // /zahlen <spieler> <betrag>
        if (!(sender instanceof Player p) || args.length != 2) {
            sender.sendMessage(Component.text("/zahlen <spieler> <betrag>", NamedTextColor.RED));
            return true;
        }
        Player an = Bukkit.getPlayerExact(args[0]);
        long betrag;
        try {
            betrag = Long.parseLong(args[1]);
        } catch (NumberFormatException e) {
            betrag = -1;
        }
        if (an == null || an == p || betrag <= 0) {
            Reise.sag(p, "So geht's: /zahlen <spieler, der online ist> <betrag größer 0>", false);
        } else if (!abbuchen(p.getUniqueId(), betrag)) {
            Reise.sag(p, "Dafür reicht dein Geld nicht (" + muenzen(stand(p.getUniqueId())) + ").", false);
        } else {
            gutschreiben(an.getUniqueId(), betrag);
            Reise.sag(p, muenzen(betrag) + " an " + an.getName() + " überwiesen.", true);
            Reise.sag(an, p.getName() + " hat dir " + muenzen(betrag) + " geschickt.", true);
        }
        return true;
    }
}
