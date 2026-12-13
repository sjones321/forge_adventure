package forge.webtable.prompt;

import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.TimeoutException;

/**
 * One blocking IGuiGame prompt waiting for a browser (or test) response.
 */
public final class PendingPrompt {
    private final String id = UUID.randomUUID().toString();
    private final PromptKind kind;
    private final String title;
    private final String message;
    private final Map<String, Object> payload;
    private final CompletableFuture<Object> future = new CompletableFuture<>();
    private final long createdAt = System.currentTimeMillis();

    public PendingPrompt(final PromptKind kind, final String title, final String message,
                         final Map<String, Object> payload) {
        this.kind = kind;
        this.title = title == null ? "" : title;
        this.message = message == null ? "" : message;
        this.payload = payload == null ? Collections.emptyMap() : new LinkedHashMap<>(payload);
    }

    public String getId() {
        return id;
    }

    public PromptKind getKind() {
        return kind;
    }

    public String getTitle() {
        return title;
    }

    public String getMessage() {
        return message;
    }

    public Map<String, Object> getPayload() {
        return payload;
    }

    public long getCreatedAt() {
        return createdAt;
    }

    public Map<String, Object> toClientMap() {
        final Map<String, Object> out = new LinkedHashMap<>();
        out.put("id", id);
        out.put("kind", kind.name());
        out.put("title", title);
        out.put("message", message);
        out.putAll(payload);
        return out;
    }

    public void complete(final Object value) {
        future.complete(value);
    }

    public void completeExceptionally(final Throwable t) {
        future.completeExceptionally(t);
    }

    public boolean isDone() {
        return future.isDone();
    }

    @SuppressWarnings("unchecked")
    public <T> T await(final long timeoutMs) throws InterruptedException, TimeoutException {
        try {
            return (T) future.get(timeoutMs, TimeUnit.MILLISECONDS);
        } catch (final java.util.concurrent.ExecutionException e) {
            final Throwable cause = e.getCause() == null ? e : e.getCause();
            if (cause instanceof RuntimeException re) {
                throw re;
            }
            throw new RuntimeException(cause);
        }
    }

    public static List<Map<String, Object>> choicesAsMaps(final List<?> choices,
                                                          final java.util.function.Function<Object, String> labeler) {
        final List<Map<String, Object>> out = new ArrayList<>();
        if (choices == null) {
            return out;
        }
        for (int i = 0; i < choices.size(); i++) {
            final Object c = choices.get(i);
            final Map<String, Object> m = new LinkedHashMap<>();
            m.put("index", i);
            m.put("label", labeler == null ? String.valueOf(c) : labeler.apply(c));
            if (c instanceof forge.game.card.CardView cv) {
                m.put("cardId", cv.getId());
            } else if (c instanceof forge.game.player.PlayerView pv) {
                m.put("playerId", pv.getId());
            } else if (c instanceof forge.game.GameEntityView gev) {
                m.put("entityId", gev.getId());
            }
            out.add(m);
        }
        return out;
    }
}
