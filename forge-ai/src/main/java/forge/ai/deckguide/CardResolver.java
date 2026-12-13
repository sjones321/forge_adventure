package forge.ai.deckguide;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.function.Predicate;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Resolves rule terms to card predicates. Ports Python {@code Cards} / {@code GENERIC}.
 * Prototype 1: named cards, basic types, mana-value adjectives, and common type filters.
 */
public final class CardResolver {
    private static final Map<String, String> COLOR_WORD = Map.of(
            "white", "W", "blue", "U", "black", "B", "red", "R", "green", "G");

    @FunctionalInterface
    public interface CardPred extends Predicate<CardView> {
        // marker
    }

    private static final List<Generic> GENERIC = buildGeneric();

    private final List<String> names;
    private final Map<String, String> lower;
    private final Map<String, CardView> oracle;
    private final boolean proper;

    public CardResolver(Iterable<String> names) {
        this(names, Map.of(), true);
    }

    public CardResolver(Iterable<String> names, Map<String, CardView> oracle, boolean proper) {
        Set<String> uniq = new HashSet<>();
        if (names != null) {
            for (String n : names) {
                if (n != null && !n.isBlank()) {
                    uniq.add(n);
                }
            }
        }
        List<String> sorted = new ArrayList<>(uniq);
        sorted.sort(Comparator.comparingInt(String::length).reversed());
        this.names = List.copyOf(sorted);
        Map<String, String> low = new LinkedHashMap<>();
        for (String n : this.names) {
            low.put(n.toLowerCase(Locale.ROOT), n);
        }
        this.lower = Map.copyOf(low);
        this.oracle = oracle == null ? Map.of() : Map.copyOf(oracle);
        this.proper = proper;
    }

    public List<String> getNames() {
        return names;
    }

    public Map<String, String> getLower() {
        return lower;
    }

    public CardView info(String name) {
        return info(name, false);
    }

    public CardView info(String name, boolean token) {
        CardView o = oracle.get(name);
        if (o == null && name != null) {
            o = oracle.get(name.replaceFirst("^A-", ""));
        }
        if (o != null) {
            return token ? new CardView(o.getName(), o.getType(), o.getText(), o.getCost(),
                    o.getMv(), o.isTapped(), true, o.isKnown()) : o;
        }
        return new CardView(name, "", "", "", 0, false, token, false);
    }

    /**
     * Replace full card names (which may contain commas) with placeholders before splitting lists.
     */
    public Masked maskNames(String text) {
        String out = text;
        Map<String, String> keep = new HashMap<>();
        for (String n : names) {
            Pattern rx = Pattern.compile("(?<![\\w'])" + Pattern.quote(n) + "(?![\\w'])",
                    Pattern.CASE_INSENSITIVE);
            if (rx.matcher(out).find()) {
                String k = "\u0000" + keep.size() + "\u0000";
                keep.put(k, n);
                out = rx.matcher(out).replaceAll(Matcher.quoteReplacement(k));
            }
        }
        return new Masked(out, keep);
    }

    public static final class Masked {
        public final String text;
        public final Map<String, String> keep;

        Masked(String text, Map<String, String> keep) {
            this.text = text;
            this.keep = keep;
        }

        String restore(String part) {
            String p = part;
            for (Map.Entry<String, String> e : keep.entrySet()) {
                p = p.replace(e.getKey(), e.getValue());
            }
            return p;
        }
    }

    /**
     * A predicate for one term ({@code Ponder}, {@code a land}, {@code a one-mana creature}),
     * or {@code null} if unknown.
     */
    public CardPred resolve(String term) {
        if (term == null) {
            return null;
        }
        String t = term.strip().replaceAll("\\.$", "").strip();
        t = t.replaceFirst("(?i)^(?:a|an|the|one|any|your|another|other|copies of|copy of)\\s+", "").strip();
        t = t.replaceAll("(?i)\\s+you will cast(?: this turn)?\\s*$", "").strip();
        t = t.replaceAll("(?i)\\s+that you can (?:pay for|cast)\\s*$", "").strip();
        if (t.isEmpty()) {
            return null;
        }
        // "blue play" / "play" ≈ nonland spell (Prototype 1 land-sequencing wording)
        if (t.equalsIgnoreCase("play") || t.equalsIgnoreCase("plays")) {
            return c -> !c.getType().toLowerCase(Locale.ROOT).contains("land");
        }
        if (t.toLowerCase(Locale.ROOT).matches("blue plays?")) {
            return c -> !c.getType().toLowerCase(Locale.ROOT).contains("land")
                    && (c.getCost().contains("{U}") || c.getCost().contains("/U") || c.getMv() > 0);
        }
        String lowKey = t.toLowerCase(Locale.ROOT);
        if (lower.containsKey(lowKey)) {
            String n = lower.get(lowKey);
            return c -> stripA(c.getName()).equals(n);
        }
        String low = t.toLowerCase(Locale.ROOT);
        Matcher mvm = Pattern.compile("^(\\w+)[- ]mana (.+)$").matcher(low);
        if (mvm.matches() && CmpPhrase.num(mvm.group(1)) != null) {
            CardPred base = resolve(mvm.group(2));
            if (base == null) {
                return null;
            }
            int k = CmpPhrase.num(mvm.group(1));
            return c -> base.test(c) && c.getMv() == k;
        }
        Matcher cst = Pattern.compile("^(.+?) (?:that costs|with mana value|costing) (.+)$").matcher(low);
        if (cst.matches()) {
            CardPred base = resolve(cst.group(1));
            CmpPhrase cmp = CmpPhrase.parse(cst.group(2));
            if (base == null || cmp == null) {
                return null;
            }
            return c -> base.test(c) && Boolean.TRUE.equals(CmpPhrase.compare(c.getMv(), cmp));
        }
        for (Generic g : GENERIC) {
            if (g.rx.matcher(low).matches()) {
                return g.pred;
            }
        }
        Matcher adj = Pattern.compile("^(untapped|tapped|other|green|blue|black|red|white|nontoken)\\s+(.+)$")
                .matcher(low);
        if (adj.matches()) {
            // Keep original casing for the remainder when resolving named cards
            String remainder = t.substring(adj.end(1)).strip();
            CardPred base = resolve(remainder);
            if (base == null) {
                return null;
            }
            String a = adj.group(1);
            switch (a) {
                case "untapped":
                    return c -> base.test(c) && !c.isTapped();
                case "tapped":
                    return c -> base.test(c) && c.isTapped();
                case "nontoken":
                    return c -> base.test(c) && !c.isToken();
                case "other":
                    return base;
                default:
                    if (COLOR_WORD.containsKey(a)) {
                        String col = COLOR_WORD.get(a);
                        return c -> base.test(c)
                                && (c.getCost().contains("{" + col) || c.getCost().contains("/" + col));
                    }
                    return base;
            }
        }
        Matcher sub = Pattern.compile("^([A-Z][a-z]+)\\s+(.+)$").matcher(t);
        if (sub.matches() && !lower.containsKey(sub.group(1).toLowerCase(Locale.ROOT))) {
            CardPred base = resolve(sub.group(2));
            String word = sub.group(1);
            boolean nameStarts = false;
            String prefix = word.toLowerCase(Locale.ROOT) + " ";
            for (String n : names) {
                if (n.toLowerCase(Locale.ROOT).startsWith(prefix)) {
                    nameStarts = true;
                    break;
                }
            }
            if (base != null && !nameStarts) {
                Pattern typeWord = Pattern.compile("\\b" + Pattern.quote(word) + "s?\\b");
                return c -> base.test(c) && typeWord.matcher(c.getType()).find();
            }
        }
        String sing = t.replaceFirst("(?<=[a-z])s$", "");
        if (lower.containsKey(sing.toLowerCase(Locale.ROOT))) {
            String n = lower.get(sing.toLowerCase(Locale.ROOT));
            return c -> stripA(c.getName()).equals(n);
        }
        Pattern hitRx = Pattern.compile("(?<![\\w'])" + Pattern.quote(sing) + "(?![\\w'])",
                Pattern.CASE_INSENSITIVE);
        List<String> hits = new ArrayList<>();
        for (String n : names) {
            if (hitRx.matcher(n).find()) {
                hits.add(n);
            }
        }
        if (hits.isEmpty()) {
            if (proper && t.length() > 2
                    && t.matches("^[A-Z][\\w',-]*(?:\\s+(?:of|the|and|a|[A-Z][\\w',-]*))*$")) {
                String nm = t;
                return c -> stripA(c.getName()).equalsIgnoreCase(nm);
            }
            return null;
        }
        List<String> ends = new ArrayList<>();
        Pattern endRx = Pattern.compile(Pattern.quote(sing) + "$", Pattern.CASE_INSENSITIVE);
        for (String n : hits) {
            if (endRx.matcher(n).find()) {
                ends.add(n);
            }
        }
        if (hits.size() > 1 && ends.size() == 1) {
            hits = ends;
        }
        Set<String> hs = new HashSet<>(hits);
        return c -> hs.contains(stripA(c.getName()));
    }

    /**
     * {@code A, B, or C} (names may contain commas) → list of predicates, or {@code null}
     * if any part is unknown.
     */
    public List<CardPred> alternatives(String text) {
        if (text == null) {
            return null;
        }
        String t = text.strip();
        Matcher paren = Pattern.compile("\\(([^()]+)\\)\\s*$").matcher(t);
        if (paren.find()) {
            List<CardPred> inner = alternatives(paren.group(1));
            if (inner != null) {
                return inner;
            }
            t = t.substring(0, paren.start()).strip();
        }
        if (Pattern.compile("\\d+ or (?:less|more|fewer)").matcher(t).find()) {
            CardPred whole = resolve(t);
            if (whole != null) {
                return List.of(whole);
            }
        }
        Masked masked = maskNames(t);
        String[] parts = masked.text.split(",\\s*or\\s+|,\\s*|\\s+or\\s+|\\s+and/or\\s+");
        List<CardPred> preds = new ArrayList<>();
        for (String part : parts) {
            if (part == null || part.isBlank()) {
                continue;
            }
            String restored = masked.restore(part.strip());
            CardPred r = resolve(restored);
            if (r == null) {
                return null;
            }
            preds.add(r);
        }
        return preds.isEmpty() ? null : preds;
    }

    public static String stripA(String name) {
        if (name == null) {
            return "";
        }
        return name.replaceFirst("^A-", "");
    }

    private static final class Generic {
        final Pattern rx;
        final CardPred pred;

        Generic(String rx, CardPred pred) {
            this.rx = Pattern.compile(rx, Pattern.CASE_INSENSITIVE);
            this.pred = pred;
        }
    }

    private static List<Generic> buildGeneric() {
        List<Generic> g = new ArrayList<>();
        g.add(new Generic("basic lands?", c -> typeHas(c, "Basic") && typeHas(c, "Land")));
        g.add(new Generic("lands?", c -> typeHas(c, "Land")));
        g.add(new Generic("nonland cards?|spells?|nonland spells?", c -> !typeHas(c, "Land")));
        g.add(new Generic("instant or sorcery(?: spells?| cards?)?|instants? (?:or|and) sorcer(?:y|ies)",
                c -> typeHas(c, "Instant") || typeHas(c, "Sorcery")));
        g.add(new Generic("instants?(?: spells?)?", c -> typeHas(c, "Instant")));
        g.add(new Generic("sorcer(?:y|ies)(?: spells?)?", c -> typeHas(c, "Sorcery")));
        g.add(new Generic("creatures?(?: cards?| spells?)?", c -> typeHas(c, "Creature")));
        g.add(new Generic("artifacts?", c -> typeHas(c, "Artifact")));
        g.add(new Generic("enchantments?", c -> typeHas(c, "Enchantment")));
        g.add(new Generic("planeswalkers?", c -> typeHas(c, "Planeswalker")));
        g.add(new Generic("equipment", c -> typeHas(c, "Equipment")));
        g.add(new Generic("auras?", c -> typeHas(c, "Aura")));
        g.add(new Generic("tokens?", CardView::isToken));
        g.add(new Generic("mana (?:creatures?|dorks?)",
                c -> typeHas(c, "Creature") && Pattern.compile("\\{T\\}[^:\\n]*: Add").matcher(c.getText()).find()));
        g.add(new Generic("mana rocks?",
                c -> !typeHas(c, "Creature") && !typeHas(c, "Land")
                        && Pattern.compile("\\{T\\}[^:\\n]*: Add").matcher(c.getText()).find()));
        g.add(new Generic("cantrips?",
                c -> (typeHas(c, "Instant") || typeHas(c, "Sorcery")) && c.getMv() <= 2
                        && Pattern.compile("draw (?:a|two|three) cards?|scry|surveil|look at the top",
                        Pattern.CASE_INSENSITIVE).matcher(c.getText()).find()));
        g.add(new Generic("counter ?spells?|counters?",
                c -> Pattern.compile("counter target", Pattern.CASE_INSENSITIVE).matcher(c.getText()).find()));
        g.add(new Generic("(?:bounce|return) spells?",
                c -> Pattern.compile("return target[^.]*to its owner's hand", Pattern.CASE_INSENSITIVE)
                        .matcher(c.getText()).find()));
        g.add(new Generic("legendary creatures?",
                c -> typeHas(c, "Creature") && typeHas(c, "Legendary")));
        g.add(new Generic("(?:flyers?|fliers?)(?: or reach)?(?: creatures?)?|creatures? with (?:flying|reach)(?: or reach)?|flying or reach creatures?",
                c -> typeHas(c, "Creature")
                        && Pattern.compile("\\b(?:Flying|Reach)\\b").matcher(c.getText()).find()));
        g.add(new Generic("haste creatures?|creatures? with haste",
                c -> typeHas(c, "Creature") && Pattern.compile("\\bHaste\\b").matcher(c.getText()).find()));
        g.add(new Generic("hexproof or shroud creatures?|creatures? with (?:hexproof|shroud)",
                c -> typeHas(c, "Creature")
                        && Pattern.compile("\\b(?:Hexproof|Shroud)\\b").matcher(c.getText()).find()));
        g.add(new Generic("ward creatures?|creatures? with ward",
                c -> typeHas(c, "Creature") && Pattern.compile("\\bWard\\b").matcher(c.getText()).find()));
        g.add(new Generic("draw spells?|draw or digging instants?|digs?|digging spells?|card draw",
                c -> !typeHas(c, "Land") && Pattern.compile(
                        "\\bdraws? (?:a|one|two|three|X|that many) cards?|look at the top|\\bscry \\d|\\bsurveil \\d",
                        Pattern.CASE_INSENSITIVE)
                        .matcher(c.getText().replaceAll("(?i)[^.\\n]*\\bkicked\\b[^.\\n]*\\.?", ""))
                        .find()));
        g.add(new Generic("flash creatures?|creatures? with flash",
                c -> typeHas(c, "Creature") && Pattern.compile("\\bFlash\\b").matcher(c.getText()).find()));
        g.add(new Generic("cheap instants?", c -> typeHas(c, "Instant") && c.getMv() <= 2));
        g.add(new Generic("blue spells?",
                c -> !typeHas(c, "Land") && (c.getCost().contains("{U") || c.getCost().contains("/U"))));
        g.add(new Generic("flyers?|fliers?|creatures? with flying",
                c -> typeHas(c, "Creature") && c.getText().contains("Flying")));
        for (String type : List.of("Forest", "Island", "Swamp", "Mountain", "Plains",
                "Drake", "Elf", "Dragon", "Wizard", "Bird", "Spirit", "Faerie", "Sphinx")) {
            String rx = type.toLowerCase(Locale.ROOT) + "s?";
            g.add(new Generic(rx, c -> typeHas(c, type)));
        }
        return List.copyOf(g);
    }

    private static boolean typeHas(CardView c, String word) {
        // Match whole type words: "Land" in "Basic Land — Island"
        return Pattern.compile("\\b" + Pattern.quote(word) + "\\b").matcher(c.getType()).find();
    }
}
