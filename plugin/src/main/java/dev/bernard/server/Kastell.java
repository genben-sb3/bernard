package dev.bernard.server;

import io.papermc.paper.datacomponent.DataComponentTypes;
import io.papermc.paper.datacomponent.item.ItemLore;
import java.util.ArrayList;
import java.util.List;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.ThreadLocalRandom;
import java.util.stream.Collectors;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;
import net.kyori.adventure.text.format.TextDecoration;
import org.bukkit.Bukkit;
import org.bukkit.GameMode;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.NamespacedKey;
import org.bukkit.Particle;
import org.bukkit.Sound;
import org.bukkit.World;
import org.bukkit.block.Block;
import org.bukkit.block.Container;
import org.bukkit.command.Command;
import org.bukkit.command.CommandExecutor;
import org.bukkit.command.CommandSender;
import org.bukkit.configuration.ConfigurationSection;
import org.bukkit.enchantments.Enchantment;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.block.Action;
import org.bukkit.event.block.BlockBreakEvent;
import org.bukkit.event.block.BlockBurnEvent;
import org.bukkit.event.block.BlockExplodeEvent;
import org.bukkit.event.block.BlockIgniteEvent;
import org.bukkit.event.block.BlockPistonExtendEvent;
import org.bukkit.event.block.BlockPlaceEvent;
import org.bukkit.event.entity.EntityDamageEvent;
import org.bukkit.event.entity.EntityExplodeEvent;
import org.bukkit.event.entity.EntityToggleGlideEvent;
import org.bukkit.event.player.PlayerBucketEmptyEvent;
import org.bukkit.event.player.PlayerBucketFillEvent;
import org.bukkit.event.player.PlayerInteractEvent;
import org.bukkit.event.player.PlayerMoveEvent;
import org.bukkit.event.player.PlayerTeleportEvent;
import org.bukkit.inventory.EquipmentSlot;
import org.bukkit.inventory.ItemStack;
import org.bukkit.plugin.Plugin;
import org.bukkit.util.BoundingBox;
import org.bukkit.util.Vector;

/**
 * Das Kastell: die Wyvern-Zitadelle über dem Bedrock-Dach des Nethers, das Anwesen der Besitzer (config: kastell.besitzer).
 * <ul>
 * <li>Nur Besitzer kommen hinein und dürfen dort bauen; für alle anderen ist es unzerstörbar und nicht betretbar.</li>
 * <li>Elytra-Sperre: Im Luftraum um das Kastell (Kasten plus Rand) können andere nicht gleiten, Teleports hinein gehen nicht.</li>
 * <li>Geheimer Eingang von unten: Ducken + Rechtsklick auf den Geheimgang-Block im Nether bringt Besitzer hinauf,
 * dasselbe am Rückweg-Block im Kastell wieder hinunter. Andere merken nichts.</li>
 * <li>Kein Fallschaden im Kastell (sonst wäre ein Schritt über die Kante tödlich).</li>
 * </ul>
 * Schnee und Wasser macht das Biom bernard:kastell aus dem Datapack, nicht das Plugin.
 * Befehle (Besitzer und OPs): /kastell | geheimgang | rueckweg | ankunft (setzt auf den Block, den man anschaut, bzw. hier)
 * | schaetze (füllt leere Truhen und Fässer) | info
 */
final class Kastell implements Listener, CommandExecutor {

    private static final int RAND = 96; // so weit um den Kasten herum gilt die Elytra-Sperre

    private final Plugin plugin;

    Kastell(Plugin plugin) {
        this.plugin = plugin;
    }

    private ConfigurationSection c() {
        return plugin.getConfig().getConfigurationSection("kastell");
    }

    static World nether() {
        World w = Bukkit.getWorld(NamespacedKey.minecraft("the_nether"));
        if (w != null) return w;
        for (World x : Bukkit.getWorlds()) if (x.getEnvironment() == World.Environment.NETHER) return x;
        return null;
    }

    private BoundingBox kasten() {
        List<Integer> k = c() == null ? List.of() : c().getIntegerList("kasten");
        return k.size() == 6 ? new BoundingBox(k.get(0), k.get(1), k.get(2), k.get(3) + 1, k.get(4) + 1, k.get(5) + 1) : null;
    }

    private boolean drin(Location o) {
        BoundingBox k = kasten();
        return k != null && o != null && o.getWorld() != null && o.getWorld().equals(nether()) && k.contains(o.toVector());
    }

    /** Luftraum mit Elytra-Sperre: der Kasten plus RAND in alle Richtungen (nach unten nur bis zum Nether-Dach). */
    private boolean imLuftraum(Location o) {
        BoundingBox k = kasten();
        return k != null && o != null && o.getWorld() != null && o.getWorld().equals(nether())
            && k.clone().expand(RAND, 0, RAND, RAND, RAND, RAND).contains(o.toVector());
    }

    private Set<UUID> besitzer() {
        return c() == null ? Set.of() : c().getStringList("besitzer").stream().map(s -> {
            try {
                return UUID.fromString(s.trim());
            } catch (IllegalArgumentException e) {
                return null;
            }
        }).filter(java.util.Objects::nonNull).collect(Collectors.toSet());
    }

    boolean darf(Player p) {
        return besitzer().contains(p.getUniqueId()) || p.isOp() && p.getGameMode() == GameMode.CREATIVE;
    }

    private Location punkt(String pfad) {
        List<Double> k = c() == null ? List.of() : c().getDoubleList(pfad);
        World w = nether();
        if (w == null || k.size() < 3) return null;
        return new Location(w, k.get(0), k.get(1), k.get(2), k.size() > 3 ? k.get(3).floatValue() : 0, 0);
    }

    private Block block(String pfad) {
        Location o = punkt(pfad);
        return o == null ? null : o.getBlock();
    }

    // ---------- Unzerstörbar und nicht betretbar für andere ----------

    @EventHandler(priority = EventPriority.HIGH, ignoreCancelled = true)
    public void abbauen(BlockBreakEvent e) {
        if (drin(e.getBlock().getLocation()) && !darf(e.getPlayer())) e.setCancelled(true);
    }

    @EventHandler(priority = EventPriority.HIGH, ignoreCancelled = true)
    public void setzen(BlockPlaceEvent e) {
        if (drin(e.getBlock().getLocation()) && !darf(e.getPlayer())) e.setCancelled(true);
    }

    @EventHandler(priority = EventPriority.HIGH, ignoreCancelled = true)
    public void eimerLeeren(PlayerBucketEmptyEvent e) {
        if (drin(e.getBlock().getLocation()) && !darf(e.getPlayer())) e.setCancelled(true);
    }

    @EventHandler(priority = EventPriority.HIGH, ignoreCancelled = true)
    public void eimerFuellen(PlayerBucketFillEvent e) {
        if (drin(e.getBlock().getLocation()) && !darf(e.getPlayer())) e.setCancelled(true);
    }

    @EventHandler(ignoreCancelled = true)
    public void explosion(EntityExplodeEvent e) {
        e.blockList().removeIf(b -> drin(b.getLocation()));
    }

    @EventHandler(ignoreCancelled = true)
    public void blockExplosion(BlockExplodeEvent e) {
        e.blockList().removeIf(b -> drin(b.getLocation()));
    }

    @EventHandler(ignoreCancelled = true)
    public void feuer(BlockIgniteEvent e) {
        if (drin(e.getBlock().getLocation()) && !(e.getPlayer() != null && darf(e.getPlayer()))) e.setCancelled(true);
    }

    @EventHandler(ignoreCancelled = true)
    public void brennen(BlockBurnEvent e) {
        if (drin(e.getBlock().getLocation())) e.setCancelled(true);
    }

    @EventHandler(ignoreCancelled = true)
    public void kolben(BlockPistonExtendEvent e) {
        if (!drin(e.getBlock().getLocation()) && e.getBlocks().stream().anyMatch(b -> drin(b.getRelative(e.getDirection()).getLocation()))) e.setCancelled(true);
    }

    @EventHandler(priority = EventPriority.HIGH, ignoreCancelled = true)
    public void bewegen(PlayerMoveEvent e) {
        Player p = e.getPlayer();
        if (p.getGameMode() == GameMode.SPECTATOR || darf(p)) return;
        if (imLuftraum(e.getTo()) && p.isGliding()) {
            p.setGliding(false);
            p.sendActionBar(Component.text("Der Wind des Kastells reißt dich aus dem Gleitflug.", NamedTextColor.DARK_PURPLE));
        }
        if (!drin(e.getFrom()) && drin(e.getTo())) {
            e.setTo(e.getFrom());
            p.setVelocity(e.getFrom().toVector().subtract(e.getTo().toVector()).setY(0).normalize().multiply(0.8).setY(0.3));
            p.sendActionBar(Component.text("Eine unsichtbare Macht hält dich fern.", NamedTextColor.DARK_PURPLE));
        }
    }

    /** Elytra im Luftraum: andere können gar nicht erst losgleiten. */
    @EventHandler(priority = EventPriority.HIGH, ignoreCancelled = true)
    public void gleiten(EntityToggleGlideEvent e) {
        if (e.isGliding() && e.getEntity() instanceof Player p && !darf(p) && imLuftraum(p.getLocation())) e.setCancelled(true);
    }

    /** Hinein-Teleportieren (Enderperle, Turbo-Elytra, Homes …) geht für andere nicht. /tp von OPs schon. */
    @EventHandler(priority = EventPriority.HIGH, ignoreCancelled = true)
    public void teleport(PlayerTeleportEvent e) {
        if (darf(e.getPlayer()) || e.getCause() == PlayerTeleportEvent.TeleportCause.COMMAND) return;
        if (imLuftraum(e.getTo()) && !imLuftraum(e.getFrom()) || drin(e.getTo()) && !drin(e.getFrom())) {
            e.setCancelled(true);
            e.getPlayer().sendActionBar(Component.text("Dorthin kommst du nicht.", NamedTextColor.DARK_PURPLE));
        }
    }

    @EventHandler(priority = EventPriority.HIGH, ignoreCancelled = true)
    public void fallen(EntityDamageEvent e) {
        if (e.getCause() == EntityDamageEvent.DamageCause.FALL && e.getEntity() instanceof Player p && drin(p.getLocation())) e.setCancelled(true);
    }

    // ---------- Geheimer Eingang ----------

    @EventHandler(priority = EventPriority.HIGH)
    public void geheimgang(PlayerInteractEvent e) {
        if (e.getAction() != Action.RIGHT_CLICK_BLOCK || e.getHand() != EquipmentSlot.HAND || e.getClickedBlock() == null) return;
        Block b = e.getClickedBlock();
        boolean hinauf = b.equals(block("geheimgang")), hinab = b.equals(block("rueckweg"));
        if (!hinauf && !hinab) return;
        Player p = e.getPlayer();
        if (!p.isSneaking() || !darf(p)) return; // für andere ein ganz normaler Block
        e.setCancelled(true);
        Location ziel = hinauf ? punkt("ankunft") : b.getLocation().add(0.5, 0, 0.5);
        if (hinab) {
            Block unten = block("geheimgang");
            if (unten == null) return;
            ziel = unten.getLocation().add(0.5, -2, 0.5); // unter den Geheimgang-Block an der Decke
            ziel.setDirection(p.getLocation().getDirection());
        }
        if (ziel == null) {
            Reise.sag(p, "Für das Kastell ist noch keine Ankunft gesetzt: /kastell ankunft", false);
            return;
        }
        p.getWorld().spawnParticle(Particle.REVERSE_PORTAL, p.getLocation().add(0, 1, 0), 80, 0.4, 0.8, 0.4, 0.05);
        p.playSound(p.getLocation(), Sound.BLOCK_BEACON_ACTIVATE, 0.8f, hinauf ? 1.4f : 0.8f);
        p.teleportAsync(ziel, PlayerTeleportEvent.TeleportCause.PLUGIN).thenRun(() -> {
            p.playSound(p.getLocation(), Sound.ENTITY_ENDER_DRAGON_FLAP, 0.6f, 0.8f);
            p.sendActionBar(Component.text(hinauf ? "Willkommen zu Hause, Herr des Nethers." : "Hinab in dein Reich.", NamedTextColor.LIGHT_PURPLE));
        });
    }

    // ---------- Schätze ----------

    private static Enchantment ench(String s) {
        return io.papermc.paper.registry.RegistryAccess.registryAccess().getRegistry(io.papermc.paper.registry.RegistryKey.ENCHANTMENT)
            .getOrThrow(NamespacedKey.minecraft(s));
    }

    private static ItemStack schatz(Material m, String name, String lore, Object... paare) {
        ItemStack i = ItemStack.of(m);
        i.setData(DataComponentTypes.ITEM_NAME, Component.text(name, NamedTextColor.DARK_PURPLE).decorate(TextDecoration.BOLD));
        i.setData(DataComponentTypes.LORE, ItemLore.lore(List.of(Component.text(lore, NamedTextColor.LIGHT_PURPLE).decoration(TextDecoration.ITALIC, true))));
        i.setData(DataComponentTypes.UNBREAKABLE);
        i.setData(DataComponentTypes.RARITY, org.bukkit.inventory.ItemRarity.EPIC);
        for (int k = 0; k < paare.length; k += 2) i.addUnsafeEnchantment(ench((String) paare[k]), (Integer) paare[k + 1]);
        return i;
    }

    /** Die eigenen Items des Kastells: jedes kommt mindestens einmal in eine Truhe. */
    static List<ItemStack> wyvernSchaetze() {
        return List.of(
            schatz(Material.NETHERITE_SWORD, "Wyvern-Klinge", "Geschmiedet im Atem des Drachen",
                "sharpness", 10, "fire_aspect", 3, "looting", 5, "sweeping_edge", 5),
            schatz(Material.ELYTRA, "Drachenschwingen", "Die Flügel des Wyvern, unzerbrechlich"),
            schatz(Material.NETHERITE_CHESTPLATE, "Schuppenpanzer des Wyvern", "Kein Feuer, keine Klinge",
                "protection", 8, "fire_protection", 6, "thorns", 5),
            schatz(Material.NETHERITE_HELMET, "Krone des Nethers", "Für den Herrn dieser Dimension",
                "protection", 8, "respiration", 5, "aqua_affinity", 1),
            schatz(Material.NETHERITE_PICKAXE, "Kristallhacke", "Schneidet Obsidian wie Schnee",
                "efficiency", 10, "fortune", 5),
            schatz(Material.BOW, "Sturmbogen", "Jeder Pfeil ein Blitz",
                "power", 10, "punch", 3, "flame", 1, "infinity", 1),
            schatz(Material.TRIDENT, "Frostzahn", "Kehrt immer zu dir zurück",
                "loyalty", 5, "impaling", 8, "channeling", 1),
            schatz(Material.NETHERITE_BOOTS, "Schneeläufer", "Lässt Lava gefrieren",
                "protection", 8, "feather_falling", 10, "frost_walker", 3, "soul_speed", 5));
    }

    private static ItemStack reichtum() {
        ThreadLocalRandom r = ThreadLocalRandom.current();
        Object[][] liste = {
            {Material.DIAMOND_BLOCK, 1, 8}, {Material.EMERALD_BLOCK, 1, 8}, {Material.GOLD_BLOCK, 2, 16}, {Material.NETHERITE_INGOT, 1, 4},
            {Material.ANCIENT_DEBRIS, 1, 6}, {Material.DIAMOND, 4, 32}, {Material.ENCHANTED_GOLDEN_APPLE, 1, 3},
            {Material.TOTEM_OF_UNDYING, 1, 1}, {Material.EXPERIENCE_BOTTLE, 8, 32}, {Material.NETHER_STAR, 1, 1},
            {Material.AMETHYST_SHARD, 8, 32}, {Material.ECHO_SHARD, 1, 4}, {Material.HEART_OF_THE_SEA, 1, 1}};
        Object[] w = liste[r.nextInt(liste.length)];
        return ItemStack.of((Material) w[0], r.nextInt((Integer) w[1], (Integer) w[2] + 1));
    }

    /** Füllt alle leeren Truhen und Fässer im Kastell. Lädt dafür Stück für Stück die Chunks. */
    private int fuelle(CommandSender wer) {
        BoundingBox k = kasten();
        World w = nether();
        if (k == null || w == null) return -1;
        List<Container> leer = new ArrayList<>();
        for (int cx = (int) k.getMinX() >> 4; cx <= (int) k.getMaxX() >> 4; cx++) {
            for (int cz = (int) k.getMinZ() >> 4; cz <= (int) k.getMaxZ() >> 4; cz++) {
                for (var zustand : w.getChunkAt(cx, cz).getTileEntities()) {
                    if (zustand instanceof Container ct && (ct.getType() == Material.CHEST || ct.getType() == Material.BARREL)
                        && k.contains(ct.getLocation().toVector()) && ct.getInventory().isEmpty()) leer.add(ct);
                }
            }
        }
        java.util.Collections.shuffle(leer);
        List<ItemStack> besondere = new ArrayList<>(wyvernSchaetze());
        ThreadLocalRandom r = ThreadLocalRandom.current();
        for (Container ct : leer) {
            var inv = ct.getSnapshotInventory();
            int n = r.nextInt(4, 10);
            for (int i = 0; i < n; i++) inv.setItem(r.nextInt(inv.getSize()), reichtum());
            if (!besondere.isEmpty()) inv.setItem(r.nextInt(inv.getSize()), besondere.removeFirst());
            else if (r.nextDouble() < 0.15) {
                List<ItemStack> alle = wyvernSchaetze();
                inv.setItem(r.nextInt(inv.getSize()), alle.get(r.nextInt(alle.size())));
            }
            ct.update();
        }
        return leer.size();
    }

    // ---------- Befehl ----------

    private static int zahl(String s) {
        return (int) Math.floor(Double.parseDouble(s));
    }

    @Override
    public boolean onCommand(CommandSender sender, Command command, String label, String[] args) {
        Player p = sender instanceof Player x ? x : null;
        if (p != null && !darf(p) && !p.isOp()) {
            sender.sendMessage(Component.text("Unbekannter Befehl.", NamedTextColor.RED)); // das Kastell gibt es für andere nicht
            return true;
        }
        String unter = args.length > 0 ? args[0].toLowerCase(java.util.Locale.ROOT) : "";
        switch (unter) {
            case "geheimgang", "rueckweg" -> {
                Block ziel = p == null ? null : p.getTargetBlockExact(6);
                if (args.length >= 4 && nether() != null) ziel = nether().getBlockAt(zahl(args[1]), zahl(args[2]), zahl(args[3])); // auch von der Konsole
                if (ziel == null) {
                    sender.sendMessage(Component.text("Schau auf den Block, der der " + (unter.equals("rueckweg") ? "Rückweg" : "Geheimgang") + " sein soll.", NamedTextColor.RED));
                    return true;
                }
                plugin.getConfig().set("kastell." + unter, List.of((double) ziel.getX(), (double) ziel.getY(), (double) ziel.getZ()));
                plugin.saveConfig();
                sender.sendMessage(Component.text((unter.equals("rueckweg") ? "Rückweg" : "Geheimgang") + " gesetzt: " + ziel.getType().name().toLowerCase()
                    + " bei " + ziel.getX() + " " + ziel.getY() + " " + ziel.getZ() + ". Ducken + Rechtsklick benutzt ihn.", NamedTextColor.GREEN));
            }
            case "ankunft" -> {
                if (args.length >= 4) { // von der Konsole: /kastell ankunft x y z [blick]
                    plugin.getConfig().set("kastell.ankunft", List.of(zahl(args[1]) + 0.5, (double) zahl(args[2]), zahl(args[3]) + 0.5,
                        args.length > 4 ? (double) zahl(args[4]) : 0.0));
                    plugin.saveConfig();
                    sender.sendMessage(Component.text("Ankunft im Kastell gesetzt.", NamedTextColor.GREEN));
                    return true;
                }
                if (p == null || !drin(p.getLocation())) {
                    sender.sendMessage(Component.text("Stell dich dafür ins Kastell.", NamedTextColor.RED));
                    return true;
                }
                Location o = p.getLocation();
                plugin.getConfig().set("kastell.ankunft", List.of(o.getX(), o.getY(), o.getZ(), (double) o.getYaw()));
                plugin.saveConfig();
                sender.sendMessage(Component.text("Ankunft im Kastell gesetzt.", NamedTextColor.GREEN));
            }
            case "besitzer" -> { // /kastell besitzer add|remove <spieler>
                if (args.length < 3 || !(sender.isOp() || p != null && besitzer().contains(p.getUniqueId()))) {
                    sender.sendMessage(Component.text("/kastell besitzer add|remove <spieler>", NamedTextColor.RED));
                    return true;
                }
                org.bukkit.OfflinePlayer wer = Bukkit.getOfflinePlayer(args[2]);
                List<String> liste = new ArrayList<>(c().getStringList("besitzer"));
                String id = wer.getUniqueId().toString();
                if (args[1].equalsIgnoreCase("add")) {
                    if (!liste.contains(id)) liste.add(id);
                } else {
                    liste.remove(id);
                }
                plugin.getConfig().set("kastell.besitzer", liste);
                plugin.saveConfig();
                sender.sendMessage(Component.text(args[2] + (args[1].equalsIgnoreCase("add") ? " darf jetzt ins Kastell." : " darf nicht mehr ins Kastell."), NamedTextColor.GREEN));
            }
            case "schaetze" -> {
                int n = fuelle(sender);
                sender.sendMessage(Component.text(n < 0 ? "Kein Kastell eingerichtet." : n + " leere Truhen und Fässer mit Schätzen gefüllt.", NamedTextColor.GOLD));
            }
            case "info" -> {
                BoundingBox k = kasten();
                sender.sendMessage(Component.text("Kastell: " + (k == null ? "nicht eingerichtet" : k) + ", Besitzer: " + besitzer().size()
                    + ", Geheimgang: " + c().getDoubleList("geheimgang") + ", Ankunft: " + c().getDoubleList("ankunft"), NamedTextColor.YELLOW));
            }
            default -> {
                Location ziel = punkt("ankunft");
                if (p == null || ziel == null) {
                    sender.sendMessage(Component.text("/kastell [geheimgang|rueckweg|ankunft|schaetze|besitzer|info]", NamedTextColor.YELLOW));
                    return true;
                }
                p.teleportAsync(ziel, PlayerTeleportEvent.TeleportCause.PLUGIN);
            }
        }
        return true;
    }
}
