package com.crimsonmoon;

import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.FloatTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.Display;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.phys.Vec3;
import org.joml.Quaternionf;

import java.util.List;

/**
 * Smooth, full-bright ability animations made from item display entities. The client interpolates
 * between the states set here, so no client-side code is needed. These entities are never saved.
 */
final class Vfx {
    static final List<String> SPRITES = List.of("fx_crescent", "fx_streak", "fx_moon", "fx_circle", "fx_ring", "fx_burst", "fx_halo");
    private static final float PI = (float) Math.PI;

    private Vfx() {}

    static final class Sprite {
        private final LivingEntity caster;
        private final Display.ItemDisplay entity;
        private final boolean solid;
        private boolean billboard;

        /** Moves to a new pose now, gliding there over the given ticks. */
        Sprite set(Quaternionf rotation, float size, Vec3 offset, int ticks) {
            if (!entity.isRemoved()) {
                CompoundTag tag = entity.saveWithoutId(new CompoundTag());
                pose(tag, rotation, size, size, solid ? size : 1, offset, ticks);
                entity.load(tag);
            }
            return this;
        }

        /** Always turns towards whoever is looking. */
        Sprite faceCamera() {
            CompoundTag tag = entity.saveWithoutId(new CompoundTag());
            tag.putString("billboard", "center");
            CompoundTag pose = tag.getCompound("transformation");
            pose.put("left_rotation", floats(0, 0, 0, 1));
            tag.put("transformation", pose);
            entity.load(tag);
            billboard = true;
            return this;
        }

        private Sprite(LivingEntity caster, Display.ItemDisplay entity, boolean solid) {
            this.solid = solid;
            this.caster = caster;
            this.entity = entity;
        }

        /** Glides to a new pose, starting after the delay and lasting the given ticks. Sizes are in blocks. */
        Sprite to(int delay, int ticks, Quaternionf rotation, float width, float height, Vec3 offset) {
            Scheduler.later(caster.getServer(), Math.max(2, delay), () -> {
                if (entity.isRemoved()) return;
                CompoundTag tag = entity.saveWithoutId(new CompoundTag());
                pose(tag, billboard ? new Quaternionf() : rotation, width, height, solid ? width : 1, offset, ticks);
                entity.load(tag);
            });
            return this;
        }
    }

    static Sprite spawn(LivingEntity caster, String name, Vec3 at, Quaternionf rotation, float width, float height, int life) {
        Display.ItemDisplay entity = new Display.ItemDisplay(EntityType.ITEM_DISPLAY, ((ServerLevel) caster.level())) {
            @Override
            public boolean shouldBeSaved() {
                return false;
            }
        };
        CompoundTag tag = entity.saveWithoutId(new CompoundTag());
        tag.put("item", new ItemStack(CrimsonMoon.item(name)).save(caster.registryAccess()));
        CompoundTag brightness = new CompoundTag();
        brightness.putInt("sky", 15);
        brightness.putInt("block", 15);
        tag.put("brightness", brightness);
        tag.putFloat("view_range", 3.0F);
        tag.putFloat("width", 24.0F);
        tag.putFloat("height", 24.0F);
        boolean solid = name.equals("fx_moon") || !name.startsWith("fx_");  // real 3D models scale evenly
        pose(tag, rotation, width, height, solid ? width : 1, Vec3.ZERO, 0);
        entity.load(tag);
        entity.moveTo(at.x, at.y, at.z, 0, 0);
        ((ServerLevel) caster.level()).addFreshEntity(entity);
        Scheduler.later(caster.getServer(), life, entity::discard);
        return new Sprite(caster, entity, solid);
    }

    private static void pose(CompoundTag tag, Quaternionf rotation, float width, float height, float depth, Vec3 offset, int ticks) {
        CompoundTag pose = new CompoundTag();
        pose.put("translation", floats((float) offset.x, (float) offset.y, (float) offset.z));
        pose.put("left_rotation", floats(rotation.x, rotation.y, rotation.z, rotation.w));
        pose.put("scale", floats(width, height, depth));
        pose.put("right_rotation", floats(0, 0, 0, 1));
        tag.put("transformation", pose);
        tag.putInt("interpolation_duration", ticks);
        tag.putInt("start_interpolation", 0);
    }

    private static ListTag floats(float... values) {
        ListTag list = new ListTag();
        for (float value : values) list.add(FloatTag.valueOf(value));
        return list;
    }

    // ---------- orientations ----------

    /** Upright, facing along the given yaw, then rolled around that direction. */
    static Quaternionf upright(float yaw, float roll) {
        return new Quaternionf().rotationY(-yaw * PI / 180).rotateZ(roll);
    }

    /** Lying flat with the top of the picture pointing along the yaw. Roll tilts it sideways. */
    static Quaternionf flat(float yaw, float roll) {
        return new Quaternionf().rotationY(-yaw * PI / 180).rotateZ(roll).rotateX(PI / 2);
    }

    /** Upright and turned about the vertical axis, for the moon. */
    static Quaternionf turned(float angle) {
        return new Quaternionf().rotationY(angle);
    }

    static Quaternionf spin(float angle) {
        return new Quaternionf().rotationY(angle).rotateX(PI / 2);
    }

    // ---------- ready-made moves ----------

    /** A sword arc that whips through a sweep and thins out. */
    static void arc(LivingEntity p, Vec3 at, float yaw, float roll, float size) {
        spawn(p, "fx_crescent", at, flat(yaw - 55, roll), size * 0.6F, size * 0.6F, 9)
                .to(2, 3, flat(yaw + 35, roll), size, size, Vec3.ZERO)
                .to(5, 3, flat(yaw + 70, roll), size * 1.15F, size * 0.15F, Vec3.ZERO);
    }

    /** A thin cut that flashes across space in a given direction. */
    static void cut(LivingEntity p, Vec3 centre, Vec3 direction, float length, float thickness, int life) {
        Quaternionf rotation = new Quaternionf().rotationTo(1, 0, 0,
                (float) direction.x, (float) direction.y, (float) direction.z);
        // two crossed planes keep the cut visible from every side
        for (float twist : new float[] {0, PI / 2}) {
            Quaternionf turned = new Quaternionf(rotation).rotateX(twist);
            spawn(p, "fx_streak", centre, turned, 0.1F, thickness, life)
                    .to(2, 2, turned, length, thickness, Vec3.ZERO)
                    .to(life - 4, 4, turned, length * 1.15F, 0.02F, Vec3.ZERO);
        }
    }

    /** A shockwave ring racing outwards along the ground. */
    static void shockwave(LivingEntity p, Vec3 at, float radius, int ticks) {
        spawn(p, "fx_ring", at.add(0, 0.15, 0), spin(0), 0.5F, 0.5F, ticks + 5)
                .to(2, ticks, spin(0), radius * 2.3F, radius * 2.3F, Vec3.ZERO)
                .to(ticks + 2, 3, spin(0), radius * 2.6F, radius * 2.6F, new Vec3(0, -0.1, 0));
    }

    /** A rune circle that opens, turns, and closes. */
    static void circle(LivingEntity p, Vec3 at, float radius, int life) {
        float size = radius * 2.15F;
        Sprite sprite = spawn(p, "fx_circle", at.add(0, 0.08, 0), spin(0), 0.2F, 0.2F, life)
                .to(2, 6, spin(1.0F), size, size, Vec3.ZERO);
        int turn = 1;
        for (int t = 9; t < life - 7; t += 10) sprite.to(t, 10, spin(1.0F + 1.2F * turn++), size, size, Vec3.ZERO);
        sprite.to(life - 6, 5, spin(1.2F * turn + 2), 0.1F, 0.1F, Vec3.ZERO);
    }

    /** A star flash that pops and vanishes. */
    static void flare(LivingEntity p, Vec3 at, float size) {
        for (int i = 0; i < 2; i++) {
            Quaternionf facing = new Quaternionf().rotationY(i * PI / 2);
            spawn(p, "fx_burst", at, facing, 0.2F, 0.2F, 9)
                    .to(2, 2, facing, size, size, Vec3.ZERO)
                    .to(4, 4, new Quaternionf(facing).rotateZ(0.8F), 0.05F, 0.05F, Vec3.ZERO);
        }
    }

    /** The crimson moon: a turning 3D sphere with a glow, which swells, hangs and shrinks away. */
    static void moon(LivingEntity p, Vec3 at, float yaw, float size, int life) {
        spawn(p, "fx_moon", at, turned(0), 0.1F, 0.1F, life)
                .to(2, 12, turned(0.8F), size, size, Vec3.ZERO)
                .to(15, Math.max(1, life - 24), turned(2.4F), size, size, Vec3.ZERO)
                .to(life - 8, 7, turned(3), 0.1F, 0.1F, Vec3.ZERO);
        Sprite halo = spawn(p, "fx_halo", at, upright(yaw, 0), 0.1F, 0.1F, life).faceCamera();
        halo.to(2, 12, upright(yaw, 0), size * 2, size * 2, Vec3.ZERO)
                .to(life - 8, 7, upright(yaw, 0), 0.1F, 0.1F, Vec3.ZERO);
    }
}
