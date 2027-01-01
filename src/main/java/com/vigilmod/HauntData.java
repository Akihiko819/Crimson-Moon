package com.vigilmod;

import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.MinecraftServer;
import net.minecraft.world.level.saveddata.SavedData;

import java.util.UUID;

/** Per-world memory of the day each player was first noticed. */
public class HauntData extends SavedData {
    private final CompoundTag firstDay;

    private HauntData(CompoundTag firstDay) { this.firstDay = firstDay; }

    public static HauntData get(MinecraftServer server) {
        return server.overworld().getDataStorage().computeIfAbsent(
                tag -> new HauntData(tag.getCompound("players")), () -> new HauntData(new CompoundTag()), "vigil_haunt");
    }

    public long daysKnown(UUID player, long today) {
        String key = player.toString();
        if (!firstDay.contains(key) || firstDay.getLong(key) > today) set(player, today);
        return today - firstDay.getLong(key);
    }

    public void set(UUID player, long day) {
        firstDay.putLong(player.toString(), day);
        setDirty();
    }

    @Override
    public CompoundTag save(CompoundTag tag) {
        tag.put("players", firstDay);
        return tag;
    }
}
