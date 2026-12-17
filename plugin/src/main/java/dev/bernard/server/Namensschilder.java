package dev.bernard.server;

import com.destroystokyo.paper.profile.PlayerProfile;
import java.io.File;
import java.io.IOException;
import java.util.regex.Pattern;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;
import org.bukkit.Bukkit;
import org.bukkit.command.Command;
import org.bukkit.command.CommandExecutor;
import org.bukkit.command.CommandSender;
import org.bukkit.configuration.file.YamlConfiguration;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.bukkit.event.player.PlayerJoinEvent;
import org.bukkit.plugin.Plugin;

/**
 * /nametag &lt;spieler&gt; &lt;name|reset&gt;: ändert den Namen über dem Kopf (und in Tab-Liste und Chat), ohne dass der
 * Spieler neu beitreten muss. Der Skin bleibt. Der Name wird gespeichert und beim nächsten Beitreten wieder gesetzt.
 * Bots merken davon nichts: Sie melden sich weiter mit ihrem echten Namen an.
 */
final class Namensschilder implements CommandExecutor, Listener {

    /** Was ein Minecraft-Name sein darf (16 Zeichen), dazu der Bindestrich. */
    static final Pattern ERLAUBT = Pattern.compile("[A-Za-z0-9_\\-]{1,16}");

    private final Plugin plugin;
    private final File datei;
    private final YamlConfiguration daten;

    Namensschilder(Plugin plugin) {
        this.plugin = plugin;
        this.datei = new File(plugin.getDataFolder(), "namensschilder.yml");
        this.daten = YamlConfiguration.loadConfiguration(datei);
    }

    /** Der Name, mit dem sich der Spieler angemeldet hat, auch wenn über seinem Kopf etwas anderes steht. */
    String echterName(Player spieler) {
        return daten.getString(spieler.getUniqueId() + ".echt", spieler.getName());
    }

    @Override
    public boolean onCommand(CommandSender sender, Command command, String label, String[] args) {
        if (args.length != 2) {
            sender.sendMessage(Component.text("/nametag <spieler> <neuer name | reset>", NamedTextColor.RED));
            return true;
        }
        Player ziel = finde(args[0]);
        if (ziel == null) { // offline: nur vormerken, beim nächsten Beitreten gilt der Name
            org.bukkit.OfflinePlayer weg = Bukkit.getOfflinePlayerIfCached(args[0]);
            if (weg == null || !ERLAUBT.matcher(args[1]).matches() && !args[1].equalsIgnoreCase("reset")) {
                sender.sendMessage(Component.text("Spieler " + args[0] + " war noch nie hier (oder der Name ist ungültig).", NamedTextColor.RED));
                return true;
            }
            if (args[1].equalsIgnoreCase("reset")) {
                daten.set(weg.getUniqueId().toString(), null);
            } else {
                daten.set(weg.getUniqueId() + ".echt", weg.getName());
                daten.set(weg.getUniqueId() + ".anzeige", args[1]);
            }
            speichere();
            sender.sendMessage(Component.text(weg.getName() + " ist offline; beim nächsten Beitreten heißt er " + (args[1].equalsIgnoreCase("reset") ? weg.getName() : args[1]) + ".", NamedTextColor.GREEN));
            return true;
        }
        String echt = echterName(ziel);
        if (args[1].equalsIgnoreCase("reset")) {
            daten.set(ziel.getUniqueId().toString(), null);
            speichere();
            setzeName(ziel, echt);
            sender.sendMessage(Component.text(echt + " heißt wieder " + echt + ".", NamedTextColor.GREEN));
            return true;
        }
        if (!ERLAUBT.matcher(args[1]).matches()) {
            sender.sendMessage(Component.text("Ein Name hat höchstens 16 Zeichen: Buchstaben, Ziffern, _ und -.", NamedTextColor.RED));
            return true;
        }
        daten.set(ziel.getUniqueId() + ".echt", echt);
        daten.set(ziel.getUniqueId() + ".anzeige", args[1]);
        speichere();
        setzeName(ziel, args[1]);
        sender.sendMessage(Component.text(echt + " heißt jetzt " + args[1] + ".", NamedTextColor.GREEN));
        return true;
    }

    /** Findet Spieler über den angezeigten oder den echten Namen. */
    private Player finde(String name) {
        for (Player p : Bukkit.getOnlinePlayers()) {
            if (p.getName().equalsIgnoreCase(name) || echterName(p).equalsIgnoreCase(name)) return p;
        }
        return null;
    }

    @EventHandler
    public void beiBeitritt(PlayerJoinEvent e) {
        Player spieler = e.getPlayer();
        String anzeige = daten.getString(spieler.getUniqueId() + ".anzeige");
        if (anzeige == null) return;
        // etwas später, damit der Skin (SkinsRestorer) schon gesetzt ist und mitgenommen wird
        Bukkit.getScheduler().runTaskLater(plugin, () -> {
            if (spieler.isOnline()) setzeName(spieler, anzeige);
        }, 20);
    }

    private static void setzeName(Player spieler, String name) {
        PlayerProfile alt = spieler.getPlayerProfile();
        PlayerProfile neu = Bukkit.createProfileExact(spieler.getUniqueId(), name);
        neu.setProperties(alt.getProperties()); // Skin behalten
        spieler.setPlayerProfile(neu);
        spieler.displayName(Component.text(name));
        spieler.playerListName(Component.text(name));
    }

    private void speichere() {
        try {
            daten.save(datei);
        } catch (IOException e) {
            plugin.getLogger().warning("namensschilder.yml nicht gespeichert: " + e.getMessage());
        }
    }
}
