/*
 * This Source Code Form is subject to the terms of the Mozilla Public
 * License, v. 2.0. If a copy of the MPL was not distributed with this
 * file, You can obtain one at https://mozilla.org/MPL/2.0/.
 */
package io.github.zgxhzhr.creeperoptimizer;

import java.util.Map;
import java.util.WeakHashMap;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.AttributeInstance;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.ai.goal.SwellGoal;
import net.minecraft.world.entity.ai.goal.target.NearestAttackableTargetGoal;
import net.minecraft.world.entity.monster.Creeper;

/**
 * Adds the mod's goals to creepers. Vanilla goals are left untouched.
 */
public final class CreeperGoals {
    private static final Map<Creeper, Boolean> INSTALLED = new WeakHashMap<>();

    private CreeperGoals() {
    }

    public static void ensureInstalled(Creeper creeper) {
        if (INSTALLED.put(creeper, Boolean.TRUE) != null) {
            return;
        }

        // Extend follow range to cover both block scanning and creature hunting. This also raises
        // the range of vanilla's player target goal and the path finder's reach.
        int searchRange = Math.max(Config.SEARCH_RADIUS.get(), Config.ENTITY_SEARCH_RADIUS.get());
        AttributeInstance followRange = creeper.getAttribute(Attributes.FOLLOW_RANGE);
        if (followRange != null) {
            followRange.setBaseValue(searchRange);
        }

        // Replace vanilla SwellGoal with a variant that walks closer to hunted non-player targets
        // while the fuse burns. Player targets keep exact vanilla behaviour.
        creeper.goalSelector.removeAllGoals(goal -> goal instanceof SwellGoal);

        // Goal priority order (lower number wins):
        //   0 = flee from a priming squadmate (block sieges / player-aggro exceptions apply)
        //   1 = block target goal (containers/chests highest; added before the swell goal so an
        //       immediate scan on the first eligible tick wins over close-range creature ignition)
        //   2 = swell goal (player behaviour / creature hunting when no block target is active)
        //   3 = creature hunt goal (chase / blocked-route fuse when no block target is active)
        //   4 = vanilla MeleeAttackGoal
        creeper.goalSelector.addGoal(1, new CreeperBlockTargetGoal(creeper));
        creeper.goalSelector.addGoal(2, new CreeperSwellGoal(creeper));
        creeper.goalSelector.addGoal(0, new FleePrimingCreeperGoal(creeper));

        // Priority 3: creature targets behind walls get chased and detonated against the obstacle
        // when the path is blocked. A running block goal (priority 1) can always replace it, and
        // the swell goal (priority 2) takes over at close range when no block target is active.
        creeper.goalSelector.addGoal(3, new CreeperEntityHuntGoal(creeper));

        // Priority 3 on the target selector: vanilla player target (1) and HurtByTarget (2) win.
        creeper.targetSelector.addGoal(3, new ConfigEntityTargetGoal(creeper));
    }

    /**
     * Targets configured entity types (villagers, golems, extras) using vanilla's creeper
     * target/swell behaviour. Skips scanning entirely while entity targeting is disabled.
     */
    private static final class ConfigEntityTargetGoal extends NearestAttackableTargetGoal<LivingEntity> {
        private final Creeper creeper;

        ConfigEntityTargetGoal(Creeper creeper) {
            super(creeper, LivingEntity.class, 10, false, false,
                    target -> target != creeper && TargetRules.current().isTargetEntity(target.getType()));
            this.creeper = creeper;
            // Configured creatures may be hunted through walls.
            this.targetConditions.ignoreLineOfSight();
        }

        @Override
        protected double getFollowDistance() {
            return Config.ENTITY_SEARCH_RADIUS.get();
        }

        @Override
        public boolean canUse() {
            return Config.ENABLED.get()
                    && Config.ENTITY_TARGETS_ENABLED.get()
                    && !CreeperActions.inSpawnGrace(this.creeper)
                    && TargetRules.current().hasEntityTargets()
                    && super.canUse();
        }
    }
}
