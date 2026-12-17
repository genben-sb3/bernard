package dev.bernard.server;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.stream.Collectors;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;
import org.bukkit.Bukkit;
import org.bukkit.GameMode;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.World;
import org.bukkit.block.Block;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.block.BlockBreakEvent;
import org.bukkit.event.block.BlockFormEvent;
import org.bukkit.event.player.PlayerBucketEmptyEvent;
import org.bukkit.event.block.BlockPlaceEvent;
import org.bukkit.event.world.ChunkLoadEvent;
import org.bukkit.plugin.Plugin;

/**
 * Gegen Cobblestone-Türme und Erd-Spam: Füllblöcke, die außerhalb eines Grundstücks (GriefPrevention) gesetzt werden,
 * verschwinden nach einer einstellbaren Zeit von selbst. Wer etwas behalten will, sichert sein Grundstück mit der
 * goldenen Schaufel. Abbauen, Höhlen und alles in Grundstücken bleibt unberührt.
 */
final class Wildnisverfall implements Listener, Runnable {

    private final Plugin plugin;
    private final Set<Material> fuellbloecke;
    private final long dauerMs;
    private final Path datei;
    private final VerfallsListe liste;
    private final Map<UUID, Long> zuletztGewarnt = new HashMap<>();
    /** Wo Spieler zuletzt Lava/Wasser ausgekippt haben: welt-hash, x, z, zeit. */
    private final List<long[]> spielerFluessigkeiten = new java.util.ArrayList<>();
    private long letztesSpeichern = System.currentTimeMillis();
    private final long lavaNachwachsenTicks;

    Wildnisverfall(Plugin plugin) {
        this.plugin = plugin;
        this.fuellbloecke = plugin.getConfig().getStringList("wildnis_verfall.bloecke").stream()
            .map(n -> Material.matchMaterial(n.toUpperCase(Locale.ROOT))).filter(m -> m != null && m.isBlock())
            .collect(Collectors.toSet());
        this.dauerMs = (long) (plugin.getConfig().getDouble("wildnis_verfall.stunden", 24) * 3_600_000);
        this.datei = plugin.getDataFolder().toPath().resolve("wildnis-verfall.txt");
        this.lavaNachwachsenTicks = (long) (plugin.getConfig().getDouble("wildnis_verfall.lava_nachwachsen_minuten", 5) * 1200);
        VerfallsListe geladen;
        try {
            geladen = Files.exists(datei) ? VerfallsListe.ausText(Files.readString(datei)) : new VerfallsListe();
        } catch (IOException e) {
            plugin.getLogger().warning("wildnis-verfall.txt nicht lesbar: " + e.getMessage());
            geladen = new VerfallsListe();
        }
        this.liste = geladen;
        plugin.getLogger().info("Wildnis-Verfall: " + fuellbloecke.size() + " Füllblock-Arten, nach "
            + plugin.getConfig().getDouble("wildnis_verfall.stunden", 24) + " h, " + liste.groesse() + " Blöcke vorgemerkt");
    }

    /** Ob an dieser Stelle ein Grundstück (Claim) ist. Ohne GriefPrevention gilt alles als Wildnis. */
    static boolean imGrundstueck(Location ort) {
        if (Bukkit.getPluginManager().getPlugin("GriefPrevention") == null) return false;
        try {
            return me.ryanhamshire.GriefPrevention.GriefPrevention.instance.dataStore.getClaimAt(ort, true, null) != null;
        } catch (LinkageError e) {
            return false;
        }
    }

    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
    public void beimSetzen(BlockPlaceEvent e) {
        Block b = e.getBlockPlaced();
        if (!fuellbloecke.contains(b.getType()) || e.getPlayer().getGameMode() == GameMode.CREATIVE) return;
        if (imGrundstueck(b.getLocation())) return;
        liste.merke(new VerfallsListe.Eintrag(b.getWorld().getName(), b.getX(), b.getY(), b.getZ(), b.getType().name(), System.currentTimeMillis()));
        long jetzt = System.currentTimeMillis();
        if (jetzt - zuletztGewarnt.getOrDefault(e.getPlayer().getUniqueId(), 0L) > 3_600_000) {
            zuletztGewarnt.put(e.getPlayer().getUniqueId(), jetzt);
            e.getPlayer().sendMessage(Component.text("Tipp: " + b.getType().name().toLowerCase(Locale.ROOT)
                + " & Co. außerhalb eines Grundstücks verschwinden nach " + Math.round(dauerMs / 3_600_000.0)
                + " h. Mit einer goldenen Schaufel sicherst du dein Grundstück.", NamedTextColor.GRAY));
        }
    }

    /** Lava und Wasser aus dem Eimer in der Wildnis: auch die verschwinden wieder (gegen Lavagüsse und Überflutung). */
    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
    public void beimAuskippen(PlayerBucketEmptyEvent e) {
        Material fluessig = e.getBucket() == Material.LAVA_BUCKET ? Material.LAVA : e.getBucket() == Material.WATER_BUCKET ? Material.WATER : null;
        Block b = e.getBlock();
        if (fluessig == null || e.getPlayer().getGameMode() == GameMode.CREATIVE || imGrundstueck(b.getLocation())) return;
        if (b.getBlockData() instanceof org.bukkit.block.data.Waterlogged) return; // Wasser in Stufen o. Ä.: harmlos
        liste.merke(new VerfallsListe.Eintrag(b.getWorld().getName(), b.getX(), b.getY(), b.getZ(), fluessig.name(), System.currentTimeMillis()));
        spielerFluessigkeiten.add(new long[] {b.getWorld().getName().hashCode(), b.getX(), b.getZ(), System.currentTimeMillis()});
    }

    /** Cobble, Stein und Obsidian, die neben Spieler-Lava entstehen (Lavaguss), verfallen mit. Natürliche Lavaseen nicht. */
    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
    public void beimEntstehen(BlockFormEvent e) {
        Material neu = e.getNewState().getType();
        if (neu != Material.COBBLESTONE && neu != Material.STONE && neu != Material.OBSIDIAN && neu != Material.BASALT) return;
        Block b = e.getBlock();
        long jetzt = System.currentTimeMillis();
        int welt = b.getWorld().getName().hashCode();
        spielerFluessigkeiten.removeIf(f -> jetzt - f[3] > dauerMs + 3_600_000);
        boolean nahSpielerLava = spielerFluessigkeiten.stream().anyMatch(f -> f[0] == welt
            && Math.abs(f[1] - b.getX()) <= 48 && Math.abs(f[2] - b.getZ()) <= 48);
        if (!nahSpielerLava || imGrundstueck(b.getLocation())) return;
        liste.merke(new VerfallsListe.Eintrag(b.getWorld().getName(), b.getX(), b.getY(), b.getZ(), neu.name(), jetzt));
    }

    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
    public void beimAbbauen(BlockBreakEvent e) {
        Block b = e.getBlock();
        liste.vergiss(b.getWorld().getName(), b.getX(), b.getY(), b.getZ());
    }

    @EventHandler
    public void beimChunkLaden(ChunkLoadEvent e) {
        String chunk = VerfallsListe.chunkSchluessel(e.getWorld().getName(), e.getChunk().getX(), e.getChunk().getZ());
        Bukkit.getScheduler().runTask(plugin, () -> raeumeAuf(chunk));
    }

    /** Jede Minute: fällige Blöcke in geladenen Chunks entfernen; alle 5 Minuten speichern. */
    @Override
    public void run() {
        long jetzt = System.currentTimeMillis();
        for (String chunk : liste.chunksMitFaelligen(jetzt, dauerMs)) {
            String[] t = chunk.split(":");
            World welt = Bukkit.getWorld(t[0]);
            if (welt != null && welt.isChunkLoaded(Integer.parseInt(t[1]), Integer.parseInt(t[2]))) raeumeAuf(chunk);
        }
        if (jetzt - letztesSpeichern > 300_000) speichere();
    }

    private void raeumeAuf(String chunk) {
        List<VerfallsListe.Eintrag> faellig = liste.nimmFaellige(chunk, System.currentTimeMillis(), dauerMs);
        int weg = 0;
        for (VerfallsListe.Eintrag e : faellig) {
            World welt = Bukkit.getWorld(e.welt());
            if (welt == null) continue;
            Block b = welt.getBlockAt(e.x(), e.y(), e.z());
            if (!b.getType().name().equals(e.material()) || imGrundstueck(b.getLocation())) continue; // inzwischen gesichert oder ersetzt
            if (b.isLiquid() && b.getBlockData() instanceof org.bukkit.block.data.Levelled l && l.getLevel() != 0) continue; // nur Quellen
            if (b.getType() == Material.OBSIDIAN && teilEinesPortals(b)) continue; // Netherportale bleiben
            b.setType(Material.AIR, false);
            weg++;
        }
        if (weg > 0) plugin.getLogger().info("Wildnis-Verfall: " + weg + " Blöcke in " + chunk + " entfernt");
    }

    private static boolean teilEinesPortals(Block b) {
        for (org.bukkit.block.BlockFace f : new org.bukkit.block.BlockFace[] {org.bukkit.block.BlockFace.UP, org.bukkit.block.BlockFace.DOWN,
            org.bukkit.block.BlockFace.NORTH, org.bukkit.block.BlockFace.SOUTH, org.bukkit.block.BlockFace.EAST, org.bukkit.block.BlockFace.WEST}) {
            if (b.getRelative(f).getType() == Material.NETHER_PORTAL) return true;
        }
        return false;
    }

    /** Natürliche Lava (nicht von Spielern gesetzt), die jemand mit dem Eimer nimmt, wächst nach ein paar Minuten nach. */
    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
    public void lavaNehmen(org.bukkit.event.player.PlayerBucketFillEvent e) {
        Block b = e.getBlockClicked();
        if (b.getType() != Material.LAVA || e.getPlayer().getGameMode() == GameMode.CREATIVE) return;
        boolean vonSpieler = liste.enthaelt(b.getWorld().getName(), b.getX(), b.getY(), b.getZ());
        liste.vergiss(b.getWorld().getName(), b.getX(), b.getY(), b.getZ());
        if (vonSpieler) return;
        org.bukkit.Location ort = b.getLocation();
        Bukkit.getScheduler().runTaskLater(plugin, () -> {
            Block jetzt = ort.getBlock();
            if (jetzt.getType().isAir() || jetzt.getType() == Material.LAVA) jetzt.setType(Material.LAVA);
        }, lavaNachwachsenTicks);
    }

    void speichere() {
        letztesSpeichern = System.currentTimeMillis();
        try {
            Files.createDirectories(datei.getParent());
            Files.writeString(datei, liste.alsText());
        } catch (IOException e) {
            plugin.getLogger().warning("wildnis-verfall.txt nicht gespeichert: " + e.getMessage());
        }
    }

    int vorgemerkt() {
        return liste.groesse();
    }
}
