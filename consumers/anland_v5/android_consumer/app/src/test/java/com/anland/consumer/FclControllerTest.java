package com.anland.consumer;

import android.view.InputDevice;
import android.view.MotionEvent;

import org.json.JSONObject;
import org.junit.Test;

import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.util.ArrayList;
import java.util.List;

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
        assertTrue(MainActivity.shouldReloadFclController(false, false, null, "00000001"));
        assertTrue(MainActivity.shouldReloadFclController(false, false, "00000000", "00000001"));
        assertTrue(MainActivity.shouldReloadFclController(false, true, "00000000", "00000000"));
        assertFalse(MainActivity.shouldReloadFclController(false, false, "00000001", "00000001"));

        // Do not drop edit request while dim-locked or immersive in FCL mode
        assertFalse(MainActivity.shouldConsumeFclEditRequest(true, true, false, true));
        assertFalse(MainActivity.shouldConsumeFclEditRequest(true, true, true, false));
        assertTrue(MainActivity.shouldConsumeFclEditRequest(true, true, false, false));
        assertTrue(MainActivity.shouldConsumeFclEditRequest(true, false, false, true));

        // Visibility restored after unlock unless hidden by back (overridden by alwaysForeground)
        assertFalse(MainActivity.shouldShowFclOverlay(true, false, true, true, false, false));
        assertTrue(MainActivity.shouldShowFclOverlay(true, false, false, true, false, false));
        assertFalse(MainActivity.shouldShowFclOverlay(true, false, false, true, true, false));
        assertTrue(MainActivity.shouldShowFclOverlay(true, false, false, true, true, true));
        assertFalse(MainActivity.shouldShowFclOverlay(true, false, false, false, false, true));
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
        assertFalse(MainActivity.shouldPreserveFclEditSession(true, true));
        assertFalse(MainActivity.shouldPreserveFclEditSession(true, false));
        // Ordinary resume without an edit request preserves active editing
        assertTrue(MainActivity.shouldPreserveFclEditSession(false, true));
        assertFalse(MainActivity.shouldPreserveFclEditSession(false, false));

        // forceReload during editing, immersive, or dim-lock is deferred via mFclReloadPending
        assertTrue(MainActivity.shouldDeferFclReload(true, true, false, false));
        assertTrue(MainActivity.shouldDeferFclReload(true, false, true, false));
        assertTrue(MainActivity.shouldDeferFclReload(true, false, false, true));
        assertFalse(MainActivity.shouldDeferFclReload(false, true, false, false));
        assertFalse(MainActivity.shouldDeferFclReload(true, false, false, false));

        // Once edit mode exits, the pending reload flag forces reload even for the same controller id
        assertTrue(MainActivity.shouldReloadFclController(false, true, "00000000", "00000000"));
    }

    @Test
    public void backActionPrioritizesEditModesBeforePointerCaptureAndOverlayToggle() {
        assertEquals(MainActivity.BACK_ACTION_EXIT_FCL_EDIT,
                MainActivity.resolveBackAction(true, true, true, true));
        assertEquals(MainActivity.BACK_ACTION_EXIT_HUD_EDIT,
                MainActivity.resolveBackAction(false, true, true, true));
        assertEquals(MainActivity.BACK_ACTION_RELEASE_POINTER_CAPTURE,
                MainActivity.resolveBackAction(false, false, true, true));
        assertEquals(MainActivity.BACK_ACTION_TOGGLE_FCL_OVERLAY,
                MainActivity.resolveBackAction(false, false, false, true));
        assertEquals(MainActivity.BACK_ACTION_NONE,
                MainActivity.resolveBackAction(false, false, false, false));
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
}
