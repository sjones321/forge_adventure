package forge.webtable.net;

import java.io.File;
import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.net.InetSocketAddress;
import java.net.URLDecoder;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.Executors;

import com.google.gson.Gson;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import com.sun.net.httpserver.Headers;
import com.sun.net.httpserver.HttpExchange;
import com.sun.net.httpserver.HttpServer;

import forge.ImageKeys;
import forge.gui.GuiBase;
import forge.localinstance.properties.ForgeConstants;
import forge.webtable.WebTableSession;

/**
 * Lightweight JDK {@link HttpServer} for static UI, lobby REST, and card art.
 * WebSocket traffic is handled separately by {@link WebTableWsServer}.
 */
public final class WebTableHttpServer {
    private final int port;
    private final WebTableSession session;
    private final Gson gson = new Gson();
    private HttpServer server;

    public WebTableHttpServer(final int port, final WebTableSession session) {
        this.port = port;
        this.session = session;
    }

    public void start() throws IOException {
        server = HttpServer.create(new InetSocketAddress(port), 0);
        server.createContext("/", this::handleRoot);
        server.createContext("/api/decks", this::handleDecks);
        server.createContext("/api/start", this::handleStart);
        server.createContext("/api/status", this::handleStatus);
        server.createContext("/api/card-image", this::handleCardImage);
        server.setExecutor(Executors.newCachedThreadPool(r -> {
            final Thread t = new Thread(r, "WebTable-HTTP");
            t.setDaemon(true);
            return t;
        }));
        server.start();
    }

    public void stop() {
        if (server != null) {
            server.stop(0);
        }
    }

    private void handleRoot(final HttpExchange ex) throws IOException {
        if (!"GET".equalsIgnoreCase(ex.getRequestMethod())) {
            send(ex, 405, "text/plain", "Method not allowed");
            return;
        }
        String path = ex.getRequestURI().getPath();
        if (path == null || path.equals("/") || path.isBlank()) {
            path = "/index.html";
        }
        path = path.replace("..", "");
        final String resource = "/webtable" + path;
        try (InputStream in = WebTableHttpServer.class.getResourceAsStream(resource)) {
            if (in == null) {
                send(ex, 404, "text/plain", "Not found: " + path);
                return;
            }
            final byte[] body = in.readAllBytes();
            sendBytes(ex, 200, contentType(path), body);
        }
    }

    private void handleDecks(final HttpExchange ex) throws IOException {
        if (!"GET".equalsIgnoreCase(ex.getRequestMethod())) {
            send(ex, 405, "text/plain", "Method not allowed");
            return;
        }
        final List<Map<String, Object>> decks = session.listCommanderDecks();
        sendJson(ex, 200, Map.of("decks", decks, "dir", ForgeConstants.DECK_COMMANDER_DIR));
    }

    private void handleStart(final HttpExchange ex) throws IOException {
        if (!"POST".equalsIgnoreCase(ex.getRequestMethod())) {
            send(ex, 405, "text/plain", "Method not allowed");
            return;
        }
        final String body = new String(ex.getRequestBody().readAllBytes(), StandardCharsets.UTF_8);
        final JsonObject json = JsonParser.parseString(body).getAsJsonObject();
        final String humanFile = json.get("humanDeck").getAsString();
        final String aiFile = json.get("aiDeck").getAsString();
        final File human = resolveDeck(humanFile);
        final File ai = resolveDeck(aiFile);
        try {
            if (session.getHumanSeat() == null) {
                session.createHumanSeat("You");
            }
            final Map<String, Object> result = session.startCommanderMatch(human, ai);
            sendJson(ex, 200, result);
        } catch (final Exception e) {
            e.printStackTrace();
            sendJson(ex, 500, Map.of("ok", false, "error", e.getMessage() == null ? e.toString() : e.getMessage()));
        }
    }

    private void handleStatus(final HttpExchange ex) throws IOException {
        final Map<String, Object> status = new LinkedHashMap<>();
        status.put("matchStarted", session.isMatchStarted());
        status.put("seatToken", session.getHumanSeat() == null ? null : session.getHumanSeat().token);
        status.put("assetsDir", GuiBase.getInterface() == null ? null : GuiBase.getInterface().getAssetsDir());
        status.put("userDir", ForgeConstants.USER_DIR);
        status.put("commanderDeckDir", ForgeConstants.DECK_COMMANDER_DIR);
        status.put("wsPort", Integer.getInteger("forge.webtable.wsPortReported", 8766));
        sendJson(ex, 200, status);
    }

    private void handleCardImage(final HttpExchange ex) throws IOException {
        if (!"GET".equalsIgnoreCase(ex.getRequestMethod())) {
            send(ex, 405, "text/plain", "Method not allowed");
            return;
        }
        final Map<String, String> q = query(ex.getRequestURI().getRawQuery());
        final String imageKey = q.get("key");
        final String name = q.get("name");
        File local = null;
        if (imageKey != null && !imageKey.isBlank()) {
            local = ImageKeys.getImageFile(imageKey);
        }
        if (local != null && local.isFile()) {
            final byte[] bytes = Files.readAllBytes(local.toPath());
            final String ct = local.getName().toLowerCase().endsWith(".png") ? "image/png" : "image/jpeg";
            final Headers h = ex.getResponseHeaders();
            h.set("Cache-Control", "public, max-age=86400");
            sendBytes(ex, 200, ct, bytes);
            return;
        }
        // Redirect to Scryfall so every card shows art out of the box.
        if (name != null && !name.isBlank()) {
            final String url = "https://api.scryfall.com/cards/named?exact="
                    + java.net.URLEncoder.encode(name, StandardCharsets.UTF_8)
                    + "&format=image&version=normal";
            final Headers h = ex.getResponseHeaders();
            h.set("Location", url);
            ex.sendResponseHeaders(302, -1);
            ex.close();
            return;
        }
        send(ex, 404, "text/plain", "No image");
    }

    private File resolveDeck(final String fileOrName) {
        File f = new File(fileOrName);
        if (f.isFile()) {
            return f;
        }
        f = new File(ForgeConstants.DECK_COMMANDER_DIR, fileOrName);
        if (f.isFile()) {
            return f;
        }
        if (!fileOrName.endsWith(".dck")) {
            f = new File(ForgeConstants.DECK_COMMANDER_DIR, fileOrName + ".dck");
            if (f.isFile()) {
                return f;
            }
        }
        throw new IllegalArgumentException("Deck not found: " + fileOrName);
    }

    private static Map<String, String> query(final String raw) {
        final Map<String, String> out = new HashMap<>();
        if (raw == null || raw.isBlank()) {
            return out;
        }
        for (final String part : raw.split("&")) {
            final int eq = part.indexOf('=');
            if (eq < 0) {
                out.put(URLDecoder.decode(part, StandardCharsets.UTF_8), "");
            } else {
                out.put(URLDecoder.decode(part.substring(0, eq), StandardCharsets.UTF_8),
                        URLDecoder.decode(part.substring(eq + 1), StandardCharsets.UTF_8));
            }
        }
        return out;
    }

    private void sendJson(final HttpExchange ex, final int code, final Object obj) throws IOException {
        send(ex, code, "application/json; charset=utf-8", gson.toJson(obj));
    }

    private void send(final HttpExchange ex, final int code, final String ct, final String body) throws IOException {
        sendBytes(ex, code, ct, body.getBytes(StandardCharsets.UTF_8));
    }

    private void sendBytes(final HttpExchange ex, final int code, final String ct, final byte[] body) throws IOException {
        final Headers h = ex.getResponseHeaders();
        h.set("Content-Type", ct);
        h.set("Access-Control-Allow-Origin", "*");
        ex.sendResponseHeaders(code, body.length);
        try (OutputStream os = ex.getResponseBody()) {
            os.write(body);
        }
    }

    private static String contentType(final String path) {
        if (path.endsWith(".html")) {
            return "text/html; charset=utf-8";
        }
        if (path.endsWith(".css")) {
            return "text/css; charset=utf-8";
        }
        if (path.endsWith(".js")) {
            return "application/javascript; charset=utf-8";
        }
        if (path.endsWith(".svg")) {
            return "image/svg+xml";
        }
        if (path.endsWith(".png")) {
            return "image/png";
        }
        return "application/octet-stream";
    }
}
