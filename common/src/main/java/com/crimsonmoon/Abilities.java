package com.crimsonmoon;

import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;

import org.joml.Quaternionf;

import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.UUID;

/** All 25 abilities. None of them break blocks. Damage is in half hearts. */
final class Abilities {
    static final List<Ability> KATANA = List.of(
            new Ability("moon_severance", 35, Abilities::moonSeverance),
            new Ability("crescent_slash", 4, Abilities::crescentSlash),
            new Ability("moonstep", 6, Abilities::moonstep),
            new Ability("blood_moon_dance", 14, Abilities::bloodMoonDance),
            new Ability("lunar_eclipse", 20, Abilities::lunarEclipse));
    static final List<Ability> TANTO = List.of(
            new Ability("shadow_step", 5, Abilities::shadowStep),
            new Ability("fan_of_moons", 5, Abilities::fanOfMoons),
            new Ability("night_veil", 20, Abilities::nightVeil),
            new Ability("blood_mark", 10, Abilities::bloodMark),
            new Ability("phantom_waltz", 18, Abilities::phantomWaltz));
    static final List<Ability> YARI = List.of(
            new Ability("moon_ray", 6, Abilities::moonRay),
            new Ability("rising_tide", 9, Abilities::risingTide),
            new Ability("moon_vault", 7, Abilities::moonVault),
            new Ability("spear_rain", 18, Abilities::spearRain),
            new Ability("tidal_pull", 10, Abilities::tidalPull));
    static final List<Ability> SCYTHE = List.of(
            new Ability("harvest_sweep", 6, Abilities::harvestSweep),
            new Ability("soul_siphon", 9, Abilities::soulSiphon),
            new Ability("grave_bind", 14, Abilities::graveBind),
            new Ability("blood_pact", 30, Abilities::bloodPact),
            new Ability("crimson_requiem", 25, Abilities::crimsonRequiem));
    static final List<Ability> MAUL = List.of(
            new Ability("meteor_slam", 8, Abilities::meteorSlam),
            new Ability("gravity_well", 14, Abilities::gravityWell),
            new Ability("moonquake", 10, Abilities::moonquake),
            new Ability("lunar_aegis", 30, Abilities::lunarAegis),
            new Ability("total_eclipse", 40, Abilities::totalEclipse));

    private Abilities() {}

    // ---------------------------------------------------------------- katana

    /** A crimson wave that travels 14 blocks and cuts each enemy once. */
    private static boolean crescentSlash(ServerPlayer p) {
        Vec3 start = p.getEyePosition().add(0, -0.4, 0);
        Vec3 dir = p.getLookAngle();
        Vec3 side = Fx.flatLook(p).cross(new Vec3(0, 1, 0)).normalize();
        Set<UUID> hit = new HashSet<>();
        float yaw = p.getYRot();
        Vec3 flight = dir.scale(14);
        Vfx.arc(p, start.add(dir), yaw, 0.2F, 3.5F);
        Vfx.spawn(p, "fx_crescent", start.add(dir), Vfx.flat(yaw, 0.12F), 1, 0.6F, 13)
                .to(2, 7, Vfx.flat(yaw, 0.12F), 6, 4, flight)
                .to(9, 3, Vfx.flat(yaw, 0.12F), 7, 0.3F, flight.add(dir));
        for (int i = 1; i <= 14; i++) {
            Vec3 centre = start.add(dir.scale(i));
            Scheduler.after(p, i / 2, () -> {
                for (double s = -2; s <= 2; s += 0.25) {
                    Fx.burst(p, Fx.CRIMSON, centre.add(side.scale(s)).subtract(dir.scale(s * s * 0.3)), 1, 0.02);
                }
                for (LivingEntity e : Fx.around(p, centre.add(0, -1, 0), 2.2)) {
                    if (hit.add(e.getUUID())) Fx.hurt(p, e, 9);
                }
            });
        }
        Fx.sound(p, SoundEvents.PLAYER_ATTACK_SWEEP, 0.7F);
        return true;
    }

    /** A dash of up to 9 blocks that cuts everything passed. */
    private static boolean moonstep(ServerPlayer p) {
        Vec3 from = p.position();
        Vec3 dir = Fx.flatLook(p);
        Vec3 to = from;
        for (double d = 0.5; d <= 9; d += 0.5) {
            Vec3 next = from.add(dir.scale(d));
            if (!p.serverLevel().noCollision(p, p.getBoundingBox().move(next.subtract(from)))) break;
            to = next;
        }
        if (to.equals(from)) return false;
        Set<UUID> hit = new HashSet<>();
        for (double d = 0; d <= to.distanceTo(from); d++) {
            for (LivingEntity e : Fx.around(p, from.add(dir.scale(d)), 2)) {
                if (hit.add(e.getUUID())) Fx.hurt(p, e, 10);
            }
        }
        Fx.line(p, Fx.CRIMSON, from.add(0, 1, 0), to.add(0, 1, 0));
        double length = to.distanceTo(from);
        Vec3 middle = from.add(to).scale(0.5).add(0, 1, 0);
        Vfx.cut(p, middle, dir, (float) length + 2, 1.8F, 14);
        Vfx.cut(p, middle.add(0, 0.4, 0), dir.add(0, 0.12, 0).normalize(), (float) length, 0.6F, 11);
        Vfx.flare(p, from.add(0, 1, 0), 2.5F);
        Vfx.arc(p, to.add(0, 1, 0), p.getYRot(), -0.4F, 4);
        Fx.tryTeleport(p, to);
        Fx.sound(p, SoundEvents.ENDERMAN_TELEPORT, 1.5F);
        return true;
    }

    /** Eight quick cuts on everything within 5 blocks. */
    private static boolean bloodMoonDance(ServerPlayer p) {
        Vfx.circle(p, p.position(), 5, 36);
        for (int i = 0; i < 8; i++) {
            int step = i;
            Scheduler.after(p, i * 4 + 1, () -> Vfx.arc(p, p.position().add(0, 0.7 + (step % 3) * 0.35, 0),
                    p.getYRot() + step * 137, (step % 2 == 0 ? 0.35F : -0.35F), 7));
            Scheduler.after(p, i * 4, () -> {
                Fx.ring(p, Fx.CRIMSON, p.position().add(0, 0.8, 0), 3);
                Fx.burst(p, ParticleTypes.SWEEP_ATTACK, p.position().add(0, 1, 0), 3, 1.6);
                Fx.sound(p, SoundEvents.PLAYER_ATTACK_SWEEP, 1.3F);
                Fx.around(p, p.position(), 5).forEach(e -> Fx.hurt(p, e, 3));
            });
        }
        return true;
    }

    /** Darkness falls: enemies within 8 blocks are blinded and withered. */
    private static boolean lunarEclipse(ServerPlayer p) {
        Vfx.circle(p, p.position(), 8, 50);
        Vfx.moon(p, p.position().add(0, 6, 0), p.getYRot(), 5, 44);
        Vfx.shockwave(p, p.position(), 8, 12);
        for (LivingEntity e : Fx.around(p, p.position(), 8)) {
            Fx.effect(e, MobEffects.BLINDNESS, 100, 0);
            Fx.effect(e, MobEffects.WITHER, 120, 1);
            Fx.effect(e, MobEffects.MOVEMENT_SLOWDOWN, 120, 1);
        }
        for (double r = 2; r <= 8; r += 2) Fx.ring(p, Fx.BLOOD, p.position(), r);
        Fx.effect(p, MobEffects.DAMAGE_BOOST, 160, 0);
        Fx.sound(p, SoundEvents.EVOKER_CAST_SPELL, 0.6F);
        return true;
    }

    /**
     * The signature move, about 4 seconds: a still iai stance, three draw-slashes that
     * flash across the field, a storm of cuts, silence, then every cut lands as the blade is sheathed.
     */
    private static boolean moonSeverance(ServerPlayer p) {
        Vec3 home = p.position();
        Vec3 centre = home.add(0, 1, 0);
        List<LivingEntity> targets = Fx.around(p, home, 12);
        if (targets.isEmpty()) return noTarget(p);
        Fx.effect(p, MobEffects.DAMAGE_RESISTANCE, 90, 4);
        Fx.softLanding(p, 90);
        float yaw = p.getYRot();
        Vec3 ahead = Fx.flatLook(p);
        Vfx.circle(p, home, 9, 90);
        Vfx.moon(p, home.add(ahead.scale(14)).add(0, 9, 0), yaw, 11, 96);
        for (int t = 0; t < 12; t += 3) {
            float roll = t * 0.5F;
            Scheduler.after(p, t + 1, () -> Vfx.arc(p, home.add(0, 1, 0), yaw + roll * 90, roll * 0.3F, 3));
        }

        // Caught enemies are held in place until the blade is sheathed.
        for (int t = 0; t < 72; t++) {
            Scheduler.after(p, t + 1, () -> targets.forEach(e -> {
                if (e.isAlive()) Fx.push(e, Vec3.ZERO);
            }));
        }

        // 1. Stance: the moon gathers on the blade.
        Fx.sound(p, SoundEvents.BEACON_ACTIVATE, 1.8F);
        for (int t = 0; t < 12; t += 2) {
            double radius = 3.0 - t * 0.22;
            Scheduler.after(p, t + 1, () -> {
                Fx.ring(p, Fx.CRIMSON, home, radius);
                Fx.burst(p, Fx.MOONLIGHT, centre, 8, 0.25);
            });
        }

        // 2. Three iai draws across the field.
        for (int i = 0; i < 3; i++) {
            double angle = i * Math.PI * 2 / 3;
            Vec3 offset = new Vec3(Math.cos(angle) * 7, 0, Math.sin(angle) * 7);
            Scheduler.after(p, 14 + i * 5, () -> {
                Vec3 from = home.add(offset).add(0, 1, 0);
                Vec3 to = home.subtract(offset).add(0, 1, 0);
                slash(p, from, to);
                Vfx.cut(p, home.add(0, 1.2, 0), to.subtract(from).normalize(), 16, 2.2F, 14);
                Vfx.arc(p, home.add(0, 1, 0), (float) (angle * 180 / Math.PI), 0.25F, 9);
                Fx.tryTeleport(p, home.subtract(offset.scale(0.6)));
                Fx.sound(p, SoundEvents.PLAYER_ATTACK_SWEEP, 0.6F);
                targets.stream().filter(LivingEntity::isAlive).forEach(e -> Fx.hurt(p, e, 2));
            });
        }
        Scheduler.after(p, 30, () -> Fx.tryTeleport(p, home));

        // 3. A storm of cuts through space.
        for (int i = 0; i < 28; i++) {
            Scheduler.after(p, 31 + i, () -> {
                Vec3 middle = centre.add(randomDirection(p).scale(p.getRandom().nextDouble() * 5));
                Vec3 half = randomDirection(p).scale(3 + p.getRandom().nextDouble() * 4);
                slash(p, middle.subtract(half), middle.add(half));
                Vfx.cut(p, middle, half.normalize(), (float) half.length() * 2.4F, 0.9F, 44 - p.getRandom().nextInt(10));
                Fx.sound(p, SoundEvents.PLAYER_ATTACK_SWEEP, 1.4F + p.getRandom().nextFloat() * 0.6F);
            });
        }

        // 4. Silence... then the sheath clicks shut.
        Scheduler.after(p, 74, () -> {
            Fx.sound(p, SoundEvents.AMETHYST_BLOCK_CHIME, 0.5F);
            Fx.sound(p, SoundEvents.ANVIL_LAND, 2.0F);
        });
        Scheduler.after(p, 80, () -> {
            Fx.burst(p, ParticleTypes.FLASH, centre, 1, 0);
            Fx.sound(p, SoundEvents.LIGHTNING_BOLT_THUNDER, 1.8F);
            Vfx.shockwave(p, home, 12, 8);
            Vfx.cut(p, centre, new Vec3(1, 0.45, 0).normalize(), 26, 3.5F, 16);
            Vfx.cut(p, centre, new Vec3(-0.3, 0.4, 1).normalize(), 26, 3.5F, 16);
            targets.stream().filter(LivingEntity::isAlive)
                    .forEach(e -> Vfx.flare(p, e.getBoundingBox().getCenter(), 6));
            for (LivingEntity e : targets) {
                if (!e.isAlive()) continue;
                Vec3 body = e.getBoundingBox().getCenter();
                slash(p, body.add(-1.5, 1.5, -1.5), body.add(1.5, -1.5, 1.5));
                slash(p, body.add(1.5, 1.5, -1.5), body.add(-1.5, -1.5, 1.5));
                Fx.burst(p, Fx.BLOOD, body, 30, 0.5);
                Fx.hurt(p, e, 40);
            }
        });
        return true;
    }

    /** One visible cut: a white core with a crimson afterimage. */
    private static void slash(ServerPlayer p, Vec3 from, Vec3 to) {
        Fx.line(p, Fx.MOONLIGHT, from, to);
        Fx.line(p, Fx.CRIMSON, from.add(0, 0.12, 0), to.add(0, 0.12, 0));
    }

    private static Vec3 randomDirection(ServerPlayer p) {
        return new Vec3(p.getRandom().nextDouble() - 0.5, (p.getRandom().nextDouble() - 0.5) * 0.7,
                p.getRandom().nextDouble() - 0.5).normalize();
    }

    // ---------------------------------------------------------------- tanto

    private static boolean shadowStep(ServerPlayer p) {
        LivingEntity target = Fx.aimed(p, 16);
        if (target == null) return noTarget(p);
        Vec3 behind = target.position().subtract(Vec3.directionFromRotation(0, target.getYRot()).scale(1.4));
        Fx.burst(p, ParticleTypes.LARGE_SMOKE, p.position().add(0, 1, 0), 20, 0.4);
        if (!Fx.tryTeleport(p, behind) && !Fx.tryTeleport(p, target.position())) return false;
        Fx.hurt(p, target, 9);
        Vec3 body = target.getBoundingBox().getCenter();
        Vfx.cut(p, body, new Vec3(1, 1, 0.2).normalize(), 4.5F, 0.9F, 11);
        Vfx.cut(p, body, new Vec3(-1, 1, -0.2).normalize(), 4.5F, 0.9F, 11);
        Vfx.flare(p, body, 2.5F);
        Fx.sound(p, SoundEvents.ENDERMAN_TELEPORT, 1.8F);
        return true;
    }

    /** Five thin blades of moonlight in a fan. */
    private static boolean fanOfMoons(ServerPlayer p) {
        Vec3 eye = p.getEyePosition().add(0, -0.4, 0);
        Set<UUID> hit = new HashSet<>();
        for (int i = -2; i <= 2; i++) {
            Vec3 dir = p.getLookAngle().yRot((float) Math.toRadians(i * 14));
            Fx.line(p, Fx.MOONLIGHT, eye.add(dir), eye.add(dir.scale(10)));
            float yaw = p.getYRot() + i * 14;
            Vfx.spawn(p, "fx_crescent", eye.add(dir), Vfx.flat(yaw, i * 0.25F), 0.4F, 0.4F, 10)
                    .to(2, 6, Vfx.flat(yaw, i * 0.25F), 2.2F, 1.8F, dir.scale(9))
                    .to(8, 2, Vfx.flat(yaw, i * 0.25F), 2.6F, 0.1F, dir.scale(10));
            for (int d = 1; d <= 10; d++) {
                for (LivingEntity e : Fx.around(p, eye.add(dir.scale(d)).add(0, -1, 0), 1.4)) {
                    if (hit.add(e.getUUID())) Fx.hurt(p, e, 6);
                }
            }
        }
        Fx.sound(p, SoundEvents.PLAYER_ATTACK_SWEEP, 1.7F);
        return true;
    }

    private static boolean nightVeil(ServerPlayer p) {
        Vfx.circle(p, p.position(), 2.2F, 30);
        for (int i = 0; i < 3; i++) Vfx.arc(p, p.position().add(0, 0.4 + i * 0.6, 0), p.getYRot() + i * 120, 0, 3);
        Fx.effect(p, MobEffects.INVISIBILITY, 160, 0);
        Fx.effect(p, MobEffects.MOVEMENT_SPEED, 160, 1);
        Fx.effect(p, MobEffects.JUMP, 160, 1);
        Fx.burst(p, ParticleTypes.LARGE_SMOKE, p.position().add(0, 1, 0), 40, 0.6);
        Fx.sound(p, SoundEvents.PHANTOM_BITE, 0.6F);
        return true;
    }

    /** Marks one enemy: it glows, weakens, bleeds, then the mark bursts. */
    private static boolean bloodMark(ServerPlayer p) {
        LivingEntity target = Fx.aimed(p, 20);
        if (target == null) return noTarget(p);
        Fx.effect(target, MobEffects.GLOWING, 120, 0);
        Fx.effect(target, MobEffects.WEAKNESS, 120, 0);
        Vfx.circle(p, target.position(), 1.6F, 30);
        Vfx.flare(p, target.getBoundingBox().getCenter().add(0, 1.2, 0), 2);
        for (int i = 1; i <= 5; i++) {
            Scheduler.after(p, i * 20, () -> {
                if (!target.isAlive()) return;
                Fx.burst(p, Fx.BLOOD, target.getBoundingBox().getCenter(), 14, 0.3);
                Fx.hurt(p, target, 2);
            });
        }
        Scheduler.after(p, 110, () -> {
            if (!target.isAlive()) return;
            Fx.burst(p, ParticleTypes.EXPLOSION, target.getBoundingBox().getCenter(), 3, 0.4);
            Fx.hurt(p, target, 8);
            Vec3 body = target.getBoundingBox().getCenter();
            Vfx.flare(p, body, 5);
            Vfx.shockwave(p, target.position(), 3, 6);
        });
        Fx.sound(p, SoundEvents.EVOKER_CAST_SPELL, 1.6F);
        return true;
    }

    /** Blinks between up to six enemies, cutting each one. */
    private static boolean phantomWaltz(ServerPlayer p) {
        List<LivingEntity> targets = Fx.around(p, p.position(), 12).stream().limit(6).toList();
        if (targets.isEmpty()) return noTarget(p);
        Fx.effect(p, MobEffects.DAMAGE_RESISTANCE, targets.size() * 5 + 20, 2);
        Vec3 home = p.position();
        Vfx.circle(p, home, 12, targets.size() * 5 + 28);
        Vfx.moon(p, home.add(0, 8, 0), p.getYRot(), 6, targets.size() * 5 + 30);
        for (int i = 0; i < targets.size(); i++) {
            LivingEntity e = targets.get(i);
            Scheduler.after(p, i * 5, () -> {
                if (!e.isAlive()) return;
                Fx.line(p, Fx.CRIMSON, p.position().add(0, 1, 0), e.getBoundingBox().getCenter());
                Fx.tryTeleport(p, e.position());
                Fx.hurt(p, e, 8);
                Vec3 body = e.getBoundingBox().getCenter();
                Vfx.cut(p, body, randomDirection(p), 7, 1.2F, 24);
                Vfx.cut(p, body, randomDirection(p), 7, 1.2F, 24);
                Vfx.arc(p, body, p.getRandom().nextFloat() * 360, 0.7F, 3.5F);
                Fx.sound(p, SoundEvents.PLAYER_ATTACK_SWEEP, 1.5F);
            });
        }
        Scheduler.after(p, targets.size() * 5, () -> Fx.tryTeleport(p, home));
        Scheduler.after(p, targets.size() * 5 + 6, () -> {
            Vfx.shockwave(p, home, 12, 8);
            targets.forEach(e -> Vfx.flare(p, e.getBoundingBox().getCenter(), 4));
            Fx.sound(p, SoundEvents.LIGHTNING_BOLT_THUNDER, 1.9F);
        });
        return true;
    }

    // ---------------------------------------------------------------- spear

    /** A 24 block beam that pierces enemies and stops at walls. */
    private static boolean moonRay(ServerPlayer p) {
        Vec3 eye = p.getEyePosition();
        HitResult wall = p.serverLevel().clip(new ClipContext(eye, eye.add(p.getLookAngle().scale(24)),
                ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, p));
        Vec3 end = wall.getLocation();
        Fx.line(p, ParticleTypes.END_ROD, eye.add(p.getLookAngle()), end);
        Vec3 beam = end.subtract(eye);
        Vec3 middle = eye.add(beam.scale(0.5)).add(0, -0.25, 0);
        Vfx.cut(p, middle, beam.normalize(), (float) beam.length(), 1.6F, 14);
        Vfx.flare(p, eye.add(p.getLookAngle().scale(1.5)), 1.5F);
        Vfx.flare(p, end, 3.5F);
        for (LivingEntity e : Fx.around(p, p.position(), 26)) {
            if (e.getBoundingBox().inflate(0.4).clip(eye, end).isPresent()) Fx.hurt(p, e, 12);
        }
        Fx.sound(p, SoundEvents.BLAZE_SHOOT, 1.8F);
        return true;
    }

    private static boolean risingTide(ServerPlayer p) {
        Vec3 centre = p.position().add(Fx.flatLook(p).scale(3));
        for (LivingEntity e : Fx.around(p, centre, 3.5)) {
            Fx.hurt(p, e, 7);
            Fx.push(e, new Vec3(0, 1.1, 0));
        }
        Fx.ring(p, Fx.CRIMSON, centre, 3.5);
        Vfx.shockwave(p, centre, 3.5F, 6);
        for (int i = 0; i < 6; i++) {
            double a = i * Math.PI / 3;
            Vfx.cut(p, centre.add(Math.cos(a) * 2, 2, Math.sin(a) * 2), new Vec3(0, 1, 0), 4.5F, 0.7F, 12);
        }
        Fx.burst(p, Fx.MOONLIGHT, centre.add(0, 1.5, 0), 40, 1.2);
        Fx.sound(p, SoundEvents.PLAYER_ATTACK_SWEEP, 0.5F);
        return true;
    }

    private static boolean moonVault(ServerPlayer p) {
        Vfx.shockwave(p, p.position(), 3, 6);
        Vfx.arc(p, p.position().add(0, 0.3, 0), p.getYRot(), 0, 4);
        Vec3 dir = Fx.flatLook(p);
        Fx.push(p, new Vec3(dir.x * 1.5, 0.9, dir.z * 1.5));
        Fx.softLanding(p, 80);
        Fx.ring(p, Fx.MOONLIGHT, p.position(), 1.5);
        Fx.sound(p, SoundEvents.ENDERMAN_TELEPORT, 0.7F);
        return true;
    }

    /** Spears of light fall on the spot you are looking at. */
    private static boolean spearRain(ServerPlayer p) {
        HitResult look = p.pick(24, 1.0F, false);
        Vec3 centre = look.getLocation();
        Vfx.circle(p, centre, 6, 56);
        Vfx.moon(p, centre.add(0, 11, 0), p.getYRot(), 5, 56);
        for (int i = 0; i < 12; i++) {
            double a = i * 2.4;
            double r = 0.4 * i;
            Vec3 spot = centre.add(Math.cos(a) * r, 0, Math.sin(a) * r);
            Scheduler.after(p, 5 + i * 3, () -> {
                Fx.line(p, Fx.CRIMSON, spot.add(0, 8, 0), spot);
                Vfx.cut(p, spot.add(0, 4, 0), new Vec3(0, -1, 0), 8, 1.1F, 12);
                Vfx.shockwave(p, spot, 2.2F, 5);
                Vfx.flare(p, spot.add(0, 0.5, 0), 2);
                Fx.burst(p, ParticleTypes.EXPLOSION, spot, 1, 0);
                Fx.around(p, spot, 2.2).forEach(e -> Fx.hurt(p, e, 7));
            });
        }
        Fx.sound(p, SoundEvents.BEACON_ACTIVATE, 1.9F);
        return true;
    }

    private static boolean tidalPull(ServerPlayer p) {
        Vfx.spawn(p, "fx_ring", p.position().add(0, 0.2, 0), Vfx.spin(0), 20, 20, 12)
                .to(2, 8, Vfx.spin(0), 0.5F, 0.5F, Vec3.ZERO);
        List<LivingEntity> targets = Fx.around(p, p.position(), 10);
        if (targets.isEmpty()) return noTarget(p);
        for (LivingEntity e : targets) {
            Vec3 gap = e.getBoundingBox().getCenter().subtract(p.position().add(0, 1, 0));
            if (gap.lengthSqr() > 0.5) Vfx.cut(p, p.position().add(0, 1, 0).add(gap.scale(0.5)), gap.normalize(), (float) gap.length(), 0.5F, 12);
            Vec3 pull = p.position().subtract(e.position()).scale(0.18);
            Fx.line(p, Fx.MOONLIGHT, e.getBoundingBox().getCenter(), p.position().add(0, 1, 0));
            Fx.push(e, new Vec3(pull.x, 0.35, pull.z));
            Fx.hurt(p, e, 4);
        }
        Fx.sound(p, SoundEvents.EVOKER_CAST_SPELL, 1.2F);
        return true;
    }

    // ---------------------------------------------------------------- scythe

    /** A full circle cut that heals you for each enemy reaped. */
    private static boolean harvestSweep(ServerPlayer p) {
        for (int i = 0; i < 3; i++) Vfx.arc(p, p.position().add(0, 0.6 + i * 0.3, 0), p.getYRot() + i * 120, (i - 1) * 0.18F, 10);
        Vfx.shockwave(p, p.position(), 5, 6);
        List<LivingEntity> targets = Fx.around(p, p.position(), 5);
        targets.forEach(e -> Fx.hurt(p, e, 10));
        p.heal(Math.min(10, targets.size() * 2));
        Fx.ring(p, Fx.BLOOD, p.position().add(0, 0.8, 0), 4.5);
        Fx.burst(p, ParticleTypes.SWEEP_ATTACK, p.position().add(0, 1, 0), 8, 2.2);
        Fx.sound(p, SoundEvents.PLAYER_ATTACK_SWEEP, 0.6F);
        return true;
    }

    private static boolean soulSiphon(ServerPlayer p) {
        LivingEntity target = Fx.aimed(p, 14);
        if (target == null) return noTarget(p);
        for (int i = 0; i < 6; i++) {
            Scheduler.after(p, i * 10, () -> {
                if (!target.isAlive() || p.distanceToSqr(target) > 18 * 18) return;
                Fx.line(p, Fx.CRIMSON, target.getBoundingBox().getCenter(), p.position().add(0, 1, 0));
                Fx.burst(p, ParticleTypes.SOUL, target.getBoundingBox().getCenter(), 5, 0.3);
                Fx.hurt(p, target, 3);
                Vec3 gap = target.getBoundingBox().getCenter().subtract(p.position().add(0, 1, 0));
                if (gap.lengthSqr() > 0.5) Vfx.cut(p, p.position().add(0, 1, 0).add(gap.scale(0.5)), gap.normalize(), (float) gap.length(), 0.7F, 10);
                Vfx.flare(p, target.getBoundingBox().getCenter(), 1.5F);
                p.heal(1.5F);
            });
        }
        Fx.sound(p, SoundEvents.WITHER_SHOOT, 1.5F);
        return true;
    }

    private static boolean graveBind(ServerPlayer p) {
        List<LivingEntity> targets = Fx.around(p, p.position(), 8);
        if (targets.isEmpty()) return noTarget(p);
        for (LivingEntity e : targets) {
            Fx.effect(e, MobEffects.MOVEMENT_SLOWDOWN, 100, 6);
            Fx.effect(e, MobEffects.WITHER, 100, 0);
            Fx.ring(p, ParticleTypes.SOUL, e.position(), 0.8);
            Vfx.circle(p, e.position(), 1.3F, 90);
        }
        Fx.sound(p, SoundEvents.WITHER_SHOOT, 0.5F);
        return true;
    }

    /** Trade two hearts for power. Refused when it would leave you too weak. */
    private static boolean bloodPact(ServerPlayer p) {
        if (p.getHealth() <= 6) return false;
        if (!p.isCreative()) p.setHealth(p.getHealth() - 4);
        Vfx.circle(p, p.position(), 2.5F, 36);
        Vfx.moon(p, p.position().add(0, 3.4, 0), p.getYRot(), 1.8F, 34);
        Vfx.flare(p, p.position().add(0, 1, 0), 3.5F);
        Fx.effect(p, MobEffects.DAMAGE_BOOST, 300, 1);
        Fx.effect(p, MobEffects.MOVEMENT_SPEED, 300, 1);
        Fx.burst(p, Fx.BLOOD, p.position().add(0, 1, 0), 60, 0.6);
        Fx.sound(p, SoundEvents.TOTEM_USE, 0.6F);
        return true;
    }

    /** An expanding ring. Wounded enemies (below 35% health) take triple damage. */
    private static boolean crimsonRequiem(ServerPlayer p) {
        Vec3 centre = p.position();
        Set<UUID> hit = new HashSet<>();
        Vfx.circle(p, centre, 10, 44);
        Vfx.moon(p, centre.add(0, 9, 0), p.getYRot(), 8, 44);
        Vfx.shockwave(p, centre, 10, 20);
        Scheduler.after(p, 8, () -> Vfx.shockwave(p, centre.add(0, 0.8, 0), 9, 14));
        for (int i = 0; i < 10; i++) {
            int step = i;
            Scheduler.after(p, i * 2 + 1, () -> {
                double a = step * 1.3;
                double r = 2 + step * 0.8;
                Vfx.arc(p, centre.add(Math.cos(a) * r, 1, Math.sin(a) * r), (float) (step * 75), 0.5F, 6);
            });
        }
        Scheduler.after(p, 22, () -> {
            Vfx.flare(p, centre.add(0, 1.5, 0), 12);
            Fx.sound(p, SoundEvents.LIGHTNING_BOLT_THUNDER, 1.4F);
        });
        for (int r = 1; r <= 10; r++) {
            int radius = r;
            Scheduler.after(p, r * 2, () -> {
                Fx.ring(p, Fx.CRIMSON, centre, radius);
                Fx.ring(p, Fx.BLOOD, centre.add(0, 0.8, 0), radius);
                for (LivingEntity e : Fx.around(p, centre, radius)) {
                    if (hit.add(e.getUUID())) Fx.hurt(p, e, e.getHealth() < e.getMaxHealth() * 0.35F ? 30 : 10);
                }
            });
        }
        Fx.sound(p, SoundEvents.WITHER_SHOOT, 0.7F);
        return true;
    }

    // ---------------------------------------------------------------- maul

    private static boolean meteorSlam(ServerPlayer p) {
        Vec3 centre = p.position().add(Fx.flatLook(p).scale(2.5));
        for (LivingEntity e : Fx.around(p, centre, 4.5)) {
            Fx.hurt(p, e, 13);
            e.knockback(1.6, centre.x - e.getX(), centre.z - e.getZ());
            e.hurtMarked = true;
        }
        Fx.ring(p, Fx.CRIMSON, centre, 2);
        Fx.ring(p, Fx.BLOOD, centre, 4.5);
        Vfx.shockwave(p, centre, 4.5F, 5);
        Vfx.circle(p, centre, 3, 24);
        Vfx.flare(p, centre.add(0, 0.5, 0), 5);
        Fx.burst(p, ParticleTypes.EXPLOSION, centre, 6, 1.5);
        Fx.sound(p, SoundEvents.ANVIL_LAND, 0.6F);
        return true;
    }

    /** A dark moon that drags enemies in, then collapses. */
    private static boolean gravityWell(ServerPlayer p) {
        Vec3 centre = p.pick(14, 1.0F, false).getLocation().add(0, 1, 0);
        Vfx.moon(p, centre, p.getYRot(), 2.5F, 66);
        for (int i = 0; i < 12; i++) {
            Scheduler.after(p, i * 5 + 1, () -> Vfx.spawn(p, "fx_ring", centre, Vfx.spin(0), 14, 14, 9)
                    .to(2, 6, Vfx.spin(1.5F), 0.3F, 0.3F, Vec3.ZERO));
            Scheduler.after(p, i * 5, () -> {
                Fx.burst(p, Fx.BLOOD, centre, 30, 0.5);
                Fx.ring(p, Fx.CRIMSON, centre, 2);
                for (LivingEntity e : Fx.around(p, centre, 7)) Fx.push(e, centre.subtract(e.position()).scale(0.16));
            });
        }
        Scheduler.after(p, 62, () -> {
            Vfx.shockwave(p, centre.add(0, -0.8, 0), 6, 7);
            Vfx.flare(p, centre, 7);
            Fx.burst(p, ParticleTypes.EXPLOSION_EMITTER, centre, 1, 0);
            Fx.around(p, centre, 4).forEach(e -> Fx.hurt(p, e, 10));
        });
        Fx.sound(p, SoundEvents.EVOKER_CAST_SPELL, 0.5F);
        return true;
    }

    /** A row of eruptions running forward along the ground. */
    private static boolean moonquake(ServerPlayer p) {
        Vec3 start = p.position();
        Vec3 dir = Fx.flatLook(p);
        Set<UUID> hit = new HashSet<>();
        for (int i = 2; i <= 14; i += 2) {
            Vec3 spot = start.add(dir.scale(i));
            Scheduler.after(p, i, () -> {
                Vfx.shockwave(p, spot, 2.2F, 5);
                Vfx.cut(p, spot.add(0, 1.6, 0), new Vec3(0, 1, 0), 3.8F, 1.3F, 12);
                Fx.burst(p, ParticleTypes.EXPLOSION, spot, 2, 0.6);
                Fx.burst(p, Fx.CRIMSON, spot.add(0, 1, 0), 30, 0.7);
                for (LivingEntity e : Fx.around(p, spot, 2.2)) {
                    if (!hit.add(e.getUUID())) continue;
                    Fx.hurt(p, e, 9);
                    Fx.push(e, new Vec3(0, 0.8, 0));
                }
            });
        }
        Fx.sound(p, SoundEvents.ANVIL_LAND, 0.5F);
        return true;
    }

    private static boolean lunarAegis(ServerPlayer p) {
        Vfx.circle(p, p.position(), 2.5F, 40);
        for (int i = 0; i < 4; i++) {
            float yaw = i * 90;
            Vfx.spawn(p, "fx_crescent", p.position().add(0, 1, 0), Vfx.upright(yaw, 0), 0.2F, 0.2F, 36)
                    .to(2, 8, Vfx.upright(yaw + 90, 0), 2.6F, 2.6F, Vec3.ZERO)
                    .to(12, 16, Vfx.upright(yaw + 270, 0), 2.6F, 2.6F, Vec3.ZERO)
                    .to(28, 6, Vfx.upright(yaw + 360, 0), 0.1F, 0.1F, Vec3.ZERO);
        }
        Fx.effect(p, MobEffects.ABSORPTION, 400, 3);
        Fx.effect(p, MobEffects.DAMAGE_RESISTANCE, 200, 1);
        Fx.effect(p, MobEffects.FIRE_RESISTANCE, 400, 0);
        Fx.ring(p, Fx.MOONLIGHT, p.position().add(0, 1, 0), 1.5);
        Fx.sound(p, SoundEvents.TOTEM_USE, 1.3F);
        return true;
    }

    /** A moon gathers overhead for two seconds, then falls. */
    private static boolean totalEclipse(ServerPlayer p) {
        Vec3 centre = p.position();
        Vfx.circle(p, centre, 10, 56);
        Vec3 ahead = Fx.flatLook(p);
        Vfx.moon(p, centre.add(ahead.scale(5)).add(0, 14, 0), p.getYRot(), 12, 54)
                .to(32, 10, Vfx.upright(p.getYRot(), 0), 8, 8, ahead.scale(-5).add(0, -13, 0));
        for (int i = 0; i < 20; i++) {
            double size = 0.3 + i * 0.1;
            Scheduler.after(p, i * 2, () -> {
                Fx.burst(p, Fx.BLOOD, centre.add(0, 6, 0), 40, size * 0.4);
                Fx.ring(p, Fx.CRIMSON, centre, 10);
            });
        }
        Scheduler.after(p, 42, () -> {
            Fx.burst(p, ParticleTypes.FLASH, centre.add(0, 2, 0), 1, 0);
            Fx.burst(p, ParticleTypes.EXPLOSION_EMITTER, centre, 5, 4);
            Fx.sound(p, SoundEvents.LIGHTNING_BOLT_THUNDER, 0.6F);
            Vfx.shockwave(p, centre, 10, 8);
            Vfx.shockwave(p, centre.add(0, 1, 0), 7, 12);
            Vfx.flare(p, centre.add(0, 2, 0), 16);
            for (int i = 0; i < 8; i++) {
                double a = i * Math.PI / 4;
                Vfx.cut(p, centre.add(Math.cos(a) * 6, 4, Math.sin(a) * 6), new Vec3(0, 1, 0), 10, 1.8F, 18);
            }
            for (LivingEntity e : Fx.around(p, centre, 10)) {
                Fx.hurt(p, e, 30);
                e.igniteForSeconds(5);
            }
        });
        Fx.sound(p, SoundEvents.BEACON_ACTIVATE, 0.5F);
        return true;
    }

    private static boolean noTarget(ServerPlayer p) {
        p.displayClientMessage(net.minecraft.network.chat.Component.translatable("crimsonmoon.no_target"), true);
        return false;
    }
}
