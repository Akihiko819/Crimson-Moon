package com.crimsonmoon;

import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.Difficulty;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.MobSpawnType;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.item.context.UseOnContext;

import java.util.List;

/** A sigil that calls a boss when used on the ground. */
public class SummonItem extends Item {
    private final String boss;

    SummonItem(String boss) {
        super(new Item.Properties().stacksTo(16).fireResistant());
        this.boss = boss;
    }

    @Override
    public InteractionResult useOn(UseOnContext context) {
        if (!(context.getLevel() instanceof ServerLevel level)) return InteractionResult.SUCCESS;
        if (level.getDifficulty() == Difficulty.PEACEFUL) {
            if (context.getPlayer() != null) context.getPlayer().displayClientMessage(
                    Component.translatable("crimsonmoon.peaceful").withStyle(ChatFormatting.GRAY), true);
            return InteractionResult.FAIL;
        }
        var pos = context.getClickedPos().relative(context.getClickedFace());
        CrimsonBoss spawned = CrimsonMoon.boss(boss).spawn(level, pos, MobSpawnType.MOB_SUMMONED);
        if (spawned == null) return InteractionResult.FAIL;
        spawned.arrive();
        level.playSound(null, pos, SoundEvents.WITHER_SPAWN, SoundSource.HOSTILE, 0.6F, 1.3F);
        if (context.getPlayer() == null || !context.getPlayer().isCreative()) context.getItemInHand().shrink(1);
        return InteractionResult.CONSUME;
    }

    @Override
    public void appendHoverText(ItemStack stack, Item.TooltipContext context, List<Component> tooltip, TooltipFlag flag) {
        tooltip.add(Component.translatable("crimsonmoon.sigil").withStyle(ChatFormatting.GRAY, ChatFormatting.ITALIC));
    }
}
