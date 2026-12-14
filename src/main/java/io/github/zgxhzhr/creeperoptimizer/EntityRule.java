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
import net.minecraft.world.entity.EntityType;
import org.slf4j.Logger;

/**
 * Compiled matcher for an entity list from the config. Same syntax as {@link BlockRule}.
 */
final class EntityRule {
    private static final Logger LOGGER = LogUtils.getLogger();
    private static final EntityRule EMPTY = new EntityRule(Set.of(), List.of(), List.of());

    private final Set<ResourceLocation> exactIds;
    private final List<TagKey<EntityType<?>>> tags;
    private final List<Pattern> patterns;

    private EntityRule(Set<ResourceLocation> exactIds, List<TagKey<EntityType<?>>> tags, List<Pattern> patterns) {
        this.exactIds = exactIds;
        this.tags = tags;
        this.patterns = patterns;
    }

    static EntityRule empty() {
        return EMPTY;
    }

    static EntityRule compile(List<? extends String> entries) {
        if (entries.isEmpty()) {
            return EMPTY;
        }
        Set<ResourceLocation> ids = new HashSet<>();
        List<TagKey<EntityType<?>>> tags = new ArrayList<>();
        List<Pattern> patterns = new ArrayList<>();
        for (String raw : entries) {
            if (raw == null || raw.isBlank()) {
                continue;
            }
            String entry = raw.trim().toLowerCase(Locale.ROOT);
            if (entry.charAt(0) == '#') {
                ResourceLocation id = ResourceLocation.tryParse(entry.substring(1));
                if (id == null) {
                    LOGGER.warn("[creeperoptimizer] Ignoring invalid entity tag '{}' in config", raw);
                } else {
                    tags.add(TagKey.create(Registries.ENTITY_TYPE, id));
                }
            } else if (entry.indexOf('*') >= 0) {
                patterns.add(BlockRule.compileGlob(entry));
            } else {
                ResourceLocation id = ResourceLocation.tryParse(entry);
                if (id == null) {
                    LOGGER.warn("[creeperoptimizer] Ignoring invalid entity id '{}' in config", raw);
                } else {
                    ids.add(id);
                }
            }
        }
        return new EntityRule(Set.copyOf(ids), List.copyOf(tags), List.copyOf(patterns));
    }

    boolean isEmpty() {
        return this.exactIds.isEmpty() && this.tags.isEmpty() && this.patterns.isEmpty();
    }

    boolean matches(EntityType<?> type) {
        if (isEmpty()) {
            return false;
        }
        ResourceLocation id = BuiltInRegistriesHelper.entityId(type);
        if (this.exactIds.contains(id)) {
            return true;
        }
        for (TagKey<EntityType<?>> tag : this.tags) {
            if (type.is(tag)) {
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
