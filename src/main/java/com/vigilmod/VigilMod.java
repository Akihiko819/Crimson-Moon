package com.vigilmod;

import net.minecraft.resources.ResourceLocation;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.MobCategory;
import net.minecraft.world.item.CreativeModeTabs;
import net.minecraft.world.item.Item;
import net.minecraftforge.common.ForgeSpawnEggItem;
import net.minecraftforge.event.BuildCreativeModeTabContentsEvent;
import net.minecraftforge.common.MinecraftForge;
import net.minecraftforge.event.entity.EntityAttributeCreationEvent;
import net.minecraftforge.eventbus.api.IEventBus;
import net.minecraftforge.fml.ModLoadingContext;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.fml.config.ModConfig;
import net.minecraftforge.fml.javafmlmod.FMLJavaModLoadingContext;
import net.minecraftforge.network.NetworkDirection;
import net.minecraftforge.network.NetworkRegistry;
import net.minecraftforge.network.simple.SimpleChannel;
import net.minecraftforge.registries.DeferredRegister;
import net.minecraftforge.registries.ForgeRegistries;
import net.minecraftforge.registries.RegistryObject;
import software.bernie.geckolib.GeckoLib;

import java.util.Optional;

@Mod(VigilMod.ID)
public class VigilMod {
    public static final String ID = "vigil";

    public static final DeferredRegister<EntityType<?>> ENTITIES = DeferredRegister.create(ForgeRegistries.ENTITY_TYPES, ID);
    public static final DeferredRegister<SoundEvent> SOUNDS = DeferredRegister.create(ForgeRegistries.SOUND_EVENTS, ID);

    public static final RegistryObject<EntityType<VigilEntity>> VIGIL = ENTITIES.register("vigil",
            () -> EntityType.Builder.of(VigilEntity::new, MobCategory.MONSTER)
                    .sized(0.6F, 1.9F).clientTrackingRange(10).build("vigil"));

    public static final DeferredRegister<Item> ITEMS = DeferredRegister.create(ForgeRegistries.ITEMS, ID);
    public static final RegistryObject<Item> SPAWN_EGG = ITEMS.register("drenched_spawn_egg",
            () -> new ForgeSpawnEggItem(VIGIL, 0x28282C, 0xB0AA9E, new Item.Properties()));

    public static final RegistryObject<SoundEvent> BREATH = sound("breath");
    public static final RegistryObject<SoundEvent> CLICK = sound("click");
    public static final RegistryObject<SoundEvent> TAP = sound("tap");
    public static final RegistryObject<SoundEvent> STEP = sound("step");
    public static final RegistryObject<SoundEvent> GIGGLE = sound("giggle");
    public static final RegistryObject<SoundEvent> JUMPSCARE = sound("jumpscare");
    public static final RegistryObject<SoundEvent> SCREAM = sound("scream");
    public static final RegistryObject<SoundEvent> ATTACK = sound("attack");
    public static final RegistryObject<SoundEvent> HURT = sound("hurt");
    public static final RegistryObject<SoundEvent> VANISH = sound("vanish");
    public static final RegistryObject<SoundEvent> HEARTBEAT = sound("heartbeat");
    public static final RegistryObject<SoundEvent> OMEN = sound("omen");

    public static final RegistryObject<SoundEvent> MUSIC_CHASE = sound("music_chase");
    public static final RegistryObject<SoundEvent> MUSIC_STALK = sound("music_stalk");
    public static final RegistryObject<SoundEvent> VOICE_SEE = sound("voice_see");
    public static final RegistryObject<SoundEvent> VOICE_LETIN = sound("voice_letin");
    public static final RegistryObject<SoundEvent> VOICE_BEHIND = sound("voice_behind");
    public static final RegistryObject<SoundEvent> VOICE_RUN = sound("voice_run");
    public static final RegistryObject<SoundEvent> VOICE_FOUND = sound("voice_found");

    public static final SimpleChannel NETWORK = NetworkRegistry.newSimpleChannel(
            new ResourceLocation(ID, "main"), () -> "1", "1"::equals, "1"::equals);

    private static RegistryObject<SoundEvent> sound(String name) {
        return SOUNDS.register(name, () -> SoundEvent.createVariableRangeEvent(new ResourceLocation(ID, name)));
    }

    public VigilMod() {
        GeckoLib.initialize();
        IEventBus bus = FMLJavaModLoadingContext.get().getModEventBus();
        ENTITIES.register(bus);
        SOUNDS.register(bus);
        ITEMS.register(bus);
        bus.addListener((BuildCreativeModeTabContentsEvent e) -> {
            if (e.getTabKey() == CreativeModeTabs.SPAWN_EGGS) e.accept(SPAWN_EGG);
        });
        bus.addListener((EntityAttributeCreationEvent e) -> e.put(VIGIL.get(), VigilEntity.attributes().build()));
        NETWORK.registerMessage(0, JumpscarePacket.class, JumpscarePacket::encode, JumpscarePacket::decode,
                JumpscarePacket::handle, Optional.of(NetworkDirection.PLAY_TO_CLIENT));
        ModLoadingContext.get().registerConfig(ModConfig.Type.COMMON, VigilConfig.COMMON);
        ModLoadingContext.get().registerConfig(ModConfig.Type.CLIENT, VigilConfig.CLIENT);
        MinecraftForge.EVENT_BUS.register(HauntDirector.class);
        MinecraftForge.EVENT_BUS.register(VigilCommand.class);
    }
}
