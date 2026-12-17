package dev.bernard.server;

import java.io.File;
import java.io.IOException;
import java.util.HashMap;
import java.util.HashSet;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;
import org.bukkit.command.Command;
import org.bukkit.command.CommandExecutor;
import org.bukkit.command.CommandSender;
import org.bukkit.configuration.file.YamlConfiguration;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.bukkit.event.player.PlayerJoinEvent;
import org.bukkit.event.player.PlayerQuitEvent;
import org.bukkit.permissions.PermissionAttachment;
import org.bukkit.plugin.Plugin;

/**
 * /cheats an|aus: Nimmt dich vom Anti-Cheat (Grim, Berechtigung grim.exempt) aus oder wieder herein. Nur für die
 * Spieler in cheats_erlaubt (über die UUID, also nicht fälschbar). Der Zustand bleibt über Neustarts erhalten.
 */
final class CheatSchalter implements CommandExecutor, Listener {

    private final Plugin plugin;
    private final Set<String> erlaubt;
    private final File datei;
    private final Set<UUID> an = new HashSet<>();
    private final Map<UUID, PermissionAttachment> anhaenge = new HashMap<>();

    private final java.util.function.Predicate<Player> istKi;

    /** istKi: KI-Bots sind immer ausgenommen (Grim hält Bot-Clients sonst für Cheater); sie kommen nur über den lokalen Bot-Eingang. */
    CheatSchalter(Plugin plugin, Set<String> erlaubt, java.util.function.Predicate<Player> istKi) {
        this.plugin = plugin;
        this.erlaubt = erlaubt;
        this.istKi = istKi;
        this.datei = new File(plugin.getDataFolder(), "cheats.yml");
        for (String id : YamlConfiguration.loadConfiguration(datei).getStringList("an")) an.add(UUID.fromString(id));
    }

    private boolean darf(Player p) {
        return erlaubt.contains(p.getUniqueId().toString());
    }

    private void anwenden(Player p) {
        PermissionAttachment alt = anhaenge.remove(p.getUniqueId());
        if (alt != null) p.removeAttachment(alt);
        if (istKi.test(p) || an.contains(p.getUniqueId()) && darf(p)) {
            PermissionAttachment neu = p.addAttachment(plugin);
            neu.setPermission("grim.exempt", true);
            anhaenge.put(p.getUniqueId(), neu);
        }
        p.recalculatePermissions();
    }

    @Override
    public boolean onCommand(CommandSender sender, Command command, String label, String[] args) {
        if (!(sender instanceof Player p) || !darf(p)) {
            sender.sendMessage(Component.text("Das darfst du nicht.", NamedTextColor.RED));
            return true;
        }
        boolean einschalten = args.length > 0 ? args[0].equalsIgnoreCase("an") : !an.contains(p.getUniqueId());
        if (einschalten) an.add(p.getUniqueId());
        else an.remove(p.getUniqueId());
        anwenden(p);
        YamlConfiguration daten = new YamlConfiguration();
        daten.set("an", an.stream().map(UUID::toString).toList());
        try {
            daten.save(datei);
        } catch (IOException e) {
            plugin.getLogger().warning("cheats.yml nicht gespeichert: " + e.getMessage());
        }
        p.sendMessage(Component.text(einschalten ? "Anti-Cheat ist für dich aus. Deine Mods funktionieren."
            : "Anti-Cheat prüft dich wieder.", einschalten ? NamedTextColor.GOLD : NamedTextColor.GREEN));
        return true;
    }

    @EventHandler
    public void beiBeitritt(PlayerJoinEvent e) {
        anwenden(e.getPlayer());
    }

    @EventHandler
    public void beimVerlassen(PlayerQuitEvent e) {
        anhaenge.remove(e.getPlayer().getUniqueId());
    }
}
