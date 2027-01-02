package com.vigilmod;

import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.DifficultyInstance;
import net.minecraft.world.entity.MobSpawnType;
import net.minecraft.world.entity.SpawnGroupData;
import net.minecraft.world.level.ServerLevelAccessor;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.protocol.game.ClientboundStopSoundPacket;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.ai.goal.FloatGoal;
import net.minecraft.world.entity.ai.navigation.PathNavigation;
import net.minecraft.world.entity.ai.navigation.WallClimberNavigation;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.monster.Monster;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.network.PacketDistributor;
import software.bernie.geckolib.animatable.GeoEntity;
import software.bernie.geckolib.core.animatable.instance.AnimatableInstanceCache;
import software.bernie.geckolib.core.animation.AnimatableManager;
import software.bernie.geckolib.core.animation.AnimationController;
import software.bernie.geckolib.core.animation.RawAnimation;
import software.bernie.geckolib.core.object.PlayState;
import software.bernie.geckolib.util.GeckoLibUtil;

import java.util.UUID;

public class VigilEntity extends Monster implements GeoEntity {
    public enum Mode { WATCH, WINDOW, SCARE, HUNT, IDLE }

    private static final EntityDataAccessor<Integer> MODE = SynchedEntityData.defineId(VigilEntity.class, EntityDataSerializers.INT);
    private static final EntityDataAccessor<Boolean> CRAWLING = SynchedEntityData.defineId(VigilEntity.class, EntityDataSerializers.BOOLEAN);
    private static final EntityDataAccessor<Boolean> RUNNING = SynchedEntityData.defineId(VigilEntity.class, EntityDataSerializers.BOOLEAN);

    private static final EntityDataAccessor<Boolean> CLIMBING = SynchedEntityData.defineId(VigilEntity.class, EntityDataSerializers.BOOLEAN);

    private final Breaker breaker = new Breaker(this);
    private final AnimatableInstanceCache cache = GeckoLibUtil.createInstanceCache(this);
    private UUID victim;
    private int age, seen, attackDelay, lost, stuck, leaving = -1;

    public VigilEntity(EntityType<? extends VigilEntity> type, Level level) {
        super(type, level);
        setMaxUpStep(1.0F);
    }

    public static AttributeSupplier.Builder attributes() {
        return Monster.createMonsterAttributes()
                .add(Attributes.MAX_HEALTH, 100).add(Attributes.MOVEMENT_SPEED, 0.30)
                .add(Attributes.ATTACK_DAMAGE, 8).add(Attributes.FOLLOW_RANGE, 64)
                .add(Attributes.KNOCKBACK_RESISTANCE, 1);
    }

    @Override
    protected void registerGoals() {
        goalSelector.addGoal(0, new FloatGoal(this));
    }

    @Override
    protected void defineSynchedData() {
        super.defineSynchedData();
        entityData.define(MODE, 0);
        entityData.define(CRAWLING, false);
        entityData.define(RUNNING, false);
        entityData.define(CLIMBING, false);
    }

    @Override
    protected PathNavigation createNavigation(Level level) {
        WallClimberNavigation nav = new WallClimberNavigation(this, level);
        nav.setCanOpenDoors(true);  // plan paths through doors, then break them down
        nav.setCanPassDoors(true);
        return nav;
    }

    // ---- nothing holds it ----
    @Override public boolean onClimbable() { return entityData.get(CLIMBING); }
    @Override protected boolean canRide(Entity vehicle) { return false; }  // boats and minecarts can't scoop it up
    @Override public void makeStuckInBlock(BlockState state, Vec3 slow) {}  // cobwebs, berry bushes
    @Override public boolean causeFallDamage(float distance, float multiplier, DamageSource source) { return false; }

    public Mode mode() { return Mode.values()[entityData.get(MODE)]; }

    public void begin(Mode mode, ServerPlayer player) {
        entityData.set(MODE, mode.ordinal());
        victim = player.getUUID();
        age = 0;
        face(player);
        if (mode == Mode.WATCH || mode == Mode.WINDOW) {
            player.playNotifySound(VigilMod.MUSIC_STALK.get(), SoundSource.HOSTILE, 0.7F, 1.0F);
        }
    }

    /** Smoke and a hiss as it boils away. */
    private void vaporize() {
        playSound(VigilMod.VANISH.get(), 1.8F, 1.0F);
        if (level() instanceof ServerLevel server) {
            server.sendParticles(ParticleTypes.LARGE_SMOKE, getX(), getY() + 1.3, getZ(), 60, 0.3, 0.9, 0.3, 0.02);
        }
    }

    private void stopMusic() {
        if (mode() != Mode.HUNT || victim == null || level().getServer() == null) return;
        ServerPlayer p = level().getServer().getPlayerList().getPlayer(victim);
        if (p != null) p.connection.send(new ClientboundStopSoundPacket(VigilMod.MUSIC_CHASE.get().getLocation(), SoundSource.HOSTILE));
    }

    /** Spawn eggs and /summon: it just stands and stares until someone in survival hits it. */
    @Override
    public SpawnGroupData finalizeSpawn(ServerLevelAccessor level, DifficultyInstance difficulty, MobSpawnType reason,
                                        SpawnGroupData data, CompoundTag tag) {
        if (reason == MobSpawnType.SPAWN_EGG || reason == MobSpawnType.COMMAND) entityData.set(MODE, Mode.IDLE.ordinal());
        return super.finalizeSpawn(level, difficulty, reason, data, tag);
    }

    private void face(Player p) {
        float yaw = (float) (Math.atan2(p.getZ() - getZ(), p.getX() - getX()) * 180 / Math.PI) - 90;
        setYRot(yaw);
        setYBodyRot(yaw);
        setYHeadRot(yaw);
    }

    private Vec3 headPos() {
        return position().add(0, mode() == Mode.WINDOW ? 1.7 : 2.15, 0);
    }

    private ServerPlayer victimPlayer() {
        if (victim == null) {  // summoned by hand: pick whoever is closest
            Player near = level().getNearestPlayer(this, 64);
            if (near == null) return null;
            victim = near.getUUID();
        }
        return level().getPlayerByUUID(victim) instanceof ServerPlayer p && p.isAlive() && !p.isSpectator() ? p : null;
    }

    /** Fade out and remove. */
    public void leave() {
        if (leaving >= 0) return;
        leaving = 6;
        breaker.stop();
        entityData.set(CLIMBING, false);
        vaporize();
        stopMusic();
    }

    @Override
    public void remove(Entity.RemovalReason reason) {
        if (!level().isClientSide) {
            breaker.stop();
            stopMusic();
        }  // don't leave crack marks behind
        super.remove(reason);
    }

    @Override
    public void aiStep() {
        super.aiStep();
        if (level().isClientSide) return;
        if (leaving >= 0) {
            if (leaving-- == 0) discard();
            return;
        }
        if (mode() == Mode.IDLE) {
            Player near = level().getNearestPlayer(this, 24);
            if (near != null) {
                face(near);
                if (tickCount % 200 == 60) playSound(VigilMod.VOICE_SEE.get(), 1.0F, 1.0F);
            }
            return;
        }
        ServerPlayer p = victimPlayer();
        if (p == null) { discard(); return; }
        age++;
        switch (mode()) {
            case WATCH -> watch(p, 40, 1200, 14);
            case WINDOW -> window(p);
            case SCARE -> scare(p);
            case HUNT -> hunt(p);
            case IDLE -> {}  // handled above
        }
    }

    private void watch(ServerPlayer p, int lookLimit, int lifetime, double tooClose) {
        face(p);
        if (age % 400 == 80) playSound(VigilMod.VOICE_SEE.get(), 3.5F, 1.0F);  // carries across the distance
        if (Sight.looking(p, headPos(), 0.96)) seen++;
        if (seen > lookLimit || age > lifetime || distanceTo(p) < tooClose) leave();
    }

    private void window(ServerPlayer p) {
        face(p);
        if (age % 240 == 50) playSound(VigilMod.VOICE_LETIN.get(), 1.6F, 1.0F);
        if (age % 70 == 20) playSound(VigilMod.TAP.get(), 1.4F, 0.9F + random.nextFloat() * 0.2F);
        if (Sight.looking(p, headPos(), 0.9)) {
            if (seen++ == 0) playSound(VigilMod.GIGGLE.get(), 1.2F, 1.0F);
        }
        if (seen > 35 || age > 600 || distanceTo(p) < 1.2) leave();
    }

    private void scare(ServerPlayer p) {
        face(p);
        if (seen == 0) {
            if (age == 3) playSound(VigilMod.VOICE_BEHIND.get(), 1.0F, 1.0F);
            if (age % 60 == 1) playSound(VigilMod.BREATH.get(), 1.0F, 1.0F);
            if ((age > 5 && Sight.looking(p, headPos(), 0.75)) || age > 120) {
                seen = age;
                triggerAnim("action", "scream");
                VigilMod.NETWORK.send(PacketDistributor.PLAYER.with(() -> p), new JumpscarePacket());
                p.addEffect(new MobEffectInstance(MobEffects.DARKNESS, 100, 0, false, false));
            }
        } else if (age > seen + 22) {
            vaporize();
            discard();
        }
    }

    private void hunt(ServerPlayer p) {
        getLookControl().setLookAt(p, 30, 30);
        if (p.isCreative()) { leave(); return; }
        if (age == 4) {  // not in begin(): clients can't see the entity yet there
            triggerAnim("action", "scream");
            playSound(VigilMod.SCREAM.get(), 4.0F, 1.0F);
        }
        if (age < 30) { face(p); return; }  // scream wind-up gives a head start
        if ((age - 30) % 240 == 0) p.playNotifySound(VigilMod.MUSIC_CHASE.get(), SoundSource.HOSTILE, 0.8F, 1.0F);
        if (age == 40) playSound(VigilMod.VOICE_RUN.get(), 3.0F, 1.0F);
        if (age % 220 == 200) playSound(VigilMod.VOICE_FOUND.get(), 2.0F, 1.0F);

        double dist = distanceTo(p);
        if (age % 8 == 0) {
            boolean path = getNavigation().moveTo(p, 1.2);
            boolean moving = getDeltaMovement().horizontalDistanceSqr() > 0.001 || getDeltaMovement().y > 0.05;
            stuck = path && moving ? 0 : stuck + 8;
            // no route up to them: press toward them anyway, and climb whatever is in the way
            if (!path) getMoveControl().setWantedPosition(p.getX(), p.getY(), p.getZ(), 1.2);
        }
        entityData.set(RUNNING, getDeltaMovement().horizontalDistanceSqr() > 0.0004);
        entityData.set(CRAWLING, !level().getBlockState(blockPosition().above(2)).getCollisionShape(level(), blockPosition().above(2)).isEmpty());

        entityData.set(CLIMBING, horizontalCollision && p.getY() > getY() - 0.5);
        breaker.tick(p.position(), stuck > 50 && !(dist < 2.4 && hasLineOfSight(p)));  // boxed in for a few seconds: break out of anything

        boolean sees = Sight.clear(level(), getEyePosition(), p.getEyePosition());
        lost = sees || dist < 10 ? 0 : lost + 1;

        if (attackDelay > 0) {
            if (--attackDelay == 10 && distanceTo(p) < 2.8 && hasLineOfSight(p)) doHurtTarget(p);
        } else if (dist < 2.4 && hasLineOfSight(p)) {  // not through glass or bars
            attackDelay = 16;
            triggerAnim("action", "attack");
            playSound(VigilMod.ATTACK.get(), 1.5F, 1.0F);
        }

        if (dist < 24 && age % (dist < 10 ? 14 : 28) == 0) p.playNotifySound(VigilMod.HEARTBEAT.get(), SoundSource.HOSTILE, 1.0F, 1.0F);

        // cut off: reappear behind the player, but never while in plain view
        if (stuck > 240 && !Sight.looking(p, headPos(), 0.5)) {
            stuck = 0;
            BlockPos spot = HauntDirector.findSpot(p, 7, 14, true);
            if (spot != null) moveTo(spot.getX() + 0.5, spot.getY(), spot.getZ() + 0.5, getYRot(), 0);
        }

        boolean dawn = level().isDay() && level().canSeeSky(blockPosition());
        if (age > 1800 || lost > 240 || (dawn && age > 200)) leave();
    }

    @Override
    public boolean hurt(DamageSource source, float amount) {
        if (source.is(net.minecraft.tags.DamageTypeTags.BYPASSES_INVULNERABILITY)) return super.hurt(source, amount);
        if (level().isClientSide || leaving >= 0) return false;
        if (mode() == Mode.IDLE && source.getEntity() instanceof ServerPlayer attacker && !attacker.isCreative()) {
            begin(Mode.HUNT, attacker);
            return false;
        }
        if (mode() != Mode.HUNT) { leave(); return false; }
        if (!(source.getEntity() instanceof Player)) return false;
        if (getHealth() - amount <= 40) {  // it can't be killed, only driven off
            playSound(VigilMod.HURT.get(), 2.0F, 0.8F);
            leave();
            return false;
        }
        return super.hurt(source, amount);
    }

    @Override public boolean isPushable() { return false; }
    @Override public boolean removeWhenFarAway(double d) { return false; }
    @Override public boolean shouldBeSaved() { return false; }

    @Override
    protected SoundEvent getAmbientSound() {
        return mode() == Mode.HUNT ? VigilMod.CLICK.get() : null;
    }

    @Override public int getAmbientSoundInterval() { return 60; }
    @Override protected SoundEvent getHurtSound(DamageSource source) { return VigilMod.HURT.get(); }
    @Override protected SoundEvent getDeathSound() { return VigilMod.VANISH.get(); }

    @Override
    protected void playStepSound(BlockPos pos, BlockState state) {
        playSound(VigilMod.STEP.get(), 0.9F, 0.9F + random.nextFloat() * 0.2F);
    }

    // ---- animation ----
    private static RawAnimation loop(String name) {
        return RawAnimation.begin().thenLoop("animation.vigil." + name);
    }

    @Override
    public void registerControllers(AnimatableManager.ControllerRegistrar controllers) {
        RawAnimation idle = loop("idle"), peek = loop("peek"), walk = loop("walk"), chase = loop("chase"), crawl = loop("crawl"), climb = loop("climb");
        controllers.add(new AnimationController<>(this, "base", 5, state -> {
            if (mode() == Mode.WINDOW) return state.setAndContinue(peek);
            if (entityData.get(CLIMBING)) return state.setAndContinue(climb);
            if (entityData.get(CRAWLING)) return state.setAndContinue(crawl);
            if (entityData.get(RUNNING)) return state.setAndContinue(chase);
            return state.setAndContinue(state.isMoving() ? walk : idle);
        }));
        controllers.add(new AnimationController<>(this, "action", 2, state -> PlayState.STOP)
                .triggerableAnim("attack", RawAnimation.begin().thenPlay("animation.vigil.attack"))
                .triggerableAnim("scream", RawAnimation.begin().thenPlay("animation.vigil.scream")));
    }

    @Override
    public AnimatableInstanceCache getAnimatableInstanceCache() { return cache; }
}
