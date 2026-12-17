package dev.bernard.server;

import io.papermc.paper.datacomponent.DataComponentTypes;
import io.papermc.paper.registry.RegistryAccess;
import io.papermc.paper.registry.RegistryKey;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.ThreadLocalRandom;
import java.util.function.Predicate;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;
import net.kyori.adventure.text.format.TextDecoration;
import org.bukkit.Bukkit;
import org.bukkit.GameMode;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.NamespacedKey;
import org.bukkit.Sound;
import org.bukkit.World;
import org.bukkit.attribute.Attribute;
import org.bukkit.block.Block;
import org.bukkit.command.Command;
import org.bukkit.command.CommandExecutor;
import org.bukkit.command.CommandSender;
import org.bukkit.enchantments.Enchantment;
import org.bukkit.entity.Entity;
import org.bukkit.entity.Mob;
import org.bukkit.entity.Player;
import org.bukkit.entity.Zombie;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.entity.EntityCombustEvent;
import org.bukkit.event.entity.EntityDeathEvent;
import org.bukkit.event.entity.EntityTargetEvent;
import org.bukkit.event.entity.EntityTransformEvent;
import org.bukkit.inventory.EntityEquipment;
import org.bukkit.inventory.EquipmentSlot;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.ArmorMeta;
import org.bukkit.inventory.meta.trim.ArmorTrim;
import org.bukkit.inventory.meta.trim.TrimMaterial;
import org.bukkit.inventory.meta.trim.TrimPattern;
import org.bukkit.persistence.PersistentDataType;
import org.bukkit.plugin.Plugin;

/**
 * Lonedges Armee für den Film: Soldaten (Zombies in maximaler Netherit-Rüstung mit rotem Trim, Netherit-Schwert und
 * Schild mit Lonedges Banner). Stärke laut config armee.staerke (3000); in der Welt sind höchstens armee.gleichzeitig.
 * Nur im Film-Modus: Dann jagen sie jeden Eindringling im Nether, ihre Gefallenen kommen aus der Reserve nach, und auch
 * Claude darf Eindringlinge angreifen (Schutzregeln fragt filmFeind). Herrscher und KI-Bots greifen sie nie an.
 * /film an|aus | status   /armee aufmarsch [anzahl] (stehende Formation um einen herum) | weg | reserve <zahl>
 */
final class Armee implements Listener, CommandExecutor, Runnable {

    static final NamespacedKey SOLDAT = new NamespacedKey("bernard", "soldat");
    static final NamespacedKey FORMATION = new NamespacedKey("bernard", "formation");
    private org.bukkit.Location marschZiel;
    private Player folgt;
    private static final int PRO_EINDRINGLING = 5;

    private final Plugin plugin;
    private final Predicate<Player> herrscher;
    private final Predicate<Entity> istKi;

    Armee(Plugin plugin, Predicate<Player> herrscher, Predicate<Entity> istKi) {
        this.plugin = plugin;
        this.herrscher = herrscher;
        this.istKi = istKi;
    }

    boolean film() {
        return plugin.getConfig().getBoolean("armee.film", false);
    }

    private int reserve() {
        return plugin.getConfig().getInt("armee.staerke", 3000);
    }

    private void setzeReserve(int n) {
        plugin.getConfig().set("armee.staerke", Math.max(0, n));
        plugin.saveConfig();
    }

    /** Eindringling: ein echter Spieler im Nether, der weder Herrscher noch KI ist. */
    boolean eindringling(Player p) {
        return p.getWorld().getEnvironment() == World.Environment.NETHER && !herrscher.test(p) && !istKi.test(p)
            && p.getGameMode() != GameMode.SPECTATOR && p.getGameMode() != GameMode.CREATIVE;
    }

    /** Darf ein KI-Bot diesem Spieler schaden? Nur im Film-Modus und nur Eindringlingen. */
    boolean filmFeind(Player opfer) {
        return film() && eindringling(opfer);
    }

    static boolean istSoldat(Entity e) {
        return e != null && e.getPersistentDataContainer().has(SOLDAT);
    }

    // ---------- Ausrüstung ----------

    private static Enchantment ench(String s) {
        return RegistryAccess.registryAccess().getRegistry(RegistryKey.ENCHANTMENT).getOrThrow(NamespacedKey.minecraft(s));
    }

    static ItemStack ruestung(Material m) {
        ItemStack i = ItemStack.of(m);
        i.addEnchantment(ench("protection"), 4);
        i.addEnchantment(ench("unbreaking"), 3);
        if (m == Material.NETHERITE_BOOTS) i.addEnchantment(ench("feather_falling"), 4);
        i.editMeta(ArmorMeta.class, a -> a.setTrim(new ArmorTrim(TrimMaterial.REDSTONE, TrimPattern.RIB)));
        return i;
    }

    static ItemStack schwert() {
        ItemStack schwert = ItemStack.of(Material.NETHERITE_SWORD);
        schwert.addEnchantment(ench("sharpness"), 5);
        schwert.addEnchantment(ench("fire_aspect"), 2);
        schwert.addEnchantment(ench("unbreaking"), 3);
        return schwert;
    }

    static ItemStack schild() {
        ItemStack s = ItemStack.of(Material.SHIELD);
        s.editMeta(org.bukkit.inventory.meta.BlockStateMeta.class, m -> {
            if (m.getBlockState() instanceof org.bukkit.block.Banner b) {
                b.setBaseColor(org.bukkit.DyeColor.BLACK);
                b.addPattern(new org.bukkit.block.banner.Pattern(org.bukkit.DyeColor.RED, org.bukkit.block.banner.PatternType.SKULL));
                b.addPattern(new org.bukkit.block.banner.Pattern(org.bukkit.DyeColor.PURPLE, org.bukkit.block.banner.PatternType.BORDER));
                b.addPattern(new org.bukkit.block.banner.Pattern(org.bukkit.DyeColor.RED, org.bukkit.block.banner.PatternType.TRIANGLES_BOTTOM));
                m.setBlockState(b);
            }
        });
        s.addEnchantment(ench("unbreaking"), 3);
        return s;
    }

    private Zombie soldat(Location o, boolean stehend) {
        return o.getWorld().spawn(o, Zombie.class, z -> {
            z.getPersistentDataContainer().set(SOLDAT, PersistentDataType.BYTE, (byte) 1);
            z.setAdult();
            z.setShouldBurnInDay(false);
            z.setCanPickupItems(false);
            z.setPersistent(true);
            z.setRemoveWhenFarAway(false);
            z.customName(Component.text("Wache von Lonedge", NamedTextColor.DARK_RED).decorate(TextDecoration.BOLD));
            z.setCustomNameVisible(false);
            if (stehend) {
                z.setAware(false); // steht still, bis man ihn marschieren lässt
                z.getPersistentDataContainer().set(FORMATION, PersistentDataType.BYTE, (byte) 1);
            }
            var hp = z.getAttribute(Attribute.MAX_HEALTH);
            if (hp != null) hp.setBaseValue(40);
            z.setHealth(40);
            var tempo = z.getAttribute(Attribute.MOVEMENT_SPEED);
            if (tempo != null) tempo.setBaseValue(0.3);
            EntityEquipment ausr = z.getEquipment();
            ausr.setHelmet(ruestung(Material.NETHERITE_HELMET));
            ausr.setChestplate(ruestung(Material.NETHERITE_CHESTPLATE));
            ausr.setLeggings(ruestung(Material.NETHERITE_LEGGINGS));
            ausr.setBoots(ruestung(Material.NETHERITE_BOOTS));
            ausr.setItemInMainHand(schwert());
            ausr.setItemInOffHand(schild());
            for (EquipmentSlot s : EquipmentSlot.values()) {
                try {
                    ausr.setDropChance(s, 0f); // keine Netherit-Beute für Eindringlinge
                } catch (IllegalArgumentException ignoriert) {
                    // Slot gibt es bei Zombies nicht
                }
            }
        });
    }

    // ---------- Jagd ----------

    /** Alle 2 Sekunden: im Film-Modus Soldaten zu Eindringlingen schicken, sonst die jagenden Soldaten abziehen. */
    @Override
    public void run() {
        List<Zombie> alle = new ArrayList<>();
        for (World w : Bukkit.getWorlds()) for (Zombie z : w.getEntitiesByClass(Zombie.class)) if (istSoldat(z)) alle.add(z);
        if (!film()) {
            for (Zombie z : alle) if (!z.getPersistentDataContainer().has(FORMATION)) z.remove(); // Formationen bleiben
            bewegeFormation(alle);
            return;
        }
        bewegeFormation(alle);
        int max = plugin.getConfig().getInt("armee.gleichzeitig", 40);
        int jagend = (int) alle.stream().filter(z -> !z.getPersistentDataContainer().has(FORMATION)).count();
        for (Player e : Bukkit.getOnlinePlayers()) {
            if (!eindringling(e)) continue;
            List<Zombie> seine = new ArrayList<>();
            for (Zombie z : alle) if (!z.getPersistentDataContainer().has(FORMATION) && z.getWorld().equals(e.getWorld()) && z.getLocation().distanceSquared(e.getLocation()) < 64 * 64) seine.add(z);
            for (Zombie z : seine) if (z.getTarget() == null || !(z.getTarget() instanceof Player)) z.setTarget(e);
            for (int i = seine.size(); i < PRO_EINDRINGLING && jagend < max && reserve() > 0; i++) {
                Location o = platzNahe(e.getLocation());
                if (o == null) break;
                Zombie z = soldat(o, false);
                z.setTarget(e);
                setzeReserve(reserve() - 1);
                jagend++;
                if (i == 0) e.playSound(e.getLocation(), Sound.EVENT_RAID_HORN, 1f, 0.7f);
            }
        }
    }

    /** Formation: marschiert zum Ziel oder folgt dem Herrscher, jeder Soldat mit seinem Platz in der Reihe. */
    private void bewegeFormation(List<Zombie> alle) {
        Location ziel = folgt != null && folgt.isOnline() ? folgt.getLocation() : marschZiel;
        if (ziel == null) return;
        int i = 0;
        for (Zombie z : alle) {
            if (!z.getPersistentDataContainer().has(FORMATION) || !z.getWorld().equals(ziel.getWorld())) continue;
            double seite = (i % 10 - 4.5) * 2, hinten = 3 + (i / 10) * 2;
            double rad = Math.toRadians(ziel.getYaw());
            Location platz = ziel.clone().add(Math.sin(rad) * hinten + Math.cos(rad) * seite, 0, -Math.cos(rad) * hinten + Math.sin(rad) * seite);
            if (folgt == null) platz = ziel.clone().add(seite, 0, (i / 10) * 2);
            z.setAware(true);
            z.getPathfinder().moveTo(platz, 1.0);
            i++;
        }
    }

    /** Ein Platz 10–18 Blöcke vom Ziel entfernt, auf festem Boden mit zwei Blöcken Luft darüber. */
    private static Location platzNahe(Location ziel) {
        ThreadLocalRandom r = ThreadLocalRandom.current();
        for (int versuch = 0; versuch < 16; versuch++) {
            double w = r.nextDouble() * 2 * Math.PI, d = 10 + r.nextDouble() * 8;
            int x = (int) (ziel.getX() + Math.cos(w) * d), z = (int) (ziel.getZ() + Math.sin(w) * d);
            for (int y = ziel.getBlockY() + 6; y > ziel.getBlockY() - 8; y--) {
                Block fuss = ziel.getWorld().getBlockAt(x, y, z);
                if (fuss.isEmpty() && fuss.getRelative(0, 1, 0).isEmpty() && fuss.getRelative(0, -1, 0).getType().isSolid()
                    && fuss.getRelative(0, -1, 0).getType() != Material.MAGMA_BLOCK) {
                    return fuss.getLocation().add(0.5, 0, 0.5);
                }
            }
        }
        return null;
    }

    @EventHandler(priority = EventPriority.HIGH, ignoreCancelled = true)
    public void ziel(EntityTargetEvent e) {
        if (!istSoldat(e.getEntity())) return;
        Entity t = e.getTarget();
        if (t == null) return;
        // Soldaten greifen nur Eindringlinge an: nie Herrscher, KI-Bots, andere Soldaten oder Tiere
        if (!(t instanceof Player p) || herrscher.test(p) || istKi.test(p) || !eindringling(p)) e.setCancelled(true);
    }

    /** Auch Herrscher und Claude können Soldaten nicht aus Versehen treffen; Eindringlinge schon. */
    @EventHandler(priority = EventPriority.HIGH, ignoreCancelled = true)
    public void freundlichesFeuer(org.bukkit.event.entity.EntityDamageByEntityEvent e) {
        if (!istSoldat(e.getEntity())) return;
        Entity a = e.getDamager() instanceof org.bukkit.entity.Projectile pr && pr.getShooter() instanceof Entity s ? s : e.getDamager();
        if (a instanceof Player p && (herrscher.test(p) || istKi.test(p)) || istSoldat(a)) e.setCancelled(true);
    }

    @EventHandler
    public void gefallen(EntityDeathEvent e) {
        if (!istSoldat(e.getEntity())) return;
        e.getDrops().clear();
        e.setDroppedExp(0);
    }

    @EventHandler(ignoreCancelled = true)
    public void nichtBrennen(EntityCombustEvent e) {
        if (istSoldat(e.getEntity()) && !(e instanceof org.bukkit.event.entity.EntityCombustByEntityEvent)) e.setCancelled(true);
    }

    @EventHandler(ignoreCancelled = true)
    public void nichtVerwandeln(EntityTransformEvent e) {
        if (istSoldat(e.getEntity())) e.setCancelled(true); // kein Ertrinken-zu-Ertrunkenem
    }

    // ---------- Befehle ----------

    private void aufmarsch(Player p, int anzahl) {
        Location m = p.getLocation();
        float blick = m.getYaw();
        double rad = Math.toRadians(blick);
        // Formation vor einem: Reihen zu 10, 2 Blöcke Abstand, alle schauen zu einem
        int reihen = (anzahl + 9) / 10;
        int n = 0;
        for (int r = 0; r < reihen && n < anzahl; r++) {
            for (int s = 0; s < 10 && n < anzahl; s++, n++) {
                double vor = 4 + r * 2, seite = (s - 4.5) * 2;
                double x = m.getX() - Math.sin(rad) * vor + Math.cos(rad) * seite;
                double z = m.getZ() + Math.cos(rad) * vor + Math.sin(rad) * seite;
                Location o = new Location(m.getWorld(), x, m.getY(), z, blick + 180, 0);
                Block b = o.getBlock();
                for (int i = 0; i < 6 && !b.isEmpty(); i++) b = b.getRelative(0, 1, 0);
                for (int i = 0; i < 8 && b.getRelative(0, -1, 0).isEmpty(); i++) b = b.getRelative(0, -1, 0);
                o.setY(b.getY());
                soldat(o, true);
            }
        }
        p.getWorld().playSound(m, Sound.EVENT_RAID_HORN, 2f, 0.6f);
    }

    @Override
    public boolean onCommand(CommandSender sender, Command command, String label, String[] args) {
        Player p = sender instanceof Player x ? x : null;
        if (!sender.isOp() && !(p != null && herrscher.test(p))) {
            sender.sendMessage(Component.text("Unbekannter Befehl.", NamedTextColor.RED));
            return true;
        }
        String unter = args.length > 0 ? args[0].toLowerCase(java.util.Locale.ROOT) : "status";
        if (command.getName().equalsIgnoreCase("film")) {
            if (unter.equals("an") || unter.equals("aus")) {
                plugin.getConfig().set("armee.film", unter.equals("an"));
                plugin.saveConfig();
            }
            sender.sendMessage(Component.text("Film-Modus: " + (film() ? "AN – die Armee jagt Eindringlinge im Nether, Claude darf angreifen" : "aus – alle friedlich")
                + ". Reserve: " + reserve() + " Soldaten.", NamedTextColor.DARK_RED));
            return true;
        }
        switch (unter) {
            case "aufmarsch" -> {
                if (p == null) return true;
                int n = args.length > 1 ? Math.min(200, Math.max(1, Integer.parseInt(args[1]))) : 30;
                aufmarsch(p, n);
                sender.sendMessage(Component.text(n + " Soldaten stehen bereit. /armee weg räumt sie wieder ab.", NamedTextColor.DARK_RED));
            }
            case "marsch" -> {
                Block b = p == null ? null : p.getTargetBlockExact(120);
                if (b == null) {
                    sender.sendMessage(Component.text("Schau auf den Ort, zu dem die Armee marschieren soll.", NamedTextColor.RED));
                    return true;
                }
                folgt = null;
                marschZiel = b.getLocation().add(0.5, 1, 0.5);
                sender.sendMessage(Component.text("Die Armee marschiert.", NamedTextColor.DARK_RED));
            }
            case "folgen" -> {
                folgt = p;
                marschZiel = null;
                sender.sendMessage(Component.text("Die Armee folgt dir.", NamedTextColor.DARK_RED));
            }
            case "halt" -> {
                folgt = null;
                marschZiel = null;
                for (World w : Bukkit.getWorlds()) for (Zombie z : w.getEntitiesByClass(Zombie.class)) {
                    if (z.getPersistentDataContainer().has(FORMATION)) {
                        z.getPathfinder().stopPathfinding();
                        z.setAware(false);
                    }
                }
                sender.sendMessage(Component.text("Die Armee steht.", NamedTextColor.DARK_RED));
            }
            case "springen", "sprung" -> {
                for (World w : Bukkit.getWorlds()) for (Zombie z : w.getEntitiesByClass(Zombie.class)) {
                    if (z.getPersistentDataContainer().has(FORMATION) && z.isOnGround()) z.setVelocity(z.getVelocity().setY(0.55));
                }
                if (p != null) p.getWorld().playSound(p.getLocation(), Sound.ENTITY_ZOMBIE_AMBIENT, 1.5f, 0.5f);
            }
            case "weg" -> {
                int n = 0;
                for (World w : Bukkit.getWorlds()) for (Zombie z : w.getEntitiesByClass(Zombie.class)) if (istSoldat(z)) {
                    z.remove();
                    n++;
                }
                sender.sendMessage(Component.text(n + " Soldaten abgezogen.", NamedTextColor.GRAY));
            }
            case "reserve" -> {
                if (args.length > 1) setzeReserve(Integer.parseInt(args[1]));
                sender.sendMessage(Component.text("Reserve: " + reserve() + " Soldaten.", NamedTextColor.DARK_RED));
            }
            default -> sender.sendMessage(Component.text("/armee aufmarsch [anzahl] | marsch | folgen | halt | springen | weg | reserve [zahl]   /film an|aus", NamedTextColor.YELLOW));
        }
        return true;
    }
}
