package forge.app;

import org.testng.Assert;
import org.testng.annotations.AfterMethod;
import org.testng.annotations.Test;

import java.util.ArrayList;
import java.util.List;

/**
 * Headless check that crowded land / artifact / enchantment rows shrink and wrap
 * instead of stacking unique fronts on top of each other (Steve's #1 board mess).
 */
public class BattlefieldBoardLayoutTest {

    @AfterMethod
    public void restoreFocus() {
        BattlefieldLayout.clearBoardFocus();
    }

    @Test
    public void crowdedOpponentAePilesDoNotOverlap() {
        assertNoFrontOverlap(BattlefieldLayout.Side.OPPONENT, 1400f, 788f, 10, 8);
        assertNoFrontOverlap(BattlefieldLayout.Side.OPPONENT, 1280f, 720f, 12, 10);
    }

    @Test
    public void crowdedYourAePilesDoNotOverlap() {
        assertNoFrontOverlap(BattlefieldLayout.Side.YOU, 1400f, 788f, 10, 8);
        assertNoFrontOverlap(BattlefieldLayout.Side.YOU, 960f, 540f, 8, 6);
    }

    @Test
    public void crowdedOpponentLandsDoNotOverlap() {
        assertNoLandOverlap(BattlefieldLayout.Side.OPPONENT, 1400f, 788f, 12);
        assertNoLandOverlap(BattlefieldLayout.Side.OPPONENT, 1280f, 720f, 14);
    }

    @Test
    public void crowdedYourLandsDoNotOverlap() {
        assertNoLandOverlap(BattlefieldLayout.Side.YOU, 1400f, 788f, 12);
        assertNoLandOverlap(BattlefieldLayout.Side.YOU, 960f, 540f, 10);
    }

    @Test
    public void aeAndLandsStayInSeparateHorizontalBands() {
        float w = 1400f;
        float h = 788f;
        BattlefieldLayout.Side side = BattlefieldLayout.Side.OPPONENT;
        float lifeRight = w * 0.5f + BattlefieldLayout.CLUSTER_LIFE_W * 0.5f;
        float landLeft = 80f;
        float landRight = lifeRight - 16f;
        int landPiles = 12;
        int aePiles = 8;
        BattlefieldLayout.FieldBox ae = BattlefieldLayout.aePocket(
                w, h, side, lifeRight, aePiles, landPiles, landLeft, landRight);
        List<HandLayout.Pose> lands = landFronts(w, h, side, landPiles, landLeft, landRight);
        List<HandLayout.Pose> arts = aeFronts(w, h, side, aePiles, ae);
        for (HandLayout.Pose land : lands) {
            for (HandLayout.Pose art : arts) {
                Assert.assertFalse(BattlefieldLayout.tilesOverlap(land, art, 2f),
                        "land and A/E overlap: land=(" + land.cx + "," + land.cy + ") ae=("
                                + art.cx + "," + art.cy + ")");
            }
        }
    }

    @Test
    public void splitFlipMovesDivider() {
        BattlefieldLayout.clearBoardFocus();
        float mid = BattlefieldLayout.dividerY(1000f);
        BattlefieldLayout.setSplitFocus(true);
        float youBig = BattlefieldLayout.dividerY(1000f);
        BattlefieldLayout.setSplitFocus(false);
        float oppBig = BattlefieldLayout.dividerY(1000f);
        Assert.assertTrue(youBig < mid, "you-big should give him more of the window");
        Assert.assertTrue(oppBig > mid, "opp-big should give the opponent more of the window");
        Assert.assertTrue(BattlefieldLayout.youBoardBig() == false);
        BattlefieldLayout.setSplitFocus(true);
        Assert.assertTrue(BattlefieldLayout.youBoardBig());
    }

    @Test
    public void soloSideFillsWindow() {
        BattlefieldLayout.setSoloSide(BattlefieldLayout.Side.YOU);
        Assert.assertEquals(BattlefieldLayout.dividerY(800f), 798f, 0.01f);
        BattlefieldLayout.setSoloSide(BattlefieldLayout.Side.OPPONENT);
        Assert.assertEquals(BattlefieldLayout.dividerY(800f), 2f, 0.01f);
    }

    private static void assertNoFrontOverlap(BattlefieldLayout.Side side, float w, float h,
                                             int landPiles, int aePiles) {
        float lifeRight = w * 0.5f + BattlefieldLayout.CLUSTER_LIFE_W * 0.5f;
        float landLeft = 80f;
        float landRight = Math.max(landLeft + 120f, lifeRight - 16f);
        BattlefieldLayout.FieldBox ae = BattlefieldLayout.aePocket(
                w, h, side, lifeRight, aePiles, landPiles, landLeft, landRight);
        List<HandLayout.Pose> arts = aeFronts(w, h, side, aePiles, ae);
        Assert.assertEquals(arts.size(), aePiles);
        for (int i = 0; i < arts.size(); i++) {
            for (int j = i + 1; j < arts.size(); j++) {
                Assert.assertFalse(BattlefieldLayout.tilesOverlap(arts.get(i), arts.get(j), 2f),
                        side + " A/E fronts " + i + " and " + j + " overlap at " + w + "x" + h
                                + " a=(" + arts.get(i).cx + "," + arts.get(i).cy + " "
                                + arts.get(i).w + "x" + arts.get(i).h + ") b=("
                                + arts.get(j).cx + "," + arts.get(j).cy + " "
                                + arts.get(j).w + "x" + arts.get(j).h + ")");
            }
        }
    }

    private static void assertNoLandOverlap(BattlefieldLayout.Side side, float w, float h, int piles) {
        float landLeft = 80f;
        float landRight = w * 0.5f - 20f;
        float laneW = landRight - landLeft;
        float laneH = BattlefieldLayout.landBlockHeight(
                piles, laneW, BattlefieldLayout.landTileWidth(h), BattlefieldLayout.landTileHeight(h));
        float laneCy = side == BattlefieldLayout.Side.OPPONENT
                ? h - 80f - laneH * 0.5f
                : 120f + laneH * 0.5f;
        List<HandLayout.Pose> lands = new ArrayList<>();
        for (int i = 0; i < piles; i++) {
            lands.add(BattlefieldLayout.landPile(
                    w, h, side, i, piles, 0, 1, false, landLeft, landRight, laneCy, laneH));
        }
        for (int i = 0; i < lands.size(); i++) {
            for (int j = i + 1; j < lands.size(); j++) {
                // Unique fronts may share a title-bar sliver, not the art crop.
                Assert.assertFalse(BattlefieldLayout.tilesOverlap(lands.get(i), lands.get(j), 12f),
                        side + " land fronts " + i + " and " + j + " overlap at " + w + "x" + h);
            }
        }
    }

    private static List<HandLayout.Pose> aeFronts(float w, float h, BattlefieldLayout.Side side,
                                                   int piles, BattlefieldLayout.FieldBox box) {
        List<HandLayout.Pose> out = new ArrayList<>();
        for (int i = 0; i < piles; i++) {
            out.add(BattlefieldLayout.aeTileInPocket(w, h, side, i, piles, 0, 1, false, box));
        }
        return out;
    }

    private static List<HandLayout.Pose> landFronts(float w, float h, BattlefieldLayout.Side side,
                                                     int piles, float left, float right) {
        float laneW = Math.max(40f, right - left);
        float laneH = BattlefieldLayout.landBlockHeight(
                piles, laneW, BattlefieldLayout.landTileWidth(h), BattlefieldLayout.landTileHeight(h));
        float laneCy = side == BattlefieldLayout.Side.OPPONENT
                ? h - 80f - laneH * 0.5f
                : 120f + laneH * 0.5f;
        List<HandLayout.Pose> out = new ArrayList<>();
        for (int i = 0; i < piles; i++) {
            out.add(BattlefieldLayout.landPile(
                    w, h, side, i, piles, 0, 1, false, left, right, laneCy, laneH));
        }
        return out;
    }
}
