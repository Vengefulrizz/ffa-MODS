package dev.clownffa.client;

import net.minecraft.client.MinecraftClient;
import net.minecraft.client.network.AbstractClientPlayerEntity;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.particle.DustColorTransitionParticleEffect;
import net.minecraft.particle.DustParticleEffect;
import net.minecraft.particle.ParticleEffect;
import net.minecraft.particle.ParticleTypes;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.Iterator;
import java.util.List;
import java.util.Map;
import java.util.Random;
import java.util.UUID;

/**
 * Client-only class visuals (only players with the mod see them):
 * - an aura around every player with a class, themed per class, plus a converging spiral while charging,
 * - big layered effects when anyone nearby casts their ability.
 * Invisible players get no aura so this never gives away an Assassin.
 */
public final class ClassVisuals {

    private static final double AURA_RANGE = 48.0;
    private static final Random RNG = new Random();

    private static final Map<UUID, Payloads.Players.Entry> classes = new HashMap<>();
    private static final List<Effect> effects = new ArrayList<>();
    private static int clock = 0;

    private ClassVisuals() {
    }

    public static void updatePlayers(Payloads.Players payload) {
        classes.clear();
        for (Payloads.Players.Entry e : payload.entries()) {
            classes.put(e.id(), e);
        }
    }

    public static void onCast(Payloads.Cast cast) {
        effects.add(new Effect(cast));
    }

    public static void clear() {
        classes.clear();
        effects.clear();
    }

    public static void tick(MinecraftClient mc) {
        if (mc.world == null || mc.player == null) {
            if (!effects.isEmpty() || !classes.isEmpty()) {
                clear();
            }
            return;
        }
        if (mc.isPaused()) {
            return;
        }
        clock++;
        for (AbstractClientPlayerEntity p : mc.world.getPlayers()) {
            Payloads.Players.Entry e = classes.get(p.getUuid());
            if (e == null || p.isInvisible() || p.isSpectator() || p.squaredDistanceTo(mc.player) > AURA_RANGE * AURA_RANGE) {
                continue;
            }
            boolean self = p == mc.player && mc.options.getPerspective().isFirstPerson();
            aura(mc, p, e, self);
        }
        Iterator<Effect> it = effects.iterator();
        while (it.hasNext()) {
            if (!it.next().tick(mc)) {
                it.remove();
            }
        }
    }

    // =================================================================== helpers

    private static void spawn(MinecraftClient mc, ParticleEffect type, double x, double y, double z,
                              double vx, double vy, double vz) {
        mc.particleManager.addParticle(type, x, y, z, vx, vy, vz);
    }

    private static DustParticleEffect dust(int rgb, float size) {
        return new DustParticleEffect(rgb & 0xFFFFFF, size);
    }

    private static DustColorTransitionParticleEffect fade(int from, int to, float size) {
        return new DustColorTransitionParticleEffect(from & 0xFFFFFF, to & 0xFFFFFF, size);
    }

    private static double rnd(double spread) {
        return (RNG.nextDouble() - 0.5) * 2.0 * spread;
    }

    private static boolean chance(double c) {
        return RNG.nextDouble() < c;
    }

    // =================================================================== auras

    private static void aura(MinecraftClient mc, PlayerEntity p, Payloads.Players.Entry e, boolean firstPerson) {
        double x = p.getX();
        double y = p.getY();
        double z = p.getZ();
        double h = p.getHeight();
        int primary = e.primary();
        int accent = e.accent();
        double a = (clock + (p.getId() * 37)) * 0.12;

        // shared: two class-coloured motes circling the feet
        for (int i = 0; i < 2; i++) {
            double ang = a + i * Math.PI;
            spawn(mc, fade(accent, primary, 0.7f), x + Math.cos(ang) * 0.75, y + 0.1, z + Math.sin(ang) * 0.75, 0, 0, 0);
        }

        // ultimate charging: spiral that tightens and climbs as the charge fills
        if (e.charge() >= 0f) {
            float c = e.charge();
            double r = 1.6 * (1.0 - c) + 0.35;
            for (int i = 0; i < 3; i++) {
                double ang = a * 3 + i * (Math.PI * 2 / 3);
                double cy = y + ((clock * 0.08 + i * 0.33) % 1.0) * h;
                spawn(mc, dust(accent, 0.9f + c), x + Math.cos(ang) * r, cy, z + Math.sin(ang) * r, 0, 0, 0);
            }
            if (chance(0.2 + c * 0.6)) {
                spawn(mc, ParticleTypes.END_ROD, x + rnd(r), y + RNG.nextDouble() * h, z + rnd(r), 0, 0.02, 0);
            }
        }

        if (firstPerson) {
            return; // keep your own view clean: only the foot ring
        }

        double ox = x + rnd(0.4);
        double oz = z + rnd(0.4);
        double oy = y + RNG.nextDouble() * h;
        boolean moving = p.getVelocity().horizontalLengthSquared() > 0.003;

        switch (e.classId()) {
            case "scout" -> {
                if (moving && chance(0.6)) {
                    spawn(mc, dust(0x7FDBFF, 0.8f), x + rnd(0.3), y + 0.15, z + rnd(0.3), 0, 0, 0);
                }
                if (p.isSprinting() && chance(0.25)) {
                    spawn(mc, ParticleTypes.CLOUD, x + rnd(0.3), y + 0.1, z + rnd(0.3), 0, 0.01, 0);
                }
            }
            case "guardian" -> {
                // slow golden rune ring around the waist
                double ang = a * 0.6;
                for (int i = 0; i < 3; i++) {
                    double ra = ang + i * (Math.PI * 2 / 3);
                    spawn(mc, dust(0xFFE27A, 0.75f), x + Math.cos(ra) * 0.9, y + h * 0.5, z + Math.sin(ra) * 0.9, 0, 0, 0);
                }
                if (chance(0.06)) {
                    spawn(mc, ParticleTypes.END_ROD, ox, y + 0.2, oz, 0, 0.03, 0);
                }
            }
            case "ranger" -> {
                if (chance(0.3)) {
                    spawn(mc, fade(0x9BE564, 0x2F6B3A, 0.8f), ox, y + h + 0.2, oz, 0, -0.02, 0);
                }
                if (chance(0.04)) {
                    spawn(mc, ParticleTypes.HAPPY_VILLAGER, ox, oy, oz, 0, 0, 0);
                }
            }
            case "berserker" -> {
                if (chance(0.35)) {
                    spawn(mc, fade(0xFF4A3D, 0x7A1F1A, 0.9f), ox, oy, oz, 0, 0.01, 0);
                }
                if (chance(0.15)) {
                    spawn(mc, ParticleTypes.CRIMSON_SPORE, ox, oy, oz, 0, 0, 0);
                }
                if (p.getHealth() < p.getMaxHealth() * 0.4f && chance(0.3)) {
                    spawn(mc, ParticleTypes.SMOKE, x + rnd(0.3), y + h, z + rnd(0.3), 0, 0.04, 0);
                }
            }
            case "cryomancer" -> {
                if (chance(0.35)) {
                    spawn(mc, ParticleTypes.SNOWFLAKE, ox, y + h + 0.3, oz, rnd(0.01), -0.03, rnd(0.01));
                }
                if (chance(0.3)) {
                    spawn(mc, fade(0xE6FBFF, 0x5FA8D3, 0.6f), ox, oy, oz, 0, 0, 0);
                }
            }
            case "pyromancer" -> {
                if (chance(0.3)) {
                    spawn(mc, ParticleTypes.SMALL_FLAME, ox, y + RNG.nextDouble() * 0.6, oz, 0, 0.02, 0);
                }
                if (chance(0.12)) {
                    spawn(mc, ParticleTypes.SMOKE, ox, y + h, oz, 0, 0.03, 0);
                }
                if (chance(0.02)) {
                    spawn(mc, ParticleTypes.LAVA, ox, y + 0.3, oz, 0, 0, 0);
                }
            }
            case "assassin" -> {
                if (chance(0.4)) {
                    spawn(mc, fade(0x1B1B20, 0x000000, 1.1f), x + rnd(0.35), y + 0.1 + RNG.nextDouble() * 0.5, z + rnd(0.35), 0, 0, 0);
                }
                if (chance(0.12)) {
                    spawn(mc, dust(0xE01E37, 0.5f), ox, oy, oz, 0, 0, 0);
                }
                if (moving && chance(0.15)) {
                    spawn(mc, ParticleTypes.LARGE_SMOKE, x, y + 0.2, z, 0, 0.005, 0);
                }
            }
            case "stormcaller" -> {
                if (chance(0.3)) {
                    spawn(mc, ParticleTypes.ELECTRIC_SPARK, ox, oy, oz, rnd(0.05), rnd(0.05), rnd(0.05));
                }
                if (chance(0.2)) {
                    spawn(mc, fade(0xFFE95C, 0x3B4270, 0.7f), ox, oy, oz, 0, 0, 0);
                }
                if (chance(0.01)) {
                    // tiny arc over the head
                    for (int i = 0; i < 6; i++) {
                        spawn(mc, ParticleTypes.ELECTRIC_SPARK, x + rnd(0.5), y + h + 0.2 + i * 0.08, z + rnd(0.5), 0, 0, 0);
                    }
                }
            }
            case "necromancer" -> {
                if (chance(0.15)) {
                    spawn(mc, ParticleTypes.SOUL, ox, y + 0.1, oz, 0, 0.03, 0);
                }
                if (chance(0.25)) {
                    spawn(mc, fade(0x5CFFA8, 0x2A1F45, 0.8f), ox, oy, oz, 0, 0, 0);
                }
                if (chance(0.03)) {
                    spawn(mc, ParticleTypes.SCULK_SOUL, ox, y + 0.2, oz, 0, 0.04, 0);
                }
            }
            case "voidwalker" -> {
                // purple orbit + particles pulled into the body
                double ra = a * 1.4;
                spawn(mc, dust(0xC84BFF, 0.8f), x + Math.cos(ra) * 1.0, y + h * 0.6 + Math.sin(ra * 0.5) * 0.4,
                        z + Math.sin(ra) * 1.0, 0, 0, 0);
                if (chance(0.5)) {
                    spawn(mc, ParticleTypes.REVERSE_PORTAL, ox, oy, oz, 0, 0, 0);
                }
                if (chance(0.25)) {
                    spawn(mc, ParticleTypes.PORTAL, x, y + h * 0.5, z, rnd(1.0), rnd(0.6), rnd(1.0));
                }
            }
            default -> {
                if (chance(0.3)) {
                    spawn(mc, fade(accent, primary, 0.8f), ox, oy, oz, 0, 0, 0);
                }
            }
        }
    }

    // =================================================================== cast effects

    private static final class Effect {
        final Payloads.Cast cast;
        final int life;
        final double radius;
        int age = 0;

        Effect(Payloads.Cast cast) {
            this.cast = cast;
            switch (cast.classId()) {
                case "scout" -> { life = 14; radius = 3.5; }
                case "guardian" -> { life = 16; radius = 6.0; }
                case "ranger" -> { life = 20; radius = 3.0; }
                case "berserker" -> { life = 20; radius = 4.5; }
                case "cryomancer" -> { life = 16; radius = 8.0; }
                case "pyromancer" -> { life = 14; radius = 7.0; }
                case "assassin" -> { life = 12; radius = 2.5; }
                case "stormcaller" -> { life = 80; radius = 14.0; }
                case "necromancer" -> { life = 24; radius = 9.0; }
                case "voidwalker" -> { life = 84; radius = 12.0; }
                default -> { life = 14; radius = 5.0; }
            }
        }

        /** Follow the caster if we can see them (Voidwalker vortex moves with them), else stay where it began. */
        private double[] center(MinecraftClient mc) {
            PlayerEntity p = mc.world.getPlayerByUuid(cast.id());
            if (p != null) {
                return new double[]{p.getX(), p.getY(), p.getZ(), p.getHeight()};
            }
            return new double[]{cast.x(), cast.y(), cast.z(), 1.8};
        }

        /** Ring of particles at the given radius. */
        private void ring(MinecraftClient mc, double cx, double cy, double cz, double r, int points, ParticleEffect type,
                          double vy) {
            double offset = RNG.nextDouble() * Math.PI * 2;
            for (int i = 0; i < points; i++) {
                double ang = offset + i * (Math.PI * 2 / points);
                spawn(mc, type, cx + Math.cos(ang) * r, cy, cz + Math.sin(ang) * r, 0, vy, 0);
            }
        }

        boolean tick(MinecraftClient mc) {
            if (age >= life) {
                return false;
            }
            double[] c = center(mc);
            double x = c[0];
            double y = c[1];
            double z = c[2];
            double h = c[3];
            double t = age / (double) life;
            double ease = 1.0 - Math.pow(1.0 - Math.min(1.0, t * 1.3), 3); // fast out, slow settle
            int primary = cast.primary();
            int accent = cast.accent();
            int points = (int) Math.max(12, radius * 6);

            switch (cast.classId()) {
                case "scout" -> {
                    if (age == 0) {
                        for (int i = 0; i < 25; i++) {
                            spawn(mc, ParticleTypes.CLOUD, x, y + 0.3, z, rnd(0.25), RNG.nextDouble() * 0.1, rnd(0.25));
                        }
                    }
                    ring(mc, x, y + 0.15, z, radius * ease, points, dust(0x7FDBFF, 1.2f), 0);
                    for (int i = 0; i < 4; i++) {
                        spawn(mc, ParticleTypes.END_ROD, x + rnd(0.6), y + RNG.nextDouble() * h, z + rnd(0.6), 0, 0.02, 0);
                    }
                }
                case "guardian" -> {
                    // golden shockwave + a dome shell that fades
                    ring(mc, x, y + 0.2, z, radius * ease, points, dust(0xFFE27A, 1.6f), 0);
                    if (age < 10) {
                        double r = 2.2;
                        for (int i = 0; i < 18; i++) {
                            double th = RNG.nextDouble() * Math.PI * 2;
                            double ph = RNG.nextDouble() * Math.PI / 2;
                            spawn(mc, dust(0xFFF2A8, 1.0f), x + Math.cos(th) * Math.cos(ph) * r,
                                    y + Math.sin(ph) * r, z + Math.sin(th) * Math.cos(ph) * r, 0, 0, 0);
                        }
                    }
                    if (age == 0) {
                        for (int i = 0; i < 20; i++) {
                            spawn(mc, ParticleTypes.END_ROD, x, y + 0.5, z, rnd(0.3), 0.2 + RNG.nextDouble() * 0.3, rnd(0.3));
                        }
                    }
                }
                case "ranger" -> {
                    // green double helix rising
                    for (int i = 0; i < 2; i++) {
                        double ang = age * 0.6 + i * Math.PI;
                        double hy = y + t * (h + 1.5);
                        spawn(mc, dust(0x9BE564, 1.2f), x + Math.cos(ang) * 0.9, hy, z + Math.sin(ang) * 0.9, 0, 0, 0);
                    }
                    if (age % 4 == 0) {
                        ring(mc, x, y + 0.1, z, radius * ease, points, ParticleTypes.CRIT, 0.05);
                    }
                }
                case "berserker" -> {
                    if (age == 0) {
                        for (int i = 0; i < 12; i++) {
                            spawn(mc, ParticleTypes.ANGRY_VILLAGER, x + rnd(0.8), y + RNG.nextDouble() * h, z + rnd(0.8), 0, 0, 0);
                        }
                    }
                    ring(mc, x, y + 0.15, z, radius * ease, points, fade(0xFF4A3D, 0x7A1F1A, 1.6f), 0);
                    for (int i = 0; i < 4; i++) {
                        spawn(mc, ParticleTypes.CRIMSON_SPORE, x + rnd(0.6), y + RNG.nextDouble() * h, z + rnd(0.6), 0, 0.05, 0);
                    }
                }
                case "cryomancer" -> {
                    double r = radius * ease;
                    ring(mc, x, y + 0.2, z, r, points, fade(0xE6FBFF, 0x5FA8D3, 1.5f), 0);
                    ring(mc, x, y + 0.3, z, r, points / 2, ParticleTypes.SNOWFLAKE, 0.05);
                    // ice spikes shooting up from the wave front
                    for (int s = 0; s < 3; s++) {
                        double ang = RNG.nextDouble() * Math.PI * 2;
                        double sx = x + Math.cos(ang) * r;
                        double sz = z + Math.sin(ang) * r;
                        for (int i = 0; i < 6; i++) {
                            spawn(mc, dust(0xE6FBFF, 1.0f - i * 0.12f), sx, y + i * 0.25, sz, 0, 0, 0);
                        }
                    }
                }
                case "pyromancer" -> {
                    double r = radius * ease;
                    ring(mc, x, y + 0.2, z, r, points, ParticleTypes.FLAME, 0.03);
                    ring(mc, x, y + 0.4, z, r * 0.95, points / 2, fade(0xFFA21A, 0x8C1D0B, 1.8f), 0);
                    if (age % 3 == 0) {
                        ring(mc, x, y + 0.6, z, r, points / 3, ParticleTypes.LARGE_SMOKE, 0.04);
                    }
                    if (age == 0) {
                        for (int i = 0; i < 10; i++) {
                            spawn(mc, ParticleTypes.LAVA, x, y + 0.5, z, 0, 0, 0);
                        }
                    }
                }
                case "assassin" -> {
                    // shadow implosion, then a red slash burst
                    double r = radius * (1.0 - ease);
                    ring(mc, x, y + 1.0, z, r + 0.2, 16, fade(0x1B1B20, 0x000000, 1.5f), 0);
                    if (age == life - 1) {
                        for (int i = 0; i < 20; i++) {
                            spawn(mc, dust(0xE01E37, 1.2f), x + rnd(1.0), y + RNG.nextDouble() * h, z + rnd(1.0), 0, 0, 0);
                        }
                        spawn(mc, ParticleTypes.SWEEP_ATTACK, x, y + 1.0, z, 0, 0, 0);
                    }
                    if (age == 0) {
                        for (int i = 0; i < 15; i++) {
                            spawn(mc, ParticleTypes.SQUID_INK, x, y + 1.0, z, rnd(0.15), rnd(0.1), rnd(0.15));
                        }
                    }
                }
                case "stormcaller" -> {
                    // 4 s storm: a dark ring at the edge plus lightning-like columns within the radius
                    if (age % 2 == 0) {
                        ring(mc, x, y + 0.2, z, radius, points / 2, fade(0xFFE95C, 0x3B4270, 1.2f), 0);
                    }
                    if (age % 10 == 0) {
                        double ang = RNG.nextDouble() * Math.PI * 2;
                        double d = RNG.nextDouble() * radius;
                        double bx = x + Math.cos(ang) * d;
                        double bz = z + Math.sin(ang) * d;
                        double jx = 0;
                        double jz = 0;
                        for (int i = 0; i < 30; i++) {
                            jx += rnd(0.25);
                            jz += rnd(0.25);
                            spawn(mc, ParticleTypes.ELECTRIC_SPARK, bx + jx, y + 12 - i * 0.4, bz + jz, 0, 0, 0);
                            if (i % 3 == 0) {
                                spawn(mc, ParticleTypes.END_ROD, bx + jx, y + 12 - i * 0.4, bz + jz, 0, 0, 0);
                            }
                        }
                        for (int i = 0; i < 12; i++) {
                            spawn(mc, ParticleTypes.ELECTRIC_SPARK, bx + jx, y + 0.2, bz + jz, rnd(0.3), 0.15, rnd(0.3));
                        }
                    }
                }
                case "necromancer" -> {
                    // souls pulled inward from the edge to the caster
                    double r = radius * (1.0 - ease) + 0.4;
                    ring(mc, x, y + 0.3, z, r, points, fade(0x5CFFA8, 0x2A1F45, 1.4f), 0);
                    if (age % 2 == 0) {
                        ring(mc, x, y + 0.2, z, r, points / 4, ParticleTypes.SOUL, 0.05);
                    }
                    if (age > life - 6) {
                        for (int i = 0; i < 5; i++) {
                            spawn(mc, ParticleTypes.SCULK_SOUL, x + rnd(0.5), y + RNG.nextDouble() * h, z + rnd(0.5), 0, 0.06, 0);
                        }
                    }
                }
                case "voidwalker" -> {
                    // 4 s vortex that spirals in, then the collapse
                    if (age < life - 4) {
                        for (int arm = 0; arm < 4; arm++) {
                            for (int i = 0; i < 6; i++) {
                                double frac = i / 6.0;
                                double r = radius * (1.0 - frac) * (1.0 - t * 0.3);
                                double ang = age * 0.25 + arm * (Math.PI / 2) + frac * 3.0;
                                spawn(mc, i % 2 == 0 ? dust(0xC84BFF, 1.3f) : ParticleTypes.REVERSE_PORTAL,
                                        x + Math.cos(ang) * r, y + 0.3 + frac * 1.2, z + Math.sin(ang) * r, 0, 0, 0);
                            }
                        }
                        spawn(mc, ParticleTypes.PORTAL, x, y + h * 0.5, z, rnd(2.0), rnd(1.0), rnd(2.0));
                    } else if (age == life - 4) {
                        spawn(mc, ParticleTypes.SONIC_BOOM, x, y + 1.0, z, 0, 0, 0);
                        for (int i = 0; i < 40; i++) {
                            spawn(mc, ParticleTypes.REVERSE_PORTAL, x, y + 1.0, z, rnd(0.6), rnd(0.4), rnd(0.6));
                        }
                    } else {
                        double r = radius * ((age - (life - 4)) / 4.0);
                        ring(mc, x, y + 0.3, z, r, points, fade(0xC84BFF, 0x120A24, 2.0f), 0);
                    }
                }
                default -> ring(mc, x, y + 0.2, z, radius * ease, points, fade(accent, primary, 1.5f), 0);
            }
            age++;
            return true;
        }
    }
}
