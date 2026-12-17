package com.anland.consumer;

import android.content.Context;
import android.util.Log;

import org.json.JSONArray;
import org.json.JSONObject;

import java.io.ByteArrayOutputStream;
import java.io.File;
import java.io.FileInputStream;
import java.io.FileOutputStream;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Random;

/**
 * FoldCraftLauncher (FCL) controller layout model and JSON parser/persistence.
 *
 * Compatible with FCL controller JSON files (e.g. from FCL-Controllers),
 * supporting buttonStyles, directionStyles (BUTTON pad & ROCKER joystick),
 * viewGroups, buttons (press/longPress/click/doubleClick events), and directions.
 */
public class FclController {
    private static final String TAG = "FclController";
    public static final String ASSET_DIR = "fcl_controllers";

    public final String id;
    public final String name;
    public final String version;
    public final int versionCode;
    public final String author;
    public final String description;
    public final int controllerVersion;
    public final List<ButtonStyle> buttonStyles = new ArrayList<>();
    public final Map<String, ButtonStyle> buttonStylesByName = new HashMap<>();
    public final List<DirectionStyle> directionStyles = new ArrayList<>();
    public final Map<String, DirectionStyle> directionStylesByName = new HashMap<>();
    public final List<ViewGroup> viewGroups = new ArrayList<>();
    private final JSONObject root;

    public static class PercentageSize {
        public final String reference;
        public final int size;

        public PercentageSize(String reference, int size) {
            this.reference = reference;
            this.size = size;
        }

        public int px(int screenW, int screenH) {
            int ref = "SCREEN_WIDTH".equals(reference) ? screenW : screenH;
            return (size * ref) / 1000;
        }
    }

    public static class BaseInfo {
        public final String visibilityType;
        public final int xPosition;
        public final int yPosition;
        public final String sizeType;
        public final int absoluteWidth;
        public final int absoluteHeight;
        public final PercentageSize percentageWidth;
        public final PercentageSize percentageHeight;

        public BaseInfo(String visibilityType, int xPosition, int yPosition,
                        String sizeType, int absoluteWidth, int absoluteHeight,
                        PercentageSize percentageWidth, PercentageSize percentageHeight) {
            this.visibilityType = visibilityType;
            this.xPosition = xPosition;
            this.yPosition = yPosition;
            this.sizeType = sizeType;
            this.absoluteWidth = absoluteWidth;
            this.absoluteHeight = absoluteHeight;
            this.percentageWidth = percentageWidth;
            this.percentageHeight = percentageHeight;
        }

        public static BaseInfo fromJson(JSONObject obj) {
            JSONObject pw = obj.optJSONObject("percentageWidth");
            JSONObject ph = obj.optJSONObject("percentageHeight");
            PercentageSize pctW = pw != null
                    ? new PercentageSize(pw.optString("reference", "SCREEN_WIDTH"), pw.optInt("size", 0))
                    : new PercentageSize("SCREEN_WIDTH", 0);
            PercentageSize pctH = ph != null
                    ? new PercentageSize(ph.optString("reference", "SCREEN_HEIGHT"), ph.optInt("size", 0))
                    : new PercentageSize("SCREEN_HEIGHT", 0);
            return new BaseInfo(
                    obj.optString("visibilityType", "ALWAYS"),
                    obj.optInt("xPosition", 0),
                    obj.optInt("yPosition", 0),
                    obj.optString("sizeType", "PERCENTAGE"),
                    obj.optInt("absoluteWidth", 50),
                    obj.optInt("absoluteHeight", 50),
                    pctW,
                    pctH
            );
        }

        public int widthPx(int screenW, int screenH, float density) {
            if ("ABSOLUTE".equals(sizeType)) {
                return Math.round(absoluteWidth * density);
            }
            return percentageWidth.px(screenW, screenH);
        }

        public int heightPx(int screenW, int screenH, float density) {
            if ("ABSOLUTE".equals(sizeType)) {
                return Math.round(absoluteHeight * density);
            }
            return percentageHeight.px(screenW, screenH);
        }

        public int xPx(int screenW, int childW) {
            int span = screenW - childW;
            if (span <= 0) return 0;
            return (int) (span * (xPosition / 1000f));
        }

        public int yPx(int screenH, int childH) {
            int span = screenH - childH;
            if (span <= 0) return 0;
            return (int) (span * (yPosition / 1000f));
        }
    }

    public static class ButtonStyle {
        public final String name;
        public final int textColor;
        public final float textSize;
        public final int strokeColor;
        public final float strokeWidth;
        public final float cornerRadius;
        public final int fillColor;
        public final int textColorPressed;
        public final float textSizePressed;
        public final int strokeColorPressed;
        public final float strokeWidthPressed;
        public final float cornerRadiusPressed;
        public final int fillColorPressed;

        public ButtonStyle(String name,
                           int textColor, float textSize,
                           int strokeColor, float strokeWidth,
                           float cornerRadius, int fillColor,
                           int textColorPressed, float textSizePressed,
                           int strokeColorPressed, float strokeWidthPressed,
                           float cornerRadiusPressed, int fillColorPressed) {
            this.name = name;
            this.textColor = textColor;
            this.textSize = textSize;
            this.strokeColor = strokeColor;
            this.strokeWidth = strokeWidth;
            this.cornerRadius = cornerRadius;
            this.fillColor = fillColor;
            this.textColorPressed = textColorPressed;
            this.textSizePressed = textSizePressed;
            this.strokeColorPressed = strokeColorPressed;
            this.strokeWidthPressed = strokeWidthPressed;
            this.cornerRadiusPressed = cornerRadiusPressed;
            this.fillColorPressed = fillColorPressed;
        }

        public static ButtonStyle defaultStyle() {
            return new ButtonStyle(
                    "Default",
                    0xFFFFFFFF, 12f, 0xFF444444, 10f, 100f, 0x00000000,
                    0xFFFFFFFF, 12f, 0xFF444444, 10f, 100f, 0xFFCCCCCC
            );
        }

        public static ButtonStyle fromJson(JSONObject obj) {
            return new ButtonStyle(
                    obj.optString("name", "Default"),
                    obj.optInt("textColor", 0xFFFFFFFF),
                    (float) obj.optDouble("textSize", 12.0),
                    obj.optInt("strokeColor", 0xFF444444),
                    (float) obj.optDouble("strokeWidth", 10.0),
                    (float) obj.optDouble("cornerRadius", 100.0),
                    obj.optInt("fillColor", 0),
                    obj.optInt("textColorPressed", 0xFFFFFFFF),
                    (float) obj.optDouble("textSizePressed", 12.0),
                    obj.optInt("strokeColorPressed", 0xFF444444),
                    (float) obj.optDouble("strokeWidthPressed", 10.0),
                    (float) obj.optDouble("cornerRadiusPressed", 100.0),
                    obj.optInt("fillColorPressed", 0xFFCCCCCC)
            );
        }
    }

    public static class RockerStyle {
        public final int rockerSize;
        public final int bgCornerRadius;
        public final float bgStrokeWidth;
        public final int bgStrokeColor;
        public final int bgFillColor;
        public final int rockerCornerRadius;
        public final float rockerStrokeWidth;
        public final int rockerStrokeColor;
        public final int rockerFillColor;

        public RockerStyle(int rockerSize,
                           int bgCornerRadius, float bgStrokeWidth, int bgStrokeColor, int bgFillColor,
                           int rockerCornerRadius, float rockerStrokeWidth, int rockerStrokeColor, int rockerFillColor) {
            this.rockerSize = rockerSize;
            this.bgCornerRadius = bgCornerRadius;
            this.bgStrokeWidth = bgStrokeWidth;
            this.bgStrokeColor = bgStrokeColor;
            this.bgFillColor = bgFillColor;
            this.rockerCornerRadius = rockerCornerRadius;
            this.rockerStrokeWidth = rockerStrokeWidth;
            this.rockerStrokeColor = rockerStrokeColor;
            this.rockerFillColor = rockerFillColor;
        }

        public static RockerStyle defaultStyle() {
            return new RockerStyle(
                    400, 500, 20f, 0xFF444444, 0x00000000,
                    500, 10f, 0xFF444444, 0xFF8A8A8A
            );
        }

        public static RockerStyle fromJson(JSONObject obj) {
            return new RockerStyle(
                    obj.optInt("rockerSize", 400),
                    obj.optInt("bgCornerRadius", 500),
                    (float) obj.optDouble("bgStrokeWidth", 20.0),
                    obj.optInt("bgStrokeColor", 0xFF444444),
                    obj.optInt("bgFillColor", 0),
                    obj.optInt("rockerCornerRadius", 500),
                    (float) obj.optDouble("rockerStrokeWidth", 10.0),
                    obj.optInt("rockerStrokeColor", 0xFF444444),
                    obj.optInt("rockerFillColor", 0xFF8A8A8A)
            );
        }
    }

    public static class DirectionStyle {
        public final String name;
        public final String styleType;
        public final ButtonStyle buttonStyle;
        public final RockerStyle rockerStyle;

        public DirectionStyle(String name, String styleType,
                              ButtonStyle buttonStyle, RockerStyle rockerStyle) {
            this.name = name;
            this.styleType = styleType;
            this.buttonStyle = buttonStyle;
            this.rockerStyle = rockerStyle;
        }

        public static DirectionStyle defaultStyle() {
            return new DirectionStyle("Default", "ROCKER",
                    ButtonStyle.defaultStyle(), RockerStyle.defaultStyle());
        }

        public static DirectionStyle fromJson(JSONObject obj) {
            String styleType = obj.optString("styleType", "ROCKER");
            JSONObject bs = obj.optJSONObject("buttonStyle");
            JSONObject rs = obj.optJSONObject("rockerStyle");
            return new DirectionStyle(
                    obj.optString("name", "Default"),
                    styleType,
                    bs != null ? ButtonStyle.fromJson(bs) : null,
                    rs != null ? RockerStyle.fromJson(rs) : null
            );
        }
    }

    public static class Event {
        public final boolean autoKeep;
        public final boolean autoClick;
        public final boolean openMenu;
        public final boolean switchTouchMode;
        public final boolean switchMouseMode;
        public final boolean input;
        public final boolean quickInput;
        public final String outputText;
        public final int[] outputKeycodes;
        public final List<String> bindViewGroup;

        public Event(boolean autoKeep, boolean autoClick, boolean openMenu,
                     boolean switchTouchMode, boolean switchMouseMode,
                     boolean input, boolean quickInput,
                     String outputText, int[] outputKeycodes, List<String> bindViewGroup) {
            this.autoKeep = autoKeep;
            this.autoClick = autoClick;
            this.openMenu = openMenu;
            this.switchTouchMode = switchTouchMode;
            this.switchMouseMode = switchMouseMode;
            this.input = input;
            this.quickInput = quickInput;
            this.outputText = outputText;
            this.outputKeycodes = outputKeycodes;
            this.bindViewGroup = bindViewGroup;
        }

        public static Event fromJson(JSONObject obj) {
            if (obj == null) {
                return new Event(false, false, false, false, false, false, false,
                        "", new int[0], new ArrayList<>());
            }
            JSONArray keysArr = obj.optJSONArray("outputKeycodes");
            int[] keys = new int[0];
            if (keysArr != null) {
                keys = new int[keysArr.length()];
                for (int i = 0; i < keysArr.length(); i++) {
                    keys[i] = keysArr.optInt(i, 0);
                }
            }
            JSONArray groupsArr = obj.optJSONArray("bindViewGroup");
            List<String> groups = new ArrayList<>();
            if (groupsArr != null) {
                for (int i = 0; i < groupsArr.length(); i++) {
                    String g = groupsArr.optString(i, "");
                    if (!g.isEmpty()) {
                        groups.add(g);
                    }
                }
            }
            return new Event(
                    obj.optBoolean("autoKeep", false),
                    obj.optBoolean("autoClick", false),
                    obj.optBoolean("openMenu", false),
                    obj.optBoolean("switchTouchMode", false),
                    obj.optBoolean("switchMouseMode", false),
                    obj.optBoolean("input", false),
                    obj.optBoolean("quickInput", false),
                    obj.optString("outputText", ""),
                    keys,
                    groups
            );
        }
    }

    public static class Button {
        public final String id;
        public final String text;
        public final ButtonStyle style;
        public final BaseInfo baseInfo;
        public final boolean pointerFollow;
        public final boolean dragMoveMouse;
        public final boolean movable;
        public final Event pressEvent;
        public final Event longPressEvent;
        public final Event clickEvent;
        public final Event doubleClickEvent;

        public Button(String id, String text, ButtonStyle style, BaseInfo baseInfo,
                      boolean pointerFollow, boolean dragMoveMouse, boolean movable,
                      Event pressEvent, Event longPressEvent,
                      Event clickEvent, Event doubleClickEvent) {
            this.id = id;
            this.text = text;
            this.style = style;
            this.baseInfo = baseInfo;
            this.pointerFollow = pointerFollow;
            this.dragMoveMouse = dragMoveMouse;
            this.movable = movable;
            this.pressEvent = pressEvent;
            this.longPressEvent = longPressEvent;
            this.clickEvent = clickEvent;
            this.doubleClickEvent = doubleClickEvent;
        }

        public static Button fromJson(JSONObject obj, FclController owner) {
            JSONObject baseObj = obj.optJSONObject("baseInfo");
            JSONObject eventObj = obj.optJSONObject("event");
            ButtonStyle style = resolveButtonStyle(obj.opt("style"), owner);
            BaseInfo baseInfo = baseObj != null
                    ? BaseInfo.fromJson(baseObj)
                    : new BaseInfo("ALWAYS", 0, 0, "PERCENTAGE", 50, 50,
                            new PercentageSize("SCREEN_HEIGHT", 120),
                            new PercentageSize("SCREEN_HEIGHT", 120));
            boolean pointerFollow = eventObj != null && eventObj.optBoolean("pointerFollow", false);
            boolean dragMoveMouse = eventObj != null && eventObj.optBoolean("dragMoveMouse", false);
            boolean movable = eventObj != null && eventObj.optBoolean("Movable", false);
            Event press = Event.fromJson(eventObj != null ? eventObj.optJSONObject("pressEvent") : null);
            Event longPress = Event.fromJson(eventObj != null ? eventObj.optJSONObject("longPressEvent") : null);
            Event click = Event.fromJson(eventObj != null ? eventObj.optJSONObject("clickEvent") : null);
            Event doubleClick = Event.fromJson(eventObj != null ? eventObj.optJSONObject("doubleClickEvent") : null);
            return new Button(
                    obj.optString("id", ""),
                    obj.optString("text", ""),
                    style,
                    baseInfo,
                    pointerFollow,
                    dragMoveMouse,
                    movable,
                    press,
                    longPress,
                    click,
                    doubleClick
            );
        }
    }

    public static class Direction {
        public final String id;
        public final DirectionStyle style;
        public final BaseInfo baseInfo;
        public final int[] upKeycodes;
        public final int[] downKeycodes;
        public final int[] leftKeycodes;
        public final int[] rightKeycodes;
        public final String followOption;
        public final boolean sneak;
        public final int sneakKeycode;

        public Direction(String id, DirectionStyle style, BaseInfo baseInfo,
                         int[] upKeycodes, int[] downKeycodes,
                         int[] leftKeycodes, int[] rightKeycodes,
                         String followOption, boolean sneak, int sneakKeycode) {
            this.id = id;
            this.style = style;
            this.baseInfo = baseInfo;
            this.upKeycodes = upKeycodes;
            this.downKeycodes = downKeycodes;
            this.leftKeycodes = leftKeycodes;
            this.rightKeycodes = rightKeycodes;
            this.followOption = followOption;
            this.sneak = sneak;
            this.sneakKeycode = sneakKeycode;
        }

        public static Direction fromJson(JSONObject obj, FclController owner) {
            JSONObject baseObj = obj.optJSONObject("baseInfo");
            JSONObject eventObj = obj.optJSONObject("event");
            DirectionStyle style = resolveDirectionStyle(obj.opt("style"), owner);
            BaseInfo baseInfo = baseObj != null
                    ? BaseInfo.fromJson(baseObj)
                    : new BaseInfo("ALWAYS", 0, 0, "PERCENTAGE", 50, 50,
                            new PercentageSize("SCREEN_HEIGHT", 450),
                            new PercentageSize("SCREEN_HEIGHT", 450));
            int[] up = optKeycodeArray(eventObj, "upKeycode", 17);       // KEY_W
            int[] down = optKeycodeArray(eventObj, "downKeycode", 31);   // KEY_S
            int[] left = optKeycodeArray(eventObj, "leftKeycode", 30);   // KEY_A
            int[] right = optKeycodeArray(eventObj, "rightKeycode", 32); // KEY_D
            String follow = eventObj != null ? eventObj.optString("followOption", "CENTER_FOLLOW") : "CENTER_FOLLOW";
            boolean sneak = eventObj == null || eventObj.optBoolean("sneak", true);
            int sneakKey = eventObj != null ? eventObj.optInt("sneakKeycode", 42) : 42; // KEY_LEFTSHIFT
            return new Direction(
                    obj.optString("id", ""),
                    style,
                    baseInfo,
                    up, down, left, right,
                    follow, sneak, sneakKey
            );
        }
    }

    public static class ViewGroup {
        public final String id;
        public final String name;
        public final String visibility;
        public final List<Button> buttons = new ArrayList<>();
        public final List<Direction> directions = new ArrayList<>();

        public ViewGroup(String id, String name, String visibility) {
            this.id = id;
            this.name = name;
            this.visibility = visibility;
        }

        public static ViewGroup fromJson(JSONObject obj, FclController owner) {
            ViewGroup vg = new ViewGroup(
                    obj.optString("id", ""),
                    obj.optString("name", ""),
                    obj.optString("visibility", "VISIBLE")
            );
            JSONObject viewData = obj.optJSONObject("viewData");
            if (viewData != null) {
                JSONArray btnArr = viewData.optJSONArray("buttonList");
                if (btnArr != null) {
                    for (int i = 0; i < btnArr.length(); i++) {
                        JSONObject item = btnArr.optJSONObject(i);
                        if (item != null) {
                            vg.buttons.add(Button.fromJson(item, owner));
                        }
                    }
                }
                JSONArray dirArr = viewData.optJSONArray("directionList");
                if (dirArr != null) {
                    for (int i = 0; i < dirArr.length(); i++) {
                        JSONObject item = dirArr.optJSONObject(i);
                        if (item != null) {
                            vg.directions.add(Direction.fromJson(item, owner));
                        }
                    }
                }
            }
            return vg;
        }
    }

    private FclController(JSONObject root) {
        this.root = root;
        this.id = root.optString("id", "");
        this.name = root.optString("name", this.id);
        this.version = root.optString("version", "");
        this.versionCode = root.optInt("versionCode", 0);
        this.author = root.optString("author", "");
        this.description = root.optString("description", "");
        this.controllerVersion = root.optInt("controllerVersion", 0);

        JSONArray bsArr = root.optJSONArray("buttonStyles");
        if (bsArr != null) {
            for (int i = 0; i < bsArr.length(); i++) {
                JSONObject item = bsArr.optJSONObject(i);
                if (item != null) {
                    ButtonStyle s = ButtonStyle.fromJson(item);
                    buttonStyles.add(s);
                    buttonStylesByName.put(s.name, s);
                }
            }
        }

        JSONArray dsArr = root.optJSONArray("directionStyles");
        if (dsArr != null) {
            for (int i = 0; i < dsArr.length(); i++) {
                JSONObject item = dsArr.optJSONObject(i);
                if (item != null) {
                    DirectionStyle s = DirectionStyle.fromJson(item);
                    directionStyles.add(s);
                    directionStylesByName.put(s.name, s);
                }
            }
        }

        JSONArray vgArr = root.optJSONArray("viewGroups");
        if (vgArr != null) {
            for (int i = 0; i < vgArr.length(); i++) {
                JSONObject item = vgArr.optJSONObject(i);
                if (item != null) {
                    viewGroups.add(ViewGroup.fromJson(item, this));
                }
            }
        }
    }

    public static FclController parse(JSONObject root) {
        return new FclController(root);
    }

    public JSONObject rootJson() {
        return root;
    }

    private static ButtonStyle resolveButtonStyle(Object styleVal, FclController owner) {
        if (styleVal instanceof JSONObject) {
            ButtonStyle s = ButtonStyle.fromJson((JSONObject) styleVal);
            if (!owner.buttonStylesByName.containsKey(s.name)) {
                owner.buttonStyles.add(s);
                owner.buttonStylesByName.put(s.name, s);
            }
            return owner.buttonStylesByName.get(s.name);
        }
        if (styleVal instanceof String) {
            ButtonStyle found = owner.buttonStylesByName.get(styleVal);
            if (found != null) return found;
        }
        return owner.buttonStyles.isEmpty() ? ButtonStyle.defaultStyle() : owner.buttonStyles.get(0);
    }

    private static DirectionStyle resolveDirectionStyle(Object styleVal, FclController owner) {
        if (styleVal instanceof JSONObject) {
            DirectionStyle s = DirectionStyle.fromJson((JSONObject) styleVal);
            if (!owner.directionStylesByName.containsKey(s.name)) {
                owner.directionStyles.add(s);
                owner.directionStylesByName.put(s.name, s);
            }
            return owner.directionStylesByName.get(s.name);
        }
        if (styleVal instanceof String) {
            DirectionStyle found = owner.directionStylesByName.get(styleVal);
            if (found != null) return found;
        }
        if (!owner.directionStyles.isEmpty()) {
            return owner.directionStyles.get(0);
        }
        return DirectionStyle.defaultStyle();
    }

    private static int[] optKeycodeArray(JSONObject obj, String key, int defaultCode) {
        if (obj == null || obj.isNull(key)) {
            return new int[]{defaultCode};
        }
        JSONArray arr = obj.optJSONArray(key);
        if (arr != null) {
            int[] out = new int[arr.length()];
            for (int i = 0; i < arr.length(); i++) {
                out[i] = arr.optInt(i, defaultCode);
            }
            return out;
        }
        return new int[]{obj.optInt(key, defaultCode)};
    }

    public static FclController load(Context ctx, String controllerId) {
        if (controllerId == null || controllerId.isEmpty()) return null;
        File local = new File(ctx.getFilesDir(), ASSET_DIR + "/" + controllerId + ".json");
        if (local.isFile()) {
            try (InputStream in = new FileInputStream(local)) {
                return parse(new JSONObject(readUtf8(in)));
            } catch (Exception e) {
                Log.e(TAG, "load imported controller " + controllerId + " failed", e);
            }
        }
        return loadFromAssets(ctx, controllerId);
    }

    public static FclController loadFromAssets(Context ctx, String controllerId) {
        if (controllerId == null || controllerId.isEmpty()) return null;
        try (InputStream in = ctx.getAssets().open(ASSET_DIR + "/" + controllerId + ".json")) {
            return parse(new JSONObject(readUtf8(in)));
        } catch (Exception e) {
            Log.e(TAG, "load controller " + controllerId + " failed", e);
            return null;
        }
    }

    private static String readUtf8(InputStream in) throws Exception {
        ByteArrayOutputStream out = new ByteArrayOutputStream();
        byte[] buf = new byte[8192];
        int n;
        while ((n = in.read(buf)) != -1) {
            out.write(buf, 0, n);
        }
        return new String(out.toByteArray(), StandardCharsets.UTF_8);
    }

    public boolean saveToFile(Context ctx) {
        try {
            File dir = new File(ctx.getFilesDir(), ASSET_DIR);
            if (!dir.isDirectory() && !dir.mkdirs()) {
                return false;
            }
            File out = new File(dir, id + ".json");
            try (FileOutputStream fos = new FileOutputStream(out)) {
                fos.write(root.toString(2).getBytes(StandardCharsets.UTF_8));
            }
            return true;
        } catch (Exception e) {
            Log.e(TAG, "save controller " + id + " failed", e);
            return false;
        }
    }

    public boolean isBundled(Context ctx) {
        File local = new File(ctx.getFilesDir(), ASSET_DIR + "/" + id + ".json");
        return !local.isFile();
    }

    public static boolean deleteFromDisk(Context ctx, String controllerId) {
        if (controllerId == null || controllerId.isEmpty()) return false;
        File local = new File(ctx.getFilesDir(), ASSET_DIR + "/" + controllerId + ".json");
        return local.delete();
    }

    public static String createCopy(Context ctx, FclController source, String newName) {
        try {
            JSONObject copy = new JSONObject(source.root.toString());
            String newId = String.format(Locale.US, "%08x", new Random().nextInt(0x10000000));
            copy.put("id", newId);
            String trimmed = newName != null ? newName.trim() : "";
            copy.put("name", trimmed.isEmpty() ? source.name : trimmed);
            FclController parsed = parse(copy);
            return parsed.saveToFile(ctx) ? newId : null;
        } catch (Exception e) {
            Log.e(TAG, "create controller copy failed", e);
            return null;
        }
    }

    public static JSONObject newButtonJson(String text) throws Exception {
        String id = String.format(Locale.US, "%08x", new Random().nextInt(0x10000000));
        JSONObject btn = new JSONObject();
        btn.put("id", id);
        btn.put("text", text != null ? text : "");
        btn.put("style", "Default");

        JSONObject base = new JSONObject();
        base.put("visibilityType", "ALWAYS");
        base.put("xPosition", 500);
        base.put("yPosition", 500);
        base.put("sizeType", "PERCENTAGE");
        base.put("absoluteWidth", 50);
        base.put("absoluteHeight", 50);
        base.put("percentageWidth", new JSONObject().put("reference", "SCREEN_HEIGHT").put("size", 120));
        base.put("percentageHeight", new JSONObject().put("reference", "SCREEN_HEIGHT").put("size", 120));
        btn.put("baseInfo", base);

        JSONObject event = new JSONObject();
        event.put("pointerFollow", false);
        event.put("Movable", false);
        event.put("pressEvent", new JSONObject()
                .put("autoKeep", false)
                .put("autoClick", false)
                .put("outputKeycodes", new JSONArray()));
        btn.put("event", event);
        return btn;
    }

    public JSONObject findControlJson(String controlId) {
        if (controlId == null || controlId.isEmpty()) return null;
        JSONArray groups = root.optJSONArray("viewGroups");
        if (groups == null) return null;
        for (int i = 0; i < groups.length(); i++) {
            JSONObject g = groups.optJSONObject(i);
            JSONObject vd = g != null ? g.optJSONObject("viewData") : null;
            if (vd == null) continue;
            JSONArray btns = vd.optJSONArray("buttonList");
            if (btns != null) {
                for (int j = 0; j < btns.length(); j++) {
                    JSONObject b = btns.optJSONObject(j);
                    if (b != null && controlId.equals(b.optString("id"))) {
                        return b;
                    }
                }
            }
            JSONArray dirs = vd.optJSONArray("directionList");
            if (dirs != null) {
                for (int j = 0; j < dirs.length(); j++) {
                    JSONObject d = dirs.optJSONObject(j);
                    if (d != null && controlId.equals(d.optString("id"))) {
                        return d;
                    }
                }
            }
        }
        return null;
    }

    public JSONObject findGroupJson(String groupId) {
        if (groupId == null || groupId.isEmpty()) return null;
        JSONArray groups = root.optJSONArray("viewGroups");
        if (groups == null) return null;
        for (int i = 0; i < groups.length(); i++) {
            JSONObject g = groups.optJSONObject(i);
            if (g != null && groupId.equals(g.optString("id"))) {
                return g;
            }
        }
        return null;
    }

    public JSONObject firstEditableGroupJson() {
        JSONArray groups = root.optJSONArray("viewGroups");
        if (groups == null || groups.length() == 0) return null;
        JSONObject fallback = groups.optJSONObject(0);
        for (int i = 0; i < groups.length(); i++) {
            JSONObject g = groups.optJSONObject(i);
            if (g != null && "VISIBLE".equals(g.optString("visibility"))) {
                return g;
            }
        }
        return fallback;
    }
}
