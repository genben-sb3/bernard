package dev.bernard.server;

import java.util.ArrayList;
import java.util.List;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;
import org.bukkit.Bukkit;
import org.bukkit.Location;
import org.bukkit.Sound;
import org.bukkit.World;
import org.bukkit.block.Block;
import org.bukkit.block.data.BlockData;
import org.bukkit.command.Command;
import org.bukkit.command.CommandExecutor;
import org.bukkit.command.CommandSender;
import org.bukkit.configuration.ConfigurationSection;
import org.bukkit.entity.Entity;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.block.Action;
import org.bukkit.event.player.PlayerInteractEvent;
import org.bukkit.inventory.EquipmentSlot;
import org.bukkit.plugin.Plugin;
import org.bukkit.util.BoundingBox;

/**
 * Eine Geheimtür: ein Kasten aus Blöcken (z. B. Bücherregale und der Boden darunter). Wer sich duckt und einen davon
 * rechtsklickt, öffnet sie: Die Blöcke werden für ein paar Sekunden zu etwas anderem (Leitern nach unten), dann schließt
 * sie sich wieder, sobald niemand mehr darin steht.
 * OPs: /geheimtuer setzen x1 y1 z1 x2 y2 z2 [offen-block] (in der Welt, in der man steht, sonst der Spawnwelt)
 */
final class Geheimtuer implements Listener, CommandExecutor {

    private final Plugin plugin;
    private List<BlockData> zu; // gespeicherter Zustand, solange offen
    private int schliessenTask = -1;

    Geheimtuer(Plugin plugin) {
        this.plugin = plugin;
    }

    private record Kasten(World welt, int x1, int y1, int z1, int x2, int y2, int z2, BlockData offen) {
        boolean enthaelt(Block b) {
            return b.getWorld().equals(welt) && b.getX() >= x1 && b.getX() <= x2 && b.getY() >= y1 && b.getY() <= y2 && b.getZ() >= z1 && b.getZ() <= z2;
        }

        List<Block> bloecke() {
            List<Block> l = new ArrayList<>();
            for (int y = y1; y <= y2; y++) for (int x = x1; x <= x2; x++) for (int z = z1; z <= z2; z++) l.add(welt.getBlockAt(x, y, z));
            return l;
        }
    }

    private Kasten kasten() {
        ConfigurationSection c = plugin.getConfig().getConfigurationSection("geheimtuer");
        World w = c == null ? null : Bukkit.getWorld(c.getString("welt", "welt"));
        List<Integer> k = c == null ? List.of() : c.getIntegerList("kasten");
        if (w == null || k.size() != 6) return null;
        BlockData offen;
        try {
            offen = Bukkit.createBlockData(c.getString("offen", "air"));
        } catch (IllegalArgumentException e) {
            offen = Bukkit.createBlockData("air");
        }
        return new Kasten(w, Math.min(k.get(0), k.get(3)), Math.min(k.get(1), k.get(4)), Math.min(k.get(2), k.get(5)),
            Math.max(k.get(0), k.get(3)), Math.max(k.get(1), k.get(4)), Math.max(k.get(2), k.get(5)), offen);
    }

    @EventHandler(priority = EventPriority.LOW)
    public void klick(PlayerInteractEvent e) {
        if (e.getAction() != Action.RIGHT_CLICK_BLOCK || e.getHand() != EquipmentSlot.HAND || e.getClickedBlock() == null) return;
        Kasten k = kasten();
        if (k == null || !k.enthaelt(e.getClickedBlock())) return;
        if (zu != null) return; // schon offen
        if (!e.getPlayer().isSneaking()) {
            if (e.getClickedBlock().getY() == k.y2) e.getPlayer().sendActionBar(Component.text("Die Bücher wackeln ein bisschen …", NamedTextColor.GRAY));
            return;
        }
        e.setCancelled(true);
        oeffne(k);
    }

    private void oeffne(Kasten k) {
        List<Block> bloecke = k.bloecke();
        zu = new ArrayList<>();
        for (Block b : bloecke) {
            zu.add(b.getBlockData());
            b.setBlockData(k.offen.clone(), false);
        }
        Location mitte = bloecke.getFirst().getLocation().add(0.5, 1, 0.5);
        k.welt.playSound(mitte, Sound.BLOCK_PISTON_CONTRACT, 0.8f, 0.6f);
        k.welt.playSound(mitte, Sound.BLOCK_CHISELED_BOOKSHELF_PICKUP, 1f, 0.8f);
        schliessenTask = Bukkit.getScheduler().runTaskLater(plugin, () -> schliesse(k), 20L * plugin.getConfig().getInt("geheimtuer.offen_sekunden", 6)).getTaskId();
    }

    private void schliesse(Kasten k) {
        if (zu == null) return;
        BoundingBox raum = new BoundingBox(k.x1, k.y1, k.z1, k.x2 + 1, k.y2 + 1, k.z2 + 1);
        for (Entity en : k.welt.getNearbyEntities(raum)) {
            if (en instanceof Player) { // jemand steht noch drin: gleich nochmal versuchen
                schliessenTask = Bukkit.getScheduler().runTaskLater(plugin, () -> schliesse(k), 20).getTaskId();
                return;
            }
        }
        List<Block> bloecke = k.bloecke();
        for (int i = 0; i < bloecke.size() && i < zu.size(); i++) bloecke.get(i).setBlockData(zu.get(i), false);
        zu = null;
        schliessenTask = -1;
        k.welt.playSound(bloecke.getFirst().getLocation(), Sound.BLOCK_PISTON_EXTEND, 0.6f, 0.6f);
    }

    /** Beim Herunterfahren: eine offene Tür wieder zumachen, sonst bliebe sie offen. */
    void schliesseSofort() {
        Kasten k = kasten();
        if (k == null || zu == null) return;
        if (schliessenTask >= 0) Bukkit.getScheduler().cancelTask(schliessenTask);
        List<Block> bloecke = k.bloecke();
        for (int i = 0; i < bloecke.size() && i < zu.size(); i++) bloecke.get(i).setBlockData(zu.get(i), false);
        zu = null;
    }

    @Override
    public boolean onCommand(CommandSender sender, Command command, String label, String[] args) {
        if (!sender.isOp()) return true;
        if (args.length >= 7 && args[0].equalsIgnoreCase("setzen")) {
            World w = sender instanceof Player p ? p.getWorld() : Bukkit.getWorld(plugin.getConfig().getString("spawn.welt", "welt"));
            List<Integer> k = new ArrayList<>();
            try {
                for (int i = 1; i <= 6; i++) k.add(Integer.parseInt(args[i]));
            } catch (NumberFormatException ex) {
                sender.sendMessage(Component.text("Zahlen bitte.", NamedTextColor.RED));
                return true;
            }
            schliesseSofort();
            plugin.getConfig().set("geheimtuer.welt", w.getName());
            plugin.getConfig().set("geheimtuer.kasten", k);
            plugin.getConfig().set("geheimtuer.offen", args.length >= 8 ? args[7] : "air");
            plugin.saveConfig();
            sender.sendMessage(Component.text("Geheimtür gesetzt: " + k, NamedTextColor.GREEN));
            return true;
        }
        Kasten k = kasten();
        sender.sendMessage(Component.text(k == null ? "Keine Geheimtür. /geheimtuer setzen x1 y1 z1 x2 y2 z2 [offen-block]"
            : "Geheimtür: " + k.x1 + " " + k.y1 + " " + k.z1 + " bis " + k.x2 + " " + k.y2 + " " + k.z2 + (zu != null ? " (offen)" : ""), NamedTextColor.YELLOW));
        return true;
    }
}
