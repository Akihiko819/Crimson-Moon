package com.crimsonmoon;

import net.minecraft.server.level.ServerPlayer;

/** One active ability. The cast returns false when it could not be used (no cooldown is spent). */
public record Ability(String id, int cooldownSeconds, Cast cast) {
    @FunctionalInterface
    public interface Cast {
        boolean cast(ServerPlayer player);
    }
}
