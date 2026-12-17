package dev.bernard.server;

import io.papermc.paper.datacomponent.DataComponentTypes;
import io.papermc.paper.datacomponent.item.CustomModelData;
import io.papermc.paper.datacomponent.item.Equippable;
import java.util.List;
import net.kyori.adventure.key.Key;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;
import org.bukkit.Material;
import org.bukkit.NamespacedKey;
import org.bukkit.inventory.EquipmentSlot;
import org.bukkit.inventory.ItemStack;
import org.bukkit.persistence.PersistentDataType;

/**
 * Das Item: Papier mit dem Modell "bernard:zipfelmuetze" aus dem Ressourcenpaket. Es lässt sich auf den Kopf setzen
 * (Rechtsklick oder in den Helm-Platz legen). Weil es keine Rüstungstextur hat, zeichnet Minecraft es als 3D-Modell
 * auf dem Kopf, so wie einen Kürbis.
 */
public final class Zipfelmuetze {

    static final NamespacedKey MARKE = new NamespacedKey("bernard", "zipfelmuetze");
    static final Key MODELL = Key.key("bernard", "zipfelmuetze");

    private Zipfelmuetze() {
    }

    public static ItemStack neu() {
        ItemStack muetze = ItemStack.of(Material.PAPER);
        muetze.setData(DataComponentTypes.ITEM_MODEL, MODELL);
        muetze.setData(DataComponentTypes.EQUIPPABLE, Equippable.equippable(EquipmentSlot.HEAD).build());
        muetze.setData(DataComponentTypes.MAX_STACK_SIZE, 1);
        muetze.setData(DataComponentTypes.ITEM_NAME, Component.text("Zipfelmütze", NamedTextColor.RED));
        muetze.editPersistentDataContainer(pdc -> pdc.set(MARKE, PersistentDataType.BOOLEAN, true));
        return muetze;
    }

    public static boolean ist(ItemStack item) {
        return item != null && !item.isEmpty() && item.getPersistentDataContainer().has(MARKE);
    }

    /** Eine Kopie mit Pose: Bommel vor/seite (-3..3), Augen und Mund (0 = kein Gesicht). */
    static ItemStack mitPose(ItemStack muetze, int vor, int seite, int augen, int mund) {
        ItemStack kopie = muetze.clone();
        kopie.setData(DataComponentTypes.CUSTOM_MODEL_DATA, CustomModelData.customModelData()
            .addFloats(List.of((float) vor, (float) seite, (float) augen, (float) mund)).build());
        return kopie;
    }
}
