package dev.bernard.server;

import java.io.IOException;
import java.io.InputStream;
import java.net.InetSocketAddress;
import java.util.Locale;
import java.util.Set;
import java.util.UUID;
import java.util.stream.Collectors;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;
import org.bukkit.Bukkit;
import org.bukkit.Material;
import org.bukkit.NamespacedKey;
import org.bukkit.command.Command;
import org.bukkit.command.CommandSender;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.bukkit.event.player.PlayerJoinEvent;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.ShapedRecipe;
import org.bukkit.plugin.java.JavaPlugin;

/**
 * Plugin für den Bernard-Server, auf dem Spieler und KI-Bots zusammen spielen.
 * Bisher: die Zipfelmütze mit wehendem Bommel und Claudes animiertes Gesicht. Alles läuft auf dem Server;
 * Spieler brauchen keinen Mod, nur das Ressourcenpaket, das der Server beim Beitreten anbietet.
 */
public final class BernardServer extends JavaPlugin implements Listener {

    private static final UUID PAKET_ID = UUID.nameUUIDFromBytes("bernard-ressourcenpaket".getBytes());

    private PaketServer paket;
    private Wildnisverfall verfall;
    private Set<String> muetzeBeimBeitreten;
    private Geheimtuer geheimtuer;

    @Override
    public void onEnable() {
        saveDefaultConfig();
        getConfig().options().copyDefaults(true); // neue Einstellungen in die vorhandene config.yml übernehmen
        saveConfig();
        try (InputStream zip = getResource("ressourcenpaket.zip")) {
            if (zip == null) throw new IOException("ressourcenpaket.zip fehlt im Plugin");
            paket = new PaketServer(zip.readAllBytes(), getConfig().getInt("ressourcenpaket.port", 25580), getLogger());
            paket.starte();
        } catch (IOException e) {
            getLogger().severe("Ressourcenpaket nicht verfügbar: " + e.getMessage() + ". Die Mütze sieht dann aus wie Papier.");
            paket = null;
        }

        muetzeBeimBeitreten = namen("muetze_beim_beitreten");
        Namensschilder namensschilder = new Namensschilder(this);
        getCommand("nametag").setExecutor(namensschilder);
        Bukkit.getPluginManager().registerEvents(namensschilder, this);
        OpTag opTag = new OpTag(this);
        getCommand("optag").setExecutor(opTag);
        Bukkit.getScheduler().runTaskTimer(this, opTag, 20, 20);

        // Anti-Grief und feste Regeln
        verfall = new Wildnisverfall(this);
        Bukkit.getPluginManager().registerEvents(verfall, this);
        Bukkit.getScheduler().runTaskTimer(this, verfall, 1200, 1200);
        Schutzregeln regeln = new Schutzregeln(namen("ki_bots"), namensschilder::echterName);
        Bukkit.getPluginManager().registerEvents(regeln, this);
        Bukkit.getPluginManager().registerEvents(new KiChat(regeln::istKi), this);
        CheatSchalter cheats = new CheatSchalter(this, Set.copyOf(getConfig().getStringList("cheats_erlaubt")), regeln::istKi);
        getCommand("cheats").setExecutor(cheats);
        Bukkit.getPluginManager().registerEvents(cheats, this);
        MuetzenTakt takt = new MuetzenTakt(this, namen("gesichter"), namensschilder::echterName);
        Bukkit.getScheduler().runTaskTimer(this, takt, 1, 1);
        Bukkit.getPluginManager().registerEvents(takt, this);
        Bukkit.getPluginManager().registerEvents(this, this);

        // Reisen: Turbo-Elytra, Spawn mit Portal, Homes
        Kampf kampf = new Kampf();
        Bukkit.getPluginManager().registerEvents(kampf, this);
        Einfrieren einfrieren = new Einfrieren();
        Bukkit.getPluginManager().registerEvents(einfrieren, this);
        Bukkit.getScheduler().runTaskTimer(this, einfrieren, 5, 5);
        Reise reise = new Reise(einfrieren, getConfig().getDouble("reise.einfrieren_sekunden", 5));
        // KI-Begleiter (z. B. Claude) reisen mit ihrem Spieler mit: nach jedem Teleport neben ihn holen
        reise.nachAnkunft(spieler -> {
            String eigentuemer = spieler.getUniqueId().toString();
            for (Player bot : Bukkit.getOnlinePlayers()) {
                String fuer = getConfig().getString("ki_begleiter." + namensschilder.echterName(bot));
                if (fuer == null || !fuer.equalsIgnoreCase(eigentuemer)) continue;
                Bukkit.getScheduler().runTaskLater(this, () -> {
                    if (!bot.isOnline() || !spieler.isOnline()) return;
                    org.bukkit.Location neben = spieler.getLocation().clone().add(spieler.getLocation().getDirection().setY(0).normalize().multiply(-1.5));
                    neben.setY(spieler.getLocation().getY());
                    bot.teleportAsync(neben, org.bukkit.event.player.PlayerTeleportEvent.TeleportCause.PLUGIN);
                }, 20);
            }
        });
        Reisesperre sperre = new Reisesperre(kampf, (long) (getConfig().getDouble("reise.abklingen_sekunden", 30) * 1000));
        TurboElytra elytra = new TurboElytra(this, sperre, reise, getConfig().getDouble("elytra.tempo", 2.0));
        Bukkit.getPluginManager().registerEvents(elytra, this);
        Bukkit.getScheduler().runTaskTimer(this, elytra, 1, 1);
        getCommand("etp").setExecutor(elytra);
        Homes homes = new Homes(this, getConfig().getInt("homes.max", 3));
        Spawnzone spawn = new Spawnzone(this, reise, homes);
        homes.verbinde(spawn, sperre);
        spawn.regeln(sperre);
        Bukkit.getPluginManager().registerEvents(spawn, this);
        Bukkit.getScheduler().runTaskTimer(this, spawn::saeubere, 200, 200);
        getCommand("spawn").setExecutor(spawn);
        for (String b : new String[] {"sethome", "home", "delhome", "homes"}) getCommand(b).setExecutor(homes);

        // Geld, Markt, Verzaubern, Startpaket und Tod
        Geld geld = new Geld(this, getConfig().getLong("geld.startguthaben", 100));
        Bukkit.getPluginManager().registerEvents(geld, this);
        getCommand("geld").setExecutor(geld);
        getCommand("zahlen").setExecutor(geld);
        Markt markt = new Markt(geld);
        Bukkit.getPluginManager().registerEvents(markt, this);
        getCommand("markt").setExecutor(markt);
        Bauwerke bauwerke = new Bauwerke(this, spawn);
        Bukkit.getPluginManager().registerEvents(bauwerke, this);
        getCommand("bauwerk").setExecutor(bauwerke);
        markt.bauwerke(bauwerke);
        Verzaubern verzaubern = new Verzaubern();
        Bukkit.getPluginManager().registerEvents(verzaubern, this);
        getCommand("verzaubern").setExecutor(verzaubern);
        Neulinge neulinge = new Neulinge(this, geld, regeln::istKi);
        Bukkit.getPluginManager().registerEvents(neulinge, this);
        Bukkit.getScheduler().runTaskTimer(this, neulinge, 1200, 1200);

        // Schneedorf: Zeitung, geheime Händler hinter der Geheimtür, Spiele am Spawn, Zufallsverzauberung, Farmen von Claude
        Dorfzeitung zeitung = new Dorfzeitung(this, geld, spawn, regeln::istKi);
        Bukkit.getPluginManager().registerEvents(zeitung, this);
        getCommand("zeitung").setExecutor(zeitung);
        GeheimHaendler geheim = new GeheimHaendler(this);
        geheim.beiEntdeckung((p, h) -> zeitung.melde("geruechte", "Man munkelt, " + p.getName() + " habe am Spawn etwas sehr Geheimes entdeckt …"));
        Bukkit.getPluginManager().registerEvents(geheim, this);
        getCommand("geheimhaendler").setExecutor(geheim);
        Bukkit.getScheduler().runTaskTimer(this, geheim, 100, 1200);
        geheimtuer = new Geheimtuer(this);
        Bukkit.getPluginManager().registerEvents(geheimtuer, this);
        getCommand("geheimtuer").setExecutor(geheimtuer);
        Spawnspiele spiele = new Spawnspiele(this, spawn, geld, zeitung);
        Bukkit.getPluginManager().registerEvents(spiele, this);
        getCommand("spawnspiel").setExecutor(spiele);
        Bukkit.getScheduler().runTaskTimer(this, spiele, 2, 2);
        Bukkit.getPluginManager().registerEvents(new Zufallsverzauberung(this), this);
        Farmbau farmbau = new Farmbau(this, spawn, regeln::istKi, bot -> {
            String fuer = getConfig().getString("ki_begleiter." + namensschilder.echterName(bot));
            try {
                return fuer == null ? null : UUID.fromString(fuer.trim());
            } catch (IllegalArgumentException ex) {
                return null;
            }
        }, zeitung);
        getCommand("farm").setExecutor(farmbau);

        // Das Kastell über dem Nether-Dach (Wyvern-Zitadelle)
        Kastell kastell = new Kastell(this);
        Bukkit.getPluginManager().registerEvents(kastell, this);
        getCommand("kastell").setExecutor(kastell);
        Bukkit.getScheduler().runTaskTimer(this, kastell::pruefeTrichter, 20, 10);
        NetherReich reich = new NetherReich(this, kastell::darf);
        Bukkit.getPluginManager().registerEvents(reich, this);
        Bukkit.getScheduler().runTaskTimer(this, reich, 40, 20);
        kastell.reich(reich);
        Armee armee = new Armee(this, kastell::darf, regeln::istKi);
        Bukkit.getPluginManager().registerEvents(armee, this);
        Bukkit.getScheduler().runTaskTimer(this, armee, 60, 40);
        getCommand("film").setExecutor(armee);
        getCommand("armee").setExecutor(armee);
        Leibwache wache = new Leibwache(this, kastell::darf, regeln::istKi, namensschilder::echterName);
        Bukkit.getPluginManager().registerEvents(wache, this);
        Bukkit.getScheduler().runTaskTimer(this, wache, 40, 20);
        getCommand("wache").setExecutor(wache);
        regeln.filmFeind(p -> armee.filmFeind(p) || wache.istZiel(p));

        // Befehle: erklärt (/hilfe) oder unsichtbar
        Set<String> cheatListe = Set.copyOf(getConfig().getStringList("cheats_erlaubt"));
        Hilfe hilfe = new Hilfe(this, regeln::istKi, kastell::darf, p -> cheatListe.contains(p.getUniqueId().toString()));
        Bukkit.getPluginManager().registerEvents(hilfe, this);
        getCommand("hilfe").setExecutor(hilfe);
        for (Player p : Bukkit.getOnlinePlayers()) hilfe.verteileRechte(p);

        ShapedRecipe rezept = new ShapedRecipe(new NamespacedKey(this, "zipfelmuetze"), Zipfelmuetze.neu());
        rezept.shape("  R", " R ", "WWW");
        rezept.setIngredient('R', Material.RED_WOOL);
        rezept.setIngredient('W', Material.WHITE_WOOL);
        Bukkit.addRecipe(rezept);
    }

    @Override
    public void onDisable() {
        if (paket != null) paket.stoppe();
        if (verfall != null) verfall.speichere();
        if (geheimtuer != null) geheimtuer.schliesseSofort();
    }

    private Set<String> namen(String schluessel) {
        return getConfig().getStringList(schluessel).stream().map(n -> n.toLowerCase(Locale.ROOT)).collect(Collectors.toSet());
    }

    @EventHandler
    public void beiBeitritt(PlayerJoinEvent e) {
        Player spieler = e.getPlayer();
        if (paket != null) {
            String adresse = getConfig().getString("ressourcenpaket.adresse", "");
            if (adresse.isBlank()) adresse = paket.adresse(hostVon(spieler));
            spieler.setResourcePack(PAKET_ID, adresse, paket.sha1(),
                Component.text("Für die Zipfelmütze mit wehendem Bommel und Claudes Gesicht.", NamedTextColor.GOLD),
                getConfig().getBoolean("ressourcenpaket.pflicht", false));
        }
        if (muetzeBeimBeitreten.contains(spieler.getName().toLowerCase(Locale.ROOT))
            && kopfFrei(spieler)) {
            spieler.getInventory().setHelmet(Zipfelmuetze.neu());
        }
    }

    /** Paper liefert für einen leeren Platz ein leeres Item, nicht null. */
    private static boolean kopfFrei(Player spieler) {
        ItemStack kopf = spieler.getInventory().getHelmet();
        return kopf == null || kopf.isEmpty();
    }

    /** Die Adresse, mit der sich der Spieler verbunden hat; unter der ist auch das Paket erreichbar. */
    private static String hostVon(Player spieler) {
        InetSocketAddress host = spieler.getConnection().getVirtualHost();
        String name = host == null ? null : host.getHostString();
        if (name == null || name.isBlank()) return "localhost";
        return name.contains(":") ? "[" + name + "]" : name; // IPv6
    }

    @Override
    public boolean onCommand(CommandSender sender, Command command, String label, String[] args) {
        Player ziel = args.length > 0 ? Bukkit.getPlayerExact(args[0]) : sender instanceof Player p ? p : null;
        if (ziel == null) {
            sender.sendMessage(Component.text(args.length > 0 ? "Spieler " + args[0] + " ist nicht da." : "Wem? /zipfelmuetze <spieler>", NamedTextColor.RED));
            return true;
        }
        if (kopfFrei(ziel)) {
            ziel.getInventory().setHelmet(Zipfelmuetze.neu());
            sender.sendMessage(Component.text(ziel.getName() + " trägt jetzt eine Zipfelmütze.", NamedTextColor.GREEN));
        } else {
            ziel.getInventory().addItem(Zipfelmuetze.neu()).values().forEach(rest -> ziel.getWorld().dropItem(ziel.getLocation(), rest));
            sender.sendMessage(Component.text(ziel.getName() + " hat eine Zipfelmütze bekommen (Rechtsklick zum Aufsetzen).", NamedTextColor.GREEN));
        }
        return true;
    }
}
