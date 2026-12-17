package dev.bernard.server;

import java.util.random.RandomGenerator;
import java.util.regex.Pattern;

/**
 * Ein lebendiges Gesicht: blinzelt, schaut mal zur Seite und bewegt den Mund, solange sein Träger redet.
 * Ein Schritt ist ein Server-Tick (1/20 s). Die Zahlen passen zu den Augen- und Mund-Varianten im Ressourcenpaket.
 */
public final class Gesicht {

    public static final int AUGEN_OFFEN = 1, AUGEN_ZU = 2, AUGEN_LACHEND = 3, AUGEN_RECHTS = 4, AUGEN_LINKS = 5, AUGEN_GROSS = 6;
    public static final int MUND_LAECHELN = 1, MUND_HALB = 2, MUND_WEIT = 3, MUND_O = 4;

    private static final int TICKS_PRO_ZEICHEN = 1;   // gut 20 Zeichen pro Sekunde, wie schnelles Reden
    private static final int REDEN_MIN = 12, REDEN_MAX = 160;

    private final RandomGenerator zufall;
    private int tick;
    private int naechstesBlinzeln, blinzelnBis = -1;
    private int naechsterBlick, blickBis = -1, blick;
    private int redenBis = -1, naechsterMund, mund = MUND_LAECHELN;
    private int lachenBis = -1, staunenBis = -1;

    public Gesicht(RandomGenerator zufall) {
        this.zufall = zufall;
        naechstesBlinzeln = zwischen(20, 80);
        naechsterBlick = zwischen(100, 260);
    }

    public enum Stimmung { FROEHLICH, ERSTAUNT, NORMAL }

    private static final Pattern FROEHLICH = Pattern.compile(
        "\\^\\^|:\\)|:D|\\bxd\\b|\\b(ha){2,}|\\b(he){2,}|\\b(hi){2,}|juhu|yay|yippie|hurra|lol|[😄😊😁🥰😆]",
        Pattern.CASE_INSENSITIVE | Pattern.UNICODE_CASE);
    private static final Pattern ERSTAUNT = Pattern.compile(
        "\\b(wow|whoa|woah|oha|krass|uff|huch|hoppla|oh nein|oh no|omg)\\b|!\\?|\\?!|[😮😲😱]",
        Pattern.CASE_INSENSITIVE | Pattern.UNICODE_CASE);

    /** Woran man am Text erkennt, wie er gerade drauf ist. */
    public static Stimmung stimmung(String text) {
        if (FROEHLICH.matcher(text).find()) return Stimmung.FROEHLICH;
        if (ERSTAUNT.matcher(text).find()) return Stimmung.ERSTAUNT;
        return Stimmung.NORMAL;
    }

    /** Der Träger hat etwas gesagt: Mund bewegt sich so lange, und die Augen zeigen die Stimmung des Satzes. */
    public void rede(String text) {
        int dauer = Math.max(REDEN_MIN, Math.min(REDEN_MAX, text.length() * TICKS_PRO_ZEICHEN));
        redenBis = Math.max(redenBis, tick + dauer);
        switch (stimmung(text)) {
            case FROEHLICH -> lachenBis = Math.max(lachenBis, tick + dauer + 20);
            case ERSTAUNT -> staunenBis = Math.max(staunenBis, tick + 25);
            case NORMAL -> {
                if (zufall.nextInt(10) < 2) lachenBis = Math.max(lachenBis, tick + dauer); // manchmal lächelt er einfach mit
            }
        }
        naechsterMund = tick;
    }

    /** Etwas Schönes ist passiert (z. B. Geschenk bekommen): kurz lachende Augen. */
    public void freue() {
        lachenBis = Math.max(lachenBis, tick + 40);
    }

    /** Etwas Überraschendes (z. B. Schaden): kurz große Augen. */
    public void staune() {
        staunenBis = Math.max(staunenBis, tick + 20);
    }

    public void schritt() {
        tick++;
        if (tick >= naechstesBlinzeln) {
            blinzelnBis = tick + 3;
            naechstesBlinzeln = tick + zwischen(50, 140);
            if (zufall.nextInt(6) == 0) naechstesBlinzeln = tick + 8; // ab und zu doppelt blinzeln
        }
        if (tick >= naechsterBlick) {
            blick = zufall.nextBoolean() ? AUGEN_RECHTS : AUGEN_LINKS;
            blickBis = tick + zwischen(15, 35);
            naechsterBlick = tick + zwischen(120, 300);
        }
        if (redetGerade()) {
            if (tick >= naechsterMund) {
                int vorher = mund;
                do mund = 1 + zufall.nextInt(4); while (mund == vorher);
                naechsterMund = tick + zwischen(2, 4);
            }
        } else {
            mund = MUND_LAECHELN;
        }
    }

    public boolean redetGerade() {
        return tick < redenBis;
    }

    public int augen() {
        if (tick < blinzelnBis) return AUGEN_ZU;
        if (tick < staunenBis) return AUGEN_GROSS;
        if (tick < lachenBis) return AUGEN_LACHEND;
        if (tick < blickBis) return blick;
        return AUGEN_OFFEN;
    }

    public int mund() {
        return mund;
    }

    private int zwischen(int von, int bis) {
        return von + zufall.nextInt(bis - von + 1);
    }
}
