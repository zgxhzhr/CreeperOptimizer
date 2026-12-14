/*
 * This Source Code Form is subject to the terms of the Mozilla Public
 * License, v. 2.0. If a copy of the MPL was not distributed with this
 * file, You can obtain one at https://mozilla.org/MPL/2.0/.
 */
package io.github.zgxhzhr.creeperoptimizer;

import java.util.ArrayList;
import java.util.Collection;
import java.util.HashMap;
import java.util.IdentityHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.WeakHashMap;
import javax.annotation.Nullable;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.monster.Creeper;
import net.minecraft.world.level.block.state.BlockState;

/**
 * Siege escalation for loot chests and hunted creatures.
 *
 * <p>Option-1 escalation: the first creeper attacking a target uses the normal explosion radius.
 * If the explosion does not destroy the loot chest / kill the creature, that target's siege level
 * increases by one and the next creeper gets {@code radius_per_level} extra explosion radius per
 * level (capped by {@code max_level}). Once the target is destroyed / killed, its level is removed
 * and later explosions use the normal radius again.</p>
 *
 * <p>Escalation is tracked per target (loot chest position / creature UUID) and is runtime state
 * (cleared when the server stops). The boost is applied by raising the creeper's
 * {@code explosionRadius} field before its fuse is lit or before a blocked-route detonation is
 * queued. Vanilla's powered-creeper doubling still applies on top.</p>
 */
public final class SiegeEscalation {
    private record PendingExplosion(@Nullable BlockPos chestPos, @Nullable LivingEntity entityTarget, int appliedLevel) {
    }

    private record Resolution(@Nullable BlockPos chestPos, @Nullable LivingEntity entityTarget, int appliedLevel) {
    }

    /** Siege level per loot chest position, per level. */
    private static final Map<ServerLevel, Map<BlockPos, Integer>> CHEST_LEVELS = new IdentityHashMap<>();
    /** Siege level per hunted creature UUID, per level. */
    private static final Map<ServerLevel, Map<UUID, Integer>> ENTITY_LEVELS = new IdentityHashMap<>();
    /** Creepers whose current explosion is targeting an escalating target. */
    private static final Map<Creeper, PendingExplosion> PENDING = new WeakHashMap<>();
    /** Explosions that happened this tick and must be resolved after blocks/entities are updated. */
    private static final Map<ServerLevel, List<Resolution>> EXPLODED = new IdentityHashMap<>();

    private SiegeEscalation() {
    }

    /** Tags a creeper as exploding at a loot chest and boosts its radius for the current level. */
    public static void prepareLootChest(Creeper creeper, BlockPos chestPos) {
        if (!Config.LOOT_CHEST_ESCALATION_ENABLED.get() || !(creeper.level() instanceof ServerLevel level)) {
            return;
        }
        if (Config.ESCALATION_MAX_LEVEL.get() <= 0 || PENDING.containsKey(creeper)) {
            return;
        }
        BlockPos key = chestPos.immutable();
        BlockState state = level.getBlockState(key);
        if (!TargetRules.isLootContainer(level, key, state)) {
            return;
        }
        int siegeLevel = currentChestLevel(level, key);
        PENDING.put(creeper, new PendingExplosion(key, null, siegeLevel));
        boostRadius(creeper, siegeLevel);
    }

    /** Tags a creeper as exploding at a hunted creature and boosts its radius for the current level. */
    public static void prepareEntity(Creeper creeper, LivingEntity target) {
        if (!Config.ENTITY_ESCALATION_ENABLED.get() || !(creeper.level() instanceof ServerLevel level)) {
            return;
        }
        if (Config.ESCALATION_MAX_LEVEL.get() <= 0 || PENDING.containsKey(creeper)) {
            return;
        }
        if (!target.isAlive() || target.isRemoved()) {
            return;
        }
        int siegeLevel = currentEntityLevel(level, target);
        PENDING.put(creeper, new PendingExplosion(null, target, siegeLevel));
        boostRadius(creeper, siegeLevel);
    }

    private static void boostRadius(Creeper creeper, int siegeLevel) {
        if (siegeLevel > 0) {
            creeper.explosionRadius += siegeLevel * Config.ESCALATION_RADIUS_PER_LEVEL.get();
        }
    }

    /** Called from {@code ExplosionEvent.Detonate} for the creeper whose explosion just ran. */
    public static void onExplosion(ServerLevel level, Creeper creeper) {
        PendingExplosion pending = PENDING.remove(creeper);
        if (pending != null) {
            EXPLODED.computeIfAbsent(level, ignored -> new ArrayList<>())
                    .add(new Resolution(pending.chestPos(), pending.entityTarget(), pending.appliedLevel()));
        }
    }

    /**
     * Resolves explosions that occurred during this tick. Runs at the end of the level tick, after
     * the explosion has actually destroyed blocks and applied damage / deaths.
     */
    public static void resolvePending(ServerLevel level) {
        List<Resolution> resolutions = EXPLODED.remove(level);
        if (resolutions == null || resolutions.isEmpty()) {
            return;
        }
        int maxLevel = Config.ESCALATION_MAX_LEVEL.get();
        for (Resolution resolution : resolutions) {
            if (resolution.chestPos() != null) {
                resolveChest(level, resolution.chestPos(), resolution.appliedLevel(), maxLevel);
            } else if (resolution.entityTarget() != null) {
                resolveEntity(level, resolution.entityTarget(), resolution.appliedLevel(), maxLevel);
            }
        }
    }

    private static void resolveChest(ServerLevel level, BlockPos chestPos, int appliedLevel, int maxLevel) {
        BlockState state = level.getBlockState(chestPos);
        boolean survived = Config.LOOT_CHEST_ESCALATION_ENABLED.get()
                && TargetRules.isLootContainer(level, chestPos, state);
        Map<BlockPos, Integer> levels = CHEST_LEVELS.get(level);
        if (survived && maxLevel > 0) {
            if (levels == null) {
                levels = CHEST_LEVELS.computeIfAbsent(level, ignored -> new HashMap<>());
            }
            int next = Math.min(maxLevel, appliedLevel + 1);
            int merged = Math.min(maxLevel, Math.max(levels.getOrDefault(chestPos, 0), next));
            if (merged > 0) {
                levels.put(chestPos, merged);
            }
        } else if (levels != null) {
            levels.remove(chestPos);
            removeIfEmpty(CHEST_LEVELS, level, levels);
        }
    }

    private static void resolveEntity(ServerLevel level, LivingEntity target, int appliedLevel, int maxLevel) {
        boolean survived = Config.ENTITY_ESCALATION_ENABLED.get()
                && target.isAlive()
                && !target.isRemoved()
                && target.level() == level;
        Map<UUID, Integer> levels = ENTITY_LEVELS.get(level);
        UUID id = target.getUUID();
        if (survived && maxLevel > 0) {
            if (levels == null) {
                levels = ENTITY_LEVELS.computeIfAbsent(level, ignored -> new HashMap<>());
            }
            int next = Math.min(maxLevel, appliedLevel + 1);
            int merged = Math.min(maxLevel, Math.max(levels.getOrDefault(id, 0), next));
            if (merged > 0) {
                levels.put(id, merged);
            }
        } else if (levels != null) {
            levels.remove(id);
            removeIfEmpty(ENTITY_LEVELS, level, levels);
        }
    }

    /** Forgets chest escalation when a loot chest is destroyed by something else. */
    public static void forgetChest(ServerLevel level, BlockPos pos) {
        Map<BlockPos, Integer> levels = CHEST_LEVELS.get(level);
        if (levels != null) {
            levels.remove(pos);
            removeIfEmpty(CHEST_LEVELS, level, levels);
        }
    }

    public static void forgetChests(ServerLevel level, Collection<BlockPos> positions) {
        Map<BlockPos, Integer> levels = CHEST_LEVELS.get(level);
        if (levels == null || levels.isEmpty()) {
            return;
        }
        for (BlockPos pos : positions) {
            levels.remove(pos);
        }
        removeIfEmpty(CHEST_LEVELS, level, levels);
    }

    /** Forgets creature escalation when the creature dies. */
    public static void forgetEntity(ServerLevel level, UUID entityId) {
        Map<UUID, Integer> levels = ENTITY_LEVELS.get(level);
        if (levels != null) {
            levels.remove(entityId);
            removeIfEmpty(ENTITY_LEVELS, level, levels);
        }
    }

    public static void clear() {
        CHEST_LEVELS.clear();
        ENTITY_LEVELS.clear();
        PENDING.clear();
        EXPLODED.clear();
    }

    private static int currentChestLevel(ServerLevel level, BlockPos pos) {
        Map<BlockPos, Integer> levels = CHEST_LEVELS.get(level);
        if (levels == null) {
            return 0;
        }
        Integer stored = levels.get(pos);
        if (stored == null) {
            return 0;
        }
        if (!TargetRules.isLootContainer(level, pos, level.getBlockState(pos))) {
            // The chest was destroyed / looted while no targeting creeper was pending.
            levels.remove(pos);
            removeIfEmpty(CHEST_LEVELS, level, levels);
            return 0;
        }
        return clampLevel(levels, pos, stored, maxLevel());
    }

    private static int currentEntityLevel(ServerLevel level, LivingEntity target) {
        Map<UUID, Integer> levels = ENTITY_LEVELS.get(level);
        if (levels == null) {
            return 0;
        }
        UUID id = target.getUUID();
        Integer stored = levels.get(id);
        if (stored == null) {
            return 0;
        }
        Entity current = level.getEntity(id);
        if (!(current instanceof LivingEntity living) || !living.isAlive()) {
            levels.remove(id);
            removeIfEmpty(ENTITY_LEVELS, level, levels);
            return 0;
        }
        return clampLevel(levels, id, stored, maxLevel());
    }

    private static int maxLevel() {
        return Config.ESCALATION_MAX_LEVEL.get();
    }

    private static <K> int clampLevel(Map<K, Integer> levels, K key, int stored, int maxLevel) {
        int clamped = Math.min(stored, maxLevel);
        if (clamped <= 0) {
            levels.remove(key);
            return 0;
        }
        return clamped;
    }

    private static <K> void removeIfEmpty(Map<ServerLevel, Map<K, Integer>> outer, ServerLevel level, Map<K, Integer> inner) {
        if (inner.isEmpty()) {
            outer.remove(level);
        }
    }
}
