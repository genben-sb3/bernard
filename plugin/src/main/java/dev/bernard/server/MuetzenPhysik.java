package dev.bernard.server;

/**
 * Der Bommel der Zipfelmütze als gedämpftes Pendel mit zwei Achsen.
 *
 * <p>"vor" &gt; 0 heißt: der Bommel schwingt nach hinten oben, &lt; 0 zum Kopf hin und nach unten.
 * "seite" &gt; 0 heißt: zur rechten Seite des Trägers. Beide Winkel sind normiert (1 = stärkste Pose).
 *
 * <p>Angetrieben wird das Pendel von der Trägheit: Beschleunigt der Kopf nach vorn, bleibt der Bommel zurück und
 * schwingt nach hinten; dreht sich der Kopf nach rechts, schlenkert er nach links. Beim Laufen wippt er im Schritt.
 * Ohne Bewegung kommt er zur Ruhe. Weiß nichts von Minecraft, nur von Zahlen.
 */
public final class MuetzenPhysik {

    /** Höchste Pose auf jeder Achse; das Ressourcenpaket hat Posen von -POSEN bis POSEN. */
    public static final int POSEN = 3;

    private static final double EIGENFREQUENZ = 2 * Math.PI * 1.1; // rad/s, wie ein kurzes Pendel
    private static final double DAEMPFUNG = 2.4;                    // 1/s
    private static final double WIRKUNG_BESCHLEUNIGUNG = 0.06;      // pro Block/s²
    private static final double WIRKUNG_DREHUNG = 0.0011;           // pro Grad/s²
    private static final double WIRKUNG_DREHRATE = 0.0016;          // Auslenkung pro Grad/s beim gleichmäßigen Drehen
    private static final double SCHRITTLAENGE = 1.6;                // Blöcke pro Wipp-Schwingung
    private static final double WIPPEN = 0.35;                      // Antrieb pro Block/s Laufgeschwindigkeit
    private static final double GRENZE = 1.3;

    private double vor, vorGeschw, seite, seiteGeschw;
    private double schrittPhase;

    /**
     * Ein Zeitschritt.
     *
     * @param dt               Sekunden seit dem letzten Schritt
     * @param beschlVor        Beschleunigung des Kopfes nach vorn (Blöcke/s²)
     * @param beschlRechts     Beschleunigung zur rechten Seite
     * @param beschlOben       Beschleunigung nach oben
     * @param drehrate         Drehgeschwindigkeit nach rechts (Grad/s)
     * @param drehBeschl       Änderung der Drehgeschwindigkeit (Grad/s²)
     * @param laufTempo        waagerechte Geschwindigkeit (Blöcke/s), fürs Wippen
     */
    public void schritt(double dt, double beschlVor, double beschlRechts, double beschlOben,
                        double drehrate, double drehBeschl, double laufTempo) {
        schrittPhase += laufTempo * dt * 2 * Math.PI / SCHRITTLAENGE;
        double wippen = WIPPEN * Math.min(laufTempo, 8) * Math.sin(schrittPhase);

        double antriebVor = WIRKUNG_BESCHLEUNIGUNG * (beschlVor - beschlOben) + wippen;
        double antriebSeite = -WIRKUNG_BESCHLEUNIGUNG * beschlRechts - WIRKUNG_DREHUNG * drehBeschl;
        double zielSeite = -WIRKUNG_DREHRATE * drehrate; // beim Drehen schleift der Bommel hinterher

        double w2 = EIGENFREQUENZ * EIGENFREQUENZ;
        vorGeschw += (-w2 * vor - DAEMPFUNG * vorGeschw + antriebVor * w2) * dt;
        seiteGeschw += (-w2 * (seite - zielSeite) - DAEMPFUNG * seiteGeschw + antriebSeite * w2) * dt;
        vor = begrenze(vor + vorGeschw * dt);
        seite = begrenze(seite + seiteGeschw * dt);
        if (Math.abs(vor) == GRENZE) vorGeschw *= -0.3;   // weich abprallen statt kleben
        if (Math.abs(seite) == GRENZE) seiteGeschw *= -0.3;
    }

    /** Nach einem Teleport oder Respawn: Bommel ruhig. */
    public void beruhige() {
        vor = vorGeschw = seite = seiteGeschw = 0;
    }

    public int vorPose() {
        return pose(vor);
    }

    public int seitePose() {
        return pose(seite);
    }

    double vor() {
        return vor;
    }

    double seite() {
        return seite;
    }

    static int pose(double winkel) {
        return (int) Math.max(-POSEN, Math.min(POSEN, Math.round(winkel * POSEN)));
    }

    private static double begrenze(double w) {
        return Math.max(-GRENZE, Math.min(GRENZE, w));
    }
}
