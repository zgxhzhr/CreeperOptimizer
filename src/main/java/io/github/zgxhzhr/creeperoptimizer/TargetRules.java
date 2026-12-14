/*
 * This Source Code Form is subject to the terms of the Mozilla Public
 * License, v. 2.0. If a copy of the MPL was not distributed with this
 * file, You can obtain one at https://mozilla.org/MPL/2.0/.
 */
package io.github.zgxhzhr.creeperoptimizer;

import java.util.ArrayList;
import java.util.List;
import javax.annotation.Nullable;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.level.block.entity.RandomizableContainerBlockEntity;
import net.minecraft.world.level.block.state.BlockState;

/**
 * Immutable, pre-compiled view of the target configuration. Rebuilt automatically when any
 * relevant config value changes (the snapshot comparison short-circuits on identical list instances).
 */
public final class TargetRules {
    private static volatile TargetRules cached;

    private final Snapshot snapshot;
    private final BlockRule containerBlocks;
    private final BlockRule altarBlocks;
    private final BlockRule techMachineBlocks;
    private final BlockRule redstoneBlocks;
    private final BlockRule extraBlocks;
    private final EntityRule targetEntities;
    private final boolean lootContainersEnabled;
    private final boolean playerPlacedContainersEnabled;

    private TargetRules(Snapshot snapshot) {
        this.snapshot = snapshot;
        this.containerBlocks = BlockRule.compile(snapshot.containerBlocks);
        this.altarBlocks = snapshot.altarsEnabled ? BlockRule.compile(snapshot.altarBlocks) : BlockRule.empty();
        this.techMachineBlocks = snapshot.techMachinesEnabled ? BlockRule.compile(snapshot.techMachineBlocks) : BlockRule.empty();
        this.redstoneBlocks = snapshot.redstoneEnabled ? BlockRule.compile(snapshot.redstoneBlocks) : BlockRule.empty();
        this.extraBlocks = snapshot.extraBlocksEnabled ? BlockRule.compile(snapshot.extraBlocks) : BlockRule.empty();
        this.lootContainersEnabled = snapshot.lootContainersEnabled;
        this.playerPlacedContainersEnabled = snapshot.playerPlacedContainersEnabled;

        List<String> entityEntries = new ArrayList<>();
        if (snapshot.entityTargetsEnabled) {
            if (snapshot.villagersEnabled) {
                entityEntries.addAll(snapshot.villagerEntities);
            }
            if (snapshot.golemsEnabled) {
                entityEntries.addAll(snapshot.golemEntities);
            }
            if (snapshot.extraEntitiesEnabled) {
                entityEntries.addAll(snapshot.extraEntities);
            }
        }
        this.targetEntities = EntityRule.compile(entityEntries);
    }

    public static TargetRules current() {
        Snapshot snapshot = Snapshot.capture();
        TargetRules local = cached;
        if (local != null && local.snapshot.equals(snapshot)) {
            return local;
        }
        synchronized (TargetRules.class) {
            local = cached;
            if (local != null && local.snapshot.equals(snapshot)) {
                return local;
            }
            local = new TargetRules(snapshot);
            cached = local;
            return local;
        }
    }

    public boolean hasSpecialContainerTargets() {
        return this.lootContainersEnabled || (this.playerPlacedContainersEnabled && !this.containerBlocks.isEmpty());
    }

    public boolean hasBlockTargets() {
        return hasSpecialContainerTargets() || hasOtherBlockTargets();
    }

    public boolean hasOtherBlockTargets() {
        return !this.altarBlocks.isEmpty()
                || !this.techMachineBlocks.isEmpty()
                || !this.redstoneBlocks.isEmpty()
                || !this.extraBlocks.isEmpty();
    }

    public boolean hasEntityTargets() {
        return !this.targetEntities.isEmpty();
    }

    public boolean lootContainersEnabled() {
        return this.lootContainersEnabled;
    }

    /** True when player-placed containers are enabled and the container block list is non-empty. */
    public boolean scansPlayerPlacedContainers() {
        return this.playerPlacedContainersEnabled && !this.containerBlocks.isEmpty();
    }

    /** Whether the block at {@code pos} is a container with an unlooted loot table. */
    public static boolean isLootContainer(ServerLevel level, BlockPos pos, BlockState state) {
        return state.hasBlockEntity()
                && level.getBlockEntity(pos) instanceof RandomizableContainerBlockEntity container
                && container.getLootTable() != null;
    }

    /** A loot-table container or a player-placed tracked container. */
    public boolean isSpecialContainer(ServerLevel level, BlockPos pos, BlockState state) {
        if (this.playerPlacedContainersEnabled
                && !this.containerBlocks.isEmpty()
                && this.containerBlocks.matches(state)
                && PlayerPlacedContainerTracker.get(level).isMarked(pos)) {
            return true;
        }
        return this.lootContainersEnabled && isLootContainer(level, pos, state);
    }

    /** Altars, tech machines, redstone and extra blocks (not special containers). */
    public boolean isOtherTarget(BlockState state) {
        return (!this.altarBlocks.isEmpty() && this.altarBlocks.matches(state))
                || (!this.techMachineBlocks.isEmpty() && this.techMachineBlocks.matches(state))
                || (!this.redstoneBlocks.isEmpty() && this.redstoneBlocks.matches(state))
                || (!this.extraBlocks.isEmpty() && this.extraBlocks.matches(state));
    }

    /** Re-validates a previously selected target block. */
    public boolean isStillTarget(ServerLevel level, BlockPos pos, @Nullable BlockState state) {
        if (state == null || state.isAir()) {
            return false;
        }
        return isSpecialContainer(level, pos, state) || isOtherTarget(state);
    }

    /** Whether a block placed by a player should be recorded as a tracked container. */
    public boolean isTrackedContainer(BlockState state) {
        return !this.containerBlocks.isEmpty() && this.containerBlocks.matches(state);
    }

    public boolean isTargetEntity(EntityType<?> type) {
        return this.targetEntities.matches(type);
    }

    private record Snapshot(
            boolean lootContainersEnabled,
            boolean playerPlacedContainersEnabled,
            boolean altarsEnabled,
            boolean techMachinesEnabled,
            boolean redstoneEnabled,
            boolean extraBlocksEnabled,
            List<? extends String> containerBlocks,
            List<? extends String> altarBlocks,
            List<? extends String> techMachineBlocks,
            List<? extends String> redstoneBlocks,
            List<? extends String> extraBlocks,
            boolean entityTargetsEnabled,
            boolean villagersEnabled,
            boolean golemsEnabled,
            boolean extraEntitiesEnabled,
            List<? extends String> villagerEntities,
            List<? extends String> golemEntities,
            List<? extends String> extraEntities
    ) {
        static Snapshot capture() {
            return new Snapshot(
                    Config.LOOT_CONTAINERS_ENABLED.get(),
                    Config.PLAYER_PLACED_CONTAINERS_ENABLED.get(),
                    Config.ALTARS_ENABLED.get(),
                    Config.TECH_MACHINES_ENABLED.get(),
                    Config.REDSTONE_ENABLED.get(),
                    Config.EXTRA_BLOCKS_ENABLED.get(),
                    Config.CONTAINER_BLOCKS.get(),
                    Config.ALTAR_BLOCKS.get(),
                    Config.TECH_MACHINE_BLOCKS.get(),
                    Config.REDSTONE_BLOCKS.get(),
                    Config.EXTRA_BLOCKS.get(),
                    Config.ENTITY_TARGETS_ENABLED.get(),
                    Config.VILLAGERS_ENABLED.get(),
                    Config.GOLEMS_ENABLED.get(),
                    Config.EXTRA_ENTITIES_ENABLED.get(),
                    Config.VILLAGER_ENTITIES.get(),
                    Config.GOLEM_ENTITIES.get(),
                    Config.EXTRA_ENTITIES.get()
            );
        }
    }
}
