/*
 * This Source Code Form is subject to the terms of the Mozilla Public
 * License, v. 2.0. If a copy of the MPL was not distributed with this
 * file, You can obtain one at https://mozilla.org/MPL/2.0/.
 */
package io.github.zgxhzhr.creeperoptimizer;

import java.util.Map;
import java.util.WeakHashMap;
import net.minecraft.world.entity.monster.Creeper;
import net.minecraft.world.entity.player.Player;

/**
 * Remembers creepers that recently attacked a player, so the flee goal can apply the
 * "attacking a player does not flee" exception even if the target was lost for a moment.
 */
public final class PlayerAggroTracker {
    private static final long AGGRO_MEMORY_TICKS = 100L;
    private static final Map<Creeper, Long> LAST_PLAYER_HIT = new WeakHashMap<>();

    private PlayerAggroTracker() {
    }

    public static void recordPlayerHit(Creeper creeper) {
        if (creeper.level() != null && !creeper.level().isClientSide) {
            LAST_PLAYER_HIT.put(creeper, creeper.level().getGameTime());
        }
    }

    public static boolean isAggroOnPlayer(Creeper creeper) {
        if (creeper.getTarget() instanceof Player) {
            return true;
        }
        Long lastHit = LAST_PLAYER_HIT.get(creeper);
        return lastHit != null
                && creeper.level() != null
                && creeper.level().getGameTime() - lastHit <= AGGRO_MEMORY_TICKS;
    }

    public static void clear() {
        LAST_PLAYER_HIT.clear();
    }
}
