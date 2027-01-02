package com.vigilmod;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.Mth;
import net.minecraft.util.RandomSource;
import net.minecraft.world.Difficulty;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.AbstractGlassBlock;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.IronBarsBlock;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.event.server.ServerStoppedEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;

import java.util.*;

/** Decides when the Vigil shows up, and how. */
public class HauntDirector {
    private static final class State {
        int wait = -1;
        UUID active;
        Boolean hunting;
    }

    private static final Map<UUID, State> STATES = new HashMap<>();

    @SubscribeEvent
    public static void onStop(ServerStoppedEvent event) { STATES.clear(); }

    @SubscribeEvent
    public static void onTick(TickEvent.PlayerTickEvent event) {
        if (event.phase != TickEvent.Phase.END || !(event.player instanceof ServerPlayer p)) return;
        if (p.tickCount % 20 != 0 || p.isCreative() || p.isSpectator() || !p.isAlive()) return;
        ServerLevel level = p.serverLevel();
        if (level.dimension() != Level.OVERWORLD) return;

        State s = STATES.computeIfAbsent(p.getUUID(), id -> new State());
        boolean hunting = isHunting(p);
        if (s.hunting != null && hunting && !s.hunting) {
            p.playNotifySound(VigilMod.OMEN.get(), SoundSource.AMBIENT, 1.0F, 1.0F);
            s.wait = 30;
        }
        s.hunting = hunting;

        if (s.active != null && level.getEntity(s.active) != null) return;
        s.active = null;
        if (s.wait < 0) s.wait = nextWait(p.getRandom());
        if (s.wait-- > 0) return;
        s.wait = nextWait(p.getRandom());

        RandomSource r = p.getRandom();
        boolean dark = level.isNight() || level.getMaxLocalRawBrightness(p.blockPosition()) < 7;
        int roll = r.nextInt(100);
        VigilEntity.Mode mode;
        if (hunting && roll < 40 && dark && VigilConfig.HUNTS.get() && level.getDifficulty() != Difficulty.PEACEFUL) {
            mode = VigilEntity.Mode.HUNT;
        } else if (hunting && roll < 75) {
            mode = VigilEntity.Mode.SCARE;
        } else if (!level.canSeeSky(p.blockPosition()) && roll % 3 != 0) {
            mode = VigilEntity.Mode.WINDOW;
        } else {
            mode = VigilEntity.Mode.WATCH;
        }
        boolean ok = spawn(p, mode);
        if (!ok && mode == VigilEntity.Mode.WINDOW) ok = spawn(p, VigilEntity.Mode.WATCH);
        if (!ok) s.wait = 15;  // no room right now, try again soon
    }

    public static boolean isHunting(ServerPlayer p) {
        long today = p.serverLevel().getDayTime() / 24000L;
        return HauntData.get(p.server).daysKnown(p.getUUID(), today) >= VigilConfig.OBSERVE_DAYS.get();
    }

    private static int nextWait(RandomSource r) {  // in seconds
        int min = VigilConfig.MIN_SECONDS.get(), max = Math.max(min, VigilConfig.MAX_SECONDS.get());
        return min + r.nextInt(max - min + 1);
    }

    public static void clear(ServerPlayer p) {
        p.serverLevel().getEntitiesOfClass(VigilEntity.class, new AABB(p.blockPosition()).inflate(128))
                .forEach(VigilEntity::discard);
    }

    public static boolean spawn(ServerPlayer p, VigilEntity.Mode mode) {
        ServerLevel level = p.serverLevel();
        Vec3 pos = switch (mode) {
            case WATCH -> center(findSpot(p, 24, 44, false));
            case SCARE -> center(findSpot(p, 2, 4, true));
            case HUNT -> center(findSpot(p, 12, 22, true));
            case WINDOW -> findWindow(p);
            case IDLE -> center(findSpot(p, 6, 10, false));
        };
        if (pos == null) return false;
        VigilEntity vigil = VigilMod.VIGIL.get().create(level);
        if (vigil == null) return false;
        vigil.moveTo(pos.x, pos.y, pos.z, 0, 0);
        vigil.begin(mode, p);
        level.addFreshEntity(vigil);
        STATES.computeIfAbsent(p.getUUID(), id -> new State()).active = vigil.getUUID();
        return true;
    }

    private static Vec3 center(BlockPos pos) {
        return pos == null ? null : Vec3.atBottomCenterOf(pos);
    }

    /** A floor with headroom, minD..maxD from the player, behind them or off to the side of their view. */
    public static BlockPos findSpot(ServerPlayer p, int minD, int maxD, boolean behind) {
        ServerLevel level = p.serverLevel();
        RandomSource r = p.getRandom();
        for (int i = 0; i < 80; i++) {
            float offset = behind ? 180 + r.nextInt(101) - 50 : (r.nextBoolean() ? 1 : -1) * (40 + r.nextInt(60));
            float yaw = (p.getYRot() + offset) * Mth.DEG_TO_RAD;
            double d = minD + r.nextDouble() * (maxD - minD);
            int x = Mth.floor(p.getX() - Mth.sin(yaw) * d), z = Mth.floor(p.getZ() + Mth.cos(yaw) * d);
            for (int dy = 6; dy >= -8; dy--) {
                BlockPos pos = new BlockPos(x, p.getBlockY() + dy, z);
                if (!level.hasChunkAt(pos) || !standable(level, pos)) continue;
                // it should be visible from where the player stands (or nearly always so for the first tries)
                if (i < 60 && !Sight.clear(level, p.getEyePosition(), Vec3.atBottomCenterOf(pos).add(0, 2.4, 0))) continue;
                return pos;
            }
        }
        return null;
    }

    private static boolean standable(ServerLevel level, BlockPos pos) {
        if (!level.getBlockState(pos.below()).isFaceSturdy(level, pos.below(), Direction.UP)) return false;
        for (int h = 0; h < 2; h++) {
            BlockPos at = pos.above(h);
            if (!level.getBlockState(at).getCollisionShape(level, at).isEmpty() || !level.getFluidState(at).isEmpty()) return false;
        }
        return true;
    }

    /** A floor "distance" blocks out from the middle of a pane, up to two blocks lower than it. */
    private static Vec3 standBack(ServerLevel level, BlockPos glass, Direction dir, double distance) {
        BlockPos column = glass.relative(dir, (int) Math.floor(distance + 0.5));
        for (int down = 0; down <= 2; down++) {
            if (standable(level, column.below(down))) {
                return new Vec3(glass.getX() + 0.5 + dir.getStepX() * distance, column.getY() - down,
                        glass.getZ() + 0.5 + dir.getStepZ() * distance);
            }
        }
        return null;
    }

    /** A spot just outside a window of the room the player is in. */
    private static Vec3 findWindow(ServerPlayer p) {
        ServerLevel level = p.serverLevel();
        BlockPos origin = BlockPos.containing(p.getEyePosition());
        List<Vec3> spots = new ArrayList<>();
        for (BlockPos glass : BlockPos.betweenClosed(origin.offset(-9, -1, -9), origin.offset(9, 2, 9))) {
            Block block = level.getBlockState(glass).getBlock();
            if (!(block instanceof AbstractGlassBlock || block instanceof IronBarsBlock)) continue;
            if (!Sight.clear(level, p.getEyePosition(), Vec3.atCenterOf(glass))) continue;
            for (Direction dir : Direction.Plane.HORIZONTAL) {
                BlockPos out = glass.relative(dir);
                if (out.distSqr(origin) <= glass.distSqr(origin) || !(level.canSeeSky(out) || level.canSeeSky(glass.relative(dir, 3)))) continue;
                // stand just far enough back that the knocking hand meets the pane (the arm reaches about 2.2 blocks)
                double reach = block instanceof IronBarsBlock ? 2.2 : 2.65;
                Vec3 spot = standBack(level, glass, dir, reach);
                if (spot == null) spot = standBack(level, glass, dir, 1.6);  // tight space: crowd the window
                if (spot != null) spots.add(spot);
            }
        }
        return spots.isEmpty() ? null : spots.get(p.getRandom().nextInt(spots.size()));
    }
}
