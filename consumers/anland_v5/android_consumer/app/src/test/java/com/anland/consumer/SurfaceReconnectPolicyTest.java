package com.anland.consumer;

import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import org.junit.Test;

public class SurfaceReconnectPolicyTest {
    // Defaults: local surface, epoch 3 connected at 1080x1920 format 1, transport live, no cooldown.
    private static boolean reconnect(boolean extended, int connEpoch, int curEpoch,
            int connW, int connH, int connFmt, int w, int h, int fmt,
            boolean live, boolean cooldown) {
        return MainActivity.SurfaceChangePolicy.shouldReconnect(extended, connEpoch, curEpoch,
                connW, connH, connFmt, w, h, fmt, live, cooldown);
    }

    private static boolean local(int w, int h, int fmt, boolean live, boolean cooldown) {
        return reconnect(false, 3, 3, 1080, 1920, 1, w, h, fmt, live, cooldown);
    }

    @Test
    public void rapidABARestoredSize_queuedTaskIsSkippedEvenAfterCooldown() {
        // Task queued for B runs after view returned to connected A.
        assertFalse(local(1080, 1920, 1, true, false));
        assertFalse(local(1080, 1920, 1, true, true));
    }

    @Test
    public void sizeChange_reconnectsRegardlessOfCooldown() {
        assertTrue(local(1920, 1080, 1, true, true));
        assertTrue(local(1920, 1080, 1, true, false));
    }

    @Test
    public void sameSizeFormatChange_reconnectsInsideCooldown() {
        assertTrue(local(1080, 1920, 2, true, true));
    }

    @Test
    public void sameSizeNewSurface_reconnectsInsideCooldown() {
        assertTrue(reconnect(false, 3, 4, 1080, 1920, 1, 1080, 1920, 1, true, true));
        assertTrue(reconnect(false, 0, 4, 1080, 1920, 1, 1080, 1920, 1, true, true));
        assertTrue(reconnect(false, 3, 0, 1080, 1920, 1, 1080, 1920, 1, true, true));
    }

    @Test
    public void notConnected_reconnects() {
        assertTrue(reconnect(false, 0, 3, 0, 0, 1, 1080, 1920, 1, true, true));
    }

    @Test
    public void deadTransportSameState_reconnectsAfterCooldownOnly() {
        assertTrue(local(1080, 1920, 1, false, false));
        assertFalse(local(1080, 1920, 1, false, true));
    }

    @Test
    public void extendedDesktop_keepsSameSizeSkipAndReconnectsOnChange() {
        assertFalse(reconnect(true, 0, 0, 1080, 1920, 1, 1080, 1920, 1, false, false));
        assertTrue(reconnect(true, 0, 0, 1080, 1920, 1, 1920, 1080, 1, true, true));
        assertTrue(reconnect(true, 0, 0, 0, 0, 1, 1080, 1920, 1, true, true));
    }

    @Test
    public void invalidSizes_reconnect() {
        assertTrue(reconnect(false, 3, 3, 0, 1920, 1, 0, 1920, 1, true, true));
        assertTrue(reconnect(false, 3, 3, -1, 1920, 1, -1, 1920, 1, true, true));
        assertTrue(local(0, 1920, 1, true, true));
    }
}
