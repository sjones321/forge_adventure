package forge.ai.deckguide;

import java.io.File;
import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;

/**
 * Parsed deck guide: frontmatter, decision rules, fact meanings, and derived expressions.
 */
public final class DeckGuide {
    private final String name;
    private final String format;
    private final String commander;
    private final List<String> colors;
    private final File path;
    private final Map<String, Object> frontmatter;
    private final List<GuideRule> rules;
    private final Map<String, String> factMeanings;
    private final Map<String, String> derived;
    private final String devColor;
    private final List<String> deckNames;
    private final ParseStats parseStats;

    public DeckGuide(String name, String format, String commander, List<String> colors, File path,
            Map<String, Object> frontmatter, List<GuideRule> rules,
            Map<String, String> factMeanings, Map<String, String> derived,
            String devColor, List<String> deckNames, ParseStats parseStats) {
        this.name = name;
        this.format = format;
        this.commander = commander;
        this.colors = colors == null ? List.of() : List.copyOf(colors);
        this.path = path;
        this.frontmatter = frontmatter == null
                ? Map.of()
                : Collections.unmodifiableMap(new LinkedHashMap<>(frontmatter));
        this.rules = rules == null ? List.of() : List.copyOf(rules);
        this.factMeanings = factMeanings == null
                ? Map.of()
                : Collections.unmodifiableMap(new LinkedHashMap<>(factMeanings));
        this.derived = derived == null
                ? Map.of()
                : Collections.unmodifiableMap(new LinkedHashMap<>(derived));
        this.devColor = devColor;
        this.deckNames = deckNames == null ? List.of() : List.copyOf(deckNames);
        this.parseStats = parseStats == null ? new ParseStats() : parseStats;
    }

    public String getName() {
        return name;
    }

    public String getFormat() {
        return format;
    }

    public String getCommander() {
        return commander;
    }

    public List<String> getColors() {
        return colors;
    }

    public File getPath() {
        return path;
    }

    public Map<String, Object> getFrontmatter() {
        return frontmatter;
    }

    public List<GuideRule> getRules() {
        return rules;
    }

    public Map<String, String> getFactMeanings() {
        return factMeanings;
    }

    /** Alias used by evaluators: fact name → derived arithmetic expression. */
    public Map<String, String> getDerived() {
        return derived;
    }

    public String getDevColor() {
        return devColor;
    }

    public List<String> getDeckNames() {
        return deckNames;
    }

    public ParseStats getParseStats() {
        return parseStats;
    }

    public List<GuideRule> rulesOfKind(String kind) {
        if (kind == null) {
            return List.of();
        }
        List<GuideRule> out = new ArrayList<>();
        for (GuideRule r : rules) {
            if (kind.equals(r.getKind())) {
                out.add(r);
            }
        }
        return out;
    }

    public GuideRule findById(String id) {
        if (id == null) {
            return null;
        }
        for (GuideRule r : rules) {
            if (id.equals(r.getId())) {
                return r;
            }
        }
        return null;
    }

    /**
     * Counts from the last parse: how many rule-shaped lines matched, how many became
     * {@link GuideRule}s, and which were skipped (with reasons).
     */
    public static final class ParseStats {
        private int totalRuleLinesMatched;
        private int parsedRules;
        private final List<String> skippedRules = new ArrayList<>();

        public int getTotalRuleLinesMatched() {
            return totalRuleLinesMatched;
        }

        public int getParsedRules() {
            return parsedRules;
        }

        public List<String> getSkippedRules() {
            return Collections.unmodifiableList(skippedRules);
        }

        void noteMatchedLine() {
            totalRuleLinesMatched++;
        }

        void noteParsed() {
            parsedRules++;
        }

        void noteSkipped(String reason) {
            skippedRules.add(Objects.requireNonNullElse(reason, "unknown"));
        }
    }
}
