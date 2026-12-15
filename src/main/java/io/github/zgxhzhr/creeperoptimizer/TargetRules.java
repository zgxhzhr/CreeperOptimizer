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
    private final BlockRule farmlandBlocks;
    private final BlockRule workstationBlocks;
    private final BlockRule bedBlocks;
    private final BlockRule extraBlocks;
    private final EntityRule targetEntities;
    private final boolean containersEnabled;

    private TargetRules(Snapshot snapshot) {
        this.snapshot = snapshot;
        this.containersEnabled = snapshot.containersEnabled;
        this.containerBlocks = snapshot.containersEnabled ? BlockRule.compile(snapshot.containerBlocks) : BlockRule.empty();
        this.altarBlocks = snapshot.altarsEnabled ? BlockRule.compile(snapshot.altarBlocks) : BlockRule.empty();
        this.techMachineBlocks = snapshot.techMachinesEnabled ? BlockRule.compile(snapshot.techMachineBlocks) : BlockRule.empty();
        this.redstoneBlocks = snapshot.redstoneEnabled ? BlockRule.compile(snapshot.redstoneBlocks) : BlockRule.empty();
        this.farmlandBlocks = snapshot.farmlandEnabled ? BlockRule.compile(snapshot.farmlandBlocks) : BlockRule.empty();
        this.workstationBlocks = snapshot.workstationsEnabled ? BlockRule.compile(snapshot.workstationBlocks) : BlockRule.empty();
        this.bedBlocks = snapshot.bedsEnabled ? BlockRule.compile(snapshot.bedBlocks) : BlockRule.empty();
        this.extraBlocks = snapshot.extraBlocksEnabled ? BlockRule.compile(snapshot.extraBlocks) : BlockRule.empty();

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

    /** Containers are the "special" priority targets (all chests / containers). */
    public boolean hasSpecialContainerTargets() {
        return this.containersEnabled;
    }

    public boolean hasBlockTargets() {
        return hasSpecialContainerTargets() || hasOtherBlockTargets();
    }

    public boolean hasOtherBlockTargets() {
        return !this.altarBlocks.isEmpty()
                || !this.techMachineBlocks.isEmpty()
                || !this.redstoneBlocks.isEmpty()
                || !this.farmlandBlocks.isEmpty()
                || !this.workstationBlocks.isEmpty()
                || !this.bedBlocks.isEmpty()
                || !this.extraBlocks.isEmpty();
    }

    public boolean hasEntityTargets() {
        return !this.targetEntities.isEmpty();
    }

    /** True when container blocks should be matched directly by block state during scans. */
    public boolean scansContainerBlocks() {
        return this.containersEnabled && !this.containerBlocks.isEmpty();
    }

    /** True when the chunk block-entity map should be scanned for loot-table containers. */
    public boolean scansLootContainers() {
        return this.containersEnabled;
    }

    /** Whether the block at {@code pos} is a container with an unlooted loot table. */
    public static boolean isLootContainer(ServerLevel level, BlockPos pos, BlockState state) {
        return state.hasBlockEntity()
                && level.getBlockEntity(pos) instanceof RandomizableContainerBlockEntity container
                && container.getLootTable() != null;
    }

    /** Whether the block state matches the configured container block list (all chests by default). */
    public boolean isContainerBlock(BlockState state) {
        return !this.containerBlocks.isEmpty() && this.containerBlocks.matches(state);
    }

    /** Any configured container block (all chests by default), or a loot-table container. */
    public boolean isSpecialContainer(ServerLevel level, BlockPos pos, BlockState state) {
        if (!this.containersEnabled) {
            return false;
        }
        return this.isContainerBlock(state) || isLootContainer(level, pos, state);
    }

    /** Altars, tech machines, redstone, farmland, workstations and extra blocks. */
    public boolean isOtherTarget(BlockState state) {
        return (!this.altarBlocks.isEmpty() && this.altarBlocks.matches(state))
                || (!this.techMachineBlocks.isEmpty() && this.techMachineBlocks.matches(state))
                || (!this.redstoneBlocks.isEmpty() && this.redstoneBlocks.matches(state))
                || (!this.farmlandBlocks.isEmpty() && this.farmlandBlocks.matches(state))
                || (!this.workstationBlocks.isEmpty() && this.workstationBlocks.matches(state))
                || (!this.bedBlocks.isEmpty() && this.bedBlocks.matches(state))
                || (!this.extraBlocks.isEmpty() && this.extraBlocks.matches(state));
    }

    /** Re-validates a previously selected target block. */
    public boolean isStillTarget(ServerLevel level, BlockPos pos, @Nullable BlockState state) {
        if (state == null || state.isAir()) {
            return false;
        }
        return isSpecialContainer(level, pos, state) || isOtherTarget(state);
    }

    /** Whether a block position still counts as a siege-escalation target (used after explosions). */
    public static boolean isSiegeTarget(ServerLevel level, BlockPos pos, @Nullable BlockState state) {
        if (state == null || state.isAir()) {
            return false;
        }
        TargetRules rules = current();
        return rules.isSpecialContainer(level, pos, state) || rules.isOtherTarget(state);
    }

    public boolean isTargetEntity(EntityType<?> type) {
        return this.targetEntities.matches(type);
    }

    private record Snapshot(
            boolean containersEnabled,
            boolean altarsEnabled,
            boolean techMachinesEnabled,
            boolean redstoneEnabled,
            boolean farmlandEnabled,
            boolean workstationsEnabled,
            boolean bedsEnabled,
            boolean extraBlocksEnabled,
            List<? extends String> containerBlocks,
            List<? extends String> altarBlocks,
            List<? extends String> techMachineBlocks,
            List<? extends String> redstoneBlocks,
            List<? extends String> farmlandBlocks,
            List<? extends String> workstationBlocks,
            List<? extends String> bedBlocks,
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
                    Config.CONTAINERS_ENABLED.get(),
                    Config.ALTARS_ENABLED.get(),
                    Config.TECH_MACHINES_ENABLED.get(),
                    Config.REDSTONE_ENABLED.get(),
                    Config.FARMLAND_ENABLED.get(),
                    Config.WORKSTATIONS_ENABLED.get(),
                    Config.BEDS_ENABLED.get(),
                    Config.EXTRA_BLOCKS_ENABLED.get(),
                    Config.CONTAINER_BLOCKS.get(),
                    Config.ALTAR_BLOCKS.get(),
                    Config.TECH_MACHINE_BLOCKS.get(),
                    Config.REDSTONE_BLOCKS.get(),
                    Config.FARMLAND_BLOCKS.get(),
                    Config.WORKSTATION_BLOCKS.get(),
                    Config.BED_BLOCKS.get(),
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
