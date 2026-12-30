package com.crimsonmoon;

import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.projectile.Projectile;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import org.joml.Quaternionf;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.UUID;
import java.util.function.IntConsumer;

/** All 25 abilities. The first of each weapon is its signature. None break blocks. Damage is in half hearts. */
final class Abilities {
    static final List<Ability> KATANA = List.of(
            new Ability("moon_severance", 35, Abilities::moonSeverance),
            new Ability("mirage_counter", 10, Abilities::mirageCounter),
            new Ability("phantom_blades", 12, Abilities::phantomBlades),
            new Ability("echo_draw", 8, Abilities::echoDraw),
            new Ability("horizon_cleave", 14, Abilities::horizonCleave));
    static final List<Ability> TANTO = List.of(
            new Ability("phantom_waltz", 18, Abilities::phantomWaltz),
            new Ability("ricochet_fang", 7, Abilities::ricochetFang),
            new Ability("lotus_of_knives", 10, Abilities::lotusOfKnives),
            new Ability("shadow_anchor", 2, Abilities::shadowAnchor),
            new Ability("execution", 16, Abilities::execution));
    static final List<Ability> YARI = List.of(
            new Ability("spear_rain", 18, Abilities::spearRain),
            new Ability("moon_javelin", 7, Abilities::moonJavelin),
            new Ability("dragoon_dive", 10, Abilities::dragoonDive),
            new Ability("spear_cyclone", 14, Abilities::spearCyclone),
            new Ability("impaling_path", 9, Abilities::impalingPath));
    static final List<Ability> SCYTHE = List.of(
            new Ability("crimson_requiem", 25, Abilities::crimsonRequiem),
            new Ability("reaping_orbit", 8, Abilities::reapingOrbit),
            new Ability("soul_chains", 12, Abilities::soulChains),
            new Ability("wraith_walk", 18, Abilities::wraithWalk),
            new Ability("guillotine", 14, Abilities::guillotine));
    static final List<Ability> MAUL = List.of(
            new Ability("total_eclipse", 40, Abilities::totalEclipse),
            new Ability("titan_swing", 8, Abilities::titanSwing),
            new Ability("orbiting_moons", 16, Abilities::orbitingMoons),
            new Ability("gravity_reversal", 14, Abilities::gravityReversal),
            new Ability("lunar_bastion", 30, Abilities::lunarBastion));

    /** Where each player threw their shadow anchor, and until when it lasts. */
    private record Anchor(Vec3 spot, int expires, net.minecraft.server.MinecraftServer server) {}
    private static final java.util.Map<UUID, Anchor> ANCHORS = new java.util.HashMap<>();
    private static final float PI = (float) Math.PI;

    private Abilities() {}

    // ================================================================ helpers

    private static void every(ServerPlayer p, int from, int until, int step, IntConsumer action) {
        for (int t = from; t < until; t += step) {
            int tick = t;
            Scheduler.after(p, t, () -> action.accept(tick));
        }
    }

    private static Vec3 randomDirection(ServerPlayer p) {
        return new Vec3(p.getRandom().nextDouble() - 0.5, (p.getRandom().nextDouble() - 0.5) * 0.7,
                p.getRandom().nextDouble() - 0.5).normalize();
    }

    /** Points a weapon's blade (its +Y axis) along a direction. */
    private static Quaternionf aim(Vec3 direction) {
        Vec3 d = direction.normalize();
        return new Quaternionf().rotationTo(0, 1, 0, (float) d.x, (float) d.y, (float) d.z);
    }

    /** Where the player is looking: the first wall, or the far end of the range. */
    private static Vec3 lookPoint(ServerPlayer p, double range) {
        Vec3 eye = p.getEyePosition();
        HitResult hit = p.serverLevel().clip(new ClipContext(eye, eye.add(p.getLookAngle().scale(range)),
                ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, p));
        return hit.getLocation();
    }

    private static void cross(ServerPlayer p, Vec3 at, float size) {
        Vfx.cut(p, at, new Vec3(1, 1, 0.3).normalize(), size, size * 0.2F, 11);
        Vfx.cut(p, at, new Vec3(-1, 1, -0.3).normalize(), size, size * 0.2F, 11);
    }

    private static void destroyProjectiles(ServerPlayer p, Vec3 centre, double radius) {
        p.serverLevel().getEntitiesOfClass(Projectile.class, new AABB(centre, centre).inflate(radius),
                shot -> shot.getOwner() != p).forEach(shot -> {
            Vfx.flare(p, shot.position(), 1.2F);
            shot.discard();
        });
    }

    private static boolean noTarget(ServerPlayer p) {
        p.displayClientMessage(Component.translatable("crimsonmoon.no_target"), true);
        return false;
    }

    // ================================================================ katana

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
        }

        // 2. Three iai draws across the field.
        for (int i = 0; i < 3; i++) {
            double angle = i * Math.PI * 2 / 3;
            Vec3 offset = new Vec3(Math.cos(angle) * 7, 0, Math.sin(angle) * 7);
            Scheduler.after(p, 14 + i * 5, () -> {
                Vec3 from = home.add(offset).add(0, 1, 0);
                Vec3 to = home.subtract(offset).add(0, 1, 0);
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
            Fx.sound(p, SoundEvents.LIGHTNING_BOLT_THUNDER, 1.8F);
            Vfx.shockwave(p, home, 12, 8);
            Vfx.cut(p, centre, new Vec3(1, 0.45, 0).normalize(), 26, 3.5F, 16);
            Vfx.cut(p, centre, new Vec3(-0.3, 0.4, 1).normalize(), 26, 3.5F, 16);
            targets.stream().filter(LivingEntity::isAlive)
                    .forEach(e -> Vfx.flare(p, e.getBoundingBox().getCenter(), 6));
            for (LivingEntity e : targets) {
                if (!e.isAlive()) continue;
                Vec3 body = e.getBoundingBox().getCenter();
                Vfx.cut(p, body, new Vec3(1, -1, 1).normalize(), 5, 1, 12);
                Vfx.cut(p, body, new Vec3(-1, -1, 1).normalize(), 5, 1, 12);
                Vfx.cut(p, body, new Vec3(1, -1, 1).normalize(), 5, 1, 12);
                Vfx.cut(p, body, new Vec3(-1, -1, 1).normalize(), 5, 1, 12);
                Fx.hurt(p, e, 40);
            }
        });
        return true;
    }

    /** Parry stance. If something strikes you, appear behind it and answer with a killing cut. */
    private static boolean mirageCounter(ServerPlayer p) {
        Fx.effect(p, MobEffects.DAMAGE_RESISTANCE, 40, 4);
        Fx.sound(p, SoundEvents.AMETHYST_BLOCK_CHIME, 1.6F);
        Vfx.circle(p, p.position(), 2, 34);
        int since = p.tickCount;
        boolean[] spent = {false};
        for (int i = 0; i < 3; i++) Vfx.spawn(p, "amatsu_hizuki", p.position().add(0, 1.2, 0), aim(new Vec3(0, 1, 0)), 0.2F, 0.2F, 32)
                .to(2, 6, aim(new Vec3(Math.cos(i * 2.1), 0.4, Math.sin(i * 2.1))), 0.55F, 0.55F, Vec3.ZERO)
                .to(8, 20, aim(new Vec3(Math.cos(i * 2.1 + 2), 0.4, Math.sin(i * 2.1 + 2))), 0.55F, 0.55F, Vec3.ZERO);
        every(p, 1, 31, 1, t -> {
            LivingEntity attacker = p.getLastHurtByMob();
            if (spent[0] || attacker == null || !attacker.isAlive() || p.getLastHurtByMobTimestamp() <= since) return;
            spent[0] = true;
            Vec3 behind = attacker.position().subtract(Vec3.directionFromRotation(0, attacker.getYRot()).scale(1.6));
            Vfx.flare(p, p.position().add(0, 1, 0), 3);
            Fx.tryTeleport(p, behind);
            Vec3 body = attacker.getBoundingBox().getCenter();
            cross(p, body, 8);
            Vfx.shockwave(p, attacker.position(), 4, 5);
            Fx.hurt(p, attacker, 24);
            Fx.sound(p, SoundEvents.LIGHTNING_BOLT_THUNDER, 2.0F);
        });
        return true;
    }

    /** Six spectral katanas circle you, then fly at your enemies one after another. */
    private static boolean phantomBlades(ServerPlayer p) {
        if (Fx.around(p, p.position(), 18).isEmpty()) return noTarget(p);
        Vec3 origin = p.position().add(0, 1.6, 0);
        Fx.sound(p, SoundEvents.EVOKER_CAST_SPELL, 1.5F);
        for (int i = 0; i < 6; i++) {
            int index = i;
            int launch = 20 + i * 4;
            Vfx.Sprite blade = Vfx.spawn(p, "amatsu_hizuki", origin, aim(new Vec3(0, 1, 0)), 0.1F, 0.1F, launch + 9);
            every(p, 2, launch, 2, t -> {
                double a = index * Math.PI / 3 + t * 0.2;
                Vec3 offset = p.position().add(0, 1.6, 0).subtract(origin)
                        .add(Math.cos(a) * 2.2, 0.3 * Math.sin(a * 2), Math.sin(a) * 2.2);
                blade.set(aim(new Vec3(0, 1, 0)), 0.5F, offset, 2);
            });
            Scheduler.after(p, launch, () -> {
                List<LivingEntity> targets = Fx.around(p, p.position(), 18);
                if (targets.isEmpty()) return;
                LivingEntity target = targets.get(index % targets.size());
                Vec3 body = target.getBoundingBox().getCenter();
                Vec3 offset = body.subtract(origin);
                blade.set(aim(body.subtract(p.getEyePosition())), 0.7F, offset, 3);
                Scheduler.after(p, 3, () -> {
                    Fx.hurt(p, target, 6);
                    cross(p, body, 3.5F);
                    Fx.sound(p, SoundEvents.PLAYER_ATTACK_SWEEP, 1.8F);
                });
            });
        }
        return true;
    }

    /** A dash-cut. One second later your afterimage repeats it, twice as hard. */
    private static boolean echoDraw(ServerPlayer p) {
        Vec3 from = p.position();
        Vec3 dir = Fx.flatLook(p);
        Vec3 to = from;
        for (double d = 0.5; d <= 10; d += 0.5) {
            Vec3 next = from.add(dir.scale(d));
            if (!p.serverLevel().noCollision(p, p.getBoundingBox().move(next.subtract(from)))) break;
            to = next;
        }
        if (to.equals(from)) return false;
        double length = to.distanceTo(from);
        Vec3 middle = from.add(to).scale(0.5).add(0, 1, 0);
        List<LivingEntity> caught = new ArrayList<>();
        for (double d = 0; d <= length; d++) {
            for (LivingEntity e : Fx.around(p, from.add(dir.scale(d)), 2.2)) if (!caught.contains(e)) caught.add(e);
        }
        caught.forEach(e -> Fx.hurt(p, e, 7));
        Fx.tryTeleport(p, to);
        Vfx.cut(p, middle, dir, (float) length + 2, 1.6F, 12);
        Vfx.spawn(p, "amatsu_hizuki", from.add(0, 1.1, 0), aim(dir), 0.6F, 0.6F, 22)
                .to(14, 5, aim(dir), 0.8F, 0.8F, dir.scale(length));
        Fx.sound(p, SoundEvents.ENDERMAN_TELEPORT, 1.6F);
        Scheduler.after(p, 20, () -> {
            Vfx.cut(p, middle, dir, (float) length + 4, 3.2F, 14);
            Vfx.cut(p, middle.add(0, 0.6, 0), dir.add(0, 0.15, 0).normalize(), (float) length + 2, 1, 14);
            caught.stream().filter(LivingEntity::isAlive).forEach(e -> {
                Fx.hurt(p, e, 14);
                cross(p, e.getBoundingBox().getCenter(), 4);
            });
            Fx.sound(p, SoundEvents.LIGHTNING_BOLT_THUNDER, 1.9F);
        });
        return true;
    }

    /** A breath of stillness, then one immense horizontal cut that lifts everything it touches. */
    private static boolean horizonCleave(ServerPlayer p) {
        float yaw = p.getYRot();
        Fx.sound(p, SoundEvents.BEACON_ACTIVATE, 2.0F);
        Vfx.spawn(p, "fx_streak", p.position().add(0, 1.1, 0), Vfx.flat(yaw, 0), 0.2F, 0.3F, 13)
                .to(2, 9, Vfx.flat(yaw, 0), 7, 0.5F, Vec3.ZERO);
        Scheduler.after(p, 12, () -> {
            Vec3 at = p.position().add(0, 1.1, 0);
            Vec3 ahead = Fx.flatLook(p);
            Vfx.spawn(p, "fx_crescent", at, Vfx.flat(p.getYRot(), 0), 4, 2, 14)
                    .to(2, 5, Vfx.flat(p.getYRot(), 0), 26, 18, ahead.scale(5))
                    .to(8, 4, Vfx.flat(p.getYRot(), 0), 30, 2, ahead.scale(8));
            for (LivingEntity e : Fx.around(p, p.position(), 14)) {
                Vec3 gap = e.position().subtract(p.position()).multiply(1, 0, 1).normalize();
                if (gap.dot(ahead) < 0.1) continue;
                Fx.hurt(p, e, 16);
                Fx.push(e, new Vec3(gap.x * 0.5, 0.9, gap.z * 0.5));
                cross(p, e.getBoundingBox().getCenter(), 3);
            }
            Fx.sound(p, SoundEvents.PLAYER_ATTACK_SWEEP, 0.5F);
            Fx.sound(p, SoundEvents.LIGHTNING_BOLT_THUNDER, 1.6F);
        });
        return true;
    }

    // ================================================================ tanto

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

    /** A thrown fang that leaps from enemy to enemy, hitting harder with every bounce. */
    private static boolean ricochetFang(ServerPlayer p) {
        LivingEntity first = Fx.aimed(p, 20);
        if (first == null) return noTarget(p);
        List<LivingEntity> chain = new ArrayList<>(List.of(first));
        while (chain.size() < 6) {
            Vec3 last = chain.get(chain.size() - 1).position();
            LivingEntity next = Fx.around(p, last, 9).stream().filter(e -> !chain.contains(e)).findFirst().orElse(null);
            if (next == null) break;
            chain.add(next);
        }
        Vec3 origin = p.getEyePosition().add(0, -0.3, 0);
        Vfx.Sprite fang = Vfx.spawn(p, "tsukikage_tanto", origin, aim(p.getLookAngle()), 0.7F, 0.7F, chain.size() * 4 + 6);
        Vec3 previous = origin;
        for (int i = 0; i < chain.size(); i++) {
            int index = i;
            LivingEntity target = chain.get(i);
            Vec3 body = target.getBoundingBox().getCenter();
            Vec3 start = previous;
            Scheduler.after(p, 2 + i * 4, () -> {
                fang.set(aim(body.subtract(start)), 0.8F, body.subtract(origin), 3);
                Vec3 gap = body.subtract(start);
                if (gap.lengthSqr() > 0.5) Vfx.cut(p, start.add(gap.scale(0.5)), gap.normalize(), (float) gap.length(), 0.5F, 12);
            });
            Scheduler.after(p, 5 + i * 4, () -> {
                Fx.hurt(p, target, 6 + index * 2);
                Vfx.flare(p, body, 2 + index * 0.3F);
                Fx.sound(p, SoundEvents.PLAYER_ATTACK_SWEEP, 1.4F + index * 0.1F);
            });
            previous = body;
        }
        return true;
    }

    /** A blooming ring of knives that flies out and snaps back, cutting both ways. */
    private static boolean lotusOfKnives(ServerPlayer p) {
        Vec3 origin = p.position().add(0, 1, 0);
        Vfx.circle(p, p.position(), 7, 30);
        Fx.sound(p, SoundEvents.PHANTOM_BITE, 1.6F);
        for (int i = 0; i < 12; i++) {
            double a = i * Math.PI / 6;
            Vec3 out = new Vec3(Math.cos(a), 0, Math.sin(a));
            Vfx.spawn(p, "tsukikage_tanto", origin, aim(out), 0.2F, 0.2F, 26)
                    .to(2, 7, aim(out), 0.65F, 0.65F, out.scale(7))
                    .to(12, 8, aim(out.scale(-1)), 0.65F, 0.65F, Vec3.ZERO);
        }
        for (int wave : new int[] {6, 17}) {
            Scheduler.after(p, wave, () -> {
                Vfx.shockwave(p, origin.add(0, -1, 0), 7, 5);
                Fx.around(p, origin, 7.5).forEach(e -> {
                    Fx.hurt(p, e, 7);
                    cross(p, e.getBoundingBox().getCenter(), 2.5F);
                });
                Fx.sound(p, SoundEvents.PLAYER_ATTACK_SWEEP, 1.5F);
            });
        }
        return true;
    }

    /** First cast plants a blade where you look. Cast again within 6 seconds to step to it. */
    private static boolean shadowAnchor(ServerPlayer p) {
        Anchor anchor = ANCHORS.remove(p.getUUID());
        int now = p.server.getTickCount();
        if (anchor != null && anchor.server() == p.server && anchor.expires() >= now) {
            Vec3 from = p.position();
            if (!Fx.tryTeleport(p, anchor.spot())) return false;
            Vec3 gap = anchor.spot().subtract(from);
            if (gap.lengthSqr() > 0.5) Vfx.cut(p, from.add(gap.scale(0.5)).add(0, 1, 0), gap.normalize(), (float) gap.length(), 1.2F, 12);
            Vfx.shockwave(p, anchor.spot(), 4.5F, 6);
            Vfx.flare(p, anchor.spot().add(0, 1, 0), 5);
            Fx.around(p, anchor.spot(), 4.5).forEach(e -> Fx.hurt(p, e, 12));
            Fx.sound(p, SoundEvents.ENDERMAN_TELEPORT, 1.9F);
            Scheduler.startCooldown(p, "shadow_anchor_used", 160);
            return true;
        }
        if (Scheduler.cooldownLeft(p, "shadow_anchor_used") > 0) return false;
        Vec3 look = lookPoint(p, 24).subtract(p.getLookAngle().scale(0.6));
        ANCHORS.put(p.getUUID(), new Anchor(look, now + 120, p.server));
        Vfx.circle(p, look, 1.4F, 120);
        Vfx.spawn(p, "tsukikage_tanto", p.getEyePosition(), aim(new Vec3(0, -1, 0)), 0.7F, 0.7F, 120)
                .to(2, 4, aim(new Vec3(0, -1, 0)), 0.8F, 0.8F, look.add(0, 1, 0).subtract(p.getEyePosition()));
        Fx.sound(p, SoundEvents.AMETHYST_BLOCK_CHIME, 1.2F);
        // the short cooldown after planting lets the second cast follow quickly
        return true;
    }

    /** Appear behind your prey. Anything below 35% health (up to 100 max health) is executed. */
    private static boolean execution(ServerPlayer p) {
        LivingEntity target = Fx.aimed(p, 16);
        if (target == null) return noTarget(p);
        Vec3 behind = target.position().subtract(Vec3.directionFromRotation(0, target.getYRot()).scale(1.4));
        Vfx.flare(p, p.position().add(0, 1, 0), 2.5F);
        Fx.effect(p, MobEffects.INVISIBILITY, 40, 0);
        if (!Fx.tryTeleport(p, behind)) Fx.tryTeleport(p, target.position());
        Vec3 body = target.getBoundingBox().getCenter();
        Vfx.spawn(p, "tsukikage_tanto", body.add(0, 3.5, 0), aim(new Vec3(0, -1, 0)), 0.3F, 0.3F, 16)
                .to(2, 5, aim(new Vec3(0, -1, 0)), 1.8F, 1.8F, Vec3.ZERO)
                .to(8, 3, aim(new Vec3(0, -1, 0)), 1.8F, 1.8F, new Vec3(0, -3, 0));
        Scheduler.after(p, 10, () -> {
            if (!target.isAlive()) return;
            boolean finish = target.getMaxHealth() <= 100 && target.getHealth() < target.getMaxHealth() * 0.35F;
            cross(p, body, finish ? 9 : 5);
            if (finish) Vfx.moon(p, body.add(0, 3, 0), p.getYRot(), 2.5F, 24);
            Vfx.shockwave(p, target.position(), 3, 5);
            Fx.hurt(p, target, finish ? 1000 : 14);
            Fx.sound(p, SoundEvents.ANVIL_LAND, 1.8F);
        });
        return true;
    }

    // ================================================================ spear

    /** Spears of the moon fall on the spot you are looking at. */
    private static boolean spearRain(ServerPlayer p) {
        Vec3 centre = lookPoint(p, 24);
        Vfx.circle(p, centre, 7, 62);
        Vfx.moon(p, centre.add(0, 13, 0), p.getYRot(), 5, 62);
        Fx.sound(p, SoundEvents.BEACON_ACTIVATE, 1.9F);
        Vec3 down = new Vec3(0, -1, 0);
        for (int i = 0; i < 16; i++) {
            double a = i * 2.4;
            double r = 0.38 * i;
            Vec3 spot = centre.add(Math.cos(a) * r, 0, Math.sin(a) * r);
            Scheduler.after(p, 8 + i * 3, () -> Vfx.spawn(p, "gekko_yari", spot.add(0, 12, 0), aim(down), 1, 1, 22)
                    .to(2, 4, aim(down), 1.2F, 1.2F, new Vec3(0, -11, 0))
                    .to(16, 5, aim(down), 0.05F, 0.05F, new Vec3(0, -12, 0)));
            Scheduler.after(p, 14 + i * 3, () -> {
                Vfx.shockwave(p, spot, 2.4F, 5);
                Vfx.flare(p, spot.add(0, 0.4, 0), 2.5F);
                Fx.around(p, spot, 2.4).forEach(e -> Fx.hurt(p, e, 8));
                Fx.sound(p, SoundEvents.ANVIL_LAND, 1.7F);
            });
        }
        return true;
    }

    /** Hurl a great spear that pierces everything and bursts where it lands. */
    private static boolean moonJavelin(ServerPlayer p) {
        Vec3 eye = p.getEyePosition().add(0, -0.3, 0);
        Vec3 end = lookPoint(p, 28);
        Vec3 flight = end.subtract(eye);
        Vec3 dir = flight.normalize();
        int ticks = Math.max(3, (int) (flight.length() / 3.5));
        Vfx.spawn(p, "gekko_yari", eye.add(dir), aim(dir), 1.3F, 1.3F, ticks + 10)
                .to(2, ticks, aim(dir), 1.5F, 1.5F, flight.subtract(dir.scale(2.5)));
        Vfx.flare(p, eye.add(dir.scale(1.5)), 2);
        Fx.sound(p, SoundEvents.BLAZE_SHOOT, 1.6F);
        Set<UUID> hit = new HashSet<>();
        every(p, 2, ticks + 2, 1, t -> {
            Vec3 at = eye.add(flight.scale((double) (t - 1) / ticks));
            Vfx.cut(p, at.subtract(dir.scale(1.5)), dir, 5, 0.8F, 9);
            Fx.around(p, at.add(0, -1, 0), 2.4).forEach(e -> {
                if (hit.add(e.getUUID())) Fx.hurt(p, e, 11);
            });
        });
        Scheduler.after(p, ticks + 3, () -> {
            Vfx.flare(p, end, 7);
            Vfx.shockwave(p, end.add(0, -0.5, 0), 5, 6);
            Fx.around(p, end, 5).forEach(e -> Fx.hurt(p, e, 9));
            Fx.sound(p, SoundEvents.LIGHTNING_BOLT_THUNDER, 1.8F);
        });
        return true;
    }

    /** Leap high, then plunge spear-first onto the place you were looking at. */
    private static boolean dragoonDive(ServerPlayer p) {
        Vec3 goal = lookPoint(p, 20);
        Vec3 gap = goal.subtract(p.position()).multiply(1, 0, 1);
        Fx.softLanding(p, 80);
        Fx.push(p, new Vec3(gap.x * 0.07, 1.25, gap.z * 0.07));
        Vfx.shockwave(p, p.position(), 3, 6);
        Vfx.circle(p, goal, 4.5F, 30);
        Fx.sound(p, SoundEvents.ENDERMAN_TELEPORT, 0.7F);
        Scheduler.after(p, 12, () -> {
            Vec3 dive = goal.subtract(p.position()).normalize();
            Fx.push(p, dive.scale(2.2));
            Vfx.spawn(p, "gekko_yari", p.position().add(0, 1, 0), aim(dive), 1.4F, 1.4F, 12)
                    .to(2, 6, aim(dive), 1.8F, 1.8F, goal.subtract(p.position()));
            Vfx.cut(p, p.position().add(goal).scale(0.5), dive, (float) goal.distanceTo(p.position()), 1.8F, 12);
        });
        Scheduler.after(p, 20, () -> {
            Vfx.shockwave(p, goal, 6, 6);
            Vfx.flare(p, goal.add(0, 0.8, 0), 8);
            for (LivingEntity e : Fx.around(p, goal, 5.5)) {
                Fx.hurt(p, e, 18);
                Fx.push(e, new Vec3(0, 0.8, 0));
            }
            Fx.sound(p, SoundEvents.LIGHTNING_BOLT_THUNDER, 1.4F);
        });
        return true;
    }

    /** Your spear whirls around you, cutting foes and knocking arrows out of the air. */
    private static boolean spearCyclone(ServerPlayer p) {
        Vec3 origin = p.position().add(0, 1, 0);
        List<Vfx.Sprite> spears = new ArrayList<>();
        for (int i = 0; i < 3; i++) spears.add(Vfx.spawn(p, "gekko_yari", origin, Vfx.spin(0), 0.2F, 0.2F, 66));
        every(p, 2, 62, 2, t -> {
            Vec3 moved = p.position().add(0, 1, 0).subtract(origin);
            for (int i = 0; i < 3; i++) {
                float a = t * 0.45F + i * 2 * PI / 3;
                Vec3 out = new Vec3(Math.cos(a), 0, Math.sin(a));
                spears.get(i).set(aim(out), 1.1F, moved.add(out.scale(2.6)), 2);
            }
            destroyProjectiles(p, p.position().add(0, 1, 0), 5);
        });
        every(p, 4, 62, 8, t -> {
            Vfx.arc(p, p.position().add(0, 1, 0), t * 25, 0, 9);
            Fx.around(p, p.position(), 5).forEach(e -> {
                Fx.hurt(p, e, 4);
                e.knockback(0.4, p.getX() - e.getX(), p.getZ() - e.getZ());
                e.hurtMarked = true;
            });
            Fx.sound(p, SoundEvents.PLAYER_ATTACK_SWEEP, 0.8F);
        });
        return true;
    }

    /** Spears erupt from the ground in a widening path ahead of you. */
    private static boolean impalingPath(ServerPlayer p) {
        Vec3 start = p.position();
        Vec3 dir = Fx.flatLook(p);
        Vec3 side = dir.cross(new Vec3(0, 1, 0));
        Vec3 up = new Vec3(0, 1, 0);
        Set<UUID> hit = new HashSet<>();
        for (int row = 1; row <= 6; row++) {
            int index = row;
            Scheduler.after(p, row * 2, () -> {
                int width = index / 3;
                for (int s = -width; s <= width; s++) {
                    Vec3 spot = start.add(dir.scale(index * 2.2)).add(side.scale(s * 1.8));
                    Vfx.spawn(p, "gekko_yari", spot.add(0, -2, 0), aim(up), 0.8F, 0.8F, 20)
                            .to(2, 2, aim(up), 1, 1, new Vec3(0, 2.6, 0))
                            .to(12, 6, aim(up), 0.6F, 0.6F, new Vec3(0, -0.5, 0));
                    Vfx.shockwave(p, spot, 1.4F, 4);
                    for (LivingEntity e : Fx.around(p, spot, 1.8)) {
                        if (!hit.add(e.getUUID())) continue;
                        Fx.hurt(p, e, 12);
                        Fx.push(e, new Vec3(0, 0.9, 0));
                    }
                }
                Fx.sound(p, SoundEvents.ANVIL_LAND, 0.7F + index * 0.15F);
            });
        }
        return true;
    }

    // ================================================================ scythe

    /** An expanding dirge. Wounded enemies (below 35% health) take triple damage. */
    private static boolean crimsonRequiem(ServerPlayer p) {
        Vec3 centre = p.position();
        Set<UUID> hit = new HashSet<>();
        Vfx.circle(p, centre, 10, 48);
        Vfx.moon(p, centre.add(0, 10, 0), p.getYRot(), 7, 48);
        Fx.sound(p, SoundEvents.WITHER_SHOOT, 0.7F);
        for (int i = 0; i < 6; i++) {
            double a = i * Math.PI / 3;
            Vec3 spot = centre.add(Math.cos(a) * 7, 2.5, Math.sin(a) * 7);
            float size = 1.6F;
            float inward = (float) (a * 180 / Math.PI) + 180;  // blades hook towards the centre
            Vfx.spawn(p, "shingetsu_scythe", spot, Vfx.upright(inward, 0), 0.1F, 0.1F, 40)
                    .to(2, 8, Vfx.upright(inward, 0), size, size, Vec3.ZERO)
                    .to(16, 6, Vfx.upright(inward, -2.4F), size, size, centre.add(0, 1, 0).subtract(spot).scale(0.7))
                    .to(30, 6, Vfx.upright(inward, -4), 0.05F, 0.05F, centre.add(0, 1, 0).subtract(spot));
        }
        for (int r = 1; r <= 10; r++) {
            int radius = r;
            Scheduler.after(p, r * 2, () -> {
                for (LivingEntity e : Fx.around(p, centre, radius)) {
                    if (!hit.add(e.getUUID())) continue;
                    cross(p, e.getBoundingBox().getCenter(), 4);
                    Fx.hurt(p, e, e.getHealth() < e.getMaxHealth() * 0.35F ? 30 : 10);
                }
            });
        }
        Scheduler.after(p, 2, () -> Vfx.shockwave(p, centre, 10, 18));
        Scheduler.after(p, 22, () -> {
            Vfx.flare(p, centre.add(0, 1.5, 0), 12);
            Vfx.shockwave(p, centre.add(0, 0.8, 0), 9, 8);
            Fx.sound(p, SoundEvents.LIGHTNING_BOLT_THUNDER, 1.4F);
        });
        return true;
    }

    /** Throw your scythe spinning. It flies out, returns, and feeds you for every cut. */
    private static boolean reapingOrbit(ServerPlayer p) {
        Vec3 origin = p.position().add(0, 1.1, 0);
        Vec3 dir = Fx.flatLook(p);
        Vec3 side = dir.cross(new Vec3(0, 1, 0));
        Vfx.Sprite scythe = Vfx.spawn(p, "shingetsu_scythe", origin, Vfx.spin(0), 1.3F, 1.3F, 36);
        Set<String> hit = new HashSet<>();
        every(p, 2, 34, 2, t -> {
            double progress = t / 32.0;
            Vec3 at = origin.add(dir.scale(Math.sin(progress * Math.PI) * 12)).add(side.scale(Math.sin(progress * 2 * Math.PI) * 4))
                    .add(p.position().add(0, 1.1, 0).subtract(origin).scale(progress));
            scythe.set(Vfx.spin(t * 0.9F), 1.3F, at.subtract(origin), 2);
            Vfx.arc(p, at, t * 52, 0, 3.5F);
            int leg = progress < 0.5 ? 0 : 1;
            Fx.around(p, at.add(0, -1, 0), 2.6).forEach(e -> {
                if (!hit.add(e.getUUID().toString() + leg)) return;
                Fx.hurt(p, e, 9);
                p.heal(1.5F);
            });
            if (t % 6 == 2) Fx.sound(p, SoundEvents.PLAYER_ATTACK_SWEEP, 0.7F);
        });
        return true;
    }

    /** Spectral chains drag your enemies into one knot, then sever it. */
    private static boolean soulChains(ServerPlayer p) {
        Vec3 centre = lookPoint(p, 12);
        List<LivingEntity> caught = Fx.around(p, centre, 9);
        if (caught.isEmpty()) return noTarget(p);
        Vfx.circle(p, centre, 4, 34);
        Fx.sound(p, SoundEvents.WITHER_SHOOT, 0.5F);
        every(p, 1, 24, 3, t -> caught.stream().filter(LivingEntity::isAlive).forEach(e -> {
            Vec3 gap = e.getBoundingBox().getCenter().subtract(centre.add(0, 1, 0));
            if (gap.lengthSqr() > 0.4) Vfx.cut(p, centre.add(0, 1, 0).add(gap.scale(0.5)), gap.normalize(), (float) gap.length(), 0.35F, 8);
            Fx.push(e, centre.subtract(e.position()).scale(0.22));
        }));
        Scheduler.after(p, 26, () -> {
            Vfx.arc(p, centre.add(0, 1, 0), p.getYRot(), 0.3F, 10);
            Vfx.arc(p, centre.add(0, 1, 0), p.getYRot() + 180, -0.3F, 10);
            Vfx.flare(p, centre.add(0, 1, 0), 6);
            caught.stream().filter(LivingEntity::isAlive).forEach(e -> Fx.hurt(p, e, 10 + caught.size() * 2));
            Fx.sound(p, SoundEvents.ANVIL_LAND, 1.4F);
        });
        return true;
    }

    /** Become a wraith for five seconds: swift, untouchable, draining all you pass through. */
    private static boolean wraithWalk(ServerPlayer p) {
        Fx.effect(p, MobEffects.INVISIBILITY, 100, 0);
        Fx.effect(p, MobEffects.DAMAGE_RESISTANCE, 100, 4);
        Fx.effect(p, MobEffects.MOVEMENT_SPEED, 100, 3);
        Fx.effect(p, MobEffects.SLOW_FALLING, 100, 0);
        Vfx.flare(p, p.position().add(0, 1, 0), 4);
        Fx.sound(p, SoundEvents.PHANTOM_BITE, 0.5F);
        every(p, 1, 100, 3, t -> {
            Vec3 at = p.position().add(0, 1, 0);
            Vfx.spawn(p, "fx_crescent", at, Vfx.upright(p.getYRot(), t * 0.5F), 1.8F, 1.8F, 9)
                    .to(2, 6, Vfx.upright(p.getYRot(), t * 0.5F + 1.5F), 0.1F, 0.1F, Vec3.ZERO);
            if (t % 9 == 1) Fx.around(p, p.position(), 2.5).forEach(e -> {
                Fx.hurt(p, e, 5);
                p.heal(1);
                cross(p, e.getBoundingBox().getCenter(), 2.5F);
            });
        });
        return true;
    }

    /** A colossal scythe swings down from the sky onto your target. */
    private static boolean guillotine(ServerPlayer p) {
        LivingEntity target = Fx.aimed(p, 18);
        if (target == null) return noTarget(p);
        // placed so the blade tip finishes in the target
        Vec3 at = target.position().add(0, 5.2, 0).subtract(Fx.flatLook(p));
        float yaw = p.getYRot() + 90;  // blade faces away from the caster
        Vfx.circle(p, target.position(), 3, 28);
        Vfx.spawn(p, "shingetsu_scythe", at, Vfx.upright(yaw, 0.3F), 0.3F, 0.3F, 26)
                .to(2, 7, Vfx.upright(yaw, 0.9F), 3.2F, 3.2F, new Vec3(0, 0.8, 0))
                .to(12, 3, Vfx.upright(yaw, -1.75F), 3.2F, 3.2F, Vec3.ZERO)
                .to(20, 4, Vfx.upright(yaw, -1.85F), 0.05F, 0.05F, new Vec3(0, -2, 0));
        Fx.sound(p, SoundEvents.BEACON_ACTIVATE, 0.7F);
        Scheduler.after(p, 14, () -> {
            Vec3 body = target.getBoundingBox().getCenter();
            Vfx.cut(p, body, new Vec3(0, 1, 0), 9, 2.5F, 12);
            Vfx.shockwave(p, target.position(), 4, 5);
            Vfx.flare(p, body, 5);
            Fx.around(p, target.position(), 3.5).forEach(e -> Fx.hurt(p, e, e == target ? 26 : 10));
            Fx.sound(p, SoundEvents.ANVIL_LAND, 0.8F);
        });
        return true;
    }

    // ================================================================ maul

    /** A great moon hangs over you, then slowly, terribly, comes down. */
    private static boolean totalEclipse(ServerPlayer p) {
        Vec3 centre = p.position();
        float yaw = p.getYRot();
        Fx.effect(p, MobEffects.DAMAGE_RESISTANCE, 90, 4);
        Vfx.circle(p, centre, 12, 84);
        Fx.sound(p, SoundEvents.BEACON_ACTIVATE, 0.5F);
        Vec3 sky = new Vec3(0, 20, 0);
        Vfx.Sprite moon = Vfx.spawn(p, "fx_moon", centre.add(sky), Vfx.turned(0), 0.5F, 0.5F, 84);
        Vfx.Sprite halo = Vfx.spawn(p, "fx_halo", centre.add(sky), Vfx.upright(yaw, 0), 0.5F, 0.5F, 70).faceCamera();
        moon.to(2, 20, Vfx.turned(1), 11, 11, Vec3.ZERO)
                .to(24, 30, Vfx.turned(2.6F), 12, 12, new Vec3(0, -18, 0))
                .to(56, 6, Vfx.turned(3), 16, 16, new Vec3(0, -20, 0))
                .to(64, 16, Vfx.turned(4), 0.1F, 0.1F, new Vec3(0, -20, 0));
        halo.to(2, 20, Vfx.upright(yaw, 0), 22, 22, Vec3.ZERO)
                .to(24, 30, Vfx.upright(yaw, 0), 24, 24, new Vec3(0, -18, 0))
                .to(56, 10, Vfx.upright(yaw, 0), 34, 34, new Vec3(0, -20, 0))
                .to(67, 3, Vfx.upright(yaw, 0), 0.1F, 0.1F, new Vec3(0, -20, 0));
        // enemies are drawn under the falling moon
        every(p, 6, 54, 4, t -> Fx.around(p, centre, 12).forEach(e ->
                Fx.push(e, centre.subtract(e.position()).multiply(0.07, 0, 0.07).add(0, -0.2, 0))));
        every(p, 24, 54, 6, t -> {
            Vfx.shockwave(p, centre, 12, 6);
            Fx.sound(p, SoundEvents.AMETHYST_BLOCK_CHIME, 0.5F);
        });
        Scheduler.after(p, 55, () -> {
            Vfx.shockwave(p, centre, 14, 8);
            Vfx.shockwave(p, centre.add(0, 1.5, 0), 10, 12);
            Vfx.flare(p, centre.add(0, 3, 0), 24);
            for (int i = 0; i < 8; i++) {
                double a = i * Math.PI / 4;
                Vfx.cut(p, centre.add(Math.cos(a) * 8, 5, Math.sin(a) * 8), new Vec3(0, 1, 0), 14, 2.2F, 22);
            }
            for (LivingEntity e : Fx.around(p, centre, 12)) {
                Fx.hurt(p, e, 40);
                Fx.push(e, new Vec3(0, 1, 0));
            }
            Fx.sound(p, SoundEvents.LIGHTNING_BOLT_THUNDER, 0.5F);
            Fx.sound(p, SoundEvents.ANVIL_LAND, 0.5F);
        });
        return true;
    }

    /** A giant phantom maul falls in front of you. */
    private static boolean titanSwing(ServerPlayer p) {
        Vec3 dir = Fx.flatLook(p);
        Vec3 pivot = p.position().add(0, 2, 0);
        Vec3 impact = p.position().add(dir.scale(5));
        Vfx.Sprite maul = Vfx.spawn(p, "kaiki_maul", pivot, aim(new Vec3(0, 1, 0).subtract(dir)), 0.4F, 0.4F, 24);
        maul.to(2, 6, aim(new Vec3(0, 1, 0).subtract(dir.scale(0.5))), 2.8F, 2.8F, new Vec3(0, 2, 0))
                .to(10, 3, aim(dir.add(0, -0.3, 0)), 2.8F, 2.8F, dir.scale(1.5))
                .to(18, 4, aim(dir.add(0, -0.3, 0)), 0.05F, 0.05F, dir.scale(3));
        Fx.sound(p, SoundEvents.BEACON_ACTIVATE, 0.6F);
        Scheduler.after(p, 12, () -> {
            Vfx.shockwave(p, impact, 6, 6);
            Vfx.circle(p, impact, 4, 22);
            Vfx.flare(p, impact.add(0, 1, 0), 7);
            for (LivingEntity e : Fx.around(p, impact, 5)) {
                Fx.hurt(p, e, 20);
                e.knockback(1.8, impact.x - e.getX(), impact.z - e.getZ());
                e.hurtMarked = true;
            }
            Fx.sound(p, SoundEvents.ANVIL_LAND, 0.5F);
        });
        return true;
    }

    /** Three small moons orbit you and burst on whatever comes close. */
    private static boolean orbitingMoons(ServerPlayer p) {
        Vec3 origin = p.position().add(0, 1.2, 0);
        List<Vfx.Sprite> moons = new ArrayList<>();
        for (int i = 0; i < 3; i++) moons.add(Vfx.spawn(p, "fx_moon", origin, Vfx.turned(0), 0.1F, 0.1F, 204));
        boolean[] used = new boolean[3];
        Fx.sound(p, SoundEvents.EVOKER_CAST_SPELL, 0.8F);
        every(p, 2, 202, 2, t -> {
            for (int i = 0; i < 3; i++) {
                if (used[i]) continue;
                double a = t * 0.18 + i * 2 * Math.PI / 3;
                Vec3 at = p.position().add(Math.cos(a) * 3, 1.2, Math.sin(a) * 3);
                moons.get(i).set(Vfx.turned(t * 0.2F), 1.1F, at.subtract(origin), 2);
                List<LivingEntity> near = Fx.around(p, at.add(0, -1, 0), 1.8);
                if (near.isEmpty()) continue;
                used[i] = true;
                moons.get(i).set(Vfx.turned(t * 0.2F), 0.05F, at.subtract(origin), 3);
                Vfx.flare(p, at, 6);
                Vfx.shockwave(p, at.add(0, -1, 0), 3.5F, 5);
                Fx.around(p, at, 3.5).forEach(e -> Fx.hurt(p, e, 14));
                Fx.sound(p, SoundEvents.LIGHTNING_BOLT_THUNDER, 2.0F);
            }
        });
        return true;
    }

    /** Gravity turns over: enemies float helplessly, then are hurled into the earth. */
    private static boolean gravityReversal(ServerPlayer p) {
        Vec3 centre = p.position();
        List<LivingEntity> caught = Fx.around(p, centre, 8);
        if (caught.isEmpty()) return noTarget(p);
        Vfx.circle(p, centre, 8, 52);
        Fx.sound(p, SoundEvents.BEACON_ACTIVATE, 1.4F);
        caught.forEach(e -> Fx.push(e, new Vec3(0, 0.8, 0)));
        every(p, 8, 32, 2, t -> caught.stream().filter(LivingEntity::isAlive).forEach(e -> {
            Fx.push(e, new Vec3(0, 0.05, 0));
            if (t % 8 == 0) Vfx.spawn(p, "fx_ring", e.position(), Vfx.spin(0), 2.4F, 2.4F, 10)
                    .to(2, 7, Vfx.spin(0), 0.2F, 0.2F, new Vec3(0, 2.5, 0));
        }));
        Scheduler.after(p, 34, () -> caught.stream().filter(LivingEntity::isAlive).forEach(e -> {
            Fx.push(e, new Vec3(0, -2.5, 0));
            Vfx.cut(p, e.position().add(0, 2, 0), new Vec3(0, 1, 0), 6, 1.5F, 12);
        }));
        Scheduler.after(p, 40, () -> {
            caught.stream().filter(LivingEntity::isAlive).forEach(e -> {
                Fx.hurt(p, e, 18);
                Vfx.shockwave(p, e.position(), 3, 5);
                Vfx.flare(p, e.position().add(0, 0.5, 0), 3);
            });
            Fx.sound(p, SoundEvents.ANVIL_LAND, 0.6F);
        });
        return true;
    }

    /** A ward of crescents that shields you, repels foes and breaks projectiles for six seconds. */
    private static boolean lunarBastion(ServerPlayer p) {
        Fx.effect(p, MobEffects.ABSORPTION, 240, 3);
        Fx.effect(p, MobEffects.DAMAGE_RESISTANCE, 120, 1);
        Fx.sound(p, SoundEvents.TOTEM_USE, 1.3F);
        Vec3 origin = p.position().add(0, 1.2, 0);
        List<Vfx.Sprite> walls = new ArrayList<>();
        for (int i = 0; i < 6; i++) walls.add(Vfx.spawn(p, "fx_crescent", origin, Vfx.upright(i * 60, 0), 0.2F, 0.2F, 124));
        every(p, 2, 120, 2, t -> {
            Vec3 moved = p.position().add(0, 1.2, 0).subtract(origin);
            for (int i = 0; i < 6; i++) {
                float yaw = i * 60 + t * 5;
                walls.get(i).set(Vfx.upright(yaw, 0), t > 112 ? 0.1F : 3, moved.add(Vec3.directionFromRotation(0, yaw).scale(3.5)), 2);
            }
            destroyProjectiles(p, p.position().add(0, 1, 0), 4.5);
            Fx.around(p, p.position(), 3.8).forEach(e -> {
                e.knockback(0.9, p.getX() - e.getX(), p.getZ() - e.getZ());
                e.hurtMarked = true;
            });
        });
        every(p, 2, 120, 20, t -> Vfx.circle(p, p.position(), 3.8F, 22));
        return true;
    }
}
