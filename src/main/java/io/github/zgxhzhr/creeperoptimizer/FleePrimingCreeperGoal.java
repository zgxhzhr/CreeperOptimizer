/*
 * This Source Code Form is subject to the terms of the Mozilla Public
 * License, v. 2.0. If a copy of the MPL was not distributed with this
 * file, You can obtain one at https://mozilla.org/MPL/2.0/.
 */
package io.github.zgxhzhr.creeperoptimizer;

import java.util.EnumSet;
import javax.annotation.Nullable;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.ai.goal.Goal;
import net.minecraft.world.entity.ai.util.DefaultRandomPos;
import net.minecraft.world.entity.monster.Creeper;
import net.minecraft.world.level.pathfinder.Path;
import net.minecraft.world.phys.Vec3;

/**
 * When a nearby creeper is about to self-destruct, other creepers run away from it.
 *
 * <p>Exception: creepers that are attacking a player are exempt, and a priming creeper that is
 * attacking a player is ignored as a threat. This keeps the pack pressing on the player while a
 * sabotage explosion (chest / obstacle / machine) makes squadmates clear the blast radius.</p>
 *
 * <p>Creature hunts are another exception (default): creepers that are hunting a creature do not
 * run from a squadmate's creature-hunt fuse, and a priming creature hunter is ignored as a threat.
 * They stay close and chain-detonate (sympathetic detonation) to stack damage on the target. For
 * non-creature (block) sieges, blast damage to nearby creepers is reduced in
 * {@code CreeperEvents} so big escalated explosions do not kill squadmates that fail to escape.</p>
 */
public final class FleePrimingCreeperGoal extends Goal {
    private static final int SCAN_INTERVAL_TICKS = 5;
    private static final int REPATH_INTERVAL_TICKS = 10;
    private static final double FLEE_SPEED = 1.25D;
    private static final double FLEE_DISTANCE = 8.0D;

    private final Creeper creeper;
    @Nullable
    private Creeper threat;
    private int scanCooldown;
    private int repathCooldown;

    public FleePrimingCreeperGoal(Creeper creeper) {
        this.creeper = creeper;
        this.setFlags(EnumSet.of(Goal.Flag.MOVE));
        this.scanCooldown = creeper.getRandom().nextInt(SCAN_INTERVAL_TICKS);
    }

    @Override
    public boolean canUse() {
        if (!(this.creeper.level() instanceof ServerLevel level)) {
            return false;
        }
        if (!Config.ENABLED.get() || !Config.FLEE_ENABLED.get()) {
            return false;
        }
        if (!this.creeper.isAlive() || CreeperActions.isPriming(this.creeper)) {
            return false;
        }
        boolean ignorePlayerAggro = Config.IGNORE_WHEN_ATTACKING_PLAYER.get();
        if (ignorePlayerAggro && PlayerAggroTracker.isAggroOnPlayer(this.creeper)) {
            return false;
        }
        if (!Config.FLEE_FROM_CREATURE_HUNTS.get() && CreeperActions.isHuntingCreature(this.creeper)) {
            return false;
        }
        double radius = Config.FLEE_RADIUS.get();
        if (this.threat != null && this.isValidThreat(this.threat, level, ignorePlayerAggro, radius)) {
            return true;
        }
        this.threat = null;
        if (this.scanCooldown > 0) {
            this.scanCooldown--;
            return false;
        }
        this.scanCooldown = SCAN_INTERVAL_TICKS;
        this.threat = this.findThreat(level, ignorePlayerAggro, radius);
        return this.threat != null;
    }

    @Override
    public boolean canContinueToUse() {
        if (!(this.creeper.level() instanceof ServerLevel level) || this.threat == null) {
            return false;
        }
        if (!Config.ENABLED.get() || !Config.FLEE_ENABLED.get()) {
            return false;
        }
        if (!this.creeper.isAlive() || CreeperActions.isPriming(this.creeper)) {
            return false;
        }
        boolean ignorePlayerAggro = Config.IGNORE_WHEN_ATTACKING_PLAYER.get();
        if (ignorePlayerAggro && PlayerAggroTracker.isAggroOnPlayer(this.creeper)) {
            return false;
        }
        if (!Config.FLEE_FROM_CREATURE_HUNTS.get() && CreeperActions.isHuntingCreature(this.creeper)) {
            return false;
        }
        // Hysteresis: start fleeing inside flee_radius, stop once well outside 1.5x that radius.
        double safeRadius = Config.FLEE_RADIUS.get() * 1.5D;
        return this.isValidThreat(this.threat, level, ignorePlayerAggro, safeRadius);
    }

    @Override
    public void start() {
        this.repathCooldown = 0;
        this.pickFleePath();
    }

    @Override
    public boolean requiresUpdateEveryTick() {
        return true;
    }

    @Override
    public void tick() {
        if (this.threat == null) {
            return;
        }
        if (this.repathCooldown > 0) {
            this.repathCooldown--;
        }
        if (this.creeper.getNavigation().isDone() && this.repathCooldown <= 0) {
            this.pickFleePath();
            this.repathCooldown = REPATH_INTERVAL_TICKS;
        }
    }

    @Override
    public void stop() {
        this.threat = null;
        this.creeper.getNavigation().stop();
    }

    private boolean isValidThreat(Creeper other, ServerLevel level, boolean ignorePlayerAggro, double maxDistance) {
        return other != this.creeper
                && other.isAlive()
                && !other.isRemoved()
                && other.level() == level
                && CreeperActions.isPriming(other)
                && !(ignorePlayerAggro && PlayerAggroTracker.isAggroOnPlayer(other))
                && !(!Config.FLEE_FROM_CREATURE_HUNTS.get() && CreeperActions.isCreatureHuntPrime(other))
                && this.creeper.distanceToSqr(other) <= maxDistance * maxDistance;
    }

    @Nullable
    private Creeper findThreat(ServerLevel level, boolean ignorePlayerAggro, double radius) {
        Creeper nearest = null;
        double bestDistSqr = radius * radius;
        for (Creeper other : level.getEntitiesOfClass(
                Creeper.class,
                this.creeper.getBoundingBox().inflate(radius, radius, radius),
                candidate -> candidate != this.creeper
                        && candidate.isAlive()
                        && CreeperActions.isPriming(candidate)
                        && !(ignorePlayerAggro && PlayerAggroTracker.isAggroOnPlayer(candidate))
                        && !(!Config.FLEE_FROM_CREATURE_HUNTS.get() && CreeperActions.isCreatureHuntPrime(candidate)))) {
            double distSqr = this.creeper.distanceToSqr(other);
            if (distSqr <= bestDistSqr) {
                bestDistSqr = distSqr;
                nearest = other;
            }
        }
        return nearest;
    }

    private void pickFleePath() {
        if (this.threat == null) {
            return;
        }
        Vec3 threatPos = this.threat.position();
        Vec3 away = DefaultRandomPos.getPosAway(this.creeper, 16, 7, threatPos);
        boolean moving = false;
        if (away != null && away.distanceToSqr(threatPos) >= this.threat.distanceToSqr(this.creeper)) {
            Path path = this.creeper.getNavigation().createPath(away.x, away.y, away.z, 0);
            if (path != null) {
                moving = this.creeper.getNavigation().moveTo(path, FLEE_SPEED);
            }
        }
        if (!moving) {
            Vec3 delta = this.creeper.position().subtract(threatPos);
            Vec3 horizontal = new Vec3(delta.x, 0.0D, delta.z);
            if (horizontal.lengthSqr() < 1.0E-4D) {
                float angle = this.creeper.getRandom().nextFloat() * ((float) Math.PI * 2.0F);
                horizontal = new Vec3(Math.cos(angle), 0.0D, Math.sin(angle));
            } else {
                horizontal = horizontal.normalize();
            }
            Vec3 destination = this.creeper.position().add(horizontal.scale(FLEE_DISTANCE));
            this.creeper.getNavigation().moveTo(destination.x, destination.y, destination.z, FLEE_SPEED);
        }
    }
}
