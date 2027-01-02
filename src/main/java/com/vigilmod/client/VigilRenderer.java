package com.vigilmod.client;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.vigilmod.VigilEntity;
import com.vigilmod.VigilMod;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.resources.ResourceLocation;
import software.bernie.geckolib.cache.object.BakedGeoModel;
import software.bernie.geckolib.model.GeoModel;
import software.bernie.geckolib.renderer.GeoEntityRenderer;
import software.bernie.geckolib.renderer.GeoRenderer;
import software.bernie.geckolib.renderer.layer.GeoRenderLayer;

public class VigilRenderer extends GeoEntityRenderer<VigilEntity> {
    public VigilRenderer(EntityRendererProvider.Context context) {
        super(context, new Model());
        addRenderLayer(new Eyes(this));  // the pupils glow in the dark
        withScale(0.82F);  // about three blocks tall
        shadowRadius = 0.5F;
    }

    /** Same technique as Enderman eyes: a second pass that ignores world light. */
    private static class Eyes extends GeoRenderLayer<VigilEntity> {
        private static final RenderType TYPE = RenderType.eyes(new ResourceLocation(VigilMod.ID, "textures/entity/vigil_eyes.png"));

        Eyes(GeoRenderer<VigilEntity> renderer) { super(renderer); }

        @Override
        public void render(PoseStack pose, VigilEntity entity, BakedGeoModel model, RenderType renderType,
                           MultiBufferSource buffers, VertexConsumer buffer, float partialTick, int light, int overlay) {
            getRenderer().reRender(model, pose, buffers, entity, TYPE, buffers.getBuffer(TYPE), partialTick,
                    15728640, OverlayTexture.NO_OVERLAY, 1, 1, 1, 1);
        }
    }

    private static class Model extends GeoModel<VigilEntity> {
        private static ResourceLocation id(String path) { return new ResourceLocation(VigilMod.ID, path); }

        @Override public ResourceLocation getModelResource(VigilEntity e) { return id("geo/vigil.geo.json"); }
        @Override public ResourceLocation getTextureResource(VigilEntity e) { return id("textures/entity/vigil.png"); }
        @Override public ResourceLocation getAnimationResource(VigilEntity e) { return id("animations/vigil.animation.json"); }
    }
}
