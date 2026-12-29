package com.jobmod.client;

import com.jobmod.mod.CompanionEntity;
import com.jobmod.mod.JobMod;
import net.minecraft.client.render.entity.BipedEntityRenderer;
import net.minecraft.client.render.entity.EntityRendererFactory;
import net.minecraft.client.render.entity.feature.ArmorFeatureRenderer;
import net.minecraft.client.render.entity.model.ArmorEntityModel;
import net.minecraft.client.render.entity.model.EntityModelLayers;
import net.minecraft.client.render.entity.model.PlayerEntityModel;
import net.minecraft.util.Identifier;
import net.minecraft.util.math.Vec3d;

/** Model humanoid pemain (Job memakai lengan ramping) lengkap dengan armor dan item di tangan. */
public class CompanionRenderer extends BipedEntityRenderer<CompanionEntity, PlayerEntityModel<CompanionEntity>> {
    private static final Identifier JOB = JobMod.id("textures/entity/job.png");
    private static final Identifier TASKA = JobMod.id("textures/entity/taska.png");
    public CompanionRenderer(EntityRendererFactory.Context ctx, boolean slim) {
        super(ctx, new JobModel(ctx.getPart(slim ? EntityModelLayers.PLAYER_SLIM : EntityModelLayers.PLAYER), slim), 0.5f);
        addFeature(new BackpackFeature(this));
        addFeature(new ArmorFeatureRenderer<>(this,
                new ArmorEntityModel<>(ctx.getPart(slim ? EntityModelLayers.PLAYER_SLIM_INNER_ARMOR : EntityModelLayers.PLAYER_INNER_ARMOR)),
                new ArmorEntityModel<>(ctx.getPart(slim ? EntityModelLayers.PLAYER_SLIM_OUTER_ARMOR : EntityModelLayers.PLAYER_OUTER_ARMOR)),
                ctx.getModelManager()));
    }
    /** Saat beristirahat badannya diturunkan agar tampak duduk. */
    @Override public Vec3d getPositionOffset(CompanionEntity entity, float tickDelta) {
        return entity.animation() == CompanionEntity.RESTING ? new Vec3d(0, -0.62, 0) : Vec3d.ZERO;
    }
    @Override public Identifier getTexture(CompanionEntity entity) {
        return entity.getType() == com.jobmod.mod.ModContent.TASKA ? TASKA : JOB;
    }
}