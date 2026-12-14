/*
 * This Source Code Form is subject to the terms of the Mozilla Public
 * License, v. 2.0. If a copy of the MPL was not distributed with this
 * file, You can obtain one at https://mozilla.org/MPL/2.0/.
 */
package io.github.zgxhzhr.creeperoptimizer;

import java.util.EnumSet;
import javax.annotation.Nullable;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.ai.goal.Goal;
import net.minecraft.world.entity.monster.Creeper;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.pathfinder.Path;
import net.minecraft.world.phys.Vec3;

/**
 * Makes a creeper seek nearby target blocks (special containers first), walk up to them and
 * light its fuse. If the route is blocked it detonates on the spot so the rest of the pack can
 * keep going.
 */
public final class CreeperBlockTargetGoal extends Goal {
    private static final double MOVE_SPEED = 1.0D;
    private static final int PROGRESS_CHECK_INTERVAL = 10;
    private static final double STUCK_MOVEMENT_SQR = 0.01D;

    private final Creeper creeper;
    @Nullable
    private BlockPos target;
    @Nullable
    private TargetRules rules;
    private boolean detonating;
    private int scanCooldown;
    private int blockedTicks;
    private int progressTimer;
    private Vec3 lastProgressPos = Vec3.ZERO;

    public CreeperBlockTargetGoal(Creeper creeper) {
        this.creeper = creeper;
        this.setFlags(EnumSet.of(Goal.Flag.MOVE, Goal.Flag.LOOK));
        // Stagger the first scan so a large group does not scan on the exact same tick.
        this.scanCooldown = 5 + creeper.getRandom().nextInt(20);
    }

    @Override
    public boolean canUse() {
        if (!(this.creeper.level() instanceof ServerLevel level)) {
            return false;
        }
        if (!Config.ENABLED.get() || !Config.BLOCK_TARGETS_ENABLED.get()) {
            return false;
        }
        if (!this.creeper.isAlive() || CreeperActions.isPriming(this.creeper)) {
            return false;
        }
        if (this.target != null && this.rules != null) {
            BlockState state = level.getBlockState(this.target);
            if (this.rules.isStillTarget(level, this.target, state)) {
                return true;
            }
            this.target = null;
            this.rules = null;
            this.scanCooldown = 0;
        }
        if (this.scanCooldown > 0) {
            this.scanCooldown--;
            return false;
        }

        TargetRules current = TargetRules.current();
        this.scanCooldown = Config.SCAN_INTERVAL_TICKS.get() + this.creeper.getRandom().nextInt(10);
        if (!current.hasBlockTargets()) {
            return false;
        }
        BlockPos found = this.findTarget(level, current);
        if (found == null) {
            return false;
        }
        this.target = found;
        this.rules = current;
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
        if (!Config.ENABLED.get() || !Config.BLOCK_TARGETS_ENABLED.get()) {
            return false;
        }
        if (this.target == null || this.rules == null) {
            return false;
        }
        if (!(this.creeper.level() instanceof ServerLevel level)) {
            return false;
        }
        // Lit by a player or vanilla SwellGoal: let the vanilla fuse run.
        if (CreeperActions.isPriming(this.creeper)) {
            return false;
        }
        BlockState state = level.getBlockState(this.target);
        return this.rules.isStillTarget(level, this.target, state);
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
        if (!this.beginPathing(level, this.target)) {
            this.onRouteBlocked(level);
        }
    }

    @Override
    public void stop() {
        boolean wasGoingSomewhere = this.target != null || this.rules != null;
        this.creeper.getNavigation().stop();
        this.target = null;
        this.rules = null;
        this.detonating = false;
        this.blockedTicks = 0;
        this.progressTimer = 0;
        if (wasGoingSomewhere) {
            // Target destroyed or goal interrupted: look for a new target right away.
            this.scanCooldown = 0;
        }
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
        if (this.target == null || this.rules == null) {
            return;
        }
        if (this.isWithinDetonationRange(this.target)) {
            if (this.rules.isStillTarget(level, this.target, level.getBlockState(this.target))) {
                this.ignite();
            } else {
                this.target = null;
            }
            return;
        }
        if (this.creeper.getNavigation().isDone()) {
            // Partial path ran out (or the path was empty) before we got close enough.
            this.onRouteBlocked(level);
            return;
        }

        this.creeper.getLookControl().setLookAt(
                this.target.getX() + 0.5D, this.target.getY() + 0.5D, this.target.getZ() + 0.5D);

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
     * Tries to path to the target. A partial path is accepted: the creeper walks up to the
     * obstacle and then detonates there, which is what clears the way for the creepers behind it.
     *
     * @return false if no usable path exists at all (immediate blocked route)
     */
    private boolean beginPathing(ServerLevel level, BlockPos pos) {
        if (this.isWithinDetonationRange(pos)) {
            this.ignite();
            return true;
        }
        Path path = this.creeper.getNavigation().createPath(pos, 1);
        if (path == null) {
            return false;
        }
        return this.creeper.getNavigation().moveTo(path, MOVE_SPEED);
    }

    private void ignite() {
        this.detonating = true;
        this.creeper.getNavigation().stop();
        this.creeper.ignite();
    }

    private void onRouteBlocked(ServerLevel level) {
        if (Config.PATH_BLOCKED_DETONATION.get()) {
            this.detonating = true;
            this.creeper.getNavigation().stop();
            CreeperActions.queueInstantDetonation(level, this.creeper);
        } else {
            // Give up on this target and retry after a normal scan interval.
            this.target = null;
            this.rules = null;
            this.creeper.getNavigation().stop();
            this.scanCooldown = Config.SCAN_INTERVAL_TICKS.get() + this.creeper.getRandom().nextInt(10);
        }
    }

    private boolean isWithinDetonationRange(BlockPos pos) {
        double maxDistance = Config.DETONATION_DISTANCE.get();
        return this.creeper.distanceToSqr(pos.getX() + 0.5D, pos.getY() + 0.5D, pos.getZ() + 0.5D)
                <= maxDistance * maxDistance;
    }

    /**
     * Scans a cylinder around the creeper for the nearest target. Special containers (loot chests
     * and player-placed containers) are preferred when enabled, even if another target is closer.
     */
    @Nullable
    private BlockPos findTarget(ServerLevel level, TargetRules currentRules) {
        int radius = Config.SEARCH_RADIUS.get();
        int verticalRange = Config.SEARCH_VERTICAL_RANGE.get();
        BlockPos origin = this.creeper.blockPosition();
        int minY = Math.max(level.getMinBuildHeight(), origin.getY() - verticalRange);
        int maxY = Math.min(level.getMaxBuildHeight() - 1, origin.getY() + verticalRange);
        boolean preferSpecial = Config.PREFER_SPECIAL_CONTAINERS.get();
        boolean hasSpecialTargets = currentRules.hasSpecialContainerTargets();
        Vec3 center = this.creeper.position();
        BlockPos.MutableBlockPos cursor = new BlockPos.MutableBlockPos();

        BlockPos bestSpecial = null;
        double bestSpecialDistSqr = Double.MAX_VALUE;
        BlockPos bestOther = null;
        double bestOtherDistSqr = Double.MAX_VALUE;

        for (int dx = -radius; dx <= radius; dx++) {
            for (int dz = -radius; dz <= radius; dz++) {
                if (dx * dx + dz * dz > radius * radius) {
                    continue;
                }
                cursor.set(origin.getX() + dx, origin.getY(), origin.getZ() + dz);
                if (!level.isLoaded(cursor)) {
                    // Never force-load chunks just to look for targets.
                    continue;
                }
                for (int y = minY; y <= maxY; y++) {
                    cursor.setY(y);
                    BlockState state = level.getBlockState(cursor);
                    if (state.isAir()) {
                        continue;
                    }
                    boolean special = hasSpecialTargets && currentRules.isSpecialContainer(level, cursor, state);
                    boolean other = !special && currentRules.isOtherTarget(state);
                    if (!special && !other) {
                        continue;
                    }
                    double distSqr = center.distanceToSqr(cursor.getX() + 0.5D, cursor.getY() + 0.5D, cursor.getZ() + 0.5D);
                    if (special) {
                        if (distSqr < bestSpecialDistSqr) {
                            bestSpecialDistSqr = distSqr;
                            bestSpecial = cursor.immutable();
                        }
                    } else if (distSqr < bestOtherDistSqr) {
                        bestOtherDistSqr = distSqr;
                        bestOther = cursor.immutable();
                    }
                }
            }
        }

        if (preferSpecial && bestSpecial != null) {
            return bestSpecial;
        }
        if (bestSpecial == null) {
            return bestOther;
        }
        if (bestOther == null) {
            return bestSpecial;
        }
        return bestSpecialDistSqr <= bestOtherDistSqr ? bestSpecial : bestOther;
    }
}
