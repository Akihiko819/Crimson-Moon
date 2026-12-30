package com.crimsonmoon;

import net.minecraft.core.Holder;
import net.minecraft.core.particles.DustParticleOptions;
import net.minecraft.core.particles.ParticleOptions;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.effect.MobEffect;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.OwnableEntity;
import net.minecraft.world.entity.decoration.ArmorStand;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import org.joml.Vector3f;

import java.util.Comparator;
import java.util.List;

/** Targeting, damage, movement and particle helpers. */
final class Fx {
    static final ParticleOptions CRIMSON = new DustParticleOptions(new Vector3f(0.85F, 0.05F, 0.10F), 1.4F);
    static final ParticleOptions BLOOD = new DustParticleOptions(new Vector3f(0.40F, 0.00F, 0.04F), 2.0F);
    static final ParticleOptions MOONLIGHT = new DustParticleOptions(new Vector3f(1.00F, 0.82F, 0.78F), 1.0F);

    private Fx() {}

    static boolean isEnemy(ServerPlayer caster, LivingEntity e) {
        if (e == caster || !e.isAlive() || e.isSpectator() || e instanceof ArmorStand || caster.isAlliedTo(e)) return false;
        if (e instanceof Player other && (other.isCreative() || !caster.canHarmPlayer(other))) return false;
        return !(e instanceof OwnableEntity pet && caster.getUUID().equals(pet.getOwnerUUID()));
    }

    static List<LivingEntity> around(ServerPlayer caster, Vec3 centre, double radius) {
        AABB area = new AABB(centre, centre).inflate(radius);
        return caster.serverLevel().getEntitiesOfClass(LivingEntity.class, area,
                e -> isEnemy(caster, e) && e.position().distanceToSqr(centre) <= radius * radius);
    }

    /** The enemy closest to the crosshair, or null. */
    static LivingEntity aimed(ServerPlayer caster, double range) {
        Vec3 eye = caster.getEyePosition();
        Vec3 look = caster.getLookAngle();
        return around(caster, caster.position(), range).stream()
                .filter(e -> caster.hasLineOfSight(e)
                        && e.getBoundingBox().getCenter().subtract(eye).normalize().dot(look) > 0.9)
                .max(Comparator.comparingDouble(e -> e.getBoundingBox().getCenter().subtract(eye).normalize().dot(look)))
                .orElse(null);
    }

    static void hurt(ServerPlayer caster, LivingEntity target, float amount) {
        target.invulnerableTime = 0;
        target.hurt(caster.damageSources().playerAttack(caster), amount);
    }

    static void effect(LivingEntity target, Holder<MobEffect> effect, int ticks, int level) {
        target.addEffect(new MobEffectInstance(effect, ticks, level));
    }

    static void push(LivingEntity target, Vec3 velocity) {
        target.setDeltaMovement(velocity);
        target.hurtMarked = true;
    }

    static Vec3 flatLook(ServerPlayer player) {
        return Vec3.directionFromRotation(0, player.getYRot());
    }

    /** Moves the player only if there is room there. */
    static boolean tryTeleport(ServerPlayer player, Vec3 to) {
        AABB box = player.getBoundingBox().move(to.subtract(player.position()));
        if (!player.serverLevel().noCollision(player, box)) return false;
        player.teleportTo(to.x, to.y, to.z);
        return true;
    }

    /** Cancels fall damage for a while after a leap. */
    static void softLanding(ServerPlayer player, int ticks) {
        for (int t = 1; t <= ticks; t++) Scheduler.after(player, t, player::resetFallDistance);
    }

    static void burst(ServerPlayer caster, ParticleOptions particle, Vec3 at, int count, double spread) {
        caster.serverLevel().sendParticles(particle, at.x, at.y, at.z, count, spread, spread, spread, 0.02);
    }

    static void ring(ServerPlayer caster, ParticleOptions particle, Vec3 centre, double radius) {
        int points = (int) (radius * 14) + 8;
        for (int i = 0; i < points; i++) {
            double a = Math.PI * 2 * i / points;
            burst(caster, particle, centre.add(Math.cos(a) * radius, 0.2, Math.sin(a) * radius), 1, 0.05);
        }
    }

    static void line(ServerPlayer caster, ParticleOptions particle, Vec3 from, Vec3 to) {
        Vec3 step = to.subtract(from);
        int points = (int) (step.length() * 4) + 1;
        for (int i = 0; i <= points; i++) burst(caster, particle, from.add(step.scale((double) i / points)), 1, 0.02);
    }

    static void sound(ServerPlayer caster, SoundEvent sound, float pitch) {
        caster.serverLevel().playSound(null, caster.getX(), caster.getY(), caster.getZ(), sound, SoundSource.PLAYERS, 1.0F, pitch);
    }
}
