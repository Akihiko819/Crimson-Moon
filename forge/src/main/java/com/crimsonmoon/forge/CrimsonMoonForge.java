package com.crimsonmoon.forge;

import com.crimsonmoon.CrimsonMoon;
import com.crimsonmoon.Scheduler;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.fml.loading.FMLEnvironment;
import net.minecraftforge.event.entity.EntityAttributeCreationEvent;
import net.minecraft.core.registries.Registries;
import net.minecraft.world.item.CreativeModeTab;
import net.minecraftforge.common.MinecraftForge;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.eventbus.api.IEventBus;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.fml.javafmlmod.FMLJavaModLoadingContext;
import net.minecraftforge.registries.RegisterEvent;

@Mod(CrimsonMoon.MOD_ID)
public class CrimsonMoonForge {
    public CrimsonMoonForge() {
        IEventBus bus = FMLJavaModLoadingContext.get().getModEventBus();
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
        if (FMLEnvironment.dist == Dist.CLIENT) ForgeClient.init(bus);
        MinecraftForge.EVENT_BUS.addListener((TickEvent.ServerTickEvent.Post event) -> Scheduler.tick(event.getServer()));
    }
}
