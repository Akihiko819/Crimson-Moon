package com.vigilmod.client;

import com.mojang.blaze3d.systems.RenderSystem;
import com.vigilmod.VigilConfig;
import com.vigilmod.VigilMod;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.resources.sounds.SimpleSoundInstance;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

/** The on-screen half of a jumpscare. */
@Mod.EventBusSubscriber(modid = VigilMod.ID, value = Dist.CLIENT)
public final class ClientHaunt {
    private static final ResourceLocation FACE = new ResourceLocation(VigilMod.ID, "textures/gui/jumpscare.png");
    private static final int LENGTH = 24;
    private static int ticks;

    public static void start() {
        ticks = LENGTH;
        Minecraft.getInstance().getSoundManager().play(SimpleSoundInstance.forUI(VigilMod.JUMPSCARE.get(), 1.0F, 1.0F));
    }

    @SubscribeEvent
    public static void tick(TickEvent.ClientTickEvent event) {
        if (event.phase == TickEvent.Phase.END && ticks > 0 && !Minecraft.getInstance().isPaused()) ticks--;
    }

    public static void draw(GuiGraphics g, float partialTick, int width, int height) {
        if (ticks <= 0 || !VigilConfig.SCARE_OVERLAY.get()) return;
        float left = Math.max(0, ticks - partialTick);
        float alpha = Mth.clamp(left / 8F, 0, 1);
        int size = (int) (height * (1.15F + (LENGTH - left) * 0.03F));  // lunges toward you
        int x = (width - size) / 2 + (int) (Mth.sin(left * 2.9F) * 7);
        int y = (height - size) / 2 + (int) (Mth.cos(left * 3.7F) * 7);
        g.fill(0, 0, width, height, (int) (alpha * 220) << 24);
        RenderSystem.enableBlend();
        g.setColor(1, 1, 1, alpha);
        g.blit(FACE, x, y, size, size, 0, 0, 512, 512, 512, 512);
        g.setColor(1, 1, 1, 1);
        RenderSystem.disableBlend();
    }
}
