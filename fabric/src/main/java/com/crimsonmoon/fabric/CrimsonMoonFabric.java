package com.crimsonmoon.fabric;

import com.crimsonmoon.CrimsonMoon;
import com.crimsonmoon.Scheduler;
import net.fabricmc.api.ModInitializer;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.fabricmc.fabric.api.itemgroup.v1.FabricItemGroup;
import net.minecraft.core.Registry;
import net.minecraft.core.registries.BuiltInRegistries;

public class CrimsonMoonFabric implements ModInitializer {
    @Override
    public void onInitialize() {
        CrimsonMoon.createItems().forEach((name, item) ->
                Registry.register(BuiltInRegistries.ITEM, CrimsonMoon.id(name), item));
        Registry.register(BuiltInRegistries.CREATIVE_MODE_TAB, CrimsonMoon.id("weapons"),
                CrimsonMoon.buildTab(FabricItemGroup.builder()));
        ServerTickEvents.END_SERVER_TICK.register(Scheduler::tick);
    }
}
