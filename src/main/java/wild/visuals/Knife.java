package wild.visuals;

import net.minecraft.client.MinecraftClient;
import net.minecraft.client.network.AbstractClientPlayerEntity;
import net.minecraft.client.render.*;
import net.minecraft.client.render.entity.PlayerEntityRenderer;
import net.minecraft.client.util.math.MatrixStack;
import net.minecraft.entity.player.PlayerModelPart;
import net.minecraft.item.ItemStack;
import net.minecraft.item.ModelTransformationMode;
import net.minecraft.registry.Registries;
import net.minecraft.util.Identifier;
import net.minecraft.util.math.RotationAxis;
import org.joml.Matrix4f;
import org.joml.Quaternionf;
import org.joml.Vector3f;

// kontrolki jak w CS: LPM cięcie, PPM pchnięcie, F oglądanie
public final class Knife {
    private static final String[] SKINS = {"ruby", "emerald", "phase1", "phase2", "phase4", "crystal", "aurora", "ruby", "phase1", "crystal"};
    private static long draw, slash, stab, inspect;
    private static boolean held, wasUse, wasAttack;
    private static int side = 1;

    public static boolean active() {
        var p = MinecraftClient.getInstance().player;
        if (p == null || Config.i("knife") == 0 || p.isInvisible()) return false;
        ItemStack s = p.getMainHandStack();
        int on = Config.i("knifeOn");
        if (s.isEmpty()) return on != 1;
        return on != 0 && Registries.ITEM.getId(s.getItem()).getPath().equals(Config.text("knifeTarget").trim());
    }

    public static void startTick(MinecraftClient mc) {
        boolean now = active() && mc.currentScreen == null;
        if (now && !held) { draw = System.currentTimeMillis(); inspect = 0; }
        held = now;
        if (!now) return;
        long t = System.currentTimeMillis();
        while (mc.options.swapHandsKey.wasPressed()) inspect = t;
        boolean attack = mc.options.attackKey.isPressed(), use = mc.options.useKey.isPressed();
        if (attack && !wasAttack && t - slash > 280) { slash = t; side = -side; inspect = 0; }
        if (use && !wasUse && t - stab > 700) { stab = t; inspect = 0; }
        wasAttack = attack;
        wasUse = use;
    }

    private static float progress(long start, float length) { return Math.clamp((System.currentTimeMillis() - start) / length, 0f, 1f); }
    private static float smooth(float t) { return t * t * t * (t * (t * 6 - 15) + 10); }
    // klatki kluczowe: czas, wartość, czas, wartość...
    private static float key(float t, float... k) {
        for (int i = 0; i + 3 < k.length; i += 2)
            if (t <= k[i + 2]) return k[i + 1] + (k[i + 3] - k[i + 1]) * smooth(Math.clamp((t - k[i]) / (k[i + 2] - k[i]), 0f, 1f));
        return k[k.length - 1];
    }
    private static void rot(MatrixStack ms, RotationAxis axis, float deg) { ms.multiply(axis.rotationDegrees(deg)); }

    public static void render(AbstractClientPlayerEntity player, MatrixStack ms, VertexConsumerProvider consumers, float equip, int light) {
        int model = Config.i("knife");
        float d = progress(draw, model == 2 ? 800 : 550), s = progress(slash, 330), st = progress(stab, 700), in = progress(inspect, 3800);
        float cut = (float) Math.sin(smooth(s) * Math.PI);
        float back = key(st, 0, 0, 0.3f, 1, 0.45f, 0), thrust = key(st, 0.3f, 0, 0.45f, 1, 1, 0);
        float show = in < 1 ? key(in, 0, 0, 0.14f, 1, 0.86f, 1, 1, 0) : 0;

        ms.push();
        ms.translate(0.44f + Config.get("vmX") - cut * 0.4f * side - thrust * 0.3f + back * 0.12f - show * 0.2f,
                -0.36f + Config.get("vmY") - equip * 0.6f - (1 - smooth(d)) * 0.5f + cut * 0.12f + back * 0.2f + show * 0.11f,
                -0.72f - Config.get("vmZ") + back * 0.18f - thrust * 0.45f - cut * 0.12f);
        rot(ms, RotationAxis.POSITIVE_Y, 14 + cut * 55 * side);
        rot(ms, RotationAxis.POSITIVE_Z, 18 + cut * 70 * side);
        if (Config.is("arm")) arm(player, ms, consumers, light);
        rot(ms, RotationAxis.POSITIVE_Y, Config.get("vmRot") + show * 50);
        rot(ms, RotationAxis.POSITIVE_Z, -show * 25);
        rot(ms, RotationAxis.POSITIVE_X, (model == 1 ? -28 : -55) - cut * 30 - thrust * 55 + back * 40);

        Identifier skin = Identifier.of("wildvisuals", "textures/knife/" + SKINS[Config.i("skin")] + ".png");
        if (model == 1) karambit(ms, consumers, skin, d, in);
        else if (model == 2) butterfly(ms, consumers, skin, d, in);
        else if (model == 5) item(ms, consumers, light, d, in);
        else bayonet(ms, consumers, skin, model == 3, d, in);
        ms.pop();
    }

    // prawdziwa ręka ze skinem gracza
    private static void arm(AbstractClientPlayerEntity player, MatrixStack ms, VertexConsumerProvider consumers, int light) {
        PlayerEntityRenderer r = (PlayerEntityRenderer) (Object) MinecraftClient.getInstance().getEntityRenderDispatcher().getRenderer(player);
        ms.push();
        ms.multiply(new Quaternionf().rotationTo(new Vector3f(0, 1, 0), new Vector3f(-0.25f, 0.65f, -0.72f).normalize()));
        ms.scale(0.8f, 0.8f, 0.8f);
        ms.translate(6 / 16f, -11 / 16f, 0);
        r.renderRightArm(ms, consumers, light, player.getSkinTextures().texture(), player.isPartVisible(PlayerModelPart.RIGHT_SLEEVE));
        ms.pop();
    }

    private static void tex(VertexConsumer v, Matrix4f m, int color, float x, float y, float z, float u, float w) {
        v.vertex(m, x, y, z).color(color).texture(u, w).overlay(OverlayTexture.DEFAULT_UV)
                .light(LightmapTextureManager.MAX_LIGHT_COORDINATE).normal(0, 1, 0);
    }

    private static float spline(float a, float b, float c, float d, float t) {
        return 0.5f * (2 * b + (c - a) * t + (2 * a - 5 * b + 4 * c - d) * t * t + (3 * b - a - 3 * c + d) * t * t * t);
    }

    // gładkie ostrze z przekrojów {y, grzbiet, ostrze}
    private static void blade(MatrixStack ms, VertexConsumerProvider consumers, Identifier skin, float[][] s, float thick, int alpha) {
        VertexConsumer v = consumers.getBuffer(RenderLayer.getEntityTranslucent(skin));
        Matrix4f m = ms.peek().getPositionMatrix();
        int steps = (s.length - 1) * 5;
        float[] prev = s[0];
        for (int i = 1; i <= steps; i++) {
            int k = Math.min((i - 1) / 5, s.length - 2);
            float t = (i - k * 5) / 5f;
            float[] p = new float[3];
            for (int j = 0; j < 3; j++)
                p[j] = spline(s[Math.max(k - 1, 0)][j], s[k][j], s[k + 1][j], s[Math.min(k + 2, s.length - 1)][j], t);
            float u0 = (i - 1f) / steps, u1 = (float) i / steps;
            float am = prev[1] + (prev[2] - prev[1]) * 0.6f, bm = p[1] + (p[2] - p[1]) * 0.6f;
            for (int sd = -1; sd <= 1; sd += 2) {
                float x = thick * sd;
                int c = alpha << 24 | (sd < 0 ? 0xFFFFFF : 0xD8D8E0);
                tex(v, m, c, x, prev[0], prev[1], u0, 0); tex(v, m, c, x, p[0], p[1], u1, 0);
                tex(v, m, c, x, p[0], bm, u1, 0.6f); tex(v, m, c, x, prev[0], am, u0, 0.6f);
                tex(v, m, c, x, prev[0], am, u0, 0.6f); tex(v, m, c, x, p[0], bm, u1, 0.6f);
                tex(v, m, c, 0, p[0], p[2], u1, 1); tex(v, m, c, 0, prev[0], prev[2], u0, 1);
            }
            int c = alpha << 24 | 0x808088;
            tex(v, m, c, -thick, prev[0], prev[1], u0, 0.05f); tex(v, m, c, thick, prev[0], prev[1], u0, 0.05f);
            tex(v, m, c, thick, p[0], p[1], u1, 0.05f); tex(v, m, c, -thick, p[0], p[1], u1, 0.05f);
            prev = p;
        }
    }

    private static VertexConsumer solid(VertexConsumerProvider consumers) { return consumers.getBuffer(RenderLayer.getDebugQuads()); }

    private static void ring(MatrixStack ms, VertexConsumer v, float y, float z, float radius) {
        for (int i = 0; i < 24; i++) {
            ms.push();
            ms.translate(0, y, z);
            rot(ms, RotationAxis.POSITIVE_X, i * 15);
            Draw.box(ms, v, 0, radius, 0, 0.026f, 0.013f, radius * 0.28f, 0xFFB8C0D0);
            ms.pop();
        }
    }

    private static final float[][] KARAMBIT = {{-0.095f, 0.045f, -0.045f}, {-0.15f, 0.052f, -0.052f}, {-0.2f, 0.042f, -0.06f}, {-0.245f, 0.02f, -0.072f},
            {-0.285f, -0.012f, -0.092f}, {-0.315f, -0.05f, -0.12f}, {-0.338f, -0.092f, -0.148f}, {-0.355f, -0.14f, -0.178f}, {-0.366f, -0.212f, -0.214f}};

    private static float karambitSpin(float d, float in) {
        float spin = (1 - smooth(d)) * 720;
        if (in < 1) spin += key(in, 0, 0, 0.12f, -35, 0.46f, 1480, 0.52f, 1430, 0.57f, 1440, 0.72f, 1440, 0.78f, 1405, 0.94f, 2180, 1, 2160);
        return spin;
    }

    private static void karambit(MatrixStack ms, VertexConsumerProvider consumers, Identifier skin, float d, float in) {
        float spin = karambitSpin(d, in);
        float speed = spin - karambitSpin(d, Math.max(0, in - 0.012f));
        float flat = in < 1 ? key(in, 0.54f, 0, 0.63f, 80, 0.71f, -15, 0.76f, 0) : 0;
        ms.translate(0, 0.105f, 0); // obrót wokół pierścienia
        for (int ghost = Math.abs(speed) > 12 ? 3 : 0; ghost > 0; ghost--) { // smuga przy szybkim kręceniu
            ms.push();
            rot(ms, RotationAxis.POSITIVE_X, spin - speed * ghost * 0.4f);
            ms.translate(0, -0.105f, 0);
            blade(ms, consumers, skin, KARAMBIT, 0.008f, 90 - ghost * 22);
            ms.pop();
        }
        rot(ms, RotationAxis.POSITIVE_X, spin);
        ms.translate(0, -0.105f, 0);
        rot(ms, RotationAxis.POSITIVE_Y, flat);
        blade(ms, consumers, skin, KARAMBIT, 0.013f, 255);
        float[][] grip = {{0.07f, 0.036f, -0.03f}, {0.02f, 0.044f, -0.026f}, {-0.04f, 0.033f, -0.038f}, {-0.098f, 0.033f, -0.042f}};
        // rękojeść solidna – mniej bugów UV
        VertexConsumer vg = consumers.getBuffer(RenderLayer.getDebugQuads());
        for (int i = 0; i < grip.length - 1; i++) {
            float y0 = grip[i][0], y1 = grip[i + 1][0];
            float z0 = grip[i][1], z1 = grip[i + 1][1];
            Draw.box(ms, vg, 0, (y0 + y1) / 2, (z0 + z1) / 2, 0.036f, Math.abs(y1 - y0) + 0.01f, Math.abs(z1 - z0) + 0.02f, 0xFF2A2E38);
        }
        VertexConsumer v = solid(consumers);
        ring(ms, v, 0.108f, 0, 0.044f);
        for (float y : new float[]{0.04f, -0.055f}) Draw.box(ms, v, 0, y, 0, 0.046f, 0.018f, 0.018f, 0xFFD0D6E4);
        Draw.box(ms, v, 0, -0.096f, 0, 0.044f, 0.016f, 0.08f, 0xFF30333D);
    }

    private static void butterfly(MatrixStack ms, VertexConsumerProvider consumers, Identifier skin, float d, float in) {
        float flip = (1 - smooth(d)) * 360, other = 0, whole = 0;
        if (in < 1) {
            flip += key(in, 0.08f, 0, 0.22f, 200, 0.28f, 160, 0.42f, 720);
            whole = key(in, 0.36f, 0, 0.55f, 390, 0.62f, 360);
            other = key(in, 0.58f, 0, 0.7f, -220, 0.76f, -170, 0.92f, -720);
        }
        rot(ms, RotationAxis.POSITIVE_X, whole);
        float[][] shape = {{0.09f, 0.025f, -0.03f}, {0.17f, 0.028f, -0.04f}, {0.25f, 0.027f, -0.043f}, {0.32f, 0.03f, -0.038f},
                {0.38f, 0.02f, -0.025f}, {0.425f, 0.002f, -0.01f}, {0.45f, -0.014f, -0.016f}};
        blade(ms, consumers, skin, shape, 0.009f, 255);
        VertexConsumer v = solid(consumers);
        for (int h = 0; h < 2; h++) {
            ms.push();
            ms.translate(0, 0.085f, h == 0 ? 0.019f : -0.019f);
            rot(ms, RotationAxis.POSITIVE_X, h == 0 ? flip : -other);
            for (float x : new float[]{-0.013f, 0.013f}) {
                Draw.box(ms, v, x, -0.11f, -0.012f, 0.007f, 0.23f, 0.007f, 0xFFAEB6C8);
                Draw.box(ms, v, x, -0.11f, 0.012f, 0.007f, 0.23f, 0.007f, 0xFFAEB6C8);
                for (int i = 0; i < 6; i++) Draw.box(ms, v, x, -0.02f - i * 0.038f, 0, 0.006f, 0.016f, 0.03f, 0xFF7C849A);
            }
            Draw.box(ms, v, 0, -0.228f, 0, 0.036f, 0.018f, 0.032f, 0xFF3A3F4E);
            Draw.box(ms, v, 0, 0, 0, 0.042f, 0.018f, 0.018f, 0xFFD8DEEC);
            ms.pop();
        }
    }

    private static void bayonet(MatrixStack ms, VertexConsumerProvider consumers, Identifier skin, boolean m9, float d, float in) {
        float toss = 0, turn = 0;
        float spin = (1 - smooth(d)) * -360;
        if (in < 1) {
            turn = key(in, 0.12f, 0, 0.26f, 95, 0.4f, 95, 0.52f, -70, 0.62f, 0);
            toss = key(in, 0.62f, 0, 0.74f, 1, 0.88f, 0);
            spin += key(in, 0.62f, 0, 0.88f, 720);
        }
        ms.translate(0, toss * 0.22f + 0.1f, 0);
        rot(ms, RotationAxis.POSITIVE_X, spin);
        ms.translate(0, -0.1f, 0);
        rot(ms, RotationAxis.POSITIVE_Y, turn);
        float[][] big = {{0.09f, 0.032f, -0.036f}, {0.19f, 0.034f, -0.038f}, {0.3f, 0.034f, -0.044f}, {0.37f, 0.03f, -0.048f},
                {0.43f, 0.01f, -0.047f}, {0.48f, -0.014f, -0.04f}, {0.515f, -0.035f, -0.036f}};
        float[][] slim = {{0.09f, 0.024f, -0.028f}, {0.2f, 0.024f, -0.029f}, {0.31f, 0.024f, -0.03f}, {0.39f, 0.02f, -0.03f},
                {0.45f, 0.006f, -0.027f}, {0.49f, -0.008f, -0.022f}, {0.52f, -0.02f, -0.022f}};
        blade(ms, consumers, skin, m9 ? big : slim, 0.01f, 255);
        VertexConsumer v = solid(consumers);
        if (m9) for (int i = 0; i < 7; i++) Draw.box(ms, v, 0, 0.14f + i * 0.026f, 0.037f, 0.018f, 0.013f, 0.012f, 0xFF9AA2B6); // piłka na grzbiecie
        Draw.box(ms, v, 0, 0.082f, 0.004f, 0.045f, 0.022f, 0.105f, 0xFF2A2D36);
        ring(ms, v, 0.082f, 0.082f, 0.026f);
        Draw.box(ms, v, 0, -0.025f, 0, 0.04f, 0.19f, 0.048f, 0xFF17181D);
        for (int i = 0; i < 6; i++) Draw.box(ms, v, 0, 0.045f - i * 0.028f, 0, 0.047f, 0.012f, 0.056f, 0xFF2B2D35);
        Draw.box(ms, v, 0, -0.132f, 0, 0.048f, 0.032f, 0.062f, 0xFF454955);
    }

    private static void item(MatrixStack ms, VertexConsumerProvider consumers, int light, float d, float in) {
        MinecraftClient mc = MinecraftClient.getInstance();
        Identifier id = Identifier.tryParse(Config.text("knifeItem").trim());
        if (id == null) return;
        ms.translate(0, 0.1f, 0);
        rot(ms, RotationAxis.POSITIVE_X, karambitSpin(d, in) + 55);
        mc.getItemRenderer().renderItem(new ItemStack(Registries.ITEM.get(id)), ModelTransformationMode.FIRST_PERSON_RIGHT_HAND,
                light, OverlayTexture.DEFAULT_UV, ms, consumers, mc.world, 0);
    }
}
