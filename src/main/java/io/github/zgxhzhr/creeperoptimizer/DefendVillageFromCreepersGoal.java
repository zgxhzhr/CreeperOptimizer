/*
 * This Source Code Form is subject to the terms of the Mozilla Public
 * License, v. 2.0. If a copy of the MPL was not distributed with this
 * file, You can obtain one at https://mozilla.org/MPL/2.0/.
 */
package io.github.zgxhzhr.creeperoptimizer;

import java.util.EnumSet;
import java.util.List;
import javax.annotation.Nullable;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.goal.Goal;
import net.minecraft.world.entity.ai.goal.target.TargetGoal;
import net.minecraft.world.entity.ai.targeting.TargetingConditions;
import net.minecraft.world.entity.animal.IronGolem;
import net.minecraft.world.entity.monster.Creeper;
import net.minecraft.world.entity.npc.Villager;
import net.minecraft.world.phys.AABB;

/**
 * Vanilla iron golems exclude creepers from their Enemy target goal and their village defense
 * goal only checks player reputation. This goal mirrors {@code DefendVillageTargetGoal} but looks
 * for <em>creeper-type</em> entities that nearby villagers have a bad gossip reputation for
 * (populated by {@link CreeperReputation} when creeper explosions hurt/kill villagers).
 */
public final class DefendVillageFromCreepersGoal extends TargetGoal {
    private final IronGolem golem;
    private final TargetingConditions attackTargeting = TargetingConditions.forCombat().range(64.0D);
    @Nullable
    private LivingEntity potentialTarget;

    public DefendVillageFromCreepersGoal(IronGolem golem) {
        super(golem, false, true);
        this.golem = golem;
        this.setFlags(EnumSet.of(Goal.Flag.TARGET));
    }

    @Override
    public boolean canUse() {
        if (!Config.ENABLED.get() || !Config.CREEPER_REPUTATION_ENABLED.get()) {
            return false;
        }
        if (!(this.golem.level() instanceof ServerLevel level)) {
            return false;
        }
        double radius = Config.GOLEM_SEARCH_RADIUS.get();
        AABB box = this.golem.getBoundingBox().inflate(radius, 8.0D, radius);
        List<Villager> villagers = level.getNearbyEntities(Villager.class, this.attackTargeting, this.golem, box);
        if (villagers.isEmpty()) {
            return false;
        }
        // IronGolem#canAttackType explicitly returns false for CREEPER, which makes vanilla
        // TargetingConditions.forCombat() filter every creeper out. Scan creepers directly and
        // only keep visible, attackable creeper-type entities.
        List<Creeper> creepers = level.getEntitiesOfClass(
                Creeper.class,
                box,
                candidate -> candidate.isAlive()
                        && !candidate.isRemoved()
                        && candidate.canBeSeenAsEnemy()
                        && this.golem.getSensing().hasLineOfSight(candidate));
        if (creepers.isEmpty()) {
            return false;
        }
        int threshold = Config.GOLEM_ATTACK_THRESHOLD.get();
        Creeper best = null;
        double bestDistSqr = Double.MAX_VALUE;
        for (Creeper creeper : creepers) {
            if (!creeper.isAlive() || creeper.isRemoved()) {
                continue;
            }
            if (!CreeperReputation.isBlamedByVillager(creeper, villagers, threshold)) {
                continue;
            }
            double distSqr = this.golem.distanceToSqr(creeper);
            if (distSqr < bestDistSqr) {
                bestDistSqr = distSqr;
                best = creeper;
            }
        }
        this.potentialTarget = best;
        return best != null;
    }

    @Override
    public void start() {
        this.golem.setTarget(this.potentialTarget);
        super.start();
    }

    @Override
    public void stop() {
        super.stop();
        this.potentialTarget = null;
    }
}
