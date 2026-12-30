package com.crimsonmoon;

import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.MobSpawnType;
import net.minecraft.world.entity.decoration.ArmorStand;
import net.minecraft.world.entity.animal.IronGolem;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.GameType;
import net.minecraft.world.phys.Vec3;

import java.util.ArrayList;
import java.util.List;

/**
 * Used only by the build server (environment variable CRIMSON_SELFTEST): shows off every armour set and boss,
 * makes the bosses fight and casts every ability, so crashes show up before anyone plays.
 */
final class SelfTest {
    static final boolean ENABLED = System.getenv("CRIMSON_SELFTEST") != null;
    private static int age;
    private static final List<CrimsonBoss> BOSSES = new ArrayList<>();

    private SelfTest() {}

    static void tick(MinecraftServer server) {
        ServerLevel level = server.overworld();
        ServerPlayer player = server.getPlayerList().getPlayers().stream().findFirst().orElse(null);
        if (server.isDedicatedServer() ? server.getTickCount() < 40 : player == null) return;
        age++;
        Vec3 base = new Vec3(0.5, level.getMinBuildHeight() + 4, 0.5);
        if (age == 1) {
            level.setChunkForced(0, 0, true);
            level.setDayTime(6000);
            if (player != null) {
                player.setGameMode(GameType.CREATIVE);
                view(player, base.add(0, 0.5, -1), 0, 5);
            }
        } else if (age == 40) {
            String[] weapons = {"amatsu_hizuki", "tsukikage_tanto", "gekko_yari", "shingetsu_scythe", "kaiki_maul"};
            String[] pieces = {"helmet", "chestplate", "leggings", "boots"};
            EquipmentSlot[] slots = {EquipmentSlot.HEAD, EquipmentSlot.CHEST, EquipmentSlot.LEGS, EquipmentSlot.FEET};
            for (int i = 0; i < 5; i++) {
                ArmorStand stand = new ArmorStand(level, base.x + 4 - i * 2, base.y, base.z + 4);
                stand.setYRot(180);
                stand.setShowArms(true);
                for (int k = 0; k < 4; k++) {
                    stand.setItemSlot(slots[k], new ItemStack(CrimsonMoon.item(ArmorSets.IDS.get(i) + "_" + pieces[k])));
                }
                stand.setItemSlot(EquipmentSlot.MAINHAND, new ItemStack(CrimsonMoon.item(weapons[i])));
                level.addFreshEntity(stand);
            }
            System.out.println("[selftest] armour stands placed");
        } else if (age == 500) {
            if (player != null) view(player, base.add(0, 2.5, -4), 0, 8);
            int x = 6;
            for (CrimsonBoss.Kind kind : CrimsonBoss.Kind.values()) {
                CrimsonBoss boss = CrimsonMoon.boss(kind.id).spawn(level, net.minecraft.core.BlockPos.containing(base.add(x, 0, 8)), MobSpawnType.COMMAND);
                if (boss == null) throw new IllegalStateException("boss did not spawn: " + kind.id);
                boss.setNoAi(true);
                boss.moveTo(base.x + x, base.y, base.z + 8, 180, 0);
                boss.setYHeadRot(180);
                boss.setYBodyRot(180);
                BOSSES.add(boss);
                x -= 6;
            }
            System.out.println("[selftest] bosses spawned");
        } else if (age == 900) {
            for (int i = 0; i < 3; i++) {
                IronGolem golem = EntityType.IRON_GOLEM.spawn(level, net.minecraft.core.BlockPos.containing(base.add(5 - i * 5, 0, 16)), MobSpawnType.COMMAND);
                if (golem != null) golem.setNoAi(true);
            }
            BOSSES.forEach(boss -> boss.setNoAi(false));
            System.out.println("[selftest] bosses fighting");
        } else if (age >= 1400 && age < 2400 && age % 40 == 0 && player != null) {
            List<Ability> all = new ArrayList<>();
            all.addAll(Abilities.KATANA);
            all.addAll(Abilities.TANTO);
            all.addAll(Abilities.YARI);
            all.addAll(Abilities.SCYTHE);
            all.addAll(Abilities.MAUL);
            int index = (age - 1400) / 40;
            if (index < all.size()) {
                view(player, base.add(0, 0.5, 9), 0, 12);
                all.get(index).cast().cast(player);
                System.out.println("[selftest] cast " + all.get(index).id());
            }
        } else if (age == 2500) {
            System.out.println("[selftest] PASSED");
            if (server.isDedicatedServer()) server.halt(false);
        }
    }

    private static void view(ServerPlayer player, Vec3 at, float yaw, float pitch) {
        player.teleportTo(player.server.overworld(), at.x, at.y, at.z, yaw, pitch);
    }
}
