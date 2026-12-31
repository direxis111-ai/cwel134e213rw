package wild.visuals;

import com.google.gson.Gson;
import net.fabricmc.loader.api.FabricLoader;
import java.nio.file.*;
import java.util.*;

public final class Config {
    public record Opt(String tab, String key, String name, float def, float min, float max, String[] choices, String text) {
        public boolean toggle() { return choices == null && max == 0 && text == null; }
        public boolean slider() { return choices == null && max != 0; }
    }
    public static final String[] TABS = {"Walka", "HUD", "Wygląd", "Szafka", "Noże", "Kill efekty", "Zwierzaki", "Dźwięki", "Spotify", "Rozmieszczenie"};
    public static final List<Opt> OPTS = new ArrayList<>();
    private static final Map<String, Float> VALUES = new HashMap<>();

    public static final String[] EFFECTS = {"Wył.", "UFO", "Pogrzeb", "Piorun", "Dusza", "Czarna dziura", "Anioł", "Rakieta", "Kowadło", "Meteor",
            "Kryształ", "Tornado", "Wybuch neon", "Lodowy grób", "Phoenix"};
    public static final int[] SKY = {0, 0x7B4DFF, 0xFF7AC8, 0xFF8A4C, 0x5CE1C2, 0x8B0F1A, 0x0B0F3A, 0x00E5FF, 0xFF00AA, 0x1A0033, 0xFFE066, 0x00FF9C};
    public static final int[] FOG = {0, 0xC3A6FF, 0xFFC4E4, 0xFFC08A, 0xC8FFF0, 0x3A0509, 0x2B1B6B, 0x80F0FF, 0xFF80D0, 0x2A1040, 0xFFE8A0, 0x80FFC8};
    public static final long[] TIME = {-1, 6000, 12800, 18000};
    public static final int[] COLOR = {0xFFFFFF, 0x3DBBFF, 0xFF66C4, 0xFFC83D, 0x55FF88, 0, 0x00E5FF, 0xFF00FF, 0x7BFF00, 0xFF6B00};
    public static final String[] FONTS = {"default", "uniform", "alt", "illageralt", "ui", "default", "uniform"};
    public static final String[] CAPE_FILES = {"", "blue", "purple", "fire"};
    public static final int[] ACCENT = {0xFF8B6CFF, 0xFF3DBBFF, 0xFFFF5C9D, 0xFF4DE38A, 0xFFFFB83D};
    private static final String[] COLORS = {"Fiolet", "Błękit", "Róż", "Zieleń", "Złoto"};

    private static void on(String tab, String key, String name, boolean def) { OPTS.add(new Opt(tab, key, name, def ? 1 : 0, 0, 0, null, null)); }
    private static void pick(String tab, String key, String name, int def, String... c) { OPTS.add(new Opt(tab, key, name, def, 0, 0, c, null)); }
    private static void range(String tab, String key, String name, float def, float min, float max) { OPTS.add(new Opt(tab, key, name, def, min, max, null, null)); }

    private static final Map<String, String> TEXT = new HashMap<>();
    private static void field(String tab, String key, String name, String def) { OPTS.add(new Opt(tab, key, name, 0, 0, 0, null, def)); }
    public static String text(String key) {
        String v = TEXT.get(key);
        if (v != null) return v;
        for (Opt o : OPTS) if (o.key.equals(key)) return o.text;
        return "";
    }
    public static void setText(String key, String v) { TEXT.put(key, v); }
    public static float get(String key, float def) { return VALUES.getOrDefault(key, def); }

    static {
        String w = "Walka", h = "HUD", l = "Wygląd", s = "Szafka", n = "Noże", k = "Kill efekty", p = "Zwierzaki", d = "Dźwięki", m = "Spotify";
        pick(w, "particle", "Cząsteczki po ciosie", 1, "Brak", "Gwiazdki", "Serca", "Śnieżynki", "Blask", "Kryształki");
        pick(w, "particleColor", "Kolor cząsteczek", 0, COLORS);
        range(w, "amount", "Ilość cząsteczek", 12, 4, 40);
        on(w, "bubbles", "Hit Bubbles", true);
        on(w, "esp", "Target ESP", true);
        on(w, "target", "Target HUD", true);
        on(w, "targetHead", "Target HUD: głowa", true);
        on(w, "targetArmor", "Target HUD: zbroja", true);
        on(w, "mortal", "Manekin do zabicia", true);
        range(w, "dummyHp", "HP manekina", 20, 1, 100);

        on(h, "watermark", "Watermark", true);
        on(h, "fps", "FPS", true);
        on(h, "ping", "Ping", true);
        on(h, "xyz", "Koordynaty", true);
        on(h, "cps", "CPS", false);
        on(h, "dir", "Kierunek", false);
        on(h, "clock", "Zegar", false);
        on(h, "kills", "Licznik zabójstw", true);
        on(h, "keys", "Klawisze", true);
        on(h, "armor", "Armor HUD", true);
        on(h, "potions", "Potion HUD", true);
        on(h, "inventory", "Inventory HUD", false);
        on(h, "notify", "Powiadomienia", true);
        pick(h, "crosshair", "Celownik", 0, "Vanilla", "Kropka", "Krzyżyk", "Kółko");
        on(h, "logo", "Logo Wild Visuals", true);

        pick(l, "accent", "Kolor interfejsu", 0, COLORS);
        pick(l, "sky", "Niebo", 0, "Vanilla", "Fiolet", "Róż", "Zachód", "Mięta", "Krew", "Noc neon",
                "Cyjan", "Magenta", "Głęboki kosmos", "Złoty wschód", "Aurora");
        pick(l, "time", "Pora dnia", 0, "Serwer", "Dzień", "Zachód", "Noc");
        on(l, "jump", "Jump Circles", true);
        on(l, "hat", "China Hat", false);
        on(l, "trail", "Smuga za graczem", false);
        on(l, "zoom", "Zoom (C)", true);
        on(l, "sprint", "Auto sprint", false);

        pick(s, "cape", "Peleryna", 1, "Z konta", "Niebieska", "Fioletowa", "Ogień", "Brak");
        pick(s, "gloves", "Rękawice", 0, "Brak", "Czarne", "Neon błękit", "Neon róż", "Złote", "Kryształ");
        pick(s, "nickColor", "Kolor nicku", 0, "Domyślny", "Błękit", "Róż", "Złoty", "Zielony", "Tęcza",
                "Neon błękit", "Neon magenta", "Neon zieleń", "Neon pomarańcz");
        pick(s, "nickFont", "Czcionka nicku", 0, "Zwykła", "Uniform", "Zaklęcia", "Illager", "Wild", "Gruba", "Cienka");
        on(s, "nickAnim", "Animowany kolor nicku", false);
        pick(s, "nickAnimStyle", "Styl animacji nicku", 0, "Tęcza", "Neon pulse", "Wave", "Glow");

        pick(n, "knife", "Model noża", 1, "Wył.", "Karambit", "Motylek", "M9 Bayonet", "Bayonet", "Item z gry");
        pick(n, "skin", "Skin noża", 3, "Doppler Ruby", "Gamma Emerald", "Doppler Phase 1", "Doppler Phase 2", "Doppler Phase 4", "Kryształ", "Zorza", "Fade", "Marble", "Void");
        pick(n, "knifeOn", "Nóż pokazuj na", 0, "Pusta ręka", "Wybrany item", "Ręka i item");
        field(n, "knifeTarget", "Wybrany item", "netherite_sword");
        field(n, "knifeItem", "Item jako nóż", "diamond_sword");
        on(n, "arm", "Pokaż rękę z nożem", true);
        range(n, "vmX", "Nóż: lewo / prawo", 0, -0.5f, 0.5f);
        range(n, "vmY", "Nóż: dół / góra", 0, -0.5f, 0.5f);
        range(n, "vmZ", "Nóż: bliżej / dalej", 0, -0.5f, 0.5f);
        range(n, "vmRot", "Nóż: obrót", 0, -90, 90);

        pick(k, "kill", "Efekt zabójstwa", 1, EFFECTS);
        on(k, "banner", "Baner zabójstwa", true);
        on(k, "killPlayers", "Efekty na graczach", true);
        range(k, "killLength", "Długość efektu (tiki)", 110, 60, 200);

        pick(d, "hitSound", "Hit sound", 1, "Brak", "Bąbel", "Bonk", "Neon", "Cios", "Tik", "Kryształ", "Retro");
        pick(d, "critSound", "Crit sound", 1, "Brak", "Szkło", "Mocny", "Moneta", "Grom");
        pick(d, "killSound", "Dźwięk zabójstwa", 1, "Brak", "Fanfara", "Dzwon", "Laser", "Retro");
        on(d, "uiSounds", "Dźwięki menu", true);
        range(d, "volume", "Głośność", 1f, 0f, 1f);

        on(m, "spotify", "Synchronizacja Spotify", false);
        on(m, "lyrics", "Pokazuj tekst", true);
        pick(m, "lyricsLines", "Liczba linijek", 1, "1", "3", "5");
        range(m, "lyricsOffset", "Przesunięcie tekstu (s)", 0, -3, 3);
        pick(m, "spotFont", "Czcionka Spotify", 0, "Zwykła", "Uniform", "Zaklęcia", "Illager", "Wild",
                "Gruba", "Cienka", "Monospace", "Serif", "Display");
        pick(m, "spotColor", "Kolor Spotify", 0, "Akcent", "Biały", "Błękit", "Róż", "Złoty", "Zielony", "Neon");
        on(m, "spotCover", "Okładka albumu", true);
        on(m, "spotProgress", "Pasek postępu", true);
        on(m, "spotArtist", "Pokaż artystę", true);

        pick(p, "pet", "Zwierzak", 0, "Brak", "Kosmita", "Pies", "Kot", "Duszek", "Smoczek",
                "Robak", "Płomyk", "Szkielet", "Slime", "Enderman");
        range(p, "petSize", "Rozmiar", 1f, 0.5f, 2f);
    }

    private static Path file() { return FabricLoader.getInstance().getConfigDir().resolve("wildvisuals3.json"); }

    public static float get(String key) {
        Float v = VALUES.get(key);
        if (v != null) return v;
        for (Opt o : OPTS) if (o.key.equals(key)) return o.def;
        return 0;
    }
    public static int i(String key) { return Math.round(get(key)); }
    public static boolean is(String key) { return get(key) > 0.5f; }
    public static void set(String key, float v) { VALUES.put(key, v); }
    public static void reset(String prefix) { VALUES.keySet().removeIf(k -> k.startsWith(prefix)); }
    public static int accent() { return ACCENT[Math.floorMod(i("accent"), ACCENT.length)]; }

    private record Saved(Map<String, Float> n, Map<String, String> t) {}
    public static void load() {
        try {
            Saved d = new Gson().fromJson(Files.readString(file()), Saved.class);
            if (d != null) { VALUES.putAll(d.n()); TEXT.putAll(d.t()); }
        } catch (Exception ignored) {}
    }
    public static void save() {
        try { Files.writeString(file(), new Gson().toJson(new Saved(VALUES, TEXT))); }
        catch (Exception e) { e.printStackTrace(); }
    }
    public static int nickRgb() {
        int c = i("nickColor");
        if (c == 5 || is("nickAnim")) {
            float t = (System.currentTimeMillis() % 3000) / 3000f;
            int style = i("nickAnimStyle");
            if (style == 1) { // neon pulse
                float pulse = 0.6f + 0.4f * (float) Math.sin(System.currentTimeMillis() / 400.0);
                int base = c >= 6 ? COLOR[c] : 0x00E5FF;
                int r = (int) (((base >> 16) & 0xFF) * pulse);
                int g = (int) (((base >> 8) & 0xFF) * pulse);
                int b = (int) ((base & 0xFF) * pulse);
                return (r << 16) | (g << 8) | b;
            }
            if (style == 2) { // wave
                t = (System.currentTimeMillis() % 2000) / 2000f;
            }
            return java.awt.Color.HSBtoRGB(t, 0.85f, 1f) & 0xFFFFFF;
        }
        if (c >= COLOR.length) return 0xFFFFFF;
        return COLOR[c];
    }
}
