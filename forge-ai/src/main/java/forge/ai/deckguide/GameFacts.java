package forge.ai.deckguide;

import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * Shared fact bag for deck-guide evaluation. Keys mirror the markdown guide fact names
 * ({@code lands_in_hand}, {@code cheap_plays_in_hand}, {@code turn}, …). Values are
 * {@link Integer}, {@link Boolean}, {@link String}, or {@link List}{@code <}{@link CardView}{@code >}
 * for zone snapshots. Missing keys mean unknown — never invent a default.
 * <p>
 * Designed so later slices can add ally-board / spell-priority facts without changing the parser.
 */
public final class GameFacts {
    private final Map<String, Object> values = new LinkedHashMap<>();

    public GameFacts put(String key, Object value) {
        if (key != null) {
            values.put(key, value);
        }
        return this;
    }

    public Object get(String key) {
        return values.get(key);
    }

    public Integer getInt(String key) {
        Object v = values.get(key);
        if (v instanceof Number) {
            return ((Number) v).intValue();
        }
        return null;
    }

    public Boolean getBool(String key) {
        Object v = values.get(key);
        return v instanceof Boolean ? (Boolean) v : null;
    }

    public String getString(String key) {
        Object v = values.get(key);
        return v instanceof String ? (String) v : null;
    }

    @SuppressWarnings("unchecked")
    public List<CardView> getCards(String key) {
        Object v = values.get(key);
        if (v instanceof List) {
            return (List<CardView>) v;
        }
        return null;
    }

    public Map<String, Object> asMap() {
        return Collections.unmodifiableMap(values);
    }

    /** Compact summary for logs (scalars only; skips long card lists). */
    public String summary() {
        StringBuilder sb = new StringBuilder();
        for (Map.Entry<String, Object> e : values.entrySet()) {
            Object v = e.getValue();
            if (v instanceof List) {
                continue;
            }
            if (sb.length() > 0) {
                sb.append(", ");
            }
            sb.append(e.getKey()).append('=').append(v);
        }
        return sb.toString();
    }

    @Override
    public String toString() {
        return summary();
    }
}
