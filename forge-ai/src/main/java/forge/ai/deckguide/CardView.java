package forge.ai.deckguide;

/**
 * Lightweight card facts for rule evaluation. Card→view conversion from
 * {@code forge.game.card.Card} belongs in FactExtractor later; this is a plain POJO plus
 * factories for tests and resolvers.
 */
public final class CardView {
    private final String name;
    private final String type;
    private final String text;
    private final String cost;
    private final int mv;
    private final boolean tapped;
    private final boolean token;
    private final boolean known;

    public CardView(String name, String type, String text, String cost, int mv,
            boolean tapped, boolean token, boolean known) {
        this.name = name == null ? "" : name;
        this.type = type == null ? "" : type;
        this.text = text == null ? "" : text;
        this.cost = cost == null ? "" : cost;
        this.mv = mv;
        this.tapped = tapped;
        this.token = token;
        this.known = known;
    }

    public String getName() {
        return name;
    }

    public String getType() {
        return type;
    }

    public String getText() {
        return text;
    }

    public String getCost() {
        return cost;
    }

    public int getMv() {
        return mv;
    }

    public boolean isTapped() {
        return tapped;
    }

    public boolean isToken() {
        return token;
    }

    public boolean isKnown() {
        return known;
    }

    public CardView withTapped(boolean tapped) {
        return new CardView(name, type, text, cost, mv, tapped, token, known);
    }

    /** Minimal named card (unknown oracle). */
    public static CardView named(String name) {
        return new CardView(name, "", "", "", 0, false, false, false);
    }

    /** Factory from explicit strings for tests. */
    public static CardView of(String name, String type, String text, String cost) {
        return new CardView(name, type, text, cost, manaValue(cost), false, false, true);
    }

    public static CardView of(String name, String type, String text, String cost, int mv) {
        return new CardView(name, type, text, cost, mv, false, false, true);
    }

    public static CardView token(String name, String type, String text) {
        return new CardView(name, type, text, "", 0, false, true, true);
    }

    /** Rough mana-value from a mana cost string such as {@code {2}{U}{U}}. */
    public static int manaValue(String cost) {
        if (cost == null || cost.isBlank()) {
            return 0;
        }
        int total = 0;
        java.util.regex.Matcher m = java.util.regex.Pattern.compile("\\{([^}]+)\\}").matcher(cost);
        while (m.find()) {
            String pip = m.group(1);
            if (pip.matches("\\d+")) {
                total += Integer.parseInt(pip);
            } else if (pip.equals("X") || pip.equals("Y") || pip.equals("Z")) {
                // treat as 0 for mv estimates
            } else if (pip.contains("/")) {
                total += 1; // hybrid / phyrexian counts as 1
            } else {
                total += 1; // colored pip
            }
        }
        return total;
    }

    @Override
    public String toString() {
        return name;
    }
}
