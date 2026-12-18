package com.anland.consumer;

import org.junit.Test;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;

public final class ImeLiftPolicyTest {
    private static final float EPSILON = 0.0001f;
    private static final float MIN_SCALE = 0.25f;

    @Test public void visibleImeShrinksDesktopProportionally() {
        assertEquals(2f / 3f, MainActivity.ImeLiftPolicy.scale(2400, 800, false, false), EPSILON);
        assertEquals(0.5f, MainActivity.ImeLiftPolicy.scale(2400, 1200, false, false), EPSILON);
    }

    @Test public void hiddenImeKeepsFullScale() {
        assertEquals(1f, MainActivity.ImeLiftPolicy.scale(2400, 0, false, false), 0f);
    }

    @Test public void floatingKeyboardNeverLiftsDesktop() {
        assertEquals(1f, MainActivity.ImeLiftPolicy.scale(2400, 800, true, false), 0f);
        assertEquals(1f, MainActivity.ImeLiftPolicy.scale(1080, 540, true, false), 0f);
    }

    @Test public void projectionNeverLiftsDesktop() {
        assertEquals(1f, MainActivity.ImeLiftPolicy.scale(2400, 800, false, true), 0f);
        assertEquals(1f, MainActivity.ImeLiftPolicy.scale(1080, 540, true, true), 0f);
    }

    @Test public void invalidDimensionsKeepFullScale() {
        assertEquals(1f, MainActivity.ImeLiftPolicy.scale(0, 500, false, false), 0f);
        assertEquals(1f, MainActivity.ImeLiftPolicy.scale(-2400, 500, false, false), 0f);
        assertEquals(1f, MainActivity.ImeLiftPolicy.scale(2400, -1, false, false), 0f);
        assertEquals(1f, MainActivity.ImeLiftPolicy.scale(2400, 2400, false, false), 0f);
        assertEquals(1f, MainActivity.ImeLiftPolicy.scale(2400, 3000, false, false), 0f);
    }

    @Test public void extremeHeightsClampToMinimumScale() {
        assertEquals(MIN_SCALE, MainActivity.ImeLiftPolicy.scale(1000, 750, false, false), 0f);
        assertEquals(MIN_SCALE, MainActivity.ImeLiftPolicy.scale(1000, 999, false, false), 0f);
        float huge = MainActivity.ImeLiftPolicy.scale(Integer.MAX_VALUE,
                Integer.MAX_VALUE - 1, false, false);
        assertEquals(MIN_SCALE, huge, 0f);
        assertTrue(Float.isFinite(huge));
        assertEquals(0.5f, MainActivity.ImeLiftPolicy.scale(2, 1, false, false), EPSILON);
    }

    @Test public void rotationUsesCurrentRootHeightAndWidthPivot() {
        float portraitScale = MainActivity.ImeLiftPolicy.scale(2400, 800, false, false);
        float landscapeScale = MainActivity.ImeLiftPolicy.scale(1080, 360, false, false);
        float portraitPivotX = 1080 / 2f;
        float landscapePivotX = 2400 / 2f;

        assertEquals(2f / 3f, portraitScale, EPSILON);
        assertEquals(2f / 3f, landscapeScale, EPSILON);
        assertEquals(540f, portraitPivotX, 0f);
        assertEquals(1200f, landscapePivotX, 0f);
        assertEquals(540f,
                MainActivity.ImeLiftPolicy.unmap(portraitPivotX, portraitPivotX, portraitScale),
                EPSILON);
        assertEquals(1200f,
                MainActivity.ImeLiftPolicy.unmap(landscapePivotX, landscapePivotX, landscapeScale),
                EPSILON);
    }

    @Test public void unmapKeepsCenterAndTopPivotStable() {
        float scale = MainActivity.ImeLiftPolicy.scale(2400, 800, false, false);
        assertEquals(540f, MainActivity.ImeLiftPolicy.unmap(540f, 540f, scale), EPSILON);
        assertEquals(1200f,
                MainActivity.ImeLiftPolicy.unmap(1200f * scale, 0f, scale), EPSILON);
        assertEquals(0f, MainActivity.ImeLiftPolicy.unmap(0f, 0f, scale), EPSILON);
    }

    @Test public void unmapMapsNonCenterTouchBackToLayoutSpace() {
        float scale = MainActivity.ImeLiftPolicy.scale(2400, 800, false, false);
        assertEquals(945f, MainActivity.ImeLiftPolicy.unmap(810f, 540f, scale), EPSILON);
        assertEquals(1500f, MainActivity.ImeLiftPolicy.unmap(1000f, 0f, scale), EPSILON);
        assertEquals(-630f, MainActivity.ImeLiftPolicy.unmap(-240f, 540f, scale), EPSILON);
    }

    @Test public void unmapRoundTripsDisplayedPointsInBothOrientations() {
        float scale = 2f / 3f;
        float portraitPivotX = 540f;
        float landscapePivotX = 1200f;
        float portraitLayoutX = 810f;
        float landscapeLayoutX = 1600f;
        float layoutY = 1500f;
        float displayedPortraitX = portraitPivotX + (portraitLayoutX - portraitPivotX) * scale;
        float displayedLandscapeX = landscapePivotX + (landscapeLayoutX - landscapePivotX) * scale;
        float displayedY = layoutY * scale;

        assertEquals(portraitLayoutX, MainActivity.ImeLiftPolicy.unmap(
                displayedPortraitX, portraitPivotX, scale), EPSILON);
        // Fixed case: 1600 scaled by 2/3 around 1200 is 1466.666748; unmap gives 1600.000122,
        // exactly +1 ulp. The portrait and Y fixed points are exact.
        assertEquals(landscapeLayoutX, MainActivity.ImeLiftPolicy.unmap(
                displayedLandscapeX, landscapePivotX, scale), Math.ulp(landscapeLayoutX));
        assertEquals(layoutY, MainActivity.ImeLiftPolicy.unmap(displayedY, 0f, scale), EPSILON);
    }

    @Test public void unmapIsIdentityForInvalidOrUnitScale() {
        assertEquals(321f, MainActivity.ImeLiftPolicy.unmap(321f, 540f, 1f), 0f);
        assertEquals(321f, MainActivity.ImeLiftPolicy.unmap(321f, 540f, 0f), 0f);
        assertEquals(321f, MainActivity.ImeLiftPolicy.unmap(321f, 540f, -0.5f), 0f);
    }
}
