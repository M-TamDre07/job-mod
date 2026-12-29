package com.jobmod.client;

import com.jobmod.mod.CompanionEntity;
import com.jobmod.mod.JobMod;
import net.minecraft.client.model.*;
import net.minecraft.client.render.OverlayTexture;
import net.minecraft.client.render.RenderLayer;
import net.minecraft.client.render.VertexConsumerProvider;
import net.minecraft.client.render.entity.feature.FeatureRenderer;
import net.minecraft.client.render.entity.feature.FeatureRendererContext;
import net.minecraft.client.render.entity.model.PlayerEntityModel;
import net.minecraft.client.util.math.MatrixStack;
import net.minecraft.util.Identifier;

/** Ransel 3D di punggung; mengikuti gerak badan. */
class BackpackFeature extends FeatureRenderer<CompanionEntity, PlayerEntityModel<CompanionEntity>> {
    private static final Identifier TEXTURE = JobMod.id("textures/entity/backpack.png");
    private final ModelPart bag;
    BackpackFeature(FeatureRendererContext<CompanionEntity, PlayerEntityModel<CompanionEntity>> context) {
        super(context);
        ModelData data = new ModelData();
        data.getRoot().addChild("bag", ModelPartBuilder.create().uv(0, 0).cuboid(-4f, 1f, 2f, 8f, 9f, 4f), ModelTransform.NONE);
        data.getRoot().addChild("pocket", ModelPartBuilder.create().uv(0, 14).cuboid(-3f, 5f, 6f, 6f, 4f, 1f), ModelTransform.NONE);
        bag = TexturedModelData.of(data, 32, 32).createModel();
    }
    @Override
    public void render(MatrixStack matrices, VertexConsumerProvider vertices, int light, CompanionEntity entity,
                       float limbAngle, float limbDistance, float tickDelta, float progress, float headYaw, float headPitch) {
        if (entity.isInvisible()) return;
        matrices.push();
        getContextModel().body.rotate(matrices);
        bag.render(matrices, vertices.getBuffer(RenderLayer.getEntityCutoutNoCull(TEXTURE)), light, OverlayTexture.DEFAULT_UV);
        matrices.pop();
    }
}