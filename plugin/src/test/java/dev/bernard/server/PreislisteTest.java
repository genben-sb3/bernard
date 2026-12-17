package dev.bernard.server;

import static org.junit.jupiter.api.Assertions.*;

import java.util.HashSet;
import java.util.Set;
import org.junit.jupiter.api.Test;

class PreislisteTest {

    @Test
    void ankaufNieTeurerAlsVerkaufSonstGibtEsGelddruck() {
        for (Preisliste.Ware w : Preisliste.WAREN) {
            if (w.kaufen() > 0 && w.verkaufen() > 0) assertTrue(w.verkaufen() < w.kaufen(), w.material());
            assertTrue(w.menge() >= 1 && w.menge() <= 64, w.material());
            assertTrue(w.kaufen() > 0 || w.verkaufen() > 0, w.material());
        }
    }

    @Test
    void jedeWareNurEinmal() {
        Set<String> gesehen = new HashSet<>();
        for (Preisliste.Ware w : Preisliste.WAREN) assertTrue(gesehen.add(w.material()), "doppelt: " + w.material());
    }

    @Test
    void pvpIstTeurerAlsWerkzeug() {
        long schwert = Preisliste.WAREN.stream().filter(w -> w.material().equals("DIAMOND_SWORD")).findFirst().orElseThrow().kaufen();
        long spitzhacke = Preisliste.WAREN.stream().filter(w -> w.material().equals("DIAMOND_PICKAXE")).findFirst().orElseThrow().kaufen();
        assertTrue(schwert > spitzhacke);
    }
}
