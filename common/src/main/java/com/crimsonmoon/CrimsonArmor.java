package com.crimsonmoon;

import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.ArmorItem;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;

import java.util.List;

public class CrimsonArmor extends ArmorItem {
    private final String set;

    CrimsonArmor(String set, ArmorItem.Type type) {
        super(ArmorSets.material(set), type, new Item.Properties().durability(type.getDurability(37)).fireResistant());
        this.set = set;
    }

    public String set() {
        return set;
    }

    @Override
    public void appendHoverText(ItemStack stack, Item.TooltipContext context, List<Component> tooltip, TooltipFlag flag) {
        tooltip.add(Component.translatable("crimsonmoon.set." + set).withStyle(ChatFormatting.RED));
        tooltip.add(Component.translatable("crimsonmoon.set.weapon").withStyle(ChatFormatting.GRAY));
    }
}
