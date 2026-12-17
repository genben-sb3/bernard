package dev.bernard.server;

import io.papermc.paper.datacomponent.DataComponentTypes;
import io.papermc.paper.datacomponent.item.Equippable;
import net.kyori.adventure.key.Key;
import org.bukkit.inventory.EquipmentSlot;
import io.papermc.paper.dialog.Dialog;
import io.papermc.paper.registry.data.dialog.ActionButton;
import io.papermc.paper.registry.data.dialog.DialogBase;
import io.papermc.paper.registry.data.dialog.action.DialogAction;
import io.papermc.paper.registry.data.dialog.body.DialogBody;
import io.papermc.paper.registry.data.dialog.input.DialogInput;
import io.papermc.paper.registry.data.dialog.type.DialogType;
import java.time.Duration;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.OptionalInt;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.event.ClickCallback;
import net.kyori.adventure.text.format.NamedTextColor;
import net.kyori.adventure.text.format.TextDecoration;
import org.bukkit.Bukkit;
import org.bukkit.Material;
import org.bukkit.NamespacedKey;
import org.bukkit.command.Command;
import org.bukkit.command.CommandExecutor;
import org.bukkit.command.CommandSender;
import org.bukkit.entity.ItemFrame;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.entity.PlayerDeathEvent;
import org.bukkit.event.inventory.InventoryClickEvent;
import org.bukkit.event.inventory.InventoryDragEvent;
import org.bukkit.event.inventory.InventoryType;
import org.bukkit.event.player.PlayerArmorStandManipulateEvent;
import org.bukkit.event.player.PlayerDropItemEvent;
import org.bukkit.event.player.PlayerInteractEntityEvent;
import org.bukkit.event.player.PlayerSwapHandItemsEvent;
import org.bukkit.inventory.ItemStack;
import org.bukkit.persistence.PersistentDataType;
import org.bukkit.plugin.Plugin;
import org.bukkit.util.Vector;

/**
 * Die Turbo-Elytra: Jeder Spieler bekommt eine, für immer. Man kann sie nicht wegwerfen, nicht in Kisten legen und
 * verliert sie auch beim Tod nicht. Sie fliegt von selbst schneller und kann teleportieren: Shift+F (oder /etp x [y] z)
 * öffnet ein Fenster für Koordinaten. Teleport geht nicht im Kampf, nicht eine Minute nach einem Kill, nicht in feste
 * Blöcke, alle 30 Sekunden einmal; ist am Ziel ein Spieler, geht es ~1000 Blöcke weiter. Danach kurz eingefroren.
 */
final class TurboElytra implements Listener, Runnable, CommandExecutor {

    static final NamespacedKey MARKE = new NamespacedKey("bernard", "turbo_elytra");

    private final Plugin plugin;
    private final Reisesperre sperre;
    private final Reise reise;
    private final double tempo;

    TurboElytra(Plugin plugin, Reisesperre sperre, Reise reise, double tempo) {
        this.plugin = plugin;
        this.sperre = sperre;
        this.reise = reise;
        this.tempo = tempo;
    }

    static ItemStack neu() {
        ItemStack e = ItemStack.of(Material.ELYTRA);
        e.setData(DataComponentTypes.ITEM_NAME, Component.text("Turbo-Elytra", NamedTextColor.AQUA, TextDecoration.BOLD));
        e.setData(DataComponentTypes.UNBREAKABLE);
        e.setData(DataComponentTypes.ENCHANTMENT_GLINT_OVERRIDE, true);
        e.setData(DataComponentTypes.LORE, io.papermc.paper.datacomponent.item.ItemLore.lore(List.of(
            Component.text("Fliegt von selbst schneller.", NamedTextColor.GRAY),
            Component.text("Shift + F oder /etp: teleportieren", NamedTextColor.GRAY),
            Component.text("Gehört dir für immer.", NamedTextColor.DARK_AQUA))));
        e.editPersistentDataContainer(pdc -> pdc.set(MARKE, PersistentDataType.BOOLEAN, true));
        return e;
    }

    /** Beim Beitreten: ein Overlay von vorher (Absturz, Ausloggen im Flug) entfernen. */
    @EventHandler
    public void beitreten(org.bukkit.event.player.PlayerJoinEvent e) {
        ItemStack brust = e.getPlayer().getInventory().getChestplate();
        if (ist(brust) && hatOverlay(brust)) e.getPlayer().getInventory().setChestplate(mitOverlay(brust, false));
    }

    static boolean ist(ItemStack item) {
        return item != null && !item.isEmpty() && item.getPersistentDataContainer().has(MARKE);
    }

    static boolean traegt(Player p) {
        return ist(p.getInventory().getChestplate());
    }

    /** Ob der Spieler seine Elytra irgendwo hat (Inventar, angezogen, Endertruhe). */
    static boolean hat(Player p) {
        for (ItemStack i : p.getInventory().getContents()) if (ist(i)) return true;
        for (ItemStack i : p.getEnderChest().getContents()) if (ist(i)) return true;
        return ist(p.getItemOnCursor());
    }

    /** Gibt die Elytra (wieder), wenn sie fehlt: zieht sie an, wenn der Brustplatz frei ist. */
    static void gibFallsFehlt(Player p) {
        if (hat(p)) return;
        ItemStack brust = p.getInventory().getChestplate();
        if (brust == null || brust.isEmpty()) p.getInventory().setChestplate(neu());
        else p.getInventory().addItem(neu()).values().forEach(rest -> p.getInventory().setItemInOffHand(rest));
    }

    // ---------- Schneller fliegen ----------

    static final Key OVERLAY = Key.key("bernard", "misc/turbo_blur");
    private static final double OVERLAY_AB = 35, OVERLAY_BIS = 25; // Blöcke/s: an ab 35, aus unter 25
    private final Map<String, Long> vorgeladen = new HashMap<>();  // "welt:cx:cz" → bis wann halten
    private long tick;

    /**
     * Jeden Tick: wer mit der Turbo-Elytra gleitet, wird wie von einer Rakete gezogen, nur dauerhaft. Bei hohem Tempo
     * legt sich ein Dunst-Overlay über das Bild (verdeckt, dass Chunks noch laden) und der Server lädt die Chunks in
     * Flugrichtung im Voraus.
     */
    @Override
    public void run() {
        tick++;
        long jetzt = System.currentTimeMillis();
        for (Player p : Bukkit.getOnlinePlayers()) {
            ItemStack brust = p.getInventory().getChestplate();
            if (!ist(brust)) continue;
            double tempoJetzt = 0;
            if (p.isGliding()) {
                Vector v = p.getVelocity();
                tempoJetzt = v.length() * 20;
                // Nur alle 2 Ticks und nur bei spürbarer Abweichung schieben: weniger Pakete, weniger Ruckeln
                if (tick % 2 == 0) {
                    Vector blick = p.getLocation().getDirection();
                    Vector ziel = blick.clone().multiply(tempo + 0.2);
                    if (v.distanceSquared(ziel) > 0.0025) {
                        Vector neu = v.clone().add(ziel.subtract(v).multiply(0.6));
                        p.setVelocity(neu);
                        tempoJetzt = neu.length() * 20;
                    }
                }
                if (tempoJetzt > OVERLAY_BIS && tick % 20 == 0) ladeVoraus(p, v, jetzt);
            }
            boolean an = hatOverlay(brust);
            if (!an && tempoJetzt >= OVERLAY_AB) p.getInventory().setChestplate(mitOverlay(brust, true));
            else if (an && tempoJetzt < OVERLAY_BIS) p.getInventory().setChestplate(mitOverlay(brust, false));
        }
        if (tick % 20 == 0) gibChunksFrei(jetzt);
    }

    static boolean hatOverlay(ItemStack elytra) {
        Equippable e = elytra.getData(DataComponentTypes.EQUIPPABLE);
        return e != null && e.cameraOverlay() != null;
    }

    /** Die Elytra mit oder ohne Vollbild-Overlay (wie beim Kürbis auf dem Kopf), sonst unverändert. */
    static ItemStack mitOverlay(ItemStack elytra, boolean an) {
        ItemStack kopie = elytra.clone();
        Equippable.Builder b = Equippable.equippable(EquipmentSlot.CHEST)
            .assetId(Key.key("minecraft", "elytra"))
            .equipSound(Key.key("minecraft", "item.armor.equip_elytra"));
        if (an) b.cameraOverlay(OVERLAY);
        kopie.setData(DataComponentTypes.EQUIPPABLE, b.build());
        return kopie;
    }

    /** Lädt die Chunks 3 bis 13 Chunks voraus in Flugrichtung (im Hintergrund) und hält sie 30 s. */
    private void ladeVoraus(Player p, Vector v, long jetzt) {
        Vector richtung = v.clone().setY(0);
        if (richtung.lengthSquared() < 1e-6) return;
        richtung.normalize();
        org.bukkit.World welt = p.getWorld();
        org.bukkit.Location o = p.getLocation();
        for (int i = 3; i <= 13; i++) {
            int cx = (int) Math.floor((o.getX() + richtung.getX() * i * 16) / 16), cz = (int) Math.floor((o.getZ() + richtung.getZ() * i * 16) / 16);
            String schluessel = welt.getName() + ":" + cx + ":" + cz;
            if (vorgeladen.containsKey(schluessel)) {
                vorgeladen.put(schluessel, jetzt + 30_000);
                continue;
            }
            if (welt.isChunkLoaded(cx, cz)) continue; // schon da: nichts zu tun
            vorgeladen.put(schluessel, jetzt + 30_000);
            welt.addPluginChunkTicket(cx, cz, plugin);
            welt.getChunkAtAsync(cx, cz, true);
        }
    }

    private void gibChunksFrei(long jetzt) {
        vorgeladen.entrySet().removeIf(e -> {
            if (e.getValue() > jetzt) return false;
            String[] t = e.getKey().split(":");
            org.bukkit.World w = Bukkit.getWorld(t[0]);
            if (w != null) w.removePluginChunkTicket(Integer.parseInt(t[1]), Integer.parseInt(t[2]), plugin);
            return true;
        });
    }

    // ---------- Unverlierbar ----------

    @EventHandler(ignoreCancelled = true)
    public void wegwerfen(PlayerDropItemEvent e) {
        if (ist(e.getItemDrop().getItemStack())) {
            e.setCancelled(true);
            e.getPlayer().sendActionBar(Component.text("Deine Turbo-Elytra bleibt bei dir.", NamedTextColor.AQUA));
        }
    }

    private static boolean fremdesInventar(InventoryType typ) {
        return typ != InventoryType.CRAFTING && typ != InventoryType.PLAYER && typ != InventoryType.CREATIVE && typ != InventoryType.ENDER_CHEST;
    }

    @EventHandler(ignoreCancelled = true)
    public void verschieben(InventoryClickEvent e) {
        // Wegwerfen per Q oder aus dem Inventar heraus: schon den Klick abfangen, dann bleibt sie, wo sie ist
        if (e.getAction().name().startsWith("DROP_") && (ist(e.getCurrentItem()) || ist(e.getCursor()))) {
            e.setCancelled(true);
            return;
        }
        if (!fremdesInventar(e.getView().getTopInventory().getType())) return;
        boolean obenGeklickt = e.getClickedInventory() == e.getView().getTopInventory();
        ItemStack hotbar = e.getHotbarButton() >= 0 ? e.getWhoClicked().getInventory().getItem(e.getHotbarButton()) : null;
        if (obenGeklickt && (ist(e.getCursor()) || ist(hotbar)) || !obenGeklickt && e.isShiftClick() && ist(e.getCurrentItem())) {
            e.setCancelled(true);
        }
    }

    @EventHandler(ignoreCancelled = true)
    public void ziehen(InventoryDragEvent e) {
        if (!ist(e.getOldCursor()) || !fremdesInventar(e.getView().getTopInventory().getType())) return;
        int oben = e.getView().getTopInventory().getSize();
        if (e.getRawSlots().stream().anyMatch(s -> s < oben)) e.setCancelled(true);
    }

    @EventHandler(ignoreCancelled = true)
    public void aufhaengen(PlayerInteractEntityEvent e) {
        if (e.getRightClicked() instanceof ItemFrame && ist(e.getPlayer().getInventory().getItem(e.getHand()))) e.setCancelled(true);
    }

    @EventHandler(ignoreCancelled = true)
    public void ruestungsstaender(PlayerArmorStandManipulateEvent e) {
        if (ist(e.getPlayerItem())) e.setCancelled(true);
    }

    @EventHandler(priority = EventPriority.HIGHEST)
    public void tod(PlayerDeathEvent e) {
        e.getDrops().removeIf(TurboElytra::ist); // bleibt im Inventar (keepInventory) oder kommt beim Respawn wieder
    }

    // ---------- Teleport ----------

    @EventHandler(ignoreCancelled = true)
    public void shiftF(PlayerSwapHandItemsEvent e) {
        Player p = e.getPlayer();
        if (!p.isSneaking() || !traegt(p)) return;
        e.setCancelled(true);
        zeigeFenster(p);
    }

    void zeigeFenster(Player p) {
        Location ort = new Location(p);
        Dialog fenster = Dialog.create(b -> b.empty()
            .base(DialogBase.builder(Component.text("Turbo-Elytra: Teleport", NamedTextColor.AQUA))
                .body(List.of(DialogBody.plainMessage(Component.text(
                    "Du bist bei " + ort.x + " " + ort.y + " " + ort.z + ". Y leer lassen = Oberfläche. "
                        + "Nicht im Kampf, nicht kurz nach einem Kill, alle 7 Minuten.", NamedTextColor.GRAY))))
                .inputs(List.of(
                    DialogInput.text("x", Component.text("X")).maxLength(12).build(),
                    DialogInput.text("y", Component.text("Y (leer = Oberfläche)")).maxLength(6).build(),
                    DialogInput.text("z", Component.text("Z")).maxLength(12).build()))
                .build())
            .type(DialogType.confirmation(
                ActionButton.builder(Component.text("Teleportieren", NamedTextColor.GREEN))
                    .action(DialogAction.customClick((antwort, wer) -> {
                        if (wer instanceof Player spieler) Bukkit.getScheduler().runTask(plugin,
                            () -> teleportiere(spieler, antwort.getText("x"), antwort.getText("y"), antwort.getText("z")));
                    }, ClickCallback.Options.builder().uses(1).lifetime(Duration.ofMinutes(5)).build())).build(),
                ActionButton.builder(Component.text("Abbrechen")).build())));
        p.showDialog(fenster);
    }

    private record Location(int x, int y, int z) {
        Location(Player p) {
            this(p.getLocation().getBlockX(), p.getLocation().getBlockY(), p.getLocation().getBlockZ());
        }
    }

    /** /etp <x> [y] <z>: dasselbe wie das Fenster, für den Chat (T drücken, /etp 100 250). */
    @Override
    public boolean onCommand(CommandSender sender, Command command, String label, String[] args) {
        if (!(sender instanceof Player p)) return true;
        if (args.length == 0) {
            if (traegt(p)) zeigeFenster(p);
            else Reise.sag(p, "Zieh deine Turbo-Elytra an, dann: /etp <x> [y] <z>", false);
            return true;
        }
        if (args.length != 2 && args.length != 3) {
            Reise.sag(p, "/etp <x> <z> oder /etp <x> <y> <z>", false);
            return true;
        }
        teleportiere(p, args[0], args.length == 3 ? args[1] : "", args[args.length - 1]);
        return true;
    }

    void teleportiere(Player p, String xs, String ys, String zs) {
        if (!traegt(p)) {
            Reise.sag(p, "Teleportieren geht nur mit angezogener Turbo-Elytra.", false);
            return;
        }
        OptionalInt x = Teleportziel.zahl(xs), z = Teleportziel.zahl(zs), y = Teleportziel.zahl(ys);
        if (x.isEmpty() || z.isEmpty() || Teleportziel.ungueltig(ys)) {
            Reise.sag(p, "Bitte X und Z als Zahlen angeben (Y darf leer bleiben).", false);
            return;
        }
        String nein = sperre.grund(p);
        if (nein != null) {
            Reise.sag(p, nein, false);
            return;
        }
        Integer hoehe = y.isPresent() ? y.getAsInt() : null;
        reise.nach(p, p.getWorld(), x.getAsInt(), hoehe, z.getAsInt()).thenAccept(fehler -> {
            if (fehler == null || fehler.startsWith("Dort war schon jemand")) {
                sperre.merke(p);
                if (fehler != null) Reise.sag(p, fehler, true);
            } else {
                Reise.sag(p, fehler, false);
            }
        });
    }
}
