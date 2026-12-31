package wild.visuals;

import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.PlayerSkinDrawer;
import net.minecraft.client.option.KeyBinding;
import net.minecraft.entity.EquipmentSlot;
import net.minecraft.item.ItemStack;
import java.util.*;

public final class Hud {
    private static final ArrayDeque<Long> CLICKS = new ArrayDeque<>();
    private static final List<Map.Entry<String, Long>> NOTES = new ArrayList<>();
    private static boolean wasDown;

    public static void notify(String s) { NOTES.add(Map.entry(s, System.currentTimeMillis())); }

    public static void render(DrawContext c) {
        MinecraftClient mc = MinecraftClient.getInstance();
        var p = mc.player;
        if (p == null || mc.options.hudHidden) return;
        long now = System.currentTimeMillis();
        boolean down = mc.options.attackKey.isPressed();
        if (down && !wasDown) CLICKS.add(now);
        wasDown = down;
        while (!CLICKS.isEmpty() && now - CLICKS.peek() > 1000) CLICKS.poll();
        int w = c.getScaledWindowWidth(), h = c.getScaledWindowHeight();

        var entry = mc.getNetworkHandler() == null ? null : mc.getNetworkHandler().getPlayerListEntry(p.getUuid());
        boolean edit = Layout.editing();
        Layout.begin();
        if (Config.is("watermark")) {
            Layout.element(c, "watermark", 110, 16, 0.01f, 0.02f, () -> {
                Gfx.glass(c, 0, 0, 110, 16, 7);
                if (Config.is("logo")) {
                    // różowe logo W
                    Gfx.round(c, 4, 2, 12, 12, 3, 0xFFFF5C9D);
                    Gfx.center(c, "W", 10, 5, 0xFFFFFFFF);
                    Gfx.text(c, "Wild Visuals", 20, 4, Config.accent());
                } else Gfx.text(c, "Wild Visuals", 7, 4, Config.accent());
            });
        }
        if (Config.is("fps")) chip(c, "fps", 1, mc.getCurrentFps() + " FPS", -1);
        if (Config.is("ping")) chip(c, "ping", 2, (entry == null ? 0 : entry.getLatency()) + " ms", -1);
        if (Config.is("xyz")) chip(c, "xyz", 3, String.format("XYZ %.0f %.0f %.0f", p.getX(), p.getY(), p.getZ()), -1);
        if (Config.is("cps")) chip(c, "cps", 4, CLICKS.size() + " CPS", -1);
        if (Config.is("dir")) chip(c, "dir", 5, "Kierunek: " + p.getHorizontalFacing().asString(), -1);
        if (Config.is("clock")) chip(c, "clock", 6, java.time.LocalTime.now().format(java.time.format.DateTimeFormatter.ofPattern("HH:mm")), -1);
        if (Config.is("kills")) chip(c, "kills", 7, "Zabójstwa: " + KillEffects.kills, -1);
        if (Config.is("keys")) Layout.element(c, "keys", 66, 66, 0.01f, 0.55f, () -> {
            var o = mc.options;
            key(c, o.forwardKey, "W", 23, 0, 20);
            key(c, o.leftKey, "A", 0, 23, 20);
            key(c, o.backKey, "S", 23, 23, 20);
            key(c, o.rightKey, "D", 46, 23, 20);
            key(c, o.jumpKey, "—", 0, 46, 66);
        });
        if (Config.is("armor")) Layout.element(c, "armor", 86, 19, 0.62f, 0.92f, () -> {
            int x = 0;
            for (EquipmentSlot slot : new EquipmentSlot[]{EquipmentSlot.HEAD, EquipmentSlot.CHEST, EquipmentSlot.LEGS, EquipmentSlot.FEET}) {
                ItemStack s = p.getEquippedStack(slot);
                if (s.isEmpty() && !edit) continue;
                Gfx.glass(c, x, 0, 19, 19, 6);
                c.drawItem(s, x + 1, 1);
                c.drawStackOverlay(mc.textRenderer, s, x + 1, 1);
                x += 22;
            }
        });
        if (Config.is("potions") && (edit || !p.getStatusEffects().isEmpty()))
            Layout.element(c, "potions", 130, Math.max(1, p.getStatusEffects().size()) * 18, 0.42f, 0.02f, () -> {
                int py = 0;
                for (var e : p.getStatusEffects()) {
                    int sec = e.getDuration() / 20;
                    String s = e.getEffectType().value().getName().getString() + " " + (e.getAmplifier() + 1)
                            + "  " + (e.isInfinite() ? "∞" : String.format("%d:%02d", sec / 60, sec % 60));
                    Gfx.glass(c, 0, py, 130, 15, 7);
                    Gfx.center(c, s, 65, py + 4, -1);
                    py += 18;
                }
            });
        if (Config.is("inventory")) Layout.element(c, "inventory", 164, 60, 0.7f, 0.7f, () -> {
            Gfx.glass(c, 0, 0, 164, 60, 8);
            for (int i = 0; i < 27; i++) {
                ItemStack s = p.getInventory().getStack(i + 9);
                int x = 2 + (i % 9) * 18, iy = 3 + (i / 9) * 18;
                c.drawItem(s, x, iy);
                c.drawStackOverlay(mc.textRenderer, s, x, iy);
            }
        });
        NOTES.removeIf(n -> now - n.getValue() > 2500);
        if (Config.is("notify") && (edit || !NOTES.isEmpty())) Layout.element(c, "notify", 150, 40, 0.99f, 0.6f, () -> {
            int ny = 22;
            for (int i = NOTES.size() - 1; i >= 0 && i >= NOTES.size() - 2; i--, ny -= 22) {
                Gfx.glass(c, 0, ny, 150, 18, 8);
                Gfx.text(c, NOTES.get(i).getKey(), 9, ny + 5, -1);
            }
        });
        if (Config.is("spotify")) spotify(c, edit);
        if (Config.is("banner") && KillEffects.victim != null && (edit || now - KillEffects.killedAt < 2500))
            Layout.element(c, "banner", 140, 30, 0.42f, 0.68f, () -> {
                Gfx.glass(c, 0, 0, 140, 30, 10);
                if (KillEffects.victimSkin != null) PlayerSkinDrawer.draw(c, KillEffects.victimSkin, 5, 5, 20);
                Gfx.text(c, "Wyeliminowany", 31, 5, Config.accent());
                Gfx.text(c, KillEffects.victim, 31, 17, -1);
            });
        if (Config.is("target")) TargetHud.render(c);
        Layout.update(c);
    }

    private static final int[] SPOT_COLORS = {0, 0xFFFFFF, 0x3DBBFF, 0xFF66C4, 0xFFC83D, 0x55FF88, 0x00E5FF};

    private static int spotColor() {
        int i = Config.i("spotColor");
        if (i == 0) return Config.accent();
        if (i == 6) return java.awt.Color.HSBtoRGB((System.currentTimeMillis() % 2500) / 2500f, 0.8f, 1f) | 0xFF000000;
        return 0xFF000000 | SPOT_COLORS[Math.min(i, SPOT_COLORS.length - 1)];
    }

    private static void spotify(DrawContext c, boolean edit) {
        if (!edit && Spotify.title.isEmpty() && Spotify.supported()) return;
        boolean lyrics = Config.is("lyrics");
        boolean cover = Config.is("spotCover");
        boolean artist = Config.is("spotArtist");
        boolean progress = Config.is("spotProgress");
        int count = lyrics ? 1 + 2 * Config.i("lyricsLines") : 0;
        int top = 8 + (cover ? 28 : 0);
        int h = top + 18 + (artist ? 11 : 0) + (progress ? 8 : 0) + count * 11 + (lyrics ? 4 : 0);
        int color = spotColor();
        Layout.element(c, "spotify", 190, h, 0.99f, 0.02f, () -> {
            Gfx.glass(c, 0, 0, 190, h, 10);
            int tx = 8;
            if (cover) {
                Gfx.round(c, 8, 8, 24, 24, 5, 0x40FFFFFF);
                Gfx.center(c, "♪", 20, 15, color);
                tx = 38;
            }
            String title = !Spotify.supported() ? "Spotify: tylko Windows" : Spotify.title.isEmpty() ? "Nic nie gra" : Spotify.title;
            Gfx.text(c, fit(title, 190 - tx - 8), tx, cover ? 12 : 6, color);
            int y = cover ? 26 : 17;
            if (artist) {
                Gfx.text(c, fit(Spotify.artist, 190 - tx - 8), tx, y, 0xFFB0B0C4);
                y += 12;
            }
            if (progress) {
                Gfx.round(c, 8, y + 2, 174, 2, 1, 0x40FFFFFF);
                Gfx.round(c, 8, y + 2, 174 * Spotify.progress(), 2, 1, color);
                y += 10;
            }
            if (lyrics) {
                String[] lines = Spotify.lines(count);
                for (int i = 0; i < count; i++)
                    Gfx.text(c, fit(lines[i], 174), 8, y + 4 + i * 11, i == count / 2 ? color : 0x90FFFFFF);
            }
        });
    }

    private static String fit(String s, int width) {
        if (Gfx.width(s) <= width) return s;
        while (!s.isEmpty() && Gfx.width(s + "…") > width) s = s.substring(0, s.length() - 1);
        return s + "…";
    }

    public static void crosshair(DrawContext c) {
        float x = c.getScaledWindowWidth() / 2f, y = c.getScaledWindowHeight() / 2f;
        int color = Config.accent();
        switch (Config.i("crosshair")) {
            case 1 -> Gfx.round(c, x - 1.5f, y - 1.5f, 3, 3, 1.5f, color);
            case 2 -> {
                Gfx.round(c, x - 6, y - 0.5f, 4, 1, 0, color);
                Gfx.round(c, x + 2, y - 0.5f, 4, 1, 0, color);
                Gfx.round(c, x - 0.5f, y - 6, 1, 4, 0, color);
                Gfx.round(c, x - 0.5f, y + 2, 1, 4, 0, color);
            }
            default -> {
                for (int i = 0; i < 32; i++) {
                    double a = i * Math.PI / 16;
                    Gfx.round(c, x + (float) Math.cos(a) * 5 - 0.5f, y + (float) Math.sin(a) * 5 - 0.5f, 1, 1, 0.5f, color);
                }
            }
        }
    }

    private static void chip(DrawContext c, String id, int row, String s, int color) {
        Layout.element(c, id, Gfx.width(s) + 14, 15, 0.01f, 0.02f + row * 0.055f, () -> {
            Gfx.glass(c, 0, 0, Gfx.width(s) + 14, 15, 7);
            Gfx.text(c, s, 7, 4, color);
        });
    }

    private static void key(DrawContext c, KeyBinding k, String s, int x, int y, int w) {
        Gfx.glass(c, x, y, w, 20, 6);
        if (k.isPressed()) Gfx.round(c, x, y, w, 20, 6, Config.accent() & 0xD0FFFFFF);
        Gfx.center(c, s, x + w / 2f, y + 6, -1);
    }
}
