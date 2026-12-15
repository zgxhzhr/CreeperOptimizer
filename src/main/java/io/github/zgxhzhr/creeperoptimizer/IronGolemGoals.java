/*
 * This Source Code Form is subject to the terms of the Mozilla Public
 * License, v. 2.0. If a copy of the MPL was not distributed with this
 * file, You can obtain one at https://mozilla.org/MPL/2.0/.
 */
package io.github.zgxhzhr.creeperoptimizer;

import java.util.Map;
import java.util.WeakHashMap;
import net.minecraft.world.entity.animal.IronGolem;

/** Adds reputation-aware creeper defense to iron golems. */
public final class IronGolemGoals {
    private static final Map<IronGolem, Boolean> INSTALLED = new WeakHashMap<>();

    private IronGolemGoals() {
    }

    public static void ensureInstalled(IronGolem golem) {
        if (INSTALLED.put(golem, Boolean.TRUE) != null) {
            return;
        }
        // Priority 2: right after vanilla DefendVillage (1) and alongside HurtByTarget (2),
        // above the entity target goals at priority 3 (which exclude creepers in vanilla).
        golem.targetSelector.addGoal(2, new DefendVillageFromCreepersGoal(golem));
    }
}
