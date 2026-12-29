package com.jobmod.mod;

import net.minecraft.entity.ai.goal.Goal;
import net.minecraft.server.world.ServerWorld;
import java.util.EnumSet;

/** Menjalankan antrean tugas; tertunda saat bertarung lalu dilanjutkan. */
final class TaskGoal extends Goal {
    private final CompanionEntity self;
    TaskGoal(CompanionEntity self) {
        this.self = self;
        setControls(EnumSet.of(Control.MOVE, Control.LOOK));
    }
    @Override public boolean canStart() { return self.hasActiveHire() && self.hasTasks() && !self.inCombat(); }
    @Override public boolean shouldContinue() { return canStart(); }
    @Override public boolean shouldRunEveryTick() { return true; }
    @Override public void stop() { self.getNavigation().stop(); }
    @Override
    public void tick() {
        Task task = self.currentTask();
        if (task == null) return;
        try {
            if (task.tick(self, (ServerWorld) self.getWorld())) {
                self.finish(task);
                Services.remember(self, "tugas", "Selesai " + task.describe(), true);
                if (!self.hasTasks()) self.say("Selesai " + task.describe() + ".");
            }
        } catch (TaskFailed e) {
            self.clearTasks();
            self.fail(e.getMessage());
            self.say(e.getMessage() + ".");
        }
    }
}