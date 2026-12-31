package com.crimsonmoon;

import net.minecraft.core.Holder;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.effect.MobEffect;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.ArmorItem;
import net.minecraft.world.item.ArmorMaterial;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.crafting.Ingredient;

import java.util.EnumMap;
import java.util.List;
import java.util.Map;

/** The five armour sets, their stats and what wearing all four pieces does. */
public final class ArmorSets {
    public static final List<String> IDS = List.of("amatsu", "tsukikage", "gekko", "shingetsu", "kaiki");
    private static final Map<String, String> WEAPON = Map.of("amatsu", "amatsu_hizuki", "tsukikage", "tsukikage_tanto",
            "gekko", "gekko_yari", "shingetsu", "shingetsu_scythe", "kaiki", "kaiki_maul");

    private ArmorSets() {}

    static Holder<ArmorMaterial> material(String set) {
        Map<ArmorItem.Type, Integer> defense = new EnumMap<>(ArmorItem.Type.class);
        // above netherite (3/8/6/3, toughness 3, knockback resistance 0.1)
        defense.put(ArmorItem.Type.HELMET, 5);
        defense.put(ArmorItem.Type.CHESTPLATE, 10);
        defense.put(ArmorItem.Type.LEGGINGS, 8);
        defense.put(ArmorItem.Type.BOOTS, 5);
        // no vanilla layers: the 3D pieces are drawn by CrimsonArmorLayer
        return Holder.direct(new ArmorMaterial(defense, 20, SoundEvents.ARMOR_EQUIP_NETHERITE,
                () -> Ingredient.of(Items.NETHERITE_INGOT), List.of(), 5.0F, set.equals("kaiki") ? 0.25F : 0.15F));
    }

    /** The set worn in all four slots, or null. */
    public static String fullSet(LivingEntity entity) {
        String set = null;
        for (EquipmentSlot slot : new EquipmentSlot[] {EquipmentSlot.HEAD, EquipmentSlot.CHEST, EquipmentSlot.LEGS, EquipmentSlot.FEET}) {
            if (!(entity.getItemBySlot(slot).getItem() instanceof CrimsonArmor armor)) return null;
            if (set != null && !set.equals(armor.set())) return null;
            set = armor.set();
        }
        return set;
    }

    static int cooldown(ServerPlayer player, CrimsonWeapon weapon, int ticks) {
        String set = fullSet(player);
        return set != null && CrimsonMoon.item(WEAPON.get(set)) == weapon ? ticks * 7 / 10 : ticks;
    }

    static void tick(MinecraftServer server) {
        for (ServerPlayer player : server.getPlayerList().getPlayers()) {
            String set = fullSet(player);
            if (set == null) continue;
            if (set.equals("gekko")) player.resetFallDistance();
            if (server.getTickCount() % 20 != 0) continue;
            switch (set) {
                case "amatsu" -> { give(player, MobEffects.DAMAGE_BOOST, 0); give(player, MobEffects.MOVEMENT_SPEED, 0); }
                case "tsukikage" -> { give(player, MobEffects.MOVEMENT_SPEED, 1); give(player, MobEffects.NIGHT_VISION, 0); }
                case "gekko" -> give(player, MobEffects.JUMP, 1);
                case "shingetsu" -> { give(player, MobEffects.REGENERATION, 0); give(player, MobEffects.NIGHT_VISION, 0); }
                default -> give(player, MobEffects.DAMAGE_RESISTANCE, 1);
            }
        }
    }

    private static void give(ServerPlayer player, Holder<MobEffect> effect, int level) {
        Fx.effect(player, effect, 260, level);
    }
}
