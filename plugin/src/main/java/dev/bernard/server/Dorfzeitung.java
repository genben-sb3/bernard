package dev.bernard.server;

import java.io.File;
import java.io.IOException;
import java.time.LocalDate;
import java.time.LocalTime;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import java.time.temporal.ChronoUnit;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Random;
import java.util.UUID;
import java.util.function.Predicate;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.event.ClickEvent;
import net.kyori.adventure.text.format.NamedTextColor;
import net.kyori.adventure.text.format.TextDecoration;
import net.kyori.adventure.text.serializer.plain.PlainTextComponentSerializer;
import org.bukkit.Material;
import org.bukkit.block.Block;
import org.bukkit.command.Command;
import org.bukkit.command.CommandExecutor;
import org.bukkit.command.CommandSender;
import org.bukkit.configuration.file.YamlConfiguration;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.block.Action;
import org.bukkit.event.entity.PlayerDeathEvent;
import org.bukkit.event.player.PlayerAdvancementDoneEvent;
import org.bukkit.event.player.PlayerInteractEvent;
import org.bukkit.event.player.PlayerJoinEvent;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.BookMeta;
import org.bukkit.plugin.Plugin;

/**
 * Die Dorfzeitung „Schneedorf-Bote“: Jeden Tag (echte Zeit, Berlin) eine neue Ausgabe. Hinein kommt von selbst, was im
 * Dorf passiert (neue Nachbarn, Erfolge, Todesfälle, Gerüchte), dazu Claudes Kolumne und Kleinanzeigen der Spieler.
 * Lesen: /zeitung [gestern] oder Rechtsklick auf ein Lesepult am Spawn.
 */
final class Dorfzeitung implements Listener, CommandExecutor {

    private static final ZoneId ZEITZONE = ZoneId.of("Europe/Berlin");
    private static final DateTimeFormatter DATUM = DateTimeFormatter.ofPattern("EEEE, d. MMMM yyyy", Locale.GERMAN);
    private static final long ANZEIGE_PREIS = 20;
    private static final int ANZEIGEN_PRO_TAG = 2;

    /** Rubriken in der Reihenfolge, in der sie in der Zeitung stehen. */
    static final Map<String, String> RUBRIKEN = new LinkedHashMap<>();
    static {
        RUBRIKEN.put("kolumne", "Claudes Kolumne");
        RUBRIKEN.put("dorf", "Aus dem Dorf");
        RUBRIKEN.put("erfolge", "Erfolge");
        RUBRIKEN.put("geruechte", "Gerüchte");
        RUBRIKEN.put("todesfaelle", "Unglücke");
        RUBRIKEN.put("anzeigen", "Kleinanzeigen");
    }

    private static final String[] WETTER = {
        "Leichter Schneefall, abends klar. Perfekt für Spaziergänge.", "Dicke Flocken! Schal nicht vergessen.",
        "Eisig und sonnig. Die Eisbahn ist spiegelglatt.", "Schneesturm am Nachmittag. Bleibt nah am Lagerfeuer.",
        "Pulverschnee bis zum Horizont. Die Schlitten freuen sich.", "Nebel über dem Dorf. Wer weiß, was sich darin versteckt …",
        "Frostige Nacht, Polarlichter möglich."};
    private static final String[] RAETSEL = {
        "Wo Bücher stehen, die keiner liest, geht's hinab, wenn man sich klein macht.",
        "Im warmen Häuschen am Ostweg flüstern die Regale.",
        "Vier Händler, die man nie auf dem Markt sieht. Wer sich vor dem Bücherregal duckt, trifft sie vielleicht.",
        "Geheimnisse liegen manchmal direkt unter den Füßen der Neuen."};

    private final Plugin plugin;
    private final File ordner;
    private final Geld geld;
    private final Spawnzone spawn;
    private final Predicate<Player> istKi;

    Dorfzeitung(Plugin plugin, Geld geld, Spawnzone spawn, Predicate<Player> istKi) {
        this.plugin = plugin;
        this.geld = geld;
        this.spawn = spawn;
        this.istKi = istKi;
        this.ordner = new File(plugin.getDataFolder(), "zeitung");
        ordner.mkdirs();
    }

    static LocalDate heute() {
        return LocalDate.now(ZEITZONE);
    }

    private File datei(LocalDate tag) {
        return new File(ordner, tag + ".yml");
    }

    /** Eine Meldung für die heutige Ausgabe. false: nicht aufgenommen (doppelt, Rubrik voll oder Speichern fehlgeschlagen). */
    boolean melde(String rubrik, String text) {
        LocalDate tag = heute();
        YamlConfiguration y = YamlConfiguration.loadConfiguration(datei(tag));
        List<String> liste = new ArrayList<>(y.getStringList(rubrik));
        if (liste.stream().anyMatch(s -> s.endsWith(" " + text)) || liste.size() >= 40) return false;
        liste.add(LocalTime.now(ZEITZONE).truncatedTo(ChronoUnit.MINUTES) + " " + text);
        y.set(rubrik, liste);
        try {
            y.save(datei(tag));
            return true;
        } catch (IOException e) {
            plugin.getLogger().warning("Zeitung nicht gespeichert: " + e.getMessage());
            return false;
        }
    }

    /** Wie viele Einträge einer Rubrik mit genau diesem Ende (z. B. „ – Name“) es heute gibt. */
    private int zaehle(LocalDate tag, String rubrik, String ende) {
        return (int) YamlConfiguration.loadConfiguration(datei(tag)).getStringList(rubrik).stream().filter(s -> s.endsWith(ende)).count();
    }

    // ---------- Das Buch ----------

    ItemStack ausgabe(LocalDate tag) {
        YamlConfiguration y = YamlConfiguration.loadConfiguration(datei(tag));
        Random r = new Random(tag.toEpochDay() * 31 + 7);
        List<Component> seiten = new ArrayList<>();

        Component titel = Component.text("❄ Schneedorf-Bote ❄\n", NamedTextColor.DARK_BLUE).decorate(TextDecoration.BOLD)
            .append(Component.text(tag.format(DATUM) + "\n\n", NamedTextColor.DARK_GRAY).decoration(TextDecoration.BOLD, false))
            .append(Component.text("Wetter: ", NamedTextColor.DARK_AQUA).decoration(TextDecoration.BOLD, false))
            .append(Component.text(WETTER[r.nextInt(WETTER.length)] + "\n\n", NamedTextColor.BLACK).decoration(TextDecoration.BOLD, false));
        long bisWeihnachten = ChronoUnit.DAYS.between(tag, LocalDate.of(tag.getMonthValue() == 12 && tag.getDayOfMonth() > 24 ? tag.getYear() + 1 : tag.getYear(), 12, 24));
        if (bisWeihnachten > 0 && bisWeihnachten <= 30) {
            titel = titel.append(Component.text("Noch " + bisWeihnachten + (bisWeihnachten == 1 ? " Tag" : " Tage") + " bis Heiligabend!\n\n", NamedTextColor.DARK_RED).decoration(TextDecoration.BOLD, false));
        } else if (bisWeihnachten == 0) {
            titel = titel.append(Component.text("Frohe Weihnachten, Schneedorf!\n\n", NamedTextColor.DARK_RED).decoration(TextDecoration.BOLD, false));
        }
        seiten.add(titel);

        boolean irgendwas = false;
        for (Map.Entry<String, String> rubrik : RUBRIKEN.entrySet()) {
            List<String> eintraege = y.getStringList(rubrik.getKey());
            if (eintraege.isEmpty()) continue;
            irgendwas = true;
            Component seite = Component.text(rubrik.getValue() + "\n", NamedTextColor.DARK_BLUE).decorate(TextDecoration.BOLD);
            int zeilen = 2;
            for (String e : eintraege) {
                String text = e.length() > 6 && e.charAt(2) == ':' ? e.substring(6) : e; // Uhrzeit weglassen
                int noetig = (text.length() + 2) / 19 + 1;
                if (zeilen + noetig > 13) {
                    seiten.add(seite);
                    seite = Component.text(rubrik.getValue() + " (weiter)\n", NamedTextColor.DARK_BLUE).decorate(TextDecoration.BOLD);
                    zeilen = 2;
                }
                seite = seite.append(Component.text("• " + text + "\n", NamedTextColor.BLACK).decoration(TextDecoration.BOLD, false));
                zeilen += noetig;
            }
            seiten.add(seite);
        }
        if (!irgendwas) seiten.add(Component.text("Heute ist es noch still im Dorf. Schau später nochmal rein!", NamedTextColor.DARK_GRAY));
        seiten.add(Component.text("Rätselecke\n\n", NamedTextColor.DARK_PURPLE).decorate(TextDecoration.BOLD)
            .append(Component.text(RAETSEL[r.nextInt(RAETSEL.length)] + "\n\n", NamedTextColor.BLACK).decoration(TextDecoration.BOLD, false))
            .append(Component.text("Eigene Anzeige: /zeitung anzeige <text> (" + ANZEIGE_PREIS + " Münzen)", NamedTextColor.DARK_GRAY).decoration(TextDecoration.BOLD, false)));

        ItemStack buch = ItemStack.of(Material.WRITTEN_BOOK);
        buch.editMeta(BookMeta.class, m -> {
            m.title(Component.text("Schneedorf-Bote"));
            m.author(Component.text("Die Redaktion"));
            m.pages(seiten.size() > 100 ? seiten.subList(0, 100) : seiten);
        });
        return buch;
    }

    // ---------- Was von selbst in die Zeitung kommt ----------

    @EventHandler
    public void beitreten(PlayerJoinEvent e) {
        Player p = e.getPlayer();
        if (!p.hasPlayedBefore()) melde("dorf", p.getName() + " ist neu im Schneedorf. Herzlich willkommen!");
        if (istKi.test(p)) return;
        p.sendMessage(Component.text("📰 Die Dorfzeitung von heute ist da: ", NamedTextColor.GOLD)
            .append(Component.text("[lesen]", NamedTextColor.AQUA).clickEvent(ClickEvent.runCommand("/zeitung"))));
    }

    @EventHandler(priority = EventPriority.MONITOR)
    public void tod(PlayerDeathEvent e) {
        Component nachricht = e.deathMessage();
        if (nachricht != null) melde("todesfaelle", PlainTextComponentSerializer.plainText().serialize(nachricht) + ". Gute Besserung!");
    }

    @EventHandler(priority = EventPriority.MONITOR)
    public void erfolg(PlayerAdvancementDoneEvent e) {
        var anzeige = e.getAdvancement().getDisplay();
        if (anzeige == null || !anzeige.doesAnnounceToChat() || e.getAdvancement().getKey().getKey().startsWith("recipes/")) return;
        String was = PlainTextComponentSerializer.plainText().serialize(anzeige.title());
        melde("erfolge", e.getPlayer().getName() + " hat „" + was + "“ geschafft" + (anzeige.frame().name().equals("CHALLENGE") ? ". Respekt!" : "."));
    }

    /** Lesepulte am Spawn zeigen die Zeitung. */
    @EventHandler(priority = EventPriority.HIGH)
    public void pult(PlayerInteractEvent e) {
        Block b = e.getClickedBlock();
        if (e.getAction() != Action.RIGHT_CLICK_BLOCK || b == null || b.getType() != Material.LECTERN || spawn == null || !spawn.drin(b.getLocation())) return;
        e.setCancelled(true);
        e.getPlayer().openBook(ausgabe(heute()));
    }

    // ---------- Befehl ----------

    @Override
    public boolean onCommand(CommandSender sender, Command command, String label, String[] args) {
        String unter = args.length > 0 ? args[0].toLowerCase(Locale.ROOT) : "";
        String text = args.length > 1 ? String.join(" ", java.util.Arrays.copyOfRange(args, 1, args.length)).trim() : "";
        switch (unter) {
            case "kolumne" -> {
                if (!(sender instanceof Player p && istKi.test(p)) && !sender.isOp()) {
                    sender.sendMessage(Component.text("Die Kolumne schreibt Claude.", NamedTextColor.RED));
                } else if (text.length() < 5 || text.length() > 400) {
                    sender.sendMessage(Component.text("Kolumne: 5 bis 400 Zeichen.", NamedTextColor.RED));
                } else {
                    melde("kolumne", text + " – " + sender.getName());
                    sender.sendMessage(Component.text("Kolumne steht in der heutigen Zeitung.", NamedTextColor.GREEN));
                }
            }
            case "meldung" -> { // für OPs: eigene Meldung in eine Rubrik
                if (!sender.isOp() || args.length < 3 || !RUBRIKEN.containsKey(args[1])) {
                    sender.sendMessage(Component.text("/zeitung meldung <" + String.join("|", RUBRIKEN.keySet()) + "> <text> (OPs)", NamedTextColor.RED));
                } else {
                    melde(args[1], String.join(" ", java.util.Arrays.copyOfRange(args, 2, args.length)));
                    sender.sendMessage(Component.text("Gemeldet.", NamedTextColor.GREEN));
                }
            }
            case "anzeige" -> {
                if (!(sender instanceof Player p)) return true;
                UUID id = p.getUniqueId();
                if (text.length() < 3 || text.length() > 120) {
                    Reise.sag(p, "Anzeige: /zeitung anzeige <text> (3 bis 120 Zeichen, kostet " + ANZEIGE_PREIS + " Münzen).", false);
                } else if (zaehle(heute(), "anzeigen", " – " + p.getName()) >= ANZEIGEN_PRO_TAG) {
                    Reise.sag(p, "Heute hast du schon " + ANZEIGEN_PRO_TAG + " Anzeigen aufgegeben.", false);
                } else if (!geld.abbuchen(id, ANZEIGE_PREIS)) {
                    Reise.sag(p, "Eine Anzeige kostet " + ANZEIGE_PREIS + " Münzen, so viel hast du nicht.", false);
                } else if (!melde("anzeigen", text + " – " + p.getName())) {
                    geld.gutschreiben(id, ANZEIGE_PREIS); // nicht erschienen: Geld zurück
                    Reise.sag(p, "Diese Anzeige steht schon drin oder die Zeitung ist heute voll. Du bekommst dein Geld zurück.", false);
                } else {
                    Reise.sag(p, "Deine Anzeige steht in der heutigen Zeitung (−" + ANZEIGE_PREIS + " Münzen).", true);
                }
            }
            case "gestern" -> {
                if (sender instanceof Player p) p.openBook(ausgabe(heute().minusDays(1)));
            }
            default -> {
                if (sender instanceof Player p) p.openBook(ausgabe(heute()));
                else sender.sendMessage(Component.text("/zeitung [gestern] | anzeige <text> | kolumne <text>", NamedTextColor.YELLOW));
            }
        }
        return true;
    }
}
