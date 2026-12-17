package dev.bernard.server;

import java.util.HashMap;
import java.util.Map;
import java.util.UUID;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;
import org.bukkit.Location;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.entity.EntityDamageEvent;
import org.bukkit.event.player.PlayerMoveEvent;
import org.bukkit.event.player.PlayerQuitEvent;
import org.bukkit.util.Vector;

/** Nach einem Teleport kurz eingefroren: Umschauen geht, Bewegen nicht, und solange ist man unverwundbar. */
final class Einfrieren implements Listener, Runnable {

    private final Map<UUID, Long> bis = new HashMap<>();

    void friere(Player p, double sekunden) {
        bis.put(p.getUniqueId(), System.currentTimeMillis() + (long) (sekunden * 1000));
        p.setVelocity(new Vector());
        p.setGliding(false);
    }

    boolean eingefroren(Player p) {
        Long b = bis.get(p.getUniqueId());
        return b != null && b > System.currentTimeMillis();
    }

    @EventHandler(priority = EventPriority.HIGH, ignoreCancelled = true)
    public void bewegen(PlayerMoveEvent e) {
        if (!eingefroren(e.getPlayer())) return;
        Location von = e.getFrom(), nach = e.getTo();
        if (von.getX() != nach.getX() || von.getY() != nach.getY() || von.getZ() != nach.getZ()) {
            Location gleich = von.clone();
            gleich.setYaw(nach.getYaw());
            gleich.setPitch(nach.getPitch());
            e.setTo(gleich);
        }
    }

    @EventHandler(priority = EventPriority.HIGH, ignoreCancelled = true)
    public void schaden(EntityDamageEvent e) {
        if (e.getEntity() instanceof Player p && eingefroren(p)) e.setCancelled(true);
    }

    @EventHandler
    public void verlassen(PlayerQuitEvent e) {
        bis.remove(e.getPlayer().getUniqueId());
    }

    /** Zeigt den Countdown in der Aktionsleiste (jede Viertelsekunde). */
    @Override
    public void run() {
        long jetzt = System.currentTimeMillis();
        bis.entrySet().removeIf(eintrag -> {
            Player p = org.bukkit.Bukkit.getPlayer(eintrag.getKey());
            if (p == null) return true;
            long rest = eintrag.getValue() - jetzt;
            if (rest <= 0) {
                p.sendActionBar(Component.text("Los geht's!", NamedTextColor.GREEN));
                return true;
            }
            p.sendActionBar(Component.text("Angekommen … noch " + (rest + 999) / 1000 + " s", NamedTextColor.AQUA));
            return false;
        });
    }
}
