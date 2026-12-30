package com.crimsonmoon.neoforge;

import com.crimsonmoon.client.CrimsonClient;
import net.minecraft.client.model.HumanoidModel;
import net.minecraft.client.renderer.entity.LivingEntityRenderer;
import net.minecraft.client.renderer.entity.RenderLayerParent;
import net.minecraft.client.resources.PlayerSkin;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.ai.attributes.DefaultAttributes;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.client.event.EntityRenderersEvent;

final class NeoForgeClient {
    private NeoForgeClient() {}

    static void init(IEventBus bus) {
        bus.addListener((EntityRenderersEvent.RegisterRenderers event) ->
                CrimsonClient.bossRenderers().forEach(event::registerEntityRenderer));
        bus.addListener(NeoForgeClient::addLayers);
    }

    @SuppressWarnings({"unchecked", "rawtypes"})
    private static void addLayers(EntityRenderersEvent.AddLayers event) {
        for (PlayerSkin.Model skin : event.getSkins()) add((Object) event.getSkin(skin));
        for (EntityType<?> type : BuiltInRegistries.ENTITY_TYPE) {
            // only living things have attributes; the dragon's renderer has no layers
            if (type == EntityType.PLAYER || type == EntityType.ENDER_DRAGON || !DefaultAttributes.hasSupplier(type)) continue;
            try {
                add((Object) event.getRenderer((EntityType) type));
            } catch (ClassCastException ignored) {
                // a modded creature with a renderer that cannot wear layers
            }
        }
    }

    @SuppressWarnings({"unchecked", "rawtypes"})
    private static void add(Object renderer) {
        if (renderer instanceof LivingEntityRenderer living && living.getModel() instanceof HumanoidModel) {
            living.addLayer(CrimsonClient.armorLayer((RenderLayerParent) living));
        }
    }
}
