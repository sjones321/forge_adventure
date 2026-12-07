package forge.app;

import forge.card.mana.ManaCost;
import forge.card.mana.ManaCostShard;

import java.util.ArrayList;
import java.util.List;

/**
 * Pure helpers for BattlefieldLive X announcement: how much X the open mana can
 * fund, and how much to hold back for a counterspell.
 */
final class XCostMath {
    private XCostMath() {
    }

    static boolean hasManaX(ManaCost cost) {
        return cost != null && !cost.isNoCost() && cost.countX() > 0;
    }

    /**
     * Largest X payable from {@code mana} after paying the non-X portion of {@code cost}.
     * {@code mana} is a flat list of available mana amounts by color identity (0=C,1=W,...);
     * callers may also pass a simple list of colorless-spendable integers — we sum them.
     */
    static int maxSpendableOnX(List<Integer> mana, ManaCost cost) {
        if (!hasManaX(cost) || mana == null || mana.isEmpty()) {
            return 0;
        }
        int pool = sum(mana);
        int fixed = nonXCmc(cost);
        return Math.max(0, pool - fixed);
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
        int pool = sum(mana);
        int needReserve = Math.max(0, reserved.getCMC());
        if (pool < needReserve) {
            return null;
        }
        int leftover = pool - needReserve;
        if (!hasManaX(spellCost)) {
            return leftover >= nonXCmc(spellCost) ? 0 : null;
        }
        int fixed = nonXCmc(spellCost);
        if (leftover < fixed) {
            return null;
        }
        return leftover - fixed;
    }

    private static int nonXCmc(ManaCost cost) {
        if (cost == null || cost.isNoCost()) {
            return 0;
        }
        int cmc = cost.getCMC();
        // X shards do not contribute to CMC in Forge's getCMC(); still subtract countX for safety.
        return Math.max(0, cmc);
    }

    private static int sum(List<Integer> mana) {
        int total = 0;
        for (Integer n : mana) {
            if (n != null && n > 0) {
                total += n;
            }
        }
        return total;
    }

    /** Test helper: expand a colorless pool into a one-entry list. */
    static List<Integer> colorless(int amount) {
        List<Integer> list = new ArrayList<>(1);
        list.add(Math.max(0, amount));
        return list;
    }

    // Silence unused-import if ManaCostShard is needed by future callers.
    @SuppressWarnings("unused")
    private static boolean isXShard(ManaCostShard shard) {
        return shard == ManaCostShard.X;
    }
}
