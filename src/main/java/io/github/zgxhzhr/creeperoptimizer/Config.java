/*
 * This Source Code Form is subject to the terms of the Mozilla Public
 * License, v. 2.0. If a copy of the MPL was not distributed with this
 * file, You can obtain one at https://mozilla.org/MPL/2.0/.
 */
package io.github.zgxhzhr.creeperoptimizer;

import java.util.List;
import net.neoforged.neoforge.common.ModConfigSpec;

/**
 * Common (global) configuration. The generated file is {@code config/creeperoptimizer-common.toml}.
 *
 * <p>List entries accept block / entity ids ({@code minecraft:chest}), tags
 * ({@code #c:chests}) and simple glob patterns using {@code *} ({@code mekanism:*_factory}).</p>
 */
public final class Config {
    private static final List<String> DEFAULT_CONTAINER_BLOCKS = List.of(
            "minecraft:chest",
            "minecraft:trapped_chest",
            "minecraft:barrel",
            "#c:chests",
            "#c:barrels",
            "#minecraft:shulker_boxes"
    );

    private static final List<String> DEFAULT_ALTAR_BLOCKS = List.of(
            "*:*altar*",
            "*:ritual_brazier",
            "*:enchanting_apparatus",
            "*:arcane_core",
            "*:imbuement_chamber",
            "*:runic_altar",
            "*:terra_plate",
            "*:alchemy_catalyst",
            "*:apothecary_*",
            "*:soulforge",
            "*:alchemytable",
            "*:spirit_crucible",
            "*:cursed_infuser"
    );

    private static final List<String> DEFAULT_TECH_MACHINE_BLOCKS = List.of(
            "*:*_factory",
            "*:machine_*",
            "*:*_machine",
            "mekanism:enrichment_chamber",
            "mekanism:metallurgic_infuser",
            "mekanism:combiner",
            "mekanism:purification_chamber",
            "mekanism:chemical_injection_chamber",
            "mekanism:crusher",
            "mekanism:energized_smelter",
            "mekanism:precision_sawmill",
            "mekanism:osmium_compressor",
            "mekanism:electrolytic_separator",
            "mekanism:pressurized_reaction_chamber",
            "mekanism:rotary_condensentrator",
            "mekanism:chemical_oxidizer",
            "mekanism:chemical_infuser",
            "mekanism:chemical_dissolution_chamber",
            "mekanism:chemical_washer",
            "mekanism:chemical_crystallizer",
            "create:mechanical_press",
            "create:mechanical_mixer",
            "create:mechanical_drill",
            "create:mechanical_saw",
            "create:mechanical_plough",
            "create:mechanical_harvester",
            "create:mechanical_roller",
            "create:mechanical_crafter",
            "create:millstone",
            "create:crushing_wheel",
            "create:encased_fan",
            "create:deployer",
            "create:basin",
            "create:depot",
            "create:blaze_burner",
            "create:sequenced_gearshift",
            "create:rotation_speed_controller",
            "create:mechanical_pump",
            "create:steam_engine",
            "create:item_vault",
            "immersiveengineering:crusher",
            "immersiveengineering:squeezer",
            "immersiveengineering:fermenter",
            "immersiveengineering:mixer",
            "immersiveengineering:refinery",
            "immersiveengineering:arc_furnace",
            "immersiveengineering:assembler",
            "immersiveengineering:auto_workbench",
            "immersiveengineering:blast_furnace",
            "immersiveengineering:coke_oven",
            "immersiveengineering:alloy_smelter",
            "immersiveengineering:metal_press",
            "immersiveengineering:excavator",
            "immersiveengineering:bottling_machine",
            "immersiveengineering:packer",
            "immersiveengineering:sawmill",
            "ae2:inscriber",
            "ae2:charger",
            "ae2:molecular_assembler",
            "ae2:quartz_growth_accelerator",
            "industrialforegoing:dissolution_chamber",
            "industrialforegoing:fluid_extractor",
            "industrialforegoing:block_breaker",
            "industrialforegoing:block_placer",
            "industrialforegoing:plant_gatherer",
            "industrialforegoing:plant_sower",
            "industrialforegoing:plant_fertilizer",
            "industrialforegoing:fluid_collector",
            "industrialforegoing:fluid_placer",
            "industrialforegoing:mechanical_dirt",
            "industrialforegoing:fermentation_station",
            "powah:furnator_*",
            "powah:magmator_*",
            "powah:thermo_generator_*",
            "powah:solar_panel_*",
            "powah:reactor_*",
            "enderio:alloy_smelter",
            "enderio:sag_mill",
            "enderio:slice_and_splice",
            "enderio:soul_engine",
            "enderio:stirling_generator",
            "enderio:impulse_hopper",
            "enderio:crafter",
            "enderio:painting_machine"
    );

    private static final List<String> DEFAULT_REDSTONE_BLOCKS = List.of(
            "minecraft:redstone_wire",
            "minecraft:redstone_torch",
            "minecraft:redstone_wall_torch",
            "minecraft:redstone_lamp",
            "minecraft:redstone_block",
            "minecraft:repeater",
            "minecraft:comparator",
            "minecraft:observer",
            "minecraft:piston",
            "minecraft:sticky_piston",
            "minecraft:dispenser",
            "minecraft:dropper",
            "minecraft:hopper",
            "minecraft:lever",
            "minecraft:daylight_detector",
            "minecraft:target",
            "minecraft:tripwire_hook",
            "minecraft:tripwire",
            "minecraft:note_block",
            "minecraft:sculk_sensor",
            "minecraft:calibrated_sculk_sensor",
            "minecraft:trapped_chest",
            "#minecraft:buttons",
            "#minecraft:pressure_plates"
    );

    private static final List<String> DEFAULT_FARMLAND_BLOCKS = List.of(
            "minecraft:farmland",
            "*:farmland"
    );

    private static final List<String> DEFAULT_WORKSTATION_BLOCKS = List.of(
            "minecraft:composter",
            "minecraft:barrel",
            "minecraft:smoker",
            "minecraft:blast_furnace",
            "minecraft:cartography_table",
            "minecraft:fletching_table",
            "minecraft:grindstone",
            "minecraft:lectern",
            "minecraft:loom",
            "minecraft:smithing_table",
            "minecraft:stonecutter",
            "minecraft:brewing_stand",
            "#minecraft:cauldrons"
    );

    private static final List<String> DEFAULT_BED_BLOCKS = List.of(
            "#minecraft:beds"
    );

    private static final List<String> DEFAULT_VILLAGER_ENTITIES = List.of(
            "minecraft:villager"
    );

    private static final List<String> DEFAULT_GOLEM_ENTITIES = List.of(
            "minecraft:iron_golem",
            "*:copper_golem"
    );

    public static final ModConfigSpec SPEC;

    // [general]
    public static final ModConfigSpec.BooleanValue ENABLED;
    public static final ModConfigSpec.BooleanValue CHAIN_REACTION_ENABLED;
    public static final ModConfigSpec.DoubleValue CHAIN_REACTION_THRESHOLD;
    public static final ModConfigSpec.IntValue SPAWN_GRACE_TICKS;

    // [block_targets]
    public static final ModConfigSpec.BooleanValue BLOCK_TARGETS_ENABLED;
    public static final ModConfigSpec.BooleanValue PREFER_SPECIAL_CONTAINERS;
    public static final ModConfigSpec.BooleanValue CONTAINERS_ENABLED;
    public static final ModConfigSpec.BooleanValue ALTARS_ENABLED;
    public static final ModConfigSpec.BooleanValue TECH_MACHINES_ENABLED;
    public static final ModConfigSpec.BooleanValue REDSTONE_ENABLED;
    public static final ModConfigSpec.BooleanValue FARMLAND_ENABLED;
    public static final ModConfigSpec.BooleanValue WORKSTATIONS_ENABLED;
    public static final ModConfigSpec.BooleanValue BEDS_ENABLED;
    public static final ModConfigSpec.BooleanValue EXTRA_BLOCKS_ENABLED;
    public static final ModConfigSpec.IntValue SEARCH_RADIUS;
    public static final ModConfigSpec.IntValue SEARCH_VERTICAL_RANGE;
    public static final ModConfigSpec.DoubleValue DETONATION_DISTANCE;
    public static final ModConfigSpec.BooleanValue PATH_BLOCKED_DETONATION;
    public static final ModConfigSpec.IntValue PATH_BLOCKED_TICKS;
    public static final ModConfigSpec.IntValue SCAN_INTERVAL_TICKS;
    public static final ModConfigSpec.ConfigValue<List<? extends String>> CONTAINER_BLOCKS;
    public static final ModConfigSpec.ConfigValue<List<? extends String>> ALTAR_BLOCKS;
    public static final ModConfigSpec.ConfigValue<List<? extends String>> TECH_MACHINE_BLOCKS;
    public static final ModConfigSpec.ConfigValue<List<? extends String>> REDSTONE_BLOCKS;
    public static final ModConfigSpec.ConfigValue<List<? extends String>> FARMLAND_BLOCKS;
    public static final ModConfigSpec.ConfigValue<List<? extends String>> WORKSTATION_BLOCKS;
    public static final ModConfigSpec.ConfigValue<List<? extends String>> BED_BLOCKS;
    public static final ModConfigSpec.ConfigValue<List<? extends String>> EXTRA_BLOCKS;

    // [entity_targets]
    public static final ModConfigSpec.BooleanValue ENTITY_TARGETS_ENABLED;
    public static final ModConfigSpec.BooleanValue VILLAGERS_ENABLED;
    public static final ModConfigSpec.BooleanValue GOLEMS_ENABLED;
    public static final ModConfigSpec.BooleanValue EXTRA_ENTITIES_ENABLED;
    public static final ModConfigSpec.IntValue ENTITY_SEARCH_RADIUS;
    public static final ModConfigSpec.ConfigValue<List<? extends String>> VILLAGER_ENTITIES;
    public static final ModConfigSpec.ConfigValue<List<? extends String>> GOLEM_ENTITIES;
    public static final ModConfigSpec.ConfigValue<List<? extends String>> EXTRA_ENTITIES;

    // [siege_escalation]
    public static final ModConfigSpec.BooleanValue SIEGE_ESCALATION_ENABLED;
    public static final ModConfigSpec.IntValue ESCALATION_RADIUS_PER_LEVEL;
    public static final ModConfigSpec.IntValue ESCALATION_MAX_LEVEL;

    // [flee]
    public static final ModConfigSpec.BooleanValue FLEE_ENABLED;
    public static final ModConfigSpec.DoubleValue FLEE_RADIUS;
    public static final ModConfigSpec.BooleanValue IGNORE_WHEN_ATTACKING_PLAYER;
    public static final ModConfigSpec.BooleanValue FLEE_FROM_CREATURE_HUNTS;

    // [ally_protection]
    public static final ModConfigSpec.DoubleValue NON_CREATURE_EXPLOSION_DAMAGE_REDUCTION;
    public static final ModConfigSpec.DoubleValue NON_CREATURE_EXPLOSION_MAX_DAMAGE;

    // [creeper_reputation]
    public static final ModConfigSpec.BooleanValue CREEPER_REPUTATION_ENABLED;
    public static final ModConfigSpec.DoubleValue CREEPER_BLAME_RADIUS;
    public static final ModConfigSpec.DoubleValue CREEPER_WITNESS_RADIUS;
    public static final ModConfigSpec.IntValue GOLEM_ATTACK_THRESHOLD;
    public static final ModConfigSpec.DoubleValue GOLEM_SEARCH_RADIUS;

    static {
        ModConfigSpec.Builder builder = new ModConfigSpec.Builder();

        builder.push("general");
        ENABLED = builder
                .comment("模组总开关。false 时所有新增行为失效，苦力怕恢复原版行为。")
                .define("enabled", true);
        CHAIN_REACTION_ENABLED = builder
                .comment("苦力怕被其它苦力怕的爆炸伤害时，若伤害超过阈值则被瞬间引爆。")
                .define("chain_reaction_enabled", true);
        CHAIN_REACTION_THRESHOLD = builder
                .comment("连锁引爆的伤害阈值（点）。伤害必须严格大于该值才会触发，默认 10.0。")
                .defineInRange("chain_reaction_threshold", 10.0D, 0.0D, 1000.0D);
        SPAWN_GRACE_TICKS = builder
                .comment("新生成的苦力怕（刷怪蛋、/summon、自然生成）在加入世界后的前 N tick 内不会启动模组的自动索敌/自爆 AI，避免刚放下就因隔墙目标或阻塞路线直接爆炸。不影响连锁引爆、玩家激怒、打火石点燃等实际爆炸条件。0 = 关闭。")
                .defineInRange("spawn_grace_ticks", 40, 0, 200);
        builder.pop();

        builder.push("block_targets");
        BLOCK_TARGETS_ENABLED = builder
                .comment("是否让苦力怕主动寻找并炸毁方块目标。")
                .define("block_targets_enabled", true);
        PREFER_SPECIAL_CONTAINERS = builder
                .comment("是否把箱子 / 容器排在其他方块与生物目标之前（即使容器更远）。")
                .define("prefer_special_containers", true);
        CONTAINERS_ENABLED = builder
                .comment("是否把所有箱子 / 容器作为优先目标：匹配 container_blocks 的方块（默认所有原版箱子、陷阱箱、木桶、潜影盒及常见模组箱子标签），以及任意带战利品表的 RandomizableContainerBlockEntity。")
                .define("containers_enabled", true);
        ALTARS_ENABLED = builder
                .comment("是否炸毁法阵 / 祭坛 / 仪式方块（见 altar_blocks）。")
                .define("altars_enabled", true);
        TECH_MACHINES_ENABLED = builder
                .comment("是否炸毁科技模组的机器（见 tech_machine_blocks）。")
                .define("tech_machines_enabled", true);
        REDSTONE_ENABLED = builder
                .comment("是否炸毁红石元件（见 redstone_blocks）。")
                .define("redstone_enabled", true);
        FARMLAND_ENABLED = builder
                .comment("是否炸毁耕地（见 farmland_blocks）。")
                .define("farmland_enabled", true);
        WORKSTATIONS_ENABLED = builder
                .comment("是否炸毁村民的工作方块（见 workstation_blocks）。")
                .define("workstations_enabled", true);
        BEDS_ENABLED = builder
                .comment("是否炸毁床（见 bed_blocks）。")
                .define("beds_enabled", true);
        EXTRA_BLOCKS_ENABLED = builder
                .comment("是否启用 extra_blocks 里的自定义方块目标。")
                .define("extra_blocks_enabled", true);
        SEARCH_RADIUS = builder
                .comment("苦力怕寻找目标方块的横向搜索半径（方块）。按已加载的区块段扫描，范围内没有加载的区块不会被强行加载。")
                .defineInRange("search_radius", 48, 1, 128);
        SEARCH_VERTICAL_RANGE = builder
                .comment("苦力怕寻找目标方块的纵向搜索范围（目标方块相对苦力怕脚下 ±N 格）。")
                .defineInRange("search_vertical_range", 24, 0, 64);
        DETONATION_DISTANCE = builder
                .comment("苦力怕走到距离目标多近时点燃自己（方块）。原版爆炸半径为 3，建议 2.0-2.5。")
                .defineInRange("detonation_distance", 2.5D, 1.0D, 4.0D);
        PATH_BLOCKED_DETONATION = builder
                .comment("前往目标的路线被阻塞（无路可走或卡住）时，苦力怕是否原地引燃引信（原版约 1.5 秒后爆炸，不再是无声瞬间爆炸）来清路。")
                .define("path_blocked_detonation", true);
        PATH_BLOCKED_TICKS = builder
                .comment("行进中连续卡住多少 tick 判定为路线阻塞并引燃引信（20 tick = 1 秒）。寻路完全无路可走时会直接引燃引信。")
                .defineInRange("path_blocked_ticks", 30, 5, 200);
        SCAN_INTERVAL_TICKS = builder
                .comment("没有目标时，两次搜索目标方块之间的间隔（tick）。")
                .defineInRange("scan_interval_ticks", 20, 5, 200);
        CONTAINER_BLOCKS = builder
                .comment("哪些方块算作箱子 / 容器目标。支持方块 ID、#标签 和 * 通配符；默认包含原版与常见的所有箱子/木桶/潜影盒。")
                .defineList("container_blocks", DEFAULT_CONTAINER_BLOCKS, Config::newBlockEntry, Config::isValidListEntry);
        ALTAR_BLOCKS = builder
                .comment("法阵 / 祭坛 / 仪式方块列表。支持方块 ID、#标签 和 * 通配符；不存在的 ID 会被忽略。")
                .defineList("altar_blocks", DEFAULT_ALTAR_BLOCKS, Config::newBlockEntry, Config::isValidListEntry);
        TECH_MACHINE_BLOCKS = builder
                .comment("科技模组机器列表。支持方块 ID、#标签 和 * 通配符；默认包含常见科技模组，可按整合包增删。")
                .defineList("tech_machine_blocks", DEFAULT_TECH_MACHINE_BLOCKS, Config::newBlockEntry, Config::isValidListEntry);
        REDSTONE_BLOCKS = builder
                .comment("红石元件列表。支持方块 ID、#标签 和 * 通配符。")
                .defineList("redstone_blocks", DEFAULT_REDSTONE_BLOCKS, Config::newBlockEntry, Config::isValidListEntry);
        FARMLAND_BLOCKS = builder
                .comment("耕地列表。支持方块 ID、#标签 和 * 通配符；默认包含原版耕地及名字以 farmland 结尾的模组耕地。")
                .defineList("farmland_blocks", DEFAULT_FARMLAND_BLOCKS, Config::newBlockEntry, Config::isValidListEntry);
        WORKSTATION_BLOCKS = builder
                .comment("村民工作方块列表。支持方块 ID、#标签 和 * 通配符；默认包含全部原版村民工作站点。")
                .defineList("workstation_blocks", DEFAULT_WORKSTATION_BLOCKS, Config::newBlockEntry, Config::isValidListEntry);
        BED_BLOCKS = builder
                .comment("床列表。支持方块 ID、#标签 和 * 通配符；默认 #minecraft:beds（所有颜色的床与加入该标签的模组床）。")
                .defineList("bed_blocks", DEFAULT_BED_BLOCKS, Config::newBlockEntry, Config::isValidListEntry);
        EXTRA_BLOCKS = builder
                .comment("额外的自定义方块目标。支持方块 ID、#标签 和 * 通配符。")
                .defineList("extra_blocks", List.of(), Config::newBlockEntry, Config::isValidListEntry);
        builder.pop();

        builder.push("entity_targets");
        ENTITY_TARGETS_ENABLED = builder
                .comment("是否让苦力怕主动追猎并炸毁下面列表中的实体（原版对玩家的敌意保持不变）。")
                .define("entity_targets_enabled", true);
        VILLAGERS_ENABLED = builder
                .comment("是否启用村民类目标（见 villager_entities）。")
                .define("villagers_enabled", true);
        GOLEMS_ENABLED = builder
                .comment("是否启用魔像类目标（见 golem_entities）。")
                .define("golems_enabled", true);
        EXTRA_ENTITIES_ENABLED = builder
                .comment("是否启用 extra_entities 里的自定义实体目标。")
                .define("extra_entities_enabled", true);
        VILLAGER_ENTITIES = builder
                .comment("村民类目标实体列表。支持实体 ID、#标签 和 * 通配符。")
                .defineList("villager_entities", DEFAULT_VILLAGER_ENTITIES, Config::newEntityEntry, Config::isValidListEntry);
        GOLEM_ENTITIES = builder
                .comment("魔像类目标实体列表。1.21.1 原版没有铜傀儡，*:copper_golem 可匹配添加了铜傀儡的模组。")
                .defineList("golem_entities", DEFAULT_GOLEM_ENTITIES, Config::newEntityEntry, Config::isValidListEntry);
        EXTRA_ENTITIES = builder
                .comment("额外的自定义实体目标。支持实体 ID、#标签 和 * 通配符。")
                .defineList("extra_entities", List.of(), Config::newEntityEntry, Config::isValidListEntry);
        ENTITY_SEARCH_RADIUS = builder
                .comment("苦力怕追猎实体的搜索距离（格）。苦力怕的跟随距离会自动提升为 search_radius 与 entity_search_radius 中的较大值，所以原版对玩家的索敌距离和寻路范围也会一起变远。")
                .defineInRange("entity_search_radius", 48, 8, 128);
        builder.pop();

        builder.push("siege_escalation");
        SIEGE_ESCALATION_ENABLED = builder
                .comment("每个目标独立的围猎升级：第一只攻击该目标的苦力怕使用原威力；如果爆炸没能摧毁方块目标/杀死生物目标，该目标的围攻等级 +1，下一只来炸它的苦力怕爆炸半径按等级提升（有上限）。目标被摧毁/击杀后等级清零，之后恢复原威力。适用于所有可配置目标（容器、法阵、机器、红石、耕地、工作方块、额外方块、生物）。")
                .define("enabled", true);
        ESCALATION_RADIUS_PER_LEVEL = builder
                .comment("每提升一级增加的爆炸半径（格）。原版苦力怕爆炸半径是 3，高压苦力怕的原版翻倍仍然生效。")
                .defineInRange("radius_per_level", 1, 1, 10);
        ESCALATION_MAX_LEVEL = builder
                .comment("围攻等级上限（0 = 不提升威力）。默认 5 级，即最高 +5 格基础爆炸半径。")
                .defineInRange("max_level", 5, 0, 20);
        builder.pop();

        builder.push("flee");
        FLEE_ENABLED = builder
                .comment("当有苦力怕正在自爆（引信已点燃）时，其它苦力怕是否远离它。")
                .define("flee_enabled", true);
        FLEE_RADIUS = builder
                .comment("发现正在自爆的苦力怕并开始远离的半径（方块）。逃离后会跑到约 1.5 倍半径外。")
                .defineInRange("flee_radius", 8.0D, 2.0D, 32.0D);
        IGNORE_WHEN_ATTACKING_PLAYER = builder
                .comment("正在攻击玩家的苦力怕不会逃离；正在自爆的苦力怕若正在攻击玩家，其它苦力怕也不会远离它。")
                .define("ignore_when_attacking_player", true);
        FLEE_FROM_CREATURE_HUNTS = builder
                .comment("false（默认）：追杀生物时苦力怕不逃逸——正在自爆的苦力怕若是在追猎生物，同伴不会远离它；正在追猎生物的苦力怕也不会因为同伴自爆而逃跑，会继续逼近并殉爆（连锁引爆）堆叠威力。true：生物追猎也按普通自爆处理，同伴远离。")
                .define("flee_from_creature_hunts", false);
        builder.pop();

        builder.push("ally_protection");
        NON_CREATURE_EXPLOSION_DAMAGE_REDUCTION = builder
                .comment("非生物目标（箱子/容器、法阵、机器、红石、耕地、工作方块等方块目标）的苦力怕爆炸，对附近其它苦力怕的爆炸伤害减免比例（0.0-1.0）。默认 0.9 = 减免 90%，避免围猎升级后威力变大时同伴逃不出去被误伤/连锁。")
                .defineInRange("non_creature_explosion_damage_reduction", 0.9D, 0.0D, 1.0D);
        NON_CREATURE_EXPLOSION_MAX_DAMAGE = builder
                .comment("上述减免后，其它苦力怕单次受到的非生物目标爆炸伤害上限（点）。默认 4.0，低于 10 点连锁阈值和 20 点生命值，即使高等级/高压爆炸也不会误杀或引发殉爆；设为 0 表示伤害上限为 0。")
                .defineInRange("non_creature_explosion_max_damage", 4.0D, 0.0D, 100.0D);
        builder.pop();

        builder.push("creeper_reputation");
        CREEPER_REPUTATION_ENABLED = builder
                .comment("把玩家的村民声望机制引入苦力怕：苦力怕爆炸伤害/杀死村民时，把负声望（原版 GossipType：击杀 MAJOR_NEGATIVE 25，伤害 MINOR_NEGATIVE 25）记到附近“剩余的苦力怕”UUID 上，记在村民的声望表里；铁傀儡会像对待低声望玩家一样攻击低声望的苦力怕。")
                .define("enabled", true);
        CREEPER_BLAME_RADIUS = builder
                .comment("爆炸中心/受伤村民周围多少格内的“剩余苦力怕”会被记负声望（默认 24 格）。")
                .defineInRange("blame_remaining_radius", 24.0D, 1.0D, 128.0D);
        CREEPER_WITNESS_RADIUS = builder
                .comment("苦力怕炸死村民时，周围多少格内的其它村民会作为目击者记下对剩余苦力怕的负声望（默认 16 格）。非致命伤害只由受伤村民自己记 MINOR_NEGATIVE。")
                .defineInRange("witness_radius", 16.0D, 1.0D, 64.0D);
        GOLEM_ATTACK_THRESHOLD = builder
                .comment("铁傀儡攻击苦力怕的村民声望阈值：附近任一村民对某只苦力怕的声望 ≤ 该值时，铁傀儡将其视为敌人（原版玩家阈值是 -100；默认 -100）。")
                .defineInRange("golem_attack_threshold", -100, -1000, 0);
        GOLEM_SEARCH_RADIUS = builder
                .comment("铁傀儡检查附近村民与低声望苦力怕的横向范围（格，默认 10，纵向固定 ±8，与原版保卫村庄逻辑一致）。")
                .defineInRange("golem_search_radius", 10.0D, 4.0D, 32.0D);
        builder.pop();

        SPEC = builder.build();
    }

    private Config() {
    }

    private static boolean isValidListEntry(Object value) {
        return value instanceof String string && !string.isBlank();
    }

    private static String newBlockEntry() {
        return "minecraft:chest";
    }

    private static String newEntityEntry() {
        return "minecraft:villager";
    }
}
