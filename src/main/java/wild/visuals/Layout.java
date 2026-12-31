package wild.visuals;

import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.screen.ChatScreen;
import org.lwjgl.glfw.GLFW;
import java.util.LinkedHashMap;
import java.util.Map;

// każdy element HUD: pozycja i rozmiar zapisane w configu, przeciąganie przy otwartym czacie
public final class Layout {
    private static final Map<String, float[]> BOUNDS = new LinkedHashMap<>();
    private static String dragging;
    private static float grabX, grabY;
    private static boolean wasDown;

    public static boolean editing() {
        var s = MinecraftClient.getInstance().currentScreen;
        return s instanceof ChatScreen || s instanceof LayoutScreen;
    }

    public static void begin() { BOUNDS.clear(); }

    public static void element(DrawContext c, String id, int w, int h, float defX, float defY, Runnable draw) {
        float scale = Config.get("pos." + id + ".s", 1);
        float x = Math.clamp(Config.get("pos." + id + ".x", defX) * c.getScaledWindowWidth(), 0, Math.max(0, c.getScaledWindowWidth() - w * scale));
        float y = Math.clamp(Config.get("pos." + id + ".y", defY) * c.getScaledWindowHeight(), 0, Math.max(0, c.getScaledWindowHeight() - h * scale));
        c.getMatrices().push();
        c.getMatrices().translate(x, y, 0);
        c.getMatrices().scale(scale, scale, 1);
        if (editing()) Gfx.round(c, -2, -2, w + 4, h + 4, 6, 0x60000000 | (Config.accent() & 0xFFFFFF));
        draw.run();
        c.getMatrices().pop();
        BOUNDS.put(id, new float[]{x, y, w * scale, h * scale});
    }

    private static String at(double mx, double my) {
        String found = null;
        for (var e : BOUNDS.entrySet()) {
            float[] b = e.getValue();
            if (Gfx.in(mx, my, b[0], b[1], b[2], b[3])) found = e.getKey();
        }
        return found;
    }

    public static void update(DrawContext c) {
        MinecraftClient mc = MinecraftClient.getInstance();
        boolean down = editing() && GLFW.glfwGetMouseButton(mc.getWindow().getHandle(), 0) == GLFW.GLFW_PRESS;
        double mx = mc.mouse.getX() * c.getScaledWindowWidth() / mc.getWindow().getWidth();
        double my = mc.mouse.getY() * c.getScaledWindowHeight() / mc.getWindow().getHeight();
        if (down && !wasDown) {
            dragging = at(mx, my);
            if (dragging != null) {
                grabX = (float) mx - BOUNDS.get(dragging)[0];
                grabY = (float) my - BOUNDS.get(dragging)[1];
            }
        }
        if (down && dragging != null) {
            Config.set("pos." + dragging + ".x", (float) (mx - grabX) / c.getScaledWindowWidth());
            Config.set("pos." + dragging + ".y", (float) (my - grabY) / c.getScaledWindowHeight());
        }
        if (!down && dragging != null) { dragging = null; Config.save(); }
        wasDown = down;
    }

    public static void resize(double mx, double my, double amount) {
        String id = at(mx, my);
        if (id != null) Config.set("pos." + id + ".s", Math.clamp(Config.get("pos." + id + ".s", 1) + (float) amount * 0.1f, 0.5f, 2.5f));
    }
}
