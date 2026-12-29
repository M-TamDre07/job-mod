package com.jobmod.client;

import com.jobmod.mod.CompanionEntity;
import net.minecraft.client.model.ModelPart;
import net.minecraft.client.render.entity.model.PlayerEntityModel;
import net.minecraft.util.math.MathHelper;

/** Model pemain ditambah pose: bekerja, duduk beristirahat, dan melambai. */
public class JobModel extends PlayerEntityModel<CompanionEntity> {
    public JobModel(ModelPart root, boolean slim) { super(root, slim); }

    @Override
    public void setAngles(CompanionEntity entity, float limbAngle, float limbDistance, float progress,
                          float headYaw, float headPitch) {
        super.setAngles(entity, limbAngle, limbDistance, progress, headYaw, headPitch);
        switch (entity.animation()) {
            case CompanionEntity.WORKING -> {
                rightArm.pitch = -1.1f + MathHelper.sin(progress * 0.6f) * 0.6f;
                leftArm.pitch = -0.3f;
                head.pitch += 0.25f;
            }
            case CompanionEntity.RESTING -> {
                rightLeg.pitch = leftLeg.pitch = -1.45f;
                rightLeg.yaw = 0.25f;
                leftLeg.yaw = -0.25f;
                rightArm.pitch = leftArm.pitch = -0.55f;
                head.pitch += 0.12f + MathHelper.sin(progress * 0.05f) * 0.05f;
            }
            case CompanionEntity.WAVING -> {
                rightArm.pitch = -2.7f;
                rightArm.roll = 0.3f + MathHelper.sin(progress * 0.8f) * 0.45f;
            }
            case CompanionEntity.DEPARTING -> {
                head.pitch += 0.35f + MathHelper.sin(progress * 0.15f) * 0.08f;
                rightArm.pitch = -0.25f;
                leftArm.pitch = -0.25f;
                rightArm.roll = -0.08f;
                leftArm.roll = 0.08f;
            }
            default -> { }
        }
        rightSleeve.copyTransform(rightArm);
        leftSleeve.copyTransform(leftArm);
        rightPants.copyTransform(rightLeg);
        leftPants.copyTransform(leftLeg);
        hat.copyTransform(head);
    }
}