package dev.bernard.server;

import java.util.List;
import java.util.function.Predicate;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.event.ClickEvent;
import net.kyori.adventure.text.format.NamedTextColor;
import net.kyori.adventure.text.format.TextDecoration;
import org.bukkit.Bukkit;
import org.bukkit.command.Command;
import org.bukkit.command.CommandExecutor;
import org.bukkit.command.CommandSender;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.player.PlayerJoinEvent;
import org.bukkit.permissions.PermissionAttachment;
import org.bukkit.plugin.Plugin;

/**
 * Befehle sind entweder erklärt oder unsichtbar: /hilfe (auch /help) erklärt alles, was Spieler benutzen dürfen. Was nur
 * Herrscher, Admins oder Bots dürfen, hat eine Berechtigung und taucht für andere nicht in der Tab-Liste auf.
 * Diese Klasse verteilt beim Beitreten die dynamischen Rechte (KI-Bots, Kastell-Besitzer, Cheat-Liste) und versteckt
 * /plugins und /version.
 */
final class Hilfe implements CommandExecutor, Listener {

    private record Eintrag(String befehl, String erklaerung) {
    }

    private static final List<Object> SEITE = List.of(
        "Reisen",
        new Eintrag("/spawn", "Zurück zum Schneedorf (alle 7 Minuten)"),
        new Eintrag("/sethome <name>", "Ein Zuhause setzen, höchstens 3"),
        new Eintrag("/home <name>", "Zu einem Zuhause reisen; /homes zeigt alle, /delhome löscht"),
        new Eintrag("/etp", "Mit der Turbo-Elytra an Koordinaten fliegen"),
        "Geld und Handel",
        new Eintrag("/geld", "Dein Kontostand"),
        new Eintrag("/zahlen <spieler> <betrag>", "Jemandem Münzen überweisen"),
        new Eintrag("/markt", "Kaufen und verkaufen (oder der Händler am Spawn)"),
        new Eintrag("/verzaubern", "Das Item in der Hand gratis verzaubern"),
        "Dorfleben",
        new Eintrag("/zeitung", "Die Dorfzeitung von heute; /zeitung gestern"),
        new Eintrag("/zeitung anzeige <text>", "Eine Kleinanzeige aufgeben (20 Münzen)"),
        new Eintrag("/spawnspiel rekorde", "Die Parkour-Bestzeiten"),
        "Grundstücke",
        new Eintrag("Goldene Schaufel", "Zwei Ecken rechtsklicken: dein Grundstück, das niemand zerstört"),
        new Eintrag("/trust <spieler>", "Jemanden auf deinem Grundstück bauen lassen"),
        new Eintrag("/abandonclaim", "Das Grundstück, auf dem du stehst, aufgeben"),
        "Sonstiges",
        new Eintrag("/skin <name>", "Deinen Skin ändern"),
        new Eintrag("/msg <spieler> <text>", "Privat flüstern"));

    private static final String[] TIPPS = {
        "Leg ein unverzaubertes Werkzeug allein ins 2×2-Feld deines Inventars: Es wird zufällig verzaubert.",
        "Unter dem Tannenbaum am Spawn liegt jeden Tag ein Geschenk.",
        "Frag Claude im Chat, wenn du nicht weiterweißt."};

    private final Plugin plugin;
    private final Predicate<Player> istKi;
    private final Predicate<Player> herrscher;
    private final Predicate<Player> cheatsErlaubt;

    Hilfe(Plugin plugin, Predicate<Player> istKi, Predicate<Player> herrscher, Predicate<Player> cheatsErlaubt) {
        this.plugin = plugin;
        this.istKi = istKi;
        this.herrscher = herrscher;
        this.cheatsErlaubt = cheatsErlaubt;

    }

    private static final java.util.Set<String> TECHNIK = java.util.Set.of("plugins", "pl", "version", "ver", "about", "icanhasbukkit");

    /** Die Befehlsliste, die der Client bekommt: ohne Präfix-Doppel (bernardserver:…), ohne Technik für Nicht-OPs. */
    @EventHandler
    public void befehlsliste(org.bukkit.event.player.PlayerCommandSendEvent e) {
        boolean op = e.getPlayer().isOp();
        e.getCommands().removeIf(b -> b.contains(":") || !op && TECHNIK.contains(b));
    }

    /** Pluginliste und Version verraten nur Technik: für Nicht-OPs gibt es diese Befehle nicht. */
    @EventHandler(priority = EventPriority.LOWEST, ignoreCancelled = true)
    public void technikBefehl(org.bukkit.event.player.PlayerCommandPreprocessEvent e) {
        if (e.getPlayer().isOp()) return;
        String wort = e.getMessage().substring(1).split(" ")[0].toLowerCase(java.util.Locale.ROOT);
        if (TECHNIK.contains(wort.contains(":") ? wort.substring(wort.indexOf(':') + 1) : wort)) {
            e.setCancelled(true);
            e.getPlayer().sendMessage(Component.text("Unbekannter Befehl. Hilfe gibt es mit /hilfe.", NamedTextColor.RED));
        }
    }

    @EventHandler(priority = EventPriority.LOWEST)
    public void beitreten(PlayerJoinEvent e) {
        verteileRechte(e.getPlayer());
    }

    /** Rechte, die von Listen abhängen (nicht von OP): KI-Bots, Kastell-Besitzer, Cheat-Erlaubnis. */
    void verteileRechte(Player p) {
        PermissionAttachment a = p.addAttachment(plugin);
        // nur erteilen, nie verbieten: ein „false“ hier würde das OP-Recht (default op) überschreiben
        if (istKi.test(p)) a.setPermission("bernard.ki", true);
        if (herrscher.test(p)) a.setPermission("bernard.herrscher", true);
        if (cheatsErlaubt.test(p)) a.setPermission("bernard.cheats", true);
        p.recalculatePermissions();
        p.updateCommands();
    }

    @Override
    public boolean onCommand(CommandSender sender, Command command, String label, String[] args) {
        sender.sendMessage(Component.text("❄ Befehle im Schneedorf ❄", NamedTextColor.AQUA).decorate(TextDecoration.BOLD));
        for (Object o : SEITE) {
            if (o instanceof String titel) {
                sender.sendMessage(Component.text(titel, NamedTextColor.GOLD));
            } else if (o instanceof Eintrag e) {
                Component befehl = Component.text("  " + e.befehl(), NamedTextColor.YELLOW);
                if (e.befehl().startsWith("/")) befehl = befehl.clickEvent(ClickEvent.suggestCommand(e.befehl().replaceAll(" <.*", " ")));
                sender.sendMessage(befehl.append(Component.text(" – " + e.erklaerung(), NamedTextColor.GRAY)));
            }
        }
        sender.sendMessage(Component.text("Tipp: " + TIPPS[(int) (System.currentTimeMillis() / 60000 % TIPPS.length)], NamedTextColor.DARK_AQUA));
        if (sender instanceof Player p && herrscher.test(p)) {
            sender.sendMessage(Component.text("Herrscher: /kastell, /film, /armee (Details mit /kastell info)", NamedTextColor.DARK_RED));
        }
        return true;
    }
}
