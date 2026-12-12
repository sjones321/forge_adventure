package forge.webtable;

import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.WebSocket;
import java.util.concurrent.BlockingQueue;
import java.util.concurrent.CompletionStage;
import java.util.concurrent.LinkedBlockingQueue;
import java.util.concurrent.TimeUnit;

import org.testng.Assert;
import org.testng.annotations.Test;

import forge.webtable.net.WebTableWsServer;

/** Real WebSocket handshake + hello/state/prompt delivery over the Netty endpoint. */
public class WebTableWsHandshakeTest {

    @Test(timeOut = 30_000)
    public void clientConnectsAndReceivesHelloStateAndPendingPrompt() throws Exception {
        WebTableBootstrap.ensureInitialized();
        final WebTableSession session = new WebTableSession();
        final WebTableSession.Seat seat = session.createHumanSeat("T");
        final WebTableGuiGame gui = new WebTableGuiGame(WebTableBootstrap.getGuiBase());
        gui.setAutoRespond(false);
        gui.setSeatToken(seat.token);
        seat.gui = gui;
        gui.addStateListener(seat::broadcast);
        gui.getPromptBridge().setListener(p -> { });

        final java.util.concurrent.CompletableFuture<Boolean> answer = java.util.concurrent.CompletableFuture.supplyAsync(
                () -> gui.showConfirmDialog("Who goes first?", "Coin flip", "Play", "Draw", true));
        PromptBridgeTest.Await.waitUntil(() -> gui.getPromptBridge().getPending() != null, 3_000);

        final int port;
        try (java.net.ServerSocket s = new java.net.ServerSocket(0)) {
            port = s.getLocalPort();
        }
        final WebTableWsServer ws = new WebTableWsServer(port, session);
        ws.start();
        try {
            final BlockingQueue<String> q = new LinkedBlockingQueue<>();
            final WebSocket client = HttpClient.newHttpClient().newWebSocketBuilder()
                    .buildAsync(URI.create("ws://localhost:" + port + "/ws?seat=" + seat.token), new WebSocket.Listener() {
                        private final StringBuilder sb = new StringBuilder();

                        @Override
                        public void onOpen(final WebSocket w) {
                            w.request(1);
                        }

                        @Override
                        public CompletionStage<?> onText(final WebSocket w, final CharSequence d, final boolean last) {
                            sb.append(d);
                            if (last) {
                                q.add(sb.toString());
                                sb.setLength(0);
                            }
                            w.request(1);
                            return null;
                        }
                    }).get(10, TimeUnit.SECONDS);
            boolean hello = false, prompt = false, state = false;
            final long end = System.currentTimeMillis() + 8_000;
            while (System.currentTimeMillis() < end && !(hello && prompt && state)) {
                final String m = q.poll(500, TimeUnit.MILLISECONDS);
                if (m == null) {
                    continue;
                }
                hello |= m.contains("\"type\":\"hello\"");
                prompt |= m.contains("\"type\":\"prompt\"") && m.contains("Coin flip");
                state |= m.contains("\"type\":\"state\"") && m.contains("\"ready\":false") && m.contains("pendingPrompt");
            }
            Assert.assertTrue(hello, "hello");
            Assert.assertTrue(prompt, "pending prompt over WS with gameView null");
            Assert.assertTrue(state, "not-ready state with pendingPrompt");
            client.abort();
        } finally {
            ws.stop();
            gui.getPromptBridge().respond(gui.getPromptBridge().getPending().getId(), Boolean.TRUE);
            answer.get(3, TimeUnit.SECONDS);
        }
    }
}
