package dev.bernard.server;

import java.util.HashMap;
import java.util.Map;
import java.util.UUID;
import org.bukkit.entity.Entity;
import org.bukkit.entity.Player;
import org.bukkit.entity.Projectile;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.entity.EntityDamageByEntityEvent;
import org.bukkit.event.entity.PlayerDeathEvent;

/** Merkt sich, wer gerade im PvP-Kampf ist und wer kürzlich einen Spieler getötet hat (für Teleport-Sperren). */
final class Kampf implements Listener {

    static final long KAMPF_MS = 15_000;
    static final long NACH_KILL_MS = 60_000;

    private final Map<UUID, Long> zuletztImKampf = new HashMap<>();
    private final Map<UUID, Long> zuletztGetoetet = new HashMap<>();

    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
    public void schaden(EntityDamageByEntityEvent e) {
        Entity ursache = e.getDamager();
        Entity angreifer = ursache instanceof Projectile p && p.getShooter() instanceof Entity schuetze ? schuetze : ursache;
        if (angreifer instanceof Player a && e.getEntity() instanceof Player o && a != o) {
            long jetzt = System.currentTimeMillis();
            zuletztImKampf.put(a.getUniqueId(), jetzt);
            zuletztImKampf.put(o.getUniqueId(), jetzt);
        }
    }

    @EventHandler(priority = EventPriority.MONITOR)
    public void tod(PlayerDeathEvent e) {
        Player killer = e.getEntity().getKiller();
        if (killer != null && killer != e.getEntity()) zuletztGetoetet.put(killer.getUniqueId(), System.currentTimeMillis());
        zuletztImKampf.remove(e.getEntity().getUniqueId());
    }

    /** Sekunden, bis der Spieler wieder teleportieren darf (wegen Kampf oder Kill); 0 = darf. */
    long gesperrtNoch(Player p) {
        long jetzt = System.currentTimeMillis();
        long kampf = Teleportziel.nochWarten(zuletztImKampf.getOrDefault(p.getUniqueId(), 0L), jetzt, KAMPF_MS);
        long kill = Teleportziel.nochWarten(zuletztGetoetet.getOrDefault(p.getUniqueId(), 0L), jetzt, NACH_KILL_MS);
        return Math.max(kampf, kill);
    }

    boolean hatKuerzlichGetoetet(Player p) {
        return Teleportziel.nochWarten(zuletztGetoetet.getOrDefault(p.getUniqueId(), 0L), System.currentTimeMillis(), NACH_KILL_MS) > 0;
    }
}
