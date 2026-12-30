package com.crimsonmoon.neoforge;

import com.crimsonmoon.CrimsonMoon;
import com.crimsonmoon.Scheduler;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.fml.loading.FMLEnvironment;
import net.neoforged.neoforge.event.entity.EntityAttributeCreationEvent;
import net.minecraft.core.registries.Registries;
import net.minecraft.world.item.CreativeModeTab;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.fml.common.Mod;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.tick.ServerTickEvent;
import net.neoforged.neoforge.registries.RegisterEvent;

@Mod(CrimsonMoon.MOD_ID)
public class CrimsonMoonNeoForge {
    public CrimsonMoonNeoForge(IEventBus bus) {
        bus.addListener((RegisterEvent event) -> {
            event.register(Registries.ENTITY_TYPE, helper -> CrimsonMoon.createEntities()
                    .forEach((name, type) -> helper.register(CrimsonMoon.id(name), type)));
            event.register(Registries.ITEM, helper -> CrimsonMoon.createItems()
                    .forEach((name, item) -> helper.register(CrimsonMoon.id(name), item)));
            event.register(Registries.CREATIVE_MODE_TAB, helper -> helper.register(CrimsonMoon.id("weapons"),
                    CrimsonMoon.buildTab(CreativeModeTab.builder())));
        });
        bus.addListener((EntityAttributeCreationEvent event) -> CrimsonMoon.createEntities()
                .forEach((name, type) -> event.put(type, CrimsonMoon.bossAttributes(name).build())));
        if (FMLEnvironment.dist == Dist.CLIENT) NeoForgeClient.init(bus);
        NeoForge.EVENT_BUS.addListener((ServerTickEvent.Post event) -> Scheduler.tick(event.getServer()));
    }
}
