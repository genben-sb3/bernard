package dev.bernard.server;

import java.util.HashMap;
import java.util.Map;
import java.util.UUID;
import org.bukkit.entity.Player;

/** Gemeinsame Regeln für Elytra-Teleport, /home und /spawn: nicht im Kampf, nicht kurz nach einem Kill, Abklingzeit. */
final class Reisesperre implements Homes.ReiseRegeln {

    private final Kampf kampf;
    private final long abklingenMs;
    private final Map<UUID, Long> zuletzt = new HashMap<>();

    Reisesperre(Kampf kampf, long abklingenMs) {
        this.kampf = kampf;
        this.abklingenMs = abklingenMs;
    }

    /** Prüft ohne zu merken. null = darf. */
    String grund(Player p) {
        long gesperrt = kampf.gesperrtNoch(p);
        if (gesperrt > 0) {
            return (kampf.hatKuerzlichGetoetet(p) ? "Du hast gerade jemanden getötet" : "Du bist im Kampf") + ". Teleport geht in " + gesperrt + " s.";
        }
        long warten = Teleportziel.nochWarten(zuletzt.getOrDefault(p.getUniqueId(), 0L), System.currentTimeMillis(), abklingenMs);
        return warten > 0 ? "Teleport lädt noch: " + Teleportziel.dauer(warten) + "." : null;
    }

    void merke(Player p) {
        zuletzt.put(p.getUniqueId(), System.currentTimeMillis());
    }

    @Override
    public String pruefe(Player p) {
        String g = grund(p);
        if (g == null) merke(p);
        return g;
    }
}
