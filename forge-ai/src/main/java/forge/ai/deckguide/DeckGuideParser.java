package forge.ai.deckguide;

import java.io.File;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Parses a deck-guide markdown file into a {@link DeckGuide}.
 * Ports the frontmatter, decklist, decision-rules, and facts-table logic from the Python
 * {@code deck_rules.parse} reference.
 */
public final class DeckGuideParser {
    static final Pattern RULE_RX = Pattern.compile(
            "^- \\*\\*(?<id>[A-Za-z0-9][\\w.-]*)\\*\\*\\s+IF\\s+(?<cond>.+?)\\s+THEN\\s+(?<act>.+?)\\s*\\[(?<tag>[OH])\\]\\s*$");
    /** Lines that look like rules but may fail the full regex. */
    private static final Pattern RULE_LOOKALIKE = Pattern.compile("^- \\*\\*[A-Za-z0-9]");
    private static final Pattern FACT_ROW_RX = Pattern.compile(
            "^\\|\\s*`(?<name>[A-Za-z_][\\w]*)`(?:\\s*,\\s*`[A-Za-z_]\\w*`)*\\s*\\|\\s*(?<meaning>.*?)\\s*\\|\\s*$");
    private static final Pattern H3 = Pattern.compile("^###\\s+(.*?)\\s*(?:\\(\\d+ rules?\\))?\\s*$");
    private static final Pattern H2 = Pattern.compile("^##\\s");
    private static final Pattern DECISION_H2 = Pattern.compile("^##\\s+Decision rules", Pattern.CASE_INSENSITIVE);
    private static final Pattern DECKLIST_H2 = Pattern.compile("^##\\s+Decklist", Pattern.CASE_INSENSITIVE);
    private static final Pattern DECK_CARD = Pattern.compile("^\\s*\\d+x?\\s+([^()\\[\\]|]+?)\\s*$");
    private static final Pattern DERIVED_BT = Pattern.compile("^`([^`]+)`");
    private static final Pattern DEV_COLOR = Pattern.compile(
            "\\b(white|blue|black|red|green)\\s+devotion", Pattern.CASE_INSENSITIVE);
    private static final Pattern SAFE_EXPR = Pattern.compile("[\\w\\s+\\-*/().]+");

    private static final Map<String, String> COLOR_WORD = Map.of(
            "white", "W", "blue", "U", "black", "B", "red", "R", "green", "G");

    private DeckGuideParser() {
    }

    public static DeckGuide parseFile(File file) throws IOException {
        String text = Files.readString(file.toPath(), StandardCharsets.UTF_8);
        DeckGuide g = parse(text);
        return withPath(g, file);
    }

    public static DeckGuide parse(String text) {
        return parse(text, null);
    }

    static DeckGuide parse(String text, File path) {
        DeckGuide.ParseStats stats = new DeckGuide.ParseStats();
        Map<String, Object> frontmatter = parseFrontmatter(text);
        String name = str(frontmatter.get("name"));
        String format = str(frontmatter.get("format"));
        String commander = str(frontmatter.get("commander"));
        List<String> colors = stringList(frontmatter.get("colors"));

        String[] lines = text.split("\\R", -1);
        List<String> deckNames = parseDecklistNames(lines);

        List<GuideRule> rules = new ArrayList<>();
        Map<String, String> facts = new LinkedHashMap<>();
        Map<String, String> derived = new LinkedHashMap<>();
        String devColor = null;

        int start = -1;
        for (int i = 0; i < lines.length; i++) {
            if (DECISION_H2.matcher(lines[i]).find()) {
                start = i;
                break;
            }
        }
        if (start < 0) {
            return new DeckGuide(name, format, commander, colors, path, frontmatter, rules,
                    facts, derived, null, deckNames, stats);
        }

        String section = "";
        String kind = "topic";
        Integer turn = null;

        for (int i = start + 1; i < lines.length; i++) {
            String line = lines[i];
            if (H2.matcher(line).find()) {
                break;
            }
            Matcher h = H3.matcher(line);
            if (h.matches()) {
                section = h.group(1).trim();
                SectionScope scope = sectionScope(section);
                kind = scope.kind;
                turn = scope.turn;
                continue;
            }
            String stripped = line.strip();
            Matcher r = RULE_RX.matcher(stripped);
            if (r.matches()) {
                stats.noteMatchedLine();
                GuideRule rule = new GuideRule(
                        r.group("id"),
                        r.group("cond").strip(),
                        r.group("act").strip(),
                        r.group("tag"),
                        section,
                        kind,
                        turn,
                        rules.size());
                rules.add(rule);
                stats.noteParsed();
                continue;
            }
            if (RULE_LOOKALIKE.matcher(stripped).find() && !"facts".equals(kind)) {
                stats.noteMatchedLine();
                stats.noteSkipped("malformed rule line: " + truncate(stripped, 120));
                continue;
            }
            Matcher f = FACT_ROW_RX.matcher(stripped);
            if (f.matches() && "facts".equals(kind)) {
                String fname = f.group("name");
                String meaning = f.group("meaning");
                facts.put(fname, meaning);
                Matcher d = DERIVED_BT.matcher(meaning);
                if (d.find()) {
                    String expr = d.group(1).strip();
                    if (SAFE_EXPR.matcher(expr).matches() && !expr.equals(fname)) {
                        derived.put(fname, expr);
                    }
                }
                if ("dev".equals(fname)) {
                    Matcher c = DEV_COLOR.matcher(meaning);
                    if (c.find()) {
                        devColor = COLOR_WORD.get(c.group(1).toLowerCase(Locale.ROOT));
                    }
                }
            }
        }

        if (name == null || name.isBlank()) {
            name = path != null ? stripMd(path.getName()) : null;
        }
        return new DeckGuide(name, format, commander, colors, path, frontmatter, rules,
                facts, derived, devColor, deckNames, stats);
    }

    private static DeckGuide withPath(DeckGuide g, File path) {
        return new DeckGuide(g.getName(), g.getFormat(), g.getCommander(), g.getColors(), path,
                g.getFrontmatter(), g.getRules(), g.getFactMeanings(), g.getDerived(),
                g.getDevColor(), g.getDeckNames(), g.getParseStats());
    }

    /**
     * {@code (kind, turn)} for a {@code ###} heading inside the Decision rules section.
     * Ports Python {@code _section_scope}.
     */
    static SectionScope sectionScope(String title) {
        String t = title.toLowerCase(Locale.ROOT);
        if (containsAny(t, "pregame", "mulligan", "opening hand", "bottom")) {
            return new SectionScope("mulligan", null);
        }
        Matcher m = Pattern.compile(
                "turns? (\\d+)\\s*(?:and|or|\\+)\\s*(?:later|after|beyond|up)|turns? (\\d+)\\+")
                .matcher(t);
        if (m.find()) {
            String n = m.group(1) != null ? m.group(1) : m.group(2);
            return new SectionScope("turn_from", Integer.parseInt(n));
        }
        m = Pattern.compile("turn (\\d+)\\b").matcher(t);
        if (m.find()) {
            return new SectionScope("turn", Integer.parseInt(m.group(1)));
        }
        if (containsAny(t, "matchup", "override", "against")) {
            return new SectionScope("matchup", null);
        }
        if (containsAny(t, "every turn", "each turn", "always")) {
            return new SectionScope("every", null);
        }
        if (containsAny(t, "combat", "attack", "block")) {
            return new SectionScope("combat", null);
        }
        if (t.matches("respond.*") || t.contains("on their turn") || t.contains("on the opponent's turn")
                || t.contains("on the opponents turn") || t.contains("during their turn")) {
            return new SectionScope("reactive", null);
        }
        if (t.contains("facts")) {
            return new SectionScope("facts", null);
        }
        return new SectionScope("topic", null);
    }

    static final class SectionScope {
        final String kind;
        final Integer turn;

        SectionScope(String kind, Integer turn) {
            this.kind = kind;
            this.turn = turn;
        }
    }

    /** Simple YAML-ish frontmatter between leading {@code ---} lines. */
    static Map<String, Object> parseFrontmatter(String text) {
        Map<String, Object> out = new LinkedHashMap<>();
        String[] lines = text.split("\\R", -1);
        if (lines.length == 0 || !lines[0].strip().equals("---")) {
            return out;
        }
        for (int i = 1; i < lines.length; i++) {
            String line = lines[i];
            if (line.strip().equals("---")) {
                break;
            }
            if (line.isBlank() || line.strip().startsWith("#")) {
                continue;
            }
            int colon = indexOfTopLevelColon(line);
            if (colon <= 0) {
                continue;
            }
            String key = line.substring(0, colon).strip();
            String raw = line.substring(colon + 1).strip();
            out.put(key, parseYamlValue(raw));
        }
        return out;
    }

    private static int indexOfTopLevelColon(String line) {
        boolean inQuote = false;
        char q = 0;
        for (int i = 0; i < line.length(); i++) {
            char c = line.charAt(i);
            if (inQuote) {
                if (c == q) {
                    inQuote = false;
                }
                continue;
            }
            if (c == '"' || c == '\'') {
                inQuote = true;
                q = c;
                continue;
            }
            if (c == ':') {
                return i;
            }
        }
        return -1;
    }

    private static Object parseYamlValue(String raw) {
        if (raw == null || raw.isEmpty()) {
            return "";
        }
        if (raw.startsWith("[") && raw.endsWith("]")) {
            String inner = raw.substring(1, raw.length() - 1).strip();
            if (inner.isEmpty()) {
                return List.of();
            }
            List<String> items = new ArrayList<>();
            for (String part : inner.split(",")) {
                items.add(unquote(part.strip()));
            }
            return items;
        }
        String u = unquote(raw);
        if ("true".equalsIgnoreCase(u)) {
            return Boolean.TRUE;
        }
        if ("false".equalsIgnoreCase(u)) {
            return Boolean.FALSE;
        }
        if (u.matches("-?\\d+")) {
            try {
                return Integer.parseInt(u);
            } catch (NumberFormatException ignored) {
                // fall through
            }
        }
        return u;
    }

    private static String unquote(String s) {
        if (s == null) {
            return "";
        }
        s = s.strip();
        if (s.length() >= 2) {
            char a = s.charAt(0);
            char b = s.charAt(s.length() - 1);
            if ((a == '"' && b == '"') || (a == '\'' && b == '\'')) {
                return s.substring(1, s.length() - 1);
            }
        }
        return s;
    }

    private static List<String> parseDecklistNames(String[] lines) {
        List<String> names = new ArrayList<>();
        int dl = -1;
        for (int i = 0; i < lines.length; i++) {
            if (DECKLIST_H2.matcher(lines[i]).find()) {
                dl = i;
                break;
            }
        }
        if (dl < 0) {
            return names;
        }
        for (int i = dl + 1; i < lines.length; i++) {
            if (H2.matcher(lines[i]).find()) {
                break;
            }
            Matcher mm = DECK_CARD.matcher(lines[i]);
            if (mm.matches()) {
                names.add(mm.group(1).strip());
            }
        }
        return names;
    }

    private static boolean containsAny(String hay, String... needles) {
        for (String n : needles) {
            if (hay.contains(n)) {
                return true;
            }
        }
        return false;
    }

    private static String str(Object o) {
        return o == null ? null : String.valueOf(o);
    }

    private static List<String> stringList(Object o) {
        if (o == null) {
            return List.of();
        }
        if (o instanceof List<?> list) {
            List<String> out = new ArrayList<>();
            for (Object x : list) {
                out.add(String.valueOf(x));
            }
            return out;
        }
        return List.of(String.valueOf(o));
    }

    private static String stripMd(String name) {
        if (name != null && name.toLowerCase(Locale.ROOT).endsWith(".md")) {
            return name.substring(0, name.length() - 3);
        }
        return name;
    }

    private static String truncate(String s, int max) {
        if (s == null || s.length() <= max) {
            return s;
        }
        return s.substring(0, max - 1) + "…";
    }
}
