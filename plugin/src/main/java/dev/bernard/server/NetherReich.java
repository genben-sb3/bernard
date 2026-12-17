package dev.bernard.server;

import io.papermc.paper.datacomponent.DataComponentTypes;
import java.io.File;
import java.io.IOException;
import java.time.Duration;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ThreadLocalRandom;
import java.util.function.Predicate;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;
import net.kyori.adventure.text.format.TextDecoration;
import net.kyori.adventure.title.Title;
import org.bukkit.Bukkit;
import org.bukkit.Chunk;
import org.bukkit.ChunkSnapshot;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.NamespacedKey;
import org.bukkit.Sound;
import org.bukkit.World;
import org.bukkit.block.data.BlockData;
import org.bukkit.configuration.file.YamlConfiguration;
import org.bukkit.entity.Item;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.block.BlockDropItemEvent;
import org.bukkit.event.entity.EntityTargetLivingEntityEvent;
import org.bukkit.event.player.PlayerChangedWorldEvent;
import org.bukkit.event.player.PlayerPortalEvent;
import org.bukkit.event.world.ChunkLoadEvent;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.CompassMeta;
import org.bukkit.persistence.PersistentDataType;
import org.bukkit.plugin.Plugin;
import org.bukkit.potion.PotionEffect;
import org.bukkit.potion.PotionEffectType;

/**
 * Lonedges Reich: der ganze Nether gehört den Kastell-Besitzern („Herrscher“).
 * <ul>
 * <li>Keine Schätze für andere: Netherit-Erz, Nethergold-Erz, Quarz-Erz und vergoldeter Schwarzstein werden zu Netherrack
 * bzw. Schwarzstein, in jedem Chunk einmal beim Laden (neue Chunks entstehen über das Datapack schon ohne).</li>
 * <li>Herrscher: Feuerresistenz, Stärke, Tempo und Eile im Nether; die Mobs des Nethers greifen sie nicht an.</li>
 * <li>Wer sonst den Nether betritt, sieht, wessen Reich das ist, und der Herrscherkompass meldet ihn: Ping im Chat,
 * die Nadel zeigt auf den nächsten Eindringling.</li>
 * <li>Tribut: Von allem, was andere im Nether abbauen, geht ein Zehntel an die Herrscher (/kastell tribut holt es ab).</li>
 * <li>Grenze: /kastell grenze zu lässt nur noch Herrscher durch Portale in den Nether.</li>
 * </ul>
 */
final class NetherReich implements Listener, Runnable {

    static final NamespacedKey ERZFREI = new NamespacedKey("bernard", "erzfrei");
    static final NamespacedKey KOMPASS = new NamespacedKey("bernard", "herrscherkompass");
    private static final Map<Material, BlockData> ERSATZ = Map.of(
        Material.ANCIENT_DEBRIS, Material.NETHERRACK.createBlockData(),
        Material.NETHER_GOLD_ORE, Material.NETHERRACK.createBlockData(),
        Material.NETHER_QUARTZ_ORE, Material.NETHERRACK.createBlockData(),
        Material.GILDED_BLACKSTONE, Material.BLACKSTONE.createBlockData());

    private final Plugin plugin;
    private final Predicate<Player> herrscher;
    private final File tributDatei;
    private final Map<UUID, Long> gemeldet = new HashMap<>();

    NetherReich(Plugin plugin, Predicate<Player> herrscher) {
        this.plugin = plugin;
        this.herrscher = herrscher;
        this.tributDatei = new File(plugin.getDataFolder(), "tribut.yml");
    }

    private static boolean imNether(Player p) {
        return p.getWorld().getEnvironment() == World.Environment.NETHER;
    }

    private String name() {
        return plugin.getConfig().getString("kastell.herrscher_name", "Lonedge");
    }

    // ---------- Keine Erze ----------

    @EventHandler
    public void chunkLaden(ChunkLoadEvent e) {
        if (e.getWorld().getEnvironment() == World.Environment.NETHER) entferneErze(e.getChunk());
    }

    /** Ersetzt die Erze eines Chunks (nur unter dem Dach) und merkt sich, dass er sauber ist. */
    static int entferneErze(Chunk c) {
        if (c.getPersistentDataContainer().has(ERZFREI)) return 0;
        int n = 0;
        boolean irgendwas = false;
        for (Material m : ERSATZ.keySet()) irgendwas |= c.contains(m.createBlockData());
        if (irgendwas) {
            ChunkSnapshot s = c.getChunkSnapshot(false, false, false);
            for (int y = 0; y < 128; y++) for (int x = 0; x < 16; x++) for (int z = 0; z < 16; z++) {
                BlockData neu = ERSATZ.get(s.getBlockType(x, y, z));
                if (neu != null) {
                    c.getBlock(x, y, z).setBlockData(neu, false);
                    n++;
                }
            }
        }
        c.getPersistentDataContainer().set(ERZFREI, PersistentDataType.BYTE, (byte) 1);
        return n;
    }

    // ---------- Herrscher ----------

    /** Jede Sekunde: Kräfte der Herrscher auffrischen, Eindringlinge melden, Kompassnadeln ausrichten. */
    @Override
    public void run() {
        List<Player> eindringlinge = new ArrayList<>();
        for (Player p : Bukkit.getOnlinePlayers()) if (imNether(p) && !herrscher.test(p) && p.getGameMode() != org.bukkit.GameMode.SPECTATOR) eindringlinge.add(p);
        for (Player p : Bukkit.getOnlinePlayers()) {
            if (!herrscher.test(p)) continue;
            if (imNether(p)) {
                for (PotionEffectType t : new PotionEffectType[] {PotionEffectType.FIRE_RESISTANCE, PotionEffectType.SPEED, PotionEffectType.HASTE}) {
                    p.addPotionEffect(new PotionEffect(t, 60, 0, true, false, true));
                }
                p.addPotionEffect(new PotionEffect(PotionEffectType.STRENGTH, 60, 1, true, false, true));
            }
            richteKompass(p, eindringlinge);
        }
        long jetzt = System.currentTimeMillis();
        for (Player e : eindringlinge) {
            if (jetzt - gemeldet.getOrDefault(e.getUniqueId(), 0L) < 120_000) continue; // höchstens alle 2 Minuten neu melden
            gemeldet.put(e.getUniqueId(), jetzt);
            Location o = e.getLocation();
            for (Player h : Bukkit.getOnlinePlayers()) {
                if (!herrscher.test(h) || !hatKompass(h)) continue;
                h.playSound(h.getLocation(), Sound.BLOCK_NOTE_BLOCK_BELL, 1f, 0.6f);
                h.sendMessage(Component.text("⚠ Eindringling im Reich: ", NamedTextColor.DARK_RED).decorate(TextDecoration.BOLD)
                    .append(Component.text(e.getName() + " bei " + o.getBlockX() + " " + o.getBlockY() + " " + o.getBlockZ(), NamedTextColor.RED).decoration(TextDecoration.BOLD, false)));
            }
        }
        gemeldet.keySet().removeIf(id -> eindringlinge.stream().noneMatch(p -> p.getUniqueId().equals(id)) && jetzt - gemeldet.get(id) > 600_000);
    }

    static ItemStack kompass() {
        ItemStack k = ItemStack.of(Material.COMPASS);
        k.setData(DataComponentTypes.ITEM_NAME, Component.text("Herrscherkompass", NamedTextColor.DARK_RED).decorate(TextDecoration.BOLD));
        k.setData(DataComponentTypes.LORE, io.papermc.paper.datacomponent.item.ItemLore.lore(List.of(
            Component.text("Zeigt auf den nächsten Eindringling im Nether", NamedTextColor.GRAY).decoration(TextDecoration.ITALIC, false))));
        k.setData(DataComponentTypes.ENCHANTMENT_GLINT_OVERRIDE, true);
        k.editPersistentDataContainer(pdc -> pdc.set(KOMPASS, PersistentDataType.BYTE, (byte) 1));
        return k;
    }

    private static boolean istKompass(ItemStack i) {
        return i != null && !i.isEmpty() && i.getPersistentDataContainer().has(KOMPASS);
    }

    private static boolean hatKompass(Player p) {
        for (ItemStack i : p.getInventory().getContents()) if (istKompass(i)) return true;
        return false;
    }

    private static void richteKompass(Player h, List<Player> eindringlinge) {
        Player naechster = null;
        double beste = Double.MAX_VALUE;
        for (Player e : eindringlinge) {
            if (!e.getWorld().equals(h.getWorld())) continue;
            double d = e.getLocation().distanceSquared(h.getLocation());
            if (d < beste) {
                beste = d;
                naechster = e;
            }
        }
        for (ItemStack i : h.getInventory().getContents()) {
            if (!istKompass(i)) continue;
            Location ziel = naechster != null ? naechster.getLocation() : null;
            i.editMeta(CompassMeta.class, m -> {
                m.setLodestone(ziel);
                m.setLodestoneTracked(false);
            });
            if (naechster != null && h.getInventory().getItemInMainHand().equals(i)) {
                h.sendActionBar(Component.text("➤ " + naechster.getName() + " – " + (int) Math.sqrt(beste) + " Blöcke", NamedTextColor.RED));
            }
        }
    }

    @EventHandler(priority = EventPriority.HIGH, ignoreCancelled = true)
    public void mobsDienen(EntityTargetLivingEntityEvent e) {
        if (e.getTarget() instanceof Player p && herrscher.test(p) && imNether(p) && !(e.getEntity() instanceof Player)) e.setCancelled(true);
    }

    @EventHandler
    public void betreten(PlayerChangedWorldEvent e) {
        Player p = e.getPlayer();
        if (!imNether(p)) return;
        Title.Times zeit = Title.Times.times(Duration.ofMillis(500), Duration.ofSeconds(3), Duration.ofSeconds(1));
        if (herrscher.test(p)) {
            p.showTitle(Title.title(Component.text("Willkommen zurück", NamedTextColor.DARK_RED), Component.text("Herrscher " + name(), NamedTextColor.GOLD), zeit));
        } else {
            p.showTitle(Title.title(Component.text("Das Reich von " + name(), NamedTextColor.DARK_RED).decorate(TextDecoration.BOLD),
                Component.text("Alles hier gehört ihm.", NamedTextColor.GRAY), zeit));
            p.playSound(p.getLocation(), Sound.ENTITY_WITHER_AMBIENT, 0.5f, 0.6f);
        }
    }

    @EventHandler(priority = EventPriority.HIGH, ignoreCancelled = true)
    public void grenze(PlayerPortalEvent e) {
        if (!plugin.getConfig().getBoolean("kastell.grenze_zu", false) || herrscher.test(e.getPlayer())) return;
        if (e.getTo() != null && e.getTo().getWorld() != null && e.getTo().getWorld().getEnvironment() == World.Environment.NETHER) {
            e.setCancelled(true);
            e.getPlayer().sendActionBar(Component.text("Das Reich von " + name() + " ist geschlossen.", NamedTextColor.DARK_RED));
        }
    }

    // ---------- Tribut ----------

    @EventHandler(priority = EventPriority.HIGH, ignoreCancelled = true)
    public void tribut(BlockDropItemEvent e) {
        Player p = e.getPlayer();
        if (!imNether(p) || herrscher.test(p) || e.getItems().isEmpty()) return;
        YamlConfiguration y = null;
        for (var it = e.getItems().iterator(); it.hasNext(); ) {
            Item drop = it.next();
            if (ThreadLocalRandom.current().nextDouble() >= 0.1) continue;
            if (y == null) y = YamlConfiguration.loadConfiguration(tributDatei);
            List<ItemStack> liste = new ArrayList<>();
            for (Object o : y.getList("items", List.of())) if (o instanceof ItemStack s) liste.add(s);
            if (liste.size() < 2000) liste.add(drop.getItemStack());
            y.set("items", liste);
            it.remove();
            p.sendActionBar(Component.text("Ein Zehntel gehört " + name() + ".", NamedTextColor.DARK_RED));
        }
        if (y != null) {
            try {
                y.save(tributDatei);
            } catch (IOException ex) {
                plugin.getLogger().warning("tribut.yml: " + ex.getMessage());
            }
        }
    }

    /** Gibt den gesammelten Tribut aus. Liefert die Anzahl Stapel. */
    int tributAbholen(Player h) {
        YamlConfiguration y = YamlConfiguration.loadConfiguration(tributDatei);
        int n = 0;
        for (Object o : y.getList("items", List.of())) {
            if (o instanceof ItemStack s) {
                h.getInventory().addItem(s).values().forEach(rest -> h.getWorld().dropItem(h.getLocation(), rest));
                n++;
            }
        }
        y.set("items", List.of());
        try {
            y.save(tributDatei);
        } catch (IOException ex) {
            plugin.getLogger().warning("tribut.yml: " + ex.getMessage());
        }
        return n;
    }
}
