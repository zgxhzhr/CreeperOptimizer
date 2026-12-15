# Creeper Tactical Overhaul

**A tactical creeper overhaul for Minecraft 1.21.1 (NeoForge).**

Creepers are no longer simple “walk up and hiss” ambushers. They chain-detonate each other, hunt targets from far away, demolish the things players actually care about, break through walls to reach hidden villagers and golems, and grow stronger every time a target survives one of their attacks. Entire villages, bases, farms, and storage rooms become battlefields.

Everything is server-side and fully configurable through `config/creeperoptimizer-common.toml`.

---

## Requirements

- **Minecraft:** 1.21.1
- **Loader:** NeoForge 21.1.80 or newer
- **Java:** 21
- **Side:** Server-side gameplay logic. Install it on the server; clients do not need it to join (install it on both sides if you want it in single-player or LAN worlds).

## Feature Highlights

- **Chain reactions** — one creeper explosion can set off a chain of instant detonations.
- **Long-range targeting** — creepers scan 48 blocks horizontally and 24 blocks vertically for block targets, and 48 blocks for creatures.
- **All containers/chests are priority targets** — normal chests, trapped chests, barrels, shulker boxes, and modded containers are all on the menu.
- **More block targets** — altars/rituals, tech-mod machines, redstone components, farmland, villager workstations, beds, and custom entries.
- **Blocked-route demolition** — trapped or unreachable targets make creepers prime their fuse and blast through the obstacle instead of silently vanishing.
- **Per-target siege escalation** — every target tracks its own siege level; surviving an attack makes the next creeper stronger, destroying/killing it resets the level.
- **Wall-piercing creature hunts** — villagers and golems can be targeted through walls and hunted down with a committed fuse.
- **Squad behaviour** — creepers flee from block-siege blasts, stay and chain-detonate on creature hunts, and get blast protection during escalated block sieges.
- **Villager reputation for creepers** — creepers that hurt or kill villagers put negative villager gossip on the remaining creepers, and iron golems attack creepers with bad reputation.
- **Spawn grace** — newly spawned creepers wait 2 seconds before starting their automatic targeting AI, so spawn eggs do not turn into instant explosions.

---

## 1. Chain Reactions

When a creeper takes explosion damage from **another creeper's explosion** and the damage is strictly greater than `chain_reaction_threshold` (default `10.0`), it is marked for instant detonation.

- The original damage is cancelled and the vanilla creeper explosion runs at the end of the current level tick, so even a low-health creeper gets a full explosion.
- Powered-creepers’ doubled radius, potion effects, stats, and vanilla explosion logic are preserved.
- Creepers queued in the same tick are not knocked away before they detonate.
- Only actual creeper explosion damage (`#minecraft:is_explosion` with a creeper as direct or indirect source) triggers this. Player attacks, TNT, beds, and other explosions do not.

## 2. Long-Range Targeting and Awareness

- **Block targets:** default horizontal radius **48 blocks**, vertical range **±24 blocks**.
- **Creature targets:** default **48 blocks**.
- **Follow range:** creepers have their `FOLLOW_RANGE` raised to `max(search_radius, entity_search_radius)` so pathfinding can actually reach these targets. This also extends the **vanilla player-targeting range** of creepers; lower the radii if you do not want that.
- Searches only inspect already-loaded chunks and use block-section palette pre-checks, so they do not force-load chunks.
- **Spawn grace:** for `spawn_grace_ticks` (default `40` ticks = 2 seconds) after spawning, a creeper does not start the mod’s auto-targeting/self-destruct AI. Chain reactions, player aggro, and flint-and-steel ignition still work normally.

## 3. Block Sabotage

Creepers periodically search for target blocks, walk to them, and light their vanilla fuse.

- **Chests have the highest priority.** With `prefer_special_containers = true` (default), any chest/container is chosen before other block targets even if it is farther away. Block targeting also has a higher AI priority than creature hunting or close-range swelling, so a nearby chest is not abandoned in favour of a villager.
- **All chests and containers:** `containers_enabled = true` by default. The default `container_blocks` list covers chests, trapped chests, barrels, `#c:chests`, `#c:barrels`, and `#minecraft:shulker_boxes`. Any `RandomizableContainerBlockEntity` with a loot table is also treated as a priority container, even for modded container types not in the list.
- **Other default block categories:** altars/rituals, tech-mod machines, redstone components, farmland, villager workstations, and beds. Each category can be toggled separately and every category has an editable block list.
- **Custom targets:** add your own block IDs, block tags, or glob patterns to `extra_blocks`.
- If a target is destroyed by another creeper or a player, the creeper automatically searches again.

### Path Blocked? Blast Through

A creeper accepts partial paths and walks up to an obstacle. It considers the route blocked when:

- no path exists at all;
- the partial path ends without reaching detonation range; or
- it has barely moved for `path_blocked_ticks` (default `30` ticks).

With `path_blocked_detonation = true` (default), the creeper **primes its fuse in place** (about 1.5 seconds of hissing and swelling), blasts the obstacle away, and lets the creepers behind it continue to the real target. Set it to `false` to make the creeper give up and retry later instead.

### Siege Escalation — Every Target

Each target has its own siege level:

1. The first creeper attacking a target uses the normal explosion radius (powered doubling still applies).
2. After the explosion, if the target **survived** — the block is still there and still a valid target, or the creature is still alive — its siege level increases by 1.
3. The next creeper attacking that target gets `radius_per_level` (default `1`) extra explosion radius per siege level, up to `max_level` (default `5`). The default maximum is therefore base 8 instead of 3.
4. When the target block is destroyed or the creature is killed, its siege level resets to 0. A newly placed block at the same position starts over at level 0.

Applies to **every target category**: containers, altars, tech machines, redstone, farmland, workstations, beds, custom blocks, and hunted creatures. Block targets are tracked per position; creatures are tracked per UUID. Siege levels are runtime state and reset when the server stops or the world is reloaded.

## 4. Squad Behaviour

When a creeper starts priming, nearby creepers normally run away (default radius 8 blocks, at 1.25× speed).

Exceptions:

- **Attacking a player:** if the priming creeper is attacking a player (or damaged a player recently), other creepers do not flee from it; creepers attacking a player also ignore a squadmate’s fuse. Vanilla player-targeting behaviour is unchanged.
- **Creature hunts:** when a creeper primes during a creature hunt, other creepers do not flee and creature-hunting creepers do not abandon their hunt. Nearby creepers stay close and **sympathetic-detonate** (chain-react) for extra combined damage. Controlled by `flee_from_creature_hunts = false` (default).
- **Block sieges:** creepers still flee from block-target explosions, but escalated blasts can become huge. In `[ally_protection]`, nearby creepers take **90% less explosion damage** (`non_creature_explosion_damage_reduction = 0.9`), with a cap of **4 damage per hit** (`non_creature_explosion_max_damage = 4.0`). This keeps them below the 10-damage chain threshold and below a creeper’s 20 health, so huge block-siege explosions do not accidentally kill or chain-detonate squadmates that fail to escape.

## 5. Wall-Piercing Creature Hunts

Default creature targets are villagers, iron golems, and `*:copper_golem` (for mods that add copper golems to 1.21.1).

- **Through-wall targeting:** creepers ignore line of sight when selecting configured creature targets and can lock onto villagers/golems behind walls within `entity_search_radius`.
- **Hunting and blocked-route detonation:** when at least 3 blocks away, a hunting creeper paths toward the creature. If the path is blocked, it primes its fuse against the obstacle and blasts through, just like block sabotage.
- **Close-range ignition:** once within 3 blocks, non-player targets are set alight with an **un-extinguishable ignite** (like flint and steel) and the creeper closes to about 1.2 blocks before stopping, ensuring the explosion actually kills the villager or hurts the golem. Player targets keep vanilla swell/fuse behaviour.
- **Creature siege escalation:** each creature has its own siege level (by UUID); surviving a blast raises the level, dying resets it.

## 6. Creeper Reputation and Iron Golems

Creepers now use vanilla’s villager gossip/reputation system in reverse: the negative reputation is recorded on the **remaining creepers**.

- **Nonlethal creeper explosion damage to a villager:** the hurt villager adds `MINOR_NEGATIVE 25` (weighted -25) gossip for remaining creepers within `blame_remaining_radius` (default 24 blocks).
- **Creeper explosion kills a villager:** nearby witness villagers (default `witness_radius` 16 blocks) add `MAJOR_NEGATIVE 25` (weighted -125) gossip for remaining creepers within the blame radius.
- Gossip is stored in vanilla villager `GossipContainer` entries keyed by the creeper UUID. The exploding creeper itself is excluded, and creepers spawned **after** the incident are not retroactively blamed. Gossip decays and spreads under vanilla rules.
- **Iron golems attack bad-reputation creepers:** vanilla iron golems explicitly refuse to target creepers and their village-defense goal only checks players. This mod adds a village-defense goal that checks nearby villagers and creeper-type entities within `golem_search_radius` (default 10 blocks horizontal, ±8 vertical). If any nearby villager has reputation ≤ `golem_attack_threshold` (default `-100`, the same threshold vanilla uses for players) for a creeper, the golem targets and attacks the nearest blamed creeper. Unblamed creepers are not attacked simply for being creepers.

## Configuration

Generated on first launch at:

```text
config/creeperoptimizer-common.toml
```

For modpacks, ship a preset in `defaultconfigs/creeperoptimizer-common.toml`.

Block and entity lists accept:

- exact IDs: `minecraft:chest`, `create:mechanical_press`
- tags: `#c:chests`, `#minecraft:beds`
- glob patterns: `mekanism:*_factory`, `*:copper_golem`, `*:*altar*`

Unknown IDs/tags are safely ignored.

### Key Options and Defaults

| Section | Key | Default | Purpose |
|---|---|---|---|
| `[general]` | `enabled` | `true` | Master switch |
| | `chain_reaction_enabled` | `true` | Enable chain detonations |
| | `chain_reaction_threshold` | `10.0` | Damage threshold for chain detonation |
| | `spawn_grace_ticks` | `40` | Spawn AI grace period (ticks) |
| `[block_targets]` | `block_targets_enabled` | `true` | Enable block sabotage |
| | `prefer_special_containers` | `true` | Containers outrank other block targets |
| | `containers_enabled` | `true` | Target all chests/containers |
| | `altars_enabled` / `tech_machines_enabled` / `redstone_enabled` / `farmland_enabled` / `workstations_enabled` / `beds_enabled` | `true` | Toggle each block category |
| | `extra_blocks_enabled` | `true` | Enable custom `extra_blocks` |
| | `search_radius` / `search_vertical_range` | `48` / `24` | Block search range |
| | `detonation_distance` | `2.5` | Distance at which the fuse is lit |
| | `path_blocked_detonation` / `path_blocked_ticks` | `true` / `30` | Blocked-route detonation behaviour |
| | `scan_interval_ticks` | `20` | Idle search interval |
| `[entity_targets]` | `entity_targets_enabled` | `true` | Enable creature hunting |
| | `villagers_enabled` / `golems_enabled` / `extra_entities_enabled` | `true` | Toggle creature categories |
| | `entity_search_radius` | `48` | Creature search / through-wall range |
| `[siege_escalation]` | `enabled` | `true` | Enable per-target escalation |
| | `radius_per_level` | `1` | Extra explosion radius per siege level |
| | `max_level` | `5` | Maximum siege level |
| `[flee]` | `flee_enabled` | `true` | Squadmates flee from block-siege blast |
| | `flee_radius` | `8.0` | Flee detection radius |
| | `ignore_when_attacking_player` | `true` | Player-aggro flee exception |
| | `flee_from_creature_hunts` | `false` | Whether to flee from creature-hunt fuses |
| `[ally_protection]` | `non_creature_explosion_damage_reduction` | `0.9` | Blast damage reduction for allies during block sieges |
| | `non_creature_explosion_max_damage` | `4.0` | Cap on ally blast damage per hit |
| `[creeper_reputation]` | `enabled` | `true` | Enable reputation and golem defense |
| | `blame_remaining_radius` | `24.0` | Radius for blaming remaining creepers |
| | `witness_radius` | `16.0` | Witness radius for villager kills |
| | `golem_attack_threshold` | `-100` | Reputation threshold for iron golems |
| | `golem_search_radius` | `10.0` | Golem creeper/villager check radius |

Editable list options: `container_blocks`, `altar_blocks`, `tech_machine_blocks`, `redstone_blocks`, `farmland_blocks`, `workstation_blocks`, `bed_blocks`, `extra_blocks`, `villager_entities`, `golem_entities`, and `extra_entities`.

Default target coverage includes all vanilla chests/barrels/shulker boxes, all vanilla villager workstations (composter, barrel, smoker, blast furnace, cartography table, fletching table, grindstone, lectern, loom, smithing table, stonecutter, brewing stand, `#minecraft:cauldrons`), all vanilla beds (`#minecraft:beds`), farmland, common redstone components, common altar/ritual blocks, and common tech-mod machines. Add pack-specific IDs or globs for anything else.

## Installation

1. Install **NeoForge 21.1.80+** for Minecraft **1.21.1**.
2. Put `creeperoptimizer-1.0.0.jar` into the server’s `mods/` folder. (Client installation is optional.)
3. Start the server once to generate `config/creeperoptimizer-common.toml`.
4. Edit the config as desired, then reload the world or restart the server. Follow-range changes apply to newly loaded creepers, so reload chunks/re-enter the world after changing search radii.

## Compatibility and Notes

- **Server-side:** no client mod is required. Configuration lives on the server.
- **Replaces `SwellGoal`:** the mod removes vanilla `SwellGoal` on creepers and installs a compatible variant. Player behaviour stays vanilla; non-player targets get the committed fuse and approach behaviour described above. If another mod also replaces/removes `SwellGoal`, the result depends on load order.
- **Extended follow range:** by default creepers detect players from farther away because their follow range is raised to 128 at construction and to the configured search radius on join. This is required for long-range pathfinding and also affects vanilla player targeting.
- **Respects protections:** the mod does not bypass land-claim, block-protection, or anti-grief plugins. Creepers may still attempt to reach and prime beside protected blocks.
- **Performance:** searches only touch loaded chunks with palette pre-checks, but very large search radii or many idle creepers can still cost CPU. Increase `scan_interval_ticks` or disable unused categories if needed.
- **Runtime siege state:** siege levels are not saved; they reset on server restart/world reload. Block targets are keyed by position, creatures by UUID.
- **Chain trigger:** based on the actual incoming explosion damage event. If another mod cancels the explosion damage entirely, the chain reaction will not trigger.
- **Spawn eggs:** a newly spawned creeper has a 2-second grace period before its automatic targeting/self-destruct AI starts. If a valid hidden target is still unreachable after the grace period, it will prime and blast through obstacles as designed; set `path_blocked_detonation = false` to disable that behaviour.

## Links

- **Source code / issues:** https://github.com/zgxhzhr/CreeperOptimizer
- **License:** MPL-2.0 (Mozilla Public License 2.0)

---
---

# 苦力怕战术优化升级（Creeper Tactical Overhaul）

**面向 Minecraft 1.21.1（NeoForge）的苦力怕战术增强模组。**

苦力怕不再只是慢吞吞地走到你面前“嘶——”一声。它们会连锁引爆、远距离索敌、拆掉玩家真正在乎的东西、隔墙锁定躲在后面的村民和傀儡，而且每次攻击没能毁掉目标，下一只苦力怕就会变得更强。村庄、基地、农场、箱子仓库都会变成战场。

全部逻辑运行在服务端，所有内容都可以在 `config/creeperoptimizer-common.toml` 中配置。

---

## 环境要求

- **Minecraft：** 1.21.1
- **加载器：** NeoForge 21.1.80 或更高版本
- **Java：** 21
- **安装侧：** 游戏逻辑位于服务端，服务器安装即可，客户端不装也能进服（单人/LAN 请两端都装）。

## 功能亮点

- **连锁引爆** — 一次苦力怕爆炸可以引爆一片苦力怕。
- **远距离索敌** — 方块目标默认横向 48 格、纵向 ±24 格；生物目标默认 48 格。
- **所有箱子/容器都是最高优先级** — 普通箱子、陷阱箱、木桶、潜影盒和模组容器一视同仁。
- **更多方块目标** — 法阵/祭坛、科技模组机器、红石元件、耕地、村民工作方块、床，以及自定义目标。
- **阻塞路线破拆** — 目标不可达或被挡住时，苦力怕会原地点燃引信炸开障碍，而不是无声消失。
- **每个目标独立围猎升级** — 目标在爆炸后仍存活，下一只苦力怕的爆炸威力就提升一级；目标被毁/死亡后清零。
- **隔墙追猎生物** — 村民和魔像可以被隔墙锁定，并以不可熄灭的引信贴近引爆。
- **队伍行为** — 方块围猎时同伴远离爆炸；生物追猎时不逃逸并殉爆叠伤；方块围猎的高威力爆炸会高幅减伤保护同伴。
- **苦力怕的村民声望** — 苦力怕伤害/杀死村民会把负声望记到附近的剩余苦力怕身上，铁傀儡会据此攻击低声望苦力怕。
- **生成宽限期** — 新生成的苦力怕有 2 秒宽限，不会刚用刷怪蛋放下就启动自动索敌自爆。

---

## 1. 连锁引爆

当一只苦力怕受到**另一只苦力怕的爆炸**伤害，且伤害**严格大于** `chain_reaction_threshold`（默认 `10.0`）时，会被标记为瞬间引爆。

- 触发时取消原本伤害，在当前等级 tick 结束时执行原版苦力怕爆炸，残血苦力怕也一定会爆炸。
- 保留高压苦力怕的双倍爆炸半径、药水效果、统计数据等原版逻辑。
- 同一 tick 内排队引爆的苦力怕不会被爆炸击退。
- 只对真正的爆炸伤害（`#minecraft:is_explosion`）且直接/间接来源为苦力怕生效；玩家攻击、TNT、床等爆炸不会触发。

## 2. 远距离索敌与感知

- **方块目标：** 默认横向 **48 格**，纵向 **±24 格**。
- **生物目标：** 默认 **48 格**。
- **跟随距离：** 苦力怕的 `FOLLOW_RANGE` 会被设为 `max(search_radius, entity_search_radius)`，确保寻路能够到达这些目标；这同时也会扩大**原版对玩家的索敌距离**。不想这样的话把两个半径调小即可。
- 搜索只检查已加载区块，并用区块段调色板做预检查，不会强行加载区块。
- **生成宽限期：** 新生成后的 `spawn_grace_ticks`（默认 `40` tick = 2 秒）内，苦力怕不会启动模组的自动索敌/自爆 AI；连锁、玩家激怒、打火石点燃仍正常生效。

## 3. 主动爆破方块

苦力怕会周期性搜索目标方块，寻路靠近后点燃原版引信。

- **箱子优先级最高。** `prefer_special_containers = true`（默认）时，任何箱子/容器都会排在其它方块目标之前，即使它更远。方块目标的 AI 优先级也高于生物追猎与近身膨胀，所以附近有箱子时不会为了村民放弃箱子。
- **所有箱子/容器：** 默认 `containers_enabled = true`。默认 `container_blocks` 包含箱子、陷阱箱、木桶、`#c:chests`、`#c:barrels`、`#minecraft:shulker_boxes`；任何带战利品表的 `RandomizableContainerBlockEntity` 也会被识别为优先容器，即使它不在列表里。
- **其它默认方块类别：** 法阵/祭坛、科技模组机器、红石元件、耕地、村民工作方块、床；每类都能单独开关，并配有可编辑方块列表。
- **自定义目标：** 可以把方块 ID、方块标签或通配符写进 `extra_blocks`。
- 目标被其它苦力怕或玩家破坏后，会自动重新搜索。

### 路线被阻塞？炸开它

苦力怕接受部分路径，会先走到障碍物前。以下情况判定为阻塞：

- 完全无路可走；
- 部分路径走完仍未进入引爆距离；
- 连续 `path_blocked_ticks`（默认 `30` tick）几乎没有移动。

`path_blocked_detonation = true`（默认）时，苦力怕会**原地点燃引信**（约 1.5 秒嘶嘶膨胀），炸开障碍，让后面的苦力怕继续前往真正的目标。设为 `false` 则放弃当前目标，稍后重试。

### 围猎爆炸升级——每个目标独立

每个目标各自记录围猎等级：

1. 第 1 只攻击该目标的苦力怕使用原版爆炸半径（高压翻倍仍生效）。
2. 爆炸结束后，如果目标**仍存活**（方块还在原位且仍是合法目标，或生物还活着），该目标的围猎等级 +1。
3. 下一只攻击该目标的苦力怕，爆炸半径增加 `radius_per_level`（默认 `1`）格 × 当前等级，最高 `max_level`（默认 `5`）级。默认最高基础半径从 3 变为 8。
4. 目标方块被摧毁或生物被击杀后，围猎等级清零；同一位置重新放置的新方块从 0 级开始。

适用于**所有目标类别**：容器、法阵、科技机器、红石、耕地、工作方块、床、自定义方块以及被追猎的生物。方块按坐标记录，生物按 UUID 记录；围猎等级是运行时状态，服务器停止或重载世界后清零。

## 4. 队伍行为

当一只苦力怕开始自爆时，附近的苦力怕通常会远离它（默认半径 8 格，以 1.25 倍移速逃跑）。

例外：

- **攻击玩家：** 正在自爆的苦力怕如果正在攻击玩家（或最近伤害过玩家），其它苦力怕不会远离它；正在攻击玩家的苦力怕也不会因为同伴自爆而逃跑。原版对玩家的自爆行为保持不变。
- **追猎生物：** 追猎生物时，正在自爆的苦力怕不会让同伴远离，正在追猎生物的苦力怕也不会放弃追猎。它们会留在附近并**殉爆**（连锁引爆），叠加伤害。由 `flee_from_creature_hunts = false`（默认）控制。
- **方块围猎：** 苦力怕仍会逃离方块目标的爆炸，但升级后的爆炸范围很大。`[ally_protection]` 会让附近其它苦力怕受到的爆炸伤害**减免 90%**（`non_creature_explosion_damage_reduction = 0.9`），且单次伤害封顶 **4 点**（`non_creature_explosion_max_damage = 4.0`）。这样伤害低于 10 点连锁阈值和苦力怕 20 点生命值，即使高等级爆炸范围很大也不会误杀或误连锁来不及逃跑的同伴。

## 5. 隔墙追猎生物

默认生物目标是村民、铁傀儡，以及 `*:copper_golem`（兼容给 1.21.1 添加铜傀儡的模组）。

- **隔墙锁定：** 苦力怕选择配置生物目标时忽略视线，在 `entity_search_radius` 内可以锁定墙后的村民/傀儡。
- **追猎与阻塞引爆：** 距离 ≥ 3 格时贴墙追踪；路线被阻塞时同样原地点燃引信炸开障碍。
- **近身引爆：** 进入 3 格后，非玩家目标会被**不可熄灭地点燃**（类似打火石），苦力怕继续贴近到约 1.2 格再停下，确保爆炸能真正击杀村民或重创魔像。玩家目标保持原版膨胀/引信行为。
- **生物围猎升级：** 每只生物按 UUID 独立记录围猎等级，爆炸后存活则 +1，死亡后清零。

## 6. 苦力怕的村民声望与铁傀儡

模组把原版村民的声望/流言系统反过来用在苦力怕身上：负声望记在**剩余的苦力怕** UUID 上。

- **苦力怕爆炸伤害村民（未死）：** 受伤村民会给 `blame_remaining_radius`（默认 24 格）内剩余的苦力怕记 `MINOR_NEGATIVE 25`（加权 -25）。
- **苦力怕爆炸炸死村民：** 附近目击村民（默认 `witness_radius` 16 格）会给范围内的剩余苦力怕记 `MAJOR_NEGATIVE 25`（加权 -125）。
- 声望存在原版村民的 `GossipContainer` 里，主键是苦力怕 UUID。正在爆炸的苦力怕本人不会被记；**事件之后新生成的苦力怕不会被追溯**；声望按原版规则衰减和传播。
- **铁傀儡攻击低声望苦力怕：** 原版铁傀儡明确拒绝以苦力怕为目标，村庄防御目标也只检查玩家。模组新增了一个村庄防御目标：在 `golem_search_radius`（默认横向 10 格、纵向 ±8 格）内检查村民和苦力怕类实体；若任一附近村民对某只苦力怕的声望 ≤ `golem_attack_threshold`（默认 `-100`，与原版玩家阈值相同），铁傀儡就会锁定并攻击最近的被记声望苦力怕。没有被记声望的苦力怕不会仅因为是苦力怕而被攻击。

## 配置

首次启动后在以下位置生成：

```text
config/creeperoptimizer-common.toml
```

整合包可以把预设配置放到 `defaultconfigs/creeperoptimizer-common.toml`。

方块/实体列表支持三种写法：

- 精确 ID：`minecraft:chest`、`create:mechanical_press`
- 标签：`#c:chests`、`#minecraft:beds`
- 通配符：`mekanism:*_factory`、`*:copper_golem`、`*:*altar*`

不存在的 ID/标签会被安全忽略。

### 主要配置项与默认值

| 配置段 | 键 | 默认值 | 作用 |
|---|---|---|---|
| `[general]` | `enabled` | `true` | 总开关 |
| | `chain_reaction_enabled` | `true` | 启用连锁引爆 |
| | `chain_reaction_threshold` | `10.0` | 连锁引爆伤害阈值 |
| | `spawn_grace_ticks` | `40` | 生成 AI 宽限 tick |
| `[block_targets]` | `block_targets_enabled` | `true` | 启用方块爆破 |
| | `prefer_special_containers` | `true` | 容器优先于其它方块目标 |
| | `containers_enabled` | `true` | 索敌所有箱子/容器 |
| | `altars_enabled` / `tech_machines_enabled` / `redstone_enabled` / `farmland_enabled` / `workstations_enabled` / `beds_enabled` | `true` | 各类方块目标开关 |
| | `extra_blocks_enabled` | `true` | 启用自定义 `extra_blocks` |
| | `search_radius` / `search_vertical_range` | `48` / `24` | 方块搜索范围 |
| | `detonation_distance` | `2.5` | 点燃引信的距离 |
| | `path_blocked_detonation` / `path_blocked_ticks` | `true` / `30` | 阻塞路线引爆行为 |
| | `scan_interval_ticks` | `20` | 空闲搜索间隔 |
| `[entity_targets]` | `entity_targets_enabled` | `true` | 启用生物追猎 |
| | `villagers_enabled` / `golems_enabled` / `extra_entities_enabled` | `true` | 各类生物目标开关 |
| | `entity_search_radius` | `48` | 生物搜索/隔墙锁定范围 |
| `[siege_escalation]` | `enabled` | `true` | 启用每目标围猎升级 |
| | `radius_per_level` | `1` | 每级增加爆炸半径 |
| | `max_level` | `5` | 最高围猎等级 |
| `[flee]` | `flee_enabled` | `true` | 方块围猎时同伴是否远离 |
| | `flee_radius` | `8.0` | 发现自爆同伴的半径 |
| | `ignore_when_attacking_player` | `true` | 攻击玩家时豁免逃跑 |
| | `flee_from_creature_hunts` | `false` | 生物追猎自爆时是否逃离 |
| `[ally_protection]` | `non_creature_explosion_damage_reduction` | `0.9` | 方块围猎爆炸对同伴的减伤比例 |
| | `non_creature_explosion_max_damage` | `4.0` | 同伴单次爆炸伤害上限 |
| `[creeper_reputation]` | `enabled` | `true` | 启用村民声望与铁傀儡防御 |
| | `blame_remaining_radius` | `24.0` | 记负声望的剩余苦力怕范围 |
| | `witness_radius` | `16.0` | 目击村民范围 |
| | `golem_attack_threshold` | `-100` | 铁傀儡攻击的声望阈值 |
| | `golem_search_radius` | `10.0` | 铁傀儡检查村民与苦力怕的范围 |

可编辑列表：`container_blocks`、`altar_blocks`、`tech_machine_blocks`、`redstone_blocks`、`farmland_blocks`、`workstation_blocks`、`bed_blocks`、`extra_blocks`、`villager_entities`、`golem_entities`、`extra_entities`。

默认覆盖：所有原版箱子/木桶/潜影盒、全部原版村民工作站点（堆肥桶、木桶、烟熏炉、高炉、制图台、制箭台、砂轮、讲台、织布机、锻造台、切石机、酿造台、`#minecraft:cauldrons`）、所有床（`#minecraft:beds`）、耕地、常见红石元件、常见法阵/祭坛方块以及常见科技模组机器。整合包专属方块可以自行添加 ID 或通配符。

## 安装方法

1. 为 Minecraft **1.21.1** 安装 **NeoForge 21.1.80+**。
2. 把 `creeperoptimizer-1.0.0.jar` 放进服务端 `mods/` 文件夹（客户端安装可选）。
3. 启动一次服务器生成 `config/creeperoptimizer-common.toml`。
4. 按需修改配置后重载世界或重启服务器。修改搜索半径后需要重新加载区块/重新进入世界，跟随距离才会应用到新加载的苦力怕。

## 兼容性与注意事项

- **服务端逻辑：** 客户端不需要安装，配置在服务端读取。
- **替换 `SwellGoal`：** 模组会移除苦力怕原版 `SwellGoal` 并安装行为兼容的版本。玩家行为保持原版；非玩家目标使用上面的不可熄灭引信/贴近逻辑。如果其它模组也替换或删除 `SwellGoal`，最终效果取决于加载顺序。
- **跟随距离扩大：** 默认情况下苦力怕会更早发现玩家，因为构造时跟随距离默认值设为 128，加入世界时设为配置的搜索半径。这是远距离寻路所必需的，也会影响原版玩家索敌；不需要时调小搜索半径。
- **不绕过保护：** 模组不会绕过领地、方块保护或防破坏插件；苦力怕仍可能走到受保护方块旁并尝试点燃引信。
- **性能：** 搜索只扫描已加载区块并使用调色板预检查，但过大的搜索半径或大量空闲苦力怕仍会消耗 CPU。可以增大 `scan_interval_ticks` 或关闭不需要的分类。
- **围猎状态不存档：** 围猎等级在服务器重启/重载世界后清零；方块按坐标，生物按 UUID 记录。
- **连锁判定：** 基于实际承受的爆炸伤害事件；如果伤害被其它模组完全取消，不会触发连锁。
- **刷怪蛋：** 新生成的苦力怕有 2 秒宽限期，期间不启动自动索敌/自爆 AI。宽限期后如果确实存在无法到达的合法目标，苦力怕仍会按设计引燃引信炸开障碍；不想这样的话设 `path_blocked_detonation = false`。

## 链接

- **源码 / 问题反馈：** https://github.com/zgxhzhr/CreeperOptimizer
- **许可证：** MPL-2.0（Mozilla Public License 2.0）
