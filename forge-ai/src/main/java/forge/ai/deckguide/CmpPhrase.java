package forge.ai.deckguide;

import java.util.Locale;
import java.util.Map;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Comparison phrases such as {@code at least 2}, {@code 3 or more}, {@code 2 to 4}.
 * Ports Python {@code cmp_phrase} / {@code compare} / {@code NUM}.
 */
public final class CmpPhrase {
    public static final Map<String, Integer> NUM = Map.ofEntries(
            Map.entry("no", 0),
            Map.entry("zero", 0),
            Map.entry("one", 1),
            Map.entry("a", 1),
            Map.entry("an", 1),
            Map.entry("two", 2),
            Map.entry("three", 3),
            Map.entry("four", 4),
            Map.entry("five", 5),
            Map.entry("six", 6),
            Map.entry("seven", 7),
            Map.entry("eight", 8),
            Map.entry("nine", 9),
            Map.entry("ten", 10),
            Map.entry("eleven", 11),
            Map.entry("twelve", 12),
            Map.entry("thirteen", 13));

    public enum Op {
        GE, GT, LE, LT, EQ, RANGE
    }

    private final Op op;
    private final int lo;
    private final int hi;

    private CmpPhrase(Op op, int lo, int hi) {
        this.op = op;
        this.lo = lo;
        this.hi = hi;
    }

    public static CmpPhrase of(Op op, int n) {
        return new CmpPhrase(op, n, n);
    }

    public static CmpPhrase range(int lo, int hi) {
        return new CmpPhrase(Op.RANGE, lo, hi);
    }

    public Op getOp() {
        return op;
    }

    public int getN() {
        return lo;
    }

    public int getLo() {
        return lo;
    }

    public int getHi() {
        return hi;
    }

    public static Integer num(String s) {
        if (s == null) {
            return null;
        }
        String t = s.strip().toLowerCase(Locale.ROOT);
        if (t.matches("\\d+")) {
            return Integer.parseInt(t);
        }
        return NUM.get(t);
    }

    private static final Pattern RANGE_RX = Pattern.compile(
            "^(?:between\\s+)?(\\w+)\\s+(?:to|and|-)\\s+(\\w+)$");

    private static final Object[][] CMP_PATTERNS = {
            { Pattern.compile("^(?:at least|no fewer than|no less than)\\s+(\\w+)$"), Op.GE },
            { Pattern.compile("^(\\w+)\\s+or\\s+(?:more|greater|higher|above)$"), Op.GE },
            { Pattern.compile("^(?:more than|greater than|over|above)\\s+(\\w+)$"), Op.GT },
            { Pattern.compile("^(?:at most|no more than)\\s+(\\w+)$"), Op.LE },
            { Pattern.compile("^(\\w+)\\s+or\\s+(?:less|fewer|lower|below)$"), Op.LE },
            { Pattern.compile("^(?:less than|fewer than|under|below)\\s+(\\w+)$"), Op.LT },
            { Pattern.compile("^(?:exactly|equal to)\\s+(\\w+)$"), Op.EQ },
            { Pattern.compile("^(\\w+)$"), Op.EQ },
    };

    /**
     * Parses a comparison phrase. Returns {@code null} when the phrase is not understood.
     */
    public static CmpPhrase parse(String s) {
        if (s == null) {
            return null;
        }
        String t = s.strip().replaceAll("\\.$", "").toLowerCase(Locale.ROOT);
        Matcher r = RANGE_RX.matcher(t);
        if (r.matches()) {
            Integer a = num(r.group(1));
            Integer b = num(r.group(2));
            if (a != null && b != null) {
                return range(a, b);
            }
        }
        for (Object[] row : CMP_PATTERNS) {
            Pattern rx = (Pattern) row[0];
            Op op = (Op) row[1];
            Matcher m = rx.matcher(t);
            if (m.matches()) {
                Integer n = num(m.group(1));
                if (n != null) {
                    return of(op, n);
                }
            }
        }
        return null;
    }

    /**
     * Compares {@code v} against this phrase. Returns {@code null} if either side is missing.
     */
    public static Boolean compare(Number v, CmpPhrase c) {
        if (v == null || c == null) {
            return null;
        }
        double x = v.doubleValue();
        switch (c.op) {
            case RANGE:
                return c.lo <= x && x <= c.hi;
            case GE:
                return x >= c.lo;
            case GT:
                return x > c.lo;
            case LE:
                return x <= c.lo;
            case LT:
                return x < c.lo;
            case EQ:
                return x == c.lo;
            default:
                return null;
        }
    }

    /** Convenience overload for integer facts. */
    public static Boolean compare(Integer v, CmpPhrase c) {
        return compare((Number) v, c);
    }

    @Override
    public String toString() {
        if (op == Op.RANGE) {
            return "range(" + lo + "," + hi + ")";
        }
        return op + "(" + lo + ")";
    }
}
