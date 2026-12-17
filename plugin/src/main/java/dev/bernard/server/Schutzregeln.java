package dev.bernard.server;

import java.util.Locale;
import java.util.Set;
import java.util.function.Function;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;
import org.bukkit.Material;
import org.bukkit.World;
import org.bukkit.block.Block;
import org.bukkit.entity.Entity;
import org.bukkit.entity.EntityType;
import org.bukkit.entity.minecart.ExplosiveMinecart;
import org.bukkit.entity.Player;
import org.bukkit.entity.Projectile;
import org.bukkit.entity.TNTPrimed;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.block.Action;
import org.bukkit.event.block.BlockPlaceEvent;
import org.bukkit.event.entity.EntityDamageByEntityEvent;
import org.bukkit.event.entity.EntityPlaceEvent;
import org.bukkit.event.inventory.PrepareItemCraftEvent;
import org.bukkit.event.player.PlayerInteractEvent;
import org.bukkit.inventory.ItemStack;

/**
 * Feste Regeln für alle: keine End-Kristalle und Respawn-Anker (die PvP-Bomben), keine Bett-Explosionen im Nether und
 * End, TNT verletzt keine Spieler, und KI-Bots und Spieler können sich gegenseitig nichts tun.
 */
final class Schutzregeln implements Listener {

    private static final Set<Material> GEBANNT = Set.of(Material.END_CRYSTAL, Material.RESPAWN_ANCHOR);

    private final Set<String> kiBots;
    /** Film-Modus: Eindringlinge im Nether, die KI-Bots angreifen dürfen und umgekehrt (siehe Armee). */
    private java.util.function.Predicate<Player> filmFeind = p -> false;
    private final Function<Player, String> echterName;

    Schutzregeln(Set<String> kiBots, Function<Player, String> echterName) {
        this.kiBots = kiBots;
        this.echterName = echterName;
    }

    void filmFeind(java.util.function.Predicate<Player> wer) {
        this.filmFeind = wer;
    }

    boolean istKi(Entity e) {
        return e instanceof Player p && kiBots.contains(echterName.apply(p).toLowerCase(Locale.ROOT));
    }

    private static void sag(Player p, String text) {
        p.sendActionBar(Component.text(text, NamedTextColor.RED));
    }

    // ---------- Kristalle, Anker, Betten ----------

    @EventHandler(ignoreCancelled = true)
    public void kristallSetzen(EntityPlaceEvent e) {
        if (e.getEntityType() != EntityType.END_CRYSTAL) return;
        // Der Enderdrachen-Kampf braucht Kristalle auf dem Ausgangsportal im End: dort erlaubt
        if (e.getBlock().getWorld().getEnvironment() == World.Environment.THE_END && e.getBlock().getType() == Material.BEDROCK) return;
        e.setCancelled(true);
        if (e.getPlayer() != null) sag(e.getPlayer(), "End-Kristalle sind hier verboten.");
    }

    @EventHandler(ignoreCancelled = true)
    public void ankerSetzen(BlockPlaceEvent e) {
        if (e.getBlockPlaced().getType() == Material.RESPAWN_ANCHOR) {
            e.setCancelled(true);
            sag(e.getPlayer(), "Respawn-Anker sind hier verboten.");
        }
    }

    @EventHandler(ignoreCancelled = true)
    public void explosivBenutzen(PlayerInteractEvent e) {
        Block b = e.getClickedBlock();
        if (e.getAction() != Action.RIGHT_CLICK_BLOCK || b == null) return;
        World.Environment welt = b.getWorld().getEnvironment();
        boolean ankerExplodiert = b.getType() == Material.RESPAWN_ANCHOR && welt != World.Environment.NETHER;
        boolean bettExplodiert = b.getType().name().endsWith("_BED") && welt != World.Environment.NORMAL;
        if (ankerExplodiert || bettExplodiert) {
            e.setCancelled(true);
            sag(e.getPlayer(), "Das würde explodieren, deshalb geht es hier nicht.");
        }
    }

    @EventHandler
    public void nichtCraftbar(PrepareItemCraftEvent e) {
        ItemStack ergebnis = e.getInventory().getResult();
        if (ergebnis != null && GEBANNT.contains(ergebnis.getType())) e.getInventory().setResult(null);
    }

    // ---------- Schaden ----------

    @EventHandler(priority = EventPriority.HIGH, ignoreCancelled = true)
    public void schaden(EntityDamageByEntityEvent e) {
        Entity ursache = e.getDamager();
        if (e.getEntity() instanceof Player && (ursache instanceof TNTPrimed || ursache instanceof ExplosiveMinecart)) {
            e.setCancelled(true); // TNT macht Spielern nichts
            return;
        }
        Entity angreifer = ursache instanceof Projectile pr && pr.getShooter() instanceof Entity schuetze ? schuetze : ursache;
        if (!(angreifer instanceof Player) || !(e.getEntity() instanceof Player)) return;
        if (istKi(angreifer) == istKi(e.getEntity())) return;
        Player mensch = (Player) (istKi(angreifer) ? e.getEntity() : angreifer);
        if (!filmFeind.test(mensch)) e.setCancelled(true); // KI ↔ Spieler: unverwundbar, außer im Film gegen Eindringlinge
    }
}
