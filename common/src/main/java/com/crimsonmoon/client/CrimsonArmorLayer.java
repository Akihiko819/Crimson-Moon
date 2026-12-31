package com.crimsonmoon.client;

import com.crimsonmoon.ArmorSets;
import com.crimsonmoon.CrimsonArmor;
import com.crimsonmoon.CrimsonMoon;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.math.Axis;
import net.minecraft.client.Minecraft;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.world.entity.HumanoidArm;
import net.minecraft.world.item.ItemDisplayContext;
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
    private float swing;
    private float time;

    public CrimsonArmorLayer(RenderLayerParent<T, M> parent) {
        super(parent);
        for (String set : ArmorSets.IDS) baked.put(set, SHAPES.get(set).get().bakeRoot());
    }

    @Override
    public void render(PoseStack pose, MultiBufferSource buffers, int light, T entity, float limbSwing, float limbSwingAmount,
                       float partialTick, float age, float headYaw, float headPitch) {
        M body = getParentModel();
        swing = limbSwingAmount;
        time = age;
        piece(pose, buffers, light, entity, EquipmentSlot.HEAD, body, "head");
        piece(pose, buffers, light, entity, EquipmentSlot.CHEST, body, "body", "right_arm", "left_arm", "cape");
        piece(pose, buffers, light, entity, EquipmentSlot.LEGS, body, "waist", "right_leg", "left_leg");
        piece(pose, buffers, light, entity, EquipmentSlot.FEET, body, "right_boot", "left_boot");
        offhandFang(pose, buffers, light, entity, body);
    }

    private void piece(PoseStack pose, MultiBufferSource buffers, int light, T entity, EquipmentSlot slot, M body, String... bones) {
        float swing = this.swing;
        float time = this.time;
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
            if (bone.equals("cape")) {
                // the cloth hangs from the shoulders and lifts as the wearer moves
                part.z += 2.6F * (float) Math.cos(body.body.xRot);
                part.y += 2.6F * (float) Math.sin(body.body.xRot);
                part.xRot += 0.07F + Math.min(swing, 1.0F) * 0.85F + (float) Math.sin(time * 0.09F) * 0.025F;
            }
            draw(part, pose, buffers.getBuffer(RenderType.armorCutoutNoCull(CrimsonMoon.id("textures/entity/armor/" + armor.set() + ".png"))), light);
            draw(part, pose, buffers.getBuffer(RenderType.eyes(CrimsonMoon.id("textures/entity/armor/" + armor.set() + "_glow.png"))), FULL_BRIGHT);
            if (stack.hasFoil()) draw(part, pose, buffers.getBuffer(RenderType.armorEntityGlint()), light);
        }
    }

    /** Tsukikage is a pair: show the twin in an empty off hand (third person). */
    private void offhandFang(PoseStack pose, MultiBufferSource buffers, int light, T entity, M body) {
        ItemStack main = entity.getMainHandItem();
        if (entity.isInvisible() || !entity.getOffhandItem().isEmpty()
                || !BuiltInRegistries.ITEM.getKey(main.getItem()).equals(CrimsonMoon.id("tsukikage_tanto"))) return;
        boolean leftHanded = entity.getMainArm() == HumanoidArm.RIGHT;
        pose.pushPose();
        (leftHanded ? body.leftArm : body.rightArm).translateAndRotate(pose);
        pose.mulPose(Axis.XP.rotationDegrees(-90.0F));
        pose.mulPose(Axis.YP.rotationDegrees(180.0F));
        pose.translate((leftHanded ? -1 : 1) / 16.0F, 0.125F, -0.625F);
        Minecraft.getInstance().gameRenderer.itemInHandRenderer.renderItem(entity, main,
                leftHanded ? ItemDisplayContext.THIRD_PERSON_LEFT_HAND : ItemDisplayContext.THIRD_PERSON_RIGHT_HAND,
                leftHanded, pose, buffers, light);
        pose.popPose();
    }

    private static void draw(ModelPart part, PoseStack pose, VertexConsumer consumer, int light) {
        part.render(pose, consumer, light, OverlayTexture.NO_OVERLAY);
    }
}
