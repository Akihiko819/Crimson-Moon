package com.crimsonmoon.fabric;

import com.crimsonmoon.client.CrimsonClient;
import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.rendering.v1.EntityRendererRegistry;
import net.fabricmc.fabric.api.client.rendering.v1.LivingEntityFeatureRendererRegistrationCallback;
import net.minecraft.client.model.HumanoidModel;

public class CrimsonMoonFabricClient implements ClientModInitializer {
    @Override
    @SuppressWarnings({"unchecked", "rawtypes"})
    public void onInitializeClient() {
        CrimsonClient.bossRenderers().forEach(EntityRendererRegistry::register);
        LivingEntityFeatureRendererRegistrationCallback.EVENT.register((type, renderer, helper, context) -> {
            if (renderer.getModel() instanceof HumanoidModel) helper.register(CrimsonClient.armorLayer((net.minecraft.client.renderer.entity.RenderLayerParent) renderer));
        });
    }
}
