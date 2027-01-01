package com.vigilmod;

import net.minecraft.core.BlockPos;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;

/** "Can the player actually see this?" Unlike vanilla line of sight, glass and leaves don't block it. */
public final class Sight {
    private Sight() {}

    public static boolean clear(Level level, Vec3 from, Vec3 to) {
        Vec3 step = to.subtract(from);
        int n = (int) Math.ceil(step.length() * 3);
        for (int i = 1; i < n; i++) {
            BlockPos pos = BlockPos.containing(from.add(step.scale((double) i / n)));
            if (level.getBlockState(pos).isSolidRender(level, pos)) return false;
        }
        return true;
    }

    /** True if the point is near the middle of the player's view and nothing opaque is in the way. */
    public static boolean looking(Player player, Vec3 point, double minDot) {
        Vec3 eye = player.getEyePosition();
        Vec3 to = point.subtract(eye).normalize();
        return player.getViewVector(1.0F).dot(to) > minDot && clear(player.level(), eye, point);
    }
}
