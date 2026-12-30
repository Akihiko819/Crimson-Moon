package com.crimsonmoon.client;

import com.crimsonmoon.CrimsonBoss;
import com.crimsonmoon.CrimsonMoon;
import net.minecraft.client.model.HumanoidModel;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.entity.RenderLayerParent;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;

import java.util.LinkedHashMap;
import java.util.Map;

/** What each loader has to hook up on the client. */
public final class CrimsonClient {
    private CrimsonClient() {}

    public static Map<EntityType<CrimsonBoss>, EntityRendererProvider<CrimsonBoss>> bossRenderers() {
        Map<EntityType<CrimsonBoss>, EntityRendererProvider<CrimsonBoss>> map = new LinkedHashMap<>();
        CrimsonMoon.createEntities().forEach((id, type) -> map.put(type, context -> new BossRenderer(context, id)));
        return map;
    }

    public static <T extends LivingEntity, M extends HumanoidModel<T>> CrimsonArmorLayer<T, M> armorLayer(RenderLayerParent<T, M> parent) {
        return new CrimsonArmorLayer<>(parent);
    }
}
