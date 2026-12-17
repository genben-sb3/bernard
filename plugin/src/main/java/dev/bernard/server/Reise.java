package dev.bernard.server;

import java.util.concurrent.CompletableFuture;
import java.util.concurrent.ThreadLocalRandom;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.World;
import org.bukkit.block.Block;
import org.bukkit.entity.Player;
import org.bukkit.event.player.PlayerTeleportEvent;

/**
 * Gemeinsame Teleport-Logik für Elytra, Portal, Homes und /spawn: sicheren Platz finden (Oberfläche, nicht in feste
 * Blöcke), Chunks im Hintergrund laden, nach der Ankunft kurz einfrieren.
 */
final class Reise {

    static final int AUSWEICH_ABSTAND = 1000;
    static final double SPIELER_RADIUS = 24;

    private final Einfrieren einfrieren;
    private final double einfrierSekunden;
    /** Wird nach jeder erfolgreichen Ankunft aufgerufen (z. B. KI-Begleiter nachholen). */
    private java.util.function.Consumer<Player> nachAnkunft = p -> { };

    void nachAnkunft(java.util.function.Consumer<Player> tun) {
        this.nachAnkunft = tun;
    }

    Reise(Einfrieren einfrieren, double einfrierSekunden) {
        this.einfrieren = einfrieren;
        this.einfrierSekunden = einfrierSekunden;
    }

    /** Ob dort (waagerecht) schon ein anderer Spieler ist. */
    static boolean besetzt(World welt, int x, int z, Player ausser) {
        for (Player p : welt.getPlayers()) {
            if (p == ausser) continue;
            double dx = p.getLocation().getX() - x, dz = p.getLocation().getZ() - z;
            if (dx * dx + dz * dz < SPIELER_RADIUS * SPIELER_RADIUS) return true;
        }
        return false;
    }

    private static boolean frei(Block b) {
        return b.isPassable() && b.getType() != Material.LAVA && b.getType() != Material.WATER || b.getType().isAir();
    }

    /** Ein sicherer Stehplatz an x/z: oben auf der Oberfläche (im Nether in einer Höhle). null = keiner. */
    static Location oberflaeche(World welt, int x, int z) {
        if (welt.getEnvironment() == World.Environment.NETHER) {
            for (int y = 120; y > welt.getMinHeight() + 5; y--) {
                Block boden = welt.getBlockAt(x, y - 1, z);
                if (boden.getType().isSolid() && boden.getType() != Material.BEDROCK
                    && frei(welt.getBlockAt(x, y, z)) && frei(welt.getBlockAt(x, y + 1, z))) {
                    return new Location(welt, x + 0.5, y, z + 0.5);
                }
            }
            return null;
        }
        int y = welt.getHighestBlockYAt(x, z);
        Block boden = welt.getBlockAt(x, y, z);
        if (y <= welt.getMinHeight() || !boden.getType().isSolid() && boden.getType() != Material.WATER) return null; // Leere (End)
        if (boden.getType() == Material.LAVA || boden.getType() == Material.MAGMA_BLOCK) return null;
        return new Location(welt, x + 0.5, y + 1, z + 0.5);
    }

    /** Ob man genau dort stehen kann, ohne in festen Blöcken zu stecken. */
    static boolean kannStehen(World welt, int x, int y, int z) {
        return frei(welt.getBlockAt(x, y, z)) && frei(welt.getBlockAt(x, y + 1, z));
    }

    /**
     * Teleportiert nach x/z (y = null: Oberfläche). Ist dort ein Spieler, geht es ~1000 Blöcke weiter.
     * Liefert eine Meldung für den Spieler (null = Erfolg).
     */
    CompletableFuture<String> nach(Player p, World welt, int x, Integer y, int z) {
        boolean ausgewichen = false;
        if (besetzt(welt, x, z, p)) {
            int[] neu = Teleportziel.ausweichen(x, z, ThreadLocalRandom.current().nextDouble(), AUSWEICH_ABSTAND);
            x = neu[0];
            z = neu[1];
            y = null;
            ausgewichen = true;
        }
        if (!welt.getWorldBorder().isInside(new Location(welt, x, 64, z))) {
            return CompletableFuture.completedFuture("Das liegt außerhalb der Weltgrenze.");
        }
        final int zx = x, zz = z;
        final Integer zy = y;
        final boolean hinweis = ausgewichen;
        return welt.getChunkAtAsync(zx >> 4, zz >> 4).thenCompose(chunk -> {
            Location ziel;
            if (zy == null) {
                ziel = oberflaeche(welt, zx, zz);
                if (ziel == null) return CompletableFuture.completedFuture("Dort gibt es keinen sicheren Boden.");
            } else {
                if (zy < welt.getMinHeight() || zy > welt.getMaxHeight() - 2) return CompletableFuture.completedFuture("Diese Höhe gibt es nicht.");
                if (!kannStehen(welt, zx, zy, zz)) return CompletableFuture.completedFuture("Dort ist ein fester Block. In Blöcke teleportieren geht nicht.");
                ziel = new Location(welt, zx + 0.5, zy, zz + 0.5);
            }
            ziel.setYaw(p.getLocation().getYaw());
            return ankommen(p, ziel).thenApply(ok -> ok
                ? (hinweis ? "Dort war schon jemand, ich habe dich etwa " + AUSWEICH_ABSTAND + " Blöcke weiter gebracht." : null)
                : "Teleport ging nicht.");
        });
    }

    /** Teleportiert zu einem fertigen Ort und friert danach ein. */
    CompletableFuture<Boolean> ankommen(Player p, Location ziel) {
        p.setGliding(false);
        return p.teleportAsync(ziel, PlayerTeleportEvent.TeleportCause.PLUGIN).thenApply(ok -> {
            if (ok) {
                einfrieren.friere(p, einfrierSekunden);
                nachAnkunft.accept(p);
            }
            return ok;
        });
    }

    static void sag(Player p, String text, boolean gut) {
        p.sendMessage(Component.text(text, gut ? NamedTextColor.GREEN : NamedTextColor.RED));
    }
}
