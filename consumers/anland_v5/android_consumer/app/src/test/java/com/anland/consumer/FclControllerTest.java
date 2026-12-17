package com.anland.consumer;

import org.json.JSONObject;
import org.junit.Test;

import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;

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
}
