package wild.visuals;

import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.screen.Screen;
import net.minecraft.text.Text;
import java.util.*;

public class Menu extends Screen {
    private static int tab;
    private float scroll, smooth;
    private Config.Opt dragged;
    private final long opened = System.currentTimeMillis();
    private final Map<String, Float> anim = new HashMap<>();
    private static final int W = 460, H = 290;
    private String search = "", typing;

    public Menu() { super(Text.literal("Wild Visuals")); Snd.play("ui_open"); }

    private float x() { return (width - W) / 2f; }
    private float y() { return (height - H) / 2f; }
    private List<Config.Opt> opts() {
        String q = search.toLowerCase(Locale.ROOT);
        return Config.OPTS.stream().filter(o -> !o.tab().equals("-")
                && (q.isEmpty() ? o.tab().equals(Config.TABS[tab]) : (o.name() + " " + o.tab()).toLowerCase(Locale.ROOT).contains(q))).toList();
    }
    private List<String> actions() {
        if (!search.isEmpty()) return List.of();
        String dummy = Dummy.exists() ? "Usuń manekina" : "Postaw manekina";
        return switch (tab) {
            case 0, 5 -> List.of(dummy);
            case 9 -> List.of("Przesuwaj elementy", "Resetuj rozmieszczenie");
            default -> List.of();
        };
    }
    private void act(String name) {
        if (name.startsWith("Przesuwaj")) client.setScreen(new LayoutScreen());
        else if (name.startsWith("Resetuj")) Config.reset("pos.");
        else Dummy.toggle(client);
    }
    private int maxScroll() { return Math.max(0, (opts().size() + actions().size()) * 29 - (H - 46)); }

    @Override
    public boolean charTyped(char ch, int modifiers) {
        if (typing != null) {
            if (Character.isLetterOrDigit(ch) || ch == '_' || ch == ':') Config.setText(typing, Config.text(typing) + Character.toLowerCase(ch));
        } else if (search.length() < 30) { search += ch; scroll = smooth = 0; }
        return true;
    }

    @Override
    public boolean keyPressed(int key, int scan, int modifiers) {
        if (key == 259) { // backspace
            if (typing != null) { String s = Config.text(typing); if (!s.isEmpty()) Config.setText(typing, s.substring(0, s.length() - 1)); }
            else if (!search.isEmpty()) search = search.substring(0, search.length() - 1);
            return true;
        }
        if (key == 257 && typing != null) { typing = null; return true; }
        return super.keyPressed(key, scan, modifiers);
    }

    @Override
    public void renderBackground(DrawContext c, int mx, int my, float delta) {
        applyBlur();
        c.fillGradient(0, 0, width, height, (Config.accent() & 0x00FFFFFF) | 0x30000000, 0x90050510);
    }

    @Override
    public void render(DrawContext c, int mx, int my, float delta) {
        super.render(c, mx, my, delta);
        float p = Math.min(1f, (System.currentTimeMillis() - opened) / 220f), ease = 1 - (1 - p) * (1 - p) * (1 - p);
        float x = x(), y = y() + (1 - ease) * 18;
        smooth += (scroll - smooth) * 0.35f;
        Gfx.glass(c, x, y, W, H, 14);
        Gfx.text(c, "Wild Visuals", x + 16, y + 14, 0xFFFFFFFF);
        Gfx.round(c, x + 16, y + 28, 30, 2, 1, Config.accent());
        for (int i = 0; i < Config.TABS.length; i++) {
            float ty = y + 42 + i * 24;
            if (i == tab) Gfx.round(c, x + 10, ty, 100, 22, 8, Config.accent() & 0xD0FFFFFF);
            else if (Gfx.in(mx, my, x + 10, ty, 100, 22)) Gfx.round(c, x + 10, ty, 100, 22, 8, 0x25FFFFFF);
            Gfx.text(c, Config.TABS[i], x + 20, ty + 7, i == tab ? 0xFFFFFFFF : 0xFFB8BAD0);
        }
        Gfx.round(c, x + 120, y + 8, W - 130, 22, 9, typing == null ? 0x30FFFFFF : 0x18FFFFFF);
        Gfx.text(c, search.isEmpty() ? "Wyszukaj moduł..." : search + "_", x + 130, y + 15, search.isEmpty() ? 0xFF9092A8 : -1);
        c.enableScissor((int) x + 118, (int) y + 34, (int) x + W - 6, (int) y + H - 8);
        List<Config.Opt> list = opts();
        for (int i = 0; i < list.size() + actions().size(); i++) {
            float ry = y + 36 + i * 29 - smooth, rx = x + 120, rw = W - 130;
            boolean hover = Gfx.in(mx, my, rx, ry, rw, 25);
            Gfx.round(c, rx, ry, rw, 25, 9, hover ? 0x38FFFFFF : 0x18FFFFFF);
            if (i >= list.size()) {
                Gfx.center(c, actions().get(i - list.size()), rx + rw / 2, ry + 9, Config.accent());
                continue;
            }
            Config.Opt o = list.get(i);
            Gfx.text(c, o.name(), rx + 10, ry + 9, 0xFFFFFFFF);
            float v = Config.get(o.key()), end = rx + rw - 10;
            if (o.text() != null) {
                String t = Config.text(o.key()) + (o.key().equals(typing) ? "_" : "");
                Gfx.round(c, end - 130, ry + 4, 130, 17, 6, o.key().equals(typing) ? 0x70FFFFFF : 0x30FFFFFF);
                Gfx.text(c, t, end - 124, ry + 9, -1);
            } else if (o.toggle()) {
                float a = anim.merge(o.key(), v, (old, n) -> old + (v - old) * 0.25f);
                Gfx.round(c, end - 28, ry + 6, 28, 13, 6.5f, Config.is(o.key()) ? Config.accent() : 0x60FFFFFF);
                Gfx.round(c, end - 26 + a * 15, ry + 8, 9, 9, 4.5f, 0xFFFFFFFF);
            } else if (o.slider()) {
                float f = (v - o.min()) / (o.max() - o.min());
                Gfx.round(c, end - 90, ry + 11, 90, 4, 2, 0x50FFFFFF);
                Gfx.round(c, end - 90, ry + 11, 90 * f, 4, 2, Config.accent());
                Gfx.round(c, end - 94 + 90 * f, ry + 9, 8, 8, 4, 0xFFFFFFFF);
                String s = o.max() > 3 ? String.valueOf(Math.round(v)) : String.format("%.2f", v);
                Gfx.text(c, s, end - 100 - Gfx.width(s), ry + 9, 0xFFB8BAD0);
            } else {
                String s = "‹  " + o.choices()[Math.floorMod(Math.round(v), o.choices().length)] + "  ›";
                Gfx.text(c, s, end - Gfx.width(s), ry + 9, Config.accent());
            }
        }
        c.disableScissor();
    }

    private void slide(Config.Opt o, double mx) {
        float f = (float) Math.clamp((mx - (x() + W - 110)) / 90, 0, 1);
        Config.set(o.key(), o.min() + f * (o.max() - o.min()));
    }

    @Override
    public boolean mouseClicked(double mx, double my, int button) {
        float x = x(), y = y();
        for (int i = 0; i < Config.TABS.length; i++)
            if (Gfx.in(mx, my, x + 10, y + 42 + i * 24, 100, 22)) { tab = i; scroll = smooth = 0; Snd.play("ui_click"); return true; }
        typing = null;
        if (!Gfx.in(mx, my, x + 120, y + 36, W - 130, H - 44)) return true;
        List<Config.Opt> list = opts();
        List<String> actions = actions();
        for (int i = 0; i < list.size() + actions.size(); i++) {
            if (!Gfx.in(mx, my, x + 120, y + 36 + i * 29 - smooth, W - 130, 25)) continue;
            if (i >= list.size()) {
                Snd.play("ui_click");
                act(actions.get(i - list.size()));
                return true;
            }
            Config.Opt o = list.get(i);
            if (o.text() != null) { typing = o.key(); return true; }
            if (o.slider()) {
                if (mx >= x + W - 116) { dragged = o; slide(o, mx); }
                return true;
            }
            int n = o.toggle() ? 2 : o.choices().length;
            Config.set(o.key(), Math.floorMod(Config.i(o.key()) + (button == 1 ? -1 : 1), n));
            Snd.play("ui_toggle");
            if (o.toggle()) Hud.notify(o.name() + (Config.is(o.key()) ? " włączone" : " wyłączone"));
            if (o.key().equals("hitSound") || o.key().equals("critSound")) WildVisuals.hitSound(o.key().equals("critSound"));
            if (o.key().equals("killSound")) WildVisuals.killSound();
            return true;
        }
        return true;
    }

    @Override
    public boolean mouseDragged(double mx, double my, int button, double dx, double dy) {
        if (dragged != null) slide(dragged, mx);
        return true;
    }
    @Override
    public boolean mouseReleased(double mx, double my, int button) { dragged = null; return true; }
    @Override
    public boolean mouseScrolled(double mx, double my, double horizontal, double vertical) {
        scroll = Math.clamp(scroll - (float) vertical * 29, 0, maxScroll());
        return true;
    }
    @Override
    public void removed() { Config.save(); }
    @Override
    public boolean shouldPause() { return false; }
}
