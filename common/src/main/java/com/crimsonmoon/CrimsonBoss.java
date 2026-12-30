package com.crimsonmoon;

import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerBossEvent;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.BossEvent;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.ai.goal.FloatGoal;
import net.minecraft.world.entity.ai.goal.LookAtPlayerGoal;
import net.minecraft.world.entity.ai.goal.MeleeAttackGoal;
import net.minecraft.world.entity.ai.goal.WaterAvoidingRandomStrollGoal;
import net.minecraft.world.entity.ai.goal.target.HurtByTargetGoal;
import net.minecraft.world.entity.ai.goal.target.NearestAttackableTargetGoal;
import net.minecraft.world.entity.animal.IronGolem;
import net.minecraft.world.entity.monster.Monster;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

/** The three bosses. Every big attack is announced by a rune circle or a pose so it can be dodged. */
public class CrimsonBoss extends Monster {
    public enum Kind {
        BLOOD_RONIN("blood_ronin", "amatsu_hizuki", 300, 9, 0.32, 0.6F, 2.3F, 1.15F, BossEvent.BossBarColor.RED),
        MOON_REAPER("moon_reaper", "shingetsu_scythe", 350, 11, 0.28, 0.8F, 2.7F, 1.3F, BossEvent.BossBarColor.PURPLE),
        ECLIPSE_COLOSSUS("eclipse_colossus", "kaiki_maul", 500, 16, 0.25, 1.8F, 3.9F, 1.9F, BossEvent.BossBarColor.YELLOW);

        public final String id, weapon;
        final int health, damage;
        final double speed;
        final float width, height;
        public final float scale;
        final BossEvent.BossBarColor colour;

        Kind(String id, String weapon, int health, int damage, double speed, float width, float height, float scale,
             BossEvent.BossBarColor colour) {
            this.id = id;
            this.weapon = weapon;
            this.health = health;
            this.damage = damage;
            this.speed = speed;
            this.width = width;
            this.height = height;
            this.scale = scale;
            this.colour = colour;
        }
    }

    /** Poses the client animates. */
    public static final int IDLE = 0, DASH = 1, RAISE = 2, SWEEP = 3;
    private static final EntityDataAccessor<Integer> POSE = SynchedEntityData.defineId(CrimsonBoss.class, EntityDataSerializers.INT);

    private final ServerBossEvent bar;
    private int nextAttack = 60;
    private boolean enraged;

    CrimsonBoss(EntityType<? extends CrimsonBoss> type, Level level) {
        super(type, level);
        bar = new ServerBossEvent(type.getDescription(), kind().colour, BossEvent.BossBarOverlay.NOTCHED_10);
        xpReward = 200;
        setPersistenceRequired();
        if (!level.isClientSide) {
            setItemSlot(EquipmentSlot.MAINHAND, new ItemStack(CrimsonMoon.item(kind().weapon)));
            setDropChance(EquipmentSlot.MAINHAND, 0);
        }
    }

    public Kind kind() {
        String path = EntityType.getKey(getType()).getPath();
        for (Kind kind : Kind.values()) if (kind.id.equals(path)) return kind;
        return Kind.BLOOD_RONIN;
    }

    static AttributeSupplier.Builder attributes(Kind kind) {
        return Monster.createMonsterAttributes()
                .add(Attributes.MAX_HEALTH, kind.health)
                .add(Attributes.ATTACK_DAMAGE, kind.damage)
                .add(Attributes.MOVEMENT_SPEED, kind.speed)
                .add(Attributes.FOLLOW_RANGE, 40)
                .add(Attributes.ARMOR, 8)
                .add(Attributes.STEP_HEIGHT, 1.2)
                .add(Attributes.KNOCKBACK_RESISTANCE, kind == Kind.ECLIPSE_COLOSSUS ? 1.0 : 0.7);
    }

    @Override
    protected void registerGoals() {
        goalSelector.addGoal(0, new FloatGoal(this));
        goalSelector.addGoal(2, new MeleeAttackGoal(this, 1.0, true));
        goalSelector.addGoal(5, new WaterAvoidingRandomStrollGoal(this, 0.7));
        goalSelector.addGoal(6, new LookAtPlayerGoal(this, Player.class, 16));
        targetSelector.addGoal(1, new HurtByTargetGoal(this));
        targetSelector.addGoal(2, new NearestAttackableTargetGoal<>(this, Player.class, true));
        if (SelfTest.ENABLED) targetSelector.addGoal(3, new NearestAttackableTargetGoal<>(this, IronGolem.class, true));
    }

    @Override
    protected void defineSynchedData(SynchedEntityData.Builder builder) {
        super.defineSynchedData(builder);
        builder.define(POSE, IDLE);
    }

    public int pose() {
        return entityData.get(POSE);
    }

    private void pose(int pose, int ticks) {
        entityData.set(POSE, pose);
        later(ticks, () -> entityData.set(POSE, IDLE));
    }

    /** The entrance flourish. */
    void arrive() {
        Vfx.circle(this, position(), 5, 40);
        Vfx.shockwave(this, position(), 6, 12);
        Vfx.moon(this, position().add(0, kind().height + 3, 0), getYRot(), 3, 40);
    }

    private void later(int ticks, Runnable action) {
        Scheduler.later(getServer(), ticks, () -> {
            if (isAlive() && !isRemoved()) action.run();
        });
    }

    private void sound(SoundEvent sound, float pitch) {
        level().playSound(null, getX(), getY(), getZ(), sound, SoundSource.HOSTILE, 1.2F, pitch);
    }

    private boolean isFoe(LivingEntity e) {
        if (e == this || !e.isAlive()) return false;
        if (e instanceof Player player) return !player.isCreative() && !player.isSpectator();
        return e == getTarget() || (SelfTest.ENABLED && e instanceof IronGolem);
    }

    private void strike(Vec3 centre, double radius, float damage, boolean groundOnly) {
        for (LivingEntity e : level().getEntitiesOfClass(LivingEntity.class, new AABB(centre, centre).inflate(radius), this::isFoe)) {
            if (e.position().distanceToSqr(centre) > radius * radius || (groundOnly && !e.onGround())) continue;
            e.invulnerableTime = 0;
            e.hurt(damageSources().mobAttack(this), damage);
        }
    }

    @Override
    protected void customServerAiStep() {
        super.customServerAiStep();
        bar.setProgress(getHealth() / getMaxHealth());
        if (!enraged && getHealth() < getMaxHealth() / 2) {
            enraged = true;
            sound(SoundEvents.ENDER_DRAGON_GROWL, 1.2F);
            arrive();
        }
        LivingEntity target = getTarget();
        if (target == null || !target.isAlive() || --nextAttack > 0) return;
        nextAttack = enraged ? 60 : 100;
        getLookControl().setLookAt(target, 60, 60);
        switch (kind()) {
            case BLOOD_RONIN -> {
                int pick = random.nextInt(enraged ? 3 : 2);
                if (pick == 0) iaiDash(target);
                else if (pick == 1) crescentWaves(target);
                else severance(target);
            }
            case MOON_REAPER -> {
                int pick = random.nextInt(enraged ? 3 : 2);
                if (pick == 0) thrownScythe(target);
                else if (pick == 1) shadowStep(target);
                else soulPull();
            }
            case ECLIPSE_COLOSSUS -> {
                int pick = random.nextInt(3);
                if (pick == 0) slam();
                else if (pick == 1) leap(target);
                else moonfall(target);
            }
        }
    }

    private float yawTo(Vec3 point) {
        return (float) (Math.atan2(point.z - getZ(), point.x - getX()) * 180 / Math.PI) - 90;
    }

    private Vec3 towards(Vec3 point) {
        Vec3 flat = new Vec3(point.x - getX(), 0, point.z - getZ());
        return flat.lengthSqr() < 0.01 ? Vec3.directionFromRotation(0, getYRot()) : flat.normalize();
    }

    // ---------- Blood Ronin ----------

    private void iaiDash(LivingEntity target) {
        Vec3 aim = target.position();
        pose(DASH, 30);
        Vfx.circle(this, position(), 2.5F, 20);
        sound(SoundEvents.TRIDENT_RIPTIDE_1.value(), 0.7F);
        later(16, () -> {
            Vec3 dir = towards(aim);
            double length = Math.min(16, position().distanceTo(aim) + 4);
            Vec3 start = position();
            for (double d = 0; d <= length; d += 1.5) strike(start.add(dir.scale(d)), 2.0, 14, false);
            Vec3 end = start.add(dir.scale(length));
            if (level().noCollision(this, getBoundingBox().move(end.subtract(start)))) teleportTo(end.x, end.y, end.z);
            Vec3 middle = start.lerp(end, 0.5).add(0, 1.2, 0);
            Vfx.cut(this, middle, dir, (float) length, 2.2F, 14);
            Vfx.arc(this, end.add(0, 1.2, 0), yawTo(aim), 0.25F, 5);
            sound(SoundEvents.PLAYER_ATTACK_SWEEP, 0.6F);
        });
    }

    private void crescentWaves(LivingEntity target) {
        pose(SWEEP, 30);
        for (int wave = 0; wave < 3; wave++) {
            int delay = 8 + wave * 8, number = wave;
            later(delay, () -> {
                Vec3 dir = towards(target.position());
                Vec3 origin = position().add(0, 1.2, 0);
                float yaw = yawTo(target.position());
                Vfx.Sprite blade = Vfx.spawn(this, "fx_crescent", origin, Vfx.flat(yaw, number % 2 == 0 ? 0.4F : -0.4F), 3.5F, 3.5F, 18);
                blade.to(2, 14, Vfx.flat(yaw, number % 2 == 0 ? 0.4F : -0.4F), 4.5F, 4.5F, dir.scale(16));
                sound(SoundEvents.PLAYER_ATTACK_SWEEP, 0.8F);
                for (int step = 1; step <= 14; step++) {
                    Vec3 at = origin.add(dir.scale(step * 16.0 / 14));
                    later(2 + step, () -> strike(at.add(0, -1, 0), 1.6, 8, false));
                }
            });
        }
    }

    private void severance(LivingEntity target) {
        Vec3 centre = target.position();
        pose(RAISE, 36);
        Vfx.circle(this, centre, 5, 40);
        sound(SoundEvents.BEACON_ACTIVATE, 0.5F);
        for (int i = 0; i < 8; i++) {
            int cut = i;
            later(24 + i * 2, () -> {
                double a = cut * 0.85;
                Vfx.cut(this, centre.add(0, 1.2, 0), new Vec3(Math.cos(a), Math.sin(a * 2) * 0.6, Math.sin(a)).normalize(), 10, 1.4F, 10);
                sound(SoundEvents.PLAYER_ATTACK_SWEEP, 1.4F);
            });
        }
        later(42, () -> {
            Vfx.flare(this, centre.add(0, 1.2, 0), 8);
            Vfx.shockwave(this, centre, 5, 7);
            strike(centre, 5, 20, false);
        });
    }

    // ---------- Moon Reaper ----------

    private void thrownScythe(LivingEntity target) {
        pose(SWEEP, 40);
        Vec3 origin = position().add(0, 1.4, 0);
        Vec3 dir = towards(target.position());
        double range = Math.min(18, position().distanceTo(target.position()) + 5);
        Vfx.Sprite scythe = Vfx.spawn(this, "shingetsu_scythe", origin, Vfx.spin(0), 1.8F, 1.8F, 36);
        for (int t = 2; t < 34; t += 2) {
            int tick = t;
            later(t, () -> {
                Vec3 at = origin.add(dir.scale(Math.sin(tick / 32.0 * Math.PI) * range));
                scythe.set(Vfx.spin(tick * 0.9F), 1.8F, at.subtract(origin), 2);
                Vfx.arc(this, at, tick * 52, 0, 4);
                strike(at.add(0, -1, 0), 2.4, 9, false);
                if (tick % 6 == 2) sound(SoundEvents.PLAYER_ATTACK_SWEEP, 0.5F);
            });
        }
    }

    private void shadowStep(LivingEntity target) {
        pose(RAISE, 24);
        Vfx.flare(this, position().add(0, 1.5, 0), 4);
        sound(SoundEvents.PHANTOM_BITE, 0.5F);
        later(10, () -> {
            Vec3 behind = target.position().subtract(Vec3.directionFromRotation(0, target.getYRot()).scale(2.2));
            if (level().noCollision(this, getBoundingBox().move(behind.subtract(position())))) teleportTo(behind.x, behind.y, behind.z);
            Vfx.circle(this, position(), 3.5F, 18);
        });
        later(22, () -> {
            entityData.set(POSE, SWEEP);
            later(10, () -> entityData.set(POSE, IDLE));
            Vfx.arc(this, position().add(0, 1.2, 0), getYRot(), 0.2F, 7);
            Vfx.arc(this, position().add(0, 1.2, 0), getYRot() + 180, -0.2F, 7);
            strike(position(), 3.8, 14, false);
            sound(SoundEvents.PLAYER_ATTACK_SWEEP, 0.5F);
        });
    }

    private void soulPull() {
        pose(RAISE, 40);
        Vfx.circle(this, position(), 10, 44);
        Vfx.moon(this, position().add(0, 7, 0), getYRot(), 4, 44);
        sound(SoundEvents.WITHER_SHOOT, 0.5F);
        for (int t = 4; t < 30; t += 4) later(t, () -> level().getEntitiesOfClass(LivingEntity.class,
                getBoundingBox().inflate(10), this::isFoe).forEach(e -> {
            e.setDeltaMovement(position().subtract(e.position()).normalize().scale(0.35).add(0, 0.05, 0));
            e.hurtMarked = true;
        }));
        later(34, () -> {
            Vfx.shockwave(this, position(), 6, 7);
            Vfx.flare(this, position().add(0, 1.5, 0), 8);
            strike(position(), 6, 16, false);
            heal(10);
            sound(SoundEvents.LIGHTNING_BOLT_THUNDER, 1.4F);
        });
    }

    // ---------- Eclipse Colossus ----------

    private void slam() {
        pose(RAISE, 24);
        Vfx.circle(this, position(), 9, 30);
        sound(SoundEvents.ANVIL_PLACE, 0.5F);
        later(24, () -> {
            entityData.set(POSE, SWEEP);
            later(10, () -> entityData.set(POSE, IDLE));
            Vfx.shockwave(this, position(), 9, 10);
            Vfx.flare(this, position().add(0, 0.5, 0), 7);
            strike(position(), 9, 18, true);  // jump to avoid it
            sound(SoundEvents.GENERIC_EXPLODE.value(), 0.6F);
        });
    }

    private void leap(LivingEntity target) {
        Vec3 aim = target.position();
        pose(RAISE, 34);
        Vfx.circle(this, aim, 5, 34);
        later(8, () -> {
            Vec3 gap = aim.subtract(position());
            setDeltaMovement(gap.x / 18, 0.9, gap.z / 18);
            hasImpulse = true;
            sound(SoundEvents.RAVAGER_ROAR, 0.8F);
        });
        later(32, () -> {
            Vfx.shockwave(this, position(), 6, 8);
            strike(position(), 5.5, 16, false);
            sound(SoundEvents.ANVIL_LAND, 0.5F);
        });
    }

    private void moonfall(LivingEntity target) {
        Vec3 centre = target.position();
        pose(RAISE, 44);
        Vfx.circle(this, centre, 6, 56);
        Vfx.Sprite moon = Vfx.spawn(this, "fx_moon", centre.add(0, 14, 0), Vfx.turned(0), 0.5F, 0.5F, 52);
        moon.to(2, 12, Vfx.turned(0.8F), 6, 6, Vec3.ZERO).to(30, 14, Vfx.turned(2.5F), 6, 6, new Vec3(0, -12, 0));
        sound(SoundEvents.BEACON_ACTIVATE, 0.5F);
        later(44, () -> {
            Vfx.shockwave(this, centre, 7, 9);
            Vfx.flare(this, centre.add(0, 1, 0), 10);
            strike(centre, 6, 24, false);
            sound(SoundEvents.GENERIC_EXPLODE.value(), 0.5F);
        });
    }

    // ---------- general ----------

    @Override
    public boolean causeFallDamage(float distance, float multiplier, DamageSource source) {
        return false;
    }

    @Override
    public void startSeenByPlayer(ServerPlayer player) {
        super.startSeenByPlayer(player);
        bar.addPlayer(player);
    }

    @Override
    public void stopSeenByPlayer(ServerPlayer player) {
        super.stopSeenByPlayer(player);
        bar.removePlayer(player);
    }

    @Override
    public void readAdditionalSaveData(CompoundTag tag) {
        super.readAdditionalSaveData(tag);
        if (hasCustomName()) bar.setName(getDisplayName());
    }

    @Override
    public void setCustomName(Component name) {
        super.setCustomName(name);
        bar.setName(getDisplayName());
    }

    @Override
    protected SoundEvent getAmbientSound() {
        return SoundEvents.WITHER_SKELETON_AMBIENT;
    }

    @Override
    protected SoundEvent getHurtSound(DamageSource source) {
        return SoundEvents.WITHER_SKELETON_HURT;
    }

    @Override
    protected SoundEvent getDeathSound() {
        return SoundEvents.WITHER_DEATH;
    }
}
