/*
 * This Source Code Form is subject to the terms of the Mozilla Public
 * License, v. 2.0. If a copy of the MPL was not distributed with this
 * file, You can obtain one at https://mozilla.org/MPL/2.0/.
 */
package io.github.zgxhzhr.creeperoptimizer;

import java.util.EnumSet;
import java.util.Map;
import java.util.function.Predicate;
import javax.annotation.Nullable;
import net.minecraft.core.BlockPos;
import net.minecraft.core.SectionPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.ai.goal.Goal;
import net.minecraft.world.entity.monster.Creeper;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.RandomizableContainerBlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.chunk.LevelChunk;
import net.minecraft.world.level.chunk.LevelChunkSection;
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
        if (CreeperActions.inSpawnGrace(this.creeper)) {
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
        // Lit by a player, a swell goal or a queued detonation: stop controlling movement.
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
                this.ignite(level, this.target);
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
            this.ignite(level, pos);
            return true;
        }
        Path path = this.creeper.getNavigation().createPath(pos, 1);
        if (path == null) {
            return false;
        }
        return this.creeper.getNavigation().moveTo(path, MOVE_SPEED);
    }

    private void ignite(ServerLevel level, BlockPos pos) {
        this.detonating = true;
        this.creeper.getNavigation().stop();
        if (TargetRules.isLootContainer(level, pos, level.getBlockState(pos))) {
            SiegeEscalation.prepareLootChest(this.creeper, pos);
        }
        this.creeper.ignite();
    }

    private void onRouteBlocked(ServerLevel level) {
        if (Config.PATH_BLOCKED_DETONATION.get()) {
            this.detonating = true;
            this.creeper.getNavigation().stop();
            if (this.target != null
                    && TargetRules.isLootContainer(level, this.target, level.getBlockState(this.target))) {
                SiegeEscalation.prepareLootChest(this.creeper, this.target);
            }
            // Prime the fuse instead of exploding silently on the spot. The creeper hisses and
            // swells for the vanilla fuse duration, which also lets nearby squadmates flee.
            this.creeper.ignite();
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
     * Scans loaded chunks within the configured radius. Each chunk's block entities are checked for
     * unlooted loot containers; block targets (player-placed containers, altars, machines, redstone,
     * extras) are found section by section using palette checks so empty terrain stays cheap.
     * Special containers are preferred when enabled, even if another target is closer.
     */
    @Nullable
    private BlockPos findTarget(ServerLevel level, TargetRules currentRules) {
        int radius = Config.SEARCH_RADIUS.get();
        int verticalRange = Config.SEARCH_VERTICAL_RANGE.get();
        BlockPos origin = this.creeper.blockPosition();
        int originX = origin.getX();
        int originY = origin.getY();
        int originZ = origin.getZ();
        int minY = Math.max(level.getMinBuildHeight(), originY - verticalRange);
        int maxY = Math.min(level.getMaxBuildHeight() - 1, originY + verticalRange);
        Vec3 center = this.creeper.position();
        boolean preferSpecial = Config.PREFER_SPECIAL_CONTAINERS.get();
        boolean lootEnabled = currentRules.lootContainersEnabled();
        boolean scanPlayerContainers = currentRules.scansPlayerPlacedContainers();
        if (!lootEnabled && !scanPlayerContainers && !currentRules.hasOtherBlockTargets()) {
            return null;
        }

        PlayerPlacedContainerTracker tracker = scanPlayerContainers ? PlayerPlacedContainerTracker.get(level) : null;
        Predicate<BlockState> sectionFilter = scanPlayerContainers
                ? state -> currentRules.isTrackedContainer(state) || currentRules.isOtherTarget(state)
                : currentRules::isOtherTarget;
        int radiusSqr = radius * radius;
        BlockPos.MutableBlockPos cursor = new BlockPos.MutableBlockPos();
        BlockPos bestSpecial = null;
        double bestSpecialDistSqr = Double.MAX_VALUE;
        BlockPos bestOther = null;
        double bestOtherDistSqr = Double.MAX_VALUE;
        double cx = center.x;
        double cy = center.y;
        double cz = center.z;

        int minChunkX = SectionPos.blockToSectionCoord(originX - radius);
        int maxChunkX = SectionPos.blockToSectionCoord(originX + radius);
        int minChunkZ = SectionPos.blockToSectionCoord(originZ - radius);
        int maxChunkZ = SectionPos.blockToSectionCoord(originZ + radius);

        for (int chunkX = minChunkX; chunkX <= maxChunkX; chunkX++) {
            for (int chunkZ = minChunkZ; chunkZ <= maxChunkZ; chunkZ++) {
                LevelChunk chunk = level.getChunkSource().getChunkNow(chunkX, chunkZ);
                if (chunk == null) {
                    // Only consider already-loaded chunks; never force-load terrain to search.
                    continue;
                }

                // Loot containers are found through the chunk's block entity map (cheap and complete).
                if (lootEnabled) {
                    for (Map.Entry<BlockPos, BlockEntity> entry : chunk.getBlockEntities().entrySet()) {
                        if (!(entry.getValue() instanceof RandomizableContainerBlockEntity container)
                                || container.getLootTable() == null) {
                            continue;
                        }
                        BlockPos pos = entry.getKey();
                        int y = pos.getY();
                        if (y < minY || y > maxY) {
                            continue;
                        }
                        int dx = pos.getX() - originX;
                        int dz = pos.getZ() - originZ;
                        if (dx * dx + dz * dz > radiusSqr) {
                            continue;
                        }
                        double distSqr = center.distanceToSqr(pos.getX() + 0.5D, y + 0.5D, pos.getZ() + 0.5D);
                        if (distSqr < bestSpecialDistSqr) {
                            bestSpecialDistSqr = distSqr;
                            bestSpecial = pos.immutable();
                        }
                    }
                }

                // State-based targets: palette-check each section before iterating its blocks.
                int minSectionIndex = chunk.getSectionIndex(minY);
                int maxSectionIndex = chunk.getSectionIndex(maxY);
                int baseX = chunk.getPos().getMinBlockX();
                int baseZ = chunk.getPos().getMinBlockZ();
                for (int sectionIndex = minSectionIndex; sectionIndex <= maxSectionIndex; sectionIndex++) {
                    LevelChunkSection section = chunk.getSection(sectionIndex);
                    if (section.hasOnlyAir() || !section.maybeHas(sectionFilter)) {
                        continue;
                    }
                    int baseY = chunk.getSectionYFromSectionIndex(sectionIndex) << 4;
                    for (int ly = 0; ly < 16; ly++) {
                        int gy = baseY + ly;
                        if (gy < minY || gy > maxY) {
                            continue;
                        }
                        double ey = cy - (gy + 0.5D);
                        double eySqr = ey * ey;
                        for (int lx = 0; lx < 16; lx++) {
                            int gx = baseX + lx;
                            int dx = gx - originX;
                            int dxSqr = dx * dx;
                            if (dxSqr > radiusSqr) {
                                continue;
                            }
                            double ex = cx - (gx + 0.5D);
                            double exSqr = ex * ex;
                            for (int lz = 0; lz < 16; lz++) {
                                int gz = baseZ + lz;
                                int dz = gz - originZ;
                                if (dxSqr + dz * dz > radiusSqr) {
                                    continue;
                                }
                                BlockState state = section.getBlockState(lx, ly, lz);
                                if (state.isAir()) {
                                    continue;
                                }
                                boolean special = false;
                                if (scanPlayerContainers && currentRules.isTrackedContainer(state)) {
                                    cursor.set(gx, gy, gz);
                                    special = tracker != null && tracker.isMarked(cursor);
                                }
                                boolean other = !special && currentRules.isOtherTarget(state);
                                if (!special && !other) {
                                    continue;
                                }
                                double ez = cz - (gz + 0.5D);
                                double distSqr = exSqr + eySqr + ez * ez;
                                if (special) {
                                    if (distSqr < bestSpecialDistSqr) {
                                        bestSpecialDistSqr = distSqr;
                                        bestSpecial = cursor.set(gx, gy, gz).immutable();
                                    }
                                } else if (distSqr < bestOtherDistSqr) {
                                    bestOtherDistSqr = distSqr;
                                    bestOther = cursor.set(gx, gy, gz).immutable();
                                }
                            }
                        }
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
