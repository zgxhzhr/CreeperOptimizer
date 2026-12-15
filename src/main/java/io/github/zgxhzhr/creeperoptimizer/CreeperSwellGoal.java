/*
 * This Source Code Form is subject to the terms of the Mozilla Public
 * License, v. 2.0. If a copy of the MPL was not distributed with this
 * file, You can obtain one at https://mozilla.org/MPL/2.0/.
 */
package io.github.zgxhzhr.creeperoptimizer;

import java.util.EnumSet;
import javax.annotation.Nullable;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.goal.Goal;
import net.minecraft.world.entity.monster.Creeper;
import net.minecraft.world.entity.player.Player;

/**
 * Replacement for vanilla's {@code SwellGoal}.
 *
 * <p>Player targets behave exactly like vanilla (stop at ~3 blocks and swell). For hunted
 * non-player targets (villagers, golems, extra configured entities) the creeper commits its fuse
 * (like flint-and-steel ignition), keeps closing the distance while the fuse burns and applies
 * creature siege escalation, so the blast lands close enough to actually destroy the target
 * instead of merely grazing it at the vanilla 3-block trigger radius.</p>
 */
public final class CreeperSwellGoal extends Goal {
    /** 1.2 blocks: at this distance a normal creeper blast reliably kills a 20 HP villager. */
    private static final double CLOSE_RANGE_SQR = 1.44D;

    private final Creeper creeper;
    @Nullable
    private LivingEntity target;
    private boolean chasing;

    public CreeperSwellGoal(Creeper creeper) {
        this.creeper = creeper;
        this.setFlags(EnumSet.of(Goal.Flag.MOVE));
    }

    @Override
    public boolean canUse() {
        LivingEntity living = this.creeper.getTarget();
        if (this.creeper.getSwellDir() > 0) {
            return true;
        }
        if (living != null
                && !(living instanceof Player)
                && CreeperActions.inSpawnGrace(this.creeper)) {
            return false;
        }
        return living != null && this.creeper.distanceToSqr(living) < 9.0D;
    }

    @Override
    public void start() {
        LivingEntity living = this.creeper.getTarget();
        this.target = living;
        this.chasing = false;
        if (living == null || living instanceof Player) {
            this.creeper.getNavigation().stop();
            return;
        }
        if (this.creeper.isIgnited()) {
            // Fuse was already committed by the block goal, a player, or another source.
            this.creeper.getNavigation().stop();
            return;
        }
        if (this.creeper.distanceToSqr(living) < 9.0D) {
            if (TargetRules.current().isTargetEntity(living.getType())) {
                SiegeEscalation.prepareEntity(this.creeper, living);
            }
            CreeperActions.markCreatureHuntPrime(this.creeper);
            this.chasing = true;
            this.creeper.ignite();
        }
    }

    @Override
    public void stop() {
        this.target = null;
        this.chasing = false;
    }

    @Override
    public boolean requiresUpdateEveryTick() {
        return true;
    }

    @Override
    public void tick() {
        if (this.target == null) {
            this.creeper.setSwellDir(-1);
            return;
        }
        if (this.creeper.distanceToSqr(this.target) > 49.0D
                || !this.creeper.getSensing().hasLineOfSight(this.target)) {
            this.creeper.setSwellDir(-1);
            if (this.chasing) {
                this.creeper.getNavigation().stop();
            }
            return;
        }

        if (this.chasing) {
            if (this.creeper.distanceToSqr(this.target) > CLOSE_RANGE_SQR) {
                this.creeper.getNavigation().moveTo(this.target, 1.0D);
            } else {
                this.creeper.getNavigation().stop();
            }
        }
        this.creeper.setSwellDir(1);
    }
}
