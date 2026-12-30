package com.jobmod.mod;

import net.minecraft.entity.LivingEntity;
import net.minecraft.entity.ai.goal.Goal;
import net.minecraft.entity.mob.AbstractSkeletonEntity;
import net.minecraft.entity.mob.CreeperEntity;
import net.minecraft.entity.mob.PillagerEntity;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.entity.projectile.PersistentProjectileEntity;
import net.minecraft.entity.projectile.ProjectileUtil;
import net.minecraft.item.ItemStack;
import net.minecraft.item.Items;
import net.minecraft.sound.SoundEvents;
import net.minecraft.util.Hand;
import net.minecraft.util.math.Vec3d;

import java.util.EnumSet;

/** Pedang, busur, perisai, dan mundur untuk makan saat darah menipis. */
final class CombatGoal extends Goal {
    private final CompanionEntity self;
    private int cooldown, draw;

    CombatGoal(CompanionEntity self) {
        this.self = self;
        setControls(EnumSet.of(Control.MOVE, Control.LOOK));
    }

    @Override public boolean canStart() {
        LivingEntity t = self.getTarget();
        return !self.isSafetyOverrideActive() && t != null && t.isAlive();
    }

    @Override public boolean shouldContinue() {
        return canStart();
    }
    @Override public boolean shouldRunEveryTick() { return true; }
    @Override public void stop() {
        self.useBow = false;
        self.clearActiveItem();
        self.getNavigation().stop();
    }
    @Override
    public void tick() {
        LivingEntity target = self.getTarget();
        if (target == null) return;
        self.getLookControl().lookAt(target, 30, 30);
        double distance = self.distanceTo(target);
        if (cooldown > 0) cooldown--;
        boolean weak = self.getHealth() < self.getMaxHealth() * self.personality().retreatAt;
        boolean hasBow = self.has(Items.BOW) && self.has(Items.ARROW);
        boolean creeperClose = target instanceof CreeperEntity && distance < 6;
        if (weak || creeperClose) {
            self.useBow = false;
            self.clearActiveItem();
            Vec3d away = self.getPos().subtract(target.getPos()).normalize().multiply(8).add(self.getPos());
            if (self.age % 10 == 0) self.getNavigation().startMovingTo(away.x, away.y, away.z, 1.35);
            if (weak) self.eat();
            return;
        }
        self.useBow = hasBow && (distance > 6 || target instanceof CreeperEntity);
        if (self.useBow) { shoot(target, distance); return; }
        draw = 0;
        if (target instanceof CreeperEntity) { self.setTarget(null); return; }
        boolean ranged = target instanceof AbstractSkeletonEntity || target instanceof PillagerEntity;
        if (ranged && distance > 3 && self.has(Items.SHIELD)) {
            if (!self.isUsingItem()) self.setCurrentHand(Hand.OFF_HAND);
        } else self.clearActiveItem();
        if (self.age % 10 == 0) self.getNavigation().startMovingTo(target, 1.2);
        if (distance <= 2.4 + target.getWidth() / 2 && cooldown == 0) {
            self.clearActiveItem();
            self.swingHand(Hand.MAIN_HAND);
            self.tryAttack(target);
            self.exhaust(0.3f);
            cooldown = (int) (18 * self.speedFactor("combat_defense"));
        }
    }

    private void shoot(LivingEntity target, double distance) {
        if (distance > 16 || !self.canSee(target)) {
            if (self.age % 10 == 0) self.getNavigation().startMovingTo(target, 1.0);
            return;
        }
        self.getNavigation().stop();
        if (ownerInTheWay(target) || ++draw < 25) return;
        draw = 0;
        ItemStack arrow = self.stack(Items.ARROW);
        if (arrow.isEmpty()) return;
        PersistentProjectileEntity shot = ProjectileUtil.createArrowProjectile(self, arrow.copyWithCount(1), 1.0f);
        double dx = target.getX() - self.getX();
        double dz = target.getZ() - self.getZ();
        double dy = target.getBodyY(0.33) - shot.getY();
        shot.setVelocity(dx, dy + Math.sqrt(dx * dx + dz * dz) * 0.2, dz, 1.6f, 4.0f);
        self.getWorld().spawnEntity(shot);
        self.playSound(SoundEvents.ENTITY_ARROW_SHOOT, 1.0f, 1.0f);
        self.take(Items.ARROW, 1);
        self.wearOut(self.stack(Items.BOW));
    }

    /** Jangan menembak bila teman berada di garis tembak. */
    private boolean ownerInTheWay(LivingEntity target) {
        if (self.owner() == null) return false;
        PlayerEntity owner = self.getWorld().getPlayerByUuid(self.owner());
        if (owner == null) return false;
        Vec3d from = self.getEyePos(), line = target.getEyePos().subtract(from);
        double t = owner.getEyePos().subtract(from).dotProduct(line) / Math.max(0.01, line.lengthSquared());
        return t > 0 && t < 1 && from.add(line.multiply(t)).distanceTo(owner.getEyePos()) < 1.8;
    }
}