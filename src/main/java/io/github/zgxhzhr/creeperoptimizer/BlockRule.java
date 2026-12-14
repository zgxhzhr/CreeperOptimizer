/*
 * This Source Code Form is subject to the terms of the Mozilla Public
 * License, v. 2.0. If a copy of the MPL was not distributed with this
 * file, You can obtain one at https://mozilla.org/MPL/2.0/.
 */
package io.github.zgxhzhr.creeperoptimizer;

import com.mojang.logging.LogUtils;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Set;
import java.util.regex.Pattern;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.tags.TagKey;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import org.slf4j.Logger;

/**
 * Compiled matcher for a block list from the config.
 *
 * <p>Accepted entries: exact block ids, {@code #namespace:path} block tags and glob patterns
 * containing {@code *} (for example {@code mekanism:*_factory}).</p>
 */
final class BlockRule {
    private static final Logger LOGGER = LogUtils.getLogger();
    private static final BlockRule EMPTY = new BlockRule(Set.of(), List.of(), List.of());

    private final Set<ResourceLocation> exactIds;
    private final List<TagKey<Block>> tags;
    private final List<Pattern> patterns;

    private BlockRule(Set<ResourceLocation> exactIds, List<TagKey<Block>> tags, List<Pattern> patterns) {
        this.exactIds = exactIds;
        this.tags = tags;
        this.patterns = patterns;
    }

    static BlockRule empty() {
        return EMPTY;
    }

    static BlockRule compile(List<? extends String> entries) {
        if (entries.isEmpty()) {
            return EMPTY;
        }
        Set<ResourceLocation> ids = new HashSet<>();
        List<TagKey<Block>> tags = new ArrayList<>();
        List<Pattern> patterns = new ArrayList<>();
        for (String raw : entries) {
            if (raw == null || raw.isBlank()) {
                continue;
            }
            String entry = raw.trim().toLowerCase(Locale.ROOT);
            if (entry.charAt(0) == '#') {
                ResourceLocation id = ResourceLocation.tryParse(entry.substring(1));
                if (id == null) {
                    LOGGER.warn("[creeperoptimizer] Ignoring invalid block tag '{}' in config", raw);
                } else {
                    tags.add(TagKey.create(Registries.BLOCK, id));
                }
            } else if (entry.indexOf('*') >= 0) {
                patterns.add(compileGlob(entry));
            } else {
                ResourceLocation id = ResourceLocation.tryParse(entry);
                if (id == null) {
                    LOGGER.warn("[creeperoptimizer] Ignoring invalid block id '{}' in config", raw);
                } else {
                    ids.add(id);
                }
            }
        }
        return new BlockRule(Set.copyOf(ids), List.copyOf(tags), List.copyOf(patterns));
    }

    static Pattern compileGlob(String glob) {
        StringBuilder regex = new StringBuilder(glob.length() + 8);
        String[] parts = glob.split("\\*", -1);
        for (int i = 0; i < parts.length; i++) {
            if (i > 0) {
                regex.append(".*");
            }
            if (!parts[i].isEmpty()) {
                regex.append(Pattern.quote(parts[i]));
            }
        }
        return Pattern.compile(regex.toString());
    }

    boolean isEmpty() {
        return this.exactIds.isEmpty() && this.tags.isEmpty() && this.patterns.isEmpty();
    }

    boolean matches(BlockState state) {
        if (isEmpty()) {
            return false;
        }
        Block block = state.getBlock();
        ResourceLocation id = BuiltInRegistriesHelper.blockId(block);
        if (this.exactIds.contains(id)) {
            return true;
        }
        for (TagKey<Block> tag : this.tags) {
            if (state.is(tag)) {
                return true;
            }
        }
        if (!this.patterns.isEmpty()) {
            String idString = id.toString();
            for (Pattern pattern : this.patterns) {
                if (pattern.matcher(idString).matches()) {
                    return true;
                }
            }
        }
        return false;
    }
}
