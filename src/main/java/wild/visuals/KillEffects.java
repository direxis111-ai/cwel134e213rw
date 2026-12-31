package wild.visuals;

import net.fabricmc.fabric.api.client.rendering.v1.WorldRenderContext;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.render.RenderLayer;
import net.minecraft.client.render.VertexConsumer;
import net.minecraft.client.util.math.MatrixStack;
import net.minecraft.entity.Entity;
import net.minecraft.entity.EntityType;
import net.minecraft.entity.LightningEntity;
import net.minecraft.entity.LivingEntity;
import net.minecraft.particle.ParticleTypes;
import net.minecraft.sound.SoundCategory;
import net.minecraft.sound.SoundEvents;
import net.minecraft.util.math.RotationAxis;
import net.minecraft.util.math.Vec3d;
import net.minecraft.particle.ParticleEffect;
import net.minecraft.sound.SoundEvent;
import net.minecraft.client.network.AbstractClientPlayerEntity;
import net.minecraft.client.util.SkinTextures;
import net.minecraft.client.render.LightmapTextureManager;
import net.minecraft.client.render.OverlayTexture;
import net.minecraft.util.Identifier;
import org.joml.Matrix4f;
import java.util.*;

public final class KillEffects {
    private record Fx(int type, Vec3d pos, int victim, long start, Identifier skin) {}
    private record Body(Matrix4f matrix, Identifier skin) {}
    private static final List<Body> BODIES = new ArrayList<>();
    private static Identifier current;
    public static String victim;
    public static SkinTextures victimSkin;
    public static long killedAt;
    private static final List<Fx> ACTIVE = new ArrayList<>();
    private static final Map<LivingEntity, Long> HIT = new HashMap<>();
    public static final Set<Integer> HIDDEN = new HashSet<>();
    private static long length() { return Math.max(40, Config.i("killLength")); }
    private static long ticks;
    public static int kills;

    public static void hit(Entity e) {
        if (e instanceof LivingEntity l && l.isAlive()) HIT.put(l, ticks);
    }

    public static void tick(MinecraftClient mc) {
        if (mc.world == null) { HIT.clear(); ACTIVE.clear(); HIDDEN.clear(); return; }
        ticks++;
        var it = HIT.entrySet().iterator();
        while (it.hasNext()) {
            var en = it.next();
            LivingEntity l = en.getKey();
            if (l.isDead()) { start(mc, l); it.remove(); }
            else if (ticks - en.getValue() > 100 || l.isRemoved()) it.remove();
        }
        for (Fx f : ACTIVE) particles(f, ticks - f.start);
        ACTIVE.removeIf(f -> {
            boolean done = ticks - f.start > length();
            if (done) HIDDEN.remove(f.victim);
            return done;
        });
    }

    public static void start(MinecraftClient mc, LivingEntity l) {
        int type = Config.i("kill");
        if (type == 0) return;
        // efekty na graczach tylko gdy włączone (manekin zawsze)
        if (l instanceof AbstractClientPlayerEntity && !Dummy.is(l) && !Config.is("killPlayers")) return;
        Vec3d p = l.getPos();
        kills++;
        Hud.notify("Zabójstwo: " + l.getName().getString());
        WildVisuals.killSound();
        victim = l.getName().getString();
        victimSkin = l instanceof AbstractClientPlayerEntity a ? a.getSkinTextures() : null;
        killedAt = System.currentTimeMillis();
        Particles.burst(3, p.add(0, 1, 0), 30, 0.45, Config.accent());
        Particles.burst(0, p.add(0, 1, 0), 20, 0.3, 0xFFE27A);
        if (type == 3) {
            for (int i = 0; i < 3; i++) {
                LightningEntity bolt = new LightningEntity(EntityType.LIGHTNING_BOLT, mc.world);
                bolt.refreshPositionAfterTeleport(p.add((i - 1) * 0.6, 0, 0));
                bolt.setCosmetic(true);
                bolt.setId(-1000 - (int) ((ticks * 3 + i) % 3000));
                mc.world.addEntity(bolt);
            }
            burst(ParticleTypes.ELECTRIC_SPARK, p.add(0, 1, 0), 60, 0.6);
            return;
        }
        HIDDEN.add(l.getId());
        ACTIVE.add(new Fx(type, p, l.getId(), ticks, victimSkin == null ? null : victimSkin.texture()));
        sound(p, switch (type) {
            case 2 -> SoundEvents.BLOCK_BELL_USE;
            case 5 -> SoundEvents.BLOCK_PORTAL_TRIGGER;
            case 6 -> SoundEvents.BLOCK_AMETHYST_BLOCK_CHIME;
            case 7 -> SoundEvents.ENTITY_FIREWORK_ROCKET_LAUNCH;
            case 10 -> SoundEvents.BLOCK_AMETHYST_BLOCK_BREAK;
            case 11 -> SoundEvents.ENTITY_ENDER_DRAGON_FLAP;
            case 12 -> SoundEvents.ENTITY_FIREWORK_ROCKET_LARGE_BLAST;
            case 13 -> SoundEvents.BLOCK_GLASS_BREAK;
            case 14 -> SoundEvents.ENTITY_BLAZE_SHOOT;
            default -> SoundEvents.BLOCK_BEACON_ACTIVATE;
        });
    }

    private static void sound(Vec3d p, SoundEvent s) {
        MinecraftClient.getInstance().world.playSound(p.x, p.y, p.z, s, SoundCategory.PLAYERS, 1f, 1f, false);
    }

    private static void burst(ParticleEffect type, Vec3d p, int n, double speed) {
        var world = MinecraftClient.getInstance().world;
        for (int i = 0; i < n; i++)
            world.addParticle(type, p.x, p.y, p.z, (Math.random() - 0.5) * speed, (Math.random() - 0.3) * speed, (Math.random() - 0.5) * speed);
    }

    // cząsteczki i dźwięki w rytmie ticków
    private static void particles(Fx f, long age) {
        var world = MinecraftClient.getInstance().world;
        Vec3d p = f.pos;
        double a = age * 0.6;
        switch (f.type) {
            case 1 -> { if (age > 28 && age < 80) burst(ParticleTypes.END_ROD, p.add(0, 0.2, 0), 3, 0.2); }
            case 2 -> {
                if (age > 45 && age % 3 == 0) burst(ParticleTypes.CAMPFIRE_COSY_SMOKE, p.add(0, 0.1, 0), 2, 0.08);
                if (age % 25 == 0) sound(p, SoundEvents.BLOCK_BELL_USE);
            }
            case 4 -> {
                for (int i = 0; i < 4; i++) {
                    double b = a + i * Math.PI / 2;
                    world.addParticle(ParticleTypes.SOUL_FIRE_FLAME, p.x + Math.cos(b), p.y + age * 0.05, p.z + Math.sin(b), 0, 0.02, 0);
                }
                world.addParticle(ParticleTypes.SOUL, p.x, p.y + 1, p.z, 0, 0.1, 0);
            }
            case 5 -> {
                if (age < 85) for (int i = 0; i < 6; i++) {
                    double b = a + i, r = 3 * Math.random() + 0.5;
                    world.addParticle(ParticleTypes.PORTAL, p.x, p.y + 1.6, p.z, Math.cos(b) * r, Math.random() - 0.5, Math.sin(b) * r);
                }
                if (age == 90) { burst(ParticleTypes.END_ROD, p.add(0, 1.6, 0), 80, 0.8); sound(p, SoundEvents.ENTITY_ENDERMAN_TELEPORT); }
            }
            case 6 -> { if (age % 4 == 0) burst(ParticleTypes.END_ROD, p.add(0, 1 + age * 0.04, 0), 3, 0.15); }
            case 7 -> {
                double y = rocketY(age / (float) length());
                if (age > 20 && age < 85) burst(ParticleTypes.FLAME, p.add(0, y - 0.2, 0), 8, 0.15);
                if (age == 85) {
                    burst(ParticleTypes.FIREWORK, p.add(0, y + 1, 0), 120, 0.9);
                    sound(p, SoundEvents.ENTITY_FIREWORK_ROCKET_LARGE_BLAST);
                }
            }
            case 9 -> {
                if (age < 30) Particles.burst(3, p.add((30 - age) * 0.25, (30 - age) * 0.6 + 0.5, 0), 8, 0.15, 0xFF8A2C);
                if (age == 30) {
                    Particles.burst(3, p.add(0, 0.6, 0), 120, 1.1, 0xFF6A1C);
                    Particles.burst(4, p.add(0, 0.6, 0), 40, 0.8, 0xFFD060);
                    sound(p, SoundEvents.ENTITY_FIREWORK_ROCKET_LARGE_BLAST);
                }
            }
            case 8 -> {
                if (age == 30) {
                    burst(ParticleTypes.CLOUD, p.add(0, 0.2, 0), 50, 0.5);
                    burst(ParticleTypes.CRIT, p.add(0, 0.5, 0), 40, 1.2);
                    sound(p, SoundEvents.BLOCK_ANVIL_LAND);
                }
            }
            case 10 -> { // kryształ
                if (age % 3 == 0) burst(ParticleTypes.END_ROD, p.add(0, 0.5 + age * 0.02, 0), 4, 0.2);
                if (age == 40) burst(ParticleTypes.FIREWORK, p.add(0, 1.2, 0), 50, 0.6);
            }
            case 11 -> { // tornado
                for (int i = 0; i < 5; i++) {
                    double b = a + i * 1.2;
                    double r = 0.4 + age * 0.015;
                    world.addParticle(ParticleTypes.CLOUD, p.x + Math.cos(b) * r, p.y + age * 0.04, p.z + Math.sin(b) * r, 0, 0.05, 0);
                }
            }
            case 12 -> { // neon explode
                if (age < 20) Particles.burst(4, p.add(0, 1, 0), 15, 0.5, 0x00E5FF);
                if (age == 25) {
                    Particles.burst(4, p.add(0, 1, 0), 80, 1.0, 0xFF00AA);
                    burst(ParticleTypes.END_ROD, p.add(0, 1, 0), 40, 0.7);
                }
            }
            case 13 -> { // ice
                if (age % 4 == 0) burst(ParticleTypes.SNOWFLAKE, p.add(0, 0.5, 0), 6, 0.15);
                if (age == 50) burst(ParticleTypes.SNOWFLAKE, p.add(0, 1, 0), 30, 0.4);
            }
            case 14 -> { // phoenix
                if (age < 60) burst(ParticleTypes.FLAME, p.add(0, age * 0.05, 0), 8, 0.2);
                if (age == 70) {
                    burst(ParticleTypes.LAVA, p.add(0, 3, 0), 40, 0.5);
                    sound(p, SoundEvents.ENTITY_BLAZE_SHOOT);
                }
            }
            default -> {}
        }
    }

    public static void render(WorldRenderContext ctx) {
        if (ACTIVE.isEmpty() || ctx.consumers() == null) return;
        MatrixStack ms = ctx.matrixStack();
        Vec3d cam = ctx.camera().getPos();
        float delta = ctx.tickCounter().getTickDelta(false);
        VertexConsumer v = ctx.consumers().getBuffer(RenderLayer.getDebugQuads());
        for (Fx f : ACTIVE) {
            float t = Math.min(1f, (ticks - f.start + delta) / (float) length());
            // płynne zanikanie pod koniec
            float fade = t > 0.85f ? 1f - (t - 0.85f) / 0.15f : 1f;
            current = f.skin;
            ms.push();
            ms.translate(f.pos.x - cam.x, f.pos.y - cam.y, f.pos.z - cam.z);
            if (fade < 1f) ms.scale(fade, fade, fade);
            if (f.type == 9) meteor(ms, v, t);
            switch (f.type) {
                case 1 -> ufo(ms, v, t);
                case 2 -> funeral(ms, v, t);
                case 5 -> hole(ms, v, t);
                case 6 -> angel(ms, v, t);
                case 7 -> rocket(ms, v, t);
                case 8 -> anvil(ms, v, t);
                case 10 -> crystal(ms, v, t);
                case 11 -> tornado(ms, v, t);
                case 12 -> neonBoom(ms, v, t);
                case 13 -> iceGrave(ms, v, t);
                case 14 -> phoenix(ms, v, t);
                default -> {}
            }
            ms.pop();
        }
        skins(ctx);
        glow(ctx, ms, cam, delta);
    }

    private static void glow(WorldRenderContext ctx, MatrixStack ms, Vec3d cam, float delta) {
        VertexConsumer v = ctx.consumers().getBuffer(RenderLayer.getLightning());
        int[] colors = {0, 0x66FFCC, 0xFFD27A, 0, 0x5CCBFF, 0xB36BFF, 0xFFF0B0, 0xFF7A3C, 0xFF3040, 0xFF6A1C};
        for (Fx f : ACTIVE) {
            float t = Math.min(1f, (ticks - f.start + delta) / (float) length());
            int[] c2 = {0, 0x66FFCC, 0xFFD27A, 0, 0x5CCBFF, 0xB36BFF, 0xFFF0B0, 0xFF7A3C, 0xFF3040, 0xFF6A1C,
                    0xA0E0FF, 0x88AAFF, 0x00E5FF, 0xA0D8FF, 0xFFAA40};
            int rgb = f.type < c2.length ? c2[f.type] : colors[Math.min(f.type, colors.length - 1)];
            ms.push();
            ms.translate(f.pos.x - cam.x, f.pos.y - cam.y + 0.05, f.pos.z - cam.z);
            for (int i = 0; i < 3; i++) { // fale uderzeniowe
                float w = t * 3 - i * 0.25f;
                if (w > 0 && w < 1) Draw.ring(ms, v, 0, w * 5, 0.8f, (int) (200 * (1 - w)) << 24 | rgb);
            }
            float fade = Math.min(1f, Math.min(t * 6, (1 - t) * 4));
            Draw.ring(ms, v, 0.02f, 1.4f + (float) Math.sin(t * 30) * 0.1f, 0.35f, (int) (180 * fade) << 24 | rgb);
            Draw.beam(ms, v, 0.9f, 7, (int) (70 * fade) << 24 | rgb);
            ms.pop();
        }
    }

    private static void meteor(MatrixStack ms, VertexConsumer v, float t) {
        float fall = Math.min(1f, t / 0.27f);
        if (fall < 1) {
            figure(ms, v, 0, 0xCCFF9060);
            ms.push();
            ms.translate((1 - fall) * 7.5f, (1 - fall) * 18f + 1, 0);
            ms.multiply(RotationAxis.POSITIVE_Z.rotationDegrees(t * 2000));
            ms.multiply(RotationAxis.POSITIVE_X.rotationDegrees(t * 1300));
            Draw.box(ms, v, 0, 0, 0, 1.3f, 1.3f, 1.3f, 0xFF5A2A18);
            Draw.box(ms, v, 0, 0, 0, 1.6f, 0.6f, 0.6f, 0xFFFF7A1C);
            Draw.box(ms, v, 0, 0, 0, 0.6f, 1.6f, 0.6f, 0xFFFFB030);
            ms.pop();
        } else {
            disc(ms, v, 0.03f, 2.4f, 0.04f, 0xDD1A0C08);
            disc(ms, v, 0.07f, 1.2f, 0.05f, 0xEEFF5A10);
        }
    }

    private static void figure(MatrixStack ms, VertexConsumer v, float y, int color) {
        if (current != null) { // skin rysujemy w osobnym przebiegu
            ms.push();
            ms.translate(0, y, 0);
            BODIES.add(new Body(new Matrix4f(ms.peek().getPositionMatrix()), current));
            ms.pop();
            return;
        }
        solidFigure(ms, v, y, color);
    }

    private static void skins(WorldRenderContext ctx) {
        for (Body b : BODIES) {
            VertexConsumer v = ctx.consumers().getBuffer(RenderLayer.getEntityTranslucentEmissive(b.skin));
            Matrix4f m = b.matrix;
            // środek x, środek y, szer, wys, głęb, u, v, u warstwy, v warstwy (piksele skina)
            int[][] parts = {{-2, 6, 4, 12, 4, 0, 16, 0, 32}, {2, 6, 4, 12, 4, 16, 48, 0, 48}, {0, 18, 8, 12, 4, 16, 16, 16, 32},
                    {-6, 18, 4, 12, 4, 40, 16, 40, 32}, {6, 18, 4, 12, 4, 32, 48, 48, 48}, {0, 28, 8, 8, 8, 0, 0, 32, 0}};
            for (int[] p : parts) {
                cube(v, m, p, p[5], p[6], 0);
                cube(v, m, p, p[7], p[8], 0.25f);
            }
        }
        BODIES.clear();
    }

    private static void cube(VertexConsumer v, Matrix4f m, int[] p, int u, int t, float grow) {
        float k = 1 / 16f, w = p[2], h = p[3], d = p[4];
        float a = (p[0] - w / 2 - grow) * k, b = (p[0] + w / 2 + grow) * k, lo = (p[1] - h / 2 - grow) * k, hi = (p[1] + h / 2 + grow) * k;
        float f = (-d / 2 - grow) * k, g = (d / 2 + grow) * k;
        side(v, m, u + d, t + d, w, h, a, hi, g, b, hi, g, b, lo, g, a, lo, g);            // przód (+z)
        side(v, m, u + 2 * d + w, t + d, w, h, b, hi, f, a, hi, f, a, lo, f, b, lo, f);    // tył
        side(v, m, u, t + d, d, h, a, hi, f, a, hi, g, a, lo, g, a, lo, f);
        side(v, m, u + d + w, t + d, d, h, b, hi, g, b, hi, f, b, lo, f, b, lo, g);
        side(v, m, u + d, t, w, d, a, hi, f, b, hi, f, b, hi, g, a, hi, g);                // góra
        side(v, m, u + d + w, t, w, d, a, lo, g, b, lo, g, b, lo, f, a, lo, f);
    }

    private static void side(VertexConsumer v, Matrix4f m, float u, float t, float w, float h, float... p) {
        float[] us = {u, u + w, u + w, u}, vs = {t, t, t + h, t + h};
        for (int i = 0; i < 4; i++)
            v.vertex(m, p[i * 3], p[i * 3 + 1], p[i * 3 + 2]).color(0xFFFFFFFF).texture(us[i] / 64f, vs[i] / 64f)
                    .overlay(OverlayTexture.DEFAULT_UV).light(LightmapTextureManager.MAX_LIGHT_COORDINATE).normal(0, 1, 0);
    }

    private static void solidFigure(MatrixStack ms, VertexConsumer v, float y, int color) {
        Draw.box(ms, v, -0.13f, y + 0.37f, 0, 0.22f, 0.74f, 0.22f, color);
        Draw.box(ms, v, 0.13f, y + 0.37f, 0, 0.22f, 0.74f, 0.22f, color);
        Draw.box(ms, v, 0, y + 1.11f, 0, 0.5f, 0.74f, 0.25f, color);
        Draw.box(ms, v, 0, y + 1.73f, 0, 0.48f, 0.48f, 0.48f, color);
    }

    private static void disc(MatrixStack ms, VertexConsumer v, float y, float size, float h, int color) {
        ms.push();
        for (int i = 0; i < 6; i++) {
            ms.multiply(RotationAxis.POSITIVE_Y.rotationDegrees(15));
            Draw.box(ms, v, 0, y + i * 0.001f, 0, size, h, size, color);
        }
        ms.pop();
    }

    private static void ufo(MatrixStack ms, VertexConsumer v, float t) {
        float in = Math.min(1f, t / 0.25f), out = Math.max(0f, (t - 0.75f) / 0.25f);
        float lift = Math.clamp((t - 0.25f) / 0.5f, 0f, 1f);
        float y = 5f + (1 - in) * (1 - in) * 20f + out * out * out * 45f;
        if (t < 0.75f) {
            ms.push();
            ms.translate(0, lift * (y - 1.5f), 0);
            ms.multiply(RotationAxis.POSITIVE_Y.rotationDegrees(lift * 900));
            float k = 1 - lift * 0.7f;
            ms.scale(k, k, k);
            figure(ms, v, 0, 0xDD7CFFB0);
            ms.pop();
        }
        if (t > 0.22f && t < 0.76f) {
            for (int i = 0; i < 10; i++)
                disc(ms, v, y - 0.4f - (i + 0.5f) * (y - 0.4f) / 10f, 0.9f + i * 0.13f, 0.04f, 0x5566FFCC);
            disc(ms, v, 0.03f, 2.6f, 0.04f, 0x8066FFCC);
        }
        ms.push();
        ms.translate(0, y, 0);
        ms.multiply(RotationAxis.POSITIVE_Y.rotationDegrees(t * 900));
        disc(ms, v, -0.3f, 1.7f, 0.25f, 0xFF3A4054);
        disc(ms, v, 0, 3.6f, 0.22f, 0xFFAAB3C8);
        disc(ms, v, 0.2f, 2.4f, 0.2f, 0xFF6E778F);
        disc(ms, v, 0.55f, 1.3f, 0.5f, 0x9955DDFF);
        disc(ms, v, 0.9f, 0.8f, 0.2f, 0x9999EEFF);
        for (int i = 0; i < 12; i++) {
            Draw.box(ms, v, 1.9f, 0, 0, 0.2f, 0.2f, 0.2f, (i + (int) (t * 60)) % 2 == 0 ? 0xFFFFEE55 : 0xFFFF4488);
            ms.multiply(RotationAxis.POSITIVE_Y.rotationDegrees(30));
        }
        ms.pop();
    }

    // gracz wlatuje do trumny, wieko się zamyka, trumna zapada się pod ziemię
    private static void funeral(MatrixStack ms, VertexConsumer v, float t) {
        float sink = Math.max(0f, (t - 0.5f) / 0.5f);
        float sinkY = sink * sink * 2.8f;
        // dół grobu
        if (t > 0.4f) {
            float hole = Math.min(1f, (t - 0.4f) * 3);
            disc(ms, v, 0.02f - sinkY * 0.3f, 1.6f + hole * 0.5f, 0.04f, 0xE0080808);
            disc(ms, v, -0.05f - sinkY * 0.3f, 1.2f, 0.06f, 0xCC050505);
        }
        ms.push();
        ms.translate(0, 1.2f - sinkY, 0);
        // ciało gracza wlatuje / leży w trumnie
        if (t < 0.35f) {
            float drop = Math.min(1f, t / 0.25f);
            ms.push();
            ms.translate(0, (1 - drop) * 2.5f + 0.2f, 0);
            ms.multiply(RotationAxis.POSITIVE_X.rotationDegrees(90 * drop));
            ms.scale(0.8f, 0.8f, 0.8f);
            figure(ms, v, 0, 0xFFC68E6E);
            ms.pop();
        } else if (t < 0.7f) {
            ms.push();
            ms.translate(0, 0.15f, 0);
            ms.multiply(RotationAxis.POSITIVE_X.rotationDegrees(90));
            ms.scale(0.75f, 0.75f, 0.75f);
            figure(ms, v, 0, 0xFFC68E6E);
            ms.pop();
        }
        // trumna
        float lidOpen = t < 0.3f ? 1f : Math.max(0f, 1f - (t - 0.3f) / 0.2f);
        if (t < 0.95f) {
            // korpus
            Draw.box(ms, v, 0, 0, 0, 0.85f, 0.48f, 2.15f, 0xFF4A2C14);
            Draw.box(ms, v, 0, 0.02f, 0, 0.72f, 0.38f, 1.95f, 0xFF3A2010);
            // wieko (uchyli się i zamyka)
            ms.push();
            ms.translate(-0.42f, 0.24f, 0);
            ms.multiply(RotationAxis.POSITIVE_Z.rotationDegrees(-lidOpen * 70));
            Draw.box(ms, v, 0.42f, 0.06f, 0, 0.9f, 0.12f, 2.2f, 0xFF6B3E1A);
            Draw.box(ms, v, 0.42f, 0.14f, 0, 0.15f, 0.06f, 1.0f, 0xFFE8C45A);
            Draw.box(ms, v, 0.42f, 0.14f, -0.3f, 0.5f, 0.05f, 0.1f, 0xFFE8C45A);
            ms.pop();
            // uchwyty
            Draw.box(ms, v, 0.5f, 0.1f, 0.9f, 0.08f, 0.08f, 0.12f, 0xFFC0A050);
            Draw.box(ms, v, -0.5f, 0.1f, 0.9f, 0.08f, 0.08f, 0.12f, 0xFFC0A050);
            Draw.box(ms, v, 0.5f, 0.1f, -0.9f, 0.08f, 0.08f, 0.12f, 0xFFC0A050);
            Draw.box(ms, v, -0.5f, 0.1f, -0.9f, 0.08f, 0.08f, 0.12f, 0xFFC0A050);
        }
        ms.pop();
        // nagrobek pojawia się po zniknięciu
        if (t > 0.7f) {
            float up = Math.min(1f, (t - 0.7f) / 0.25f);
            float fy = up * 0.9f;
            Draw.box(ms, v, 0, fy * 0.55f, -1.4f, 0.7f, fy * 1.1f, 0.16f, 0xFF6A6E78);
            Draw.box(ms, v, 0, fy * 0.85f, -1.35f, 0.5f, 0.12f, 0.04f, 0xFF2A2C32);
            Draw.box(ms, v, 0, fy * 0.7f, -1.35f, 0.08f, 0.4f, 0.04f, 0xFF2A2C32);
        }
    }

    private static void hole(MatrixStack ms, VertexConsumer v, float t) {
        float size = Math.min(1f, t * 4) * Math.clamp((0.85f - t) * 8, 0f, 1f);
        float pull = Math.clamp((t - 0.25f) / 0.55f, 0f, 1f);
        if (pull < 1) {
            ms.push();
            ms.translate(0, pull * 1.6f, 0);
            ms.multiply(RotationAxis.POSITIVE_Z.rotationDegrees(pull * pull * 1400));
            ms.scale(1 - pull, 1 + pull * 1.5f, 1 - pull);
            figure(ms, v, -pull, 0xDDB58CFF);
            ms.pop();
        }
        ms.push();
        ms.translate(0, 1.6f, 0);
        ms.scale(size, size, size);
        ms.multiply(RotationAxis.POSITIVE_Z.rotationDegrees(18));
        ms.multiply(RotationAxis.POSITIVE_Y.rotationDegrees(t * 1500));
        disc(ms, v, 0, 2.6f, 0.04f, 0x88FF8A30);
        disc(ms, v, 0.03f, 1.8f, 0.05f, 0xBB9B4DFF);
        for (int i = 0; i < 3; i++) {
            ms.multiply(RotationAxis.POSITIVE_X.rotationDegrees(60));
            disc(ms, v, 0, 0.75f, 0.75f, 0xEE050008);
        }
        ms.pop();
    }

    private static void angel(MatrixStack ms, VertexConsumer v, float t) {
        float y = t * t * 12;
        float flap = (float) Math.sin(t * 45) * 30;
        figure(ms, v, y, 0xBBFFFFFF);
        disc(ms, v, y + 2.25f, 0.6f, 0.07f, 0xFFFFD84D);
        for (int side = -1; side <= 1; side += 2) {
            ms.push();
            ms.translate(0, y + 1.3f, 0.2f);
            ms.multiply(RotationAxis.POSITIVE_Y.rotationDegrees(side * flap));
            for (int i = 0; i < 6; i++)
                Draw.box(ms, v, side * (0.35f + i * 0.24f), 0.1f * i - i * i * 0.012f, 0, 0.22f, 0.9f - i * 0.11f, 0.06f, 0xEEF4F8FF);
            ms.pop();
        }
    }

    private static float rocketY(float t) {
        float k = Math.max(0f, t - 0.2f);
        return k * k * 45f;
    }

    private static void rocket(MatrixStack ms, VertexConsumer v, float t) {
        if (t > 0.77f) return;
        ms.push();
        ms.translate(t < 0.2f ? Math.sin(t * 600) * 0.04 : 0, rocketY(t), 0);
        figure(ms, v, 0, 0xCCFFB070);
        Draw.box(ms, v, 0, 1.1f, 0.45f, 0.45f, 1.6f, 0.45f, 0xFFD83A3A);
        Draw.box(ms, v, 0, 2.05f, 0.45f, 0.3f, 0.3f, 0.3f, 0xFFEEEEEE);
        Draw.box(ms, v, 0, 2.3f, 0.45f, 0.14f, 0.22f, 0.14f, 0xFFEEEEEE);
        Draw.box(ms, v, 0, 0.45f, 0.45f, 0.9f, 0.4f, 0.1f, 0xFF333844);
        ms.pop();
    }

    private static void anvil(MatrixStack ms, VertexConsumer v, float t) {
        float fall = Math.min(1f, t / 0.27f);
        float y = (1 - fall * fall) * 10f + (t < 0.27f ? 1.95f : 0);
        if (t < 0.27f) figure(ms, v, 0, 0xCCFF7070);
        else {
            disc(ms, v, 0.03f, 1.8f, 0.04f, 0xAA8B0F1A);
            disc(ms, v, 0.07f, 1.1f, 0.05f, 0xCCB01522);
        }
        Draw.box(ms, v, 0, y + 0.15f, 0, 1.1f, 0.3f, 0.8f, 0xFF3A3A40);
        Draw.box(ms, v, 0, y + 0.5f, 0, 0.55f, 0.4f, 0.4f, 0xFF45454C);
        Draw.box(ms, v, 0, y + 0.95f, 0, 1.6f, 0.5f, 0.75f, 0xFF52525A);
    }
    private static void crystal(MatrixStack ms, VertexConsumer v, float t) {
        float rise = Math.min(1f, t * 2);
        float spin = t * 720;
        if (t < 0.8f) {
            ms.push();
            ms.translate(0, rise * 1.5f, 0);
            ms.multiply(RotationAxis.POSITIVE_Y.rotationDegrees(spin));
            ms.scale(1f - t * 0.3f, 1f + t * 0.5f, 1f - t * 0.3f);
            figure(ms, v, 0, 0xAAE0F8FF);
            ms.pop();
        }
        for (int i = 0; i < 6; i++) {
            ms.push();
            ms.multiply(RotationAxis.POSITIVE_Y.rotationDegrees(i * 60 + spin * 0.3f));
            float y = 0.3f + rise * 2f + (float) Math.sin(t * 20 + i) * 0.2f;
            Draw.box(ms, v, 0.9f, y, 0, 0.2f, 0.5f, 0.2f, 0xCC88EEFF);
            Draw.box(ms, v, 0.9f, y + 0.35f, 0, 0.12f, 0.12f, 0.12f, 0xFFFFFFFF);
            ms.pop();
        }
        disc(ms, v, 0.02f, 1.5f + t, 0.04f, 0x6688DDFF);
    }

    private static void tornado(MatrixStack ms, VertexConsumer v, float t) {
        float h = t * 8f;
        if (t < 0.7f) {
            ms.push();
            ms.translate(0, Math.min(h, 3f), 0);
            ms.multiply(RotationAxis.POSITIVE_Y.rotationDegrees(t * 2000));
            float s = 1f - t * 0.6f;
            ms.scale(s, s, s);
            figure(ms, v, 0, 0xAAB0C0D0);
            ms.pop();
        }
        for (int i = 0; i < 12; i++) {
            float a = i / 12f * 6.28f + t * 15;
            float r = 0.3f + i * 0.08f;
            float y = i * 0.35f * Math.min(1f, t * 3);
            Draw.box(ms, v, (float) Math.cos(a) * r, y, (float) Math.sin(a) * r, 0.15f, 0.25f, 0.15f, 0x88A0B0C8);
        }
    }

    private static void neonBoom(MatrixStack ms, VertexConsumer v, float t) {
        float flash = t < 0.2f ? t / 0.2f : Math.max(0f, 1f - (t - 0.2f) / 0.3f);
        if (flash > 0) {
            disc(ms, v, 1f, 2f + flash * 4f, 0.08f, (int) (200 * flash) << 24 | 0x00E5FF);
            disc(ms, v, 1.1f, 1f + flash * 2f, 0.1f, (int) (180 * flash) << 24 | 0xFF00AA);
        }
        if (t < 0.35f) figure(ms, v, 0, 0xCC00E5FF);
        for (int i = 0; i < 8; i++) {
            float a = i * 45 + t * 200;
            float r = t * 4f;
            Draw.box(ms, v, (float) Math.cos(Math.toRadians(a)) * r, 1f, (float) Math.sin(Math.toRadians(a)) * r,
                    0.2f, 0.2f, 0.2f, 0xFF00E5FF);
        }
    }

    private static void iceGrave(MatrixStack ms, VertexConsumer v, float t) {
        float rise = Math.min(1f, t * 2.5f);
        if (t < 0.5f) figure(ms, v, 0, 0xAAD0F0FF);
        // lód rośnie wokół
        for (int i = 0; i < 5; i++) {
            float h = rise * (0.4f + i * 0.35f);
            float w = 0.9f - i * 0.1f;
            Draw.box(ms, v, 0, h / 2, 0, w, h, w, 0x99B8E8FF);
        }
        if (t > 0.4f) {
            float crack = Math.min(1f, (t - 0.4f) * 2);
            disc(ms, v, 0.02f, 1.8f * crack, 0.05f, 0xAAE0F4FF);
        }
        if (t > 0.7f) {
            float shatter = (t - 0.7f) / 0.3f;
            for (int i = 0; i < 6; i++) {
                float a = i * 60;
                float r = shatter * 2f;
                Draw.box(ms, v, (float) Math.cos(Math.toRadians(a)) * r, 0.5f + shatter, (float) Math.sin(Math.toRadians(a)) * r,
                        0.15f, 0.3f, 0.15f, 0xCCE8F8FF);
            }
        }
    }

    private static void phoenix(MatrixStack ms, VertexConsumer v, float t) {
        float y = t * t * 10f;
        float flap = (float) Math.sin(t * 40) * 40;
        if (t < 0.85f) {
            figure(ms, v, y, 0xCCFFAA60);
            // skrzydła ognia
            for (int side = -1; side <= 1; side += 2) {
                ms.push();
                ms.translate(0, y + 1.2f, 0);
                ms.multiply(RotationAxis.POSITIVE_Y.rotationDegrees(side * flap));
                for (int i = 0; i < 5; i++)
                    Draw.box(ms, v, side * (0.3f + i * 0.28f), 0.05f * i, 0, 0.25f, 0.7f - i * 0.1f, 0.08f,
                            i % 2 == 0 ? 0xEEFF6020 : 0xEEFFAA30);
                ms.pop();
            }
            disc(ms, v, y + 2.1f, 0.5f, 0.06f, 0xFFFFD040);
        }
        if (t > 0.6f) {
            float ash = (t - 0.6f) / 0.4f;
            disc(ms, v, 0.02f, 1.5f + ash, 0.04f, (int) (150 * (1 - ash)) << 24 | 0xFF8030);
        }
    }

}
