package dev.bernard.server;

import io.papermc.paper.datacomponent.DataComponentTypes;
import io.papermc.paper.datacomponent.item.ItemLore;
import java.io.File;
import java.io.IOException;
import java.io.InputStream;
import java.nio.file.Files;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Random;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;
import net.kyori.adventure.text.format.TextDecoration;
import org.bukkit.Bukkit;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.NamespacedKey;
import org.bukkit.Particle;
import org.bukkit.Sound;
import org.bukkit.World;
import org.bukkit.block.Block;
import org.bukkit.block.structure.Mirror;
import org.bukkit.block.structure.StructureRotation;
import org.bukkit.command.Command;
import org.bukkit.command.CommandExecutor;
import org.bukkit.command.CommandSender;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.bukkit.event.block.Action;
import org.bukkit.event.player.PlayerInteractEvent;
import org.bukkit.inventory.ItemStack;
import org.bukkit.persistence.PersistentDataType;
import org.bukkit.plugin.Plugin;
import org.bukkit.structure.Structure;
import org.bukkit.util.BlockVector;

/**
 * Fertige Bauwerke zum Kaufen. Ein Bauwerk ist eine gespeicherte Minecraft-Struktur (bauwerke/&lt;id&gt;.nbt). Im Markt
 * kauft man einen Bauplan; Rechtsklick mit dem Bauplan zeigt den Umriss, Schleichen + Rechtsklick baut es.
 * Gebaut wird nur auf freiem Platz, nicht am Spawn und nicht auf fremden Grundstücken.
 * OPs: /bauwerk speichern &lt;id&gt; x1 y1 z1 x2 y2 z2 [welt], /bauwerk geben &lt;id&gt; [spieler], /bauwerk liste.
 */
final class Bauwerke implements Listener, CommandExecutor {

    record Bauwerk(String id, String name, Material symbol, long preis, List<String> beschreibung) {
    }

    static final NamespacedKey PLAN = new NamespacedKey("bernard", "bauplan");

    /** Was es zu kaufen gibt. Die Struktur selbst liegt in bauwerke/<id>.nbt. Farmen kommen hier hinzu, sobald sie getestet sind. */
    static final List<Bauwerk> ANGEBOT = List.of();

    private final Plugin plugin;
    private final File ordner;
    private final Spawnzone spawn;
    private final Map<String, Structure> strukturen = new LinkedHashMap<>();

    Bauwerke(Plugin plugin, Spawnzone spawn) {
        this.plugin = plugin;
        this.spawn = spawn;
        this.ordner = new File(plugin.getDataFolder(), "bauwerke");
        ordner.mkdirs();
        for (Bauwerk b : ANGEBOT) {
            File datei = new File(ordner, b.id() + ".nbt");
            if (!datei.exists()) { // mitgelieferte Struktur aus dem Plugin auspacken
                try (InputStream in = plugin.getResource("bauwerke/" + b.id() + ".nbt")) {
                    if (in != null) Files.copy(in, datei.toPath());
                } catch (IOException e) {
                    plugin.getLogger().warning("Bauwerk " + b.id() + " nicht ausgepackt: " + e.getMessage());
                }
            }
            lade(b.id());
        }
        plugin.getLogger().info("Bauwerke geladen: " + strukturen.keySet());
    }

    private void lade(String id) {
        File datei = new File(ordner, id + ".nbt");
        if (!datei.exists()) return;
        try {
            strukturen.put(id, Bukkit.getStructureManager().loadStructure(datei));
        } catch (IOException e) {
            plugin.getLogger().warning("Bauwerk " + id + " nicht lesbar: " + e.getMessage());
        }
    }

    boolean vorhanden(Bauwerk b) {
        return strukturen.containsKey(b.id());
    }

    String beschreibungsZeile(String zeile) {
        return zeile;
    }

    ItemStack bauplan(Bauwerk b) {
        ItemStack plan = ItemStack.of(b.symbol());
        plan.setData(DataComponentTypes.ITEM_NAME, Component.text("Bauplan: " + b.name(), NamedTextColor.LIGHT_PURPLE));
        plan.setData(DataComponentTypes.ENCHANTMENT_GLINT_OVERRIDE, true);
        plan.setData(DataComponentTypes.MAX_STACK_SIZE, 1);
        List<Component> zeilen = new ArrayList<>();
        for (String z : b.beschreibung()) zeilen.add(Component.text(beschreibungsZeile(z), NamedTextColor.GRAY).decoration(TextDecoration.ITALIC, false));
        zeilen.add(Component.text("Rechtsklick: Umriss zeigen", NamedTextColor.YELLOW).decoration(TextDecoration.ITALIC, false));
        zeilen.add(Component.text("Schleichen + Rechtsklick: bauen", NamedTextColor.YELLOW).decoration(TextDecoration.ITALIC, false));
        plan.setData(DataComponentTypes.LORE, ItemLore.lore(zeilen));
        plan.editPersistentDataContainer(pdc -> pdc.set(PLAN, PersistentDataType.STRING, b.id()));
        return plan;
    }

    static String planVon(ItemStack item) {
        return item == null || item.isEmpty() ? null : item.getPersistentDataContainer().get(PLAN, PersistentDataType.STRING);
    }

    /** Wo das Bauwerk hinkäme: Ecke unten-Nord-West, mittig über dem angeklickten Block. */
    private static Location ursprung(Block geklickt, BlockVector groesse) {
        return geklickt.getRelative(0, 1, 0).getLocation().subtract(groesse.getBlockX() / 2, 0, groesse.getBlockZ() / 2);
    }

    /** null = man darf hier bauen, sonst der Grund. */
    private String pruefe(Player p, Location u, BlockVector g) {
        World w = u.getWorld();
        for (int x = 0; x < g.getBlockX(); x++) {
            for (int z = 0; z < g.getBlockZ(); z++) {
                Location ecke = u.clone().add(x, 0, z);
                if (spawn != null && spawn.drin(ecke)) return "Am Spawn kann man nicht bauen.";
                if (fremdesGrundstueck(p, ecke)) return "Das ist das Grundstück von jemand anderem.";
                for (int y = 0; y < g.getBlockY(); y++) {
                    Block b = w.getBlockAt(u.getBlockX() + x, u.getBlockY() + y, u.getBlockZ() + z);
                    if (!b.isReplaceable()) return "Hier ist nicht genug Platz (" + b.getType().name().toLowerCase() + " bei " + b.getX() + " " + b.getY() + " " + b.getZ() + ").";
                }
            }
        }
        return null;
    }

    private static boolean fremdesGrundstueck(Player p, Location ort) {
        if (Bukkit.getPluginManager().getPlugin("GriefPrevention") == null) return false;
        try {
            var claim = me.ryanhamshire.GriefPrevention.GriefPrevention.instance.dataStore.getClaimAt(ort, true, null);
            return claim != null && !p.getUniqueId().equals(claim.getOwnerID());
        } catch (LinkageError e) {
            return false;
        }
    }

    private void zeigeUmriss(Player p, Location u, BlockVector g, boolean ok) {
        Particle.DustOptions farbe = new Particle.DustOptions(ok ? org.bukkit.Color.LIME : org.bukkit.Color.RED, 1.2f);
        for (int t = 0; t < 5; t++) {
            Bukkit.getScheduler().runTaskLater(plugin, () -> {
                for (int x = 0; x <= g.getBlockX(); x++) for (int y = 0; y <= g.getBlockY(); y++) for (int z = 0; z <= g.getBlockZ(); z++) {
                    int kanten = (x == 0 || x == g.getBlockX() ? 1 : 0) + (y == 0 || y == g.getBlockY() ? 1 : 0) + (z == 0 || z == g.getBlockZ() ? 1 : 0);
                    if (kanten >= 2) p.spawnParticle(Particle.DUST, u.clone().add(x, y, z), 1, 0, 0, 0, 0, farbe);
                }
            }, t * 20L);
        }
    }

    @EventHandler
    public void benutzen(PlayerInteractEvent e) {
        String id = planVon(e.getItem());
        if (id == null || e.getAction() != Action.RIGHT_CLICK_BLOCK || e.getClickedBlock() == null) return;
        e.setCancelled(true);
        Player p = e.getPlayer();
        Structure s = strukturen.get(id);
        if (s == null) {
            Reise.sag(p, "Dieses Bauwerk ist gerade nicht verfügbar.", false);
            return;
        }
        Location u = ursprung(e.getClickedBlock(), s.getSize());
        String nein = pruefe(p, u, s.getSize());
        if (!p.isSneaking()) {
            zeigeUmriss(p, u, s.getSize(), nein == null);
            Reise.sag(p, nein == null ? "Passt! Schleichen + Rechtsklick zum Bauen." : nein, nein == null);
            return;
        }
        if (nein != null) {
            zeigeUmriss(p, u, s.getSize(), false);
            Reise.sag(p, nein, false);
            return;
        }
        s.place(u, false, StructureRotation.NONE, Mirror.NONE, 0, 1f, new Random());
        e.getItem().setAmount(e.getItem().getAmount() - 1);
        p.getWorld().playSound(u, Sound.BLOCK_ANVIL_USE, 1f, 1.2f);
        p.getWorld().spawnParticle(Particle.HAPPY_VILLAGER, u.clone().add(s.getSize().getX() / 2, 1, s.getSize().getZ() / 2), 40, 2, 1, 2);
        Reise.sag(p, "Gebaut! Viel Spaß damit.", true);
        plugin.getLogger().info(p.getName() + " hat " + id + " gebaut bei " + u.getBlockX() + " " + u.getBlockY() + " " + u.getBlockZ());
    }

    @Override
    public boolean onCommand(CommandSender sender, Command command, String label, String[] args) {
        if (!sender.isOp()) {
            sender.sendMessage(Component.text("Nur für OPs.", NamedTextColor.RED));
            return true;
        }
        if (args.length >= 7 && args[0].equalsIgnoreCase("speichern")) {
            World w = args.length >= 8 ? Bukkit.getWorld(args[7]) : sender instanceof Player p ? p.getWorld() : Bukkit.getWorlds().get(0);
            try {
                int[] k = new int[6];
                for (int i = 0; i < 6; i++) k[i] = Integer.parseInt(args[2 + i]);
                Structure s = Bukkit.getStructureManager().createStructure();
                s.fill(new Location(w, Math.min(k[0], k[3]), Math.min(k[1], k[4]), Math.min(k[2], k[5])),
                    new Location(w, Math.max(k[0], k[3]) + 1, Math.max(k[1], k[4]) + 1, Math.max(k[2], k[5]) + 1), false);
                Bukkit.getStructureManager().saveStructure(new File(ordner, args[1] + ".nbt"), s);
                strukturen.put(args[1], s);
                sender.sendMessage(Component.text("Gespeichert: " + args[1] + " (" + s.getSize() + ") in " + ordner.getName() + "/", NamedTextColor.GREEN));
            } catch (NumberFormatException | IOException ex) {
                sender.sendMessage(Component.text("Fehler: " + ex.getMessage(), NamedTextColor.RED));
            }
            return true;
        }
        if (args.length >= 2 && args[0].equalsIgnoreCase("geben")) {
            Bauwerk b = ANGEBOT.stream().filter(x -> x.id().equals(args[1])).findFirst().orElse(null);
            Player ziel = args.length >= 3 ? Bukkit.getPlayerExact(args[2]) : sender instanceof Player p ? p : null;
            if (b == null || ziel == null) {
                sender.sendMessage(Component.text("/bauwerk geben <id> [spieler]", NamedTextColor.RED));
            } else {
                ziel.getInventory().addItem(bauplan(b));
                sender.sendMessage(Component.text(ziel.getName() + " hat den Bauplan " + b.name() + ".", NamedTextColor.GREEN));
            }
            return true;
        }
        sender.sendMessage(Component.text("Bauwerke: " + strukturen.keySet() + ". /bauwerk speichern <id> x1 y1 z1 x2 y2 z2 [welt] | geben <id> [spieler]", NamedTextColor.YELLOW));
        return true;
    }
}
