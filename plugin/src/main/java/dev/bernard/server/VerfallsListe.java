package dev.bernard.server;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.Iterator;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.TreeSet;

/**
 * Merkt sich Füllblöcke (Cobblestone, Erde …), die außerhalb von Grundstücken gesetzt wurden, und sagt, welche
 * fällig sind. Nach Chunks geordnet, damit der Server nur geladene Chunks anfassen muss. Weiß nichts von Minecraft.
 */
final class VerfallsListe {

    record Eintrag(String welt, int x, int y, int z, String material, long gesetztMs) {
        String chunk() {
            return chunkSchluessel(welt, x >> 4, z >> 4);
        }

        String ort() {
            return x + "," + y + "," + z;
        }
    }

    private final Map<String, Map<String, Eintrag>> nachChunk = new HashMap<>();

    static String chunkSchluessel(String welt, int cx, int cz) {
        return welt + ":" + cx + ":" + cz;
    }

    void merke(Eintrag e) {
        nachChunk.computeIfAbsent(e.chunk(), k -> new HashMap<>()).put(e.ort(), e);
    }

    void vergiss(String welt, int x, int y, int z) {
        String chunk = chunkSchluessel(welt, x >> 4, z >> 4);
        Map<String, Eintrag> eintraege = nachChunk.get(chunk);
        if (eintraege == null) return;
        eintraege.remove(x + "," + y + "," + z);
        if (eintraege.isEmpty()) nachChunk.remove(chunk);
    }

    boolean enthaelt(String welt, int x, int y, int z) {
        Map<String, Eintrag> eintraege = nachChunk.get(chunkSchluessel(welt, x >> 4, z >> 4));
        return eintraege != null && eintraege.containsKey(x + "," + y + "," + z);
    }

    /** Nimmt die fälligen Einträge eines Chunks heraus. */
    List<Eintrag> nimmFaellige(String chunk, long jetzt, long dauerMs) {
        Map<String, Eintrag> eintraege = nachChunk.get(chunk);
        List<Eintrag> faellig = new ArrayList<>();
        if (eintraege == null) return faellig;
        for (Iterator<Eintrag> it = eintraege.values().iterator(); it.hasNext(); ) {
            Eintrag e = it.next();
            if (jetzt - e.gesetztMs() >= dauerMs) {
                faellig.add(e);
                it.remove();
            }
        }
        if (eintraege.isEmpty()) nachChunk.remove(chunk);
        return faellig;
    }

    /** Chunks, in denen mindestens ein Eintrag fällig ist. */
    Set<String> chunksMitFaelligen(long jetzt, long dauerMs) {
        Set<String> chunks = new TreeSet<>();
        nachChunk.forEach((chunk, eintraege) -> {
            if (eintraege.values().stream().anyMatch(e -> jetzt - e.gesetztMs() >= dauerMs)) chunks.add(chunk);
        });
        return chunks;
    }

    int groesse() {
        return nachChunk.values().stream().mapToInt(Map::size).sum();
    }

    /** Eine Zeile pro Eintrag: welt x y z material zeit. */
    String alsText() {
        StringBuilder text = new StringBuilder();
        for (Map<String, Eintrag> eintraege : nachChunk.values()) {
            for (Eintrag e : eintraege.values()) {
                text.append(e.welt()).append(' ').append(e.x()).append(' ').append(e.y()).append(' ').append(e.z())
                    .append(' ').append(e.material()).append(' ').append(e.gesetztMs()).append('\n');
            }
        }
        return text.toString();
    }

    static VerfallsListe ausText(String text) {
        VerfallsListe liste = new VerfallsListe();
        for (String zeile : text.split("\n")) {
            String[] t = zeile.trim().split(" ");
            if (t.length != 6) continue;
            try {
                liste.merke(new Eintrag(t[0], Integer.parseInt(t[1]), Integer.parseInt(t[2]), Integer.parseInt(t[3]), t[4], Long.parseLong(t[5])));
            } catch (NumberFormatException ignoriert) {
                // kaputte Zeile überspringen
            }
        }
        return liste;
    }
}
