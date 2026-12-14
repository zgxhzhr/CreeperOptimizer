/*
 * This Source Code Form is subject to the terms of the Mozilla Public
 * License, v. 2.0. If a copy of the MPL was not distributed with this
 * file, You can obtain one at https://mozilla.org/MPL/2.0/.
 */
package io.github.zgxhzhr.creeperoptimizer;

import it.unimi.dsi.fastutil.longs.LongOpenHashSet;
import java.util.Collection;
import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.saveddata.SavedData;

/**
 * Per-dimension persistent set of container positions that were placed by a player.
 * Stored in {@code data/creeperoptimizer_player_placed_containers.dat}.
 */
public final class PlayerPlacedContainerTracker extends SavedData {
    private static final String DATA_NAME = "creeperoptimizer_player_placed_containers";
    private static final String TAG_POSITIONS = "positions";

    private static final SavedData.Factory<PlayerPlacedContainerTracker> FACTORY =
            new SavedData.Factory<>(PlayerPlacedContainerTracker::new, PlayerPlacedContainerTracker::load);

    private final LongOpenHashSet positions = new LongOpenHashSet();

    public static PlayerPlacedContainerTracker get(ServerLevel level) {
        return level.getDataStorage().computeIfAbsent(FACTORY, DATA_NAME);
    }

    public boolean isMarked(BlockPos pos) {
        return this.positions.contains(pos.asLong());
    }

    public void mark(BlockPos pos) {
        if (this.positions.add(pos.asLong())) {
            this.setDirty();
        }
    }

    public void unmark(BlockPos pos) {
        if (this.positions.remove(pos.asLong())) {
            this.setDirty();
        }
    }

    public void unmarkAll(Collection<BlockPos> blocks) {
        boolean changed = false;
        for (BlockPos pos : blocks) {
            changed |= this.positions.remove(pos.asLong());
        }
        if (changed) {
            this.setDirty();
        }
    }

    private static PlayerPlacedContainerTracker load(CompoundTag tag, HolderLookup.Provider registries) {
        PlayerPlacedContainerTracker tracker = new PlayerPlacedContainerTracker();
        for (long packed : tag.getLongArray(TAG_POSITIONS)) {
            tracker.positions.add(packed);
        }
        return tracker;
    }

    @Override
    public CompoundTag save(CompoundTag tag, HolderLookup.Provider registries) {
        tag.putLongArray(TAG_POSITIONS, this.positions.toLongArray());
        return tag;
    }
}
