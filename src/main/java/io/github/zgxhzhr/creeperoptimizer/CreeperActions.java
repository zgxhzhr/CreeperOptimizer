/*
 * This Source Code Form is subject to the terms of the Mozilla Public
 * License, v. 2.0. If a copy of the MPL was not distributed with this
 * file, You can obtain one at https://mozilla.org/MPL/2.0/.
 */
package io.github.zgxhzhr.creeperoptimizer;

import java.util.Collections;
import java.util.HashSet;
import java.util.IdentityHashMap;
import java.util.Map;
import java.util.Set;
import java.util.WeakHashMap;
import javax.annotation.Nullable;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.tags.DamageTypeTags;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.monster.Creeper;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.Vec3;

/**
 * Central place for creeper detonation helpers.
 */
public final class CreeperActions {
    /**
     * Creepers queued for an instant detonation at the end of the current level tick.
     * Detonating after the world tick (instead of inside the damage/explosion callback) keeps
     * chain reactions safe: nested explosions never mutate entity lists that are being iterated.
     */
    private static final Map<ServerLevel, Set<Integer>> PENDING_DETONATIONS = new IdentityHashMap<>();
    /** Creepers whose committed fuse is a creature hunt (no squad fleeing, allies may chain). */
    private static final Set<Creeper> CREATURE_HUNT_PRIMES = Collections.newSetFromMap(new WeakHashMap<>());
    /** Creepers whose committed fuse is a block siege (allies flee and get blast damage reduction). */
    private static final Set<Creeper> BLOCK_SIEGE_PRIMES = Collections.newSetFromMap(new WeakHashMap<>());

    private CreeperActions() {
    }

    /** True while the creeper's fuse is lit (ignited or swelling). */
    public static boolean isPriming(Creeper creeper) {
        return creeper.isIgnited() || creeper.getSwellDir() > 0;
    }

    /**
     * Freshly spawned creepers do not start the mod's auto-target / auto-detonation AI for a
     * short grace period. Vanilla aggro, chain reactions and manual ignition are unaffected.
     */
    public static boolean inSpawnGrace(Creeper creeper) {
        int graceTicks = Config.SPAWN_GRACE_TICKS.get();
        return graceTicks > 0 && creeper.tickCount < graceTicks;
    }

    /** Marks this creeper's committed fuse as a creature hunt. */
    public static void markCreatureHuntPrime(Creeper creeper) {
        CREATURE_HUNT_PRIMES.add(creeper);
        BLOCK_SIEGE_PRIMES.remove(creeper);
    }

    /** Marks this creeper's committed fuse as a block (non-creature target) siege. */
    public static void markBlockSiegePrime(Creeper creeper) {
        BLOCK_SIEGE_PRIMES.add(creeper);
        CREATURE_HUNT_PRIMES.remove(creeper);
    }

    public static boolean isCreatureHuntPrime(Creeper creeper) {
        return CREATURE_HUNT_PRIMES.contains(creeper);
    }

    public static boolean isBlockSiegePrime(Creeper creeper) {
        return BLOCK_SIEGE_PRIMES.contains(creeper);
    }

    /** True while this creeper's current target is a non-player living creature. */
    public static boolean isHuntingCreature(Creeper creeper) {
        LivingEntity target = creeper.getTarget();
        return target != null
                && !(target instanceof Player)
                && target.isAlive()
                && target.level() == creeper.level();
    }

    /**
     * True when the damage source is an explosion whose direct or indirect source is a creeper
     * other than the victim.
     */
    public static boolean isOtherCreeperExplosion(DamageSource source, Entity victim) {
        if (!source.is(DamageTypeTags.IS_EXPLOSION)) {
            return false;
        }
        return isOtherCreeper(source.getDirectEntity(), victim) || isOtherCreeper(source.getEntity(), victim);
    }

    private static boolean isOtherCreeper(@Nullable Entity source, Entity victim) {
        return source instanceof Creeper && source != victim;
    }

    /**
     * Returns the creeper responsible when {@code source} is a creeper explosion, or null
     * otherwise. Direct source wins (the exploding creeper); indirect covers TNT ignited by a
     * creeper, but only if the damage itself is explosion damage.
     */
    @Nullable
    public static Creeper creeperExplosionSource(DamageSource source) {
        if (!source.is(DamageTypeTags.IS_EXPLOSION)) {
            return null;
        }
        if (source.getDirectEntity() instanceof Creeper creeper) {
            return creeper;
        }
        if (source.getEntity() instanceof Creeper creeper) {
            return creeper;
        }
        return null;
    }

    /** Schedules the vanilla creeper explosion at the end of the current level tick. */
    public static void queueInstantDetonation(ServerLevel level, Creeper creeper) {
        PENDING_DETONATIONS.computeIfAbsent(level, ignored -> new HashSet<>()).add(creeper.getId());
        // Hold the creeper in place so it detonates where it was hit / stopped.
        creeper.setDeltaMovement(Vec3.ZERO);
    }

    /** True while this creeper is waiting for its queued instant detonation at the end of the tick. */
    public static boolean isQueuedForDetonation(ServerLevel level, Creeper creeper) {
        Set<Integer> pending = PENDING_DETONATIONS.get(level);
        return pending != null && pending.contains(creeper.getId());
    }

    /** Runs queued detonations for one level. Called from {@code LevelTickEvent.Post}. */
    public static void processPendingDetonations(ServerLevel level) {
        Set<Integer> pending = PENDING_DETONATIONS.remove(level);
        if (pending == null || pending.isEmpty()) {
            return;
        }
        // Any chain reactions caused below are queued into a fresh set and run next tick.
        for (int entityId : pending) {
            Entity entity = level.getEntity(entityId);
            if (entity instanceof Creeper creeper && creeper.isAlive() && !creeper.isRemoved()) {
                detonateNow(creeper);
            }
        }
    }

    /** Immediately invokes vanilla's creeper explosion (powered radius, effects, game events, ...). */
    public static void detonateNow(Creeper creeper) {
        if (creeper.level() instanceof ServerLevel && creeper.isAlive() && !creeper.isRemoved()) {
            creeper.explodeCreeper();
        }
    }

    public static void clear() {
        PENDING_DETONATIONS.clear();
        CREATURE_HUNT_PRIMES.clear();
        BLOCK_SIEGE_PRIMES.clear();
    }
}
