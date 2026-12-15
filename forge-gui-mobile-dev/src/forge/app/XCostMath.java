package forge.app;

import forge.card.mana.ManaAtom;
import forge.card.mana.ManaCost;
import forge.card.mana.ManaCostShard;

import java.util.ArrayList;
import java.util.List;

/**
 * Pure helpers for BattlefieldLive X announcement: how much X the open mana can
 * fund, and how much to hold back for a counterspell.
 * <p>{@code mana} is one color bitmask per spendable mana (from
 * {@code BattlefieldLive.spendableMana}), not numeric amounts. Summing masks
 * would turn three Mountains into "24 mana".
 */
final class XCostMath {
    private XCostMath() {
    }

    static boolean hasManaX(ManaCost cost) {
        return cost != null && !cost.isNoCost() && cost.countX() > 0;
    }

    /**
     * Largest X payable from {@code mana} after paying the non-X portion of {@code cost}.
     */
    static int maxSpendableOnX(List<Integer> mana, ManaCost cost) {
        if (!hasManaX(cost) || mana == null || mana.isEmpty()) {
            return 0;
        }
        Integer leftover = leftoverAfterPaying(mana, cost, true);
        return leftover == null ? 0 : leftover;
    }

    /** Pay {@code maxPay} minus a reserved counterspell cost. */
    static int holdBack(int maxPay, int reserve) {
        if (maxPay <= 0) {
            return 0;
        }
        if (reserve <= 0) {
            return maxPay;
        }
        return Math.max(0, maxPay - reserve);
    }

    /**
     * Largest X for {@code spellCost} that still leaves enough open mana to pay {@code reserved}.
     * @return null when the reserved cost cannot be covered at all
     */
    static Integer maxIfAlsoReserved(List<Integer> mana, ManaCost spellCost, ManaCost reserved) {
        if (mana == null || mana.isEmpty() || reserved == null || reserved.isNoCost()) {
            return null;
        }
        // Pay the reserve first (must succeed), then see what remains for the spell / X.
        Integer afterReserve = leftoverAfterPaying(mana, reserved, false);
        if (afterReserve == null) {
            return null;
        }
        if (spellCost == null || spellCost.isNoCost()) {
            return afterReserve;
        }
        // Rebuild the leftover pool by simulating reserve payment, then pay the spell.
        List<Integer> remaining = copyPool(mana);
        if (!payCost(remaining, reserved, false)) {
            return null;
        }
        if (!hasManaX(spellCost)) {
            return payCost(remaining, spellCost, false) ? 0 : null;
        }
        Integer leftover = leftoverAfterPaying(remaining, spellCost, true);
        return leftover;
    }

    /** True when {@code mana} can pay {@code cost} with no leftover requirement. */
    static boolean canPay(List<Integer> mana, ManaCost cost) {
        return leftoverAfterPaying(mana, cost, false) != null;
    }

    /**
     * How many mana remain after paying {@code cost}.
     * @param skipX when true, X shards are ignored (caller wants leftover for X)
     * @return null if the cost cannot be paid
     */
    private static Integer leftoverAfterPaying(List<Integer> mana, ManaCost cost, boolean skipX) {
        List<Integer> remaining = copyPool(mana);
        if (!payCost(remaining, cost, skipX)) {
            return null;
        }
        return remaining.size();
    }

    private static boolean payCost(List<Integer> remaining, ManaCost cost, boolean skipX) {
        if (cost == null || cost.isNoCost()) {
            return true;
        }
        // Colored / special shards first (most restrictive), then generic.
        List<ManaCostShard> colored = new ArrayList<>();
        int generic = cost.getGenericCost();
        for (ManaCostShard shard : cost) {
            if (shard == null || shard == ManaCostShard.X) {
                if (shard == ManaCostShard.X && !skipX) {
                    // Treating bare X as unpayable here — callers that need X use skipX=true.
                    return false;
                }
                continue;
            }
            if (shard == ManaCostShard.GENERIC) {
                generic++;
                continue;
            }
            colored.add(shard);
        }
        // Pay restrictive shards first (fewest matching sources).
        colored.sort((a, b) -> Integer.compare(matchCount(remaining, a), matchCount(remaining, b)));
        for (ManaCostShard shard : colored) {
            if (!takeMatching(remaining, shard)) {
                return false;
            }
        }
        for (int i = 0; i < generic; i++) {
            if (remaining.isEmpty()) {
                return false;
            }
            remaining.remove(remaining.size() - 1);
        }
        return true;
    }

    private static int matchCount(List<Integer> pool, ManaCostShard shard) {
        int n = 0;
        for (Integer mask : pool) {
            if (mask != null && shard.canBePaidWithManaOfColor(mask.byteValue())) {
                n++;
            }
        }
        return n;
    }

    private static boolean takeMatching(List<Integer> pool, ManaCostShard shard) {
        for (int i = 0; i < pool.size(); i++) {
            Integer mask = pool.get(i);
            if (mask != null && shard.canBePaidWithManaOfColor(mask.byteValue())) {
                pool.remove(i);
                return true;
            }
        }
        return false;
    }

    private static List<Integer> copyPool(List<Integer> mana) {
        List<Integer> copy = new ArrayList<>(mana.size());
        for (Integer m : mana) {
            if (m != null && m != 0) {
                copy.add(m);
            }
        }
        return copy;
    }

    /** Test helper: N colorless mana entries. */
    static List<Integer> colorless(int amount) {
        List<Integer> list = new ArrayList<>(Math.max(0, amount));
        for (int i = 0; i < amount; i++) {
            list.add(ManaAtom.COLORLESS);
        }
        return list;
    }
}
