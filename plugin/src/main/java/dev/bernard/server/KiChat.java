package dev.bernard.server;

import io.papermc.paper.event.player.AsyncChatEvent;
import java.util.function.Predicate;
import net.kyori.adventure.text.Component;
import org.bukkit.Bukkit;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;

/**
 * KI-Bots haben kein Mojang-Konto und können ihre Chatnachrichten nicht signieren. Clients mit „Nur sichere
 * Chat-Nachrichten anzeigen“ blenden sie dann aus. Deshalb schickt der Server ihre Nachrichten als Systemnachricht im
 * gewohnten Format &lt;Name&gt; Text; die zeigt jeder Client an.
 */
final class KiChat implements Listener {

    private final Predicate<Player> istKi;

    KiChat(Predicate<Player> istKi) {
        this.istKi = istKi;
    }

    @EventHandler(priority = EventPriority.HIGHEST, ignoreCancelled = true)
    public void chat(AsyncChatEvent e) {
        Player p = e.getPlayer();
        if (!istKi.test(p)) return;
        e.setCancelled(true);
        Component zeile = Component.text("<").append(p.displayName()).append(Component.text("> ")).append(e.message());
        Bukkit.getServer().sendMessage(zeile);
    }
}
