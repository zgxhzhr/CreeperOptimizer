/*
 * This Source Code Form is subject to the terms of the Mozilla Public
 * License, v. 2.0. If a copy of the MPL was not distributed with this
 * file, You can obtain one at https://mozilla.org/MPL/2.0/.
 */
package io.github.zgxhzhr.creeperoptimizer;

import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.animal.IronGolem;
import net.minecraft.world.entity.monster.Creeper;
import net.minecraft.world.entity.npc.Villager;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.Vec3;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.neoforge.event.entity.EntityJoinLevelEvent;
import net.neoforged.neoforge.event.entity.living.LivingDamageEvent;
import net.neoforged.neoforge.event.entity.living.LivingDeathEvent;
import net.neoforged.neoforge.event.entity.living.LivingIncomingDamageEvent;
import net.neoforged.neoforge.event.level.BlockEvent;
import net.neoforged.neoforge.event.level.ExplosionEvent;
import net.neoforged.neoforge.event.level.ExplosionKnockbackEvent;
import net.neoforged.neoforge.event.server.ServerStoppedEvent;
import net.neoforged.neoforge.event.tick.LevelTickEvent;

/**
 * All game-bus event handlers for the mod.
 */
public final class CreeperEvents {
    @SubscribeEvent
    public void onEntityJoinLevel(EntityJoinLevelEvent event) {
        if (event.getLevel() instanceof ServerLevel) {
            if (event.getEntity() instanceof Creeper creeper) {
                CreeperGoals.ensureInstalled(creeper);
            } else if (event.getEntity() instanceof IronGolem golem) {
                IronGolemGoals.ensureInstalled(golem);
            }
        }
    }

    /**
     * Chain reaction: damage strictly above the threshold from another creeper's explosion
     * queues the victim for an instant detonation at the end of this level tick. The damage
     * itself is cancelled so even a low-health creeper still gets to explode.
     */
    @SubscribeEvent
    public void onIncomingDamage(LivingIncomingDamageEvent event) {
        if (!Config.ENABLED.get() || !Config.CHAIN_REACTION_ENABLED.get()) {
            return;
        }
        if (!(event.getEntity() instanceof Creeper creeper) || creeper.level().isClientSide) {
            return;
        }
        if (!creeper.isAlive() || creeper.isRemoved() || !(creeper.level() instanceof ServerLevel level)) {
            return;
        }
        if (CreeperActions.isOtherCreeperExplosion(event.getSource(), creeper)) {
            Entity direct = event.getSource().getDirectEntity();
            Entity indirect = event.getSource().getEntity();
            Creeper sourceCreeper = direct instanceof Creeper directCreeper
                    ? directCreeper
                    : (indirect instanceof Creeper indirectCreeper ? indirectCreeper : null);
            if (sourceCreeper != null && CreeperActions.isBlockSiegePrime(sourceCreeper)) {
                // Non-creature (block) sieges: escalated blast radii grow large, so protect
                // squadmates that could not escape in time. The cap keeps the damage below both
                // the chain-reaction threshold and a creeper's health.
                double reduction = Config.NON_CREATURE_EXPLOSION_DAMAGE_REDUCTION.get();
                double reduced = event.getAmount() * (1.0D - reduction);
                reduced = Math.min(reduced, Config.NON_CREATURE_EXPLOSION_MAX_DAMAGE.get());
                event.setAmount((float) Math.max(0.0D, reduced));
            }
        }
        float threshold = Config.CHAIN_REACTION_THRESHOLD.get().floatValue();
        if (!(event.getAmount() > threshold)) {
            return;
        }
        if (!CreeperActions.isOtherCreeperExplosion(event.getSource(), creeper)) {
            return;
        }
        CreeperActions.queueInstantDetonation(level, creeper);
        event.setCanceled(true);
    }

    /**
     * Remembers creepers that damaged a player (used by the flee exception after the target
     * might have been lost).
     */
    @SubscribeEvent
    public void onDamagePost(LivingDamageEvent.Post event) {
        if (!Config.ENABLED.get() || event.getEntity().level().isClientSide) {
            return;
        }
        if (!(event.getNewDamage() > 0.0F)) {
            return;
        }
        if (event.getEntity() instanceof Player) {
            Entity direct = event.getSource().getDirectEntity();
            if (direct instanceof Creeper creeper) {
                PlayerAggroTracker.recordPlayerHit(creeper);
                return;
            }
            Entity indirect = event.getSource().getEntity();
            if (indirect instanceof Creeper creeper) {
                PlayerAggroTracker.recordPlayerHit(creeper);
            }
            return;
        }
        if (event.getEntity() instanceof Villager villager
                && event.getEntity().level() instanceof ServerLevel level) {
            Creeper sourceCreeper = CreeperActions.creeperExplosionSource(event.getSource());
            if (sourceCreeper != null) {
                CreeperReputation.onVillagerDamaged(level, villager, sourceCreeper);
            }
        }
    }

    /** Forgets block siege escalation when a target block is broken by a player. */
    @SubscribeEvent
    public void onBlockBreak(BlockEvent.BreakEvent event) {
        if (event.isCanceled() || !(event.getLevel() instanceof ServerLevel level)) {
            return;
        }
        BlockPos pos = event.getPos();
        SiegeEscalation.forgetBlock(level, pos);
    }

    /**
     * Records block / creature siege explosions for end-of-tick resolution and clears block
     * escalation for target blocks destroyed by any explosion.
     */
    @SubscribeEvent
    public void onExplosionDetonate(ExplosionEvent.Detonate event) {
        if (event.getLevel() instanceof ServerLevel level) {
            Entity source = event.getExplosion().getDirectSourceEntity();
            if (source instanceof Creeper creeper) {
                SiegeEscalation.onExplosion(level, creeper);
            }
            List<BlockPos> affected = event.getAffectedBlocks();
            if (!affected.isEmpty()) {
                SiegeEscalation.forgetBlocks(level, affected);
            }
        }
    }

    /** Clears creature siege escalation when the hunted creature dies. */
    @SubscribeEvent
    public void onLivingDeath(LivingDeathEvent event) {
        if (event.getEntity().level() instanceof ServerLevel level) {
            SiegeEscalation.forgetEntity(level, event.getEntity().getUUID());
        }
    }

    /**
     * Runs queued chain / blocked-route detonations safely after the level has finished ticking
     * entities, then resolves siege escalation once those explosions have destroyed blocks and
     * applied damage. Creepers igniting on the next tick therefore already see the updated level.
     */
    @SubscribeEvent
    public void onLevelTick(LevelTickEvent.Post event) {
        if (event.getLevel() instanceof ServerLevel level) {
            CreeperActions.processPendingDetonations(level);
            SiegeEscalation.resolvePending(level);
        }
    }

    /**
     * A creeper that is already queued for an instant chain detonation must not be knocked away
     * in the same tick, otherwise it would explode somewhere else than where it was hit.
     */
    @SubscribeEvent
    public void onExplosionKnockback(ExplosionKnockbackEvent event) {
        if (event.getLevel() instanceof ServerLevel level
                && event.getAffectedEntity() instanceof Creeper creeper
                && CreeperActions.isQueuedForDetonation(level, creeper)) {
            event.setKnockbackVelocity(Vec3.ZERO);
        }
    }

    @SubscribeEvent
    public void onServerStopped(ServerStoppedEvent event) {
        CreeperActions.clear();
        PlayerAggroTracker.clear();
        SiegeEscalation.clear();
    }

}
