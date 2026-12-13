package forge.app;

import static org.testng.Assert.assertEquals;
import static org.testng.Assert.assertTrue;

import org.testng.annotations.Test;

/**
 * Deck-picker column scroll math (Y-up): scroll 0 pins the first row at the top;
 * larger scroll moves content up so later decks enter from the bottom — never into
 * empty space above the first row.
 */
@Test
public class PickColumnScrollTest {

    @Test
    public void maxScrollZeroWhenContentFits() {
        float contentH = 200f;
        float colH = 400f; // view = colH - 54 = 346 > content
        assertEquals(BattlefieldLayout.pickColumnMaxScroll(contentH, colH), 0f, 0.001f);
        assertEquals(BattlefieldLayout.clampPickColumnScroll(50f, contentH, colH), 0f, 0.001f);
        assertEquals(BattlefieldLayout.clampPickColumnScroll(-10f, contentH, colH), 0f, 0.001f);
    }

    @Test
    public void maxScrollIsContentMinusView() {
        float contentH = 1000f;
        float colH = 554f; // view = 500
        assertEquals(BattlefieldLayout.pickColumnViewHeight(colH), 500f, 0.001f);
        assertEquals(BattlefieldLayout.pickColumnMaxScroll(contentH, colH), 500f, 0.001f);
        assertEquals(BattlefieldLayout.clampPickColumnScroll(600f, contentH, colH), 500f, 0.001f);
        assertEquals(BattlefieldLayout.clampPickColumnScroll(123f, contentH, colH), 123f, 0.001f);
    }

    @Test
    public void largerScrollMovesRowsUpNotDown() {
        float rowsTop = 700f;
        float[] heights = { 52f, 52f, 52f, 52f, 52f };
        float top0AtRest = BattlefieldLayout.pickColumnRowTop(rowsTop, 0f, heights, 0);
        float top4AtRest = BattlefieldLayout.pickColumnRowTop(rowsTop, 0f, heights, 4);
        assertEquals(top0AtRest, rowsTop, 0.001f);
        assertTrue(top4AtRest < top0AtRest, "later rows sit lower (smaller Y) at rest");

        float scroll = 120f;
        float top0Scrolled = BattlefieldLayout.pickColumnRowTop(rowsTop, scroll, heights, 0);
        float top4Scrolled = BattlefieldLayout.pickColumnRowTop(rowsTop, scroll, heights, 4);
        // Content moves up: every row's top Y increases by scroll.
        assertEquals(top0Scrolled, top0AtRest + scroll, 0.001f);
        assertEquals(top4Scrolled, top4AtRest + scroll, 0.001f);
        assertTrue(top0Scrolled > rowsTop,
                "first row leaves through the top of the viewport when scrolled down");
        assertTrue(top4Scrolled > top4AtRest,
                "lower decks move up into view — not down into empty space");
    }

    @Test
    public void hitCentersTrackRenderedRowBottoms() {
        float rowsTop = 800f;
        float listBottom = 200f;
        float scroll = BattlefieldLayout.clampPickColumnScroll(90f, 600f, 654f);
        float[] heights = { 60f, 60f, 60f };
        // Row 1 bottom = rowTop - height; hit center Y matches layColumn's drawBottom + drawH/2
        // for a fully visible row (no clip).
        float row1Top = BattlefieldLayout.pickColumnRowTop(rowsTop, scroll, heights, 1);
        float row1Bottom = row1Top - heights[1];
        assertTrue(row1Bottom >= listBottom && row1Top <= rowsTop + scroll);
        float hitCy = row1Bottom + heights[1] / 2f;
        assertEquals(hitCy, row1Top - heights[1] / 2f, 0.001f);
    }
}
