package com.vigilmod;

import net.minecraft.core.BlockPos;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.tags.BlockTags;
import net.minecraft.world.entity.vehicle.AbstractMinecart;
import net.minecraft.world.entity.vehicle.Boat;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.*;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.event.ForgeEventFactory;

import java.util.ArrayList;
import java.util.List;

/** Tears through whatever stands between the Vigil and its victim. */
final class Breaker {
    private final VigilEntity mob;
    private BlockPos target;
    private int progress, needed;

    Breaker(VigilEntity mob) { this.mob = mob; }

    /** Doors and the usual cage materials: always fair game. */
    private static boolean flimsy(Block b) {
        return b instanceof DoorBlock || b instanceof TrapDoorBlock || b instanceof FenceBlock || b instanceof FenceGateBlock
                || b instanceof WallBlock || b instanceof IronBarsBlock || b instanceof AbstractGlassBlock
                || b instanceof ChainBlock || b instanceof WebBlock || b instanceof LeavesBlock;
    }

    private boolean breakable(BlockPos pos, boolean trapped) {
        Level level = mob.level();
        BlockState state = level.getBlockState(pos);
        if (state.isAir() || state.getCollisionShape(level, pos).isEmpty() && !(state.getBlock() instanceof WebBlock)) return false;
        float hardness = state.getDestroySpeed(level, pos);
        if (hardness < 0 || state.hasBlockEntity() || state.is(BlockTags.WITHER_IMMUNE)) return false;  // chests are safe
        return flimsy(state.getBlock()) || trapped && hardness <= 5.0F;
    }

    private static void smashVehicles(VigilEntity mob) {
        AABB reach = mob.getBoundingBox().inflate(0.6);
        mob.level().getEntitiesOfClass(Boat.class, reach)
                .forEach(boat -> boat.hurt(mob.damageSources().mobAttack(mob), 100));
        mob.level().getEntitiesOfClass(AbstractMinecart.class, reach)
                .forEach(cart -> cart.hurt(mob.damageSources().mobAttack(mob), 100));
    }

    /** First block in the way, looking toward the victim. */
    private BlockPos find(Vec3 goal, boolean trapped) {
        Vec3 to = goal.subtract(mob.position());
        Vec3 flat = new Vec3(to.x, 0, to.z).normalize().scale(0.6);
        AABB box = mob.getBoundingBox();
        List<AABB> areas = new ArrayList<>();
        areas.add(box.move(flat.x, 0.05, flat.z).contract(0, 0.05, 0));  // ahead (and anything it is standing inside)
        if (to.y > 1) areas.add(box.move(0, 0.6, 0));                    // overhead
        if (to.y < -1.5) areas.add(box.move(0, -0.6, 0));                // underfoot
        for (AABB area : areas) {
            for (BlockPos pos : BlockPos.betweenClosed(BlockPos.containing(area.minX, area.minY, area.minZ),
                    BlockPos.containing(area.maxX, area.maxY, area.maxZ))) {
                if (breakable(pos, trapped)) return pos.immutable();
            }
        }
        return null;
    }

    void tick(Vec3 goal, boolean trapped) {
        smashVehicles(mob);
        Level level = mob.level();
        if (!VigilConfig.BREAK_BLOCKS.get() || !ForgeEventFactory.getMobGriefingEvent(level, mob)) {
            stop();  // switched off mid-swing: clear the cracks
            return;
        }
        if (target == null) {
            if (mob.tickCount % 5 != 0 || !(trapped || mob.horizontalCollision)) return;
            target = find(goal, trapped);
            if (target == null) return;
            progress = 0;
            needed = 15 + (int) (level.getBlockState(target).getDestroySpeed(level, target) * 8);
        }
        if (!breakable(target, true) || target.distToCenterSqr(mob.position()) > 12) {
            stop();
            return;
        }
        if (++progress % 10 == 1) {
            level.playSound(null, target, SoundEvents.ZOMBIE_ATTACK_WOODEN_DOOR, mob.getSoundSource(), 1.2F, 0.7F);
            mob.triggerAnim("action", "attack");
        }
        level.destroyBlockProgress(mob.getId(), target, progress * 10 / needed);
        if (progress >= needed) {
            level.destroyBlock(target, true, mob);
            stop();
        }
    }

    void stop() {
        if (target != null) mob.level().destroyBlockProgress(mob.getId(), target, -1);
        target = null;
    }
}
