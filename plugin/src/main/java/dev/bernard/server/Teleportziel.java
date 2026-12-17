package dev.bernard.server;

import java.util.OptionalInt;

/**
 * Rechnet das Ziel eines Elytra-Teleports aus den Eingaben aus. Weiß nichts von Minecraft, damit man es testen kann.
 */
final class Teleportziel {

    static final int GRENZE = 29_999_000;

    private Teleportziel() {
    }

    /** Eine Koordinate aus dem Textfeld: leer = keine Angabe, sonst ganze Zahl (Kommazahlen werden abgerundet). */
    static OptionalInt zahl(String text) {
        if (text == null || text.isBlank()) return OptionalInt.empty();
        String t = text.trim().replace(',', '.').replace("~", "");
        try {
            double d = Double.parseDouble(t);
            if (Double.isNaN(d) || Math.abs(d) > GRENZE) return OptionalInt.empty();
            return OptionalInt.of((int) Math.floor(d));
        } catch (NumberFormatException e) {
            return OptionalInt.empty();
        }
    }

    /** Ob der Text eine Angabe ist, die aber nicht stimmt (z. B. "abc"), im Unterschied zu leer. */
    static boolean ungueltig(String text) {
        return text != null && !text.isBlank() && zahl(text).isEmpty();
    }

    /** Ausweichziel, wenn am Ziel schon jemand ist: etwa `abstand` Blöcke weiter in zufälliger Richtung (winkel 0..1). */
    static int[] ausweichen(int x, int z, double winkel, int abstand) {
        double a = winkel * 2 * Math.PI;
        int nx = (int) Math.round(x + Math.cos(a) * abstand);
        int nz = (int) Math.round(z + Math.sin(a) * abstand);
        return new int[] {Math.max(-GRENZE, Math.min(GRENZE, nx)), Math.max(-GRENZE, Math.min(GRENZE, nz))};
    }

    /** Sekunden lesbar: "45 s" oder "6:12 min". */
    static String dauer(long sekunden) {
        return sekunden < 60 ? sekunden + " s" : String.format("%d:%02d min", sekunden / 60, sekunden % 60);
    }

    /** Wie lange man noch warten muss (in ganzen Sekunden, aufgerundet), 0 = darf. */
    static long nochWarten(long zuletztMs, long jetztMs, long sperreMs) {
        long rest = zuletztMs + sperreMs - jetztMs;
        return rest <= 0 ? 0 : (rest + 999) / 1000;
    }
}
