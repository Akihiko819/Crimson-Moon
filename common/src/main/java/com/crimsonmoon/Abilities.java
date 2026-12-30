package com.crimsonmoon;

import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;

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
        Fx.tryTeleport(p, to);
        Fx.sound(p, SoundEvents.ENDERMAN_TELEPORT, 1.5F);
        return true;
    }

    /** Eight quick cuts on everything within 5 blocks. */
    private static boolean bloodMoonDance(ServerPlayer p) {
        for (int i = 0; i < 8; i++) {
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
        for (int i = 0; i < targets.size(); i++) {
            LivingEntity e = targets.get(i);
            Scheduler.after(p, i * 5, () -> {
                if (!e.isAlive()) return;
                Fx.line(p, Fx.CRIMSON, p.position().add(0, 1, 0), e.getBoundingBox().getCenter());
                Fx.tryTeleport(p, e.position());
                Fx.hurt(p, e, 8);
                Fx.sound(p, SoundEvents.PLAYER_ATTACK_SWEEP, 1.5F);
            });
        }
        Scheduler.after(p, targets.size() * 5, () -> Fx.tryTeleport(p, home));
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
        Fx.burst(p, Fx.MOONLIGHT, centre.add(0, 1.5, 0), 40, 1.2);
        Fx.sound(p, SoundEvents.PLAYER_ATTACK_SWEEP, 0.5F);
        return true;
    }

    private static boolean moonVault(ServerPlayer p) {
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
        for (int i = 0; i < 12; i++) {
            double a = i * 2.4;
            double r = 0.4 * i;
            Vec3 spot = centre.add(Math.cos(a) * r, 0, Math.sin(a) * r);
            Scheduler.after(p, 5 + i * 3, () -> {
                Fx.line(p, Fx.CRIMSON, spot.add(0, 8, 0), spot);
                Fx.burst(p, ParticleTypes.EXPLOSION, spot, 1, 0);
                Fx.around(p, spot, 2.2).forEach(e -> Fx.hurt(p, e, 7));
            });
        }
        Fx.sound(p, SoundEvents.BEACON_ACTIVATE, 1.9F);
        return true;
    }

    private static boolean tidalPull(ServerPlayer p) {
        List<LivingEntity> targets = Fx.around(p, p.position(), 10);
        if (targets.isEmpty()) return noTarget(p);
        for (LivingEntity e : targets) {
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
        }
        Fx.sound(p, SoundEvents.WITHER_SHOOT, 0.5F);
        return true;
    }

    /** Trade two hearts for power. Refused when it would leave you too weak. */
    private static boolean bloodPact(ServerPlayer p) {
        if (p.getHealth() <= 6) return false;
        if (!p.isCreative()) p.setHealth(p.getHealth() - 4);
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
        Fx.burst(p, ParticleTypes.EXPLOSION, centre, 6, 1.5);
        Fx.sound(p, SoundEvents.ANVIL_LAND, 0.6F);
        return true;
    }

    /** A dark moon that drags enemies in, then collapses. */
    private static boolean gravityWell(ServerPlayer p) {
        Vec3 centre = p.pick(14, 1.0F, false).getLocation().add(0, 1, 0);
        for (int i = 0; i < 12; i++) {
            Scheduler.after(p, i * 5, () -> {
                Fx.burst(p, Fx.BLOOD, centre, 30, 0.5);
                Fx.ring(p, Fx.CRIMSON, centre, 2);
                for (LivingEntity e : Fx.around(p, centre, 7)) Fx.push(e, centre.subtract(e.position()).scale(0.16));
            });
        }
        Scheduler.after(p, 62, () -> {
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
