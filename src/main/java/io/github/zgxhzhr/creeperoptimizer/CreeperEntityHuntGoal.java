/*
 * This Source Code Form is subject to the terms of the Mozilla Public
 * License, v. 2.0. If a copy of the MPL was not distributed with this
 * file, You can obtain one at https://mozilla.org/MPL/2.0/.
 */
package io.github.zgxhzhr.creeperoptimizer;

import java.util.EnumSet;
import javax.annotation.Nullable;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.goal.Goal;
import net.minecraft.world.entity.monster.Creeper;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.Vec3;

/**
 * Chases configured non-player creature targets that were locked on through walls (or at long
 * range). When the route to the target is blocked, the creeper detonates on the obstacle just like
 * the block-target goal, clearing the way for the creepers behind it. Close-range fusing is handed
 * over to {@link CreeperSwellGoal} (priority 2).
 */
public final class CreeperEntityHuntGoal extends Goal {
    private static final double MOVE_SPEED = 1.0D;
    private static final int PROGRESS_CHECK_INTERVAL = 10;
    private static final double STUCK_MOVEMENT_SQR = 0.01D;

    private final Creeper creeper;
    @Nullable
    private LivingEntity target;
    @Nullable
    private TargetRules rules;
    private boolean detonating;
    private int blockedTicks;
    private int progressTimer;
    private Vec3 lastProgressPos = Vec3.ZERO;

    public CreeperEntityHuntGoal(Creeper creeper) {
        this.creeper = creeper;
        this.setFlags(EnumSet.of(Goal.Flag.MOVE, Goal.Flag.LOOK));
    }

    @Override
    public boolean canUse() {
        if (!(this.creeper.level() instanceof ServerLevel)) {
            return false;
        }
        if (!Config.ENABLED.get() || !Config.ENTITY_TARGETS_ENABLED.get()) {
            return false;
        }
        if (!this.creeper.isAlive() || CreeperActions.isPriming(this.creeper)) {
            return false;
        }
        if (CreeperActions.inSpawnGrace(this.creeper)) {
            return false;
        }
        LivingEntity candidate = this.creeper.getTarget();
        if (candidate == null
                || candidate == this.creeper
                || candidate instanceof Player
                || !candidate.isAlive()
                || candidate.level() != this.creeper.level()) {
            return false;
        }
        TargetRules currentRules = TargetRules.current();
        if (!currentRules.hasEntityTargets() || !currentRules.isTargetEntity(candidate.getType())) {
            return false;
        }
        if (this.creeper.distanceToSqr(candidate) < 9.0D) {
            // Already within vanilla fuse range: the swell goal is the right tool.
            return false;
        }
        this.target = candidate;
        this.rules = currentRules;
        return true;
    }

    @Override
    public boolean canContinueToUse() {
        if (!this.creeper.isAlive()) {
            return false;
        }
        if (this.detonating) {
            return true;
        }
        if (!Config.ENABLED.get() || !Config.ENTITY_TARGETS_ENABLED.get()) {
            return false;
        }
        if (this.target == null || this.rules == null) {
            return false;
        }
        if (this.creeper.getTarget() != this.target) {
            // Target changed or was cleared; another goal owns the creeper now.
            return false;
        }
        if (!this.target.isAlive() || this.target.isRemoved()) {
            return false;
        }
        if (CreeperActions.isPriming(this.creeper)) {
            return false;
        }
        // Hand over to the swell goal once we are close enough to start fusing.
        return this.creeper.distanceToSqr(this.target) >= 9.0D;
    }

    @Override
    public void start() {
        this.detonating = false;
        this.blockedTicks = 0;
        this.progressTimer = 0;
        this.lastProgressPos = this.creeper.position();
        if (!(this.creeper.level() instanceof ServerLevel level) || this.target == null) {
            return;
        }
        if (!this.beginChase()) {
            this.onRouteBlocked(level);
        }
    }

    @Override
    public void stop() {
        this.creeper.getNavigation().stop();
        this.target = null;
        this.rules = null;
        this.detonating = false;
        this.blockedTicks = 0;
        this.progressTimer = 0;
    }

    @Override
    public boolean requiresUpdateEveryTick() {
        return true;
    }

    @Override
    public void tick() {
        if (!(this.creeper.level() instanceof ServerLevel level)) {
            return;
        }
        if (this.detonating) {
            this.creeper.getNavigation().stop();
            return;
        }
        if (this.target == null) {
            return;
        }
        if (this.creeper.distanceToSqr(this.target) < 9.0D) {
            // The swell goal (priority 2) replaces this goal on the next goal update.
            return;
        }
        if (this.creeper.getNavigation().isDone()) {
            // Either a partial path ended at an obstacle, or the moving target needs a new path.
            if (!this.beginChase()) {
                this.onRouteBlocked(level);
                return;
            }
        }

        this.creeper.getLookControl().setLookAt(this.target, 30.0F, 30.0F);

        this.progressTimer++;
        if (this.progressTimer >= PROGRESS_CHECK_INTERVAL) {
            Vec3 now = this.creeper.position();
            if (now.distanceToSqr(this.lastProgressPos) < STUCK_MOVEMENT_SQR) {
                this.blockedTicks += PROGRESS_CHECK_INTERVAL;
            } else {
                this.blockedTicks = 0;
            }
            this.lastProgressPos = now;
            this.progressTimer = 0;
            if (this.blockedTicks >= Config.PATH_BLOCKED_TICKS.get()) {
                this.onRouteBlocked(level);
            }
        }
    }

    /**
     * Starts or continues pathing to the current target. {@code moveTo(Entity)} returns false only
     * when there is no usable path (or the resulting path is empty), which counts as blocked.
     */
    private boolean beginChase() {
        if (this.target == null) {
            return false;
        }
        if (this.creeper.distanceToSqr(this.target) < 9.0D) {
            return true;
        }
        return this.creeper.getNavigation().moveTo(this.target, MOVE_SPEED);
    }

    private void onRouteBlocked(ServerLevel level) {
        if (Config.PATH_BLOCKED_DETONATION.get()) {
            this.detonating = true;
            this.creeper.getNavigation().stop();
            if (this.target != null && TargetRules.current().isTargetEntity(this.target.getType())) {
                SiegeEscalation.prepareEntity(this.creeper, this.target);
            }
            CreeperActions.markCreatureHuntPrime(this.creeper);
            // Prime the fuse instead of exploding silently on the spot.
            this.creeper.ignite();
        } else {
            this.target = null;
            this.creeper.getNavigation().stop();
        }
    }
}
