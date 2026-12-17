package dev.bernard.server;

import io.papermc.paper.event.player.AsyncChatEvent;
import java.util.HashMap;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.ThreadLocalRandom;
import java.util.function.Function;
import net.kyori.adventure.text.serializer.plain.PlainTextComponentSerializer;
import org.bukkit.Bukkit;
import org.bukkit.Location;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.entity.EntityDamageEvent;
import org.bukkit.event.entity.EntityPickupItemEvent;
import org.bukkit.event.player.PlayerCommandPreprocessEvent;
import org.bukkit.event.player.PlayerQuitEvent;
import org.bukkit.event.player.PlayerRespawnEvent;
import org.bukkit.inventory.EquipmentSlot;
import org.bukkit.inventory.ItemStack;
import org.bukkit.plugin.Plugin;
import org.bukkit.util.Vector;

/**
 * Jeden Tick: für alle, die eine Zipfelmütze tragen, Bommel-Physik und Gesicht weiterrechnen und den Spielern in der
 * Nähe die passende Pose schicken. Das echte Item im Helm-Platz bleibt dabei unverändert; die anderen bekommen nur
 * ein Bild davon (sendEquipmentChange), so stört nichts das Inventar des Trägers.
 */
final class MuetzenTakt implements Runnable, Listener {

    private static final double DT = 0.05;
    private static final double MAX_BESCHLEUNIGUNG = 60;    // Blöcke/s², gegen Ausreißer
    private static final double MAX_DREHBESCHLEUNIGUNG = 20000;
    private static final double GLAETTUNG = 0.4;              // Anteil der neuen Geschwindigkeit pro Tick
    private static final int AUFFRISCHEN_ALLE = 10;          // Ticks; neue Zuschauer sehen die Pose spätestens dann
    private static final Set<String> FLUESTERN = Set.of("msg", "tell", "w", "whisper", "minecraft:msg", "minecraft:tell", "minecraft:w");

    private static final class Traeger {
        final MuetzenPhysik physik = new MuetzenPhysik();
        final Gesicht gesicht;
        Vector position;
        Vector geschwindigkeit = new Vector();
        float gier;
        double drehrate;
        long zuletztGeschickt = Long.MIN_VALUE;
        int[] pose;

        Traeger(Gesicht gesicht) {
            this.gesicht = gesicht;
        }
    }

    private final Plugin plugin;
    private final Set<String> gesichter;
    private final Function<Player, String> echterName;
    private final Map<UUID, Traeger> traeger = new HashMap<>();
    private long tick;

    /** echterName: der Anmeldename, auch wenn /nametag etwas anderes über den Kopf geschrieben hat. */
    MuetzenTakt(Plugin plugin, Set<String> gesichter, Function<Player, String> echterName) {
        this.plugin = plugin;
        this.gesichter = gesichter;
        this.echterName = echterName;
    }

    @Override
    public void run() {
        tick++;
        for (Player spieler : Bukkit.getOnlinePlayers()) {
            ItemStack hut = spieler.getInventory().getHelmet();
            if (!Zipfelmuetze.ist(hut)) {
                traeger.remove(spieler.getUniqueId());
                continue;
            }
            Traeger t = traeger.computeIfAbsent(spieler.getUniqueId(), id -> new Traeger(
                gesichter.contains(echterName.apply(spieler).toLowerCase(Locale.ROOT)) ? new Gesicht(ThreadLocalRandom.current()) : null));
            bewege(t, spieler);
            if (t.gesicht != null) t.gesicht.schritt();

            int[] pose = {t.physik.vorPose(), t.physik.seitePose(),
                t.gesicht == null ? 0 : t.gesicht.augen(), t.gesicht == null ? 0 : t.gesicht.mund()};
            if (java.util.Arrays.equals(pose, t.pose) && tick - t.zuletztGeschickt < AUFFRISCHEN_ALLE) continue;
            ItemStack bild = Zipfelmuetze.mitPose(hut, pose[0], pose[1], pose[2], pose[3]);
            for (Player zuschauer : spieler.getTrackedBy()) zuschauer.sendEquipmentChange(spieler, EquipmentSlot.HEAD, bild);
            t.pose = pose;
            t.zuletztGeschickt = tick;
        }
    }

    /** Aus der Bewegung des Kopfes (Position und Blickrichtung) den Antrieb fürs Pendel. */
    private static void bewege(Traeger t, Player spieler) {
        Location ort = spieler.getLocation();
        Vector position = ort.toVector();
        float gier = ort.getYaw();
        if (t.position == null || position.distanceSquared(t.position) > 25 || spieler.isDead()) {
            t.physik.beruhige(); // Teleport, Respawn, gerade aufgesetzt
            t.position = position;
            t.geschwindigkeit = new Vector();
            t.gier = gier;
            t.drehrate = 0;
            return;
        }
        // Positionspakete kommen nicht genau einmal pro Tick: glätten, sonst zittert die Beschleunigung
        Vector roh = position.clone().subtract(t.position).multiply(1 / DT);
        Vector geschwindigkeit = t.geschwindigkeit.clone().multiply(1 - GLAETTUNG).add(roh.multiply(GLAETTUNG));
        Vector beschl = geschwindigkeit.clone().subtract(t.geschwindigkeit).multiply(1 / DT);
        double ax = begrenze(beschl.getX(), MAX_BESCHLEUNIGUNG);
        double ay = begrenze(beschl.getY(), MAX_BESCHLEUNIGUNG);
        double az = begrenze(beschl.getZ(), MAX_BESCHLEUNIGUNG);

        // Bukkit: Gier 0 = Blick nach Süden (+z), wächst beim Drehen nach rechts
        double g = Math.toRadians(gier);
        double nachVorn = -Math.sin(g) * ax + Math.cos(g) * az;
        double nachRechts = -Math.cos(g) * ax - Math.sin(g) * az;
        double drehrate = winkelDifferenz(gier, t.gier) / DT;
        double drehBeschl = begrenze((drehrate - t.drehrate) / DT, MAX_DREHBESCHLEUNIGUNG);
        double tempo = Math.min(Math.hypot(geschwindigkeit.getX(), geschwindigkeit.getZ()), 12);

        t.physik.schritt(DT, nachVorn, nachRechts, ay, drehrate, drehBeschl, tempo);
        t.position = position;
        t.geschwindigkeit = geschwindigkeit;
        t.gier = gier;
        t.drehrate = drehrate;
    }

    private static double winkelDifferenz(float neu, float alt) {
        double d = (neu - alt) % 360;
        if (d > 180) d -= 360;
        if (d < -180) d += 360;
        return d;
    }

    private static double begrenze(double wert, double grenze) {
        return Math.max(-grenze, Math.min(grenze, wert));
    }

    private Gesicht gesichtVon(Player spieler) {
        Traeger t = traeger.get(spieler.getUniqueId());
        return t == null ? null : t.gesicht;
    }

    // ---------- Anlässe fürs Gesicht ----------

    @EventHandler(priority = EventPriority.MONITOR)
    public void beiChat(AsyncChatEvent e) {
        String text = PlainTextComponentSerializer.plainText().serialize(e.message());
        Player spieler = e.getPlayer();
        Bukkit.getScheduler().runTask(plugin, () -> {
            Gesicht g = gesichtVon(spieler);
            if (g != null) g.rede(text);
        });
    }

    /** Flüstern (/msg, /tell, /w) zählt auch als Reden; Bernard flüstert seine Antworten oft. */
    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
    public void beiBefehl(PlayerCommandPreprocessEvent e) {
        String[] teile = e.getMessage().substring(1).split(" ", 3);
        if (teile.length < 3 || !FLUESTERN.contains(teile[0].toLowerCase(Locale.ROOT))) return;
        Gesicht g = gesichtVon(e.getPlayer());
        if (g != null) g.rede(teile[2]);
    }

    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
    public void beiSchaden(EntityDamageEvent e) {
        if (e.getEntity() instanceof Player spieler) {
            Gesicht g = gesichtVon(spieler);
            if (g != null) g.staune();
        }
    }

    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
    public void beiAufheben(EntityPickupItemEvent e) {
        if (e.getEntity() instanceof Player spieler) {
            Gesicht g = gesichtVon(spieler);
            if (g != null) g.freue();
        }
    }

    @EventHandler
    public void beiRespawn(PlayerRespawnEvent e) {
        Traeger t = traeger.get(e.getPlayer().getUniqueId());
        if (t != null) t.position = null;
    }

    @EventHandler
    public void beiVerlassen(PlayerQuitEvent e) {
        traeger.remove(e.getPlayer().getUniqueId());
    }
}
