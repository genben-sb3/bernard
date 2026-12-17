package dev.bernard.server;

import static org.junit.jupiter.api.Assertions.*;

import java.util.OptionalInt;
import org.junit.jupiter.api.Test;

class TeleportzielTest {

    @Test
    void liestKoordinatenAusDemTextfeld() {
        assertEquals(OptionalInt.of(100), Teleportziel.zahl("100"));
        assertEquals(OptionalInt.of(-250), Teleportziel.zahl(" -250 "));
        assertEquals(OptionalInt.of(-13), Teleportziel.zahl("-12,5"), "Komma und abrunden wie Minecraft");
        assertEquals(OptionalInt.of(64), Teleportziel.zahl("~64"));
        assertTrue(Teleportziel.zahl("").isEmpty());
        assertTrue(Teleportziel.zahl("abc").isEmpty());
        assertTrue(Teleportziel.zahl("99999999999").isEmpty(), "außerhalb der Welt");
    }

    @Test
    void leerIstErlaubtFalschNicht() {
        assertFalse(Teleportziel.ungueltig(""));
        assertFalse(Teleportziel.ungueltig("   "));
        assertTrue(Teleportziel.ungueltig("hoch"));
        assertFalse(Teleportziel.ungueltig("70"));
    }

    @Test
    void weichtEtwaTausendBloeckeAus() {
        for (double w : new double[] {0, 0.13, 0.5, 0.77}) {
            int[] neu = Teleportziel.ausweichen(500, -300, w, 1000);
            double abstand = Math.hypot(neu[0] - 500, neu[1] + 300);
            assertEquals(1000, abstand, 1.5);
        }
        int[] amRand = Teleportziel.ausweichen(29_999_000, 0, 0, 1000);
        assertEquals(29_999_000, amRand[0], "bleibt in der Welt");
    }

    @Test
    void dauerLesbar() {
        assertEquals("45 s", Teleportziel.dauer(45));
        assertEquals("7:00 min", Teleportziel.dauer(420));
        assertEquals("6:05 min", Teleportziel.dauer(365));
    }

    @Test
    void abklingzeitInGanzenSekundenAufgerundet() {
        assertEquals(30, Teleportziel.nochWarten(1000, 1000, 30_000));
        assertEquals(1, Teleportziel.nochWarten(0, 29_500, 30_000));
        assertEquals(0, Teleportziel.nochWarten(0, 30_000, 30_000));
        assertEquals(0, Teleportziel.nochWarten(0, 1_000_000, 30_000));
    }
}
