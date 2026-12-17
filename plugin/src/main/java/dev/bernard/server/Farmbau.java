package dev.bernard.server;

import java.util.ArrayList;
import java.util.EnumMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.UUID;
import java.util.function.Function;
import java.util.function.Predicate;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;
import org.bukkit.Bukkit;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.Particle;
import org.bukkit.Sound;
import org.bukkit.World;
import org.bukkit.block.Block;
import org.bukkit.block.BlockFace;
import org.bukkit.block.data.BlockData;
import org.bukkit.block.structure.StructureRotation;
import org.bukkit.command.Command;
import org.bukkit.command.CommandExecutor;
import org.bukkit.command.CommandSender;
import org.bukkit.entity.Player;
import org.bukkit.entity.minecart.HopperMinecart;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.PlayerInventory;
import org.bukkit.plugin.Plugin;
import org.bukkit.util.Vector;

/**
 * Claude baut einfache Redstone-Farmen. Die Baupläne stehen hier im Code (echte Vanilla-Technik: Beobachter, Kolben,
 * Trichterlore, Truhe). Das Material kommt aus dem Inventar des Bauenden; fehlt etwas, sagt der Befehl genau, was.
 * Claude liest die Antwort und fragt seinen Spieler danach.
 * <p>
 * /farm liste | material &lt;id&gt; | bauen &lt;id&gt;   (KI-Bots und OPs; gebaut wird vor einem, in Blickrichtung)
 * <br>/farm test &lt;id&gt; x y z &lt;north|east|south|west&gt;   (OPs, gratis, zum Ausprobieren)
 */
final class Farmbau implements CommandExecutor {

    /** Ein Block im Bauplan, in Plan-Koordinaten: x entlang der Reihe, y nach oben, z vom Bauenden weg. */
    record Teil(int x, int y, int z, String block) {
    }

    record Plan(String id, String name, String was, List<Teil> teile, Vector lore, double proStunde) {
    }

    static final Map<String, Plan> PLAENE = new LinkedHashMap<>();
    static {
        PLAENE.put("zuckerrohr", zuckerrohr(9));
        PLAENE.put("kuerbis", kuerbis("kuerbis", "Kürbisfarm", "pumpkin_stem", 8));
        PLAENE.put("melone", kuerbis("melone", "Melonenfarm", "melon_stem", 8));
    }

    private static final String BAU = "cobblestone";

    /**
     * Gemeinsamer Unterbau: Schiene unter der Ernte-Reihe (y=1, z=0), eine Trichterlore fährt hin und her und sammelt
     * durch die Blöcke darüber ein. Am Westende (x=-2) leert ein Trichter sie in die Truhe (z=+1).
     */
    private static void lorenbahn(List<Teil> t, int n) {
        for (int x = -3; x <= n + 2; x++) t.add(new Teil(x, 0, 0, x == -2 ? "hopper[facing=south]" : x == n + 1 ? "redstone_block" : BAU));
        t.add(new Teil(-2, 0, 1, "chest[facing=north]"));
        t.add(new Teil(-3, 1, 0, BAU));
        t.add(new Teil(n + 2, 1, 0, BAU));
        t.add(new Teil(-2, 1, -1, "redstone_block"));
        for (int x = -2; x <= n + 1; x++) {
            boolean ende = x == -2 || x == n + 1;
            t.add(new Teil(x, 1, 0, ende ? "powered_rail[shape=east_west,powered=true]" : "rail[shape=east_west]"));
        }
        for (int x = -3; x <= n + 2; x++) if (x < 0 || x >= n) t.add(new Teil(x, 2, 0, BAU));
    }

    /** Zuckerrohr: Kolben schlagen das 2. und 3. Stück ab, sobald ein Rohr 3 hoch ist (Beobachter schaut aufs 3.). */
    static Plan zuckerrohr(int n) {
        List<Teil> t = new ArrayList<>();
        lorenbahn(t, n);
        for (int x = 0; x < n; x++) {
            t.add(new Teil(x, 1, 1, BAU));            // unter dem Wasser
            t.add(new Teil(x, 2, 0, "sand"));
            t.add(new Teil(x, 2, 1, "water"));
            t.add(new Teil(x, 2, 2, BAU));            // Wasserrand
            t.add(new Teil(x, 2, -1, BAU));
            t.add(new Teil(x, 3, -1, BAU));
            for (int y = 3; y <= 5; y++) t.add(new Teil(x, y, 1, BAU)); // Wand vorne: Ernte bleibt über der Schiene
            for (int y = 1; y <= 4; y++) t.add(new Teil(x, y, -2, BAU));
            t.add(new Teil(x, 3, 0, "sugar_cane"));
            t.add(new Teil(x, 4, -1, "piston[facing=south]"));
            t.add(new Teil(x, 5, -1, "observer[facing=south]"));
            t.add(new Teil(x, 5, -2, "redstone_wire[east=" + (x < n - 1 ? "side" : "none") + ",west=" + (x > 0 ? "side" : "none") + ",north=none,south=none]"));
        }
        for (int x : new int[] {-1, n}) {
            t.add(new Teil(x, 2, 1, BAU));
            for (int y = 3; y <= 5; y++) t.add(new Teil(x, y, 0, BAU));
        }
        return new Plan("zuckerrohr", "Zuckerrohrfarm", "Zuckerrohr (für Papier und Raketen)", t, new Vector(-1, 1, 0), n * 22);
    }

    /** Kürbis/Melone: Beobachter über dem Stiel merkt, wenn eine Frucht wächst (Stiel ändert sich), Kolben von oben zerschlägt sie. */
    static Plan kuerbis(String id, String name, String stiel, int n) {
        List<Teil> t = new ArrayList<>();
        lorenbahn(t, n);
        for (int x = 0; x < n; x++) {
            t.add(new Teil(x, 1, 1, BAU));
            t.add(new Teil(x, 1, 2, BAU));
            t.add(new Teil(x, 2, 0, "dirt"));         // hier wächst die Frucht
            t.add(new Teil(x, 2, 1, "farmland[moisture=7]"));
            t.add(new Teil(x, 2, 2, "water"));
            t.add(new Teil(x, 2, 3, BAU));
            t.add(new Teil(x, 3, -1, BAU));           // Rückwand
            t.add(new Teil(x, 3, 1, stiel + "[age=0]"));
            t.add(new Teil(x, 4, 0, "piston[facing=down]"));
            t.add(new Teil(x, 4, 1, "observer[facing=down]"));
            t.add(new Teil(x, 5, 1, BAU));
            t.add(new Teil(x, 5, 0, "redstone_wire[east=" + (x < n - 1 ? "side" : "none") + ",west=" + (x > 0 ? "side" : "none") + ",north=none,south=none]"));
        }
        for (int x : new int[] {-1, n}) {
            t.add(new Teil(x, 2, 1, BAU));
            t.add(new Teil(x, 2, 2, BAU));
            t.add(new Teil(x, 3, 0, BAU));
            t.add(new Teil(x, 3, 1, BAU));
        }
        String frucht = stiel.startsWith("melon") ? "Melonen" : "Kürbisse";
        return new Plan(id, name, frucht, t, new Vector(-1, 1, 0), n * 12);
    }

    /** Welches Item man für einen Block braucht. */
    static Material itemFuer(BlockData b) {
        return switch (b.getMaterial()) {
            case FARMLAND -> Material.DIRT;
            case PUMPKIN_STEM -> Material.PUMPKIN_SEEDS;
            case MELON_STEM -> Material.MELON_SEEDS;
            case REDSTONE_WIRE -> Material.REDSTONE;
            case WATER -> null; // ein Wassereimer reicht für alles, siehe material()
            default -> b.getMaterial();
        };
    }

    static Map<Material, Integer> material(Plan plan) {
        Map<Material, Integer> m = new EnumMap<>(Material.class);
        boolean wasser = false;
        for (Teil t : plan.teile()) {
            BlockData b = Bukkit.createBlockData(t.block());
            if (b.getMaterial() == Material.WATER) wasser = true;
            Material i = itemFuer(b);
            if (i != null) m.merge(i, 1, Integer::sum);
        }
        if (wasser) m.put(Material.WATER_BUCKET, 1);
        m.put(Material.HOPPER_MINECART, 1);
        return m;
    }

    static Map<Material, Integer> fehlt(Plan plan, PlayerInventory inv) {
        Map<Material, Integer> fehlt = new EnumMap<>(Material.class);
        material(plan).forEach((m, n) -> {
            int hat = 0;
            ItemStack schlicht = ItemStack.of(m);
            // nur unveränderte Items zählen: removeItem nimmt später auch nur solche (umbenannte blieben sonst liegen)
            for (ItemStack i : inv.getContents()) if (i != null && i.isSimilar(schlicht)) hat += i.getAmount();
            if (hat < n) fehlt.put(m, n - hat);
        });
        return fehlt;
    }

    static String liste(Map<Material, Integer> m) {
        List<String> teile = new ArrayList<>();
        m.forEach((mat, n) -> teile.add(n + " " + mat.name().toLowerCase(Locale.ROOT)));
        return String.join(", ", teile);
    }

    // ---------- Lage in der Welt ----------

    static StructureRotation drehung(BlockFace vorne) {
        return switch (vorne) {
            case WEST -> StructureRotation.CLOCKWISE_90;
            case NORTH -> StructureRotation.CLOCKWISE_180;
            case EAST -> StructureRotation.COUNTERCLOCKWISE_90;
            default -> StructureRotation.NONE;
        };
    }

    /** Plan-Koordinaten in Welt-Koordinaten: z zeigt nach „vorne“, x ist um 90° dazu gedreht (bei Süd: Osten). */
    static Location welt(Location ursprung, BlockFace vorne, double x, double y, double z) {
        int fx = vorne.getModX(), fz = vorne.getModZ();
        return ursprung.clone().add(x * fz + z * fx, y, -x * fx + z * fz);
    }

    private final Plugin plugin;
    private final Spawnzone spawn;
    private final Predicate<Player> istKi;
    private final Function<Player, UUID> besitzerVon;
    private final Dorfzeitung zeitung;
    private boolean baut;

    Farmbau(Plugin plugin, Spawnzone spawn, Predicate<Player> istKi, Function<Player, UUID> besitzerVon, Dorfzeitung zeitung) {
        this.plugin = plugin;
        this.spawn = spawn;
        this.istKi = istKi;
        this.besitzerVon = besitzerVon;
        this.zeitung = zeitung;
    }

    /** null = man darf hier bauen, sonst der Grund. */
    private String pruefe(Plan plan, Location u, BlockFace vorne, Player wer) {
        for (Teil t : plan.teile()) {
            Location o = welt(u, vorne, t.x(), t.y(), t.z());
            if (spawn != null && spawn.drin(o)) return "Am Spawn kann man nicht bauen.";
            Block b = o.getBlock();
            if (!b.isReplaceable() && !b.getType().isAir()) {
                return "Kein Platz: " + b.getType().name().toLowerCase(Locale.ROOT) + " bei " + b.getX() + " " + b.getY() + " " + b.getZ()
                    + ". Die Farm braucht eine freie, ebene Fläche (" + groesse(plan) + ") vor mir.";
            }
            if (wer != null && fremdesGrundstueck(wer, o)) return "Das ist das Grundstück von jemand anderem.";
        }
        return null;
    }

    static String groesse(Plan plan) {
        int minX = 99, maxX = -99, maxY = 0, minZ = 99, maxZ = -99;
        for (Teil t : plan.teile()) {
            minX = Math.min(minX, t.x()); maxX = Math.max(maxX, t.x());
            minZ = Math.min(minZ, t.z()); maxZ = Math.max(maxZ, t.z());
            maxY = Math.max(maxY, t.y());
        }
        return (maxX - minX + 1) + " breit, " + (maxZ - minZ + 1) + " tief, " + (maxY + 1) + " hoch";
    }

    private boolean fremdesGrundstueck(Player wer, Location ort) {
        if (Bukkit.getPluginManager().getPlugin("GriefPrevention") == null) return false;
        try {
            var claim = me.ryanhamshire.GriefPrevention.GriefPrevention.instance.dataStore.getClaimAt(ort, true, null);
            if (claim == null) return false;
            UUID besitzer = claim.getOwnerID();
            return !wer.getUniqueId().equals(besitzer) && !java.util.Objects.equals(besitzerVon.apply(wer), besitzer);
        } catch (LinkageError e) {
            return false;
        }
    }

    /**
     * Kolben bewegen auf diesem Server nur in Grundstücken etwas (GriefPrevention: PistonMovement CLAIMS_ONLY). Deshalb
     * bekommt jede Farm ein Grundstück für den Spieler, dem der Bot hilft (ist sie schon in seinem, passiert nichts).
     * Ohne Besitzer (Testbau) wird es ein Admin-Grundstück. Liefert einen Satz für den Chat oder null.
     */
    private String sichereGrundstueck(Plan plan, Location u, BlockFace vorne, UUID besitzer) {
        if (Bukkit.getPluginManager().getPlugin("GriefPrevention") == null) return null;
        int x1 = Integer.MAX_VALUE, x2 = Integer.MIN_VALUE, z1 = Integer.MAX_VALUE, z2 = Integer.MIN_VALUE;
        for (Teil t : plan.teile()) {
            Location o = welt(u, vorne, t.x(), t.y(), t.z());
            x1 = Math.min(x1, o.getBlockX()); x2 = Math.max(x2, o.getBlockX());
            z1 = Math.min(z1, o.getBlockZ()); z2 = Math.max(z2, o.getBlockZ());
        }
        x1--; z1--; x2++; z2++;
        try {
            var daten = me.ryanhamshire.GriefPrevention.GriefPrevention.instance.dataStore;
            boolean schonDrin = true;
            for (int[] e : new int[][] {{x1, z1}, {x1, z2}, {x2, z1}, {x2, z2}}) {
                var claim = daten.getClaimAt(new Location(u.getWorld(), e[0], u.getY(), e[1]), true, null);
                if (claim == null || !java.util.Objects.equals(claim.getOwnerID(), besitzer)) schonDrin = false;
            }
            if (schonDrin) return null;
            var ergebnis = daten.createClaim(u.getWorld(), x1, x2, u.getBlockY() - 2, u.getBlockY() + 8, z1, z2, besitzer, null, null, null);
            if (ergebnis.succeeded) return "Ich habe ein Grundstück um die Farm gelegt, damit die Kolben arbeiten dürfen und niemand sie kaputt macht.";
            return "Achtung: Kolben laufen hier nur in Grundstücken. Sichere die Farm mit einer goldenen Schaufel, sonst erntet sie nicht.";
        } catch (LinkageError e) {
            return null;
        }
    }

    /** Wo der Plan anfängt: 3 Blöcke vor den Füßen, die Reihe mittig vor einem. */
    private static Location ursprungVor(Player p, Plan plan, BlockFace vorne) {
        int minZ = plan.teile().stream().mapToInt(Teil::z).min().orElse(0);
        int maxX = plan.teile().stream().mapToInt(Teil::x).max().orElse(0);
        int minX = plan.teile().stream().mapToInt(Teil::x).min().orElse(0);
        Location fuss = p.getLocation().getBlock().getLocation();
        // so verschieben, dass die hinterste Reihe (minZ) 2 Blöcke vor einem liegt und x mittig ist
        return welt(fuss, vorne, -(minX + maxX) / 2.0, 0, 2 - minZ).getBlock().getLocation();
    }

    /** Baut den Plan Stück für Stück (von unten nach oben), danach fährt die Lore los. */
    private void baue(Plan plan, Location u, BlockFace vorne, Player bauender, Runnable fertig) {
        baut = true;
        StructureRotation dreh = drehung(vorne);
        List<Teil> reihenfolge = new ArrayList<>(plan.teile());
        // Wasser vor Zuckerrohr, Erde vor Stielen: unten zuerst, und Pflanzen ganz zum Schluss ihrer Schicht
        reihenfolge.sort((a, b) -> a.y() != b.y() ? Integer.compare(a.y(), b.y())
            : Boolean.compare(a.block().contains("cane") || a.block().contains("stem"), b.block().contains("cane") || b.block().contains("stem")));
        World w = u.getWorld();
        int[] i = {0};
        Bukkit.getScheduler().runTaskTimer(plugin, task -> {
            for (int k = 0; k < 3 && i[0] < reihenfolge.size(); k++, i[0]++) {
                Teil t = reihenfolge.get(i[0]);
                Location o = welt(u, vorne, t.x(), t.y(), t.z());
                BlockData b = Bukkit.createBlockData(t.block());
                b.rotate(dreh);
                o.getBlock().setBlockData(b, false);
                if (k == 0) {
                    w.playSound(o, b.getSoundGroup().getPlaceSound(), 0.8f, 1f);
                    w.spawnParticle(Particle.BLOCK, o.clone().add(0.5, 0.5, 0.5), 4, 0.3, 0.3, 0.3, b);
                    if (bauender != null && bauender.isOnline()) bauender.swingMainHand();
                }
            }
            if (i[0] < reihenfolge.size()) return;
            task.cancel();
            // Redstone und Schienen einmal anstoßen, damit alles verbunden ist und der Strom fließt
            for (Teil t : reihenfolge) {
                if (t.block().startsWith("redstone") || t.block().contains("rail") || t.block().startsWith("observer")) {
                    Block b = welt(u, vorne, t.x(), t.y(), t.z()).getBlock();
                    BlockData d = b.getBlockData();
                    b.setType(Material.AIR, false);
                    b.setBlockData(d, true);
                }
            }
            Location lore = welt(u, vorne, plan.lore().getX(), plan.lore().getY(), plan.lore().getZ()).add(0.5, 0.1, 0.5);
            int fx = vorne.getModX(), fz = vorne.getModZ();
            w.spawn(lore, HopperMinecart.class, m -> m.setVelocity(new Vector(fz, 0, -fx).multiply(0.4)));
            w.playSound(lore, Sound.BLOCK_ANVIL_USE, 0.7f, 1.4f);
            w.spawnParticle(Particle.HAPPY_VILLAGER, lore.clone().add(0, 2, 0), 40, 3, 1, 3);
            baut = false;
            fertig.run();
        }, 1, 1);
    }

    @Override
    public boolean onCommand(CommandSender sender, Command command, String label, String[] args) {
        boolean darf = sender.isOp() || sender instanceof Player p && istKi.test(p);
        if (!darf) {
            sender.sendMessage(Component.text("Farmen baut Claude für dich. Frag ihn einfach!", NamedTextColor.YELLOW));
            return true;
        }
        String unter = args.length > 0 ? args[0].toLowerCase(Locale.ROOT) : "liste";
        Plan plan = args.length > 1 ? PLAENE.get(args[1].toLowerCase(Locale.ROOT)) : null;
        switch (unter) {
            case "material" -> {
                if (plan == null) break;
                String fehlt = sender instanceof Player p ? liste(fehlt(plan, p.getInventory())) : "";
                sender.sendMessage(Component.text(plan.name() + " braucht: " + liste(material(plan)) + (fehlt.isEmpty() ? ". Alles da!" : ". Fehlt noch: " + fehlt), NamedTextColor.YELLOW));
                return true;
            }
            case "bauen" -> {
                if (plan == null || !(sender instanceof Player p)) break;
                if (baut) {
                    sender.sendMessage(Component.text("Ich baue gerade schon eine Farm.", NamedTextColor.RED));
                    return true;
                }
                Map<Material, Integer> fehlt = fehlt(plan, p.getInventory());
                if (!fehlt.isEmpty()) {
                    sender.sendMessage(Component.text("Für die " + plan.name() + " fehlt mir noch: " + liste(fehlt) + ".", NamedTextColor.RED));
                    return true;
                }
                BlockFace vorne = p.getFacing();
                Location u = ursprungVor(p, plan, vorne);
                String nein = pruefe(plan, u, vorne, p);
                if (nein != null) {
                    sender.sendMessage(Component.text(nein, NamedTextColor.RED));
                    return true;
                }
                material(plan).forEach((m, n) -> p.getInventory().removeItem(ItemStack.of(m, n)));
                if (material(plan).containsKey(Material.WATER_BUCKET)) p.getInventory().addItem(ItemStack.of(Material.BUCKET));
                Location truhe = welt(u, vorne, -2, 0, 1);
                UUID besitzer = besitzerVon.apply(p);
                String grundstueck = sichereGrundstueck(plan, u, vorne, besitzer != null ? besitzer : p.getUniqueId());
                if (grundstueck != null) sender.sendMessage(Component.text(grundstueck, NamedTextColor.YELLOW));
                sender.sendMessage(Component.text("Baue jetzt die " + plan.name() + " (" + groesse(plan) + "). Die Truhe kommt nach "
                    + truhe.getBlockX() + " " + truhe.getBlockY() + " " + truhe.getBlockZ() + ".", NamedTextColor.GREEN));
                baue(plan, u, vorne, p, () -> {
                    sender.sendMessage(Component.text("Die " + plan.name() + " ist fertig! Ertrag landet in der Truhe bei "
                        + truhe.getBlockX() + " " + truhe.getBlockY() + " " + truhe.getBlockZ() + ".", NamedTextColor.GREEN));
                    Player fuer = besitzer == null ? null : Bukkit.getPlayer(besitzer);
                    String wem = fuer != null ? " für " + fuer.getName() : "";
                    zeitung.melde("dorf", p.getName() + " hat" + wem + " eine " + plan.name() + " gebaut.");
                    plugin.getLogger().info(p.getName() + " hat " + plan.id() + " gebaut bei " + u.getBlockX() + " " + u.getBlockY() + " " + u.getBlockZ());
                });
                return true;
            }
            case "test" -> {
                if (plan == null || !sender.isOp() || args.length < 6) break;
                World w = sender instanceof Player p ? p.getWorld() : Bukkit.getWorlds().getFirst();
                try {
                    Location u = new Location(w, Integer.parseInt(args[2]), Integer.parseInt(args[3]), Integer.parseInt(args[4]));
                    BlockFace vorne = BlockFace.valueOf(args[5].toUpperCase(Locale.ROOT));
                    String nein = pruefe(plan, u, vorne, null);
                    if (nein != null) {
                        sender.sendMessage(Component.text(nein, NamedTextColor.RED));
                        return true;
                    }
                    String grundstueck = sichereGrundstueck(plan, u, vorne, null);
                    if (grundstueck != null) sender.sendMessage(Component.text(grundstueck, NamedTextColor.YELLOW));
                    baue(plan, u, vorne, null, () -> plugin.getLogger().info("Testfarm " + plan.id() + " fertig"));
                    sender.sendMessage(Component.text("Teste " + plan.id() + " bei " + args[2] + " " + args[3] + " " + args[4], NamedTextColor.GREEN));
                } catch (IllegalArgumentException ex) {
                    sender.sendMessage(Component.text("Fehler: " + ex.getMessage(), NamedTextColor.RED));
                }
                return true;
            }
            default -> {
                for (Plan pl : PLAENE.values()) {
                    sender.sendMessage(Component.text(pl.id() + ": " + pl.name() + ", erntet " + pl.was() + ", etwa " + (int) pl.proStunde()
                        + " pro Stunde, " + groesse(pl) + ". Material: " + liste(material(pl)), NamedTextColor.YELLOW));
                }
                return true;
            }
        }
        sender.sendMessage(Component.text("/farm liste | material <" + String.join("|", PLAENE.keySet()) + "> | bauen <id>", NamedTextColor.YELLOW));
        return true;
    }
}
