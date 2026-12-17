package dev.bernard.server;

import java.io.File;
import java.io.IOException;
import java.time.LocalDate;
import java.time.ZoneId;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ThreadLocalRandom;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;
import org.bukkit.Bukkit;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.Particle;
import org.bukkit.Sound;
import org.bukkit.Tag;
import org.bukkit.World;
import org.bukkit.block.Block;
import org.bukkit.command.Command;
import org.bukkit.command.CommandExecutor;
import org.bukkit.command.CommandSender;
import org.bukkit.configuration.file.YamlConfiguration;
import org.bukkit.entity.Player;
import org.bukkit.entity.Snowball;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.block.Action;
import org.bukkit.event.entity.ProjectileHitEvent;
import org.bukkit.event.player.PlayerInteractEvent;
import org.bukkit.event.player.PlayerQuitEvent;
import org.bukkit.inventory.EquipmentSlot;
import org.bukkit.inventory.ItemStack;
import org.bukkit.plugin.Plugin;
import org.bukkit.util.BoundingBox;
import org.bukkit.util.Vector;

/**
 * Was man am Spawn tun kann (die Bauten dazu macht spawn/baue_erweiterung.py):
 * <ul>
 * <li><b>Parkour</b>: Druckplatte am Start startet die Uhr, die am Ziel stoppt sie. Bestzeiten, einmal am Tag eine
 * Belohnung, ein neuer Rekord kommt in die Zeitung.</li>
 * <li><b>Geschenke unter dem Baum</b>: Rechtsklick auf ein Geschenk (Shulkerkiste) am Spawn gibt einmal am Tag etwas.
 * Vom 1. bis 24. Dezember ist es ein Adventskalender mit besseren Geschenken.</li>
 * <li><b>Schneeballschlacht</b>: In der Arena gibt Rechtsklick auf Schnee Schneebälle, Treffer schubsen.</li>
 * </ul>
 * OPs: /spawnspiel parkour start|ziel x y z | arena x1 y1 z1 x2 y2 z2 | rekorde
 */
final class Spawnspiele implements Listener, CommandExecutor, Runnable {

    private static final ZoneId ZEITZONE = ZoneId.of("Europe/Berlin");
    private static final long PARKOUR_BELOHNUNG = 25;

    private final Plugin plugin;
    private final Spawnzone spawn;
    private final Geld geld;
    private final Dorfzeitung zeitung;
    private final File datei;
    private final YamlConfiguration daten; // parkour.<uuid>: bestzeit ms, belohnt.<uuid>: datum, geschenk.<uuid>: datum
    private final Map<UUID, Long> laeuft = new HashMap<>();
    private final Map<UUID, Long> schneeZuletzt = new HashMap<>();

    Spawnspiele(Plugin plugin, Spawnzone spawn, Geld geld, Dorfzeitung zeitung) {
        this.plugin = plugin;
        this.spawn = spawn;
        this.geld = geld;
        this.zeitung = zeitung;
        this.datei = new File(plugin.getDataFolder(), "spawnspiele.yml");
        this.daten = YamlConfiguration.loadConfiguration(datei);
    }

    private void speichere() {
        try {
            daten.save(datei);
        } catch (IOException e) {
            plugin.getLogger().warning("spawnspiele.yml nicht gespeichert: " + e.getMessage());
        }
    }

    private static String heute() {
        return LocalDate.now(ZEITZONE).toString();
    }

    private Block punkt(String pfad) {
        List<Integer> k = plugin.getConfig().getIntegerList(pfad);
        World w = Bukkit.getWorld(plugin.getConfig().getString("spawn.welt", "welt"));
        return w == null || k.size() != 3 ? null : w.getBlockAt(k.get(0), k.get(1), k.get(2));
    }

    // ---------- Parkour ----------

    @EventHandler
    public void druckplatte(PlayerInteractEvent e) {
        if (e.getAction() != Action.PHYSICAL || e.getClickedBlock() == null) return;
        Block b = e.getClickedBlock();
        Player p = e.getPlayer();
        if (b.equals(punkt("parkour.start"))) {
            if (!laeuft.containsKey(p.getUniqueId())) {
                p.playSound(p.getLocation(), Sound.BLOCK_NOTE_BLOCK_PLING, 1f, 1.5f);
                p.sendActionBar(Component.text("Los! Die Uhr läuft.", NamedTextColor.GREEN));
            }
            laeuft.put(p.getUniqueId(), System.currentTimeMillis());
        } else if (b.equals(punkt("parkour.ziel"))) {
            Long start = laeuft.remove(p.getUniqueId());
            if (start != null) ziel(p, System.currentTimeMillis() - start);
        }
    }

    private void ziel(Player p, long ms) {
        String id = p.getUniqueId().toString();
        long beste = daten.getLong("parkour." + id, Long.MAX_VALUE);
        long rekord = rekord();
        p.playSound(p.getLocation(), Sound.UI_TOAST_CHALLENGE_COMPLETE, 0.8f, 1.2f);
        p.getWorld().spawnParticle(Particle.FIREWORK, p.getLocation().add(0, 1, 0), 40, 0.5, 0.8, 0.5, 0.1);
        String zeit = zeit(ms);
        if (ms < beste) {
            daten.set("parkour." + id, ms);
            daten.set("namen." + id, p.getName());
        }
        if (ms < rekord) {
            Bukkit.broadcast(Component.text("🏆 " + p.getName() + " hat den Parkour-Rekord geknackt: " + zeit + "!", NamedTextColor.GOLD));
            zeitung.melde("dorf", p.getName() + " hält jetzt den Parkour-Rekord am Spawn: " + zeit + ".");
        } else {
            Reise.sag(p, "Ziel! " + zeit + (ms < beste ? " (deine neue Bestzeit)" : "") + ". Rekord: " + zeit(rekord), true);
        }
        if (!heute().equals(daten.getString("belohnt." + id))) {
            daten.set("belohnt." + id, heute());
            geld.gutschreiben(p.getUniqueId(), PARKOUR_BELOHNUNG);
            Reise.sag(p, "+" + PARKOUR_BELOHNUNG + " Münzen fürs Durchkommen (einmal am Tag).", true);
        }
        speichere();
    }

    private long rekord() {
        var abschnitt = daten.getConfigurationSection("parkour");
        long r = Long.MAX_VALUE;
        if (abschnitt != null) for (String k : abschnitt.getKeys(false)) r = Math.min(r, abschnitt.getLong(k));
        return r;
    }

    private static String zeit(long ms) {
        return ms == Long.MAX_VALUE ? "keiner" : String.format(Locale.GERMAN, "%d:%02d,%02d", ms / 60000, ms / 1000 % 60, ms / 10 % 100);
    }

    /** Läuft jeden Tick-Schub: Uhr in der Aktionsleiste; wer den Spawn verlässt oder ins Wasser/runter fällt, verliert den Lauf. */
    @Override
    public void run() {
        Block start = punkt("parkour.start");
        for (var it = laeuft.entrySet().iterator(); it.hasNext(); ) {
            var e = it.next();
            Player p = Bukkit.getPlayer(e.getKey());
            if (p == null || !spawn.drin(p.getLocation()) || start != null && p.getLocation().getY() < start.getY() - 2 || p.isFlying() || p.isGliding()) {
                if (p != null) p.sendActionBar(Component.text("Parkour abgebrochen. Zurück zum Start!", NamedTextColor.RED));
                it.remove();
                continue;
            }
            p.sendActionBar(Component.text("⏱ " + zeit(System.currentTimeMillis() - e.getValue()), NamedTextColor.AQUA));
        }
    }

    /** Wer sich während des Laufs teleportiert (Enderperle, Elytra-Teleport, Home …), fängt von vorn an. /tp von OPs zählt nicht. */
    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
    public void teleport(org.bukkit.event.player.PlayerTeleportEvent e) {
        if (e.getCause() != org.bukkit.event.player.PlayerTeleportEvent.TeleportCause.COMMAND && laeuft.remove(e.getPlayer().getUniqueId()) != null) {
            e.getPlayer().sendActionBar(Component.text("Parkour abgebrochen: kein Teleportieren!", NamedTextColor.RED));
        }
    }

    @EventHandler
    public void weg(PlayerQuitEvent e) {
        laeuft.remove(e.getPlayer().getUniqueId());
    }

    // ---------- Geschenke unter dem Baum ----------

    @EventHandler(priority = EventPriority.HIGH)
    public void geschenk(PlayerInteractEvent e) {
        Block b = e.getClickedBlock();
        if (e.getAction() != Action.RIGHT_CLICK_BLOCK || e.getHand() != EquipmentSlot.HAND || b == null
            || !Tag.SHULKER_BOXES.isTagged(b.getType()) || !spawn.drin(b.getLocation())) return;
        e.setCancelled(true);
        Player p = e.getPlayer();
        String id = "geschenk." + p.getUniqueId();
        if (heute().equals(daten.getString(id))) {
            Reise.sag(p, "Dein Geschenk für heute hast du schon. Morgen liegt ein neues unter dem Baum!", false);
            return;
        }
        LocalDate tag = LocalDate.now(ZEITZONE);
        boolean advent = tag.getMonthValue() == 12 && tag.getDayOfMonth() <= 24;
        ItemStack gabe = advent ? adventsgeschenk(tag.getDayOfMonth()) : tagesgeschenk();
        daten.set(id, heute());
        speichere();
        p.getInventory().addItem(gabe).values().forEach(rest -> p.getWorld().dropItem(p.getLocation(), rest));
        p.playSound(p.getLocation(), Sound.ENTITY_PLAYER_LEVELUP, 0.7f, 1.8f);
        p.getWorld().spawnParticle(Particle.HAPPY_VILLAGER, b.getLocation().add(0.5, 1, 0.5), 20, 0.4, 0.4, 0.4);
        String was = gabe.getAmount() + "× " + gabe.getType().name().toLowerCase(Locale.ROOT).replace('_', ' ');
        Reise.sag(p, (advent ? "🎄 Türchen " + tag.getDayOfMonth() + ": " : "🎁 Tagesgeschenk: ") + was, true);
    }

    /** Ein Türchen pro Tag, Heiligabend das größte. */
    static ItemStack adventsgeschenk(int tag) {
        return switch (tag) {
            case 24 -> ItemStack.of(Material.NETHERITE_INGOT, 2);
            case 6 -> ItemStack.of(Material.DIAMOND, 6); // Nikolaus
            case 12, 18 -> ItemStack.of(Material.ENCHANTED_GOLDEN_APPLE, 1);
            default -> {
                Material[] gut = {Material.DIAMOND, Material.EMERALD, Material.GOLDEN_APPLE, Material.EXPERIENCE_BOTTLE,
                    Material.ENDER_PEARL, Material.IRON_BLOCK, Material.COOKIE, Material.CAKE, Material.FIREWORK_ROCKET};
                int[] anzahl = {2, 8, 3, 16, 4, 2, 16, 1, 16};
                int i = tag % gut.length;
                yield ItemStack.of(gut[i], anzahl[i]);
            }
        };
    }

    static ItemStack tagesgeschenk() {
        Material[] klein = {Material.COOKIE, Material.BREAD, Material.IRON_INGOT, Material.COAL, Material.TORCH, Material.GOLD_INGOT,
            Material.EXPERIENCE_BOTTLE, Material.DIAMOND};
        int[] anzahl = {16, 8, 6, 16, 32, 4, 8, 1};
        int i = ThreadLocalRandom.current().nextInt(klein.length);
        return ItemStack.of(klein[i], anzahl[i]);
    }

    // ---------- Schneeballschlacht ----------

    private BoundingBox arena(World[] welt) {
        List<Integer> k = plugin.getConfig().getIntegerList("spawnspiele.arena");
        World w = Bukkit.getWorld(plugin.getConfig().getString("spawn.welt", "welt"));
        if (w == null || k.size() != 6) return null;
        welt[0] = w;
        return BoundingBox.of(new Vector(k.get(0), k.get(1), k.get(2)), new Vector(k.get(3), k.get(4), k.get(5))).expand(0, 0, 0, 1, 1, 1);
    }

    private boolean inArena(Location o) {
        World[] w = new World[1];
        BoundingBox a = arena(w);
        return a != null && o.getWorld().equals(w[0]) && a.contains(o.toVector());
    }

    @EventHandler(priority = EventPriority.HIGH)
    public void schneeNehmen(PlayerInteractEvent e) {
        Block b = e.getClickedBlock();
        if (e.getAction() != Action.RIGHT_CLICK_BLOCK || e.getHand() != EquipmentSlot.HAND || b == null) return;
        if (b.getType() != Material.SNOW_BLOCK && b.getType() != Material.SNOW || !inArena(b.getLocation())) return;
        Player p = e.getPlayer();
        long jetzt = System.currentTimeMillis();
        if (jetzt - schneeZuletzt.getOrDefault(p.getUniqueId(), 0L) < 400) return;
        schneeZuletzt.put(p.getUniqueId(), jetzt);
        int hat = 0;
        for (ItemStack i : p.getInventory().getContents()) if (i != null && i.getType() == Material.SNOWBALL) hat += i.getAmount();
        if (hat >= 16) {
            p.sendActionBar(Component.text("Du hast genug Schneebälle!", NamedTextColor.GRAY));
            return;
        }
        p.getInventory().addItem(ItemStack.of(Material.SNOWBALL, Math.min(4, 16 - hat)));
        p.playSound(p.getLocation(), Sound.BLOCK_SNOW_BREAK, 1f, 1.2f);
    }

    @EventHandler
    public void treffer(ProjectileHitEvent e) {
        if (!(e.getEntity() instanceof Snowball ball) || !(e.getHitEntity() instanceof Player getroffen) || !(ball.getShooter() instanceof Player werfer)) return;
        if (!inArena(getroffen.getLocation())) return;
        Vector schub = ball.getVelocity().setY(0);
        if (schub.lengthSquared() > 0) getroffen.setVelocity(schub.normalize().multiply(0.6).setY(0.35));
        getroffen.getWorld().spawnParticle(Particle.ITEM_SNOWBALL, getroffen.getLocation().add(0, 1.2, 0), 15, 0.3, 0.3, 0.3);
        getroffen.playSound(getroffen.getLocation(), Sound.ENTITY_PLAYER_HURT_FREEZE, 0.8f, 1.2f);
        werfer.playSound(werfer.getLocation(), Sound.ENTITY_ARROW_HIT_PLAYER, 0.6f, 1.4f);
        werfer.sendActionBar(Component.text("Treffer auf " + getroffen.getName() + "!", NamedTextColor.AQUA));
    }

    // ---------- Befehl ----------

    @Override
    public boolean onCommand(CommandSender sender, Command command, String label, String[] args) {
        if (args.length >= 1 && args[0].equalsIgnoreCase("rekorde") || !sender.isOp()) {
            var abschnitt = daten.getConfigurationSection("parkour");
            sender.sendMessage(Component.text("Parkour-Bestzeiten:", NamedTextColor.GOLD));
            if (abschnitt != null) {
                abschnitt.getKeys(false).stream().sorted((a, b) -> Long.compare(abschnitt.getLong(a), abschnitt.getLong(b))).limit(5)
                    .forEach(k -> sender.sendMessage(Component.text(" " + daten.getString("namen." + k, "?") + ": " + zeit(abschnitt.getLong(k)), NamedTextColor.YELLOW)));
            }
            return true;
        }
        try {
            if (args.length == 5 && args[0].equalsIgnoreCase("parkour") && (args[1].equals("start") || args[1].equals("ziel"))) {
                plugin.getConfig().set("parkour." + args[1], List.of(Integer.parseInt(args[2]), Integer.parseInt(args[3]), Integer.parseInt(args[4])));
                plugin.saveConfig();
                sender.sendMessage(Component.text("Parkour-" + args[1] + " gesetzt.", NamedTextColor.GREEN));
                return true;
            }
            if (args.length == 7 && args[0].equalsIgnoreCase("arena")) {
                List<Integer> k = new java.util.ArrayList<>();
                for (int i = 1; i <= 6; i++) k.add(Integer.parseInt(args[i]));
                plugin.getConfig().set("spawnspiele.arena", k);
                plugin.saveConfig();
                sender.sendMessage(Component.text("Arena gesetzt.", NamedTextColor.GREEN));
                return true;
            }
        } catch (NumberFormatException ex) {
            sender.sendMessage(Component.text("Zahlen bitte.", NamedTextColor.RED));
            return true;
        }
        sender.sendMessage(Component.text("/spawnspiel parkour start|ziel x y z | arena x1 y1 z1 x2 y2 z2 | rekorde", NamedTextColor.YELLOW));
        return true;
    }
}
