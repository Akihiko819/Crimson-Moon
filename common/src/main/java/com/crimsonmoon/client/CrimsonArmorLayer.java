package com.crimsonmoon.client;

import com.crimsonmoon.ArmorSets;
import com.crimsonmoon.CrimsonArmor;
import com.crimsonmoon.CrimsonMoon;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import net.minecraft.client.model.HumanoidModel;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.model.geom.builders.LayerDefinition;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.entity.RenderLayerParent;
import net.minecraft.client.renderer.entity.layers.RenderLayer;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.ItemStack;

import java.util.HashMap;
import java.util.Map;
import java.util.function.Supplier;

/** Draws the 3D armour pieces on top of anything with a humanoid model. */
public class CrimsonArmorLayer<T extends LivingEntity, M extends HumanoidModel<T>> extends RenderLayer<T, M> {
    private static final int FULL_BRIGHT = 15728880;
    private static final Map<String, Supplier<LayerDefinition>> SHAPES = Map.of("amatsu", GearModels::amatsu,
            "tsukikage", GearModels::tsukikage, "gekko", GearModels::gekko, "shingetsu", GearModels::shingetsu, "kaiki", GearModels::kaiki);
    private final Map<String, ModelPart> baked = new HashMap<>();

    public CrimsonArmorLayer(RenderLayerParent<T, M> parent) {
        super(parent);
        for (String set : ArmorSets.IDS) baked.put(set, SHAPES.get(set).get().bakeRoot());
    }

    @Override
    public void render(PoseStack pose, MultiBufferSource buffers, int light, T entity, float limbSwing, float limbSwingAmount,
                       float partialTick, float age, float headYaw, float headPitch) {
        M body = getParentModel();
        piece(pose, buffers, light, entity, EquipmentSlot.HEAD, body, "head");
        piece(pose, buffers, light, entity, EquipmentSlot.CHEST, body, "body", "right_arm", "left_arm");
        piece(pose, buffers, light, entity, EquipmentSlot.LEGS, body, "waist", "right_leg", "left_leg");
        piece(pose, buffers, light, entity, EquipmentSlot.FEET, body, "right_boot", "left_boot");
    }

    private void piece(PoseStack pose, MultiBufferSource buffers, int light, T entity, EquipmentSlot slot, M body, String... bones) {
        ItemStack stack = entity.getItemBySlot(slot);
        if (!(stack.getItem() instanceof CrimsonArmor armor)) return;
        ModelPart root = baked.get(armor.set());
        for (String bone : bones) {
            ModelPart part = root.getChild(bone);
            part.copyFrom(switch (bone) {
                case "head" -> body.head;
                case "right_arm" -> body.rightArm;
                case "left_arm" -> body.leftArm;
                case "right_leg", "right_boot" -> body.rightLeg;
                case "left_leg", "left_boot" -> body.leftLeg;
                default -> body.body;
            });
            draw(part, pose, buffers.getBuffer(RenderType.armorCutoutNoCull(CrimsonMoon.id("textures/entity/armor/" + armor.set() + ".png"))), light);
            draw(part, pose, buffers.getBuffer(RenderType.eyes(CrimsonMoon.id("textures/entity/armor/" + armor.set() + "_glow.png"))), FULL_BRIGHT);
            if (stack.hasFoil()) draw(part, pose, buffers.getBuffer(RenderType.armorEntityGlint()), light);
        }
    }

    private static void draw(ModelPart part, PoseStack pose, VertexConsumer consumer, int light) {
        part.render(pose, consumer, light, OverlayTexture.NO_OVERLAY);
    }
}
