package forge.webtable;

import java.util.List;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicReference;

import org.testng.Assert;
import org.testng.annotations.Test;

import com.google.gson.JsonObject;

import forge.webtable.prompt.PendingPrompt;
import forge.webtable.prompt.PromptBridge;
import forge.webtable.prompt.PromptKind;

public class PromptBridgeTest {

    @Test
    public void confirmDialogAnswersFromClientWithoutHang() throws Exception {
        final PromptBridge bridge = new PromptBridge();
        bridge.setTimeoutMs(5_000);
        final AtomicReference<PendingPrompt> seen = new AtomicReference<>();
        bridge.setListener(seen::set);

        final CompletableFuture<Boolean> future = CompletableFuture.supplyAsync(
                () -> bridge.askConfirm("Keep hand?", "Mulligan", true));

        Await.waitUntil(() -> seen.get() != null, 2_000);
        final PendingPrompt prompt = seen.get();
        Assert.assertEquals(prompt.getKind(), PromptKind.CONFIRM);
        Assert.assertTrue(bridge.respond(prompt.getId(), Boolean.FALSE));
        Assert.assertFalse(future.get(3, TimeUnit.SECONDS));
    }

    @Test
    public void choiceListPicksByIndices() throws Exception {
        final PromptBridge bridge = new PromptBridge();
        bridge.setTimeoutMs(5_000);
        final AtomicReference<PendingPrompt> seen = new AtomicReference<>();
        bridge.setListener(seen::set);

        final CompletableFuture<List<String>> future = CompletableFuture.supplyAsync(
                () -> bridge.askChoices("Pick cards", 1, 2, List.of("A", "B", "C"), String::valueOf));

        Await.waitUntil(() -> seen.get() != null, 2_000);
        final JsonObject body = new JsonObject();
        body.addProperty("promptId", seen.get().getId());
        final com.google.gson.JsonArray indices = new com.google.gson.JsonArray();
        indices.add(0);
        indices.add(2);
        body.add("indices", indices);
        Assert.assertTrue(bridge.respondJson(body));
        Assert.assertEquals(future.get(3, TimeUnit.SECONDS), List.of("A", "C"));
    }

    @Test
    public void autoRespondDoesNotBlock() {
        final PromptBridge bridge = new PromptBridge();
        bridge.setAutoRespond(true);
        Assert.assertTrue(bridge.askConfirm("Yes?", "T", true));
        Assert.assertEquals(bridge.askChoices("x", 1, 1, List.of("only"), String::valueOf), List.of("only"));
    }

    /** Tiny wait helper — no FModel. */
    static final class Await {
        static void waitUntil(final java.util.concurrent.Callable<Boolean> cond, final long timeoutMs) throws Exception {
            final long end = System.currentTimeMillis() + timeoutMs;
            while (System.currentTimeMillis() < end) {
                if (Boolean.TRUE.equals(cond.call())) {
                    return;
                }
                Thread.sleep(20);
            }
            throw new AssertionError("Condition not met within " + timeoutMs + "ms");
        }
    }
}
