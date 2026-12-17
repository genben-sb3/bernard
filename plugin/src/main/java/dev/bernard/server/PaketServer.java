package dev.bernard.server;

import com.sun.net.httpserver.HttpServer;
import java.io.IOException;
import java.io.OutputStream;
import java.net.InetSocketAddress;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.util.HexFormat;
import java.util.logging.Logger;

/** Ein winziger Webserver, der das Ressourcenpaket ausliefert. So braucht es keinen Upload irgendwohin. */
final class PaketServer {

    static final String PFAD = "/bernard.zip";

    private final byte[] paket;
    private final byte[] sha1;
    private final int port;
    private final Logger log;
    private HttpServer server;

    PaketServer(byte[] paket, int port, Logger log) {
        this.paket = paket;
        this.port = port;
        this.log = log;
        try {
            this.sha1 = MessageDigest.getInstance("SHA-1").digest(paket);
        } catch (NoSuchAlgorithmException e) {
            throw new IllegalStateException(e);
        }
    }

    void starte() throws IOException {
        server = HttpServer.create(new InetSocketAddress(port), 0);
        server.createContext("/", anfrage -> {
            try (anfrage) {
                if (!anfrage.getRequestURI().getPath().equals(PFAD)) {
                    anfrage.sendResponseHeaders(404, -1);
                    return;
                }
                anfrage.getResponseHeaders().set("Content-Type", "application/zip");
                anfrage.sendResponseHeaders(200, paket.length);
                try (OutputStream aus = anfrage.getResponseBody()) {
                    aus.write(paket);
                }
            }
        });
        server.start();
        log.info("Ressourcenpaket (" + paket.length / 1024 + " KB, SHA-1 " + sha1Hex() + ") auf Port " + port);
    }

    void stoppe() {
        if (server != null) server.stop(0);
    }

    byte[] sha1() {
        return sha1.clone();
    }

    String sha1Hex() {
        return HexFormat.of().formatHex(sha1);
    }

    /** Adresse fürs Paket; ?v= ändert sich mit dem Inhalt, damit Clients kein altes Paket aus dem Zwischenspeicher nehmen. */
    String adresse(String host) {
        return "http://" + host + ":" + port + PFAD + "?v=" + sha1Hex().substring(0, 12);
    }
}
