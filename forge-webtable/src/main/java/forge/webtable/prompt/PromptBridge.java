package forge.webtable.prompt;

import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.TimeoutException;
import java.util.concurrent.atomic.AtomicReference;
import java.util.function.Consumer;
import java.util.function.Function;

import com.google.gson.Gson;
import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;

/**
 * Routes blocking IGuiGame prompts to a seat listener (WebSocket) and completes
 * them when the browser answers. Seat-scoped so a second human seat can share
 * the same pattern later.
 */
public final class PromptBridge {
    public static final long DEFAULT_TIMEOUT_MS = 30 * 60 * 1000L;

    private final AtomicReference<PendingPrompt> pending = new AtomicReference<>();
    private final AtomicReference<Consumer<PendingPrompt>> listener = new AtomicReference<>();
    private volatile boolean autoRespond;
    private volatile long timeoutMs = DEFAULT_TIMEOUT_MS;
    private final Gson gson = new Gson();

    public void setListener(final Consumer<PendingPrompt> listener) {
        this.listener.set(listener);
        final PendingPrompt current = pending.get();
        if (current != null && listener != null && !current.isDone()) {
            listener.accept(current);
        }
    }

    public void setAutoRespond(final boolean autoRespond) {
        this.autoRespond = autoRespond;
    }

    public boolean isAutoRespond() {
        return autoRespond;
    }

    public void setTimeoutMs(final long timeoutMs) {
        this.timeoutMs = timeoutMs;
    }

    public PendingPrompt getPending() {
        return pending.get();
    }

    public boolean respond(final String promptId, final Object value) {
        final PendingPrompt p = pending.get();
        if (p == null || !p.getId().equals(promptId) || p.isDone()) {
            return false;
        }
        p.complete(value);
        pending.compareAndSet(p, null);
        return true;
    }

    public boolean respondJson(final JsonObject body) {
        if (body == null || !body.has("promptId")) {
            return false;
        }
        final String promptId = body.get("promptId").getAsString();
        final PendingPrompt p = pending.get();
        if (p == null || !p.getId().equals(promptId)) {
            return false;
        }
        final Object value = decodeResponse(p, body);
        return respond(promptId, value);
    }

    private Object decodeResponse(final PendingPrompt p, final JsonObject body) {
        switch (p.getKind()) {
            case CONFIRM:
                return body.has("value") && body.get("value").getAsBoolean();
            case OPTION:
                return body.has("value") ? body.get("value").getAsInt() : 0;
            case INPUT:
                return body.has("value") ? body.get("value").getAsString() : "";
            case INTEGER:
                if (!body.has("value") || body.get("value").isJsonNull()) {
                    return null;
                }
                return body.get("value").getAsInt();
            case CHOICES:
            case ORDER:
            case ENTITIES:
            case DAMAGE_ASSIGN:
            case GENERIC_AMOUNT: {
                if (!body.has("indices")) {
                    return Collections.emptyList();
                }
                final JsonArray arr = body.getAsJsonArray("indices");
                final List<Integer> indices = new ArrayList<>();
                for (final JsonElement el : arr) {
                    indices.add(el.getAsInt());
                }
                return indices;
            }
            case ENTITY:
            case ABILITY:
                if (!body.has("index") || body.get("index").isJsonNull()) {
                    return null;
                }
                return body.get("index").getAsInt();
            case MESSAGE:
            case INFO:
            default:
                return Boolean.TRUE;
        }
    }

    @SuppressWarnings("unchecked")
    public <T> T ask(final PromptKind kind, final String title, final String message,
                     final Map<String, Object> payload, final Function<PendingPrompt, T> autoValue) {
        if (autoRespond) {
            final PendingPrompt ghost = new PendingPrompt(kind, title, message, payload);
            return autoValue.apply(ghost);
        }
        final PendingPrompt prompt = new PendingPrompt(kind, title, message, payload);
        final PendingPrompt previous = pending.getAndSet(prompt);
        if (previous != null && !previous.isDone()) {
            previous.completeExceptionally(new IllegalStateException("Superseded by newer prompt"));
        }
        final Consumer<PendingPrompt> l = listener.get();
        if (l != null) {
            l.accept(prompt);
        }
        try {
            return prompt.await(timeoutMs);
        } catch (final InterruptedException e) {
            Thread.currentThread().interrupt();
            throw new RuntimeException("Interrupted waiting for prompt " + kind, e);
        } catch (final TimeoutException e) {
            pending.compareAndSet(prompt, null);
            throw new RuntimeException("Timed out waiting for prompt " + kind + ": " + message, e);
        } finally {
            pending.compareAndSet(prompt, null);
        }
    }

    public boolean askConfirm(final String message, final String title, final boolean defaultYes) {
        final Map<String, Object> payload = new LinkedHashMap<>();
        payload.put("defaultYes", defaultYes);
        payload.put("yesLabel", "Yes");
        payload.put("noLabel", "No");
        return ask(PromptKind.CONFIRM, title, message, payload, p -> defaultYes);
    }

    public int askOption(final String message, final String title, final List<String> options, final int defaultOption) {
        final Map<String, Object> payload = new LinkedHashMap<>();
        payload.put("options", options == null ? List.of() : options);
        payload.put("defaultOption", defaultOption);
        return ask(PromptKind.OPTION, title, message, payload, p -> defaultOption);
    }

    public String askInput(final String message, final String title, final String initial,
                           final List<String> options, final boolean isNumeric) {
        final Map<String, Object> payload = new LinkedHashMap<>();
        payload.put("initial", initial);
        payload.put("options", options == null ? List.of() : options);
        payload.put("numeric", isNumeric);
        return ask(PromptKind.INPUT, title, message, payload, p -> {
            if (initial != null) {
                return initial;
            }
            if (options != null && !options.isEmpty()) {
                return options.get(0);
            }
            return isNumeric ? "0" : "";
        });
    }

    public <T> List<T> askChoices(final String message, final int min, final int max, final List<T> choices,
                                  final Function<Object, String> labeler) {
        final Map<String, Object> payload = new LinkedHashMap<>();
        payload.put("min", min);
        payload.put("max", max);
        payload.put("choices", PendingPrompt.choicesAsMaps(choices, labeler));
        final List<Integer> indices = ask(PromptKind.CHOICES, "", message, payload, p -> {
            final List<Integer> auto = new ArrayList<>();
            if (choices == null || choices.isEmpty()) {
                return auto;
            }
            final int actualMin = Math.max(0, min);
            final int count = Math.min(Math.max(actualMin, actualMin == 0 && min < 0 ? 0 : actualMin), choices.size());
            // reveal (min/max = -1): take none beyond display
            if (min < 0 && max < 0) {
                return auto;
            }
            for (int i = 0; i < count; i++) {
                auto.add(i);
            }
            if (auto.isEmpty() && min > 0 && !choices.isEmpty()) {
                auto.add(0);
            }
            return auto;
        });
        return pickByIndices(choices, indices);
    }

    public Integer askInteger(final String message, final int min, final int max) {
        final Map<String, Object> payload = new LinkedHashMap<>();
        payload.put("min", min);
        payload.put("max", max);
        return ask(PromptKind.INTEGER, "", message, payload, p -> min);
    }

    public <T> T askOneIndex(final PromptKind kind, final String title, final String message,
                             final List<T> options, final boolean optional,
                             final Function<Object, String> labeler) {
        final Map<String, Object> payload = new LinkedHashMap<>();
        payload.put("optional", optional);
        payload.put("choices", PendingPrompt.choicesAsMaps(options, labeler));
        final Integer index = ask(kind, title, message, payload, p -> {
            if (options == null || options.isEmpty()) {
                return null;
            }
            return optional ? null : 0;
        });
        if (index == null || options == null || index < 0 || index >= options.size()) {
            return null;
        }
        return options.get(index);
    }

    public static <T> List<T> pickByIndices(final List<T> choices, final List<Integer> indices) {
        final List<T> out = new ArrayList<>();
        if (choices == null || indices == null) {
            return out;
        }
        for (final Integer i : indices) {
            if (i != null && i >= 0 && i < choices.size()) {
                out.add(choices.get(i));
            }
        }
        return out;
    }

    public String toDebugJson(final PendingPrompt prompt) {
        return gson.toJson(prompt.toClientMap());
    }
}
