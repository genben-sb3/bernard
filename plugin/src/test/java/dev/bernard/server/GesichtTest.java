package dev.bernard.server;

import static org.junit.jupiter.api.Assertions.*;

import java.util.HashSet;
import java.util.Random;
import java.util.Set;
import org.junit.jupiter.api.Test;

class GesichtTest {

    @Test
    void blinzeltVonSelbst() {
        Gesicht g = new Gesicht(new Random(1));
        boolean zu = false;
        for (int i = 0; i < 200; i++) {
            g.schritt();
            zu |= g.augen() == Gesicht.AUGEN_ZU;
        }
        assertTrue(zu);
    }

    @Test
    void meistensSindDieAugenOffen() {
        Gesicht g = new Gesicht(new Random(2));
        int offen = 0;
        for (int i = 0; i < 2000; i++) {
            g.schritt();
            if (g.augen() == Gesicht.AUGEN_OFFEN) offen++;
        }
        assertTrue(offen > 1500, "offen: " + offen);
    }

    @Test
    void schautAbUndZuZurSeite() {
        Gesicht g = new Gesicht(new Random(3));
        Set<Integer> gesehen = new HashSet<>();
        for (int i = 0; i < 2000; i++) {
            g.schritt();
            gesehen.add(g.augen());
        }
        assertTrue(gesehen.contains(Gesicht.AUGEN_RECHTS) || gesehen.contains(Gesicht.AUGEN_LINKS));
    }

    @Test
    void beimRedenBewegtSichDerMundUndDanachLaechelt(){
        Gesicht g = new Gesicht(new Random(4));
        g.rede("x".repeat(40));
        Set<Integer> muender = new HashSet<>();
        for (int i = 0; i < 40; i++) {
            g.schritt();
            muender.add(g.mund());
        }
        assertTrue(muender.size() >= 3, "verschiedene Münder: " + muender);
        for (int i = 0; i < 5; i++) g.schritt();
        assertFalse(g.redetGerade());
        assertEquals(Gesicht.MUND_LAECHELN, g.mund());
    }

    @Test
    void auchEinKurzesWortDauertEinenMomentUndLangeTexteNichtEwig() {
        Gesicht kurz = new Gesicht(new Random(5));
        kurz.rede("x");
        for (int i = 0; i < 10; i++) kurz.schritt();
        assertTrue(kurz.redetGerade());

        Gesicht lang = new Gesicht(new Random(6));
        lang.rede("x".repeat(10_000));
        for (int i = 0; i < 161; i++) lang.schritt();
        assertFalse(lang.redetGerade());
    }

    @Test
    void freuenUndStaunenZeigenSichInDenAugen() {
        Gesicht g = new Gesicht(new Random(7));
        g.staune();
        g.schritt();
        assertTrue(g.augen() == Gesicht.AUGEN_GROSS || g.augen() == Gesicht.AUGEN_ZU);
        Gesicht h = new Gesicht(new Random(8));
        h.freue();
        h.schritt();
        assertTrue(h.augen() == Gesicht.AUGEN_LACHEND || h.augen() == Gesicht.AUGEN_ZU);
    }

    @Test
    void erkenntDieStimmungAmText() {
        assertEquals(Gesicht.Stimmung.FROEHLICH, Gesicht.stimmung("hoppla, das war wohl nix ^^"));
        assertEquals(Gesicht.Stimmung.FROEHLICH, Gesicht.stimmung("Juhu, Diamanten!"));
        assertEquals(Gesicht.Stimmung.FROEHLICH, Gesicht.stimmung("hahaha"));
        assertEquals(Gesicht.Stimmung.ERSTAUNT, Gesicht.stimmung("Wow, ist das hoch!"));
        assertEquals(Gesicht.Stimmung.ERSTAUNT, Gesicht.stimmung("ein Creeper?!"));
        assertEquals(Gesicht.Stimmung.NORMAL, Gesicht.stimmung("Ich hole dir drei Holz."));
        assertEquals(Gesicht.Stimmung.NORMAL, Gesicht.stimmung("Hallo Ben"), "„ha“ in „Hallo“ ist kein Lachen");
        assertEquals(Gesicht.Stimmung.NORMAL, Gesicht.stimmung("I'd like that"));
        assertEquals(Gesicht.Stimmung.FROEHLICH, Gesicht.stimmung("xD"));
    }

    @Test
    void froehlicheSaetzeLachenMitDenAugen() {
        Gesicht g = new Gesicht(new Random(9));
        g.rede("Juhu, geschafft ^^");
        int lachend = 0;
        for (int i = 0; i < 20; i++) {
            g.schritt();
            if (g.augen() == Gesicht.AUGEN_LACHEND) lachend++;
        }
        assertTrue(lachend > 12, "lachend: " + lachend);
    }

    @Test
    void erstaunteSaetzeMachenGrosseAugen() {
        Gesicht g = new Gesicht(new Random(10));
        g.rede("Wow, ein Creeper!");
        g.schritt();
        assertTrue(g.augen() == Gesicht.AUGEN_GROSS || g.augen() == Gesicht.AUGEN_ZU);
    }
}
