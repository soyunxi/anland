package com.anland.consumer;

import android.view.InputDevice;
import android.view.KeyEvent;
import android.view.MotionEvent;

import org.json.JSONObject;
import org.junit.Test;

import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

import static org.junit.Assert.*;

public class FclControllerTest {

    private static JSONObject loadAssetJson(String filename) throws Exception {
        Path p = Paths.get("src/main/assets/fcl_controllers", filename);
        if (!Files.isRegularFile(p)) {
            p = Paths.get("app/src/main/assets/fcl_controllers", filename);
        }
        byte[] bytes = Files.readAllBytes(p);
        return new JSONObject(new String(bytes, StandardCharsets.UTF_8));
    }

    @Test
    public void parsesBundledDefaultControllers() throws Exception {
        FclController land = FclController.parse(loadAssetJson("00000000.json"));
        assertEquals("00000000", land.id);
        assertEquals("Default", land.name);
        assertFalse(land.buttonStyles.isEmpty());
        assertFalse(land.directionStyles.isEmpty());
        assertFalse(land.viewGroups.isEmpty());

        FclController port = FclController.parse(loadAssetJson("00000001.json"));
        assertEquals("00000001", port.id);
        assertFalse(port.viewGroups.isEmpty());

        FclController fullKb = FclController.parse(loadAssetJson("899a1e2b.json"));
        assertEquals("899a1e2b", fullKb.id);
        assertTrue(fullKb.viewGroups.size() > 1);
    }

    @Test
    public void computesPercentageAndAbsoluteSizingAndPositioning() {
        FclController.BaseInfo pct = new FclController.BaseInfo(
                "ALWAYS", 500, 250, "PERCENTAGE", 50, 50,
                new FclController.PercentageSize("SCREEN_HEIGHT", 100),
                new FclController.PercentageSize("SCREEN_WIDTH", 200));
        assertEquals(100, pct.widthPx(2000, 1000, 2f));
        assertEquals(400, pct.heightPx(2000, 1000, 2f));
        assertEquals(950, pct.xPx(2000, 100));
        assertEquals(150, pct.yPx(1000, 400));

        FclController.BaseInfo abs = new FclController.BaseInfo(
                "ALWAYS", 0, 1000, "ABSOLUTE", 40, 60,
                new FclController.PercentageSize("SCREEN_WIDTH", 0),
                new FclController.PercentageSize("SCREEN_HEIGHT", 0));
        assertEquals(100, abs.widthPx(2000, 1000, 2.5f));
        assertEquals(150, abs.heightPx(2000, 1000, 2.5f));
        assertEquals(0, abs.xPx(2000, 100));
        assertEquals(850, abs.yPx(1000, 150));
    }

    @Test
    public void createsAndFindsNewButtonJson() throws Exception {
        JSONObject root = loadAssetJson("00000000.json");
        FclController ctrl = FclController.parse(root);
        JSONObject group = ctrl.firstEditableGroupJson();
        assertNotNull(group);

        JSONObject btn = FclController.newButtonJson("Jump");
        String newId = btn.getString("id");
        group.getJSONObject("viewData").getJSONArray("buttonList").put(btn);

        FclController reparsed = FclController.parse(root);
        JSONObject found = reparsed.findControlJson(newId);
        assertNotNull(found);
        assertEquals("Jump", found.getString("text"));
    }

    @Test
    public void keycodeLabelsResolveKeyboardAndMouseCodes() {
        assertEquals("W", FclControllerView.keycodeLabel(17));
        assertEquals("SPACE", FclControllerView.keycodeLabel(57));
        assertEquals("鼠标左键", FclControllerView.keycodeLabel(FclControllerView.FCL_MOUSE_LEFT));
        assertEquals("滚轮上", FclControllerView.keycodeLabel(FclControllerView.FCL_MOUSE_SCROLL_UP));
    }

    @Test
    public void distinguishesNonTouchscreenSourcesAndTools() {
        assertFalse(FclControllerView.isNonTouchscreenSource(
                InputDevice.SOURCE_TOUCHSCREEN, MotionEvent.TOOL_TYPE_FINGER));
        assertFalse(FclControllerView.isNonTouchscreenSource(
                0, MotionEvent.TOOL_TYPE_UNKNOWN));
        assertTrue(FclControllerView.isNonTouchscreenSource(
                InputDevice.SOURCE_MOUSE, MotionEvent.TOOL_TYPE_MOUSE));
        assertTrue(FclControllerView.isNonTouchscreenSource(
                InputDevice.SOURCE_MOUSE, MotionEvent.TOOL_TYPE_FINGER));
        assertTrue(FclControllerView.isNonTouchscreenSource(
                InputDevice.SOURCE_TOUCHPAD, MotionEvent.TOOL_TYPE_FINGER));
        assertTrue(FclControllerView.isNonTouchscreenSource(
                InputDevice.SOURCE_TOUCHSCREEN, MotionEvent.TOOL_TYPE_STYLUS));
        assertTrue(FclControllerView.isNonTouchscreenSource(
                InputDevice.SOURCE_TOUCHSCREEN, MotionEvent.TOOL_TYPE_ERASER));
        assertTrue(FclControllerView.isNonTouchscreenSource(
                InputDevice.SOURCE_TOUCHSCREEN, MotionEvent.TOOL_TYPE_MOUSE));
    }

    @Test
    public void cancelEventsAlwaysHandledBeforeNonTouchscreenFilter() {
        assertTrue(FclControllerView.shouldHandleTouchEvent(MotionEvent.ACTION_CANCEL, true));
        assertTrue(FclControllerView.shouldHandleTouchEvent(MotionEvent.ACTION_CANCEL, false));
        assertFalse(FclControllerView.shouldHandleTouchEvent(MotionEvent.ACTION_DOWN, true));
        assertFalse(FclControllerView.shouldHandleTouchEvent(MotionEvent.ACTION_MOVE, true));
        assertTrue(FclControllerView.shouldHandleTouchEvent(MotionEvent.ACTION_DOWN, false));
    }

    @Test
    public void surfaceCancelMetadataNeverLeaksMouseOrStylusSource() {
        assertFalse(FclControllerView.canUseCancelEventMetadata(
                true, InputDevice.SOURCE_MOUSE, true));
        assertFalse(FclControllerView.canUseCancelEventMetadata(
                false, InputDevice.SOURCE_TOUCHSCREEN, false));
        assertFalse(FclControllerView.canUseCancelEventMetadata(
                true, 0, false));
        assertTrue(FclControllerView.canUseCancelEventMetadata(
                true, InputDevice.SOURCE_TOUCHSCREEN, false));

        assertEquals(InputDevice.SOURCE_TOUCHSCREEN,
                FclControllerView.resolveSurfaceCancelSource(
                        InputDevice.SOURCE_TOUCHSCREEN, InputDevice.SOURCE_MOUSE, false));
        assertEquals(InputDevice.SOURCE_TOUCHSCREEN,
                FclControllerView.resolveSurfaceCancelSource(
                        InputDevice.SOURCE_MOUSE, InputDevice.SOURCE_MOUSE, false));
        assertEquals(InputDevice.SOURCE_TOUCHSCREEN,
                FclControllerView.resolveSurfaceCancelSource(
                        0, InputDevice.SOURCE_MOUSE, true));
        assertEquals(InputDevice.SOURCE_TOUCHSCREEN,
                FclControllerView.resolveSurfaceCancelSource(
                        0, InputDevice.SOURCE_TOUCHSCREEN, true));

        assertEquals(MotionEvent.TOOL_TYPE_FINGER,
                FclControllerView.resolveSurfaceCancelToolType(MotionEvent.TOOL_TYPE_MOUSE));
        assertEquals(MotionEvent.TOOL_TYPE_FINGER,
                FclControllerView.resolveSurfaceCancelToolType(MotionEvent.TOOL_TYPE_STYLUS));
        assertEquals(MotionEvent.TOOL_TYPE_FINGER,
                FclControllerView.resolveSurfaceCancelToolType(MotionEvent.TOOL_TYPE_ERASER));
        assertEquals(MotionEvent.TOOL_TYPE_FINGER,
                FclControllerView.resolveSurfaceCancelToolType(MotionEvent.TOOL_TYPE_FINGER));
    }

    @Test
    public void buttonActionDownStopsWhenPointerRemovedOrHiddenByGroupToggle() {
        assertTrue(FclControllerView.isControlStillHoldingPointer(3, 3, true));
        assertFalse(FclControllerView.isControlStillHoldingPointer(3, null, false));
        assertFalse(FclControllerView.isControlStillHoldingPointer(3, null, true));
        assertFalse(FclControllerView.isControlStillHoldingPointer(3, 4, true));
        assertFalse(FclControllerView.isControlStillHoldingPointer(null, null, false));
        assertTrue(FclControllerView.isControlStillHoldingPointer(null, null, true));
    }

    @Test
    public void exitEditModePromptRequiresEditModeAttachedAndNoOpenDialog() {
        assertTrue(FclControllerView.canPromptExitEditMode(true, true, false));
        assertFalse(FclControllerView.canPromptExitEditMode(true, true, true));
        assertFalse(FclControllerView.canPromptExitEditMode(false, true, false));
        assertFalse(FclControllerView.canPromptExitEditMode(true, false, false));
    }

    @Test
    public void projectionDimUnlockRestoresCurrentOrientationControllerAndVisibility() {
        // Reload needed after orientation change, cold start while locked, or deferred forceReload
        assertTrue(MainActivity.FclPolicy.shouldReloadFclController(false, false, null, "00000001"));
        assertTrue(MainActivity.FclPolicy.shouldReloadFclController(false, false, "00000000", "00000001"));
        assertTrue(MainActivity.FclPolicy.shouldReloadFclController(false, true, "00000000", "00000000"));
        assertFalse(MainActivity.FclPolicy.shouldReloadFclController(false, false, "00000001", "00000001"));

        // Do not drop edit request while dim-locked or immersive in FCL mode
        assertFalse(MainActivity.FclPolicy.shouldConsumeFclEditRequest(true, true, false, true));
        assertFalse(MainActivity.FclPolicy.shouldConsumeFclEditRequest(true, true, true, false));
        assertTrue(MainActivity.FclPolicy.shouldConsumeFclEditRequest(true, true, false, false));
        assertTrue(MainActivity.FclPolicy.shouldConsumeFclEditRequest(true, false, false, true));

        // Visibility restored after unlock unless hidden by back (overridden by alwaysForeground)
        assertFalse(MainActivity.FclPolicy.shouldShowFclOverlay(true, false, true, true, false, false));
        assertTrue(MainActivity.FclPolicy.shouldShowFclOverlay(true, false, false, true, false, false));
        assertFalse(MainActivity.FclPolicy.shouldShowFclOverlay(true, false, false, true, true, false));
        assertTrue(MainActivity.FclPolicy.shouldShowFclOverlay(true, false, false, true, true, true));
        assertFalse(MainActivity.FclPolicy.shouldShowFclOverlay(true, false, false, false, false, true));
    }

    @Test
    public void mixedNonTouchEventCancelsTrackedPointersWhilePreservingPureNonTouchRouting() {
        assertFalse(FclControllerView.isNonTouchscreenToolTypes(
                InputDevice.SOURCE_TOUCHSCREEN,
                MotionEvent.TOOL_TYPE_FINGER, MotionEvent.TOOL_TYPE_FINGER));
        assertTrue(FclControllerView.isNonTouchscreenToolTypes(
                InputDevice.SOURCE_TOUCHSCREEN,
                MotionEvent.TOOL_TYPE_FINGER, MotionEvent.TOOL_TYPE_STYLUS));
        assertTrue(FclControllerView.isNonTouchscreenToolTypes(
                InputDevice.SOURCE_TOUCHSCREEN,
                MotionEvent.TOOL_TYPE_FINGER, MotionEvent.TOOL_TYPE_ERASER));
        assertTrue(FclControllerView.isNonTouchscreenToolTypes(
                InputDevice.SOURCE_TOUCHSCREEN,
                MotionEvent.TOOL_TYPE_FINGER, MotionEvent.TOOL_TYPE_MOUSE));
        assertTrue(FclControllerView.isNonTouchscreenToolTypes(
                InputDevice.SOURCE_MOUSE, MotionEvent.TOOL_TYPE_MOUSE));

        // Active finger pointers must be cancelled on mixed/non-touch events instead of sticking
        assertTrue(FclControllerView.shouldCancelTrackedOnNonTouch(
                MotionEvent.ACTION_POINTER_DOWN, true, true));
        assertTrue(FclControllerView.shouldCancelTrackedOnNonTouch(
                MotionEvent.ACTION_MOVE, true, true));
        assertTrue(FclControllerView.shouldCancelTrackedOnNonTouch(
                MotionEvent.ACTION_CANCEL, true, true));

        // Pure non-touchscreen events with no tracked pointers pass through untouched
        assertFalse(FclControllerView.shouldCancelTrackedOnNonTouch(
                MotionEvent.ACTION_DOWN, true, false));
        assertFalse(FclControllerView.shouldCancelTrackedOnNonTouch(
                MotionEvent.ACTION_MOVE, true, false));
        assertFalse(FclControllerView.shouldCancelTrackedOnNonTouch(
                MotionEvent.ACTION_CANCEL, true, false));
        assertFalse(FclControllerView.shouldCancelTrackedOnNonTouch(
                MotionEvent.ACTION_MOVE, false, true));
    }

    @Test
    public void editRequestResetsOldEditWhileNormalResumePreservesEditAndDefersForceReload() {
        // Explicit edit request ends the previous edit session before loading target
        assertFalse(MainActivity.FclPolicy.shouldPreserveFclEditSession(true, true));
        assertFalse(MainActivity.FclPolicy.shouldPreserveFclEditSession(true, false));
        // Ordinary resume without an edit request preserves active editing
        assertTrue(MainActivity.FclPolicy.shouldPreserveFclEditSession(false, true));
        assertFalse(MainActivity.FclPolicy.shouldPreserveFclEditSession(false, false));

        // forceReload during editing, immersive, or dim-lock is deferred via mFclReloadPending
        assertTrue(MainActivity.FclPolicy.shouldDeferFclReload(true, true, false, false));
        assertTrue(MainActivity.FclPolicy.shouldDeferFclReload(true, false, true, false));
        assertTrue(MainActivity.FclPolicy.shouldDeferFclReload(true, false, false, true));
        assertFalse(MainActivity.FclPolicy.shouldDeferFclReload(false, true, false, false));
        assertFalse(MainActivity.FclPolicy.shouldDeferFclReload(true, false, false, false));

        // Once edit mode exits, the pending reload flag forces reload even for the same controller id
        assertTrue(MainActivity.FclPolicy.shouldReloadFclController(false, true, "00000000", "00000000"));
        assertFalse(MainActivity.FclPolicy.shouldReloadFclController(false, false, "00000000", "00000000"));
    }

    @Test
    public void softwareControlLayerPolicyAndSourceTextConstraints() throws Exception {
        // Typical control (140/1000 of 1080 height, square) on a 1920x1080 screen
        assertTrue(FclControllerView.shouldUseSoftwareControlLayer(true, 151, 151, 1920, 1080));
        // Rollback switch and invalid sizes
        assertFalse(FclControllerView.shouldUseSoftwareControlLayer(false, 151, 151, 1920, 1080));
        assertFalse(FclControllerView.shouldUseSoftwareControlLayer(true, 0, 151, 1920, 1080));
        assertFalse(FclControllerView.shouldUseSoftwareControlLayer(true, 151, 151, 0, 1080));
        // Near-fullscreen control must stay hardware (no screen-sized bitmap)
        assertFalse(FclControllerView.shouldUseSoftwareControlLayer(true, 1920, 1080, 1920, 1080));
        assertFalse(FclControllerView.shouldUseSoftwareControlLayer(true, 1500, 1000, 1920, 1080));
        // 25% boundary is inclusive
        assertTrue(FclControllerView.shouldUseSoftwareControlLayer(true, 960, 540, 1920, 1080));
        assertFalse(FclControllerView.shouldUseSoftwareControlLayer(true, 961, 540, 1920, 1080));
        // Dimension cap (4096px), area well under 25% on a 10000x10000 screen so only the cap can reject
        assertTrue(FclControllerView.shouldUseSoftwareControlLayer(true, 4096, 100, 10000, 10000));
        assertFalse(FclControllerView.shouldUseSoftwareControlLayer(true, 4097, 100, 10000, 10000));
        assertTrue(FclControllerView.shouldUseSoftwareControlLayer(true, 100, 4096, 10000, 10000));
        assertFalse(FclControllerView.shouldUseSoftwareControlLayer(true, 100, 4097, 10000, 10000));

        // Source-TEXT constraint check only. It does NOT verify control flow, call ordering at
        // runtime, or Android View behavior; it only pins substrings in the source file and the
        // textual order inside the applyControlLayerType method body.
        Path p = Paths.get("src/main/java/com/anland/consumer/FclControllerView.java");
        if (!Files.isRegularFile(p)) {
            p = Paths.get("app/src/main/java/com/anland/consumer/FclControllerView.java");
        }
        String src = new String(Files.readAllBytes(p), StandardCharsets.UTF_8);
        // File-wide: exactly one setLayerType( occurrence in the source text.
        assertEquals(1, countOccurrences(src, "setLayerType("));
        assertTrue(src.contains("applyControlLayerType(child, cw, ch, w, h)"));

        // Method-body scope: extract applyControlLayerType body by simple brace matching.
        int sig = src.indexOf("private void applyControlLayerType(");
        assertTrue(sig >= 0);
        int open = src.indexOf('{', src.indexOf(')', sig));
        int depth = 0;
        int end = -1;
        for (int i = open; i < src.length(); i++) {
            char c = src.charAt(i);
            if (c == '{') depth++;
            else if (c == '}' && --depth == 0) { end = i; break; }
        }
        assertTrue(open > 0 && end > open);
        String body = src.substring(open, end + 1);
        String guard = "if (!(child instanceof FclButtonView) && !(child instanceof FclDirectionView)) return;";
        String call = "child.setLayerType(type, null)";
        assertEquals(1, countOccurrences(body, "setLayerType("));
        assertEquals(1, countOccurrences(body, call));
        int guardIdx = body.indexOf(guard);
        assertTrue(guardIdx >= 0);
        assertTrue(guardIdx < body.indexOf(call));

        // Source-text only: the invalid-size (else) branch of onMeasure must also call
        // applyControlLayerType(child, 0, 0, w, h) after its UNSPECIFIED measure.
        assertEquals(1, countOccurrences(src, "applyControlLayerType(child, 0, 0, w, h)"));
        int unspec = src.indexOf("MeasureSpec.makeMeasureSpec(0, MeasureSpec.UNSPECIFIED));\n"
                .replace("\n", src.contains("\r\n") ? "\r\n" : "\n"));
        int cleanup = src.indexOf("applyControlLayerType(child, 0, 0, w, h)");
        assertTrue(unspec >= 0 && cleanup > unspec);
    }

    private static int countOccurrences(String text, String needle) {
        int n = 0;
        for (int i = text.indexOf(needle); i >= 0; i = text.indexOf(needle, i + 1)) {
            n++;
        }
        return n;
    }

    @Test
    public void backActionPrioritizesEditModesBeforePointerCaptureAndOverlayToggle() {
        assertEquals(MainActivity.FclPolicy.BACK_ACTION_EXIT_FCL_EDIT,
                MainActivity.FclPolicy.resolveBackAction(true, true, true, true));
        assertEquals(MainActivity.FclPolicy.BACK_ACTION_EXIT_HUD_EDIT,
                MainActivity.FclPolicy.resolveBackAction(false, true, true, true));
        assertEquals(MainActivity.FclPolicy.BACK_ACTION_RELEASE_POINTER_CAPTURE,
                MainActivity.FclPolicy.resolveBackAction(false, false, true, true));
        assertEquals(MainActivity.FclPolicy.BACK_ACTION_TOGGLE_FCL_OVERLAY,
                MainActivity.FclPolicy.resolveBackAction(false, false, false, true));
        assertEquals(MainActivity.FclPolicy.BACK_ACTION_NONE,
                MainActivity.FclPolicy.resolveBackAction(false, false, false, false));
    }

    @Test
    public void overlayDialogUntrackingNotifiesCloseOnlyWhenLastTrackedDialogRemoved() {
        List<Object> openDialogs = new ArrayList<>();
        Object first = new Object();
        Object second = new Object();
        openDialogs.add(first);
        openDialogs.add(second);

        // Removing an untracked or null dialog must not report all dialogs closed
        assertFalse(FclControllerView.untrackOverlayDialog(openDialogs, null));
        assertFalse(FclControllerView.untrackOverlayDialog(openDialogs, new Object()));
        assertFalse(FclControllerView.untrackOverlayDialog(null, first));
        assertEquals(2, openDialogs.size());

        // Removing one of two dialogs keeps the overlay dialog state open
        assertFalse(FclControllerView.untrackOverlayDialog(openDialogs, second));
        assertEquals(1, openDialogs.size());

        // Removing the final dialog signals that no overlay dialogs remain open
        assertTrue(FclControllerView.untrackOverlayDialog(openDialogs, first));
        assertTrue(openDialogs.isEmpty());

        // Duplicate dismiss after removal is a no-op
        assertFalse(FclControllerView.untrackOverlayDialog(openDialogs, first));
    }

    @Test
    public void pendingPositionsOverrideSavedAndDefaultAcrossEditRelayoutUntilCleared() {
        Map<String, int[]> pending = new HashMap<>();
        Map<String, int[]> saved = new HashMap<>();
        saved.put("btn1", new int[]{200, 300});
        pending.put("btn1", new int[]{640, 480});

        // Unsaved pending position wins over saved/default during split-screen pause/relayout
        assertArrayEquals(new int[]{640, 480},
                FclControllerView.resolveControlPosition(pending, saved, "btn1", 100, 100));

        // After explicit exit clears pendingPositions, saved then default positions take effect
        pending.clear();
        assertArrayEquals(new int[]{200, 300},
                FclControllerView.resolveControlPosition(pending, saved, "btn1", 100, 100));
        assertArrayEquals(new int[]{100, 150},
                FclControllerView.resolveControlPosition(pending, saved, "btn2", 100, 150));
    }

    @Test
    public void nonTouchCancelDrainsOnlyTrackedControlsAndPreservesAutoKeep() {
        Map<String, Integer> tracked = new HashMap<>();
        tracked.put("activeBtn", 0);
        // "lockedAutoKeepBtn" is NOT in tracked map and must never be cancelled
        List<String> cancelled = FclControllerView.drainTrackedControlsForCancel(tracked);
        assertEquals(1, cancelled.size());
        assertTrue(cancelled.contains("activeBtn"));
        assertFalse(cancelled.contains("lockedAutoKeepBtn"));
        assertTrue(tracked.isEmpty());

        // Pointer cancel uses forceRelease=false, preserving autoKeep locks;
        // full teardown (releaseAll) uses forceRelease=true.
        assertTrue(FclControllerView.shouldPreserveAutoKeepOnPointerCancel(false, true));
        assertFalse(FclControllerView.shouldPreserveAutoKeepOnPointerCancel(false, false));
        assertFalse(FclControllerView.shouldPreserveAutoKeepOnPointerCancel(true, true));
    }

    @Test
    public void editExitDialogAndActivitySwallowMatchingBackUpAfterFocusChange() {
        // Focus loss from opening the edit-exit dialog must not drop FCL Back UP tracking
        assertFalse(MainActivity.FclPolicy.shouldClearFclBackTrackingOnFocusLoss(true, true, 1000L, 1100L));
        assertTrue(MainActivity.FclPolicy.matchesTrackedBackEvent(true, false, 7, 1234L, 7, 1234L));
        assertFalse(MainActivity.FclPolicy.matchesTrackedBackEvent(true, false, 7, 1234L, 7, 5678L));
        assertFalse(MainActivity.FclPolicy.matchesTrackedBackEvent(true, false, 7, 1234L, 8, 1234L));
        assertTrue(MainActivity.FclPolicy.matchesTrackedBackEvent(true, true, 0, 0L, 9, 9999L));
        assertFalse(MainActivity.FclPolicy.matchesTrackedBackEvent(false, true, 0, 0L, 9, 9999L));

        // If focus switches to exitEditDialog before ACTION_UP, dialog swallows repeat/UP of trigger Back
        assertEquals(FclControllerView.DIALOG_BACK_CONSUME_KEEP_PENDING,
                FclControllerView.evaluateDialogOpeningBack(
                        true, false, 7, 1234L,
                        KeyEvent.KEYCODE_BACK, KeyEvent.ACTION_DOWN, 1, 7, 1234L));
        assertEquals(FclControllerView.DIALOG_BACK_CONSUME_AND_CLEAR,
                FclControllerView.evaluateDialogOpeningBack(
                        true, false, 7, 1234L,
                        KeyEvent.KEYCODE_BACK, KeyEvent.ACTION_UP, 0, 7, 1234L));
        // Unrelated Back UP is not consumed
        assertEquals(FclControllerView.DIALOG_BACK_PASS,
                FclControllerView.evaluateDialogOpeningBack(
                        true, false, 7, 1234L,
                        KeyEvent.KEYCODE_BACK, KeyEvent.ACTION_UP, 0, 7, 9999L));
        // Fresh Back press while dialog is open clears pending and passes to dialog to dismiss
        assertEquals(FclControllerView.DIALOG_BACK_CLEAR_AND_PASS,
                FclControllerView.evaluateDialogOpeningBack(
                        true, false, 7, 1234L,
                        KeyEvent.KEYCODE_BACK, KeyEvent.ACTION_DOWN, 0, 7, 9999L));
        // Wildcard (onBackPressed OEM path) consumes trailing Back UP but lets a fresh Back DOWN pass
        assertEquals(FclControllerView.DIALOG_BACK_CONSUME_AND_CLEAR,
                FclControllerView.evaluateDialogOpeningBack(
                        true, true, 0, 0L,
                        KeyEvent.KEYCODE_BACK, KeyEvent.ACTION_UP, 0, 3, 4444L));
        assertEquals(FclControllerView.DIALOG_BACK_CLEAR_AND_PASS,
                FclControllerView.evaluateDialogOpeningBack(
                        true, true, 0, 0L,
                        KeyEvent.KEYCODE_BACK, KeyEvent.ACTION_DOWN, 0, 3, 4444L));
        // Non-Back keys and non-pending state always pass through untouched
        assertEquals(FclControllerView.DIALOG_BACK_PASS,
                FclControllerView.evaluateDialogOpeningBack(
                        true, false, 7, 1234L,
                        KeyEvent.KEYCODE_ENTER, KeyEvent.ACTION_UP, 0, 7, 1234L));
        assertEquals(FclControllerView.DIALOG_BACK_PASS,
                FclControllerView.evaluateDialogOpeningBack(
                        false, true, 0, 0L,
                        KeyEvent.KEYCODE_BACK, KeyEvent.ACTION_UP, 0, 7, 1234L));
    }

    @Test
    public void backTrackingSurvivesFocusLossOnlyForFreshDialogOpeningBack() {
        long t0 = 10_000L;
        // Dialog-opening Back keeps its pending UP while focus moves to the dialog
        assertFalse(MainActivity.FclPolicy.shouldClearFclBackTrackingOnFocusLoss(true, true, t0, t0));
        assertFalse(MainActivity.FclPolicy.shouldClearFclBackTrackingOnFocusLoss(
                true, true, t0, t0 + MainActivity.FclPolicy.FCL_BACK_DIALOG_FOCUS_GRACE_MS));
        // ...but only for a bounded time, and never across a clock that went backwards
        assertTrue(MainActivity.FclPolicy.shouldClearFclBackTrackingOnFocusLoss(
                true, true, t0, t0 + MainActivity.FclPolicy.FCL_BACK_DIALOG_FOCUS_GRACE_MS + 1L));
        assertTrue(MainActivity.FclPolicy.shouldClearFclBackTrackingOnFocusLoss(true, true, t0, t0 - 1L));
        // Non-dialog Back (HUD exit, overlay toggle, OEM onBackPressed) whose UP was lost is dropped at once
        assertTrue(MainActivity.FclPolicy.shouldClearFclBackTrackingOnFocusLoss(true, false, t0, t0));
        // Nothing pending -> nothing to clear
        assertFalse(MainActivity.FclPolicy.shouldClearFclBackTrackingOnFocusLoss(false, false, 0L, t0));
        assertFalse(MainActivity.FclPolicy.shouldClearFclBackTrackingOnFocusLoss(false, true, 0L, t0));
    }

    /** Mirrors MainActivity's tracking fields to walk Back DOWN/focus-loss/UP transitions. */
    private static final class BackTracker {
        boolean pending;
        boolean wildcard;
        boolean openedDialog;
        int deviceId;
        long downTime;
        long trackedAt;

        void down(int device, long down, boolean dialog, long now) {
            // handleLocalBackKey: a fresh DOWN first drops any stale pending state, then tracks
            clear();
            pending = true;
            openedDialog = dialog;
            deviceId = device;
            downTime = down;
            trackedAt = now;
        }

        void focusLost(long now) {
            if (MainActivity.FclPolicy.shouldClearFclBackTrackingOnFocusLoss(
                    pending, openedDialog, trackedAt, now)) {
                clear();
            }
        }

        boolean up(int device, long down) {
            boolean consumed = MainActivity.FclPolicy.matchesTrackedBackEvent(
                    pending, wildcard, deviceId, downTime, device, down);
            if (consumed) clear();
            return consumed;
        }

        void clear() {
            pending = false;
            wildcard = false;
            openedDialog = false;
            deviceId = 0;
            downTime = 0L;
            trackedAt = 0L;
        }
    }

    @Test
    public void backTrackerConsumesDialogOpeningUpButDropsLostNonDialogUp() {
        // Dialog case: DOWN opens dialog, focus shifts immediately, paired UP still consumed once
        BackTracker dialog = new BackTracker();
        dialog.down(7, 1234L, true, 100L);
        dialog.focusLost(110L);
        assertTrue(dialog.pending);
        assertFalse("unrelated UP must not be consumed", dialog.up(7, 9999L));
        assertTrue(dialog.pending);
        assertTrue("paired UP consumed", dialog.up(7, 1234L));
        assertFalse(dialog.pending);
        assertFalse("UP is consumed only once", dialog.up(7, 1234L));

        // Non-dialog case: UP lost with focus change -> state cleared, nothing stays pending
        BackTracker overlay = new BackTracker();
        overlay.down(7, 2000L, false, 100L);
        overlay.focusLost(110L);
        assertFalse(overlay.pending);
        assertFalse(overlay.up(7, 2000L));

        // Dialog case whose UP never arrives: expires on the next focus loss after the grace window
        BackTracker lost = new BackTracker();
        lost.down(7, 3000L, true, 100L);
        lost.focusLost(100L + MainActivity.FclPolicy.FCL_BACK_DIALOG_FOCUS_GRACE_MS + 1L);
        assertFalse(lost.pending);

        // Stale pending state is replaced by a fresh Back DOWN, so the old UP cannot match it
        BackTracker stale = new BackTracker();
        stale.down(7, 4000L, false, 100L);
        stale.down(7, 5000L, false, 200L);
        assertFalse(stale.up(7, 4000L));
        assertTrue(stale.up(7, 5000L));
    }

    private static FclController.Event event(boolean autoKeep, boolean autoClick, int... keys) {
        return new FclController.Event(autoKeep, autoClick, false, false, false, false, false,
                "", keys, new ArrayList<String>());
    }

    /** Records the output of FclEventSlots as a flat log, e.g. "down:30", "up:30", "autoStart". */
    private static final class Recorder implements FclControllerView.FclEventSlots.Output {
        final List<String> log = new ArrayList<>();

        @Override
        public void keyDown(FclController.Event ev) {
            log.add("down:" + ev.outputKeycodes[0]);
        }

        @Override
        public void keyUp(FclController.Event ev) {
            log.add("up:" + ev.outputKeycodes[0]);
        }

        @Override
        public void startAutoClick(FclController.Event ev) {
            log.add("autoStart");
        }

        @Override
        public void stopAutoClick() {
            log.add("autoStop");
        }
    }

    @Test
    public void autoKeepLatchSurvivesPointerCancelAndIsClearedByNextTapOrForcedRelease() {
        FclController.Event keep = event(true, false, 30);
        Recorder rec = new Recorder();
        FclControllerView.FclEventSlots slots = new FclControllerView.FclEventSlots(rec);

        // DOWN toggles the latch on
        slots.trigger(keep, false, 0);
        assertTrue(slots.keepActive[0]);
        assertTrue(slots.anyKeepActive());
        assertEquals(java.util.Arrays.asList("down:30"), rec.log);

        // Pointer CANCEL: latch intentionally survives, no spurious key up, no state change
        slots.release(keep, false, 0);
        assertTrue(slots.keepActive[0]);
        assertFalse(slots.heldActive[0]);
        assertEquals(java.util.Arrays.asList("down:30"), rec.log);

        // The next tap toggles the latch off and sends exactly one key up (not stuck)
        slots.trigger(keep, false, 0);
        assertFalse(slots.keepActive[0]);
        assertFalse(slots.anyKeepActive());
        assertEquals(java.util.Arrays.asList("down:30", "up:30"), rec.log);

        // Latch on again, then a forced release (releaseAll/hide/focus loss/rebuild) clears it with one key up
        slots.trigger(keep, false, 0);
        slots.release(keep, true, 0);
        assertFalse(slots.keepActive[0]);
        assertEquals(java.util.Arrays.asList("down:30", "up:30", "down:30", "up:30"), rec.log);

        // Forced release of an already-cleared latch is idempotent: no extra key up
        slots.release(keep, true, 0);
        assertEquals(4, rec.log.size());
    }

    @Test
    public void pointerCancelReleasesHeldKeysButKeepsOnlyAutoKeepLatches() {
        FclController.Event held = event(false, false, 40);
        FclController.Event keep = event(true, false, 41);
        Recorder rec = new Recorder();
        FclControllerView.FclEventSlots slots = new FclControllerView.FclEventSlots(rec);

        // Plain press held down on slot 0, autoKeep latch on slot 1 (long press)
        slots.trigger(held, false, 0);
        slots.trigger(keep, true, 1);
        assertTrue(slots.heldActive[0]);
        assertTrue(slots.keepActive[1]);

        // CANCEL (force=false) for both slots: held key is released, latch is preserved
        slots.release(held, false, 0);
        slots.release(keep, false, 1);
        assertFalse(slots.heldActive[0]);
        assertTrue(slots.keepActive[1]);
        assertEquals(java.util.Arrays.asList("down:40", "down:41", "up:40"), rec.log);
        assertTrue(slots.anyKeepActive());

        // releaseAll equivalent clears the remaining latch
        slots.release(keep, true, 1);
        assertFalse(slots.anyKeepActive());
        assertEquals("up:41", rec.log.get(rec.log.size() - 1));
    }

    @Test
    public void autoKeepAutoClickKeepsRunningThroughCancelAndStopsOnForceOrToggle() {
        FclController.Event auto = event(true, true, 50);
        Recorder rec = new Recorder();
        FclControllerView.FclEventSlots slots = new FclControllerView.FclEventSlots(rec);

        slots.trigger(auto, false, 0);
        assertEquals(java.util.Arrays.asList("autoStart"), rec.log);
        slots.release(auto, false, 0); // pointer cancel keeps the latched auto click
        assertTrue(slots.keepActive[0]);
        assertEquals(java.util.Arrays.asList("autoStart"), rec.log);

        slots.release(auto, true, 0); // forced teardown stops it, with no key up for auto clicks
        assertFalse(slots.keepActive[0]);
        assertEquals(java.util.Arrays.asList("autoStart", "autoStop"), rec.log);

        // Toggle path: start, then tap again stops it
        slots.trigger(auto, false, 0);
        slots.trigger(auto, false, 0);
        assertFalse(slots.keepActive[0]);
        assertEquals(java.util.Arrays.asList("autoStart", "autoStop", "autoStart", "autoStop"), rec.log);
    }

    @Test
    public void editDragPositionHelpersRoundTripAndPinAgainstRelayout() {
        // Percent <-> pixel conversion is consistent with onLayout (floor) within one unit
        int parent = 1920;
        int child = 140;
        int range = parent - child;
        for (int pos : new int[]{0, 1, 3, 250, 333, 500, 999, 1000}) {
            int px = FclControllerView.layoutPxFor(pos, parent, child);
            assertTrue(px >= 0 && px <= range);
            assertEquals(pos, FclControllerView.pendingPercentFor(px, parent, child), 1);
        }
        assertEquals(0, FclControllerView.layoutPxFor(-5, parent, child));
        assertEquals(0, FclControllerView.pendingPercentFor(10f, 100, 100));

        // A mid-drag relayout must keep the dragged control where the finger left it
        int[] pinned = FclControllerView.resolveLayoutOrigin(true, 311, 207, 300, 200);
        assertArrayEquals(new int[]{311, 207}, pinned);
        int[] free = FclControllerView.resolveLayoutOrigin(false, 311, 207, 300, 200);
        assertArrayEquals(new int[]{300, 200}, free);

        // Simulate 120 frames of a 1.3px/frame drag with a relayout after every frame.
        // Re-deriving the origin from the quantized pending position makes the control lag
        // behind the finger (drift); pinning leaves left + translation untouched.
        float unpinnedX = 0.5f;
        int pinnedLeft = 0;
        float pinnedTranslation = 0.5f;
        for (int frame = 0; frame < 120; frame++) {
            unpinnedX += 1.3f;
            int pos = FclControllerView.pendingPercentFor(unpinnedX, parent, child);
            unpinnedX = FclControllerView.resolveLayoutOrigin(
                    false, 0, 0, FclControllerView.layoutPxFor(pos, parent, child), 0)[0];

            pinnedTranslation += 1.3f;
            pinnedLeft = FclControllerView.resolveLayoutOrigin(true, pinnedLeft, 0, -1, 0)[0];
        }
        assertEquals(0, pinnedLeft);
        assertEquals(0.5f + 120 * 1.3f, pinnedLeft + pinnedTranslation, 0.01f);
        assertTrue("unpinned relayout drifts behind the finger",
                0.5f + 120 * 1.3f - unpinnedX > 5f);

        // After release the committed (quantized) position is stable under further relayouts
        int committed = FclControllerView.pendingPercentFor(unpinnedX, parent, child);
        int settled = FclControllerView.layoutPxFor(committed, parent, child);
        assertEquals(settled, FclControllerView.layoutPxFor(committed, parent, child));
    }

    @Test
    public void editDragSlopUsesRawTotalDisplacementSoEdgeClampJitterStaysATap() {
        float slop = 8f;
        // A slow 1px/event drag never exceeds the slop per event but does in total
        boolean moved = false;
        for (int i = 1; i <= 12; i++) {
            moved |= FclControllerView.exceedsEditDragSlop(i * 1f, 0f, slop);
        }
        assertTrue(moved);
        // Finger rests 2px past a clamped edge: the view cannot follow, so the control-local
        // delta (local - downLocal) stays -2 on every MOVE. Accumulating it used to reach
        // -20 after ten events and flagged a drag; raw displacement stays 2px < slop.
        float rawDown = 100f;
        float rawNow = 98f;
        float accumulatedLocal = 0f;
        boolean oldWouldMove = false;
        boolean moved2 = false;
        for (int i = 0; i < 10; i++) {
            accumulatedLocal += -2f;
            oldWouldMove |= Math.abs(accumulatedLocal) > slop;
            moved2 |= FclControllerView.exceedsEditDragSlop(rawNow - rawDown, 0f, slop);
        }
        assertTrue(oldWouldMove);
        assertFalse(moved2);
        // Micro jitter in both axes around the down point stays a tap, a real drag does not
        assertFalse(FclControllerView.exceedsEditDragSlop(-3f, 3f, slop));
        assertTrue(FclControllerView.exceedsEditDragSlop(0f, -8.5f, slop));
    }

    @Test
    public void passThroughDownForceReleasesLatchesInsteadOfSoftCancel() {
        assertTrue(FclControllerView.shouldForceReleaseOnPassThroughDown(true));
        assertFalse(FclControllerView.shouldForceReleaseOnPassThroughDown(false));
        // The forced teardown (releaseAll) clears an autoKeep latch with one key up;
        // a soft pointer cancel would have left it pressed.
        FclController.Event keep = event(true, false, 60);
        Recorder rec = new Recorder();
        FclControllerView.FclEventSlots slots = new FclControllerView.FclEventSlots(rec);
        slots.trigger(keep, false, 0);
        slots.release(keep, false, 0);
        assertTrue(slots.keepActive[0]);
        slots.release(keep, true, 0);
        assertFalse(slots.keepActive[0]);
        assertEquals(java.util.Arrays.asList("down:60", "up:60"), rec.log);
    }

    @Test
    public void exitPromptBackTrackingIgnoresPreExistingDialog() {
        long t0 = 5_000L;
        // Another dialog is already open: prompt is refused, so this Back opened nothing
        boolean openedNew = FclControllerView.canPromptExitEditMode(true, true, true);
        assertFalse(openedNew);
        BackTracker tracker = new BackTracker();
        tracker.down(1, 77L, openedNew, t0);
        tracker.focusLost(t0 + 1L);
        assertFalse("no grace extension for a Back that opened no dialog", tracker.pending);
        // No pre-existing dialog: the Back opens one and keeps its UP across focus loss
        boolean opened = FclControllerView.canPromptExitEditMode(true, true, false);
        assertTrue(opened);
        tracker.down(1, 78L, opened, t0);
        tracker.focusLost(t0 + 1L);
        assertTrue(tracker.pending);
        assertTrue(tracker.up(1, 78L));
    }

    @Test
    public void editDragPinsTrackEachFingerUntilItsOwnEnd() {
        FclControllerView.EditDragPins<Object> pins = new FclControllerView.EditDragPins<>();
        Object a = new Object();
        Object b = new Object();
        pins.begin(a);
        pins.begin(b);
        assertEquals(2, pins.size());
        assertTrue(pins.isPinned(a));
        assertTrue(pins.isPinned(b));
        // Finger A lifts first: B must stay pinned against relayout
        assertTrue(pins.end(a));
        assertFalse(pins.isPinned(a));
        assertTrue(pins.isPinned(b));
        assertFalse("ending an unpinned control is a no-op", pins.end(a));
        assertTrue(pins.end(b));
        assertEquals(0, pins.size());
        // releaseAll / rebuild / edit toggle clears every pin at once
        pins.begin(a);
        pins.begin(b);
        assertTrue(pins.clear());
        assertFalse(pins.isPinned(a) || pins.isPinned(b));
        assertFalse(pins.clear());
    }

    @Test
    public void fclEditSessionSurvivesPauseAndSplitScreenButNotExitOrDestroy() {
        for (int e : new int[]{MainActivity.FclPolicy.FCL_LIFECYCLE_PAUSE,
                MainActivity.FclPolicy.FCL_LIFECYCLE_MULTI_WINDOW_PAUSE,
                MainActivity.FclPolicy.FCL_LIFECYCLE_RESUME}) {
            assertFalse(MainActivity.FclPolicy.shouldClearFclEditSessionOnLifecycle(e));
        }
        assertTrue(MainActivity.FclPolicy.shouldClearFclEditSessionOnLifecycle(
                MainActivity.FclPolicy.FCL_LIFECYCLE_EXPLICIT_EXIT));
        assertTrue(MainActivity.FclPolicy.shouldClearFclEditSessionOnLifecycle(
                MainActivity.FclPolicy.FCL_LIFECYCLE_DESTROY));
        // Live input is released on every leaving transition, never on resume
        assertTrue(MainActivity.FclPolicy.shouldReleaseFclLiveInputOnLifecycle(
                MainActivity.FclPolicy.FCL_LIFECYCLE_PAUSE));
        assertTrue(MainActivity.FclPolicy.shouldReleaseFclLiveInputOnLifecycle(
                MainActivity.FclPolicy.FCL_LIFECYCLE_MULTI_WINDOW_PAUSE));
        assertFalse(MainActivity.FclPolicy.shouldReleaseFclLiveInputOnLifecycle(
                MainActivity.FclPolicy.FCL_LIFECYCLE_RESUME));
        // Pause then resume keeps editing and defers (not drops) the forced reload
        assertTrue(MainActivity.FclPolicy.shouldPreserveFclEditSession(false, true));
        assertTrue(MainActivity.FclPolicy.shouldDeferFclReload(true, true, false, false));
    }
}
