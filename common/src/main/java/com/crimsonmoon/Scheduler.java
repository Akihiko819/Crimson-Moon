package com.crimsonmoon;

import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/** Delayed ability effects and cooldowns. Driven by each loader's server tick event. */
public final class Scheduler {
    private record Task(int due, Runnable action) {}

    private static final List<Task> TASKS = new ArrayList<>();
    private static final Map<String, Integer> COOLDOWNS = new HashMap<>();
    private static MinecraftServer current;

    private Scheduler() {}

    /** Forget everything when a different world is started. */
    private static void bind(MinecraftServer server) {
        if (server != current) {
            current = server;
            TASKS.clear();
            COOLDOWNS.clear();
        }
    }

    /** Runs the action later, unless the caster has died, left or changed dimension. */
    public static void after(ServerPlayer player, int ticks, Runnable action) {
        bind(player.server);
        ServerLevel level = player.serverLevel();
        TASKS.add(new Task(player.server.getTickCount() + ticks, () -> {
            if (player.isAlive() && !player.isRemoved() && player.serverLevel() == level) action.run();
        }));
    }

    /** Runs later even if the caster is gone. Used to clean up visual effects. */
    static void later(MinecraftServer server, int ticks, Runnable action) {
        bind(server);
        TASKS.add(new Task(server.getTickCount() + ticks, action));
    }

    public static void tick(MinecraftServer server) {
        bind(server);
        int now = server.getTickCount();
        List<Task> due = TASKS.stream().filter(task -> task.due() <= now).toList();
        TASKS.removeIf(task -> task.due() <= now);
        due.forEach(task -> task.action().run());
        ArmorSets.tick(server);
        if (SelfTest.ENABLED) SelfTest.tick(server);
    }

    public static int cooldownLeft(ServerPlayer player, String ability) {
        bind(player.server);
        return Math.max(0, COOLDOWNS.getOrDefault(player.getUUID() + ability, 0) - player.server.getTickCount());
    }

    public static void startCooldown(ServerPlayer player, String ability, int ticks) {
        bind(player.server);
        COOLDOWNS.put(player.getUUID() + ability, player.server.getTickCount() + ticks);
    }
}
