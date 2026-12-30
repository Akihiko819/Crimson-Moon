package com.crimsonmoon;

import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.MobCategory;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.item.ArmorItem;
import net.minecraft.world.item.CreativeModeTab;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;

import java.util.LinkedHashMap;
import java.util.Map;

/** Shared by all three loaders. Each loader only registers what is built here. */
public final class CrimsonMoon {
    public static final String MOD_ID = "crimsonmoon";
    private static final Map<String, Item> ITEMS = new LinkedHashMap<>();

    private static final Map<String, EntityType<CrimsonBoss>> BOSSES = new LinkedHashMap<>();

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
            for (String set : ArmorSets.IDS) {
                for (ArmorItem.Type type : new ArmorItem.Type[] {ArmorItem.Type.HELMET, ArmorItem.Type.CHESTPLATE,
                        ArmorItem.Type.LEGGINGS, ArmorItem.Type.BOOTS}) {
                    ITEMS.put(set + "_" + type.getName(), new CrimsonArmor(set, type));
                }
            }
            for (CrimsonBoss.Kind kind : CrimsonBoss.Kind.values()) ITEMS.put(kind.id + "_sigil", new SummonItem(kind.id));
            // hidden items that only exist to be drawn by the ability animations
            for (String sprite : Vfx.SPRITES) ITEMS.put(sprite, new Item(new Item.Properties()));
        }
        return ITEMS;
    }

    private static void add(String name, int damage, float speed, java.util.List<Ability> abilities) {
        ITEMS.put(name, new CrimsonWeapon(damage, speed, abilities));
    }

    /** Call only while the entity type registry is open. */
    public static Map<String, EntityType<CrimsonBoss>> createEntities() {
        if (BOSSES.isEmpty()) {
            for (CrimsonBoss.Kind kind : CrimsonBoss.Kind.values()) {
                BOSSES.put(kind.id, EntityType.Builder.<CrimsonBoss>of(CrimsonBoss::new, MobCategory.MONSTER)
                        .sized(kind.width, kind.height).eyeHeight(kind.height * 0.82F).clientTrackingRange(10).fireImmune()
                        .build(MOD_ID + ":" + kind.id));
            }
        }
        return BOSSES;
    }

    public static AttributeSupplier.Builder bossAttributes(String id) {
        return CrimsonBoss.attributes(CrimsonBoss.Kind.valueOf(id.toUpperCase(java.util.Locale.ROOT)));
    }

    static EntityType<CrimsonBoss> boss(String id) {
        return BOSSES.get(id);
    }

    public static Item item(String name) {
        return ITEMS.get(name);
    }

    public static CreativeModeTab buildTab(CreativeModeTab.Builder builder) {
        return builder.title(Component.translatable("itemGroup." + MOD_ID))
                .icon(() -> new ItemStack(ITEMS.get("amatsu_hizuki")))
                .displayItems((parameters, output) -> ITEMS.values().stream()
                        .filter(item -> item instanceof CrimsonWeapon || item instanceof CrimsonArmor || item instanceof SummonItem).forEach(output::accept))
                .build();
    }
}
