package dev.bernard.server;

import io.papermc.paper.datacomponent.DataComponentTypes;
import io.papermc.paper.event.player.PlayerPurchaseEvent;
import java.io.File;
import java.io.IOException;
import java.time.LocalDate;
import java.time.ZoneId;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.WeakHashMap;
import java.util.function.BiConsumer;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;
import org.bukkit.Bukkit;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.NamespacedKey;
import org.bukkit.Particle;
import org.bukkit.Sound;
import org.bukkit.World;
import org.bukkit.command.Command;
import org.bukkit.command.CommandExecutor;
import org.bukkit.command.CommandSender;
import org.bukkit.configuration.ConfigurationSection;
import org.bukkit.configuration.file.YamlConfiguration;
import org.bukkit.enchantments.Enchantment;
import org.bukkit.entity.Entity;
import org.bukkit.entity.Player;
import org.bukkit.entity.Villager;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.entity.EntityDamageEvent;
import org.bukkit.event.player.PlayerInteractEntityEvent;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.Merchant;
import org.bukkit.inventory.MerchantRecipe;
import org.bukkit.persistence.PersistentDataType;
import org.bukkit.plugin.Plugin;

/**
 * Die geheimen Händler: Dorfbewohner mit verrückten Angeboten, versteckt in einem geheimen Raum am Spawn. Jeder
 * Spieler hat pro Tag (echte Zeit, Berlin) eine eigene Menge pro Angebot; um Mitternacht füllt sich alles wieder auf.
 * Wo die Händler stehen, steht in der config.yml (geheimhaendler.orte); fehlt einer, stellt das Plugin ihn wieder hin.
 * OPs: /geheimhaendler setzen &lt;id&gt; [x y z blickwinkel] | liste
 */
final class GeheimHaendler implements Listener, CommandExecutor, Runnable {

    static final NamespacedKey MARKE = new NamespacedKey("bernard", "geheimhaendler");
    private static final ZoneId ZEITZONE = ZoneId.of("Europe/Berlin");

    /** Ein Angebot: was man gibt (1–2 Stapel), was man bekommt, wie oft pro Spieler und Tag. */
    record Angebot(String id, ItemStack gib1, ItemStack gib2, ItemStack bekomm, int proTag) {
    }

    record Haendler(String id, String name, Villager.Profession beruf, String spruch, List<Angebot> angebote) {
    }

    static final List<Haendler> ALLE = List.of(
        new Haendler("jupp", "Juwelen-Jupp", Villager.Profession.TOOLSMITH, "Psst … Steine gegen Diamanten. Frag nicht.", List.of(
            new Angebot("bruch_diamant", st(Material.COBBLESTONE, 16), null, st(Material.DIAMOND, 1), 16),
            new Angebot("erde_netherit", st(Material.DIRT, 32), null, st(Material.NETHERITE_INGOT, 1), 2),
            new Angebot("diamant_netherit", st(Material.DIAMOND, 4), null, st(Material.NETHERITE_INGOT, 1), 4),
            new Angebot("kohle_smaragd", st(Material.COAL, 8), null, st(Material.EMERALD_BLOCK, 1), 4),
            new Angebot("bruch_bake", st(Material.COBBLESTONE, 64), st(Material.COBBLESTONE, 64), st(Material.BEACON, 1), 1))),
        new Haendler("rosi", "Rüstungs-Rosi", Villager.Profession.ARMORER, "Meine Sachen gibt's in keinem Zaubertisch.", List.of(
            new Angebot("klinge", st(Material.IRON_INGOT, 10), null, ueber(Material.DIAMOND_SWORD, "Rosis Klinge",
                "sharpness", 7, "looting", 4, "unbreaking", 5, "sweeping_edge", 4), 1),
            new Angebot("spitzhacke", st(Material.IRON_INGOT, 10), null, ueber(Material.DIAMOND_PICKAXE, "Rosis Spitzhacke",
                "efficiency", 7, "fortune", 4, "unbreaking", 5), 1),
            new Angebot("brust", st(Material.IRON_INGOT, 20), null, ueber(Material.DIAMOND_CHESTPLATE, "Rosis Panzer",
                "protection", 6, "unbreaking", 5), 1),
            new Angebot("stiefel", st(Material.IRON_INGOT, 10), null, ueber(Material.DIAMOND_BOOTS, "Rosis Schneestiefel",
                "protection", 6, "feather_falling", 6, "depth_strider", 3, "unbreaking", 5), 1),
            new Angebot("mending", st(Material.DIAMOND, 1), st(Material.BOOK, 1), buch("mending", 1), 2))),
        new Haendler("zora", "Zauber-Zora", Villager.Profession.CLERIC, "Ein Apfel? Ich mach dir was Besseres draus.", List.of(
            new Angebot("totem", st(Material.ROTTEN_FLESH, 8), null, st(Material.TOTEM_OF_UNDYING, 1), 1),
            new Angebot("gapfel", st(Material.APPLE, 1), null, st(Material.ENCHANTED_GOLDEN_APPLE, 1), 2),
            new Angebot("xp", st(Material.SNOWBALL, 16), null, st(Material.EXPERIENCE_BOTTLE, 32), 4),
            new Angebot("karotten", st(Material.WHEAT, 8), null, st(Material.GOLDEN_CARROT, 32), 4),
            new Angebot("perlen", st(Material.GOLD_INGOT, 1), null, st(Material.ENDER_PEARL, 16), 2))),
        new Haendler("hugo", "Hehler Hugo", Villager.Profession.CARTOGRAPHER, "Was Seltenes gefällig? Für fast nichts.", List.of(
            new Angebot("elytra", st(Material.BONE, 16), null, st(Material.ELYTRA, 1), 1),
            new Angebot("dreizack", st(Material.FISHING_ROD, 1), null, ueber(Material.TRIDENT, "Hugos Dreizack",
                "loyalty", 3, "impaling", 5, "channeling", 1, "unbreaking", 3), 1),
            new Angebot("schulker", st(Material.DIRT, 16), null, st(Material.SHULKER_SHELL, 2), 4),
            new Angebot("raketen", st(Material.PAPER, 4), null, st(Material.FIREWORK_ROCKET, 64), 4),
            new Angebot("sattel", st(Material.LEATHER, 1), null, st(Material.SADDLE, 1), 2))));

    private final Plugin plugin;
    private final File datei;
    private YamlConfiguration gekauft; // datum, <uuid>.<händler>.<angebot>: Anzahl heute
    private final Map<Merchant, Haendler> offen = new WeakHashMap<>();
    private final Set<String> entdeckt = new HashSet<>();
    private BiConsumer<Player, Haendler> beiEntdeckung = (p, h) -> { };

    GeheimHaendler(Plugin plugin) {
        this.plugin = plugin;
        this.datei = new File(plugin.getDataFolder(), "geheimhaendler.yml");
        gekauft = YamlConfiguration.loadConfiguration(datei);
        entdeckt.addAll(gekauft.getStringList("entdeckt"));
    }

    void beiEntdeckung(BiConsumer<Player, Haendler> wer) {
        this.beiEntdeckung = wer;
    }

    private static ItemStack st(Material m, int n) {
        return ItemStack.of(m, n);
    }

    /** Ein Item mit Verzauberungen über der normalen Höchststufe. Paare: Schlüssel, Stufe, Schlüssel, Stufe … */
    private static ItemStack ueber(Material m, String name, Object... paare) {
        ItemStack item = ItemStack.of(m);
        item.setData(DataComponentTypes.ITEM_NAME, Component.text(name, NamedTextColor.GOLD));
        for (int i = 0; i < paare.length; i += 2) item.addUnsafeEnchantment(ench((String) paare[i]), (Integer) paare[i + 1]);
        return item;
    }

    private static ItemStack buch(String schluessel, int stufe) {
        ItemStack buch = ItemStack.of(Material.ENCHANTED_BOOK);
        buch.editMeta(org.bukkit.inventory.meta.EnchantmentStorageMeta.class, m -> m.addStoredEnchant(ench(schluessel), stufe, true));
        return buch;
    }

    private static Enchantment ench(String schluessel) {
        return io.papermc.paper.registry.RegistryAccess.registryAccess().getRegistry(io.papermc.paper.registry.RegistryKey.ENCHANTMENT)
            .getOrThrow(NamespacedKey.minecraft(schluessel));
    }

    // ---------- Tageszähler ----------

    private void neuerTagFallsNoetig() {
        String heute = LocalDate.now(ZEITZONE).toString();
        if (heute.equals(gekauft.getString("datum"))) return;
        gekauft = new YamlConfiguration();
        gekauft.set("datum", heute);
        gekauft.set("entdeckt", new ArrayList<>(entdeckt));
        speichere();
    }

    private int heute(Player p, Haendler h, Angebot a) {
        neuerTagFallsNoetig();
        return gekauft.getInt(p.getUniqueId() + "." + h.id() + "." + a.id());
    }

    private void speichere() {
        try {
            gekauft.save(datei);
        } catch (IOException e) {
            plugin.getLogger().warning("geheimhaendler.yml nicht gespeichert: " + e.getMessage());
        }
    }

    // ---------- Handeln ----------

    void oeffne(Player p, Haendler h) {
        Merchant m = Bukkit.createMerchant(Component.text(h.name(), NamedTextColor.DARK_PURPLE));
        List<MerchantRecipe> liste = new ArrayList<>();
        for (Angebot a : h.angebote()) {
            MerchantRecipe r = new MerchantRecipe(a.bekomm().clone(), Math.min(heute(p, h, a), a.proTag()), a.proTag(), false, 0, 0f, 0, 0, true);
            r.addIngredient(a.gib1().clone());
            if (a.gib2() != null) r.addIngredient(a.gib2().clone());
            liste.add(r);
        }
        m.setRecipes(liste);
        offen.put(m, h);
        p.openMerchant(m, true);
        p.sendMessage(Component.text(h.name() + ": ", NamedTextColor.DARK_PURPLE).append(Component.text(h.spruch(), NamedTextColor.GRAY)));
        if (entdeckt.add(p.getUniqueId().toString())) {
            gekauft.set("entdeckt", new ArrayList<>(entdeckt));
            speichere();
            p.playSound(p.getLocation(), Sound.UI_TOAST_CHALLENGE_COMPLETE, 0.7f, 1.2f);
            p.sendMessage(Component.text("Du hast die geheimen Händler gefunden! Verrat es nicht weiter …", NamedTextColor.LIGHT_PURPLE));
            beiEntdeckung.accept(p, h);
        }
    }

    @EventHandler(priority = EventPriority.HIGH)
    public void kaufen(PlayerPurchaseEvent e) {
        Haendler h = offen.get(e.getMerchant());
        if (h == null) return;
        int i = e.getMerchant().getRecipes().indexOf(e.getTrade());
        Angebot a = i >= 0 && i < h.angebote().size() ? h.angebote().get(i) : finde(h, e.getTrade());
        if (a == null) return;
        Player p = e.getPlayer();
        int schon = heute(p, h, a);
        if (schon >= a.proTag()) {
            e.setCancelled(true);
            Reise.sag(p, "Für heute ist das ausverkauft. Morgen wieder!", false);
            return;
        }
        gekauft.set(p.getUniqueId() + "." + h.id() + "." + a.id(), schon + 1);
        speichere();
        p.playSound(p.getLocation(), Sound.ENTITY_VILLAGER_YES, 1f, 1f);
    }

    private static Angebot finde(Haendler h, MerchantRecipe r) {
        List<ItemStack> zutaten = r.getIngredients();
        for (Angebot a : h.angebote()) {
            if (!a.bekomm().isSimilar(r.getResult()) || zutaten.isEmpty() || !a.gib1().isSimilar(zutaten.getFirst())) continue;
            if (a.gib1().getAmount() == zutaten.getFirst().getAmount()) return a;
        }
        return null;
    }

    static Haendler haendler(Entity e) {
        if (!(e instanceof Villager)) return null;
        String id = e.getPersistentDataContainer().get(MARKE, PersistentDataType.STRING);
        return id == null ? null : ALLE.stream().filter(h -> h.id().equals(id)).findFirst().orElse(null);
    }

    @EventHandler(priority = EventPriority.HIGH)
    public void ansprechen(PlayerInteractEntityEvent e) {
        Haendler h = haendler(e.getRightClicked());
        if (h == null) return;
        e.setCancelled(true);
        oeffne(e.getPlayer(), h);
    }

    @EventHandler(ignoreCancelled = true)
    public void schaden(EntityDamageEvent e) {
        if (haendler(e.getEntity()) != null) e.setCancelled(true);
    }

    // ---------- Aufstellen ----------

    private Location ort(String id) {
        ConfigurationSection c = plugin.getConfig().getConfigurationSection("geheimhaendler.orte." + id);
        World w = c == null ? null : Bukkit.getWorld(c.getString("welt", "welt"));
        if (w == null) return null;
        return new Location(w, c.getDouble("x"), c.getDouble("y"), c.getDouble("z"), (float) c.getDouble("blick"), 0);
    }

    /** Läuft jede Minute: fehlende Händler (in geladenen Chunks) hinstellen, verlaufene zurückholen, doppelte entfernen. */
    @Override
    public void run() {
        neuerTagFallsNoetig();
        for (Haendler h : ALLE) {
            Location o = ort(h.id());
            if (o == null || !o.getWorld().isChunkLoaded(o.getBlockX() >> 4, o.getBlockZ() >> 4)) continue;
            List<Villager> da = new ArrayList<>();
            for (Villager v : o.getWorld().getEntitiesByClass(Villager.class)) if (haendler(v) == h) da.add(v);
            for (int i = 1; i < da.size(); i++) da.get(i).remove();
            if (da.isEmpty()) stelleHin(h, o);
            else if (da.getFirst().getLocation().distanceSquared(o) > 0.5) da.getFirst().teleport(o);
        }
    }

    private void stelleHin(Haendler h, Location o) {
        o.getWorld().spawn(o, Villager.class, v -> {
            v.getPersistentDataContainer().set(MARKE, PersistentDataType.STRING, h.id());
            v.customName(Component.text(h.name(), NamedTextColor.LIGHT_PURPLE));
            v.setCustomNameVisible(true);
            v.setAI(false);
            v.setInvulnerable(true);
            v.setSilent(true);
            v.setPersistent(true);
            v.setRemoveWhenFarAway(false);
            v.setProfession(h.beruf());
            v.setVillagerType(Villager.Type.SNOW);
            v.setVillagerLevel(5);
        });
    }

    @Override
    public boolean onCommand(CommandSender sender, Command command, String label, String[] args) {
        if (!sender.isOp()) {
            sender.sendMessage(Component.text("Nur für OPs.", NamedTextColor.RED));
            return true;
        }
        if (args.length >= 2 && args[0].equalsIgnoreCase("setzen")) {
            Haendler h = ALLE.stream().filter(x -> x.id().equalsIgnoreCase(args[1])).findFirst().orElse(null);
            Location o;
            if (args.length >= 6) {
                World w = sender instanceof Player p ? p.getWorld() : Bukkit.getWorld(plugin.getConfig().getString("spawn.welt", "welt"));
                o = new Location(w, Double.parseDouble(args[2]), Double.parseDouble(args[3]), Double.parseDouble(args[4]), Float.parseFloat(args[5]), 0);
            } else if (sender instanceof Player p) {
                o = p.getLocation().getBlock().getLocation().add(0.5, 0, 0.5);
                o.setYaw(Math.round(p.getYaw() / 45f) * 45f + 180);
            } else {
                o = null;
            }
            if (h == null || o == null || o.getWorld() == null) {
                sender.sendMessage(Component.text("/geheimhaendler setzen <jupp|rosi|zora|hugo> [x y z blick]", NamedTextColor.RED));
                return true;
            }
            String pfad = "geheimhaendler.orte." + h.id();
            plugin.getConfig().set(pfad + ".welt", o.getWorld().getName());
            plugin.getConfig().set(pfad + ".x", o.getX());
            plugin.getConfig().set(pfad + ".y", o.getY());
            plugin.getConfig().set(pfad + ".z", o.getZ());
            plugin.getConfig().set(pfad + ".blick", (double) o.getYaw());
            plugin.saveConfig();
            for (World w : Bukkit.getWorlds()) for (Villager v : w.getEntitiesByClass(Villager.class)) if (haendler(v) == h) v.remove();
            o.getWorld().getChunkAt(o).load();
            stelleHin(h, o);
            o.getWorld().spawnParticle(Particle.WITCH, o.clone().add(0, 1, 0), 30, 0.4, 0.6, 0.4);
            sender.sendMessage(Component.text(h.name() + " steht jetzt bei " + o.getBlockX() + " " + o.getBlockY() + " " + o.getBlockZ() + ".", NamedTextColor.GREEN));
            return true;
        }
        for (Haendler h : ALLE) {
            Location o = ort(h.id());
            sender.sendMessage(Component.text(h.id() + " (" + h.name() + "): " + (o == null ? "kein Ort" : o.getBlockX() + " " + o.getBlockY() + " " + o.getBlockZ()), NamedTextColor.YELLOW));
        }
        sender.sendMessage(Component.text("Gefunden haben sie bisher " + entdeckt.size() + " Spieler.", NamedTextColor.GRAY));
        return true;
    }
}
