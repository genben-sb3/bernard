package dev.bernard.server;

import java.io.File;
import java.io.IOException;
import java.util.HashSet;
import java.util.Set;
import java.util.UUID;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;
import net.kyori.adventure.text.format.TextDecoration;
import org.bukkit.Bukkit;
import org.bukkit.command.Command;
import org.bukkit.command.CommandExecutor;
import org.bukkit.command.CommandSender;
import org.bukkit.configuration.file.YamlConfiguration;
import org.bukkit.entity.Player;
import org.bukkit.plugin.Plugin;
import org.bukkit.scoreboard.Scoreboard;
import org.bukkit.scoreboard.Team;

/**
 * Admins (OPs) bekommen ein rotes [OP] vor den Namen, über dem Kopf und in der Tab-Liste. Mit /optag aus versteckt
 * man es für sich (oder als OP für einen anderen), mit /optag an zeigt man es wieder. Jede Sekunde wird geprüft, wer OP
 * ist, so wirken /op und /deop sofort; das passt auch zu Namen, die /nametag geändert hat.
 */
final class OpTag implements CommandExecutor, Runnable {

    private static final String TEAM = "bernard_op";

    private final Plugin plugin;
    private final File datei;
    private final Set<UUID> versteckt = new HashSet<>();

    OpTag(Plugin plugin) {
        this.plugin = plugin;
        this.datei = new File(plugin.getDataFolder(), "optag.yml");
        YamlConfiguration daten = YamlConfiguration.loadConfiguration(datei);
        for (String id : daten.getStringList("versteckt")) versteckt.add(UUID.fromString(id));
    }

    private static Team team() {
        Scoreboard tafel = Bukkit.getScoreboardManager().getMainScoreboard();
        Team team = tafel.getTeam(TEAM);
        if (team == null) {
            team = tafel.registerNewTeam(TEAM);
            team.prefix(Component.text("[OP] ", NamedTextColor.RED, TextDecoration.BOLD));
        }
        return team;
    }

    /** Hält das Team aktuell: OPs ohne Versteckt rein, alle anderen (und alte Namen) raus. */
    @Override
    public void run() {
        Team team = team();
        Set<String> soll = new HashSet<>();
        for (Player p : Bukkit.getOnlinePlayers()) {
            if (p.isOp() && !versteckt.contains(p.getUniqueId())) soll.add(p.getName());
        }
        for (String eintrag : Set.copyOf(team.getEntries())) {
            if (!soll.contains(eintrag)) team.removeEntry(eintrag);
        }
        for (String name : soll) {
            if (!team.hasEntry(name)) team.addEntry(name);
        }
    }

    @Override
    public boolean onCommand(CommandSender sender, Command command, String label, String[] args) {
        if (args.length == 0 || !(args[0].equalsIgnoreCase("an") || args[0].equalsIgnoreCase("aus"))) {
            sender.sendMessage(Component.text("/optag <an|aus> [spieler]", NamedTextColor.RED));
            return true;
        }
        boolean zeigen = args[0].equalsIgnoreCase("an");
        Player ziel = args.length > 1 ? Bukkit.getPlayerExact(args[1]) : sender instanceof Player p ? p : null;
        if (ziel == null) {
            sender.sendMessage(Component.text(args.length > 1 ? "Spieler " + args[1] + " ist nicht da." : "Wem? /optag <an|aus> <spieler>", NamedTextColor.RED));
            return true;
        }
        if (ziel != sender && !sender.isOp()) {
            sender.sendMessage(Component.text("Nur OPs dürfen das für andere ändern.", NamedTextColor.RED));
            return true;
        }
        if (zeigen) versteckt.remove(ziel.getUniqueId());
        else versteckt.add(ziel.getUniqueId());
        speichere();
        run();
        String wer = ziel == sender ? "Dein" : ziel.getName() + "s";
        sender.sendMessage(Component.text(wer + " [OP] ist jetzt " + (zeigen ? "sichtbar" : "versteckt")
            + (ziel.isOp() ? "." : " (gilt, sobald " + (ziel == sender ? "du" : ziel.getName()) + " OP ist)."), NamedTextColor.GREEN));
        return true;
    }

    private void speichere() {
        YamlConfiguration daten = new YamlConfiguration();
        daten.set("versteckt", versteckt.stream().map(UUID::toString).toList());
        try {
            daten.save(datei);
        } catch (IOException e) {
            plugin.getLogger().warning("optag.yml nicht gespeichert: " + e.getMessage());
        }
    }
}
