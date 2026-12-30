package com.crimsonmoon.client;

import com.crimsonmoon.CrimsonBoss;
import com.crimsonmoon.CrimsonMoon;
import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.client.model.geom.builders.LayerDefinition;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.entity.HumanoidMobRenderer;
import net.minecraft.client.renderer.entity.layers.RenderLayer;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;

public class BossRenderer extends HumanoidMobRenderer<CrimsonBoss, BossModel> {
    private final ResourceLocation texture;

    public BossRenderer(EntityRendererProvider.Context context, String id) {
        super(context, new BossModel(shape(id).bakeRoot()), id.equals("eclipse_colossus") ? 1.4F : 0.7F);
        texture = CrimsonMoon.id("textures/entity/boss/" + id + ".png");
        ResourceLocation glow = CrimsonMoon.id("textures/entity/boss/" + id + "_glow.png");
        addLayer(new RenderLayer<>(this) {
            @Override
            public void render(PoseStack pose, MultiBufferSource buffers, int light, CrimsonBoss boss, float limbSwing,
                               float limbSwingAmount, float partialTick, float age, float headYaw, float headPitch) {
                getParentModel().renderToBuffer(pose, buffers.getBuffer(RenderType.eyes(glow)), 15728880, OverlayTexture.NO_OVERLAY);
            }
        });
    }

    private static LayerDefinition shape(String id) {
        return switch (id) {
            case "moon_reaper" -> GearModels.moon_reaper();
            case "eclipse_colossus" -> GearModels.eclipse_colossus();
            default -> GearModels.blood_ronin();
        };
    }

    @Override
    protected void scale(CrimsonBoss boss, PoseStack pose, float partialTick) {
        float scale = boss.kind().scale;
        pose.scale(scale, scale, scale);
        if (boss.kind() == CrimsonBoss.Kind.MOON_REAPER) {
            pose.translate(0, -0.18F + Mth.sin((boss.tickCount + partialTick) * 0.09F) * 0.08F, 0);
        }
    }

    @Override
    public ResourceLocation getTextureLocation(CrimsonBoss boss) {
        return texture;
    }
}
