package dev.bernard.server;

import static org.junit.jupiter.api.Assertions.*;

import org.junit.jupiter.api.Test;

class MuetzenPhysikTest {

    private static final double DT = 0.05;

    /** n Ticks mit gleichem Antrieb; liefert die größte und kleinste Auslenkung (vor, seite) dabei. */
    private static double[] laufe(MuetzenPhysik p, int ticks, double vor, double rechts, double oben,
                                  double drehrate, double drehBeschl, double tempo) {
        double[] aus = {0, 0, 0, 0};
        for (int i = 0; i < ticks; i++) {
            p.schritt(DT, vor, rechts, oben, drehrate, drehBeschl, tempo);
            aus[0] = Math.max(aus[0], p.vor());
            aus[1] = Math.min(aus[1], p.vor());
            aus[2] = Math.max(aus[2], p.seite());
            aus[3] = Math.min(aus[3], p.seite());
        }
        return aus;
    }

    @Test
    void ohneBewegungBleibtDerBommelInRuhe() {
        MuetzenPhysik p = new MuetzenPhysik();
        laufe(p, 100, 0, 0, 0, 0, 0, 0);
        assertEquals(0, p.vorPose());
        assertEquals(0, p.seitePose());
    }

    @Test
    void anfahrenNachVornLaesstIhnNachHintenSchwingen() {
        MuetzenPhysik p = new MuetzenPhysik();
        double[] aus = laufe(p, 4, 20, 0, 0, 0, 0, 0);
        assertTrue(aus[0] > 0.5, "nach hinten: " + aus[0]);
        assertTrue(p.vorPose() > 0);
    }

    @Test
    void nachRechtsDrehenLaesstIhnNachLinksSchlenkern() {
        MuetzenPhysik p = new MuetzenPhysik();
        laufe(p, 1, 0, 0, 0, 200, 4000, 0);  // Ruck nach rechts
        double[] aus = laufe(p, 6, 0, 0, 0, 200, 0, 0);
        assertTrue(aus[3] < -0.3, "nach links: " + aus[3]);
    }

    @Test
    void imFreienFallSchwebtErNachObenHinten() {
        MuetzenPhysik p = new MuetzenPhysik();
        laufe(p, 8, 0, 0, -32, 0, 0, 0); // Schwerkraft während eines Sprungs
        assertTrue(p.vorPose() > 0);
    }

    @Test
    void beimLaufenWipptErHinUndHer() {
        MuetzenPhysik p = new MuetzenPhysik();
        double[] aus = laufe(p, 80, 0, 0, 0, 0, 0, 4.3);
        assertTrue(aus[0] > 0.15 && aus[1] < -0.15, "wippt: " + aus[0] + " / " + aus[1]);
    }

    @Test
    void kommtNachEinemStossWiederZurRuhe() {
        MuetzenPhysik p = new MuetzenPhysik();
        laufe(p, 3, 60, 60, 0, 0, 0, 0);
        laufe(p, 100, 0, 0, 0, 0, 0, 0);
        assertEquals(0, p.vorPose());
        assertEquals(0, p.seitePose());
    }

    @Test
    void posenBleibenImBereichDesRessourcenpakets() {
        MuetzenPhysik p = new MuetzenPhysik();
        for (int i = 0; i < 200; i++) {
            p.schritt(DT, 500 * Math.sin(i), -500, 500, 2000, 1e6, 50);
            assertTrue(Math.abs(p.vorPose()) <= MuetzenPhysik.POSEN);
            assertTrue(Math.abs(p.seitePose()) <= MuetzenPhysik.POSEN);
        }
    }
}
