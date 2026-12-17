package dev.bernard.server;

import static org.junit.jupiter.api.Assertions.*;

import java.util.List;
import org.junit.jupiter.api.Test;

class VerfallsListeTest {

    private static final long STUNDE = 3_600_000;

    @Test
    void erstNachAblaufFaellig() {
        VerfallsListe l = new VerfallsListe();
        l.merke(new VerfallsListe.Eintrag("welt", 10, 70, -3, "COBBLESTONE", 0));
        l.merke(new VerfallsListe.Eintrag("welt", 11, 70, -3, "COBBLESTONE", 20 * STUNDE));
        String chunk = VerfallsListe.chunkSchluessel("welt", 0, -1);
        assertEquals(java.util.Set.of(chunk), l.chunksMitFaelligen(24 * STUNDE, 24 * STUNDE));
        List<VerfallsListe.Eintrag> faellig = l.nimmFaellige(chunk, 24 * STUNDE, 24 * STUNDE);
        assertEquals(1, faellig.size());
        assertEquals(10, faellig.get(0).x());
        assertEquals(1, l.groesse(), "der jüngere Block bleibt vorgemerkt");
    }

    @Test
    void abgebauteBloeckeWerdenVergessen() {
        VerfallsListe l = new VerfallsListe();
        l.merke(new VerfallsListe.Eintrag("welt", 5, 64, 5, "DIRT", 0));
        l.vergiss("welt", 5, 64, 5);
        assertEquals(0, l.groesse());
        assertTrue(l.chunksMitFaelligen(Long.MAX_VALUE / 2, 1).isEmpty());
    }

    @Test
    void negativeKoordinatenLandenImRichtigenChunk() {
        assertEquals("welt:-1:-1", new VerfallsListe.Eintrag("welt", -1, 0, -16, "DIRT", 0).chunk());
        assertEquals("welt:0:-2", new VerfallsListe.Eintrag("welt", 15, 0, -17, "DIRT", 0).chunk());
    }

    @Test
    void speichernUndLadenErhaeltAlles() {
        VerfallsListe l = new VerfallsListe();
        l.merke(new VerfallsListe.Eintrag("welt_nether", -300, 40, 12, "NETHERRACK", 123456789L));
        l.merke(new VerfallsListe.Eintrag("welt", 1, 2, 3, "SAND", 42L));
        VerfallsListe neu = VerfallsListe.ausText(l.alsText() + "kaputte zeile\n");
        assertEquals(2, neu.groesse());
        assertEquals(l.alsText().lines().sorted().toList(), neu.alsText().lines().sorted().toList());
    }
}
