package dev.bernard.server;

import java.io.File;
import java.io.IOException;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.regex.Pattern;
import org.bukkit.Bukkit;
import org.bukkit.Location;
import org.bukkit.World;
import org.bukkit.command.Command;
import org.bukkit.command.CommandExecutor;
import org.bukkit.command.CommandSender;
import org.bukkit.configuration.ConfigurationSection;
import org.bukkit.configuration.file.YamlConfiguration;
import org.bukkit.entity.Player;
import org.bukkit.plugin.Plugin;

/** /sethome [name], /home [name], /delhome [name], /homes. Höchstens `max` Homes pro Spieler. */
final class Homes implements CommandExecutor {

    static final Pattern NAME = Pattern.compile("[A-Za-z0-9_äöüÄÖÜß-]{1,16}");

    private final Plugin plugin;
    private final File datei;
    private final YamlConfiguration daten;
    private final int max;
    private Spawnzone spawn;
    private ReiseRegeln regeln;

    interface ReiseRegeln {
        /** null = darf, sonst der Grund, warum nicht. Merkt sich den Teleport für die Abklingzeit. */
        String pruefe(Player p);
    }

    Homes(Plugin plugin, int max) {
        this.plugin = plugin;
        this.max = max;
        this.datei = new File(plugin.getDataFolder(), "homes.yml");
        this.daten = YamlConfiguration.loadConfiguration(datei);
    }

    void verbinde(Spawnzone spawn, ReiseRegeln regeln) {
        this.spawn = spawn;
        this.regeln = regeln;
    }

    List<String> namen(Player p) {
        ConfigurationSection s = daten.getConfigurationSection(p.getUniqueId().toString());
        return s == null ? List.of() : new ArrayList<>(s.getKeys(false));
    }

    Location ort(Player p, String name) {
        String pfad = p.getUniqueId() + "." + name.toLowerCase(Locale.ROOT);
        World welt = Bukkit.getWorld(daten.getString(pfad + ".welt", ""));
        if (welt == null) return null;
        return new Location(welt, daten.getDouble(pfad + ".x"), daten.getDouble(pfad + ".y"), daten.getDouble(pfad + ".z"),
            (float) daten.getDouble(pfad + ".gier"), 0);
    }

    private void speichere() {
        try {
            daten.save(datei);
        } catch (IOException e) {
            plugin.getLogger().warning("homes.yml nicht gespeichert: " + e.getMessage());
        }
    }

    @Override
    public boolean onCommand(CommandSender sender, Command command, String label, String[] args) {
        if (!(sender instanceof Player p)) return true;
        String name = args.length > 0 ? args[0].toLowerCase(Locale.ROOT) : "home";
        switch (command.getName()) {
            case "sethome" -> {
                if (!NAME.matcher(name).matches()) {
                    Reise.sag(p, "Home-Namen: Buchstaben, Ziffern, _ und -, höchstens 16 Zeichen.", false);
                } else if (spawn != null && spawn.drin(p.getLocation())) {
                    Reise.sag(p, "Am Spawn kannst du kein Home setzen.", false);
                } else if (!namen(p).contains(name) && namen(p).size() >= max) {
                    Reise.sag(p, "Du hast schon " + max + " Homes. Lösch eins mit /delhome <name>.", false);
                } else {
                    String pfad = p.getUniqueId() + "." + name;
                    Location o = p.getLocation();
                    daten.set(pfad + ".welt", o.getWorld().getName());
                    daten.set(pfad + ".x", o.getX());
                    daten.set(pfad + ".y", o.getY());
                    daten.set(pfad + ".z", o.getZ());
                    daten.set(pfad + ".gier", o.getYaw());
                    speichere();
                    Reise.sag(p, "Home „" + name + "“ gesetzt. Am Spawn-Portal kannst du es auswählen, oder mit /home " + name + ".", true);
                }
            }
            case "delhome" -> {
                if (!namen(p).contains(name)) {
                    Reise.sag(p, "Ein Home „" + name + "“ hast du nicht. Deine: " + String.join(", ", namen(p)), false);
                } else {
                    daten.set(p.getUniqueId() + "." + name, null);
                    speichere();
                    Reise.sag(p, "Home „" + name + "“ gelöscht.", true);
                }
            }
            case "homes" -> Reise.sag(p, namen(p).isEmpty() ? "Du hast noch keine Homes. /sethome <name>"
                : "Deine Homes (" + namen(p).size() + "/" + max + "): " + String.join(", ", namen(p)), true);
            default -> { // home
                Location ziel = ort(p, name);
                if (ziel == null) {
                    Reise.sag(p, namen(p).isEmpty() ? "Du hast noch keine Homes. /sethome <name>"
                        : "Welches? " + String.join(", ", namen(p)), false);
                    return true;
                }
                String nein = regeln == null ? null : regeln.pruefe(p);
                if (nein != null) {
                    Reise.sag(p, nein, false);
                    return true;
                }
                spawn.reise().ankommen(p, ziel);
            }
        }
        return true;
    }
}
