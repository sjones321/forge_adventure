package forge.ai.deckguide;

/**
 * One decision-rule line: {@code - **ID** IF condition THEN action [O|H]}.
 * Immutable-ish POJO; fields are set at parse time.
 */
public final class GuideRule {
    private final String id;
    private final String condition;
    private final String action;
    /** {@code O} (objective) or {@code H} (judgment / soft). */
    private final String tag;
    private final String section;
    /**
     * Section kind: {@code mulligan}, {@code turn}, {@code turn_from}, {@code every},
     * {@code combat}, {@code reactive}, {@code matchup}, {@code topic}, {@code facts}.
     */
    private final String kind;
    /** Turn number for {@code turn} / {@code turn_from}; null otherwise. */
    private final Integer turn;
    /** Global order among rules in the guide (priority within a list = ascending). */
    private final int order;

    public GuideRule(String id, String condition, String action, String tag,
            String section, String kind, Integer turn, int order) {
        this.id = id;
        this.condition = condition;
        this.action = action;
        this.tag = tag;
        this.section = section;
        this.kind = kind;
        this.turn = turn;
        this.order = order;
    }

    public String getId() {
        return id;
    }

    public String getCondition() {
        return condition;
    }

    public String getAction() {
        return action;
    }

    public String getTag() {
        return tag;
    }

    public String getSection() {
        return section;
    }

    public String getKind() {
        return kind;
    }

    public Integer getTurn() {
        return turn;
    }

    public int getOrder() {
        return order;
    }

    @Override
    public String toString() {
        return id + " [" + kind + (turn != null ? " t" + turn : "") + "] IF " + condition
                + " THEN " + action + " [" + tag + "]";
    }
}
