package dev.bernard.server;

import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.ThreadLocalRandom;
import java.util.function.Predicate;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;
import org.bukkit.Bukkit;
import org.bukkit.Material;
import org.bukkit.NamespacedKey;
import org.bukkit.Statistic;
import org.bukkit.enchantments.Enchantment;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.entity.PlayerDeathEvent;
import org.bukkit.event.player.PlayerJoinEvent;
import org.bukkit.event.player.PlayerRespawnEvent;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.PlayerInventory;
import org.bukkit.persistence.PersistentDataType;
import org.bukkit.plugin.Plugin;
import org.bukkit.potion.PotionEffect;
import org.bukkit.potion.PotionEffectType;

/**
 * Startpaket und Todesregeln.
 * <ul>
 * <li>Beim ersten Beitreten: Turbo-Elytra, Eisenrüstung und Eisenwerkzeug mit ordentlichen Verzauberungen, Essen.</li>
 * <li>Die erste Spielstunde: Schnelligkeit I und Resistenz I.</li>
 * <li>Tod: Man behält sein Inventar, verliert aber ein zufälliges Item (es fällt auf den Boden) und einen Teil seiner
 * Münzen (als Beutel). Respawn immer am Spawn (macht die Spawnzone).</li>
 * </ul>
 */
final class Neulinge implements Listener, Runnable {

    static final NamespacedKey STARTPAKET = new NamespacedKey("bernard", "startpaket");
    static final long ERSTE_STUNDE_TICKS = 72_000;

    private final Geld geld;
    private final Predicate<Player> istKi;
    private final double geldAnteil;

    Neulinge(Plugin plugin, Geld geld, Predicate<Player> istKi) {
        this.geld = geld;
        this.istKi = istKi;
        this.geldAnteil = plugin.getConfig().getDouble("tod.geld_anteil", 0.1);
    }

    private static ItemStack verzaubert(Material m, Object... paare) {
        ItemStack i = ItemStack.of(m);
        for (int k = 0; k < paare.length; k += 2) i.addEnchantment((Enchantment) paare[k], (Integer) paare[k + 1]);
        return i;
    }

    static List<ItemStack> startpaket() {
        Enchantment schutz = Enchantment.PROTECTION, haltbar = Enchantment.UNBREAKING, effizienz = Enchantment.EFFICIENCY;
        return List.of(
            verzaubert(Material.IRON_HELMET, schutz, 2, haltbar, 2),
            verzaubert(Material.IRON_CHESTPLATE, schutz, 2, haltbar, 2),
            verzaubert(Material.IRON_LEGGINGS, schutz, 2, haltbar, 2),
            verzaubert(Material.IRON_BOOTS, schutz, 2, haltbar, 2, Enchantment.FEATHER_FALLING, 2),
            verzaubert(Material.IRON_SWORD, Enchantment.SHARPNESS, 2, haltbar, 2),
            verzaubert(Material.IRON_PICKAXE, effizienz, 2, haltbar, 2),
            verzaubert(Material.IRON_AXE, effizienz, 2, haltbar, 2),
            verzaubert(Material.IRON_SHOVEL, effizienz, 2, haltbar, 2),
            ItemStack.of(Material.BREAD, 16),
            ItemStack.of(Material.TORCH, 16),
            ItemStack.of(Material.GOLDEN_SHOVEL)); // für Grundstücke
    }

    @EventHandler(priority = EventPriority.HIGH)
    public void beitreten(PlayerJoinEvent e) {
        Player p = e.getPlayer();
        if (istKi.test(p)) return;
        if (!p.getPersistentDataContainer().has(STARTPAKET)) {
            p.getPersistentDataContainer().set(STARTPAKET, PersistentDataType.BOOLEAN, true);
            PlayerInventory inv = p.getInventory();
            inv.setHelmet(startpaket().get(0));
            inv.setLeggings(startpaket().get(2));
            inv.setBoots(startpaket().get(3));
            inv.setChestplate(TurboElytra.neu());
            for (ItemStack i : startpaket().subList(4, startpaket().size())) inv.addItem(i);
            inv.addItem(startpaket().get(1)); // Brustpanzer ins Inventar, angezogen ist die Elytra
            p.sendMessage(Component.text("Willkommen! Du hast eine Turbo-Elytra (für immer), Eisenausrüstung und in der ersten "
                + "Stunde Schnelligkeit und Resistenz. Shift+F mit der Elytra: teleportieren. Grundstück: goldene Schaufel.", NamedTextColor.AQUA));
        }
        TurboElytra.gibFallsFehlt(p);
        bonus(p);
    }

    @EventHandler
    public void respawn(PlayerRespawnEvent e) {
        Player p = e.getPlayer();
        if (istKi.test(p)) return;
        Bukkit.getScheduler().runTask(Bukkit.getPluginManager().getPlugin("BernardServer"), () -> {
            TurboElytra.gibFallsFehlt(p);
            bonus(p);
        });
    }

    /** Wirkungen für die erste Spielstunde, so lange, wie davon noch übrig ist. */
    static void bonus(Player p) {
        long gespielt = p.getStatistic(Statistic.PLAY_ONE_MINUTE); // in Ticks
        long rest = ERSTE_STUNDE_TICKS - gespielt;
        if (rest <= 0) return;
        int dauer = (int) Math.min(rest, Integer.MAX_VALUE);
        p.addPotionEffect(new PotionEffect(PotionEffectType.SPEED, dauer, 0, true, false, true));
        p.addPotionEffect(new PotionEffect(PotionEffectType.RESISTANCE, dauer, 0, true, false, true));
    }

    /** Jede Minute: falls Milch o. Ä. die Wirkungen genommen hat, in der ersten Stunde wieder geben. */
    @Override
    public void run() {
        for (Player p : Bukkit.getOnlinePlayers()) {
            if (!istKi.test(p) && !p.hasPotionEffect(PotionEffectType.SPEED)) bonus(p);
        }
    }

    @EventHandler(priority = EventPriority.HIGH)
    public void tod(PlayerDeathEvent e) {
        Player p = e.getEntity();
        e.setKeepInventory(true);
        e.setKeepLevel(true);
        e.getDrops().clear();
        e.setDroppedExp(0);
        if (istKi.test(p)) return;
        // ein zufälliges Item verlieren (nicht die Turbo-Elytra)
        PlayerInventory inv = p.getInventory();
        List<Integer> plaetze = new ArrayList<>();
        for (int i = 0; i < inv.getSize(); i++) {
            ItemStack item = inv.getItem(i);
            if (item != null && !item.isEmpty() && !TurboElytra.ist(item) && Geld.wert(item) == 0) plaetze.add(i);
        }
        String verloren = null;
        if (!plaetze.isEmpty()) {
            int platz = plaetze.get(ThreadLocalRandom.current().nextInt(plaetze.size()));
            ItemStack item = inv.getItem(platz);
            verloren = item.getAmount() + "× " + item.getType().name().toLowerCase();
            p.getWorld().dropItemNaturally(p.getLocation(), item.clone());
            inv.setItem(platz, null);
        }
        long weg = (long) Math.floor(geld.stand(p.getUniqueId()) * geldAnteil);
        if (weg > 0 && geld.abbuchen(p.getUniqueId(), weg)) geld.lasseFallen(p.getLocation(), weg);
        p.sendMessage(Component.text("Du hast " + (verloren == null ? "kein Item" : verloren) + " verloren"
            + (weg > 0 ? " und " + Geld.muenzen(weg) + " fallen gelassen" : "") + ". Der Rest bleibt bei dir.", NamedTextColor.GRAY));
    }
}
