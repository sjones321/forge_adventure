package forge.app;

import forge.card.mana.ManaAtom;

import java.util.ArrayList;
import java.util.List;

/**
 * Spendable-mana estimate that can fold in net-positive paid mana abilities
 * (Odyssey/Shadowmoor filters, Ridge lands, Signets) without stealing a color
 * the filter does not produce.
 */
final class BattlefieldManaPool {
    private BattlefieldManaPool() {
    }

    /** One filter/signet activation: pay {@code generic} plus {@code colored} masks, add {@code produced}. */
    static final class Filter {
        List<Integer> produced = List.of();
        int generic;
        final List<Integer> colored = new ArrayList<>();
        /** 0-cost mana from the same tapped source, dropped when the filter is used. */
        Integer dropFree;
    }

    static List<Integer> withFilters(List<Integer> free, List<Filter> filters) {
        List<Integer> pool = copy(free);
        if (filters == null) {
            return pool;
        }
        for (Filter filter : filters) {
            if (filter == null || filter.produced == null || filter.produced.isEmpty()) {
                continue;
            }
            List<Integer> trial = copy(pool);
            if (filter.dropFree != null) {
                int idx = indexOf(trial, filter.dropFree);
                if (idx < 0) {
                    continue;
                }
                trial.remove(idx);
            }
            int keep = 0;
            for (Integer mask : filter.produced) {
                if (mask != null) {
                    keep |= mask;
                }
            }
            if (!pay(trial, filter.generic, filter.colored, keep)) {
                continue;
            }
            trial.addAll(filter.produced);
            pool = trial;
        }
        return pool;
    }

    /**
     * Pay colored shards first, then generic. Generic prefers colorless, then colors
     * the filter itself produces, and refuses to spend a foreign color (Forest for Ridge).
     */
    static boolean pay(List<Integer> pool, int generic, List<Integer> colored, int keepColors) {
        if (colored != null) {
            for (Integer need : colored) {
                if (need == null || need == 0) {
                    continue;
                }
                if (!takeColored(pool, need)) {
                    return false;
                }
            }
        }
        for (int i = 0; i < generic; i++) {
            if (!takeGeneric(pool, keepColors)) {
                return false;
            }
        }
        return true;
    }

    private static boolean takeColored(List<Integer> pool, int need) {
        for (int i = 0; i < pool.size(); i++) {
            Integer have = pool.get(i);
            if (have != null && (have & need) != 0) {
                pool.remove(i);
                return true;
            }
        }
        return false;
    }

    private static boolean takeGeneric(List<Integer> pool, int keepColors) {
        int colorless = indexOf(pool, ManaAtom.COLORLESS);
        if (colorless < 0) {
            colorless = indexMatching(pool, mask -> mask != null && mask == 0);
        }
        if (colorless >= 0) {
            pool.remove(colorless);
            return true;
        }
        if (keepColors != 0) {
            int same = indexMatching(pool, mask -> mask != null && (mask & keepColors) != 0);
            if (same >= 0) {
                pool.remove(same);
                return true;
            }
        }
        return false;
    }

    private static int indexOf(List<Integer> pool, Integer value) {
        for (int i = 0; i < pool.size(); i++) {
            if (value.equals(pool.get(i))) {
                return i;
            }
        }
        return -1;
    }

    private static int indexMatching(List<Integer> pool, java.util.function.Predicate<Integer> pred) {
        for (int i = 0; i < pool.size(); i++) {
            if (pred.test(pool.get(i))) {
                return i;
            }
        }
        return -1;
    }

    private static List<Integer> copy(List<Integer> src) {
        List<Integer> copy = new ArrayList<>();
        if (src == null) {
            return copy;
        }
        for (Integer m : src) {
            if (m != null) {
                copy.add(m);
            }
        }
        return copy;
    }
}
