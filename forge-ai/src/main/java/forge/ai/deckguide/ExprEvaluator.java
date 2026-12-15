package forge.ai.deckguide;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Map;

/**
 * Safe arithmetic over fact names: {@code + - * / //} with parentheses, names, and numbers.
 * Ports Python {@code eval_expr}. Returns {@code null} when any name is unknown or the expression
 * is not pure arithmetic — never guesses.
 */
public final class ExprEvaluator {
    private ExprEvaluator() {
    }

    /**
     * Evaluates {@code expr} against {@code facts} (and optional {@code derived} definitions).
     * Returns an {@link Integer} or {@link Double}, or {@code null} on failure.
     */
    public static Number eval(String expr, Map<String, ?> facts) {
        return eval(expr, facts, null, 0);
    }

    public static Number eval(String expr, Map<String, ?> facts, Map<String, String> derived) {
        return eval(expr, facts, derived, 0);
    }

    static Number eval(String expr, Map<String, ?> facts, Map<String, String> derived, int depth) {
        if (expr == null) {
            return null;
        }
        String s = expr.strip();
        if (s.isEmpty()) {
            return null;
        }
        try {
            List<Tok> toks = tokenize(s);
            if (toks.isEmpty()) {
                return null;
            }
            Parser p = new Parser(toks, facts, derived, depth);
            Number v = p.parseExpr();
            if (p.pos != toks.size()) {
                return null;
            }
            return v;
        } catch (Fail e) {
            return null;
        }
    }

    private static final class Fail extends RuntimeException {
        private static final long serialVersionUID = 1L;
    }

    private enum Kind { NUM, NAME, OP, LP, RP, EOF }

    private static final class Tok {
        final Kind kind;
        final String text;

        Tok(Kind kind, String text) {
            this.kind = kind;
            this.text = text;
        }
    }

    private static List<Tok> tokenize(String s) {
        List<Tok> out = new ArrayList<>();
        int i = 0;
        int n = s.length();
        while (i < n) {
            char c = s.charAt(i);
            if (Character.isWhitespace(c)) {
                i++;
                continue;
            }
            if (c == '(') {
                out.add(new Tok(Kind.LP, "("));
                i++;
                continue;
            }
            if (c == ')') {
                out.add(new Tok(Kind.RP, ")"));
                i++;
                continue;
            }
            if (c == '+' || c == '-' || c == '*') {
                out.add(new Tok(Kind.OP, String.valueOf(c)));
                i++;
                continue;
            }
            if (c == '/') {
                if (i + 1 < n && s.charAt(i + 1) == '/') {
                    out.add(new Tok(Kind.OP, "//"));
                    i += 2;
                } else {
                    out.add(new Tok(Kind.OP, "/"));
                    i++;
                }
                continue;
            }
            if (Character.isDigit(c) || (c == '.' && i + 1 < n && Character.isDigit(s.charAt(i + 1)))) {
                int j = i + 1;
                while (j < n && (Character.isDigit(s.charAt(j)) || s.charAt(j) == '.')) {
                    j++;
                }
                out.add(new Tok(Kind.NUM, s.substring(i, j)));
                i = j;
                continue;
            }
            if (Character.isLetter(c) || c == '_') {
                int j = i + 1;
                while (j < n) {
                    char d = s.charAt(j);
                    if (Character.isLetterOrDigit(d) || d == '_' || d == '.') {
                        j++;
                    } else {
                        break;
                    }
                }
                out.add(new Tok(Kind.NAME, s.substring(i, j)));
                i = j;
                continue;
            }
            throw new Fail();
        }
        return out;
    }

    private static final class Parser {
        final List<Tok> toks;
        final Map<String, ?> facts;
        final Map<String, String> derived;
        final int depth;
        int pos;

        Parser(List<Tok> toks, Map<String, ?> facts, Map<String, String> derived, int depth) {
            this.toks = toks;
            this.facts = facts;
            this.derived = derived;
            this.depth = depth;
        }

        Tok peek() {
            return pos < toks.size() ? toks.get(pos) : new Tok(Kind.EOF, "");
        }

        Tok take() {
            Tok t = peek();
            if (t.kind != Kind.EOF) {
                pos++;
            }
            return t;
        }

        Number parseExpr() {
            Number v = parseTerm();
            while (true) {
                Tok t = peek();
                if (t.kind == Kind.OP && ("+".equals(t.text) || "-".equals(t.text))) {
                    take();
                    Number r = parseTerm();
                    v = apply(t.text, v, r);
                } else {
                    break;
                }
            }
            return v;
        }

        Number parseTerm() {
            Number v = parseUnary();
            while (true) {
                Tok t = peek();
                if (t.kind == Kind.OP && ("*".equals(t.text) || "/".equals(t.text) || "//".equals(t.text))) {
                    take();
                    Number r = parseUnary();
                    v = apply(t.text, v, r);
                } else {
                    break;
                }
            }
            return v;
        }

        Number parseUnary() {
            Tok t = peek();
            if (t.kind == Kind.OP && "-".equals(t.text)) {
                take();
                Number a = parseUnary();
                if (a == null) {
                    throw new Fail();
                }
                return negate(a);
            }
            if (t.kind == Kind.OP && "+".equals(t.text)) {
                take();
                return parseUnary();
            }
            return parsePrimary();
        }

        Number parsePrimary() {
            Tok t = take();
            if (t.kind == Kind.NUM) {
                if (t.text.contains(".")) {
                    return Double.parseDouble(t.text);
                }
                try {
                    return Integer.parseInt(t.text);
                } catch (NumberFormatException e) {
                    return Double.parseDouble(t.text);
                }
            }
            if (t.kind == Kind.NAME) {
                return resolveName(t.text);
            }
            if (t.kind == Kind.LP) {
                Number v = parseExpr();
                Tok close = take();
                if (close.kind != Kind.RP) {
                    throw new Fail();
                }
                return v;
            }
            throw new Fail();
        }

        Number resolveName(String id) {
            Object v = facts == null ? null : facts.get(id);
            if (v == null && derived != null && derived.containsKey(id) && depth < 5) {
                v = ExprEvaluator.eval(derived.get(id), facts, derived, depth + 1);
            }
            if (v instanceof Boolean) {
                throw new Fail();
            }
            if (v instanceof Number n) {
                return n;
            }
            if (v instanceof String s) {
                String t = s.strip();
                if (t.matches("-?\\d+")) {
                    return Integer.parseInt(t);
                }
                if (t.matches("-?\\d+\\.\\d+")) {
                    return Double.parseDouble(t);
                }
            }
            throw new Fail();
        }
    }

    private static Number negate(Number a) {
        if (a instanceof Integer i) {
            return -i;
        }
        return -a.doubleValue();
    }

    private static Number apply(String op, Number a, Number b) {
        if (a == null || b == null) {
            throw new Fail();
        }
        try {
            switch (op) {
                case "+":
                    return add(a, b);
                case "-":
                    return sub(a, b);
                case "*":
                    return mul(a, b);
                case "/":
                    return div(a, b);
                case "//":
                    return floorDiv(a, b);
                default:
                    throw new Fail();
            }
        } catch (ArithmeticException e) {
            throw new Fail();
        }
    }

    private static boolean bothInt(Number a, Number b) {
        return isIntegral(a) && isIntegral(b);
    }

    private static boolean isIntegral(Number n) {
        if (n instanceof Integer || n instanceof Long || n instanceof Short || n instanceof Byte) {
            return true;
        }
        if (n instanceof Double d) {
            return !Double.isNaN(d) && !Double.isInfinite(d) && d == Math.rint(d);
        }
        if (n instanceof Float f) {
            return !Float.isNaN(f) && !Float.isInfinite(f) && f == Math.rint(f);
        }
        return false;
    }

    private static long asLong(Number n) {
        return n.longValue();
    }

    private static Number add(Number a, Number b) {
        if (bothInt(a, b)) {
            return Math.toIntExact(asLong(a) + asLong(b));
        }
        return a.doubleValue() + b.doubleValue();
    }

    private static Number sub(Number a, Number b) {
        if (bothInt(a, b)) {
            return Math.toIntExact(asLong(a) - asLong(b));
        }
        return a.doubleValue() - b.doubleValue();
    }

    private static Number mul(Number a, Number b) {
        if (bothInt(a, b)) {
            return Math.toIntExact(asLong(a) * asLong(b));
        }
        return a.doubleValue() * b.doubleValue();
    }

    private static Number div(Number a, Number b) {
        double den = b.doubleValue();
        if (den == 0.0) {
            throw new Fail();
        }
        return a.doubleValue() / den;
    }

    private static Number floorDiv(Number a, Number b) {
        long den = asLong(b);
        if (den == 0) {
            throw new Fail();
        }
        // Python // floors toward -∞ for ints
        long num = asLong(a);
        long q = num / den;
        long r = num % den;
        if (r != 0 && ((num < 0) ^ (den < 0))) {
            q--;
        }
        return Math.toIntExact(q);
    }

    /** Convenience: evaluate a bare integer word or digit string. */
    public static Integer parseIntWord(String s) {
        if (s == null) {
            return null;
        }
        String t = s.strip().toLowerCase(Locale.ROOT);
        if (t.matches("\\d+")) {
            return Integer.parseInt(t);
        }
        return CmpPhrase.NUM.get(t);
    }
}
