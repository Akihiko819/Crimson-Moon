package com.vigilmod.client;

import com.vigilmod.VigilEntity;
import com.vigilmod.VigilMod;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.resources.ResourceLocation;
import software.bernie.geckolib.model.GeoModel;
import software.bernie.geckolib.renderer.GeoEntityRenderer;
import software.bernie.geckolib.renderer.layer.AutoGlowingGeoLayer;

public class VigilRenderer extends GeoEntityRenderer<VigilEntity> {
    public VigilRenderer(EntityRendererProvider.Context context) {
        super(context, new Model());
        addRenderLayer(new AutoGlowingGeoLayer<>(this));  // eyes and teeth show in the dark
        withScale(0.82F);  // about three blocks tall
        shadowRadius = 0.5F;
    }

    private static class Model extends GeoModel<VigilEntity> {
        private static ResourceLocation id(String path) { return new ResourceLocation(VigilMod.ID, path); }

        @Override public ResourceLocation getModelResource(VigilEntity e) { return id("geo/vigil.geo.json"); }
        @Override public ResourceLocation getTextureResource(VigilEntity e) { return id("textures/entity/vigil.png"); }
        @Override public ResourceLocation getAnimationResource(VigilEntity e) { return id("animations/vigil.animation.json"); }
    }
}
