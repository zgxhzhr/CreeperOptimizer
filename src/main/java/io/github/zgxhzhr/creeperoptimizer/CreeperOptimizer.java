/*
 * This Source Code Form is subject to the terms of the Mozilla Public
 * License, v. 2.0. If a copy of the MPL was not distributed with this
 * file, You can obtain one at https://mozilla.org/MPL/2.0/.
 */
package io.github.zgxhzhr.creeperoptimizer;

import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.fml.ModContainer;
import net.neoforged.fml.config.ModConfig;
import net.neoforged.fml.common.Mod;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.entity.EntityAttributeModificationEvent;

@Mod(CreeperOptimizer.MOD_ID)
public final class CreeperOptimizer {
    public static final String MOD_ID = "creeperoptimizer";
    /**
     * Large construction-time follow range so the path navigator's path finder is allocated with
     * enough visited-node budget for long-range hunts. The effective follow range is set from the
     * config when a creeper joins a level.
     */
    private static final double PATHFINDER_FOLLOW_RANGE = 128.0D;

    public CreeperOptimizer(IEventBus modEventBus, ModContainer modContainer) {
        modContainer.registerConfig(ModConfig.Type.COMMON, Config.SPEC);
        modEventBus.addListener(CreeperOptimizer::onEntityAttributeModification);
        NeoForge.EVENT_BUS.register(new CreeperEvents());
    }

    private static void onEntityAttributeModification(EntityAttributeModificationEvent event) {
        event.add(EntityType.CREEPER, Attributes.FOLLOW_RANGE, PATHFINDER_FOLLOW_RANGE);
    }
}
