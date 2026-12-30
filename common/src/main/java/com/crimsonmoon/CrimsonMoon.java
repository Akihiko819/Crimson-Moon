package com.crimsonmoon;

import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.CreativeModeTab;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;

import java.util.LinkedHashMap;
import java.util.Map;

/** Shared by all three loaders. Each loader only registers what is built here. */
public final class CrimsonMoon {
    public static final String MOD_ID = "crimsonmoon";
    private static final Map<String, Item> ITEMS = new LinkedHashMap<>();

    private CrimsonMoon() {}

    public static ResourceLocation id(String path) {
        return ResourceLocation.fromNamespaceAndPath(MOD_ID, path);
    }

    /** Call only while the item registry is open. */
    public static Map<String, Item> createItems() {
        if (ITEMS.isEmpty()) {
            // name, attack damage bonus, attack speed
            add("amatsu_hizuki", 5, -2.2F, Abilities.KATANA);
            add("tsukikage_tanto", 2, -1.4F, Abilities.TANTO);
            add("gekko_yari", 4, -2.7F, Abilities.YARI);
            add("shingetsu_scythe", 5, -2.9F, Abilities.SCYTHE);
            add("kaiki_maul", 8, -3.3F, Abilities.MAUL);
            // hidden items that only exist to be drawn by the ability animations
            for (String sprite : Vfx.SPRITES) ITEMS.put(sprite, new Item(new Item.Properties()));
        }
        return ITEMS;
    }

    private static void add(String name, int damage, float speed, java.util.List<Ability> abilities) {
        ITEMS.put(name, new CrimsonWeapon(damage, speed, abilities));
    }

    static Item item(String name) {
        return ITEMS.get(name);
    }

    public static CreativeModeTab buildTab(CreativeModeTab.Builder builder) {
        return builder.title(Component.translatable("itemGroup." + MOD_ID))
                .icon(() -> new ItemStack(ITEMS.get("amatsu_hizuki")))
                .displayItems((parameters, output) -> ITEMS.values().stream()
                        .filter(item -> item instanceof CrimsonWeapon).forEach(output::accept))
                .build();
    }
}
