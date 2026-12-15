/*
 * This Source Code Form is subject to the terms of the Mozilla Public
 * License, v. 2.0. If a copy of the MPL was not distributed with this
 * file, You can obtain one at https://mozilla.org/MPL/2.0/.
 */
package io.github.zgxhzhr.creeperoptimizer;

import java.util.List;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.ai.gossip.GossipType;
import net.minecraft.world.entity.monster.Creeper;
import net.minecraft.world.entity.npc.Villager;

/**
 * Reuses vanilla's villager gossip / reputation system for creepers.
 *
 * <p>When a creeper explosion hurts or kills a villager, the negative gossip that vanilla would
 * normally attach to the player is attached to the UUIDs of the <em>remaining</em> creepers
 * nearby (the exploding creeper itself usually dies). Villagers then carry those gossip entries
 * in their vanilla {@code GossipContainer}, and iron golems use them to decide whether to attack
 * creeper-type entities (see {@link DefendVillageFromCreepersGoal}).</p>
 *
 * <p>Mirrors vanilla values: killing a villager adds {@code MAJOR_NEGATIVE} 25 (weight -5 =>
 * -125) to witness villagers; hurting one adds {@code MINOR_NEGATIVE} 25 (weight -1 => -25) to
 * the hurt villager. Gossip decays / transfers under vanilla rules.</p>
 */
public final class CreeperReputation {
    private static final int KILL_GOSSIP = 25;
    private static final int HURT_GOSSIP = 25;

    private CreeperReputation() {
    }

    public static void onVillagerDamaged(ServerLevel level, Villager victim, Creeper sourceCreeper) {
        if (!Config.ENABLED.get() || !Config.CREEPER_REPUTATION_ENABLED.get()) {
            return;
        }
        double blameRadius = Config.CREEPER_BLAME_RADIUS.get();
        List<Creeper> remaining = level.getEntitiesOfClass(
                Creeper.class,
                victim.getBoundingBox().inflate(blameRadius),
                candidate -> candidate != sourceCreeper
                        && candidate.isAlive()
                        && !candidate.isRemoved()
                        && candidate.distanceToSqr(victim) <= blameRadius * blameRadius);
        if (remaining.isEmpty()) {
            return;
        }

        boolean killed = victim.isDeadOrDying() || !victim.isAlive();
        if (killed) {
            double witnessRadius = Config.CREEPER_WITNESS_RADIUS.get();
            List<Villager> witnesses = level.getEntitiesOfClass(
                    Villager.class,
                    victim.getBoundingBox().inflate(witnessRadius),
                    candidate -> candidate != victim
                            && candidate.isAlive()
                            && !candidate.isRemoved()
                            && candidate.distanceToSqr(victim) <= witnessRadius * witnessRadius);
            for (Villager witness : witnesses) {
                for (Creeper creeper : remaining) {
                    witness.getGossips().add(creeper.getUUID(), GossipType.MAJOR_NEGATIVE, KILL_GOSSIP);
                }
            }
        } else {
            for (Creeper creeper : remaining) {
                victim.getGossips().add(creeper.getUUID(), GossipType.MINOR_NEGATIVE, HURT_GOSSIP);
            }
        }
    }

    /** Same check vanilla's DefendVillageTargetGoal does for players (reputation <= threshold). */
    public static boolean isBlamedByVillager(Creeper creeper, List<Villager> villagers, int threshold) {
        for (Villager villager : villagers) {
            if (villager.getGossips().getReputation(creeper.getUUID(), type -> true) <= threshold) {
                return true;
            }
        }
        return false;
    }
}
