package dev.bernard.server;

import io.papermc.paper.dialog.Dialog;
import io.papermc.paper.registry.data.dialog.ActionButton;
import io.papermc.paper.registry.data.dialog.DialogBase;
import io.papermc.paper.registry.data.dialog.action.DialogAction;
import io.papermc.paper.registry.data.dialog.body.DialogBody;
import io.papermc.paper.registry.data.dialog.type.DialogType;
import java.time.Duration;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.ThreadLocalRandom;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.event.ClickCallback;
import net.kyori.adventure.text.format.NamedTextColor;
import org.bukkit.Bukkit;
import org.bukkit.GameMode;
import org.bukkit.Location;
import org.bukkit.World;
import org.bukkit.block.Block;
import org.bukkit.command.Command;
import org.bukkit.command.CommandExecutor;
import org.bukkit.command.CommandSender;
import org.bukkit.configuration.ConfigurationSection;
import org.bukkit.entity.Monster;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.block.BlockBreakEvent;
import org.bukkit.event.block.BlockBurnEvent;
import org.bukkit.event.block.BlockExplodeEvent;
import org.bukkit.event.block.BlockFromToEvent;
import org.bukkit.event.block.BlockIgniteEvent;
import org.bukkit.event.block.BlockPistonExtendEvent;
import org.bukkit.event.block.BlockPistonRetractEvent;
import org.bukkit.event.block.BlockPlaceEvent;
import org.bukkit.event.entity.CreatureSpawnEvent;
import org.bukkit.event.entity.EntityChangeBlockEvent;
import org.bukkit.event.entity.EntityDamageEvent;
import org.bukkit.event.entity.EntityExplodeEvent;
import org.bukkit.event.entity.EntityPortalEvent;
import org.bukkit.event.entity.FoodLevelChangeEvent;
import org.bukkit.event.player.PlayerBucketEmptyEvent;
import org.bukkit.event.player.PlayerBucketFillEvent;
import org.bukkit.event.player.PlayerMoveEvent;
import org.bukkit.event.player.PlayerPortalEvent;
import org.bukkit.event.player.PlayerRespawnEvent;
import org.bukkit.event.player.PlayerTeleportEvent;
import org.bukkit.plugin.Plugin;

/**
 * Der Spawn: ein Bereich, in dem nichts kaputtgeht und niemand verletzt wird. Von außen kommt man nicht hinein (nicht
 * zu Fuß, nicht mit der Elytra, nicht per Enderperle), nur per Tod, /spawn oder beim ersten Beitreten. Raus geht es
 * durch das Portal: Es fragt, ob man zu einem seiner Homes will oder an einen zufälligen Ort.
 */
final class Spawnzone implements Listener, CommandExecutor {

    private final Plugin plugin;
    private final Reise reise;
    private final Homes homes;
    private final String weltName;
    private final double mx, my, mz, radius, unten, oben;
    private final double[] portal; // minX, minY, minZ, maxX, maxY, maxZ
    private final int rtpMin, rtpMax;
    private final Map<UUID, Long> portalZuletzt = new HashMap<>();
    private Homes.ReiseRegeln regeln;

    Spawnzone(Plugin plugin, Reise reise, Homes homes) {
        this.plugin = plugin;
        this.reise = reise;
        this.homes = homes;
        ConfigurationSection c = plugin.getConfig().getConfigurationSection("spawn");
        this.weltName = c.getString("welt", "welt");
        this.mx = c.getDouble("x");
        this.my = c.getDouble("y");
        this.mz = c.getDouble("z");
        this.radius = c.getDouble("radius", 48);
        this.unten = c.getDouble("unten", 20);
        this.oben = c.getDouble("oben", 64);
        List<Double> p = c.getDoubleList("portal");
        this.portal = p.size() == 6 ? p.stream().mapToDouble(Double::doubleValue).toArray() : null;
        this.rtpMin = c.getInt("zufall_min", 1000);
        this.rtpMax = c.getInt("zufall_max", 8000);
    }

    void regeln(Homes.ReiseRegeln regeln) {
        this.regeln = regeln;
    }

    Reise reise() {
        return reise;
    }

    /** Wo man ankommt: der Welt-Spawn (/setworldspawn), wenn er im Spawn liegt, sonst die Mitte. */
    Location punkt() {
        World w = Bukkit.getWorld(weltName);
        if (w == null) return null;
        Location s = w.getSpawnLocation();
        return drin(s) ? s.clone().add(0.5, 0, 0.5) : new Location(w, mx + 0.5, my, mz + 0.5, 180, 0);
    }

    boolean drin(Location o) {
        if (o == null || o.getWorld() == null || !o.getWorld().getName().equals(weltName)) return false;
        double dx = o.getX() - (mx + 0.5), dz = o.getZ() - (mz + 0.5);
        return dx * dx + dz * dz <= radius * radius && o.getY() >= my - unten && o.getY() <= my + oben;
    }

    private boolean imPortal(Location o) {
        return portal != null && drin(o) && o.getX() >= portal[0] && o.getY() >= portal[1] && o.getZ() >= portal[2]
            && o.getX() <= portal[3] + 1 && o.getY() <= portal[4] + 1 && o.getZ() <= portal[5] + 1;
    }

    private static boolean darfBauen(Player p) {
        return p.isOp() && p.getGameMode() == GameMode.CREATIVE;
    }

    // ---------- Unzerstörbar ----------

    @EventHandler(priority = EventPriority.HIGH, ignoreCancelled = true)
    public void abbauen(BlockBreakEvent e) {
        if (drin(e.getBlock().getLocation()) && !darfBauen(e.getPlayer())) e.setCancelled(true);
    }

    @EventHandler(priority = EventPriority.HIGH, ignoreCancelled = true)
    public void setzen(BlockPlaceEvent e) {
        if (drin(e.getBlock().getLocation()) && !darfBauen(e.getPlayer())) e.setCancelled(true);
    }

    @EventHandler(priority = EventPriority.HIGH, ignoreCancelled = true)
    public void eimerLeeren(PlayerBucketEmptyEvent e) {
        if (drin(e.getBlock().getLocation()) && !darfBauen(e.getPlayer())) e.setCancelled(true);
    }

    @EventHandler(priority = EventPriority.HIGH, ignoreCancelled = true)
    public void eimerFuellen(PlayerBucketFillEvent e) {
        if (drin(e.getBlock().getLocation()) && !darfBauen(e.getPlayer())) e.setCancelled(true);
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
        if (drin(e.getBlock().getLocation()) && !(e.getPlayer() != null && darfBauen(e.getPlayer()))) e.setCancelled(true);
    }

    @EventHandler(ignoreCancelled = true)
    public void brennen(BlockBurnEvent e) {
        if (drin(e.getBlock().getLocation())) e.setCancelled(true);
    }

    @EventHandler(ignoreCancelled = true)
    public void fliessen(BlockFromToEvent e) {
        if (drin(e.getToBlock().getLocation()) && !drin(e.getBlock().getLocation())) e.setCancelled(true);
    }

    @EventHandler(ignoreCancelled = true)
    public void kolbenRaus(BlockPistonExtendEvent e) {
        if (e.getBlocks().stream().anyMatch(b -> drin(b.getLocation()) || drin(b.getRelative(e.getDirection()).getLocation()))
            || drin(e.getBlock().getRelative(e.getDirection()).getLocation()) && !drin(e.getBlock().getLocation())) e.setCancelled(true);
    }

    @EventHandler(ignoreCancelled = true)
    public void kolbenRein(BlockPistonRetractEvent e) {
        if (e.getBlocks().stream().anyMatch(b -> drin(b.getLocation())) && !drin(e.getBlock().getLocation())) e.setCancelled(true);
    }

    @EventHandler(ignoreCancelled = true)
    public void wesenAendernBlock(EntityChangeBlockEvent e) {
        if (drin(e.getBlock().getLocation()) && !(e.getEntity() instanceof Player)) e.setCancelled(true);
    }

    // ---------- Unverwundbar, ohne Monster ----------

    @EventHandler(priority = EventPriority.HIGH, ignoreCancelled = true)
    public void schaden(EntityDamageEvent e) {
        if (e.getEntity() instanceof Player p && drin(p.getLocation())) e.setCancelled(true);
    }

    @EventHandler(ignoreCancelled = true)
    public void hunger(FoodLevelChangeEvent e) {
        if (drin(e.getEntity().getLocation()) && e.getFoodLevel() < e.getEntity().getFoodLevel()) e.setCancelled(true);
    }

    /** Im Spawn entstehen keine Mobs, auch keine Tiere (nur per Befehl oder Plugin, z. B. der Markthändler). */
    @EventHandler(ignoreCancelled = true)
    public void mobs(CreatureSpawnEvent e) {
        CreatureSpawnEvent.SpawnReason grund = e.getSpawnReason();
        if (drin(e.getLocation()) && grund != CreatureSpawnEvent.SpawnReason.COMMAND && grund != CreatureSpawnEvent.SpawnReason.CUSTOM) e.setCancelled(true);
    }

    /** Alle 10 s: Mobs, die von außen hineingelaufen sind, entfernen. Händler, Schneemänner und Spieler bleiben. */
    void saeubere() {
        Location m = new Location(Bukkit.getWorld(weltName), mx, my, mz);
        if (m.getWorld() == null) return;
        for (org.bukkit.entity.Entity e : m.getWorld().getNearbyEntities(m, radius + 2, oben, radius + 2)) {
            if (!(e instanceof org.bukkit.entity.Mob mob) || !drin(e.getLocation())) continue;
            if (mob instanceof org.bukkit.entity.Villager || mob instanceof org.bukkit.entity.Snowman || Armee.istSoldat(mob)) continue;
            if (mob instanceof org.bukkit.entity.Tameable t && t.isTamed()) continue; // Haustiere von Spielern (Hund, Katze …) nicht
            mob.remove();
        }
    }

    // ---------- Nicht von außen betretbar ----------

    @EventHandler(priority = EventPriority.HIGH, ignoreCancelled = true)
    public void bewegen(PlayerMoveEvent e) {
        Player p = e.getPlayer();
        boolean warDrin = drin(e.getFrom()), istDrin = drin(e.getTo());
        if (!warDrin && istDrin && p.getGameMode() != GameMode.SPECTATOR && !p.isOp()) {
            e.setTo(e.getFrom());
            p.setGliding(false);
            Location s = punkt();
            if (s != null) p.setVelocity(e.getFrom().toVector().subtract(s.toVector()).setY(0).normalize().multiply(0.6).setY(0.2));
            p.sendActionBar(Component.text("Zum Spawn kommst du mit /spawn (oder wenn du stirbst).", NamedTextColor.RED));
            return;
        }
        if (istDrin && imPortal(e.getTo()) && !imPortal(e.getFrom())) zeigePortal(p);
    }

    @EventHandler(priority = EventPriority.HIGH, ignoreCancelled = true)
    public void teleport(PlayerTeleportEvent e) {
        PlayerTeleportEvent.TeleportCause grund = e.getCause();
        // /tp dürfen nur OPs benutzen; wen sie teleportieren (z. B. Claude), darf dann auch in den Spawn
        boolean erlaubt = grund == PlayerTeleportEvent.TeleportCause.PLUGIN || grund == PlayerTeleportEvent.TeleportCause.COMMAND
            || grund == PlayerTeleportEvent.TeleportCause.UNKNOWN || grund == PlayerTeleportEvent.TeleportCause.SPECTATE && e.getPlayer().isOp();
        if (!drin(e.getFrom()) && drin(e.getTo()) && !erlaubt) {
            e.setCancelled(true);
            e.getPlayer().sendActionBar(Component.text("In den Spawn kommt man nicht per " + grund.name().toLowerCase() + ".", NamedTextColor.RED));
        }
    }

    @EventHandler(priority = EventPriority.HIGHEST)
    public void respawn(PlayerRespawnEvent e) {
        Location s = punkt();
        if (s != null) e.setRespawnLocation(s); // nach dem Tod immer am Spawn, Betten zählen nicht
    }

    @EventHandler(ignoreCancelled = true)
    public void echtesPortal(PlayerPortalEvent e) {
        if (drin(e.getFrom())) e.setCancelled(true); // unser Portal führt nicht in den Nether
    }

    @EventHandler(ignoreCancelled = true)
    public void echtesPortalWesen(EntityPortalEvent e) {
        if (drin(e.getFrom())) e.setCancelled(true);
    }

    // ---------- Portal ----------

    void zeigePortal(Player p) {
        long jetzt = System.currentTimeMillis();
        if (jetzt - portalZuletzt.getOrDefault(p.getUniqueId(), 0L) < 2000) return;
        portalZuletzt.put(p.getUniqueId(), jetzt);
        List<ActionButton> knoepfe = new ArrayList<>();
        for (String name : homes.namen(p)) {
            knoepfe.add(knopf(Component.text("🏠 " + name, NamedTextColor.GREEN), wer -> {
                Location ziel = homes.ort(wer, name);
                if (ziel != null) reise.ankommen(wer, ziel);
            }));
        }
        knoepfe.add(knopf(Component.text("🎲 Zufälliger Ort", NamedTextColor.AQUA), this::zufall));
        String text = homes.namen(p).isEmpty()
            ? "Du hast noch keine Homes. Setz dir draußen eins mit /sethome <name>, dann taucht es hier auf."
            : "Wohin? Du kommst kurz eingefroren an, damit die Welt laden kann.";
        Dialog fenster = Dialog.create(b -> b.empty()
            .base(DialogBase.builder(Component.text("Portal", NamedTextColor.LIGHT_PURPLE))
                .body(List.of(DialogBody.plainMessage(Component.text(text, NamedTextColor.GRAY)))).build())
            .type(DialogType.multiAction(knoepfe).exitAction(ActionButton.builder(Component.text("Hierbleiben")).build()).columns(1).build()));
        p.showDialog(fenster);
    }

    private ActionButton knopf(Component text, java.util.function.Consumer<Player> tun) {
        return ActionButton.builder(text).action(DialogAction.customClick((antwort, wer) -> {
            if (wer instanceof Player spieler) Bukkit.getScheduler().runTask(plugin, () -> tun.accept(spieler));
        }, ClickCallback.Options.builder().uses(1).lifetime(Duration.ofMinutes(5)).build())).build();
    }

    /** Ein zufälliger sicherer Ort zwischen rtpMin und rtpMax vom Spawn, nicht im Grundstück, nicht bei Spielern. */
    void zufall(Player p) {
        p.sendActionBar(Component.text("Suche einen schönen Ort …", NamedTextColor.AQUA));
        versuche(p, 0);
    }

    private void versuche(Player p, int versuch) {
        World w = Bukkit.getWorld(weltName);
        if (w == null || versuch >= 15) {
            Reise.sag(p, "Gerade finde ich keinen sicheren Ort, versuch es gleich nochmal.", false);
            return;
        }
        double winkel = ThreadLocalRandom.current().nextDouble() * 2 * Math.PI;
        double abstand = rtpMin + ThreadLocalRandom.current().nextDouble() * (rtpMax - rtpMin);
        int x = (int) (mx + Math.cos(winkel) * abstand), z = (int) (mz + Math.sin(winkel) * abstand);
        if (Reise.besetzt(w, x, z, p) || !w.getWorldBorder().isInside(new Location(w, x, 64, z))) {
            versuche(p, versuch + 1);
            return;
        }
        CompletableFuture<?> laden = w.getChunkAtAsync(x >> 4, z >> 4);
        laden.thenRun(() -> {
            Location ziel = Reise.oberflaeche(w, x, z);
            Block boden = ziel == null ? null : ziel.clone().subtract(0, 1, 0).getBlock();
            if (ziel == null || boden.isLiquid() || Wildnisverfall.imGrundstueck(ziel)) {
                versuche(p, versuch + 1);
                return;
            }
            reise.ankommen(p, ziel);
        });
    }

    @Override
    public boolean onCommand(CommandSender sender, Command command, String label, String[] args) {
        if (!(sender instanceof Player p)) return true;
        if (drin(p.getLocation())) {
            Reise.sag(p, "Du bist schon am Spawn.", false);
            return true;
        }
        String nein = regeln == null ? null : regeln.pruefe(p);
        if (nein != null) {
            Reise.sag(p, nein, false);
            return true;
        }
        Location s = punkt();
        if (s != null) reise.ankommen(p, s);
        return true;
    }
}
