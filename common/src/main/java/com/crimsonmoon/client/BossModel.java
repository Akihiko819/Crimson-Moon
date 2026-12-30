package com.crimsonmoon.client;

import com.crimsonmoon.CrimsonBoss;
import net.minecraft.client.model.HumanoidModel;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.util.Mth;

/** A humanoid with the bosses' own silhouettes and attack poses. */
public class BossModel extends HumanoidModel<CrimsonBoss> {
    public BossModel(ModelPart root) {
        super(root);
    }

    @Override
    public void setupAnim(CrimsonBoss boss, float limbSwing, float limbSwingAmount, float age, float headYaw, float headPitch) {
        super.setupAnim(boss, limbSwing, limbSwingAmount, age, headYaw, headPitch);
        float breathe = Mth.sin(age * 0.08F);
        rightArm.zRot += 0.08F + breathe * 0.04F;
        leftArm.zRot -= 0.08F + breathe * 0.04F;
        switch (boss.pose()) {
            case CrimsonBoss.DASH -> {
                body.xRot = 0.35F;
                rightArm.xRot = 0.5F;
                rightArm.yRot = -0.9F;
                leftArm.xRot = -0.6F;
                leftArm.yRot = 0.6F;
                rightLeg.xRot = -0.7F;
                leftLeg.xRot = 0.8F;
            }
            case CrimsonBoss.RAISE -> {
                rightArm.xRot = -2.8F + breathe * 0.1F;
                leftArm.xRot = -2.8F - breathe * 0.1F;
                rightArm.zRot = 0.2F;
                leftArm.zRot = -0.2F;
                head.xRot = -0.3F;
            }
            case CrimsonBoss.SWEEP -> {
                float swing = Mth.sin(age * 0.55F);
                rightArm.xRot = -1.4F;
                rightArm.yRot = swing * 1.1F;
                leftArm.xRot = -0.9F;
                body.yRot = swing * 0.3F;
            }
            default -> { }
        }
        if (boss.kind() == CrimsonBoss.Kind.MOON_REAPER) {
            // it drifts: no walking legs, just the robe swaying
            rightLeg.xRot = 0.15F + breathe * 0.08F;
            leftLeg.xRot = 0.22F - breathe * 0.06F;
        }
        hat.copyFrom(head);
    }
}
