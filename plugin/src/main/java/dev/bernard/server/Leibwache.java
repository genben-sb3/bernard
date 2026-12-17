package dev.bernard.server;

import io.papermc.paper.datacomponent.DataComponentTypes;
import io.papermc.paper.datacomponent.item.ItemLore;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.UUID;
import java.util.function.Predicate;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;
import net.kyori.adventure.text.format.TextDecoration;
import org.bukkit.Bukkit;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.NamespacedKey;
import org.bukkit.Sound;
import org.bukkit.command.Command;
import org.bukkit.command.CommandExecutor;
import org.bukkit.command.CommandSender;
import org.bukkit.entity.Entity;
import org.bukkit.entity.LivingEntity;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.block.Action;
import org.bukkit.event.entity.EntityDamageByEntityEvent;
import org.bukkit.event.player.PlayerInteractEvent;
import org.bukkit.event.player.PlayerJoinEvent;
import org.bukkit.event.player.PlayerTeleportEvent;
import org.bukkit.inventory.ItemStack;
import org.bukkit.persistence.PersistentDataType;
import org.bukkit.plugin.Plugin;
import org.bukkit.util.RayTraceResult;
import org.bukkit.util.Vector;

/**
 * Lonedges Leibwache und seine Ausrüstung.
 * <ul>
 * <li>Wachen: echte Bot-Spieler (config wachen.namen, laufen über src/wachen.ts). Sie bekommen beim Beitreten ihre
 * Ausrüstung, folgen dem Herrscher überallhin (bei Abstand über 48 Blöcken oder anderer Welt holt das Plugin sie nach)
 * und greifen an, wen er als Ziel markiert (/wache ziel &lt;spieler&gt;) oder wer ihn angreift. Befehle an die Bots gehen
 * als Systemnachricht „[wache] …“.</li>
 * <li>Ziele: Gegen ein markiertes Ziel dürfen KI-Bots kämpfen, auch ohne Film-Modus (Schutzregeln fragt istZiel).</li>
 * <li>Ausrüstung (/wache ausruestung [spieler]): Drachenschwingen, Ewige Raketen (werden beim Boosten nicht verbraucht)
 * und Lonedges Streitkolben mit Zielhilfe: Ein Schlag ins Leere trifft den nächsten Gegner im Blickkegel bis 6 Blöcke.</li>
 * </ul>
 */
final class Leibwache implements Listener, CommandExecutor, Runnable {

    static final NamespacedKey EWIG = new NamespacedKey("bernard", "ewige_rakete");
    static final NamespacedKey KOLBEN = new NamespacedKey("bernard", "lonedges_streitkolben");

    private final Plugin plugin;
    private final Predicate<Player> herrscher;
    private final Predicate<Entity> istKi;
    private final java.util.function.Function<Player, String> echterName;
    private final Map<UUID, Long> ziele = new HashMap<>(); // markierte Spieler → bis wann

    Leibwache(Plugin plugin, Predicate<Player> herrscher, Predicate<Entity> istKi, java.util.function.Function<Player, String> echterName) {
        this.plugin = plugin;
        this.herrscher = herrscher;
        this.istKi = istKi;
        this.echterName = echterName;
    }

    private List<String> namen() {
        return plugin.getConfig().getStringList("wachen.namen");
    }

    boolean istWache(Player p) {
        String n = echterName.apply(p);
        return namen().stream().anyMatch(w -> w.equalsIgnoreCase(n));
    }

    /** Darf ein KI-Bot diesem Spieler schaden? Ja, wenn der Herrscher ihn als Ziel markiert hat (oder er ihn angegriffen hat). */
    boolean istZiel(Player p) {
        Long bis = ziele.get(p.getUniqueId());
        return bis != null && bis > System.currentTimeMillis() && !herrscher.test(p) && !istKi.test(p);
    }

    private Player herr() {
        for (Player p : Bukkit.getOnlinePlayers()) if (herrscher.test(p) && !istKi.test(p)) return p;
        return null;
    }

    private void anWachen(String befehl) {
        for (Player p : Bukkit.getOnlinePlayers()) if (istWache(p)) p.sendMessage(Component.text("[wache] " + befehl));
    }

    private void markiere(Player ziel, long ms) {
        ziele.put(ziel.getUniqueId(), System.currentTimeMillis() + ms);
        anWachen("ziel " + ziel.getName());
    }

    // ---------- Ausrüstung ----------

    private static ItemStack benannt(Material m, String name, NamedTextColor farbe, String lore) {
        ItemStack i = ItemStack.of(m);
        i.setData(DataComponentTypes.ITEM_NAME, Component.text(name, farbe).decorate(TextDecoration.BOLD));
        i.setData(DataComponentTypes.LORE, ItemLore.lore(List.of(Component.text(lore, NamedTextColor.GRAY).decoration(TextDecoration.ITALIC, false))));
        return i;
    }

    static ItemStack ewigeRaketen() {
        ItemStack r = benannt(Material.FIREWORK_ROCKET, "Ewige Rakete", NamedTextColor.GOLD, "Wird beim Fliegen nie verbraucht");
        r.setAmount(1);
        r.setData(DataComponentTypes.ENCHANTMENT_GLINT_OVERRIDE, true);
        r.editPersistentDataContainer(pdc -> pdc.set(EWIG, PersistentDataType.BYTE, (byte) 1));
        return r;
    }

    static ItemStack streitkolben() {
        ItemStack k = benannt(Material.MACE, "Lonedges Streitkolben", NamedTextColor.DARK_RED, "Verfehlt nie");
        k.addUnsafeEnchantment(org.bukkit.Registry.ENCHANTMENT.getOrThrow(NamespacedKey.minecraft("density")), 10);
        k.addUnsafeEnchantment(org.bukkit.Registry.ENCHANTMENT.getOrThrow(NamespacedKey.minecraft("breach")), 4);
        k.addUnsafeEnchantment(org.bukkit.Registry.ENCHANTMENT.getOrThrow(NamespacedKey.minecraft("wind_burst")), 3);
        k.addUnsafeEnchantment(org.bukkit.Registry.ENCHANTMENT.getOrThrow(NamespacedKey.minecraft("fire_aspect")), 2);
        k.setData(DataComponentTypes.UNBREAKABLE);
        k.setData(DataComponentTypes.RARITY, org.bukkit.inventory.ItemRarity.EPIC);
        k.editPersistentDataContainer(pdc -> pdc.set(KOLBEN, PersistentDataType.BYTE, (byte) 1));
        return k;
    }

    static ItemStack drachenschwingen() {
        ItemStack e = benannt(Material.ELYTRA, "Drachenschwingen", NamedTextColor.DARK_PURPLE, "Unzerbrechlich");
        e.setData(DataComponentTypes.UNBREAKABLE);
        return e;
    }

    void gibAusruestung(Player p) {
        for (ItemStack i : new ItemStack[] {drachenschwingen(), ewigeRaketen(), streitkolben()}) {
            p.getInventory().addItem(i).values().forEach(rest -> p.getWorld().dropItem(p.getLocation(), rest));
        }
    }

    /** Ewige Raketen werden beim Elytra-Boost nicht verbraucht (nur für Herrscher und KI-Bots). */
    @EventHandler(ignoreCancelled = true)
    public void boost(com.destroystokyo.paper.event.player.PlayerElytraBoostEvent e) {
        ItemStack r = e.getItemStack();
        if (r.getPersistentDataContainer().has(EWIG) && (herrscher.test(e.getPlayer()) || istKi.test(e.getPlayer()))) e.setShouldConsume(false);
    }

    /** Zielhilfe: Schlägt der Träger des Streitkolbens daneben, trifft er den nächsten Gegner im Blickkegel. */
    @EventHandler(priority = EventPriority.HIGH)
    public void danebenGeschlagen(PlayerInteractEvent e) {
        if (e.getAction() != Action.LEFT_CLICK_AIR && e.getAction() != Action.LEFT_CLICK_BLOCK) return;
        Player p = e.getPlayer();
        ItemStack hand = p.getInventory().getItemInMainHand();
        if (!hand.getPersistentDataContainer().has(KOLBEN) || !(herrscher.test(p) || istKi.test(p))) return;
        LivingEntity ziel = imKegel(p, 6, 35);
        if (ziel != null) p.attack(ziel);
    }

    private LivingEntity imKegel(Player p, double reichweite, double grad) {
        Vector blick = p.getEyeLocation().getDirection().normalize();
        LivingEntity beste = null;
        double besterWinkel = Math.toRadians(grad);
        for (Entity en : p.getNearbyEntities(reichweite, reichweite, reichweite)) {
            if (!(en instanceof LivingEntity le) || en.isDead() || en instanceof org.bukkit.entity.ArmorStand) continue;
            if (en instanceof Player x && (herrscher.test(x) || istKi.test(x) || x.getGameMode() == org.bukkit.GameMode.SPECTATOR)) continue;
            if (Armee.istSoldat(en) || en instanceof org.bukkit.entity.Villager) continue;
            Vector zu = le.getBoundingBox().getCenter().subtract(p.getEyeLocation().toVector());
            if (zu.length() > reichweite) continue;
            double winkel = blick.angle(zu.normalize());
            if (winkel < besterWinkel) {
                RayTraceResult frei = p.getWorld().rayTraceBlocks(p.getEyeLocation(), zu.clone().normalize(), zu.length());
                if (frei != null && frei.getHitBlock() != null) continue; // keine Treffer durch Wände
                besterWinkel = winkel;
                beste = le;
            }
        }
        return beste;
    }

    // ---------- Wachen ----------

    @EventHandler
    public void beitreten(PlayerJoinEvent e) {
        Player p = e.getPlayer();
        if (!istWache(p)) return;
        Bukkit.getScheduler().runTaskLater(plugin, () -> {
            if (!p.isOnline()) return;
            var inv = p.getInventory();
            inv.clear();
            inv.setHelmet(Armee.ruestung(Material.NETHERITE_HELMET));
            inv.setChestplate(Armee.ruestung(Material.NETHERITE_CHESTPLATE));
            inv.setLeggings(Armee.ruestung(Material.NETHERITE_LEGGINGS));
            inv.setBoots(Armee.ruestung(Material.NETHERITE_BOOTS));
            inv.setItem(0, Armee.schwert());
            inv.setItemInOffHand(Armee.schild());
            for (int i = 1; i < 5; i++) inv.setItem(i, ItemStack.of(Material.GOLDEN_APPLE, 16));
            Player h = herr();
            if (h != null) p.teleportAsync(h.getLocation(), PlayerTeleportEvent.TeleportCause.PLUGIN);
        }, 20);
    }

    /** Wer den Herrscher angreift, wird für 2 Minuten zum Ziel der Wachen. */
    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
    public void herrAngegriffen(EntityDamageByEntityEvent e) {
        if (!(e.getEntity() instanceof Player h) || !herrscher.test(h)) return;
        Entity a = e.getDamager() instanceof org.bukkit.entity.Projectile pr && pr.getShooter() instanceof Entity s ? s : e.getDamager();
        if (a instanceof Player angreifer && !herrscher.test(angreifer) && !istKi.test(angreifer)) markiere(angreifer, 120_000);
        else if (a instanceof org.bukkit.entity.Monster m) anWachen("mob " + m.getUniqueId());
    }

    /** Jede Sekunde: Wachen, die zu weit weg oder in einer anderen Welt sind, zum Herrscher holen. */
    @Override
    public void run() {
        Player h = herr();
        if (h == null) return;
        ziele.values().removeIf(bis -> bis < System.currentTimeMillis());
        int i = 0;
        for (Player w : Bukkit.getOnlinePlayers()) {
            if (!istWache(w)) continue;
            i++;
            boolean weg = !w.getWorld().equals(h.getWorld()) || w.getLocation().distanceSquared(h.getLocation()) > 48 * 48;
            if (weg && !w.isDead()) {
                double winkel = i * Math.PI / 5;
                Location neben = h.getLocation().clone().add(Math.cos(winkel) * 2.5, 0, Math.sin(winkel) * 2.5);
                w.teleportAsync(neben, PlayerTeleportEvent.TeleportCause.PLUGIN);
            }
        }
    }

    @Override
    public boolean onCommand(CommandSender sender, Command command, String label, String[] args) {
        Player p = sender instanceof Player x ? x : null;
        if (!sender.isOp() && !(p != null && herrscher.test(p))) {
            sender.sendMessage(Component.text("Unbekannter Befehl.", NamedTextColor.RED));
            return true;
        }
        String unter = args.length > 0 ? args[0].toLowerCase(Locale.ROOT) : "";
        switch (unter) {
            case "ziel", "angriff" -> {
                Player ziel = args.length > 1 ? Bukkit.getPlayerExact(args[1]) : null;
                if (ziel == null || herrscher.test(ziel) || istKi.test(ziel)) {
                    sender.sendMessage(Component.text("/wache ziel <spieler> (nicht du selbst, nicht deine Bots)", NamedTextColor.RED));
                    return true;
                }
                markiere(ziel, 10 * 60_000);
                sender.sendMessage(Component.text("Die Wache jagt jetzt " + ziel.getName() + " (10 Minuten oder bis /wache frei).", NamedTextColor.DARK_RED));
                if (p != null) p.playSound(p.getLocation(), Sound.EVENT_RAID_HORN, 1f, 1.2f);
            }
            case "frei" -> {
                ziele.clear();
                anWachen("frei");
                sender.sendMessage(Component.text("Die Wache lässt ab und kehrt zu dir zurück.", NamedTextColor.GRAY));
            }
            case "halt", "folgen" -> {
                anWachen(unter);
                sender.sendMessage(Component.text(unter.equals("halt") ? "Die Wache bleibt stehen." : "Die Wache folgt dir.", NamedTextColor.GRAY));
            }
            case "ausruestung" -> {
                Player wer = args.length > 1 ? Bukkit.getPlayerExact(args[1]) : p;
                if (wer == null || !(herrscher.test(wer) || istKi.test(wer))) {
                    sender.sendMessage(Component.text("Nur für dich und deine Bots (z. B. /wache ausruestung Claude).", NamedTextColor.RED));
                    return true;
                }
                gibAusruestung(wer);
                sender.sendMessage(Component.text(wer.getName() + " hat Drachenschwingen, Ewige Raketen und Lonedges Streitkolben.", NamedTextColor.GOLD));
            }
            default -> sender.sendMessage(Component.text("/wache ziel <spieler> | frei | halt | folgen | ausruestung [spieler]", NamedTextColor.YELLOW));
        }
        return true;
    }
}
