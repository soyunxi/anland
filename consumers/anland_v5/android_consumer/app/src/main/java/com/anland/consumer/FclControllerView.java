package com.anland.consumer;

import android.app.Dialog;
import android.content.Context;
import android.content.SharedPreferences;
import android.content.res.ColorStateList;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.Paint;
import android.graphics.RectF;
import android.graphics.Typeface;
import android.graphics.drawable.ColorDrawable;
import android.graphics.drawable.Drawable;
import android.graphics.drawable.GradientDrawable;
import android.graphics.drawable.RippleDrawable;
import android.os.Handler;
import android.os.Looper;
import android.os.SystemClock;
import android.text.Editable;
import android.text.InputType;
import android.text.TextPaint;
import android.text.TextWatcher;
import android.util.DisplayMetrics;
import android.util.Log;
import android.view.Gravity;
import android.view.InputDevice;
import android.view.KeyEvent;
import android.view.MotionEvent;
import android.view.View;
import android.view.ViewConfiguration;
import android.view.ViewGroup;
import android.view.Window;
import android.view.WindowManager;
import android.widget.ArrayAdapter;
import android.widget.Button;
import android.widget.EditText;
import android.widget.FrameLayout;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.Spinner;
import android.widget.TextView;
import android.widget.Toast;

import org.json.JSONArray;
import org.json.JSONObject;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Random;

/**
 * Overlay view rendering FoldCraftLauncher (FCL) controller layouts, routing
 * multi-touch between FCL controls and the underlying desktop surface, and
 * providing an in-overlay visual editor for dragging and editing controls.
 */
public class FclControllerView extends FrameLayout {
    private static final String TAG = "FclControllerView";
    private static final String DIAG_TAG = "AnlandDiag";
    private static final int DIAG_DRAW_PERIOD = 1;
    private static final long DIAG_LOG_WINDOW_MS = 1000L;
    private static final int DIAG_DRAW_MAX_PER_WINDOW = Integer.MAX_VALUE;
    private static final int DIAG_TOTAL_MAX_PER_WINDOW = Integer.MAX_VALUE;
    private static final long DIAG_DRAW_INFO_GAP_MS = 0L;
    private static final long DIAG_WARN_GAP_MS = 0L;
    private static final long DIAG_LAYERS_GAP_MS = 0L;
    private static final String PREFS_NAME = "anland_settings";

    private static void diagLogI(String msg) {
        Log.i(DIAG_TAG, msg);
        DiagnosticFileLog.log(Log.INFO, DIAG_TAG, msg);
    }

    private static void diagLogW(String msg) {
        Log.w(DIAG_TAG, msg);
        DiagnosticFileLog.log(Log.WARN, DIAG_TAG, msg);
    }

    public static final int FCL_MOUSE_LEFT = 1000;
    public static final int FCL_MOUSE_MIDDLE = 1001;
    public static final int FCL_MOUSE_RIGHT = 1002;
    public static final int FCL_MOUSE_SCROLL_UP = 1003;
    public static final int FCL_MOUSE_SCROLL_DOWN = 1004;

    private static final int EV_BTN_LEFT = 272;
    private static final int EV_BTN_RIGHT = 273;
    private static final int EV_BTN_MIDDLE = 274;

    private static final int LONG_PRESS_MS = 400;
    private static final int AUTO_CLICK_MS = 20;

    private static final int UI_ACCENT = 0xFF3478F6;
    private static final int UI_ACCENT_SOFT = 0x1A3478F6;
    private static final int UI_DANGER = 0xFFD83A52;
    private static final int UI_DANGER_SOFT = 0x33D83A52;
    private static final int UI_SURFACE = 0xFFF7F9FC;
    private static final int UI_SURFACE_ALT = 0xFFFFFFFF;
    private static final int UI_BORDER = 0xFFE2E7F0;
    private static final int UI_TEXT = 0xFF172033;
    private static final int UI_TEXT_MUTED = 0xFF687386;

    /**
     * FCL keycode table. FCL keycodes match Linux evdev keycodes directly
     * (0..240), plus 1000..1004 for mouse buttons and wheel scroll.
     */
    public static final Object[][] KEYCODE_ENTRIES = new Object[][]{
            {0, "RESERVED"},
            {1, "ESC"},
            {2, "1"}, {3, "2"}, {4, "3"}, {5, "4"}, {6, "5"},
            {7, "6"}, {8, "7"}, {9, "8"}, {10, "9"}, {11, "0"},
            {12, "MINUS"}, {13, "EQUAL"}, {14, "BACKSPACE"}, {15, "TAB"},
            {16, "Q"}, {17, "W"}, {18, "E"}, {19, "R"}, {20, "T"},
            {21, "Y"}, {22, "U"}, {23, "I"}, {24, "O"}, {25, "P"},
            {26, "LEFTBRACE"}, {27, "RIGHTBRACE"}, {28, "ENTER"}, {29, "LEFTCTRL"},
            {30, "A"}, {31, "S"}, {32, "D"}, {33, "F"}, {34, "G"},
            {35, "H"}, {36, "J"}, {37, "K"}, {38, "L"}, {39, "SEMICOLON"},
            {40, "APOSTROPHE"}, {41, "GRAVE"}, {42, "LEFTSHIFT"}, {43, "BACKSLASH"},
            {44, "Z"}, {45, "X"}, {46, "C"}, {47, "V"}, {48, "B"},
            {49, "N"}, {50, "M"}, {51, "COMMA"}, {52, "DOT"}, {53, "SLASH"},
            {54, "RIGHTSHIFT"}, {55, "KPASTERISK"}, {56, "LEFTALT"}, {57, "SPACE"},
            {58, "CAPSLOCK"},
            {59, "F1"}, {60, "F2"}, {61, "F3"}, {62, "F4"}, {63, "F5"},
            {64, "F6"}, {65, "F7"}, {66, "F8"}, {67, "F9"}, {68, "F10"},
            {69, "NUMLOCK"}, {70, "SCROLLLOCK"},
            {71, "KP7"}, {72, "KP8"}, {73, "KP9"}, {74, "KPMINUS"},
            {75, "KP4"}, {76, "KP5"}, {77, "KP6"}, {78, "KPPLUS"},
            {79, "KP1"}, {80, "KP2"}, {81, "KP3"}, {82, "KP0"}, {83, "KPDOT"},
            {87, "F11"}, {88, "F12"},
            {96, "KPENTER"}, {97, "RIGHTCTRL"}, {98, "KPSLASH"}, {99, "SYSRQ"},
            {100, "RIGHTALT"}, {102, "HOME"}, {103, "UP"}, {104, "PAGEUP"},
            {105, "LEFT"}, {106, "RIGHT"}, {107, "END"}, {108, "DOWN"},
            {109, "PAGEDOWN"}, {110, "INSERT"}, {111, "DELETE"},
            {117, "KPEQUAL"}, {119, "PAUSE"}, {121, "KPCOMMA"},
            {125, "LEFTMETA"}, {126, "RIGHTMETA"},
            {183, "F13"}, {184, "F14"}, {185, "F15"}, {186, "F16"},
            {187, "F17"}, {188, "F18"}, {189, "F19"}, {190, "F20"},
            {191, "F21"}, {192, "F22"}, {193, "F23"}, {194, "F24"},
            {240, "UNKNOWN"},
            {FCL_MOUSE_LEFT, "鼠标左键"},
            {FCL_MOUSE_MIDDLE, "鼠标中键"},
            {FCL_MOUSE_RIGHT, "鼠标右键"},
            {FCL_MOUSE_SCROLL_UP, "滚轮上"},
            {FCL_MOUSE_SCROLL_DOWN, "滚轮下"}
    };

    public interface Bridge {
        void key(int action, int evdevCode);
        void mouseButton(int button, boolean pressed);
        void mouseMove(float dx, float dy);
        void mouseScroll(int axis, float value);
        void text(String text);
        void toggleIme();
        void toggleVirtualKeyboard();
        void openSettings();
        void selectController(String id);
        void setEditorDialogOpen(boolean open);
        void onEditModeExited();
    }

    public interface SurfaceTouchForwarder {
        boolean onSurfaceTouch(MotionEvent event);
    }

    private static final class TrackedSurfacePointer {
        final MotionEvent.PointerProperties props = new MotionEvent.PointerProperties();
        final MotionEvent.PointerCoords coords = new MotionEvent.PointerCoords();
    }

    private final Handler handler = new Handler(Looper.getMainLooper());
    private final List<View> controls = new ArrayList<>();
    private final Map<String, Boolean> groupVisible = new HashMap<>();
    private final List<View> passThroughViews = new ArrayList<>();
    private final Map<View, Integer> controlPointers = new HashMap<>();
    private final LinkedHashMap<Integer, TrackedSurfacePointer> surfacePointers = new LinkedHashMap<>();
    private final Map<String, int[]> savedPositions = new HashMap<>();
    private final Map<String, int[]> pendingPositions = new HashMap<>();
    private final List<Dialog> openEditorDialogs = new ArrayList<>();
    private final float density;

    private Dialog exitEditDialog;
    private FclController controller;
    private Bridge bridge;
    private SurfaceTouchForwarder surfaceForwarder;
    private float mouseSensitivity = 1.0f;
    private boolean editMode = false;
    private boolean pendingRebuild = false;
    private long surfaceDownTime = 0L;
    private int surfaceSource = InputDevice.SOURCE_TOUCHSCREEN;
    private int surfaceDeviceId = 0;
    private int surfaceMetaState = 0;
    private float surfaceXPrecision = 1.0f;
    private float surfaceYPrecision = 1.0f;
    private int surfaceEdgeFlags = 0;
    private int surfaceFlags = 0;

    // Dev-APK non-blocking diagnostics (matches native AnlandDiag t= ms).
    // Seen-state bitmasks cover all 32 5-bit state combinations without per-child fields
    // or cross-control ping-pong; all emissions share a synchronized per-second rate cap.
    private final Object diagRateLock = new Object();
    private long diagBtnDrawCount = 0L;
    private long diagDirDrawCount = 0L;
    private long diagDrawMismatchCount = 0L;
    private volatile long diagSuppressedLogs = 0L;
    private long diagWindowStartMs = -1L;
    private int diagWindowTotalLogs = 0;
    private int diagWindowDrawLogs = 0;
    private long diagLastDrawInfoMs = -1L;
    private long diagLastDrawWarnMs = -1L;
    private long diagLastLayersLogMs = -1L;
    private int diagSeenBtnStates = 0;
    private int diagSeenDirStates = 0;
    private int diagLastSwCount = -1;
    private int diagLastNoneCount = -1;
    private int diagLastHwCount = -1;
    private int diagLastMeasureW = -1;
    private int diagLastMeasureH = -1;
    private int diagLastViewLayer = -1;
    private boolean diagLastViewHw = false;

    static String diagVisName(int vis) {
        return vis == VISIBLE ? "VIS" : (vis == INVISIBLE ? "INVIS" : "GONE");
    }

    static String diagLayerName(int layerType) {
        return layerType == LAYER_TYPE_SOFTWARE ? "SW"
                : (layerType == LAYER_TYPE_HARDWARE ? "HW" : "NONE");
    }

    private long diagAcquireLogTime(boolean isDraw) {
        synchronized (diagRateLock) {
            long now = SystemClock.uptimeMillis();
            if (diagWindowStartMs < 0L || now - diagWindowStartMs >= DIAG_LOG_WINDOW_MS) {
                diagWindowStartMs = now;
                diagWindowTotalLogs = 0;
                diagWindowDrawLogs = 0;
            }
            if (diagWindowTotalLogs >= DIAG_TOTAL_MAX_PER_WINDOW
                    || (isDraw && diagWindowDrawLogs >= DIAG_DRAW_MAX_PER_WINDOW)) {
                diagSuppressedLogs++;
                return -1L;
            }
            diagWindowTotalLogs++;
            if (isDraw) {
                diagWindowDrawLogs++;
            }
            return now;
        }
    }

    private long diagAcquireLogTime() {
        return diagAcquireLogTime(false);
    }

    private void diagRecordDraw(boolean isButton, View child, Canvas canvas) {
        final boolean canvasHw = canvas.isHardwareAccelerated();
        final int childLayer = child.getLayerType();
        final boolean viewHw = child.isHardwareAccelerated();
        final boolean expectedSw = shouldUseSoftwareControlLayer(
                SOFTWARE_CONTROL_LAYERS, child.getWidth(), child.getHeight(), getWidth(), getHeight());
        final boolean mismatch = expectedSw && (childLayer != LAYER_TYPE_SOFTWARE || canvasHw);
        final int stateBit = 1 << ((childLayer & 0x3) | (canvasHw ? 4 : 0) | (viewHw ? 8 : 0)
                | (expectedSw ? 16 : 0));
        final long n = isButton ? ++diagBtnDrawCount : ++diagDirDrawCount;
        final boolean isNewState = ((isButton ? diagSeenBtnStates : diagSeenDirStates) & stateBit) == 0;
        if (mismatch) {
            diagDrawMismatchCount++;
            long now = SystemClock.uptimeMillis();
            boolean warnDue = diagLastDrawWarnMs < 0L
                    || now - diagLastDrawWarnMs >= DIAG_WARN_GAP_MS;
            if (isNewState || warnDue) {
                long diagNow = diagAcquireLogTime(true);
                if (diagNow >= 0L) {
                    if (isButton) diagSeenBtnStates |= stateBit;
                    else diagSeenDirStates |= stateBit;
                    diagLastDrawWarnMs = diagNow;
                    diagLogW("fcl draw t=" + diagNow
                            + " kind=" + (isButton ? "btn" : "dir")
                            + " n=" + n
                            + " canvasHw=" + canvasHw
                            + " viewHw=" + viewHw
                            + " layer=" + diagLayerName(childLayer)
                            + " expectedSw=" + expectedSw
                            + " size=" + child.getWidth() + "x" + child.getHeight()
                            + " mismatch=" + diagDrawMismatchCount
                            + " sup=" + diagSuppressedLogs);
                }
            }
            return;
        }
        if (!isNewState && n % DIAG_DRAW_PERIOD != 0L) {
            return;
        }
        long now = SystemClock.uptimeMillis();
        boolean periodicDue = (n % DIAG_DRAW_PERIOD == 0L)
                && (diagLastDrawInfoMs < 0L
                || now - diagLastDrawInfoMs >= DIAG_DRAW_INFO_GAP_MS);
        if (isNewState || periodicDue) {
            long diagNow = diagAcquireLogTime(true);
            if (diagNow >= 0L) {
                if (isButton) diagSeenBtnStates |= stateBit;
                else diagSeenDirStates |= stateBit;
                diagLastDrawInfoMs = diagNow;
                diagLogI("fcl draw t=" + diagNow
                        + " kind=" + (isButton ? "btn" : "dir")
                        + " n=" + n
                        + " canvasHw=" + canvasHw
                        + " viewHw=" + viewHw
                        + " layer=" + diagLayerName(childLayer)
                        + " expectedSw=" + expectedSw
                        + " size=" + child.getWidth() + "x" + child.getHeight()
                        + " mismatch=" + diagDrawMismatchCount
                        + " sup=" + diagSuppressedLogs);
            }
        }
    }

    public FclControllerView(Context context) {
        super(context);
        this.density = getResources().getDisplayMetrics().density;
        setWillNotDraw(true);
        setClipChildren(false);
    }

    public void setBridge(Bridge bridge) {
        this.bridge = bridge;
    }

    public void setSurfaceTouchForwarder(SurfaceTouchForwarder forwarder) {
        this.surfaceForwarder = forwarder;
    }

    public void setPassThroughViews(List<View> views) {
        passThroughViews.clear();
        if (views != null) {
            passThroughViews.addAll(views);
        }
    }

    public void setMouseSensitivity(float sensitivity) {
        this.mouseSensitivity = Math.max(0.1f, sensitivity);
    }

    public boolean hasController() {
        return controller != null;
    }

    public FclController getController() {
        return controller;
    }

    public void setController(FclController controller) {
        releaseAll();
        this.controller = controller;
        rebuild();
    }

    public boolean isEditMode() {
        return editMode;
    }

    public boolean isControlAt(float x, float y) {
        return getVisibility() == VISIBLE && controlAt(x, y) != null;
    }

    public void setEditMode(boolean edit) {
        if (this.editMode == edit) {
            if (!edit) {
                dismissEditorDialogs();
                pendingPositions.clear();
            }
            return;
        }
        this.editMode = edit;
        editDragPins.clear();
        if (edit) {
            releaseAll();
        } else {
            dismissEditorDialogs();
            pendingPositions.clear();
        }
        for (int i = 0; i < getChildCount(); i++) {
            getChildAt(i).invalidate();
        }
    }

    /** Controls currently being dragged in edit mode (one per finger); pinned against relayout. */
    private final EditDragPins<View> editDragPins = new EditDragPins<>();

    /**
     * Android-free set of controls whose edit drag is in progress. Each finger pins its own
     * control until that control's own UP/CANCEL, so ending one drag never unpins another.
     */
    static final class EditDragPins<T> {
        private final java.util.Set<T> pinned =
                java.util.Collections.newSetFromMap(new java.util.IdentityHashMap<T, Boolean>());

        void begin(T control) {
            if (control != null) pinned.add(control);
        }

        /** @return true when the control was actually pinned. */
        boolean end(T control) {
            return pinned.remove(control);
        }

        boolean isPinned(T control) {
            return pinned.contains(control);
        }

        /** @return true when at least one drag was in progress. */
        boolean clear() {
            boolean had = !pinned.isEmpty();
            pinned.clear();
            return had;
        }

        int size() {
            return pinned.size();
        }
    }

    /** Pixel offset -> 0..1000 position units (same space as saved/pending positions). */
    static int pendingPercentFor(float px, int parentDim, int childDim) {
        return parentDim > childDim ? Math.round(px * 1000f / (parentDim - childDim)) : 0;
    }

    /** 0..1000 position units -> layout pixel offset; the exact inverse used by onLayout. */
    static int layoutPxFor(int pos, int parentDim, int childDim) {
        return pos <= 0 ? 0 : (int) (Math.max(0, parentDim - childDim) * (pos / 1000f));
    }

    /**
     * Layout origin for a child. A control that is mid-drag keeps its current origin: its
     * pending position is quantized to 1/1000 and floored on layout, so re-deriving the
     * origin from it during a relayout would nudge the control back by up to a few pixels
     * each time, making the drag jump or drift behind the finger.
     */
    static int[] resolveLayoutOrigin(boolean pinnedByDrag, int curLeft, int curTop,
                                     int computedX, int computedY) {
        return pinnedByDrag ? new int[]{curLeft, curTop} : new int[]{computedX, computedY};
    }

    /**
     * Net drag displacement test against touchSlop. Callers pass the pointer's total
     * displacement from its DOWN point in a coordinate space that does not move with the
     * dragged view (raw/screen coordinates). Control-local deltas must not be accumulated:
     * when the drag is clamped at a parent edge the view stops following the finger, so
     * each MOVE would add the same local offset again and tiny edge jitter would pass as a drag.
     */
    static boolean exceedsEditDragSlop(float totalDx, float totalDy, float touchSlop) {
        return Math.abs(totalDx) > touchSlop || Math.abs(totalDy) > touchSlop;
    }

    /** Scaled touch slop used by the edit drag of every control. */
    private float editDragSlop() {
        return ViewConfiguration.get(getContext()).getScaledTouchSlop();
    }

    private void beginEditDrag(View child) {
        editDragPins.begin(child);
    }

    /**
     * Ends an edit drag. The committed (quantized) position is applied by one explicit
     * relayout so later layouts are no-ops instead of causing a late jump.
     */
    private void endEditDrag(View child) {
        if (editDragPins.end(child)) {
            requestLayout();
        }
    }

    private void commitDragPosition(String id, View child, float x, float y) {
        setPendingPosition(id,
                pendingPercentFor(x, getWidth(), child.getWidth()),
                pendingPercentFor(y, getHeight(), child.getHeight()));
    }

    public void setPendingPosition(String controlId, int xPos, int yPos) {
        if (controlId == null) return;
        pendingPositions.put(controlId, new int[]{
                Math.max(0, Math.min(1000, xPos)),
                Math.max(0, Math.min(1000, yPos))
        });
    }

    private void finishEditMode() {
        boolean wasEditing = editMode;
        setEditMode(false);
        if (wasEditing && bridge != null) {
            bridge.onEditModeExited();
        }
    }

    public void saveEdit() {
        if (controller == null) {
            finishEditMode();
            return;
        }
        applyPendingPositionsToJson();
        controller.saveToFile(getContext());
        reloadController();
        finishEditMode();
    }

    public void savePositions() {
        if (controller == null) {
            finishEditMode();
            return;
        }
        boolean wasEditing = editMode;
        savedPositions.putAll(pendingPositions);
        pendingPositions.clear();
        writePositions();
        setEditMode(false);
        rebuild();
        if (wasEditing && bridge != null) {
            bridge.onEditModeExited();
        }
    }

    public void discardPositions() {
        boolean wasEditing = editMode;
        pendingPositions.clear();
        setEditMode(false);
        rebuild();
        if (wasEditing && bridge != null) {
            bridge.onEditModeExited();
        }
    }

    public void resetPositions() {
        boolean wasEditing = editMode;
        savedPositions.clear();
        pendingPositions.clear();
        writePositions();
        setEditMode(false);
        rebuild();
        if (wasEditing && bridge != null) {
            bridge.onEditModeExited();
        }
    }

    @Override
    public void setVisibility(int visibility) {
        int prev = getVisibility();
        if (visibility != VISIBLE) {
            dismissEditorDialogs();
            setEditMode(false);
            releaseAll();
        }
        super.setVisibility(visibility);
        if (prev != visibility) {
            long diagNow = diagAcquireLogTime();
            if (diagNow >= 0L) {
                diagLogI("fcl vis t=" + diagNow
                        + " from=" + diagVisName(prev) + " to=" + diagVisName(visibility)
                        + " attached=" + isAttachedToWindow()
                        + " hasCtrl=" + (controller != null)
                        + " children=" + getChildCount()
                        + " size=" + getWidth() + "x" + getHeight());
            }
        }
        if (visibility == VISIBLE && pendingRebuild && controller != null
                && getWidth() > 0 && getHeight() > 0) {
            scheduleRebuild();
        }
    }

    public void releaseAll() {
        cancelAllControlsAndSurface(null);
    }

    private void cancelAllControlsAndSurface(MotionEvent cancelEv) {
        controlPointers.clear();
        // Their UP/CANCEL will never arrive once everything is force-released.
        if (editDragPins.clear()) {
            requestLayout();
        }
        cancelSurfacePointers(cancelEv, false);
        for (View v : controls) {
            if (v instanceof FclButtonView) {
                ((FclButtonView) v).releaseAll();
            } else if (v instanceof FclDirectionView) {
                ((FclDirectionView) v).releaseAll();
            }
        }
    }

    static <T> List<T> drainTrackedControlsForCancel(Map<T, Integer> trackedControlPointers) {
        if (trackedControlPointers == null || trackedControlPointers.isEmpty()) {
            return new ArrayList<>();
        }
        List<T> tracked = new ArrayList<>(trackedControlPointers.keySet());
        trackedControlPointers.clear();
        return tracked;
    }

    static boolean shouldPreserveAutoKeepOnPointerCancel(boolean forceRelease, boolean autoKeep) {
        return !forceRelease && autoKeep;
    }

    /**
     * Android-free per-button event state (autoKeep latch / held key / autoClick) so the real
     * transitions behind FclButtonView.trigger/releaseEvent can be unit tested.
     * A pointer cancel (force=false) keeps an autoKeep latch by design: the latch is
     * user-visible (button stays pressed) and the next tap toggles it off, while every
     * teardown path (releaseAll, rebuild, hide, focus loss, detach) uses force=true.
     */
    static final class FclEventSlots {
        interface Output {
            void keyDown(FclController.Event ev);

            void keyUp(FclController.Event ev);

            void startAutoClick(FclController.Event ev);

            void stopAutoClick();
        }

        final boolean[] keepActive = new boolean[4];
        final boolean[] heldActive = new boolean[4];
        private final Output out;

        FclEventSlots(Output out) {
            this.out = out;
        }

        boolean anyKeepActive() {
            return keepActive[0] || keepActive[1] || keepActive[2] || keepActive[3];
        }

        void trigger(FclController.Event ev, boolean tap, int slot) {
            if (ev.autoKeep) {
                if (keepActive[slot]) {
                    keepActive[slot] = false;
                    if (ev.autoClick) {
                        out.stopAutoClick();
                    } else {
                        out.keyUp(ev);
                    }
                } else {
                    keepActive[slot] = true;
                    if (ev.autoClick) {
                        out.startAutoClick(ev);
                    } else {
                        out.keyDown(ev);
                    }
                }
            } else if (ev.autoClick) {
                heldActive[slot] = true;
                out.startAutoClick(ev);
            } else if (tap) {
                out.keyDown(ev);
                out.keyUp(ev);
            } else {
                heldActive[slot] = true;
                out.keyDown(ev);
            }
        }

        void release(FclController.Event ev, boolean force, int slot) {
            if (ev == null) return;
            if (!shouldPreserveAutoKeepOnPointerCancel(force, ev.autoKeep)) {
                if (ev.autoClick && (heldActive[slot] || keepActive[slot])) {
                    out.stopAutoClick();
                }
                if ((!ev.autoKeep && heldActive[slot]) || (ev.autoKeep && keepActive[slot])) {
                    if (!ev.autoClick) {
                        out.keyUp(ev);
                    }
                }
                heldActive[slot] = false;
            }
            if (force) {
                keepActive[slot] = false;
            }
        }
    }

    private void cancelTrackedControlsAndSurface(MotionEvent cancelEv, boolean refreshSurfaceCoords) {
        if (!controlPointers.isEmpty()) {
            Map<View, Integer> trackedSnapshot = new HashMap<>(controlPointers);
            List<View> trackedControls = drainTrackedControlsForCancel(controlPointers);
            for (View ctrl : trackedControls) {
                Integer pid = trackedSnapshot.get(ctrl);
                if (cancelEv != null && cancelEv.getPointerCount() > 0) {
                    int pIdx = pid != null ? pointerIndex(cancelEv, pid) : -1;
                    dispatchControl(ctrl, cancelEv, MotionEvent.ACTION_CANCEL, Math.max(0, pIdx));
                } else if (ctrl instanceof FclButtonView) {
                    ((FclButtonView) ctrl).cancelActiveTouch();
                } else if (ctrl instanceof FclDirectionView) {
                    ((FclDirectionView) ctrl).cancelActiveTouch();
                }
            }
        }
        if (!surfacePointers.isEmpty()) {
            cancelSurfacePointers(cancelEv, refreshSurfaceCoords);
        }
    }

    public void toggleGroup(String groupId) {
        Boolean current = groupVisible.get(groupId);
        if (current == null) return;
        boolean next = !current;
        groupVisible.put(groupId, next);
        for (int i = 0; i < getChildCount(); i++) {
            View child = getChildAt(i);
            if (groupId.equals(child.getTag())) {
                if (!next) {
                    controlPointers.remove(child);
                    if (child instanceof FclButtonView) {
                        ((FclButtonView) child).releaseAll();
                    } else if (child instanceof FclDirectionView) {
                        ((FclDirectionView) child).releaseAll();
                    }
                }
                child.setVisibility(next ? VISIBLE : GONE);
            }
        }
    }

    private final Runnable rebuildRunnable = this::rebuild;
    private final Runnable relayoutRunnable = this::requestLayout;

    private void scheduleRebuild() {
        removeCallbacks(rebuildRunnable);
        post(rebuildRunnable);
    }

    @Override
    protected void onAttachedToWindow() {
        super.onAttachedToWindow();
        long diagNow = diagAcquireLogTime();
        if (diagNow >= 0L) {
            diagLogI("fcl attach t=" + diagNow
                    + " vis=" + diagVisName(getVisibility())
                    + " viewHw=" + isHardwareAccelerated()
                    + " viewLayer=" + diagLayerName(getLayerType())
                    + " swSwitch=" + SOFTWARE_CONTROL_LAYERS
                    + " children=" + getChildCount()
                    + " size=" + getWidth() + "x" + getHeight());
        }
    }

    @Override
    protected void onDetachedFromWindow() {
        long diagNow = diagAcquireLogTime();
        if (diagNow >= 0L) {
            diagLogI("fcl detach t=" + diagNow
                    + " vis=" + diagVisName(getVisibility())
                    + " children=" + getChildCount()
                    + " draws=" + diagBtnDrawCount + "/" + diagDirDrawCount
                    + " mismatch=" + diagDrawMismatchCount
                    + " sup=" + diagSuppressedLogs);
        }
        removeCallbacks(rebuildRunnable);
        removeCallbacks(relayoutRunnable);
        dismissEditorDialogs();
        setEditMode(false);
        releaseAll();
        super.onDetachedFromWindow();
    }

    public void rebuild() {
        removeCallbacks(rebuildRunnable);
        if (controller == null) {
            boolean hadControls = !controls.isEmpty() || pendingRebuild;
            pendingRebuild = false;
            releaseAll();
            removeAllViews();
            controls.clear();
            groupVisible.clear();
            diagLastSwCount = -1;
            diagSeenBtnStates = 0;
            diagSeenDirStates = 0;
            if (hadControls) {
                long diagNow = diagAcquireLogTime();
                if (diagNow >= 0L) {
                    diagLogI("fcl rebuild t=" + diagNow
                            + " ctrl=none cleared=true");
                }
            }
            return;
        }
        int w = getWidth();
        int h = getHeight();
        if (w <= 0 || h <= 0) {
            // Defer until onSizeChanged reports valid dimensions; never spin-post.
            releaseAll();
            pendingRebuild = true;
            long diagNow = diagAcquireLogTime();
            if (diagNow >= 0L) {
                diagLogI("fcl rebuild t=" + diagNow
                        + " ctrl=" + controller.id + " deferred=true size=" + w + "x" + h
                        + " vis=" + diagVisName(getVisibility()));
            }
            return;
        }
        pendingRebuild = false;
        editDragPins.clear();
        releaseAll();
        removeAllViews();
        controls.clear();
        groupVisible.clear();
        diagLastSwCount = -1;
        diagSeenBtnStates = 0;
        diagSeenDirStates = 0;
        loadPositions();

        for (FclController.ViewGroup vg : controller.viewGroups) {
            boolean vis = "VISIBLE".equals(vg.visibility);
            groupVisible.put(vg.id, vis);
            for (FclController.Button btn : vg.buttons) {
                if ("EDIT".equals(btn.baseInfo.visibilityType)) continue;
                FclButtonView bv = new FclButtonView(getContext(), btn);
                bv.setTag(vg.id);
                bv.setVisibility(vis ? VISIBLE : GONE);
                addView(bv);
                controls.add(bv);
            }
            for (FclController.Direction dir : vg.directions) {
                if ("EDIT".equals(dir.baseInfo.visibilityType)) continue;
                FclDirectionView dv = new FclDirectionView(getContext(), dir);
                dv.setTag(vg.id);
                dv.setVisibility(vis ? VISIBLE : GONE);
                addView(dv);
                controls.add(dv);
            }
        }
        long diagNow = diagAcquireLogTime();
        if (diagNow >= 0L) {
            diagLogI("fcl rebuild t=" + diagNow
                    + " ctrl=" + controller.id
                    + " size=" + w + "x" + h
                    + " vis=" + diagVisName(getVisibility())
                    + " children=" + controls.size()
                    + " swSwitch=" + SOFTWARE_CONTROL_LAYERS
                    + " viewHw=" + isHardwareAccelerated());
        }
        requestLayout();
    }

    private void reloadController() {
        if (controller == null) return;
        FclController reloaded = FclController.load(getContext(), controller.id);
        if (reloaded != null) {
            controller = reloaded;
        }
        savedPositions.clear();
        pendingPositions.clear();
        writePositions();
        rebuild();
    }

    private void applyPendingPositionsToJson() {
        if (controller == null) return;
        for (Map.Entry<String, int[]> entry : pendingPositions.entrySet()) {
            JSONObject ctrl = controller.findControlJson(entry.getKey());
            if (ctrl == null) continue;
            int[] pos = entry.getValue();
            try {
                JSONObject base = ctrl.optJSONObject("baseInfo");
                if (base == null) {
                    base = new JSONObject();
                    ctrl.put("baseInfo", base);
                }
                base.put("xPosition", pos[0]);
                base.put("yPosition", pos[1]);
            } catch (Exception ignored) {
            }
        }
    }

    private void loadPositions() {
        savedPositions.clear();
        if (controller == null) return;
        SharedPreferences prefs = getContext().getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE);
        String raw = prefs.getString("fcl_pos_" + controller.id, null);
        if (raw == null || raw.isEmpty()) return;
        try {
            JSONObject obj = new JSONObject(raw);
            JSONArray names = obj.names();
            if (names == null) return;
            for (int i = 0; i < names.length(); i++) {
                String k = names.getString(i);
                JSONArray pair = obj.optJSONArray(k);
                if (pair != null && pair.length() >= 2) {
                    savedPositions.put(k, new int[]{pair.optInt(0, 0), pair.optInt(1, 0)});
                }
            }
        } catch (Exception ignored) {
        }
    }

    private void writePositions() {
        if (controller == null) return;
        SharedPreferences prefs = getContext().getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE);
        JSONObject obj = new JSONObject();
        for (Map.Entry<String, int[]> e : savedPositions.entrySet()) {
            try {
                obj.put(e.getKey(), new JSONArray().put(e.getValue()[0]).put(e.getValue()[1]));
            } catch (Exception ignored) {
            }
        }
        prefs.edit().putString("fcl_pos_" + controller.id, obj.toString()).apply();
    }

    static int[] resolveControlPosition(Map<String, int[]> pending,
                                        Map<String, int[]> saved,
                                        String id,
                                        int defaultX,
                                        int defaultY) {
        int[] pos = (pending != null && id != null) ? pending.get(id) : null;
        if (pos == null && saved != null && id != null) {
            pos = saved.get(id);
        }
        if (pos != null) {
            return pos;
        }
        return new int[]{defaultX, defaultY};
    }

    private int[] positionFor(String id, FclController.BaseInfo info) {
        return resolveControlPosition(pendingPositions, savedPositions, id, info.xPosition, info.yPosition);
    }

    private int childWidth(View child, int w, int h) {
        if (child instanceof FclButtonView) {
            return ((FclButtonView) child).data.baseInfo.widthPx(w, h, density);
        }
        if (child instanceof FclDirectionView) {
            return ((FclDirectionView) child).data.baseInfo.widthPx(w, h, density);
        }
        return 0;
    }

    private int childHeight(View child, int w, int h) {
        if (child instanceof FclButtonView) {
            return ((FclButtonView) child).data.baseInfo.heightPx(w, h, density);
        }
        if (child instanceof FclDirectionView) {
            return ((FclDirectionView) child).data.baseInfo.heightPx(w, h, density);
        }
        return 0;
    }

    /**
     * Rollback switch: set to false to restore the previous HWUI drawing for controls.
     * Controls only issue drawRoundRect/drawText, which the software Canvas fully supports.
     */
    static final boolean SOFTWARE_CONTROL_LAYERS = true;
    /** Per-control layer bitmap guard: never allocate a near-screen-sized layer. */
    static final int SOFTWARE_LAYER_MAX_AREA_PERCENT = 25;
    static final int SOFTWARE_LAYER_MAX_DIMENSION_PX = 4096;

    static boolean shouldUseSoftwareControlLayer(boolean enabled, int cw, int ch,
            int screenW, int screenH) {
        if (!enabled || cw <= 0 || ch <= 0 || screenW <= 0 || screenH <= 0) return false;
        if (cw > SOFTWARE_LAYER_MAX_DIMENSION_PX || ch > SOFTWARE_LAYER_MAX_DIMENSION_PX) {
            return false;
        }
        return (long) cw * ch * 100L <= (long) screenW * screenH * SOFTWARE_LAYER_MAX_AREA_PERCENT;
    }

    /** Only individual control children get a layer; this view and its parents stay untouched. */
    private void applyControlLayerType(View child, int cw, int ch, int screenW, int screenH) {
        if (!(child instanceof FclButtonView) && !(child instanceof FclDirectionView)) return;
        int type = shouldUseSoftwareControlLayer(SOFTWARE_CONTROL_LAYERS, cw, ch, screenW, screenH)
                ? LAYER_TYPE_SOFTWARE : LAYER_TYPE_NONE;
        if (child.getLayerType() != type) {
            child.setLayerType(type, null);
        }
    }

    @Override
    protected void onMeasure(int widthMeasureSpec, int heightMeasureSpec) {
        int w = MeasureSpec.getSize(widthMeasureSpec);
        int h = MeasureSpec.getSize(heightMeasureSpec);
        if (w <= 0 || h <= 0) {
            DisplayMetrics dm = getResources().getDisplayMetrics();
            w = dm.widthPixels;
            h = dm.heightPixels;
        }
        int swCount = 0;
        int noneCount = 0;
        int hwCount = 0;
        for (int i = 0; i < getChildCount(); i++) {
            View child = getChildAt(i);
            int cw = childWidth(child, w, h);
            int ch = childHeight(child, w, h);
            if (cw > 0 && ch > 0) {
                child.measure(
                        MeasureSpec.makeMeasureSpec(cw, MeasureSpec.EXACTLY),
                        MeasureSpec.makeMeasureSpec(ch, MeasureSpec.EXACTLY));
                applyControlLayerType(child, cw, ch, w, h);
            } else {
                child.measure(
                        MeasureSpec.makeMeasureSpec(0, MeasureSpec.UNSPECIFIED),
                        MeasureSpec.makeMeasureSpec(0, MeasureSpec.UNSPECIFIED));
                applyControlLayerType(child, 0, 0, w, h);
            }
            if (child instanceof FclButtonView || child instanceof FclDirectionView) {
                int lt = child.getLayerType();
                if (lt == LAYER_TYPE_SOFTWARE) swCount++;
                else if (lt == LAYER_TYPE_HARDWARE) hwCount++;
                else noneCount++;
            }
        }
        int viewLayer = getLayerType();
        boolean viewHw = isHardwareAccelerated();
        if ((swCount + noneCount + hwCount > 0 || diagLastSwCount > 0)
                && (swCount != diagLastSwCount || noneCount != diagLastNoneCount
                || hwCount != diagLastHwCount || w != diagLastMeasureW || h != diagLastMeasureH
                || viewLayer != diagLastViewLayer || viewHw != diagLastViewHw)) {
            long now = SystemClock.uptimeMillis();
            boolean gapOk = diagLastLayersLogMs < 0L
                    || now - diagLastLayersLogMs >= DIAG_LAYERS_GAP_MS;
            if (gapOk) {
                long diagNow = diagAcquireLogTime(false);
                if (diagNow >= 0L) {
                    diagLastSwCount = swCount;
                    diagLastNoneCount = noneCount;
                    diagLastHwCount = hwCount;
                    diagLastMeasureW = w;
                    diagLastMeasureH = h;
                    diagLastViewLayer = viewLayer;
                    diagLastViewHw = viewHw;
                    diagLastLayersLogMs = diagNow;
                    diagLogI("fcl layers t=" + diagNow
                            + " size=" + w + "x" + h
                            + " swSwitch=" + SOFTWARE_CONTROL_LAYERS
                            + " viewLayer=" + diagLayerName(viewLayer)
                            + " viewHw=" + viewHw
                            + " ctrlLayers(sw/none/hw)=" + swCount + "/" + noneCount + "/" + hwCount);
                }
            }
        }
        setMeasuredDimension(w, h);
    }

    @Override
    protected void onLayout(boolean changed, int left, int top, int right, int bottom) {
        int w = right - left;
        int h = bottom - top;
        for (int i = 0; i < getChildCount(); i++) {
            View child = getChildAt(i);
            if (child.getVisibility() == GONE) continue;
            int cw = child.getMeasuredWidth();
            int ch = child.getMeasuredHeight();
            int cx = 0;
            int cy = 0;
            if (child instanceof FclButtonView) {
                FclController.Button data = ((FclButtonView) child).data;
                int[] pos = positionFor(data.id, data.baseInfo);
                cx = layoutPxFor(pos[0], w, cw);
                cy = layoutPxFor(pos[1], h, ch);
            } else if (child instanceof FclDirectionView) {
                FclController.Direction data = ((FclDirectionView) child).data;
                int[] pos = positionFor(data.id, data.baseInfo);
                cx = layoutPxFor(pos[0], w, cw);
                cy = layoutPxFor(pos[1], h, ch);
            }
            boolean pinned = editDragPins.isPinned(child);
            int[] origin = resolveLayoutOrigin(pinned, child.getLeft(), child.getTop(), cx, cy);
            if (!pinned) {
                if (child.getTranslationX() != 0f) child.setTranslationX(0f);
                if (child.getTranslationY() != 0f) child.setTranslationY(0f);
            }
            child.layout(origin[0], origin[1], origin[0] + cw, origin[1] + ch);
        }
    }

    @Override
    protected void onSizeChanged(int w, int h, int oldw, int oldh) {
        super.onSizeChanged(w, h, oldw, oldh);
        if (w <= 0 || h <= 0 || controller == null) return;
        if (pendingRebuild || controls.isEmpty()) {
            if (getVisibility() == VISIBLE) {
                scheduleRebuild();
            } else {
                pendingRebuild = true;
            }
        } else if (w != oldw || h != oldh) {
            removeCallbacks(relayoutRunnable);
            post(relayoutRunnable);
        }
    }

    // =========================================================================
    // Multi-touch routing between FCL controls and underlying surface
    // =========================================================================

    static boolean isNonTouchscreenSource(int source, int toolType) {
        if (toolType == MotionEvent.TOOL_TYPE_MOUSE
                || toolType == MotionEvent.TOOL_TYPE_STYLUS
                || toolType == MotionEvent.TOOL_TYPE_ERASER) {
            return true;
        }
        if ((source & InputDevice.SOURCE_TOUCHSCREEN) == InputDevice.SOURCE_TOUCHSCREEN) {
            return false;
        }
        return source != 0;
    }

    static boolean isNonTouchscreenToolTypes(int source, int... toolTypes) {
        if (toolTypes == null || toolTypes.length == 0) {
            return isNonTouchscreenSource(source, MotionEvent.TOOL_TYPE_UNKNOWN);
        }
        for (int toolType : toolTypes) {
            if (isNonTouchscreenSource(source, toolType)) {
                return true;
            }
        }
        return false;
    }

    private static boolean isNonTouchscreenEvent(MotionEvent ev) {
        int source = ev.getSource();
        int count = ev.getPointerCount();
        if (count <= 0) {
            return isNonTouchscreenSource(source, MotionEvent.TOOL_TYPE_UNKNOWN);
        }
        for (int i = 0; i < count; i++) {
            if (isNonTouchscreenSource(source, ev.getToolType(i))) {
                return true;
            }
        }
        return false;
    }

    static boolean shouldHandleTouchEvent(int actionMasked, boolean nonTouchscreen) {
        return actionMasked == MotionEvent.ACTION_CANCEL || !nonTouchscreen;
    }

    static boolean shouldCancelTrackedOnNonTouch(int actionMasked,
                                                 boolean nonTouchscreen,
                                                 boolean hasTrackedPointers) {
        return nonTouchscreen && hasTrackedPointers;
    }

    static boolean canUseCancelEventMetadata(boolean refreshCoordsFromEvent,
                                             int eventSource,
                                             boolean eventNonTouchscreen) {
        return refreshCoordsFromEvent && eventSource != 0 && !eventNonTouchscreen;
    }

    static int resolveSurfaceCancelSource(int savedSource, int eventSource, boolean useEventMeta) {
        int candidate = useEventMeta ? eventSource : savedSource;
        if (candidate == 0 || isNonTouchscreenSource(candidate, MotionEvent.TOOL_TYPE_UNKNOWN)) {
            return InputDevice.SOURCE_TOUCHSCREEN;
        }
        return candidate;
    }

    static int resolveSurfaceCancelToolType(int toolType) {
        if (toolType == MotionEvent.TOOL_TYPE_MOUSE
                || toolType == MotionEvent.TOOL_TYPE_STYLUS
                || toolType == MotionEvent.TOOL_TYPE_ERASER) {
            return MotionEvent.TOOL_TYPE_FINGER;
        }
        return toolType;
    }

    static boolean isControlStillHoldingPointer(Integer beforePointerId,
                                                Integer afterPointerId,
                                                boolean stillVisible) {
        if (!stillVisible) {
            return false;
        }
        if (beforePointerId != null) {
            return beforePointerId.equals(afterPointerId);
        }
        return true;
    }

    static boolean canPromptExitEditMode(boolean editMode, boolean attached, boolean hasOpenDialog) {
        return editMode && attached && !hasOpenDialog;
    }

    static final int DIALOG_BACK_PASS = 0;
    static final int DIALOG_BACK_CLEAR_AND_PASS = 1;
    static final int DIALOG_BACK_CONSUME_KEEP_PENDING = 2;
    static final int DIALOG_BACK_CONSUME_AND_CLEAR = 3;

    static int evaluateDialogOpeningBack(boolean openingBackPending,
                                         boolean wildcard,
                                         int triggerDeviceId,
                                         long triggerDownTime,
                                         int keyCode,
                                         int action,
                                         int repeatCount,
                                         int eventDeviceId,
                                         long eventDownTime) {
        if (!openingBackPending || keyCode != KeyEvent.KEYCODE_BACK) {
            return DIALOG_BACK_PASS;
        }
        boolean matches = wildcard
                || (eventDeviceId == triggerDeviceId && eventDownTime == triggerDownTime);
        if (action == KeyEvent.ACTION_DOWN) {
            if (repeatCount > 0) {
                return matches ? DIALOG_BACK_CONSUME_KEEP_PENDING : DIALOG_BACK_PASS;
            }
            return DIALOG_BACK_CLEAR_AND_PASS;
        }
        if (action == KeyEvent.ACTION_UP) {
            return matches ? DIALOG_BACK_CONSUME_AND_CLEAR : DIALOG_BACK_PASS;
        }
        return DIALOG_BACK_PASS;
    }

    @Override
    public boolean dispatchTouchEvent(MotionEvent ev) {
        if (controller != null && getVisibility() == VISIBLE && !editMode
                && surfaceForwarder != null) {
            int action = ev.getActionMasked();
            boolean nonTouch = isNonTouchscreenEvent(ev);
            boolean hasActive = !controlPointers.isEmpty() || !surfacePointers.isEmpty();
            if (action == MotionEvent.ACTION_CANCEL) {
                if (nonTouch) {
                    if (shouldCancelTrackedOnNonTouch(action, nonTouch, hasActive)) {
                        cancelTrackedControlsAndSurface(ev, false);
                    }
                    return hasActive;
                }
                routeTouchEvent(ev);
                return true;
            }
            if (!shouldHandleTouchEvent(action, nonTouch)) {
                if (shouldCancelTrackedOnNonTouch(action, nonTouch, hasActive)) {
                    cancelTrackedControlsAndSurface(ev, false);
                }
                return false;
            }
            if (action == MotionEvent.ACTION_DOWN && hitPassThrough(ev)) {
                // A DOWN carries only the new pointer, so it cannot cancel the older tracked
                // pointers with correct coordinates; tear everything down with the original
                // force semantics (also clears autoKeep latches) instead.
                if (shouldForceReleaseOnPassThroughDown(hasActive)) {
                    releaseAll();
                }
                return false;
            }
            routeTouchEvent(ev);
            return true;
        }
        return super.dispatchTouchEvent(ev);
    }

    static boolean shouldForceReleaseOnPassThroughDown(boolean hasActive) {
        return hasActive;
    }

    private boolean hitPassThrough(MotionEvent ev) {
        if (passThroughViews.isEmpty()) return false;
        for (int i = 0; i < ev.getPointerCount(); i++) {
            float x = ev.getX(i);
            float y = ev.getY(i);
            for (View v : passThroughViews) {
                if (v != null && v.getVisibility() == VISIBLE
                        && x >= v.getX() && x <= v.getX() + v.getWidth()
                        && y >= v.getY() && y <= v.getY() + v.getHeight()) {
                    return true;
                }
            }
        }
        return false;
    }

    private View controlAt(float x, float y) {
        for (int i = getChildCount() - 1; i >= 0; i--) {
            View child = getChildAt(i);
            if (child.getVisibility() != VISIBLE) continue;
            if (x >= child.getX() && x <= child.getX() + child.getWidth()
                    && y >= child.getY() && y <= child.getY() + child.getHeight()) {
                return child;
            }
        }
        return null;
    }

    private View controlByPointerId(int pointerId) {
        for (Map.Entry<View, Integer> e : controlPointers.entrySet()) {
            if (e.getValue() == pointerId) return e.getKey();
        }
        return null;
    }

    private int pointerIndex(MotionEvent ev, int pointerId) {
        for (int i = 0; i < ev.getPointerCount(); i++) {
            if (ev.getPointerId(i) == pointerId) return i;
        }
        return -1;
    }

    private void routeTouchEvent(MotionEvent ev) {
        int action = ev.getActionMasked();
        int idx = ev.getActionIndex();
        View hit = (ev.getPointerCount() > 0 && idx >= 0 && idx < ev.getPointerCount())
                ? controlAt(ev.getX(idx), ev.getY(idx)) : null;

        switch (action) {
            case MotionEvent.ACTION_DOWN: {
                // New gesture starts with a single pointer; drop any stale tracking
                // left behind if an earlier stream ended without UP/CANCEL.
                if (!controlPointers.isEmpty()) {
                    for (View stale : new ArrayList<>(controlPointers.keySet())) {
                        dispatchControl(stale, ev, MotionEvent.ACTION_CANCEL, 0);
                    }
                    controlPointers.clear();
                }
                if (!surfacePointers.isEmpty()) {
                    cancelSurfacePointers(ev, false);
                }
                if (hit != null) {
                    controlPointers.put(hit, ev.getPointerId(idx));
                    dispatchControl(hit, ev, MotionEvent.ACTION_DOWN, idx);
                } else {
                    surfacePointerDown(ev, idx);
                }
                break;
            }
            case MotionEvent.ACTION_POINTER_DOWN: {
                if (hit != null) {
                    // Ignore a second finger landing on a control already held by another pointer.
                    if (!controlPointers.containsKey(hit)) {
                        controlPointers.put(hit, ev.getPointerId(idx));
                        dispatchControl(hit, ev, MotionEvent.ACTION_DOWN, idx);
                    }
                } else {
                    surfacePointerDown(ev, idx);
                }
                break;
            }
            case MotionEvent.ACTION_MOVE: {
                for (Map.Entry<View, Integer> entry : new ArrayList<>(controlPointers.entrySet())) {
                    int pIdx = pointerIndex(ev, entry.getValue());
                    if (pIdx >= 0) {
                        dispatchControl(entry.getKey(), ev, MotionEvent.ACTION_MOVE, pIdx);
                    }
                }
                forwardSurface(ev, MotionEvent.ACTION_MOVE, -1);
                break;
            }
            case MotionEvent.ACTION_UP:
            case MotionEvent.ACTION_POINTER_UP: {
                int pid = ev.getPointerId(idx);
                View ctrl = controlByPointerId(pid);
                if (ctrl != null) {
                    dispatchControl(ctrl, ev, MotionEvent.ACTION_UP, idx);
                    controlPointers.remove(ctrl);
                } else if (surfacePointers.containsKey(pid)) {
                    int outAction = surfacePointers.size() == 1
                            ? MotionEvent.ACTION_UP : MotionEvent.ACTION_POINTER_UP;
                    forwardSurface(ev, outAction, pid);
                    surfacePointers.remove(pid);
                    if (surfacePointers.isEmpty()) {
                        surfaceDownTime = 0L;
                    }
                }
                if (action == MotionEvent.ACTION_UP) {
                    if (!controlPointers.isEmpty()) {
                        for (View stale : new ArrayList<>(controlPointers.keySet())) {
                            dispatchControl(stale, ev, MotionEvent.ACTION_CANCEL, idx);
                        }
                        controlPointers.clear();
                    }
                    if (!surfacePointers.isEmpty()) {
                        cancelSurfacePointers(ev, false);
                    }
                }
                break;
            }
            case MotionEvent.ACTION_CANCEL: {
                cancelTrackedControlsAndSurface(ev, true);
                break;
            }
        }
    }

    private void dispatchControl(View control, MotionEvent ev, int action, int pointerIdx) {
        float lx = ev.getX(pointerIdx) - control.getX();
        float ly = ev.getY(pointerIdx) - control.getY();
        MotionEvent local = MotionEvent.obtain(
                ev.getDownTime(), ev.getEventTime(), action, lx, ly, ev.getMetaState());
        try {
            control.onTouchEvent(local);
        } finally {
            local.recycle();
        }
    }

    private void updateSurfaceStreamMeta(MotionEvent ev) {
        int src = ev.getSource();
        if (src != 0 && !isNonTouchscreenSource(src, MotionEvent.TOOL_TYPE_UNKNOWN)) {
            surfaceSource = src;
        }
        surfaceDeviceId = ev.getDeviceId();
        surfaceMetaState = ev.getMetaState();
        surfaceXPrecision = ev.getXPrecision();
        surfaceYPrecision = ev.getYPrecision();
        surfaceEdgeFlags = ev.getEdgeFlags();
        surfaceFlags = ev.getFlags();
    }

    private void surfacePointerDown(MotionEvent ev, int idx) {
        int pid = ev.getPointerId(idx);
        if (surfacePointers.containsKey(pid)) return;
        boolean firstSurfacePointer = surfacePointers.isEmpty();
        if (firstSurfacePointer) {
            surfaceDownTime = (ev.getActionMasked() == MotionEvent.ACTION_DOWN)
                    ? ev.getDownTime() : ev.getEventTime();
        }
        TrackedSurfacePointer tracked = new TrackedSurfacePointer();
        ev.getPointerProperties(idx, tracked.props);
        ev.getPointerCoords(idx, tracked.coords);
        surfacePointers.put(pid, tracked);
        updateSurfaceStreamMeta(ev);
        int outAction = firstSurfacePointer
                ? MotionEvent.ACTION_DOWN : MotionEvent.ACTION_POINTER_DOWN;
        forwardSurface(ev, outAction, pid);
    }

    private void cancelSurfacePointers(MotionEvent sourceEv, boolean refreshCoordsFromEvent) {
        if (surfacePointers.isEmpty()) {
            surfaceDownTime = 0L;
            return;
        }
        List<TrackedSurfacePointer> snapshot = new ArrayList<>(surfacePointers.values());
        long downTime = surfaceDownTime;
        int source = surfaceSource;
        int deviceId = surfaceDeviceId;
        int metaState = surfaceMetaState;
        float xPrec = surfaceXPrecision;
        float yPrec = surfaceYPrecision;
        int edgeFlags = surfaceEdgeFlags;
        int flags = surfaceFlags;

        surfacePointers.clear();
        surfaceDownTime = 0L;

        if (surfaceForwarder == null) return;

        boolean sourceEvNonTouch = sourceEv != null && isNonTouchscreenEvent(sourceEv);
        boolean useEventMeta = canUseCancelEventMetadata(
                refreshCoordsFromEvent,
                sourceEv != null ? sourceEv.getSource() : 0,
                sourceEvNonTouch);
        int count = snapshot.size();
        MotionEvent.PointerProperties[] props = new MotionEvent.PointerProperties[count];
        MotionEvent.PointerCoords[] coords = new MotionEvent.PointerCoords[count];
        for (int i = 0; i < count; i++) {
            TrackedSurfacePointer tracked = snapshot.get(i);
            MotionEvent.PointerProperties p = new MotionEvent.PointerProperties();
            MotionEvent.PointerCoords c = new MotionEvent.PointerCoords();
            int pIdx = useEventMeta ? pointerIndex(sourceEv, tracked.props.id) : -1;
            if (pIdx >= 0) {
                sourceEv.getPointerProperties(pIdx, p);
                sourceEv.getPointerCoords(pIdx, c);
            } else {
                p.copyFrom(tracked.props);
                c.copyFrom(tracked.coords);
            }
            p.toolType = resolveSurfaceCancelToolType(p.toolType);
            props[i] = p;
            coords[i] = c;
        }
        long eventTime = sourceEv != null ? sourceEv.getEventTime() : SystemClock.uptimeMillis();
        long effectiveDownTime = downTime > 0L ? downTime : eventTime;
        if (eventTime < effectiveDownTime) {
            eventTime = effectiveDownTime;
        }
        int effectiveMeta = useEventMeta ? sourceEv.getMetaState() : metaState;
        float effectiveXPrec = useEventMeta ? sourceEv.getXPrecision() : xPrec;
        float effectiveYPrec = useEventMeta ? sourceEv.getYPrecision() : yPrec;
        int effectiveDeviceId = useEventMeta ? sourceEv.getDeviceId() : deviceId;
        int effectiveEdgeFlags = useEventMeta ? sourceEv.getEdgeFlags() : edgeFlags;
        int effectiveSource = resolveSurfaceCancelSource(
                source,
                sourceEv != null ? sourceEv.getSource() : 0,
                useEventMeta);
        int effectiveFlags = useEventMeta ? sourceEv.getFlags() : flags;

        MotionEvent cancel = MotionEvent.obtain(
                effectiveDownTime, eventTime, MotionEvent.ACTION_CANCEL,
                count, props, coords,
                effectiveMeta, 0, effectiveXPrec, effectiveYPrec,
                effectiveDeviceId, effectiveEdgeFlags, effectiveSource, effectiveFlags);
        try {
            surfaceForwarder.onSurfaceTouch(cancel);
        } finally {
            cancel.recycle();
        }
    }

    private void forwardSurface(MotionEvent ev, int maskedAction, int actionPointerId) {
        if (surfaceForwarder == null || surfacePointers.isEmpty()) return;
        int count = 0;
        int actionIndex = -1;
        for (int i = 0; i < ev.getPointerCount(); i++) {
            int pid = ev.getPointerId(i);
            TrackedSurfacePointer tracked = surfacePointers.get(pid);
            if (tracked != null) {
                ev.getPointerProperties(i, tracked.props);
                ev.getPointerCoords(i, tracked.coords);
                if (pid == actionPointerId) actionIndex = count;
                count++;
            }
        }
        if (count == 0) return;
        if ((maskedAction == MotionEvent.ACTION_POINTER_DOWN || maskedAction == MotionEvent.ACTION_POINTER_UP)
                && actionIndex < 0) {
            return;
        }
        updateSurfaceStreamMeta(ev);

        int action = maskedAction;
        if (action == MotionEvent.ACTION_POINTER_DOWN && count == 1) {
            action = MotionEvent.ACTION_DOWN;
        } else if (action == MotionEvent.ACTION_POINTER_UP && count == 1) {
            action = MotionEvent.ACTION_UP;
        }
        if (action == MotionEvent.ACTION_POINTER_DOWN || action == MotionEvent.ACTION_POINTER_UP) {
            action |= (actionIndex << MotionEvent.ACTION_POINTER_INDEX_SHIFT);
        }
        long downTime = surfaceDownTime > 0L ? surfaceDownTime : ev.getDownTime();

        MotionEvent copy;
        if (count == ev.getPointerCount()
                && action == ev.getAction()
                && downTime == ev.getDownTime()) {
            // Preserve classification, history, and native event metadata when all
            // pointers belong to the desktop surface without action/downTime rewrite.
            copy = MotionEvent.obtain(ev);
        } else {
            MotionEvent.PointerProperties[] props = new MotionEvent.PointerProperties[count];
            MotionEvent.PointerCoords[] coords = new MotionEvent.PointerCoords[count];
            int out = 0;
            for (int i = 0; i < ev.getPointerCount(); i++) {
                int pid = ev.getPointerId(i);
                if (!surfacePointers.containsKey(pid)) continue;
                MotionEvent.PointerProperties p = new MotionEvent.PointerProperties();
                MotionEvent.PointerCoords c = new MotionEvent.PointerCoords();
                ev.getPointerProperties(i, p);
                ev.getPointerCoords(i, c);
                props[out] = p;
                coords[out] = c;
                out++;
            }
            copy = MotionEvent.obtain(
                    downTime, ev.getEventTime(), action, count, props, coords,
                    ev.getMetaState(), ev.getButtonState(), ev.getXPrecision(), ev.getYPrecision(),
                    ev.getDeviceId(), ev.getEdgeFlags(), ev.getSource(), ev.getFlags());
        }
        try {
            surfaceForwarder.onSurfaceTouch(copy);
        } finally {
            copy.recycle();
        }
    }

    // =========================================================================
    // Keycode / mouse dispatch
    // =========================================================================

    private void sendFclKey(int keycode, int action) {
        if (bridge == null || keycode <= 0) return;
        boolean pressed = (action == 0);
        if (keycode == FCL_MOUSE_LEFT) {
            bridge.mouseButton(EV_BTN_LEFT, pressed);
        } else if (keycode == FCL_MOUSE_MIDDLE) {
            bridge.mouseButton(EV_BTN_MIDDLE, pressed);
        } else if (keycode == FCL_MOUSE_RIGHT) {
            bridge.mouseButton(EV_BTN_RIGHT, pressed);
        } else if (keycode == FCL_MOUSE_SCROLL_UP) {
            if (pressed) bridge.mouseScroll(0, -10.0f);
        } else if (keycode == FCL_MOUSE_SCROLL_DOWN) {
            if (pressed) bridge.mouseScroll(0, 10.0f);
        } else {
            bridge.key(action, keycode);
        }
    }

    // =========================================================================
    // Helpers for UI and editing
    // =========================================================================

    private int dp(float dp) {
        return Math.round(dp * density);
    }

    private static float clamp(float v, float min, float max) {
        return Math.max(min, Math.min(max, v));
    }

    private static int parseIntClamped(String s, int fallback, int min, int max) {
        try {
            int v = Integer.parseInt(s.trim());
            return Math.max(min, Math.min(max, v));
        } catch (Exception e) {
            return fallback;
        }
    }

    public static String keycodeLabel(int code) {
        for (Object[] e : KEYCODE_ENTRIES) {
            if ((Integer) e[0] == code) return (String) e[1];
        }
        return String.valueOf(code);
    }

    private static String joinCodes(List<Integer> codes) {
        if (codes == null || codes.isEmpty()) return "未设置";
        StringBuilder sb = new StringBuilder();
        for (int i = 0; i < codes.size(); i++) {
            if (i > 0) sb.append(" + ");
            sb.append(keycodeLabel(codes.get(i)));
        }
        return sb.toString();
    }

    private JSONObject groupJsonForControl(String controlId) {
        if (controller == null) return null;
        JSONArray groups = controller.rootJson().optJSONArray("viewGroups");
        if (groups == null) return null;
        for (int i = 0; i < groups.length(); i++) {
            JSONObject g = groups.optJSONObject(i);
            JSONObject vd = g != null ? g.optJSONObject("viewData") : null;
            if (vd == null) continue;
            JSONArray btns = vd.optJSONArray("buttonList");
            if (btns != null) {
                for (int j = 0; j < btns.length(); j++) {
                    JSONObject b = btns.optJSONObject(j);
                    if (b != null && controlId.equals(b.optString("id"))) return g;
                }
            }
            JSONArray dirs = vd.optJSONArray("directionList");
            if (dirs != null) {
                for (int j = 0; j < dirs.length(); j++) {
                    JSONObject d = dirs.optJSONObject(j);
                    if (d != null && controlId.equals(d.optString("id"))) return g;
                }
            }
        }
        return controller.firstEditableGroupJson();
    }

    private GradientDrawable roundedDrawable(int fillColor, int radiusDp) {
        GradientDrawable d = new GradientDrawable();
        d.setColor(fillColor);
        d.setCornerRadius(dp(radiusDp));
        return d;
    }

    private GradientDrawable roundedStrokeDrawable(int fillColor, int strokeColor, int strokeDp, int radiusDp) {
        GradientDrawable d = new GradientDrawable();
        d.setColor(fillColor);
        d.setStroke(dp(strokeDp), strokeColor);
        d.setCornerRadius(dp(radiusDp));
        return d;
    }

    private Drawable rippleDrawable(int fillColor, int rippleColor, int strokeColor, int radiusDp) {
        GradientDrawable content = strokeColor != 0
                ? roundedStrokeDrawable(fillColor, strokeColor, 1, radiusDp)
                : roundedDrawable(fillColor, radiusDp);
        return new RippleDrawable(ColorStateList.valueOf(rippleColor), content, null);
    }

    private void prepareButton(Button btn, String text) {
        btn.setText(text);
        btn.setAllCaps(false);
        btn.setTextSize(13f);
        btn.setTypeface(null, Typeface.BOLD);
        btn.setMinHeight(0);
        btn.setMinimumHeight(dp(38));
        btn.setMinWidth(0);
        btn.setPadding(dp(14), dp(8), dp(14), dp(8));
    }

    private Button accentButton(String text) {
        Button b = new Button(getContext());
        prepareButton(b, text);
        b.setTextColor(Color.WHITE);
        b.setBackground(rippleDrawable(UI_ACCENT, 0x33FFFFFF, 0, 10));
        return b;
    }

    private Button dangerButton(String text) {
        Button b = new Button(getContext());
        prepareButton(b, text);
        b.setTextColor(UI_DANGER);
        b.setBackground(rippleDrawable(0x14D83A52, UI_DANGER_SOFT, UI_DANGER, 10));
        return b;
    }

    private Button ghostButton(String text) {
        Button b = new Button(getContext());
        prepareButton(b, text);
        b.setTextColor(UI_TEXT);
        b.setBackground(rippleDrawable(UI_SURFACE_ALT, UI_ACCENT_SOFT, UI_BORDER, 10));
        return b;
    }

    private Button tabButton(String text, boolean selected) {
        Button b = new Button(getContext());
        prepareButton(b, text);
        setTabSelected(b, selected);
        return b;
    }

    private void setTabSelected(Button b, boolean selected) {
        b.setTextColor(selected ? Color.WHITE : UI_TEXT_MUTED);
        b.setBackground(selected
                ? roundedDrawable(UI_ACCENT, 8)
                : roundedStrokeDrawable(UI_SURFACE_ALT, UI_BORDER, 1, 8));
    }

    private View divider() {
        View v = new View(getContext());
        v.setBackgroundColor(UI_BORDER);
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, Math.max(1, dp(1)));
        lp.topMargin = dp(8);
        lp.bottomMargin = dp(8);
        v.setLayoutParams(lp);
        return v;
    }

    private TextView sectionHeader(String text) {
        TextView tv = new TextView(getContext());
        tv.setText(text);
        tv.setTextSize(12f);
        tv.setTypeface(null, Typeface.BOLD);
        tv.setTextColor(UI_ACCENT);
        tv.setPadding(0, dp(8), 0, dp(4));
        return tv;
    }

    private TextView formLabel(String text) {
        TextView tv = new TextView(getContext());
        tv.setText(text);
        tv.setTextSize(13f);
        tv.setTextColor(UI_TEXT);
        return tv;
    }

    private EditText fclEditText(String value) {
        EditText et = new EditText(getContext());
        et.setText(value != null ? value : "");
        et.setTextSize(13f);
        et.setTextColor(UI_TEXT);
        et.setHintTextColor(UI_TEXT_MUTED);
        et.setSingleLine(true);
        et.setPadding(dp(10), dp(8), dp(10), dp(8));
        et.setBackground(roundedStrokeDrawable(UI_SURFACE_ALT, UI_BORDER, 1, 8));
        return et;
    }

    private Spinner fclSpinner(List<String> items) {
        Spinner sp = new Spinner(getContext());
        ArrayAdapter<String> adapter = new ArrayAdapter<String>(
                getContext(), android.R.layout.simple_spinner_item, items) {
            private TextView styleView(View view, boolean dropdown) {
                TextView tv = (TextView) view;
                tv.setTextColor(UI_TEXT);
                tv.setTextSize(13f);
                tv.setPadding(dp(10), dp(dropdown ? 10 : 8), dp(10), dp(dropdown ? 10 : 8));
                if (dropdown) tv.setBackgroundColor(UI_SURFACE_ALT);
                return tv;
            }

            @Override
            public View getView(int position, View convertView, ViewGroup parent) {
                return styleView(super.getView(position, convertView, parent), false);
            }

            @Override
            public View getDropDownView(int position, View convertView, ViewGroup parent) {
                return styleView(super.getDropDownView(position, convertView, parent), true);
            }
        };
        sp.setAdapter(adapter);
        sp.setBackground(roundedStrokeDrawable(UI_SURFACE_ALT, UI_BORDER, 1, 8));
        return sp;
    }

    private LinearLayout formRow(View left, View right) {
        LinearLayout row = new LinearLayout(getContext());
        row.setOrientation(LinearLayout.HORIZONTAL);
        row.setGravity(Gravity.CENTER_VERTICAL);
        LinearLayout.LayoutParams rlp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        rlp.topMargin = dp(6);
        row.setLayoutParams(rlp);

        LinearLayout.LayoutParams llp = new LinearLayout.LayoutParams(
                0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f);
        llp.setMarginEnd(dp(10));
        row.addView(left, llp);

        LinearLayout.LayoutParams rrlp = new LinearLayout.LayoutParams(
                0, ViewGroup.LayoutParams.WRAP_CONTENT, 1.4f);
        row.addView(right, rrlp);
        return row;
    }

    private LinearLayout createEditorCard(String title, String subtitle) {
        LinearLayout card = new LinearLayout(getContext());
        card.setOrientation(LinearLayout.VERTICAL);
        card.setBackground(roundedStrokeDrawable(UI_SURFACE, UI_BORDER, 1, 16));
        card.setPadding(dp(16), dp(14), dp(16), dp(14));

        TextView t = new TextView(getContext());
        t.setText(title);
        t.setTextSize(16f);
        t.setTypeface(null, Typeface.BOLD);
        t.setTextColor(UI_TEXT);
        card.addView(t);

        if (subtitle != null && !subtitle.isEmpty()) {
            TextView sub = new TextView(getContext());
            sub.setText(subtitle);
            sub.setTextSize(12f);
            sub.setTextColor(UI_TEXT_MUTED);
            sub.setPadding(0, dp(2), 0, dp(6));
            card.addView(sub);
        }
        return card;
    }

    private Dialog createEditorDialog(View content) {
        return createEditorDialog(content, true);
    }

    private Dialog createEditorDialog(View content, boolean wide) {
        Dialog dialog = new Dialog(getContext());
        dialog.requestWindowFeature(Window.FEATURE_NO_TITLE);
        FrameLayout wrapper = new FrameLayout(getContext());
        wrapper.setPadding(dp(12), dp(12), dp(12), dp(12));
        wrapper.addView(content, new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));
        dialog.setContentView(wrapper);
        Window win = dialog.getWindow();
        if (win != null) {
            win.setBackgroundDrawable(new ColorDrawable(Color.TRANSPARENT));
            DisplayMetrics dm = getResources().getDisplayMetrics();
            int maxW = wide ? Math.min(dp(520), (int) (dm.widthPixels * 0.92f))
                    : Math.min(dp(380), (int) (dm.widthPixels * 0.88f));
            win.setLayout(maxW, WindowManager.LayoutParams.WRAP_CONTENT);
        }
        return dialog;
    }

    /** True while any editor or edit-exit dialog is open (it owns window focus). */
    public boolean hasOpenEditorDialog() {
        return hasOpenOverlayDialog();
    }

    private boolean hasOpenOverlayDialog() {
        boolean hadAny = !openEditorDialogs.isEmpty();
        if (exitEditDialog != null) {
            if (exitEditDialog.isShowing()) {
                return true;
            }
            exitEditDialog.setOnDismissListener(null);
            exitEditDialog.setOnKeyListener(null);
            exitEditDialog = null;
        }
        for (int i = openEditorDialogs.size() - 1; i >= 0; i--) {
            Dialog d = openEditorDialogs.get(i);
            if (d != null && d.isShowing()) {
                return true;
            }
            if (d != null) {
                d.setOnDismissListener(null);
                d.setOnKeyListener(null);
            }
            openEditorDialogs.remove(i);
        }
        if (hadAny && openEditorDialogs.isEmpty() && bridge != null) {
            bridge.setEditorDialogOpen(false);
        }
        return false;
    }

    public void dismissEditorDialogs() {
        boolean hadDialogs = !openEditorDialogs.isEmpty() || exitEditDialog != null;
        if (!hadDialogs) return;
        List<Dialog> snapshot = new ArrayList<>(openEditorDialogs);
        if (exitEditDialog != null && !snapshot.contains(exitEditDialog)) {
            snapshot.add(exitEditDialog);
        }
        openEditorDialogs.clear();
        exitEditDialog = null;
        for (int i = snapshot.size() - 1; i >= 0; i--) {
            Dialog dialog = snapshot.get(i);
            try {
                dialog.setOnDismissListener(null);
                dialog.setOnKeyListener(null);
                if (dialog.isShowing()) {
                    dialog.dismiss();
                }
            } catch (Exception ignored) {
            }
        }
        if (bridge != null) {
            bridge.setEditorDialogOpen(false);
        }
    }

    static boolean untrackOverlayDialog(List<?> openDialogs, Object dialog) {
        if (openDialogs == null || dialog == null) {
            return false;
        }
        boolean removed = openDialogs.remove(dialog);
        return removed && openDialogs.isEmpty();
    }

    private void cleanupOverlayDialog(Dialog dialog) {
        if (dialog == null) return;
        dialog.setOnDismissListener(null);
        dialog.setOnKeyListener(null);
        if (exitEditDialog == dialog) {
            exitEditDialog = null;
        }
        if (untrackOverlayDialog(openEditorDialogs, dialog) && bridge != null) {
            bridge.setEditorDialogOpen(false);
        }
    }

    private boolean showOverlayDialog(Dialog dialog) {
        if (!isAttachedToWindow()) return false;
        if (!openEditorDialogs.contains(dialog)) {
            openEditorDialogs.add(dialog);
        }
        if (openEditorDialogs.size() == 1 && bridge != null) {
            bridge.setEditorDialogOpen(true);
        }
        dialog.setOnDismissListener(ignored -> cleanupOverlayDialog(dialog));
        try {
            dialog.show();
            return true;
        } catch (Exception e) {
            Log.e(TAG, "showOverlayDialog failed", e);
            cleanupOverlayDialog(dialog);
            return false;
        }
    }

    /** @return true only when this call opened a new exit-edit dialog. */
    public boolean promptExitEditMode() {
        return promptExitEditMode(false, false, 0, 0L, null);
    }

    /** @return true only when this call opened a new exit-edit dialog. */
    public boolean promptExitEditMode(KeyEvent triggerEvent, Runnable onOpeningBackConsumed) {
        boolean wildcard = triggerEvent == null;
        int deviceId = triggerEvent != null ? triggerEvent.getDeviceId() : 0;
        long downTime = triggerEvent != null ? triggerEvent.getDownTime() : 0L;
        return promptExitEditMode(true, wildcard, deviceId, downTime, onOpeningBackConsumed);
    }

    private boolean promptExitEditMode(boolean openedByBack,
                                    boolean wildcard,
                                    int triggerDeviceId,
                                    long triggerDownTime,
                                    Runnable onOpeningBackConsumed) {
        if (!canPromptExitEditMode(editMode, isAttachedToWindow(), hasOpenOverlayDialog())) return false;
        LinearLayout card = createEditorCard("保存修改？", "退出编辑模式前，请处理尚未保存的位置调整");

        TextView desc = new TextView(getContext());
        desc.setText("保存会把当前拖动位置写入所选控制器；不保存只放弃尚未保存的拖动。");
        desc.setTextSize(13f);
        desc.setTextColor(UI_TEXT);
        desc.setLineSpacing(0f, 1.15f);
        desc.setPadding(dp(2), dp(6), dp(2), dp(8));
        card.addView(desc);

        card.addView(divider());

        LinearLayout actions = new LinearLayout(getContext());
        actions.setOrientation(LinearLayout.HORIZONTAL);
        actions.setGravity(Gravity.END);
        actions.setPadding(0, dp(4), 0, 0);

        Button btnContinue = ghostButton("继续编辑");
        Button btnDiscard = dangerButton("不保存");
        Button btnSave = accentButton("保存");

        actions.addView(btnContinue);
        LinearLayout.LayoutParams m1 = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        m1.setMarginStart(dp(8));
        actions.addView(btnDiscard, m1);

        LinearLayout.LayoutParams m2 = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        m2.setMarginStart(dp(8));
        actions.addView(btnSave, m2);

        card.addView(actions);
        Dialog dialog = createEditorDialog(card, false);
        if (openedByBack) {
            final boolean[] openingBackPending = new boolean[]{true};
            dialog.setOnKeyListener((d, keyCode, keyEvent) -> {
                if (!openingBackPending[0] || keyEvent == null || keyCode != KeyEvent.KEYCODE_BACK) {
                    return false;
                }
                int decision = evaluateDialogOpeningBack(
                        openingBackPending[0], wildcard, triggerDeviceId, triggerDownTime,
                        keyCode, keyEvent.getAction(), keyEvent.getRepeatCount(),
                        keyEvent.getDeviceId(), keyEvent.getDownTime());
                if (decision == DIALOG_BACK_CLEAR_AND_PASS) {
                    openingBackPending[0] = false;
                    if (onOpeningBackConsumed != null) {
                        onOpeningBackConsumed.run();
                    }
                    return false;
                }
                if (decision == DIALOG_BACK_CONSUME_KEEP_PENDING) {
                    return true;
                }
                if (decision == DIALOG_BACK_CONSUME_AND_CLEAR) {
                    openingBackPending[0] = false;
                    if (onOpeningBackConsumed != null) {
                        onOpeningBackConsumed.run();
                    }
                    return true;
                }
                return false;
            });
        }
        btnContinue.setOnClickListener(v -> dialog.dismiss());
        btnDiscard.setOnClickListener(v -> {
            dialog.dismiss();
            discardPositions();
        });
        btnSave.setOnClickListener(v -> {
            dialog.dismiss();
            saveEdit();
        });
        exitEditDialog = dialog;
        if (!showOverlayDialog(dialog)) {
            dialog.setOnDismissListener(null);
            dialog.setOnKeyListener(null);
            if (exitEditDialog == dialog) {
                exitEditDialog = null;
            }
            return false;
        }
        return true;
    }

    private void openKeycodePicker(List<Integer> targetCodes, Runnable onApplied) {
        List<Integer> working = new ArrayList<>(targetCodes);
        LinearLayout card = createEditorCard("选择键码", "支持多选；取消不会改动原来的键位");

        TextView preview = new TextView(getContext());
        preview.setTextSize(12f);
        preview.setTextColor(UI_ACCENT);
        preview.setPadding(dp(2), dp(2), dp(2), dp(6));
        preview.setText("已选：" + joinCodes(working));
        card.addView(preview);

        LinearLayout searchBar = new LinearLayout(getContext());
        searchBar.setOrientation(LinearLayout.HORIZONTAL);
        searchBar.setGravity(Gravity.CENTER_VERTICAL);
        EditText search = fclEditText("");
        search.setHint("名称或数字键码");
        searchBar.addView(search, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));

        Button clearBtn = ghostButton("清空");
        LinearLayout.LayoutParams clp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        clp.setMarginStart(dp(8));
        searchBar.addView(clearBtn, clp);
        card.addView(searchBar);

        ScrollView listScroll = new ScrollView(getContext());
        LinearLayout.LayoutParams slp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, dp(260));
        slp.topMargin = dp(8);
        listScroll.setLayoutParams(slp);

        LinearLayout list = new LinearLayout(getContext());
        list.setOrientation(LinearLayout.VERTICAL);
        listScroll.addView(list);
        card.addView(listScroll);

        TextView[] chips = new TextView[KEYCODE_ENTRIES.length];
        String[] tokens = new String[KEYCODE_ENTRIES.length];
        List<LinearLayout> rows = new ArrayList<>();

        Runnable refreshPreview = () -> preview.setText("已选：" + joinCodes(working));

        for (int i = 0; i < KEYCODE_ENTRIES.length; i++) {
            final int code = (Integer) KEYCODE_ENTRIES[i][0];
            String label = (String) KEYCODE_ENTRIES[i][1];
            tokens[i] = (label + " " + code).toLowerCase(Locale.US);

            LinearLayout row = new LinearLayout(getContext());
            row.setOrientation(LinearLayout.HORIZONTAL);
            row.setPadding(0, dp(2), 0, dp(2));

            TextView chip = keycodeChip(label + " · " + code, working.contains(code));
            chip.setOnClickListener(v -> {
                if (working.contains(code)) {
                    working.remove(Integer.valueOf(code));
                    setKeycodeChipSelected(chip, false);
                } else {
                    working.add(code);
                    setKeycodeChipSelected(chip, true);
                }
                refreshPreview.run();
            });
            chips[i] = chip;
            row.addView(chip, new LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));
            rows.add(row);
            list.addView(row);
        }

        clearBtn.setOnClickListener(v -> {
            working.clear();
            for (TextView chip : chips) {
                setKeycodeChipSelected(chip, false);
            }
            refreshPreview.run();
        });

        search.addTextChangedListener(new TextWatcher() {
            @Override public void beforeTextChanged(CharSequence s, int start, int count, int after) {}
            @Override public void onTextChanged(CharSequence s, int start, int before, int count) {}
            @Override public void afterTextChanged(Editable s) {
                String q = s.toString().trim().toLowerCase(Locale.US);
                for (int i = 0; i < rows.size(); i++) {
                    rows.get(i).setVisibility(q.isEmpty() || tokens[i].contains(q) ? VISIBLE : GONE);
                }
                listScroll.scrollTo(0, 0);
            }
        });

        card.addView(divider());

        LinearLayout footer = new LinearLayout(getContext());
        footer.setOrientation(LinearLayout.HORIZONTAL);
        footer.setGravity(Gravity.END);
        Button cancelBtn = ghostButton("取消");
        Button applyBtn = accentButton("应用");
        footer.addView(cancelBtn);
        LinearLayout.LayoutParams alp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        alp.setMarginStart(dp(8));
        footer.addView(applyBtn, alp);
        card.addView(footer);

        Dialog dialog = createEditorDialog(card, true);
        cancelBtn.setOnClickListener(v -> dialog.dismiss());
        applyBtn.setOnClickListener(v -> {
            targetCodes.clear();
            targetCodes.addAll(working);
            if (onApplied != null) onApplied.run();
            dialog.dismiss();
        });
        showOverlayDialog(dialog);
    }

    private TextView keycodeChip(String text, boolean selected) {
        TextView tv = new TextView(getContext());
        tv.setText(text);
        tv.setTextSize(13f);
        tv.setPadding(dp(12), dp(9), dp(12), dp(9));
        setKeycodeChipSelected(tv, selected);
        return tv;
    }

    private void setKeycodeChipSelected(TextView chip, boolean selected) {
        chip.setTextColor(selected ? Color.WHITE : UI_TEXT);
        chip.setBackground(selected
                ? roundedDrawable(UI_ACCENT, 8)
                : roundedStrokeDrawable(UI_SURFACE_ALT, UI_BORDER, 1, 8));
    }

    // =========================================================================
    // Custom toggle widget for editor dialogs
    // =========================================================================

    private class ToggleIndicator extends View {
        private final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);
        private boolean checked;

        ToggleIndicator(Context ctx) {
            super(ctx);
        }

        void setChecked(boolean checked) {
            this.checked = checked;
            invalidate();
        }

        @Override
        protected void onDraw(Canvas canvas) {
            int w = getWidth();
            int h = getHeight();
            float r = h / 2f;
            paint.setColor(checked ? UI_ACCENT : 0xFFCBD5E1);
            canvas.drawRoundRect(0, 0, w, h, r, r, paint);
            float pad = dp(2.5f);
            float knobR = r - pad;
            float cx = checked ? (w - r) : r;
            paint.setColor(Color.WHITE);
            canvas.drawCircle(cx, r, knobR, paint);
        }
    }

    private class FclToggle extends LinearLayout {
        private final ToggleIndicator indicator;
        private final TextView status;
        private final String checkedText;
        private final String uncheckedText;
        private boolean checked;
        private Runnable checkedChangeListener;

        FclToggle(Context ctx, String label) {
            this(ctx, label, "开", "关");
        }

        FclToggle(Context ctx, String label, String checkedText, String uncheckedText) {
            super(ctx);
            this.checkedText = checkedText;
            this.uncheckedText = uncheckedText;
            setOrientation(HORIZONTAL);
            setGravity(Gravity.CENTER_VERTICAL);
            setPadding(dp(10), dp(8), dp(10), dp(8));
            setBackground(roundedStrokeDrawable(UI_SURFACE_ALT, UI_BORDER, 1, 10));

            TextView tv = new TextView(ctx);
            tv.setText(label);
            tv.setTextSize(13f);
            tv.setTextColor(UI_TEXT);
            addView(tv, new LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));

            status = new TextView(ctx);
            status.setTextSize(11f);
            status.setTextColor(UI_TEXT_MUTED);
            status.setPadding(0, 0, dp(8), 0);
            addView(status);

            indicator = new ToggleIndicator(ctx);
            addView(indicator, new LayoutParams(dp(40), dp(22)));

            setOnClickListener(v -> toggle());
            updateVisuals();
        }

        boolean isChecked() {
            return checked;
        }

        void setChecked(boolean checked) {
            this.checked = checked;
            updateVisuals();
        }

        void toggle() {
            checked = !checked;
            updateVisuals();
            if (checkedChangeListener != null) checkedChangeListener.run();
        }

        void setOnCheckedChangeListener(Runnable listener) {
            this.checkedChangeListener = listener;
        }

        private void updateVisuals() {
            indicator.setChecked(checked);
            status.setText(checked ? checkedText : uncheckedText);
            status.setTextColor(checked ? UI_ACCENT : UI_TEXT_MUTED);
        }
    }

    private FclToggle fclSwitch(String label) {
        return new FclToggle(getContext(), label);
    }

    // =========================================================================
    // FCL Button control view
    // =========================================================================

    private class FclButtonView extends View {
        private static final int EVENT_PRESS = 0;
        private static final int EVENT_LONG_PRESS = 1;
        private static final int EVENT_CLICK = 2;
        private static final int EVENT_DOUBLE_CLICK = 3;

        final FclController.Button data;
        private final String[] textLines;
        private final Paint fillPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
        private final Paint strokePaint = new Paint(Paint.ANTI_ALIAS_FLAG);
        private final TextPaint textPaint = new TextPaint(Paint.ANTI_ALIAS_FLAG);
        private final RectF rect = new RectF();
        private final float touchSlop;

        private boolean pressed = false;
        private boolean moved = false;
        private boolean longPressFired = false;
        private boolean pointerFollowActive = false;
        private float editDownRawX;
        private float editDownRawY;
        private float downX;
        private float downY;
        private float downParentX;
        private float downParentY;
        private float lastParentX;
        private float lastParentY;
        private long downTime;
        private int clickCount = 0;
        private long firstClickTime = 0L;
        private boolean autoClickRunning = false;
        private FclController.Event autoClickEvent;
        private final FclEventSlots slots = new FclEventSlots(new FclEventSlots.Output() {
            @Override
            public void keyDown(FclController.Event ev) {
                FclButtonView.this.keyDown(ev);
            }

            @Override
            public void keyUp(FclController.Event ev) {
                FclButtonView.this.keyUp(ev);
            }

            @Override
            public void startAutoClick(FclController.Event ev) {
                FclButtonView.this.startAutoClick(ev);
            }

            @Override
            public void stopAutoClick() {
                FclButtonView.this.stopAutoClick();
            }
        });
        private final boolean[] keepActive = slots.keepActive;
        private final boolean[] heldActive = slots.heldActive;

        private final Runnable autoClickRunnable = new Runnable() {
            @Override
            public void run() {
                if (autoClickEvent == null) return;
                keyDown(autoClickEvent);
                keyUp(autoClickEvent);
                if (autoClickRunning) {
                    handler.postDelayed(this, AUTO_CLICK_MS);
                }
            }
        };

        private final Runnable longPressRunnable;

        FclButtonView(Context context, FclController.Button data) {
            super(context);
            this.data = data;
            this.textLines = (data.text != null && !data.text.isEmpty())
                    ? data.text.split("\n", -1) : null;
            this.touchSlop = ViewConfiguration.get(context).getScaledTouchSlop();
            this.longPressRunnable = new Runnable() {
                @Override
                public void run() {
                    Integer heldPointerId = controlPointers.get(FclButtonView.this);
                    if (getVisibility() != VISIBLE || (surfaceForwarder != null && heldPointerId == null)) {
                        return;
                    }
                    longPressFired = true;
                    boolean wasPressed = pressed;
                    trigger(FclButtonView.this.data.longPressEvent, true, false, EVENT_LONG_PRESS);
                    if (!isControlStillHoldingPointer(heldPointerId, controlPointers.get(FclButtonView.this),
                            getVisibility() == VISIBLE)) {
                        handler.removeCallbacks(this);
                        return;
                    }
                    if (FclButtonView.this.data.longPressEvent != null
                            && FclButtonView.this.data.longPressEvent.autoKeep
                            && !keepActive[EVENT_LONG_PRESS]) {
                        pressed = anyKeepActive();
                    }
                    if (pressed != wasPressed) {
                        invalidate();
                    }
                }
            };
            setClickable(true);
            setWillNotDraw(false);
            strokePaint.setStyle(Paint.Style.STROKE);
            textPaint.setTextAlign(Paint.Align.CENTER);
        }

        private int getParentWidth() {
            return FclControllerView.this.getWidth();
        }

        private int getParentHeight() {
            return FclControllerView.this.getHeight();
        }

        private boolean anyKeepActive() {
            return keepActive[0] || keepActive[1] || keepActive[2] || keepActive[3];
        }

        private void keyDown(FclController.Event ev) {
            for (int code : ev.outputKeycodes) {
                sendFclKey(code, 0);
            }
        }

        private void keyUp(FclController.Event ev) {
            for (int code : ev.outputKeycodes) {
                sendFclKey(code, 1);
            }
        }

        private void startAutoClick(FclController.Event ev) {
            if (autoClickRunning) return;
            autoClickEvent = ev;
            autoClickRunning = true;
            handler.post(autoClickRunnable);
        }

        private void stopAutoClick() {
            autoClickRunning = false;
            handler.removeCallbacks(autoClickRunnable);
        }

        private void sideEffects(FclController.Event ev) {
            if (ev.openMenu && bridge != null) {
                bridge.openSettings();
            }
            if ((ev.input || ev.quickInput) && bridge != null) {
                bridge.toggleIme();
            }
            if (ev.outputText != null && !ev.outputText.isEmpty() && bridge != null) {
                bridge.text(ev.outputText);
            }
            for (String groupId : ev.bindViewGroup) {
                toggleGroup(groupId);
            }
        }

        private void trigger(FclController.Event ev, boolean enabled, boolean tap, int slot) {
            if (ev == null || !enabled) return;
            slots.trigger(ev, tap, slot);
            sideEffects(ev);
        }

        private void releaseEvent(FclController.Event ev, boolean force, int slot) {
            slots.release(ev, force, slot);
        }

        void cancelActiveTouch() {
            handler.removeCallbacks(longPressRunnable);
            if (longPressFired) {
                releaseEvent(data.longPressEvent, false, EVENT_LONG_PRESS);
                longPressFired = false;
            }
            releaseEvent(data.pressEvent, false, EVENT_PRESS);
            clickCount = 0;
            boolean wasPressed = pressed;
            pressed = anyKeepActive();
            if (pressed != wasPressed) {
                invalidate();
            }
        }

        public void releaseAll() {
            handler.removeCallbacks(longPressRunnable);
            stopAutoClick();
            if (longPressFired || heldActive[EVENT_LONG_PRESS] || keepActive[EVENT_LONG_PRESS]) {
                releaseEvent(data.longPressEvent, true, EVENT_LONG_PRESS);
                longPressFired = false;
            }
            releaseEvent(data.pressEvent, true, EVENT_PRESS);
            releaseEvent(data.clickEvent, true, EVENT_CLICK);
            releaseEvent(data.doubleClickEvent, true, EVENT_DOUBLE_CLICK);
            boolean wasPressed = pressed;
            pressed = false;
            clickCount = 0;
            if (wasPressed) {
                invalidate();
            }
        }

        @Override
        protected void onDraw(Canvas canvas) {
            diagRecordDraw(true, this, canvas);
            FclController.ButtonStyle s = data.style;
            float strokeW = dp((pressed ? s.strokeWidthPressed : s.strokeWidth) / 10f);
            float radius = dp((pressed ? s.cornerRadiusPressed : s.cornerRadius) / 10f);
            rect.set(strokeW, strokeW, getWidth() - strokeW, getHeight() - strokeW);

            int fillColor = pressed ? s.fillColorPressed : s.fillColor;
            int strokeColor = pressed ? s.strokeColorPressed : s.strokeColor;
            if (Color.alpha(fillColor) != 0) {
                fillPaint.setColor(fillColor);
                canvas.drawRoundRect(rect, radius, radius, fillPaint);
            }
            if (strokeW > 0f && Color.alpha(strokeColor) != 0) {
                strokePaint.setColor(strokeColor);
                strokePaint.setStrokeWidth(strokeW);
                canvas.drawRoundRect(rect, radius, radius, strokePaint);
            }

            if (editMode) {
                float ew = dp(2f);
                rect.set(ew, ew, getWidth() - ew, getHeight() - ew);
                strokePaint.setColor(0xFFFF4444);
                strokePaint.setStrokeWidth(ew);
                canvas.drawRoundRect(rect, radius, radius, strokePaint);
            }

            if (textLines != null) {
                int textColor = pressed ? s.textColorPressed : s.textColor;
                if (Color.alpha(textColor) != 0) {
                    textPaint.setColor(textColor);
                    textPaint.setTextSize((pressed ? s.textSizePressed : s.textSize) * density);
                    float lineH = textPaint.getFontSpacing();
                    float totalH = textLines.length * lineH;
                    float startY = (getHeight() - totalH) / 2f;
                    float cx = getWidth() / 2f;
                    float baselineOffset = (textPaint.ascent() + textPaint.descent()) / 2f;
                    for (int i = 0; i < textLines.length; i++) {
                        float y = startY + (i + 0.5f) * lineH - baselineOffset;
                        canvas.drawText(textLines[i], cx, y, textPaint);
                    }
                }
            }
        }

        @Override
        public boolean onTouchEvent(MotionEvent ev) {
            if (editMode) return handleEditTouch(ev);
            switch (ev.getActionMasked()) {
                case MotionEvent.ACTION_DOWN: {
                    downX = ev.getX();
                    downY = ev.getY();
                    downParentX = getX() + downX;
                    downParentY = getY() + downY;
                    lastParentX = downParentX;
                    lastParentY = downParentY;
                    downTime = System.currentTimeMillis();
                    moved = false;
                    longPressFired = false;
                    pointerFollowActive = false;
                    boolean wasPressed = pressed;
                    Integer heldPointerId = controlPointers.get(this);
                    handler.removeCallbacks(longPressRunnable);
                    trigger(data.pressEvent, true, false, EVENT_PRESS);
                    if (!isControlStillHoldingPointer(heldPointerId, controlPointers.get(this),
                            getVisibility() == VISIBLE)) {
                        handler.removeCallbacks(longPressRunnable);
                        return true;
                    }
                    pressed = true;
                    if (data.pressEvent != null && data.pressEvent.autoKeep && !keepActive[EVENT_PRESS]) {
                        pressed = anyKeepActive();
                    }
                    if (pressed != wasPressed) {
                        invalidate();
                    }
                    handler.postDelayed(longPressRunnable, LONG_PRESS_MS);
                    return true;
                }
                case MotionEvent.ACTION_MOVE: {
                    float curParentX = getX() + ev.getX();
                    float curParentY = getY() + ev.getY();
                    float totalDx = curParentX - downParentX;
                    float totalDy = curParentY - downParentY;
                    if (!pointerFollowActive
                            && (Math.abs(totalDx) > touchSlop || Math.abs(totalDy) > touchSlop)) {
                        pointerFollowActive = true;
                        moved = true;
                        handler.removeCallbacks(longPressRunnable);
                        // Reset baseline at the touchSlop boundary so neither mouseMove
                        // nor movable jumps on the first drag frame.
                        lastParentX = curParentX;
                        lastParentY = curParentY;
                    }
                    if (pointerFollowActive) {
                        float stepDx = curParentX - lastParentX;
                        float stepDy = curParentY - lastParentY;
                        if ((data.pointerFollow || data.dragMoveMouse)
                                && (stepDx != 0f || stepDy != 0f) && bridge != null) {
                            bridge.mouseMove(stepDx * mouseSensitivity,
                                    stepDy * mouseSensitivity);
                        }
                        if (data.movable && (stepDx != 0f || stepDy != 0f)) {
                            float nx = clamp(getX() + stepDx, 0f, Math.max(0, getParentWidth() - getWidth()));
                            float ny = clamp(getY() + stepDy, 0f, Math.max(0, getParentHeight() - getHeight()));
                            setX(nx);
                            setY(ny);
                        }
                        lastParentX = curParentX;
                        lastParentY = curParentY;
                    }
                    return true;
                }
                case MotionEvent.ACTION_UP:
                case MotionEvent.ACTION_CANCEL: {
                    handler.removeCallbacks(longPressRunnable);
                    if (longPressFired) {
                        releaseEvent(data.longPressEvent, false, EVENT_LONG_PRESS);
                        longPressFired = false;
                    }
                    releaseEvent(data.pressEvent, false, EVENT_PRESS);
                    boolean isUp = ev.getActionMasked() == MotionEvent.ACTION_UP;
                    boolean quickTap = isUp && !moved && (System.currentTimeMillis() - downTime) <= 100L;
                    if (quickTap) {
                        trigger(data.clickEvent, true, true, EVENT_CLICK);
                        clickCount++;
                        if (clickCount == 1) {
                            firstClickTime = System.currentTimeMillis();
                        } else if (clickCount == 2) {
                            if (System.currentTimeMillis() - firstClickTime < LONG_PRESS_MS) {
                                trigger(data.doubleClickEvent, true, true, EVENT_DOUBLE_CLICK);
                                clickCount = 0;
                            } else {
                                clickCount = 1;
                                firstClickTime = System.currentTimeMillis();
                            }
                        }
                    } else if (!isUp) {
                        clickCount = 0;
                    }
                    boolean wasPressed = pressed;
                    pressed = anyKeepActive();
                    if (pressed != wasPressed) {
                        invalidate();
                    }
                    return true;
                }
            }
            return true;
        }

        private void commitPendingPosition(float x, float y) {
            commitDragPosition(data.id, this, x, y);
        }

        private boolean handleEditTouch(MotionEvent ev) {
            switch (ev.getActionMasked()) {
                case MotionEvent.ACTION_DOWN:
                    downX = ev.getX();
                    downY = ev.getY();
                    moved = false;
                    editDownRawX = ev.getRawX();
                    editDownRawY = ev.getRawY();
                    beginEditDrag(this);
                    return true;
                case MotionEvent.ACTION_MOVE: {
                    float dx = ev.getX() - downX;
                    float dy = ev.getY() - downY;
                    if (exceedsEditDragSlop(ev.getRawX() - editDownRawX,
                            ev.getRawY() - editDownRawY, editDragSlop())) {
                        moved = true;
                    }
                    float nx = clamp(getX() + dx, 0f, Math.max(0, getParentWidth() - getWidth()));
                    float ny = clamp(getY() + dy, 0f, Math.max(0, getParentHeight() - getHeight()));
                    setX(nx);
                    setY(ny);
                    if (moved) {
                        commitPendingPosition(nx, ny);
                    }
                    return true;
                }
                case MotionEvent.ACTION_UP:
                case MotionEvent.ACTION_CANCEL: {
                    if (moved) {
                        commitPendingPosition(getX(), getY());
                    }
                    endEditDrag(this);
                    if (!moved && ev.getActionMasked() == MotionEvent.ACTION_UP) {
                        openPropertyDialog();
                    }
                    return true;
                }
            }
            return true;
        }

        private void openPropertyDialog() {
            if (controller == null) return;
            final JSONObject ctrlJson = controller.findControlJson(data.id);
            if (ctrlJson == null) return;

            final String[] eventKeys = {"pressEvent", "longPressEvent", "clickEvent", "doubleClickEvent"};
            final String[] eventTitles = {"按下", "长按", "单击", "双击"};
            final String[] flagKeys = {"autoKeep", "autoClick", "openMenu", "switchTouchMode", "switchMouseMode", "input", "quickInput"};
            final String[] flagLabels = {"持续按住", "连点", "打开菜单", "切换触摸模式", "切换鼠标模式", "输入", "快捷输入"};

            String title = data.text != null && !data.text.isEmpty()
                    ? "编辑按键 · " + data.text : "编辑按键";
            LinearLayout card = createEditorCard(title, "配置按键外观、位置与触发事件");

            // Top tabs: Info / Events
            LinearLayout tabRow = new LinearLayout(getContext());
            tabRow.setOrientation(LinearLayout.HORIZONTAL);
            Button infoTab = tabButton("信息", true);
            Button eventTab = tabButton("事件", false);
            LinearLayout.LayoutParams tlp = new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f);
            tlp.setMarginEnd(dp(6));
            tabRow.addView(infoTab, tlp);
            tabRow.addView(eventTab, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
            card.addView(tabRow);

            ScrollView scroll = new ScrollView(getContext());
            LinearLayout.LayoutParams slp = new LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT, dp(320));
            slp.topMargin = dp(8);
            scroll.setLayoutParams(slp);

            LinearLayout body = new LinearLayout(getContext());
            body.setOrientation(LinearLayout.VERTICAL);
            scroll.addView(body);
            card.addView(scroll);

            // --- Info page ---
            LinearLayout infoPage = new LinearLayout(getContext());
            infoPage.setOrientation(LinearLayout.VERTICAL);

            EditText textEt = fclEditText(data.text);
            textEt.setHint("按键文字");
            infoPage.addView(formRow(formLabel("文字"), textEt));

            int[] curPos = positionFor(data.id, data.baseInfo);
            EditText xEt = fclEditText(String.valueOf(curPos[0]));
            xEt.setInputType(InputType.TYPE_CLASS_NUMBER);
            xEt.setHint("0-1000");
            infoPage.addView(formRow(formLabel("X位置"), xEt));

            EditText yEt = fclEditText(String.valueOf(curPos[1]));
            yEt.setInputType(InputType.TYPE_CLASS_NUMBER);
            yEt.setHint("0-1000");
            infoPage.addView(formRow(formLabel("Y位置"), yEt));

            List<String> sizeTypes = new ArrayList<>();
            sizeTypes.add("百分比");
            sizeTypes.add("绝对dp");
            Spinner sizeTypeSp = fclSpinner(sizeTypes);
            boolean isAbs = "ABSOLUTE".equals(data.baseInfo.sizeType);
            sizeTypeSp.setSelection(isAbs ? 1 : 0);
            infoPage.addView(formRow(formLabel("尺寸类型"), sizeTypeSp));

            List<String> refs = new ArrayList<>();
            refs.add("参照屏宽");
            refs.add("参照屏高");
            Spinner refSp = fclSpinner(refs);
            refSp.setSelection("SCREEN_WIDTH".equals(data.baseInfo.percentageWidth.reference) ? 0 : 1);
            infoPage.addView(formRow(formLabel("参照"), refSp));

            int curW = isAbs ? data.baseInfo.absoluteWidth : data.baseInfo.percentageWidth.size;
            int curH = isAbs ? data.baseInfo.absoluteHeight : data.baseInfo.percentageHeight.size;
            EditText widthEt = fclEditText(String.valueOf(curW));
            widthEt.setInputType(InputType.TYPE_CLASS_NUMBER);
            widthEt.setHint("0-1000 或 dp");
            infoPage.addView(formRow(formLabel("宽度"), widthEt));

            EditText heightEt = fclEditText(String.valueOf(curH));
            heightEt.setInputType(InputType.TYPE_CLASS_NUMBER);
            heightEt.setHint("0-1000 或 dp");
            infoPage.addView(formRow(formLabel("高度"), heightEt));

            List<String> styleNames = new ArrayList<>();
            for (FclController.ButtonStyle bs : controller.buttonStyles) {
                styleNames.add(bs.name);
            }
            if (styleNames.isEmpty()) styleNames.add("Default");
            Spinner styleSp = fclSpinner(styleNames);
            Object rawStyle = ctrlJson.opt("style");
            String curStyleName = (rawStyle instanceof String) ? (String) rawStyle : data.style.name;
            int styleIdx = styleNames.indexOf(curStyleName);
            if (styleIdx >= 0) styleSp.setSelection(styleIdx);
            infoPage.addView(formRow(formLabel("样式"), styleSp));

            FclToggle pointerFollowToggle = fclSwitch("指针跟随");
            pointerFollowToggle.setChecked(data.pointerFollow);
            LinearLayout.LayoutParams swLp = new LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
            swLp.topMargin = dp(8);
            infoPage.addView(pointerFollowToggle, swLp);

            FclToggle dragMoveToggle = fclSwitch("按住拖动移动鼠标");
            dragMoveToggle.setChecked(data.dragMoveMouse);
            infoPage.addView(dragMoveToggle, new LinearLayout.LayoutParams(swLp));

            FclToggle movableToggle = fclSwitch("可移动");
            movableToggle.setChecked(data.movable);
            infoPage.addView(movableToggle, new LinearLayout.LayoutParams(swLp));

            body.addView(infoPage);

            // --- Event page ---
            LinearLayout eventPage = new LinearLayout(getContext());
            eventPage.setOrientation(LinearLayout.VERTICAL);
            eventPage.setVisibility(GONE);

            LinearLayout evTabs = new LinearLayout(getContext());
            evTabs.setOrientation(LinearLayout.HORIZONTAL);
            Button[] evTabBtns = new Button[4];
            View[] evPanels = new View[4];
            final List<List<Integer>> evKeyLists = new ArrayList<>();
            final Button[] keyButtons = new Button[4];
            final EditText[] outTextInputs = new EditText[4];
            final FclToggle[][] flagToggles = new FclToggle[4][flagKeys.length];

            FclController.Event[] events = {
                    data.pressEvent, data.longPressEvent, data.clickEvent, data.doubleClickEvent
            };

            LinearLayout evContent = new LinearLayout(getContext());
            evContent.setOrientation(LinearLayout.VERTICAL);

            for (int i = 0; i < 4; i++) {
                final int idx = i;
                Button tb = tabButton(eventTitles[i], i == 0);
                evTabBtns[i] = tb;
                LinearLayout.LayoutParams elp = new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f);
                if (i < 3) elp.setMarginEnd(dp(4));
                evTabs.addView(tb, elp);

                List<Integer> codes = new ArrayList<>();
                if (events[i] != null) {
                    for (int c : events[i].outputKeycodes) codes.add(c);
                }
                evKeyLists.add(codes);

                LinearLayout panel = new LinearLayout(getContext());
                panel.setOrientation(LinearLayout.VERTICAL);
                panel.setVisibility(i == 0 ? VISIBLE : GONE);

                Button keyBtn = ghostButton(joinCodes(codes) + "  ›");
                keyButtons[i] = keyBtn;
                keyBtn.setOnClickListener(v -> openKeycodePicker(evKeyLists.get(idx),
                        () -> keyButtons[idx].setText(joinCodes(evKeyLists.get(idx)) + "  ›")));
                panel.addView(formRow(formLabel("键码"), keyBtn));

                EditText outEt = fclEditText(events[i] != null ? events[i].outputText : "");
                outEt.setHint("输出文本");
                outTextInputs[i] = outEt;
                panel.addView(formRow(formLabel("输出文本"), outEt));

                boolean[] initFlags = events[i] != null ? new boolean[]{
                        events[i].autoKeep, events[i].autoClick, events[i].openMenu,
                        events[i].switchTouchMode, events[i].switchMouseMode,
                        events[i].input, events[i].quickInput
                } : new boolean[flagKeys.length];

                for (int f = 0; f < flagKeys.length; f++) {
                    FclToggle ft = fclSwitch(flagLabels[f]);
                    ft.setChecked(initFlags[f]);
                    flagToggles[i][f] = ft;
                    panel.addView(ft, new LinearLayout.LayoutParams(swLp));
                }

                evPanels[i] = panel;
                evContent.addView(panel);

                tb.setOnClickListener(v -> {
                    for (int j = 0; j < 4; j++) {
                        setTabSelected(evTabBtns[j], j == idx);
                        evPanels[j].setVisibility(j == idx ? VISIBLE : GONE);
                    }
                });
            }

            eventPage.addView(evTabs);
            eventPage.addView(evContent);
            body.addView(eventPage);

            infoTab.setOnClickListener(v -> {
                infoPage.setVisibility(VISIBLE);
                eventPage.setVisibility(GONE);
                setTabSelected(infoTab, true);
                setTabSelected(eventTab, false);
                scroll.scrollTo(0, 0);
            });
            eventTab.setOnClickListener(v -> {
                infoPage.setVisibility(GONE);
                eventPage.setVisibility(VISIBLE);
                setTabSelected(infoTab, false);
                setTabSelected(eventTab, true);
                scroll.scrollTo(0, 0);
            });

            card.addView(divider());

            LinearLayout footer = new LinearLayout(getContext());
            footer.setOrientation(LinearLayout.HORIZONTAL);
            footer.setGravity(Gravity.CENTER_VERTICAL);

            Button cloneBtn = ghostButton("克隆");
            Button deleteBtn = dangerButton("删除");
            View spacer = new View(getContext());
            Button cancelBtn = ghostButton("取消");
            Button saveBtn = accentButton("保存");

            footer.addView(cloneBtn);
            LinearLayout.LayoutParams gap = new LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
            gap.setMarginStart(dp(6));
            footer.addView(deleteBtn, gap);
            footer.addView(spacer, new LinearLayout.LayoutParams(0, 1, 1f));
            footer.addView(cancelBtn);
            footer.addView(saveBtn, new LinearLayout.LayoutParams(gap));
            card.addView(footer);

            Dialog dialog = createEditorDialog(card, true);
            cancelBtn.setOnClickListener(v -> dialog.dismiss());
            cloneBtn.setOnClickListener(v -> {
                cloneButtonJson(ctrlJson);
                dialog.dismiss();
            });
            deleteBtn.setOnClickListener(v -> {
                deleteButtonJson(ctrlJson);
                dialog.dismiss();
            });
            saveBtn.setOnClickListener(v -> {
                boolean[][] flags = new boolean[4][flagKeys.length];
                String[] texts = new String[4];
                for (int i = 0; i < 4; i++) {
                    texts[i] = outTextInputs[i].getText().toString();
                    for (int f = 0; f < flagKeys.length; f++) {
                        flags[i][f] = flagToggles[i][f].isChecked();
                    }
                }
                int xp = parseIntClamped(xEt.getText().toString(), curPos[0], 0, 1000);
                int yp = parseIntClamped(yEt.getText().toString(), curPos[1], 0, 1000);
                String sizeType = sizeTypeSp.getSelectedItemPosition() == 1 ? "ABSOLUTE" : "PERCENTAGE";
                String ref = refSp.getSelectedItemPosition() == 0 ? "SCREEN_WIDTH" : "SCREEN_HEIGHT";
                int sw = parseIntClamped(widthEt.getText().toString(), curW, 10, 1000);
                int sh = parseIntClamped(heightEt.getText().toString(), curH, 10, 1000);
                String styleName = styleNames.get(Math.max(0, styleSp.getSelectedItemPosition()));
                savePropertyJson(
                        textEt.getText().toString(), styleName, sizeType, xp, yp, ref, sw, sh,
                        pointerFollowToggle.isChecked(), dragMoveToggle.isChecked(),
                        movableToggle.isChecked(), eventKeys, flagKeys, flags, texts, evKeyLists);
                dialog.dismiss();
            });
            showOverlayDialog(dialog);
        }

        private void savePropertyJson(String text, String styleName, String sizeType,
                                      int xp, int yp, String ref, int widthSize, int heightSize,
                                      boolean pointerFollow, boolean dragMoveMouse, boolean movable,
                                      String[] eventKeys, String[] flagKeys,
                                      boolean[][] flags, String[] outTexts,
                                      List<List<Integer>> keyLists) {
            try {
                JSONObject ctrl = controller.findControlJson(data.id);
                if (ctrl == null) return;
                ctrl.put("text", text);
                Object existingStyle = ctrl.opt("style");
                if (!(existingStyle instanceof JSONObject) || !styleName.equals(data.style.name)) {
                    ctrl.put("style", styleName);
                }

                JSONObject base = ctrl.optJSONObject("baseInfo");
                if (base == null) {
                    base = new JSONObject();
                    ctrl.put("baseInfo", base);
                }
                base.put("visibilityType", base.optString("visibilityType", "ALWAYS"));
                base.put("xPosition", xp);
                base.put("yPosition", yp);
                base.put("sizeType", sizeType);
                if ("ABSOLUTE".equals(sizeType)) {
                    base.put("absoluteWidth", widthSize);
                    base.put("absoluteHeight", heightSize);
                } else {
                    String hRef = data.baseInfo.percentageHeight.reference;
                    if (!ref.equals(data.baseInfo.percentageWidth.reference)) {
                        hRef = ref;
                    }
                    base.put("percentageWidth", new JSONObject().put("reference", ref).put("size", widthSize));
                    base.put("percentageHeight", new JSONObject().put("reference", hRef).put("size", heightSize));
                }

                JSONObject event = ctrl.optJSONObject("event");
                if (event == null) {
                    event = new JSONObject();
                    ctrl.put("event", event);
                }
                event.put("pointerFollow", pointerFollow);
                event.put("dragMoveMouse", dragMoveMouse);
                event.put("Movable", movable);

                for (int i = 0; i < eventKeys.length; i++) {
                    JSONObject evObj = event.optJSONObject(eventKeys[i]);
                    if (evObj == null) {
                        evObj = new JSONObject();
                        event.put(eventKeys[i], evObj);
                    }
                    for (int f = 0; f < flagKeys.length; f++) {
                        evObj.put(flagKeys[f], flags[i][f]);
                    }
                    evObj.put("outputText", outTexts[i] != null ? outTexts[i] : "");
                    JSONArray arr = new JSONArray();
                    for (Integer code : keyLists.get(i)) {
                        arr.put(code.intValue());
                    }
                    evObj.put("outputKeycodes", arr);
                }

                pendingPositions.remove(data.id);
                applyPendingPositionsToJson();
                if (!controller.saveToFile(getContext())) {
                    Toast.makeText(getContext(), "保存失败", Toast.LENGTH_SHORT).show();
                    return;
                }
                reloadController();
            } catch (Exception e) {
                Toast.makeText(getContext(), "保存失败: " + e.getMessage(), Toast.LENGTH_SHORT).show();
            }
        }

        private void cloneButtonJson(JSONObject src) {
            try {
                JSONObject group = groupJsonForControl(data.id);
                if (group == null) return;
                JSONObject vd = group.optJSONObject("viewData");
                if (vd == null) {
                    vd = new JSONObject();
                    group.put("viewData", vd);
                }
                JSONArray list = vd.optJSONArray("buttonList");
                if (list == null) {
                    list = new JSONArray();
                    vd.put("buttonList", list);
                }
                JSONObject copy = new JSONObject(src.toString());
                copy.put("id", String.format(Locale.US, "%08x", new Random().nextInt(0x10000000)));
                JSONObject base = copy.optJSONObject("baseInfo");
                if (base != null) {
                    base.put("xPosition", Math.min(980, base.optInt("xPosition", 500) + 40));
                    base.put("yPosition", Math.min(980, base.optInt("yPosition", 500) + 40));
                }
                list.put(copy);
                applyPendingPositionsToJson();
                controller.saveToFile(getContext());
                reloadController();
            } catch (Exception e) {
                Toast.makeText(getContext(), "克隆失败: " + e.getMessage(), Toast.LENGTH_SHORT).show();
            }
        }

        private void deleteButtonJson(JSONObject src) {
            try {
                String targetId = src.optString("id");
                JSONObject group = groupJsonForControl(targetId);
                if (group == null) return;
                JSONObject vd = group.optJSONObject("viewData");
                JSONArray list = vd != null ? vd.optJSONArray("buttonList") : null;
                if (list == null) return;
                JSONArray filtered = new JSONArray();
                for (int i = 0; i < list.length(); i++) {
                    JSONObject item = list.optJSONObject(i);
                    if (item != null && !targetId.equals(item.optString("id"))) {
                        filtered.put(item);
                    }
                }
                vd.put("buttonList", filtered);
                pendingPositions.remove(targetId);
                applyPendingPositionsToJson();
                controller.saveToFile(getContext());
                reloadController();
            } catch (Exception ignored) {
            }
        }
    }

    // =========================================================================
    // FCL Direction / Rocker control view
    // =========================================================================

    private class FclDirectionView extends View {
        final FclController.Direction data;
        private final Paint fillPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
        private final Paint strokePaint = new Paint(Paint.ANTI_ALIAS_FLAG);
        private final TextPaint textPaint = new TextPaint(Paint.ANTI_ALIAS_FLAG);
        private final RectF rect = new RectF();

        private boolean dirUp;
        private boolean dirDown;
        private boolean dirLeft;
        private boolean dirRight;
        private boolean sneakActive = false;
        private boolean startClick = false;
        private boolean moved = false;
        private float editDownRawX;
        private float editDownRawY;
        private int clickCount = 0;
        private long downTime;
        private long firstClickTime;
        private float downX;
        private float downY;
        private int rockerSize;
        private int maxDistance;
        private float rockerOffsetX;
        private float rockerOffsetY;
        private float lastDrawnRockerX = Float.NaN;
        private float lastDrawnRockerY = Float.NaN;

        FclDirectionView(Context context, FclController.Direction data) {
            super(context);
            this.data = data;
            setClickable(true);
            setWillNotDraw(false);
            strokePaint.setStyle(Paint.Style.STROKE);
            textPaint.setTextAlign(Paint.Align.CENTER);
        }

        private void ensureRockerMetrics(int w, int h) {
            if ("ROCKER".equals(data.style.styleType) && data.style.rockerStyle != null) {
                int span = Math.min(w, h);
                if (span > 0) {
                    rockerSize = (data.style.rockerStyle.rockerSize * span) / 1000;
                    maxDistance = Math.max(0, (span / 2) - (rockerSize / 2));
                }
            }
        }

        @Override
        protected void onSizeChanged(int w, int h, int oldw, int oldh) {
            super.onSizeChanged(w, h, oldw, oldh);
            ensureRockerMetrics(w, h);
        }

        @Override
        protected void onDraw(Canvas canvas) {
            diagRecordDraw(false, this, canvas);
            if ("BUTTON".equals(data.style.styleType)) {
                drawPad(canvas);
            } else {
                drawRocker(canvas);
            }
            if (editMode) {
                float ew = dp(2f);
                rect.set(ew, ew, getWidth() - ew, getHeight() - ew);
                strokePaint.setColor(0xFFFF4444);
                strokePaint.setStrokeWidth(ew);
                canvas.drawRoundRect(rect, ew, ew, strokePaint);
            }
        }

        private void drawPad(Canvas canvas) {
            FclController.ButtonStyle s = data.style.buttonStyle;
            if (s == null) return;
            int w = Math.min(getWidth(), getHeight());
            int sw = (int) s.strokeWidth;
            int cell = ((1000 - sw * 2) * w) / 3000;
            int mid = cell + (sw * w) / 1000;
            int far = w - cell;
            boolean centerPressed = !dirUp && !dirDown && !dirLeft && !dirRight;
            drawPadKey(canvas, s, mid, 0, cell, "▲", dirUp);
            drawPadKey(canvas, s, 0, mid, cell, "◀", dirLeft);
            drawPadKey(canvas, s, mid, mid, cell, "◆", centerPressed);
            drawPadKey(canvas, s, far, mid, cell, "▶", dirRight);
            drawPadKey(canvas, s, mid, far, cell, "▼", dirDown);
        }

        private void drawPadKey(Canvas canvas, FclController.ButtonStyle s,
                                int x, int y, int size, String label, boolean pressed) {
            float strokeW = dp((pressed ? s.strokeWidthPressed : s.strokeWidth) / 10f);
            float radius = dp((pressed ? s.cornerRadiusPressed : s.cornerRadius) / 10f);
            rect.set(x + strokeW, y + strokeW, x + size - strokeW, y + size - strokeW);

            int fillColor = pressed ? s.fillColorPressed : s.fillColor;
            int strokeColor = pressed ? s.strokeColorPressed : s.strokeColor;
            if (Color.alpha(fillColor) != 0) {
                fillPaint.setColor(fillColor);
                canvas.drawRoundRect(rect, radius, radius, fillPaint);
            }
            if (strokeW > 0f && Color.alpha(strokeColor) != 0) {
                strokePaint.setColor(strokeColor);
                strokePaint.setStrokeWidth(strokeW);
                canvas.drawRoundRect(rect, radius, radius, strokePaint);
            }

            int textColor = pressed ? s.textColorPressed : s.textColor;
            if (Color.alpha(textColor) != 0) {
                textPaint.setColor(textColor);
                textPaint.setTextSize((pressed ? s.textSizePressed : s.textSize) * density);
                float cx = x + size / 2f;
                float cy = y + size / 2f - (textPaint.descent() + textPaint.ascent()) / 2f;
                canvas.drawText(label, cx, cy, textPaint);
            }
        }

        private void drawRocker(Canvas canvas) {
            FclController.RockerStyle rs = data.style.rockerStyle;
            if (rs == null) return;
            lastDrawnRockerX = rockerOffsetX;
            lastDrawnRockerY = rockerOffsetY;
            int w = getWidth();
            int h = getHeight();
            int span = Math.min(w, h);
            float bgStroke = dp(rs.bgStrokeWidth / 10f);
            float bgRadius = (rs.bgCornerRadius * span) / 1000f;
            rect.set(bgStroke, bgStroke, w - bgStroke, h - bgStroke);

            if (Color.alpha(rs.bgFillColor) != 0) {
                fillPaint.setColor(rs.bgFillColor);
                canvas.drawRoundRect(rect, bgRadius, bgRadius, fillPaint);
            }
            if (bgStroke > 0f && Color.alpha(rs.bgStrokeColor) != 0) {
                strokePaint.setColor(rs.bgStrokeColor);
                strokePaint.setStrokeWidth(bgStroke);
                canvas.drawRoundRect(rect, bgRadius, bgRadius, strokePaint);
            }

            if (rockerSize <= 0) {
                ensureRockerMetrics(w, h);
            }
            float cx = w / 2f + rockerOffsetX;
            float cy = h / 2f + rockerOffsetY;
            float rkStroke = dp(rs.rockerStrokeWidth / 10f);
            float rkRadius = (rockerSize * rs.rockerCornerRadius) / 1000f;
            float half = rockerSize / 2f;
            rect.set(cx - half, cy - half, cx + half, cy + half);

            if (Color.alpha(rs.rockerFillColor) != 0) {
                fillPaint.setColor(rs.rockerFillColor);
                canvas.drawRoundRect(rect, rkRadius, rkRadius, fillPaint);
            }
            if (rkStroke > 0f && Color.alpha(rs.rockerStrokeColor) != 0) {
                strokePaint.setColor(rs.rockerStrokeColor);
                strokePaint.setStrokeWidth(rkStroke);
                canvas.drawRoundRect(rect, rkRadius, rkRadius, strokePaint);
            }
        }

        private boolean insideRocker(float x, float y) {
            if (rockerSize <= 0) {
                ensureRockerMetrics(getWidth(), getHeight());
            }
            if (rockerSize <= 0) return false;
            float cx = getWidth() / 2f + rockerOffsetX;
            float cy = getHeight() / 2f + rockerOffsetY;
            float half = rockerSize / 2f;
            return x >= cx - half && x <= cx + half && y >= cy - half && y <= cy + half;
        }

        private void handlePadEvent(float x, float y) {
            if ("BUTTON".equals(data.style.styleType)) {
                handleButtonEvent((int) x, (int) y);
            } else {
                handleRockerEvent((int) x, (int) y);
            }
        }

        private void handleButtonEvent(int x, int y) {
            FclController.ButtonStyle s = data.style.buttonStyle;
            if (s == null) return;
            int w = Math.min(getWidth(), getHeight());
            int sw = (int) s.strokeWidth;
            int cell = ((1000 - sw * 2) * w) / 3000;
            int mid = cell + (w * sw) / 1000;
            int far = w - cell;
            boolean up = y <= cell;
            boolean down = y >= far;
            boolean left = x <= cell;
            boolean right = x >= far;
            if (x >= mid && x <= mid + cell && y >= mid && y <= mid + cell) {
                up = down = left = right = false;
            }
            setDirs(up, down, left, right);
        }

        private void handleRockerEvent(int x, int y) {
            if (rockerSize <= 0 || maxDistance <= 0) {
                ensureRockerMetrics(getWidth(), getHeight());
            }
            if (rockerSize <= 0 || maxDistance <= 0) return;
            float dx = x - getWidth() / 2f;
            float dy = y - getHeight() / 2f;
            float dist = (float) Math.sqrt(dx * dx + dy * dy);
            if (dist > maxDistance) {
                dx = (dx / dist) * maxDistance;
                dy = (dy / dist) * maxDistance;
            }
            rockerOffsetX = dx;
            rockerOffsetY = dy;

            float deadzone = Math.max(dp(6f), maxDistance * 0.15f);
            if (dist < deadzone) {
                setDirs(false, false, false, false);
            } else {
                float deg = (float) Math.toDegrees(Math.atan2(dy, dx));
                if (deg < 0f) deg += 360f;
                boolean up = deg >= 202.5f && deg < 337.5f;
                boolean down = deg >= 22.5f && deg < 157.5f;
                boolean left = deg >= 112.5f && deg < 247.5f;
                boolean right = deg >= 292.5f || deg < 67.5f;
                setDirs(up, down, left, right);
            }
            if (Float.isNaN(lastDrawnRockerX)
                    || Math.abs(rockerOffsetX - lastDrawnRockerX) >= 1.5f
                    || Math.abs(rockerOffsetY - lastDrawnRockerY) >= 1.5f) {
                invalidate();
            }
        }

        private void sendDirCodes(int[] codes, boolean down) {
            int action = down ? 0 : 1;
            for (int c : codes) {
                sendFclKey(c, action);
            }
        }

        private boolean setDirs(boolean up, boolean down, boolean left, boolean right) {
            boolean changed = false;
            if (up != dirUp) {
                dirUp = up;
                sendDirCodes(data.upKeycodes, up);
                changed = true;
            }
            if (down != dirDown) {
                dirDown = down;
                sendDirCodes(data.downKeycodes, down);
                changed = true;
            }
            if (left != dirLeft) {
                dirLeft = left;
                sendDirCodes(data.leftKeycodes, left);
                changed = true;
            }
            if (right != dirRight) {
                dirRight = right;
                sendDirCodes(data.rightKeycodes, right);
                changed = true;
            }
            if (changed && "BUTTON".equals(data.style.styleType)) {
                invalidate();
            }
            return changed;
        }

        private void toggleSneak() {
            sneakActive = !sneakActive;
            sendFclKey(data.sneakKeycode, sneakActive ? 0 : 1);
        }

        void cancelActiveTouch() {
            clickCount = 0;
            setDirs(false, false, false, false);
            boolean rockerMoved = rockerOffsetX != 0f || rockerOffsetY != 0f;
            rockerOffsetX = 0f;
            rockerOffsetY = 0f;
            if (rockerMoved) {
                invalidate();
            }
        }

        public void releaseAll() {
            setDirs(false, false, false, false);
            if (sneakActive) {
                sneakActive = false;
                sendFclKey(data.sneakKeycode, 1);
            }
            boolean rockerMoved = rockerOffsetX != 0f || rockerOffsetY != 0f;
            rockerOffsetX = 0f;
            rockerOffsetY = 0f;
            clickCount = 0;
            if (rockerMoved) {
                invalidate();
            }
        }

        @Override
        public boolean onTouchEvent(MotionEvent ev) {
            if (editMode) return handleEditTouch(ev);
            switch (ev.getActionMasked()) {
                case MotionEvent.ACTION_DOWN: {
                    downX = ev.getX();
                    downY = ev.getY();
                    downTime = System.currentTimeMillis();
                    moved = false;
                    startClick = false;
                    if ("ROCKER".equals(data.style.styleType)) {
                        if ("FOLLOW".equals(data.followOption)
                                || ("CENTER_FOLLOW".equals(data.followOption) && insideRocker(downX, downY))) {
                            startClick = true;
                        }
                    }
                    handlePadEvent(downX, downY);
                    return true;
                }
                case MotionEvent.ACTION_MOVE: {
                    if (Math.abs(ev.getX() - downX) > 10f || Math.abs(ev.getY() - downY) > 10f) {
                        moved = true;
                        startClick = false;
                    }
                    handlePadEvent(ev.getX(), ev.getY());
                    return true;
                }
                case MotionEvent.ACTION_UP:
                case MotionEvent.ACTION_CANCEL: {
                    boolean isUp = ev.getActionMasked() == MotionEvent.ACTION_UP;
                    boolean quickTap = isUp && !moved && (System.currentTimeMillis() - downTime) <= 100L;
                    if (quickTap && startClick && data.sneak) {
                        clickCount++;
                        if (clickCount == 1) {
                            firstClickTime = System.currentTimeMillis();
                        } else if (clickCount == 2) {
                            if (System.currentTimeMillis() - firstClickTime < LONG_PRESS_MS) {
                                toggleSneak();
                                clickCount = 0;
                            } else {
                                clickCount = 1;
                                firstClickTime = System.currentTimeMillis();
                            }
                        }
                    } else if (!isUp) {
                        clickCount = 0;
                    }
                    setDirs(false, false, false, false);
                    boolean rockerMoved = rockerOffsetX != 0f || rockerOffsetY != 0f;
                    rockerOffsetX = 0f;
                    rockerOffsetY = 0f;
                    if (rockerMoved) {
                        invalidate();
                    }
                    return true;
                }
            }
            return true;
        }

        private void commitPendingPosition(float x, float y) {
            commitDragPosition(data.id, this, x, y);
        }

        private boolean handleEditTouch(MotionEvent ev) {
            switch (ev.getActionMasked()) {
                case MotionEvent.ACTION_DOWN:
                    downX = ev.getX();
                    downY = ev.getY();
                    moved = false;
                    editDownRawX = ev.getRawX();
                    editDownRawY = ev.getRawY();
                    beginEditDrag(this);
                    return true;
                case MotionEvent.ACTION_MOVE: {
                    float dx = ev.getX() - downX;
                    float dy = ev.getY() - downY;
                    if (exceedsEditDragSlop(ev.getRawX() - editDownRawX,
                            ev.getRawY() - editDownRawY, editDragSlop())) {
                        moved = true;
                    }
                    float nx = clamp(getX() + dx, 0f, Math.max(0, FclControllerView.this.getWidth() - getWidth()));
                    float ny = clamp(getY() + dy, 0f, Math.max(0, FclControllerView.this.getHeight() - getHeight()));
                    setX(nx);
                    setY(ny);
                    if (moved) {
                        commitPendingPosition(nx, ny);
                    }
                    return true;
                }
                case MotionEvent.ACTION_UP:
                case MotionEvent.ACTION_CANCEL: {
                    if (moved) {
                        commitPendingPosition(getX(), getY());
                    }
                    endEditDrag(this);
                    if (!moved && ev.getActionMasked() == MotionEvent.ACTION_UP) {
                        openDirectionDialog();
                    }
                    return true;
                }
            }
            return true;
        }

        private void addAll(List<Integer> dst, int[] src) {
            if (src != null) {
                for (int c : src) dst.add(c);
            }
        }

        private JSONArray toKeycodeArray(List<Integer> codes) {
            JSONArray arr = new JSONArray();
            for (Integer c : codes) arr.put(c.intValue());
            return arr;
        }

        private void openDirectionDialog() {
            if (controller == null) return;
            final JSONObject ctrlJson = controller.findControlJson(data.id);
            if (ctrlJson == null) return;

            LinearLayout card = createEditorCard("编辑方向控件", "配置位置、摇杆行为与方向键位");

            LinearLayout tabRow = new LinearLayout(getContext());
            tabRow.setOrientation(LinearLayout.HORIZONTAL);
            Button infoTab = tabButton("信息", true);
            Button keyTab = tabButton("键位", false);
            LinearLayout.LayoutParams tlp = new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f);
            tlp.setMarginEnd(dp(6));
            tabRow.addView(infoTab, tlp);
            tabRow.addView(keyTab, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
            card.addView(tabRow);

            ScrollView scroll = new ScrollView(getContext());
            LinearLayout.LayoutParams slp = new LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT, dp(300));
            slp.topMargin = dp(8);
            scroll.setLayoutParams(slp);

            LinearLayout body = new LinearLayout(getContext());
            body.setOrientation(LinearLayout.VERTICAL);
            scroll.addView(body);
            card.addView(scroll);

            // --- Info page ---
            LinearLayout infoPage = new LinearLayout(getContext());
            infoPage.setOrientation(LinearLayout.VERTICAL);
            infoPage.addView(sectionHeader("位置与外观"));

            int[] curPos = positionFor(data.id, data.baseInfo);
            EditText xEt = fclEditText(String.valueOf(curPos[0]));
            xEt.setInputType(InputType.TYPE_CLASS_NUMBER);
            xEt.setHint("0-1000");
            infoPage.addView(formRow(formLabel("X 位置"), xEt));

            EditText yEt = fclEditText(String.valueOf(curPos[1]));
            yEt.setInputType(InputType.TYPE_CLASS_NUMBER);
            yEt.setHint("0-1000");
            infoPage.addView(formRow(formLabel("Y 位置"), yEt));

            List<String> sizeTypes = new ArrayList<>();
            sizeTypes.add("百分比");
            sizeTypes.add("绝对dp");
            Spinner sizeTypeSp = fclSpinner(sizeTypes);
            boolean isAbs = "ABSOLUTE".equals(data.baseInfo.sizeType);
            sizeTypeSp.setSelection(isAbs ? 1 : 0);
            infoPage.addView(formRow(formLabel("尺寸类型"), sizeTypeSp));

            List<String> refs = new ArrayList<>();
            refs.add("参照屏宽");
            refs.add("参照屏高");
            Spinner refSp = fclSpinner(refs);
            refSp.setSelection("SCREEN_WIDTH".equals(data.baseInfo.percentageWidth.reference) ? 0 : 1);
            infoPage.addView(formRow(formLabel("尺寸参照"), refSp));

            int curSize = isAbs ? data.baseInfo.absoluteWidth : data.baseInfo.percentageWidth.size;
            EditText sizeEt = fclEditText(String.valueOf(curSize));
            sizeEt.setInputType(InputType.TYPE_CLASS_NUMBER);
            sizeEt.setHint("0-1000 或 dp");
            infoPage.addView(formRow(formLabel("尺寸"), sizeEt));

            List<String> styleNames = new ArrayList<>();
            for (FclController.DirectionStyle ds : controller.directionStyles) {
                styleNames.add(ds.name);
            }
            if (styleNames.isEmpty()) styleNames.add("Default");
            Spinner styleSp = fclSpinner(styleNames);
            Object rawStyle = ctrlJson.opt("style");
            String curStyleName = (rawStyle instanceof String) ? (String) rawStyle : data.style.name;
            int styleIdx = styleNames.indexOf(curStyleName);
            if (styleIdx >= 0) styleSp.setSelection(styleIdx);
            infoPage.addView(formRow(formLabel("样式"), styleSp));

            List<String> followLabels = new ArrayList<>();
            followLabels.add("固定");
            followLabels.add("中心跟随");
            followLabels.add("跟随");
            Spinner followSp = fclSpinner(followLabels);
            int followIdx = "FIXED".equals(data.followOption) ? 0
                    : ("CENTER_FOLLOW".equals(data.followOption) ? 1 : 2);
            followSp.setSelection(followIdx);
            infoPage.addView(formRow(formLabel("跟随方式"), followSp));

            body.addView(infoPage);

            // --- Keycodes page ---
            LinearLayout keyPage = new LinearLayout(getContext());
            keyPage.setOrientation(LinearLayout.VERTICAL);
            keyPage.setVisibility(GONE);
            keyPage.addView(sectionHeader("方向键位"));

            List<Integer> upList = new ArrayList<>();
            List<Integer> downList = new ArrayList<>();
            List<Integer> leftList = new ArrayList<>();
            List<Integer> rightList = new ArrayList<>();
            List<Integer> sneakList = new ArrayList<>();
            addAll(upList, data.upKeycodes);
            addAll(downList, data.downKeycodes);
            addAll(leftList, data.leftKeycodes);
            addAll(rightList, data.rightKeycodes);
            sneakList.add(data.sneakKeycode);

            Button upBtn = ghostButton(joinCodes(upList) + "  ›");
            upBtn.setOnClickListener(v -> openKeycodePicker(upList, () -> upBtn.setText(joinCodes(upList) + "  ›")));
            keyPage.addView(formRow(formLabel("向上"), upBtn));

            Button downBtn = ghostButton(joinCodes(downList) + "  ›");
            downBtn.setOnClickListener(v -> openKeycodePicker(downList, () -> downBtn.setText(joinCodes(downList) + "  ›")));
            keyPage.addView(formRow(formLabel("向下"), downBtn));

            Button leftBtn = ghostButton(joinCodes(leftList) + "  ›");
            leftBtn.setOnClickListener(v -> openKeycodePicker(leftList, () -> leftBtn.setText(joinCodes(leftList) + "  ›")));
            keyPage.addView(formRow(formLabel("向左"), leftBtn));

            Button rightBtn = ghostButton(joinCodes(rightList) + "  ›");
            rightBtn.setOnClickListener(v -> openKeycodePicker(rightList, () -> rightBtn.setText(joinCodes(rightList) + "  ›")));
            keyPage.addView(formRow(formLabel("向右"), rightBtn));

            FclToggle sneakToggle = fclSwitch("双击潜行");
            sneakToggle.setChecked(data.sneak);
            LinearLayout.LayoutParams swLp = new LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
            swLp.topMargin = dp(8);
            keyPage.addView(sneakToggle, swLp);

            Button sneakBtn = ghostButton(joinCodes(sneakList) + "  ›");
            sneakBtn.setOnClickListener(v -> openKeycodePicker(sneakList, () -> sneakBtn.setText(joinCodes(sneakList) + "  ›")));
            keyPage.addView(formRow(formLabel("潜行键码"), sneakBtn));

            body.addView(keyPage);

            infoTab.setOnClickListener(v -> {
                infoPage.setVisibility(VISIBLE);
                keyPage.setVisibility(GONE);
                setTabSelected(infoTab, true);
                setTabSelected(keyTab, false);
                scroll.scrollTo(0, 0);
            });
            keyTab.setOnClickListener(v -> {
                infoPage.setVisibility(GONE);
                keyPage.setVisibility(VISIBLE);
                setTabSelected(infoTab, false);
                setTabSelected(keyTab, true);
                scroll.scrollTo(0, 0);
            });

            card.addView(divider());

            LinearLayout footer = new LinearLayout(getContext());
            footer.setOrientation(LinearLayout.HORIZONTAL);
            footer.setGravity(Gravity.CENTER_VERTICAL);
            Button cloneBtn = ghostButton("克隆");
            Button deleteBtn = dangerButton("删除");
            View spacer = new View(getContext());
            Button cancelBtn = ghostButton("取消");
            Button saveBtn = accentButton("保存");

            footer.addView(cloneBtn);
            LinearLayout.LayoutParams gap = new LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
            gap.setMarginStart(dp(6));
            footer.addView(deleteBtn, gap);
            footer.addView(spacer, new LinearLayout.LayoutParams(0, 1, 1f));
            footer.addView(cancelBtn);
            footer.addView(saveBtn, new LinearLayout.LayoutParams(gap));
            card.addView(footer);

            Dialog dialog = createEditorDialog(card, true);
            cancelBtn.setOnClickListener(v -> dialog.dismiss());
            cloneBtn.setOnClickListener(v -> {
                cloneDirectionJson(ctrlJson);
                dialog.dismiss();
            });
            deleteBtn.setOnClickListener(v -> {
                deleteDirectionJson(ctrlJson);
                dialog.dismiss();
            });
            saveBtn.setOnClickListener(v -> {
                int xp = parseIntClamped(xEt.getText().toString(), curPos[0], 0, 1000);
                int yp = parseIntClamped(yEt.getText().toString(), curPos[1], 0, 1000);
                String sizeType = sizeTypeSp.getSelectedItemPosition() == 1 ? "ABSOLUTE" : "PERCENTAGE";
                String ref = refSp.getSelectedItemPosition() == 0 ? "SCREEN_WIDTH" : "SCREEN_HEIGHT";
                int sz = parseIntClamped(sizeEt.getText().toString(), curSize, 20, 1000);
                String styleName = styleNames.get(Math.max(0, styleSp.getSelectedItemPosition()));
                String[] followValues = {"FIXED", "CENTER_FOLLOW", "FOLLOW"};
                String followOpt = followValues[Math.max(0, Math.min(2, followSp.getSelectedItemPosition()))];
                saveDirectionJson(styleName, sizeType, xp, yp, ref, followOpt, sz,
                        upList, downList, leftList, rightList, sneakToggle.isChecked(), sneakList);
                dialog.dismiss();
            });
            showOverlayDialog(dialog);
        }

        private void saveDirectionJson(String styleName, String sizeType, int xp, int yp,
                                       String ref, String followOpt, int size,
                                       List<Integer> upList, List<Integer> downList,
                                       List<Integer> leftList, List<Integer> rightList,
                                       boolean sneak, List<Integer> sneakList) {
            try {
                JSONObject ctrl = controller.findControlJson(data.id);
                if (ctrl == null) return;
                Object existingStyle = ctrl.opt("style");
                if (!(existingStyle instanceof JSONObject) || !styleName.equals(data.style.name)) {
                    ctrl.put("style", styleName);
                }

                JSONObject base = ctrl.optJSONObject("baseInfo");
                if (base == null) {
                    base = new JSONObject();
                    ctrl.put("baseInfo", base);
                }
                base.put("visibilityType", base.optString("visibilityType", "ALWAYS"));
                base.put("xPosition", xp);
                base.put("yPosition", yp);
                base.put("sizeType", sizeType);
                if ("ABSOLUTE".equals(sizeType)) {
                    base.put("absoluteWidth", size);
                    base.put("absoluteHeight", size);
                } else {
                    base.put("percentageWidth", new JSONObject().put("reference", ref).put("size", size));
                    base.put("percentageHeight", new JSONObject().put("reference", ref).put("size", size));
                }

                JSONObject event = ctrl.optJSONObject("event");
                if (event == null) {
                    event = new JSONObject();
                    ctrl.put("event", event);
                }
                event.put("upKeycode", toKeycodeArray(upList));
                event.put("downKeycode", toKeycodeArray(downList));
                event.put("leftKeycode", toKeycodeArray(leftList));
                event.put("rightKeycode", toKeycodeArray(rightList));
                event.put("followOption", followOpt);
                event.put("sneak", sneak);
                event.put("sneakKeycode", sneakList.isEmpty() ? 42 : sneakList.get(0));

                pendingPositions.remove(data.id);
                applyPendingPositionsToJson();
                if (!controller.saveToFile(getContext())) {
                    Toast.makeText(getContext(), "保存失败", Toast.LENGTH_SHORT).show();
                    return;
                }
                reloadController();
            } catch (Exception e) {
                Toast.makeText(getContext(), "保存失败: " + e.getMessage(), Toast.LENGTH_SHORT).show();
            }
        }

        private void cloneDirectionJson(JSONObject src) {
            try {
                JSONObject group = groupJsonForControl(data.id);
                if (group == null) return;
                JSONObject vd = group.optJSONObject("viewData");
                if (vd == null) {
                    vd = new JSONObject();
                    group.put("viewData", vd);
                }
                JSONArray list = vd.optJSONArray("directionList");
                if (list == null) {
                    list = new JSONArray();
                    vd.put("directionList", list);
                }
                JSONObject copy = new JSONObject(src.toString());
                copy.put("id", String.format(Locale.US, "%08x", new Random().nextInt(0x10000000)));
                JSONObject base = copy.optJSONObject("baseInfo");
                if (base != null) {
                    base.put("xPosition", Math.min(980, base.optInt("xPosition", 500) + 40));
                    base.put("yPosition", Math.min(980, base.optInt("yPosition", 500) + 40));
                }
                list.put(copy);
                applyPendingPositionsToJson();
                controller.saveToFile(getContext());
                reloadController();
            } catch (Exception e) {
                Toast.makeText(getContext(), "克隆失败: " + e.getMessage(), Toast.LENGTH_SHORT).show();
            }
        }

        private void deleteDirectionJson(JSONObject src) {
            try {
                String targetId = src.optString("id");
                JSONObject group = groupJsonForControl(targetId);
                if (group == null) return;
                JSONObject vd = group.optJSONObject("viewData");
                JSONArray list = vd != null ? vd.optJSONArray("directionList") : null;
                if (list == null) return;
                JSONArray filtered = new JSONArray();
                for (int i = 0; i < list.length(); i++) {
                    JSONObject item = list.optJSONObject(i);
                    if (item != null && !targetId.equals(item.optString("id"))) {
                        filtered.put(item);
                    }
                }
                vd.put("directionList", filtered);
                pendingPositions.remove(targetId);
                applyPendingPositionsToJson();
                controller.saveToFile(getContext());
                reloadController();
            } catch (Exception ignored) {
            }
        }
    }
}
