package forge.app;

import static org.testng.Assert.assertEquals;
import static org.testng.Assert.assertFalse;
import static org.testng.Assert.assertTrue;

import forge.card.mana.ManaAtom;
import forge.card.mana.ManaCost;

import java.util.ArrayList;
import java.util.List;

import org.testng.annotations.Test;

@Test
public class BattlefieldManaPoolTest {

    @Test
    public void ridgePlusPlainsPaysBlackRed() {
        List<Integer> plains = List.of(ManaAtom.COLORLESS);
        List<Integer> pool = BattlefieldManaPool.withFilters(plains, List.of(ridge()));
        assertEquals(pool.size(), 2);
        assertTrue(XCostMath.canPay(pool, new ManaCost("B R")));
        assertFalse(XCostMath.canPay(plains, new ManaCost("B R")));
    }

    @Test
    public void ridgeAloneCannotPay() {
        List<Integer> pool = BattlefieldManaPool.withFilters(List.of(), List.of(ridge()));
        assertTrue(pool.isEmpty());
        assertFalse(XCostMath.canPay(pool, new ManaCost("B R")));
    }

    @Test
    public void forestPlusRidgeKeepsGreenInsteadOfStealing() {
        List<Integer> forest = List.of(ManaAtom.GREEN);
        List<Integer> pool = BattlefieldManaPool.withFilters(forest, List.of(ridge()));
        assertEquals(pool, forest);
        assertTrue(XCostMath.canPay(pool, new ManaCost("G")));
        assertFalse(XCostMath.canPay(pool, new ManaCost("B R")));
    }

    @Test
    public void swampPaysRidgeFilterForBlackRed() {
        List<Integer> swamp = List.of(ManaAtom.BLACK);
        List<Integer> pool = BattlefieldManaPool.withFilters(swamp, List.of(ridge()));
        assertEquals(pool.size(), 2);
        assertTrue(XCostMath.canPay(pool, new ManaCost("B R")));
    }

    @Test
    public void signetMatchesRidgePattern() {
        List<Integer> pool = BattlefieldManaPool.withFilters(List.of(ManaAtom.COLORLESS), List.of(ridge()));
        assertTrue(XCostMath.canPay(pool, new ManaCost("B R")));
    }

    @Test
    public void gravenCairnsUsesHybridCostWhenSwampCanPay() {
        BattlefieldManaPool.Filter cairns = new BattlefieldManaPool.Filter();
        cairns.produced = List.of(ManaAtom.BLACK | ManaAtom.RED, ManaAtom.BLACK | ManaAtom.RED);
        cairns.colored.add(ManaAtom.BLACK | ManaAtom.RED);
        cairns.dropFree = ManaAtom.COLORLESS;
        List<Integer> free = new ArrayList<>();
        free.add(ManaAtom.COLORLESS);
        free.add(ManaAtom.BLACK);
        List<Integer> pool = BattlefieldManaPool.withFilters(free, List.of(cairns));
        assertEquals(pool.size(), 2);
        assertTrue(XCostMath.canPay(pool, new ManaCost("B R")));
    }

    @Test
    public void gravenCairnsAloneStaysColorless() {
        BattlefieldManaPool.Filter cairns = new BattlefieldManaPool.Filter();
        cairns.produced = List.of(ManaAtom.BLACK | ManaAtom.RED, ManaAtom.BLACK | ManaAtom.RED);
        cairns.colored.add(ManaAtom.BLACK | ManaAtom.RED);
        cairns.dropFree = ManaAtom.COLORLESS;
        List<Integer> pool = BattlefieldManaPool.withFilters(List.of(ManaAtom.COLORLESS), List.of(cairns));
        assertEquals(pool, List.of(ManaAtom.COLORLESS));
    }

    private static BattlefieldManaPool.Filter ridge() {
        BattlefieldManaPool.Filter ridge = new BattlefieldManaPool.Filter();
        ridge.produced = List.of(ManaAtom.BLACK, ManaAtom.RED);
        ridge.generic = 1;
        return ridge;
    }
}
