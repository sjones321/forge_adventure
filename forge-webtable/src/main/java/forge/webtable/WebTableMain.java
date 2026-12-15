package forge.webtable;

import forge.webtable.net.WebTableHttpServer;
import forge.webtable.net.WebTableWsServer;

/**
 * CLI entry: headless 1v1 Commander browser tabletop.
 *
 * <pre>
 *   java -jar forge-webtable.jar [--port 8765] [--ws-port 8766]
 *   FORGE_WEBTABLE_PORT=8765 java ... forge.webtable.WebTableMain
 * </pre>
 */
public final class WebTableMain {
    public static final int DEFAULT_HTTP_PORT = 8765;
    public static final int DEFAULT_WS_PORT = 8766;

    private WebTableMain() {
    }

    public static void main(final String[] args) throws Exception {
        int httpPort = envOrDefault("FORGE_WEBTABLE_PORT", DEFAULT_HTTP_PORT);
        int wsPort = envOrDefault("FORGE_WEBTABLE_WS_PORT", DEFAULT_WS_PORT);
        for (int i = 0; i < args.length; i++) {
            switch (args[i]) {
                case "--port", "-p" -> httpPort = Integer.parseInt(args[++i]);
                case "--ws-port" -> wsPort = Integer.parseInt(args[++i]);
                case "--help", "-h" -> {
                    printHelp();
                    return;
                }
                default -> System.err.println("Unknown arg: " + args[i]);
            }
        }

        System.out.println("Forge Web Tabletop — bootstrapping rules engine…");
        WebTableBootstrap.ensureInitialized();
        final int copied = WebTableBootstrap.ensureSampleCommanderDecks();
        if (copied > 0) {
            System.out.println("Copied " + copied + " sample Commander decks into USER_DIR/decks/commander/");
        }

        final WebTableSession session = new WebTableSession();
        session.createHumanSeat("You");

        System.setProperty("forge.webtable.wsPortReported", String.valueOf(wsPort));
        final WebTableHttpServer http = new WebTableHttpServer(httpPort, session);
        http.start();
        final WebTableWsServer ws = new WebTableWsServer(wsPort, session);
        ws.start();

        System.out.println();
        System.out.println("==============================================");
        System.out.println("  Open in Chrome:  http://localhost:" + httpPort);
        System.out.println("  WebSocket:       ws://localhost:" + wsPort + "/ws");
        System.out.println("==============================================");
        System.out.println("Pick human + AI Commander decks, Start Match, play.");
        System.out.println("Ctrl+C to stop.");

        Runtime.getRuntime().addShutdownHook(new Thread(() -> {
            ws.stop();
            http.stop();
        }));

        Thread.currentThread().join();
    }

    private static int envOrDefault(final String key, final int fallback) {
        final String v = System.getenv(key);
        if (v == null || v.isBlank()) {
            return fallback;
        }
        return Integer.parseInt(v.trim());
    }

    private static void printHelp() {
        System.out.println("Forge Web Tabletop");
        System.out.println("  --port N       HTTP UI port (default " + DEFAULT_HTTP_PORT + ")");
        System.out.println("  --ws-port N    WebSocket port (default " + DEFAULT_WS_PORT + ")");
        System.out.println("Env: FORGE_WEBTABLE_PORT, FORGE_WEBTABLE_WS_PORT, forge.webtable.assetsDir");
    }
}
