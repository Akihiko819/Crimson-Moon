package com.crimsonmoon;

import net.minecraft.ChatFormatting;
import net.minecraft.core.component.DataComponents;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResultHolder;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.SwordItem;
import net.minecraft.world.item.Tiers;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.item.component.CustomData;
import net.minecraft.world.level.Level;

import java.util.List;

/** Right-click casts the selected ability, sneak + right-click selects the next one. */
public class CrimsonWeapon extends SwordItem {
    private static final String KEY = "crimson_ability";
    private final List<Ability> abilities;

    public CrimsonWeapon(int damage, float speed, List<Ability> abilities) {
        super(Tiers.NETHERITE, new Item.Properties()
                .attributes(SwordItem.createAttributes(Tiers.NETHERITE, damage, speed))
                .fireResistant());
        this.abilities = abilities;
    }

    private int selected(ItemStack stack) {
        CompoundTag tag = stack.getOrDefault(DataComponents.CUSTOM_DATA, CustomData.EMPTY).copyTag();
        return Math.floorMod(tag.getInt(KEY), abilities.size());
    }

    private static Component name(Ability ability) {
        return Component.translatable("ability.crimsonmoon." + ability.id());
    }

    @Override
    public InteractionResultHolder<ItemStack> use(Level level, Player player, InteractionHand hand) {
        ItemStack stack = player.getItemInHand(hand);
        if (player instanceof ServerPlayer serverPlayer) {
            if (player.isShiftKeyDown()) {
                int next = (selected(stack) + 1) % abilities.size();
                CompoundTag tag = stack.getOrDefault(DataComponents.CUSTOM_DATA, CustomData.EMPTY).copyTag();
                tag.putInt(KEY, next);
                stack.set(DataComponents.CUSTOM_DATA, CustomData.of(tag));
                player.displayClientMessage(Component.translatable("crimsonmoon.selected", name(abilities.get(next)))
                        .withStyle(ChatFormatting.RED), true);
            } else {
                cast(serverPlayer, abilities.get(selected(stack)));
            }
        }
        return InteractionResultHolder.sidedSuccess(stack, level.isClientSide());
    }

    private void cast(ServerPlayer player, Ability ability) {
        int wait = Scheduler.cooldownLeft(player, ability.id());
        if (wait > 0) {
            player.displayClientMessage(Component.translatable("crimsonmoon.cooldown", name(ability), (wait + 19) / 20)
                    .withStyle(ChatFormatting.GRAY), true);
            return;
        }
        if (ability.cast().cast(player)) {
            player.swing(InteractionHand.MAIN_HAND, true);
            Scheduler.startCooldown(player, ability.id(), ArmorSets.cooldown(player, this, ability.cooldownSeconds() * 20));
            player.displayClientMessage(name(ability).copy().withStyle(ChatFormatting.DARK_RED, ChatFormatting.BOLD), true);
        }
    }

    @Override
    public void appendHoverText(ItemStack stack, Item.TooltipContext context, List<Component> tooltip, TooltipFlag flag) {
        int current = selected(stack);
        for (int i = 0; i < abilities.size(); i++) {
            tooltip.add(Component.literal(i == current ? "> " : "  ").append(name(abilities.get(i)))
                    .withStyle(i == current ? ChatFormatting.RED : ChatFormatting.DARK_GRAY));
        }
        tooltip.add(Component.translatable("crimsonmoon.hint").withStyle(ChatFormatting.GRAY, ChatFormatting.ITALIC));
    }
}
