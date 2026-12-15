# Creeper Tactical Overhaul（苦力怕战术优化升级）

面向 **Minecraft 1.21.1 / NeoForge** 的苦力怕战术增强模组。苦力怕不再只是慢吞吞地追着玩家跑：它们会连锁引爆、远距离索敌、主动爆破所有箱子/容器与建筑目标（含耕地、村民工作方块、床）、隔墙锁定生物并在路线被堵死时原地开洞；对**每个目标**独立累积围猎等级，爆炸威力逐级递增，目标被摧毁/击杀后恢复原威力。苦力怕伤/杀村民还会把村民声望记到附近剩余苦力怕身上，铁傀儡据此追打低声望苦力怕。

- **许可证**：MPL-2.0（Mozilla Public License 2.0）
- **包名**：`io.github.zgxhzhr.creeperoptimizer`
- **Mod ID**：`creeperoptimizer`
- **当前版本**：1.0.0（已发布：[GitHub Releases](https://github.com/zgxhzhr/CreeperOptimizer/releases)）
- **环境**：Minecraft 1.21.1，NeoForge 21.1.80+，Java 21（纯服务端逻辑，装服务端即可生效，客户端可不装）

> English summary: A server-side NeoForge 1.21.1 mod that upgrades creepers with chain detonations, long-range prioritised sabotage of all containers/chests, altars, tech machines, redstone, farmland, villager workstations and beds, wall-piercing creature hunts, blocked-route demolition, per-target siege escalation (every target's explosion radius rises each time it survives an attack and resets when it is destroyed / killed), squad fleeing for block sieges with ally blast protection, no-flee / sympathetic chain detonations when hunting creatures, and villager-reputation blame on remaining creepers so iron golems attack hostile creepers. Everything is controlled by `config/creeperoptimizer-common.toml`.

## 功能

### 1. 连锁引爆

- 一只苦力怕被**其它苦力怕的爆炸**命中，且这次伤害**严格大于** `chain_reaction_threshold`（默认 `10.0`）时，会被瞬间引爆。
- 触发时取消原本伤害，并在当前等级 tick 结束时调用原版爆炸逻辑（保留高压苦力怕双倍半径、药水云、统计等），所以残血苦力怕也一定会炸。
- 同一 tick 内待引爆的苦力怕不会被爆炸击退，连锁爆炸在下一 tick 继续传播，不会在同一次爆炸迭代里嵌套修改实体列表。
- 只有爆炸伤害（`#minecraft:is_explosion`）且直接/间接来源是另一只苦力怕时才触发；玩家、TNT、床等爆炸不会触发。

### 2. 索敌范围

- **方块目标**：默认横向 **48 格**、纵向 **±24 格**（`search_radius` / `search_vertical_range`）。扫描按已加载的区块和区块段（section）进行，配合调色板预检查，不会为了搜索强行加载区块。
- **生物目标**：默认 **48 格**（`entity_search_radius`）。
- **跟随距离 / 寻路范围**：苦力怕加入世界时，`FOLLOW_RANGE` 属性会被设为 `max(search_radius, entity_search_radius)`，同时原版 `PathNavigation` 在实体构造时就按更大的上限分配寻路节点预算。因此除了本模组的方块/生物目标，**原版对玩家的索敌距离和寻路距离也会一起变远**。
- **生成宽限期（防刚放下就炸）**：新生成的苦力怕在加入世界后的 `spawn_grace_ticks`（默认 40 tick = 2 秒）内不会启动模组的自动索敌 / 自爆 AI。连锁引爆、玩家激怒、打火石点燃等真实爆炸条件不受影响。

### 3. 主动爆破方块

苦力怕会周期性搜索周围的目标方块，寻路接近后点燃引信（原版 30 tick 引信）。

- **优先级**：`prefer_special_containers = true`（默认）时，**所有箱子 / 容器**优先于其它一切方块与生物目标，即使容器更远；否则所有目标按距离最近选择。方块目标（箱子最高）的 AI 优先级为 1，高于近身膨胀/生物自爆（2）与生物追猎（3）：附近有箱子时苦力怕会先去炸箱子，不会被村民/魔像的自爆抢走。
- **所有箱子 / 容器**（`containers_enabled = true` 默认）：不再区分战利品箱子、玩家放置或自然生成的普通箱子，只要方块匹配 `container_blocks` 就会被当作优先目标。默认列表：`minecraft:chest`、`minecraft:trapped_chest`、`minecraft:barrel`、`#c:chests`、`#c:barrels`、`#minecraft:shulker_boxes`（涵盖原版箱子、陷阱箱、木桶、潜影盒与带常见标签的模组箱子/木桶）。另外，任意方块实体为 `RandomizableContainerBlockEntity` 且带非空战利品表的容器（包括未打标签的模组容器）也会被识别为优先目标。
- **其它方块目标**：法阵/祭坛、科技模组机器、红石元件、**耕地**、**村民的工作方块**、**床**、额外自定义方块，各类可分别开关，默认全部启用。
- **目标失效**（被其它苦力怕炸掉、被玩家挖掉等）会自动重新搜索。

**路线被阻塞时的行为**：

1. 寻路到目标时允许"部分路径"：苦力怕会先走到障碍物前。
2. 以下任一情况判定为阻塞：
   - 完全无路可走（`createPath` 为空）；
   - 路径走完但仍未进入引爆距离；
   - 连续 `path_blocked_ticks`（默认 30 tick）几乎没有位移（被挡住/卡住）。
3. `path_blocked_detonation = true`（默认）时**原地引燃引信**（原版 30 tick 嘶嘶膨胀后爆炸，不再是无声瞬间爆炸），炸开障碍，让后面的苦力怕能继续去炸箱子等目标；设为 `false` 则放弃当前目标，等一个搜索间隔后重试。

#### 围猎爆炸升级（每个目标独立，方案 1）

**所有目标**（所有容器/箱子、法阵、科技机器、红石、耕地、村民工作方块、额外方块、生物）都各自独立记录围猎等级：

1. 第 1 只来攻击该目标的苦力怕使用**原版爆炸半径**（基础 3，高压仍翻倍；被阻挡时也会正常引爆后结算）。
2. 爆炸结束后，如果该目标**仍然存活**（方块目标还在原位且仍是合法目标；生物目标还活着），该目标的围猎等级 **+1**。
3. 下一只来攻击该目标的苦力怕，爆炸半径在基础值上 **+ `radius_per_level` × 当前等级**（默认每级 +1 格，最高 5 级 → 最大基础半径 8）。如果还没摧毁/击杀，结束后再 +1，逐级递增。
4. 一旦该目标方块被摧毁（变为空气/不再是合法目标）或生物被击杀，它的围猎等级**清零**，之后所有爆炸回到原版威力。同一位置重新放置的新目标方块会重新从 0 级开始。
5. 围攻等级是运行时状态：方块目标按维度 + 坐标记录，生物目标按 UUID 记录；服务器停止/重载后清零。

> 例：墙后的目标（箱子、工作方块、机器、红石、村民……）让第 1 只苦力怕在墙外引信引爆但没伤到目标 → 目标等级 +1；第 2 只苦力怕带着 +1 级爆炸半径来炸，若仍未毁则继续 +2、+3……直到目标被摧毁后清零。

### 4. 同伴自爆时远离（攻击玩家 / 追猎生物时例外）

- 当附近（`flee_radius`，默认 8 格）有苦力怕正在自爆（引信已点燃或开始膨胀）时，其它苦力怕会以 1.25 倍移速往反方向逃跑；跑出约 1.5 倍半径或威胁消失后恢复正常行为。
- 例外（`ignore_when_attacking_player = true`，默认）：
  - 正在自爆的苦力怕如果**正在攻击玩家**（目标是玩家，或最近 100 tick 内伤害过玩家），其它苦力怕**不会**远离它；
  - 正在攻击玩家的苦力怕自己也**不会**因为同伴自爆而逃跑。
- 例外（`flee_from_creature_hunts = false`，默认）：
  - **追猎生物时不逃逸**：如果正在自爆的苦力怕是在追猎生物（`CreeperSwellGoal` / `CreeperEntityHuntGoal` 点燃的引信），其它苦力怕不会远离它；正在追猎生物的苦力怕自己也不会因为同伴自爆而逃跑。
  - 它们会继续逼近并**殉爆**（连锁引爆）：贴得够近的同伴被生物围猎爆炸命中超过连锁阈值后会瞬间殉爆，叠加爆炸威力。
- 非生物目标（方块围猎）爆炸时，同伴仍会逃跑；但如果威力提升后来不及逃出，`[ally_protection]` 会对其它苦力怕提供高幅减伤并封顶单次伤害，避免误杀或误连锁。
- 对玩家目标的自爆保持原版行为：3 格内停下并膨胀。

### 5. 实体追猎：隔墙锁定 + 阻塞引爆 + 围攻升级

配置的生物目标（默认 `minecraft:villager`、`minecraft:iron_golem`、`*:copper_golem`）：

- **隔墙锁定**：`ConfigEntityTargetGoal` 不再要求视线（`mustSee = false` 且 `ignoreLineOfSight()`），只要在 `entity_search_radius` 内就能锁定墙后的村民/魔像；目标不会因为看不见而丢失。玩家目标仍由原版目标选择器处理且优先级更高，原版对玩家的索敌仍需要视线。
- **寻路与阻塞引爆**：锁定目标且距离 ≥ 3 格时，`CreeperEntityHuntGoal` 接管移动并朝目标寻路：
  - 允许部分路径，苦力怕会走到障碍物（例如围墙）前；
  - 无路可走、部分路径走完仍未接近到 3 格内、或连续 `path_blocked_ticks` 几乎没移动时，判定路线阻塞；`path_blocked_detonation = true` 时**原地引燃引信**（约 1.5 秒后爆炸）炸开障碍（与方块目标的阻塞逻辑一致），让后面的苦力怕继续进来。
- **近身引爆**：进入 3 格后由 `CreeperSwellGoal` 接管：
  - 非玩家目标：直接**点燃引信（不可熄灭的已点燃状态，类似打火石）**并继续逼近到约 1.2 格再停下，保证爆炸能真正击杀村民/重创魔像；
  - 玩家目标：完全沿用原版行为（3 格内停下膨胀、丢失视线/目标过远会熄灭引信）。
- **生物围猎升级**：与方块目标相同的方案 1，按**每个生物 UUID** 独立记录围攻等级：
  1. 第 1 只来炸该生物的苦力怕使用原版爆炸半径；
  2. 爆炸后该生物**仍存活** → 该生物的围攻等级 +1；
  3. 下一只来炸它的苦力怕（无论阻塞引爆还是近身引爆）爆炸半径 + `radius_per_level` × 当前等级，最高 `max_level` 级；
  4. 该生物**死亡**后它的围攻等级清零，后续恢复原威力。
  - 第一只苦力怕被墙挡住在墙外引爆时，只要墙后的生物还活着，下一只就会带着更高一级的爆炸威力来炸墙/炸生物。

### 6. 苦力怕的村民声望与铁傀儡攻击

- 复用原版村民声望系统（村民的 `GossipContainer`）：苦力怕爆炸**伤害村民**时，受伤村民会给附近“**剩余苦力怕**”（未被炸死、仍存活的其它苦力怕）记 `MINOR_NEGATIVE` 25（加权 -25）；**炸死村民**时，附近目击村民（默认 16 格内）会给附近剩余苦力怕记 `MAJOR_NEGATIVE` 25（加权 -125）。
- 声望直接记在苦力怕的 UUID 上，所以**后来新生成的苦力怕不会被追溯**；被记声望的苦力怕会随原版机制衰减/传播。
- 铁傀儡原本的目标选择明确排除了 `Creeper`；模组给铁傀儡增加了一个类似原版 `DefendVillageTargetGoal` 的目标：附近（默认 10×8×10 格范围）有村民，且任一村民对某只苦力怕的声望 ≤ `golem_attack_threshold`（默认 -100，与原版玩家阈值一致）时，铁傀儡会锁定并攻击这只**苦力怕类实体**（含子类）。
- 只有被记了负声望的苦力怕会被铁傀儡当作敌人；没有参与伤害村民的普通苦力怕不会被无差别攻击。

## 配置文件

首次启动后在 `config/creeperoptimizer-common.toml` 生成（COMMON 配置）。修改后需要重载世界或重启服务器；苦力怕的跟随距离在它加入世界时读取配置，所以配置改动后重新进入世界/重新加载区块才会应用到已存在的苦力怕。整合包可把改好的文件放进 `defaultconfigs/`。

### 列表写法

所有方块/实体列表都支持三种写法，大小写不敏感，不存在的 ID/标签会被安全忽略：

| 写法 | 示例 | 说明 |
|---|---|---|
| 精确 ID | `minecraft:chest`、`create:mechanical_press` | 与注册名完全一致 |
| 标签 | `#c:chests`、`#minecraft:buttons` | 匹配该标签下所有方块/实体 |
| 通配符 | `mekanism:*_factory`、`*:copper_golem`、`*:*altar*` | `*` 匹配任意字符（包括命名空间） |

### 全部配置项

#### `[general]`

| 键 | 默认值 | 说明 |
|---|---|---|
| `enabled` | `true` | 模组总开关；`false` 时新增行为全部失效 |
| `chain_reaction_enabled` | `true` | 是否启用连锁引爆 |
| `chain_reaction_threshold` | `10.0` | 连锁引爆伤害阈值（点，严格大于才触发；范围 0–1000） |
| `spawn_grace_ticks` | `40` | 新生成苦力怕的自动索敌/自爆 AI 宽限 tick（0–200；0 = 关闭；不影响连锁、玩家激怒、打火石） |

#### `[block_targets]`

| 键 | 默认值 | 说明 |
|---|---|---|
| `block_targets_enabled` | `true` | 是否启用主动爆破方块 |
| `prefer_special_containers` | `true` | 特殊容器是否优先于更近的其它方块目标 |
| `containers_enabled` | `true` | 是否把所有箱子/容器作为优先目标（匹配 `container_blocks` 的方块 + 任何带战利品表的容器） |
| `altars_enabled` | `true` | 是否炸法阵/祭坛/仪式方块 |
| `tech_machines_enabled` | `true` | 是否炸科技模组机器 |
| `redstone_enabled` | `true` | 是否炸红石元件 |
| `farmland_enabled` | `true` | 是否炸毁耕地（见 `farmland_blocks`） |
| `workstations_enabled` | `true` | 是否炸毁村民的工作方块（见 `workstation_blocks`） |
| `beds_enabled` | `true` | 是否炸毁床（见 `bed_blocks`） |
| `extra_blocks_enabled` | `true` | 是否启用 `extra_blocks` |
| `search_radius` | `48` | 横向搜索半径（格，1–128；按已加载区块扫描） |
| `search_vertical_range` | `24` | 纵向搜索范围（脚下 ±N 格，0–64） |
| `detonation_distance` | `2.5` | 距离目标多近时点燃引信（格，1.0–4.0；原版爆炸半径 3） |
| `path_blocked_detonation` | `true` | 路线阻塞时是否原地引燃引信（约 1.5 秒后爆炸）清路（方块与生物目标共用） |
| `path_blocked_ticks` | `30` | 连续卡住多少 tick 判定为阻塞（5–200） |
| `scan_interval_ticks` | `20` | 无目标时两次搜索的间隔（tick，5–200） |
| `container_blocks` | 见下 | 箱子/容器方块列表 |
| `altar_blocks` | 见下 | 法阵/祭坛/仪式方块列表 |
| `tech_machine_blocks` | 见下 | 科技模组机器列表 |
| `redstone_blocks` | 见下 | 红石元件列表 |
| `farmland_blocks` | 见下 | 耕地列表 |
| `workstation_blocks` | 见下 | 村民工作方块列表 |
| `bed_blocks` | 见下 | 床列表 |
| `extra_blocks` | `[]` | 额外自定义方块目标 |

#### `[entity_targets]`

| 键 | 默认值 | 说明 |
|---|---|---|
| `entity_targets_enabled` | `true` | 是否启用实体追猎 |
| `villagers_enabled` | `true` | 是否启用村民类目标 |
| `golems_enabled` | `true` | 是否启用魔像类目标 |
| `extra_entities_enabled` | `true` | 是否启用 `extra_entities` |
| `entity_search_radius` | `48` | 生物目标搜索距离/隔墙锁定距离（格，8–128；影响跟随距离与寻路上限） |
| `villager_entities` | `["minecraft:villager"]` | 村民类目标实体列表 |
| `golem_entities` | `["minecraft:iron_golem", "*:copper_golem"]` | 魔像类目标实体列表 |
| `extra_entities` | `[]` | 额外自定义实体目标 |

#### `[siege_escalation]`

| 键 | 默认值 | 说明 |
|---|---|---|
| `enabled` | `true` | 是否启用所有目标的围猎爆炸升级（方案 1，见上） |
| `radius_per_level` | `1` | 每级增加的爆炸半径（格，1–10；加在苦力怕基础 `explosionRadius` 上，高压翻倍仍生效） |
| `max_level` | `5` | 围攻等级上限（0–20；设为 0 等同关闭升级，最高基础半径 = 3 + 5×1 = 8） |

#### `[flee]`

| 键 | 默认值 | 说明 |
|---|---|---|
| `flee_enabled` | `true` | 同伴自爆时其它苦力怕是否远离 |
| `flee_radius` | `8.0` | 发现自爆同伴并开始逃跑的半径（2.0–32.0） |
| `ignore_when_attacking_player` | `true` | 正在攻击玩家时是否豁免逃跑（双方都适用） |
| `flee_from_creature_hunts` | `false` | 是否对“生物追猎自爆”也逃跑；`false` 时不逃逸并殉爆 |

#### `[ally_protection]`

| 键 | 默认值 | 说明 |
|---|---|---|
| `non_creature_explosion_damage_reduction` | `0.9` | 非生物目标（方块围猎）爆炸对其它苦力怕的伤害减免比例（0–1） |
| `non_creature_explosion_max_damage` | `4.0` | 减免后其它苦力怕单次受到的非生物目标爆炸伤害上限（点；低于 10 连锁阈值和 20 生命值） |

#### `[creeper_reputation]`

| 键 | 默认值 | 说明 |
|---|---|---|
| `enabled` | `true` | 是否启用苦力怕的村民声望机制及铁傀儡攻击 |
| `blame_remaining_radius` | `24.0` | 受伤/死亡村民周围多少格内的剩余苦力怕会被记负声望（1–128） |
| `witness_radius` | `16.0` | 炸死村民时，周围多少格内的其它村民作为目击者记录负声望（1–64） |
| `golem_attack_threshold` | `-100` | 铁傀儡攻击苦力怕的村民声望阈值（-1000–0；原版玩家阈值 -100） |
| `golem_search_radius` | `10.0` | 铁傀儡检查附近村民与低声望苦力怕的横向范围（4–32；纵向固定 ±8） |

### 默认内置列表摘要

完整默认值见生成后的配置文件，这里列出摘要：

- **`container_blocks`**：`minecraft:chest`、`minecraft:trapped_chest`、`minecraft:barrel`、`#c:chests`、`#c:barrels`、`#minecraft:shulker_boxes`（所有原版箱子/陷阱箱/木桶/潜影盒及常见标签的模组箱子/木桶）
- **`altar_blocks`**：`*:*altar*`、`*:ritual_brazier`、`*:enchanting_apparatus`、`*:arcane_core`、`*:imbuement_chamber`、`*:runic_altar`、`*:terra_plate`、`*:alchemy_catalyst`、`*:apothecary_*`、`*:soulforge`、`*:alchemytable`、`*:spirit_crucible`、`*:cursed_infuser`
  - 覆盖 Ars Nouveau、Blood Magic、Botania、Malum、Goety 等常见法阵/祭坛/仪式方块，并用通配符兜底其它带 `altar` 的方块。
- **`tech_machine_blocks`**：通配 `*:*_factory`、`*:machine_*`、`*:*_machine`，以及 Mekanism、Create、Immersive Engineering、AE2、Industrial Foregoing、Powah、Ender IO 的常见机器 ID。
  - 整合包里的其它科技模组建议把自己的机器 ID 加进这个列表，或写成 `namespace:*` / `namespace:*_machine` 这类通配。
- **`redstone_blocks`**：红石线/火把/中继器/比较器/红石块/红石灯/观察者/活塞/发射器/投掷器/漏斗/拉杆/阳光探测器/标靶/绊线钩/绊线/音符盒/幽匿感测体/校准幽匿感测体/陷阱箱，以及 `#minecraft:buttons`、`#minecraft:pressure_plates`。
- **`farmland_blocks`**：`minecraft:farmland`、`*:farmland`（默认包含原版耕地及名字以 `farmland` 结尾的模组耕地）。
- **`workstation_blocks`**：全部原版村民工作站点——`minecraft:composter`（堆肥桶/农民）、`minecraft:barrel`（木桶/渔夫）、`minecraft:smoker`（烟熏炉/屠夫）、`minecraft:blast_furnace`（高炉/盔甲匠）、`minecraft:cartography_table`（制图台/制图师）、`minecraft:fletching_table`（制箭台/制箭师）、`minecraft:grindstone`（砂轮/武器匠）、`minecraft:lectern`（讲台/图书管理员）、`minecraft:loom`（织布机/牧羊人）、`minecraft:smithing_table`（锻造台/工具匠）、`minecraft:stonecutter`（切石机/石匠）、`minecraft:brewing_stand`（酿造台/牧师）、`#minecraft:cauldrons`（炼药锅/皮匠），以及 `minecraft:barrel` 同时也是容器列表成员。
- **`bed_blocks`**：`#minecraft:beds`（所有颜色的床与加入该标签的模组床）。
- **实体**：`minecraft:villager`、`minecraft:iron_golem`、`*:copper_golem`（1.21.1 原版没有铜傀儡，通配符兼容添加铜傀儡的模组）。

> 注意：不存在的 ID 和标签只是永不匹配，不会报错。默认通配规则（如 `*:*altar*`、`*:*_factory`）可能匹配到整合包里名字带 altar/factory/machine 的装饰性或结构方块；如果误伤，把对应通配项删掉，改成明确的 ID 列表即可。

## 兼容性与注意事项

- **替换 `SwellGoal`**：为了让被追猎的非玩家目标能被贴近炸死并参与围攻升级，模组在苦力怕加入世界时移除原版 `SwellGoal` 并加入行为兼容的 `CreeperSwellGoal`。玩家目标沿用原版逻辑；非玩家目标会以不可熄灭的方式点燃引信并继续逼近。若其它模组也替换/删除了 `SwellGoal`，最终效果取决于加载顺序。
- **跟随距离属性**：为了让 48 格（可配置到 128 格）的远距离寻路可用，模组在实体属性修改事件中把苦力怕构造时的 `FOLLOW_RANGE` 默认值设为 128（用于给寻路器分配足够的节点预算），并在苦力怕加入世界时把实际 `FOLLOW_RANGE` 设为 `max(search_radius, entity_search_radius)`。这会让**原版对玩家的索敌距离**也一起变远；不需要时可以调小这两个半径。
- **服务端逻辑**：所有游戏逻辑只在服务端运行，客户端不装也能进服；但配置在服务端生成和读取。
- **不绕过保护**：模组不修改领地/方块保护插件；如果服务器阻止爆炸破坏方块，苦力怕仍会尝试并可能在原地引爆。
- **性能**：方块搜索只扫描已加载区块，按区块段调色板预检查；但把 `search_radius`、`search_vertical_range` 调得很大，或大量苦力怕同时无目标搜索时，仍会带来开销。可适当调大 `scan_interval_ticks`，或关闭不需要的分类。
- **围攻等级是运行时状态**：每个方块目标按坐标、每个生物按 UUID 记录，服务器重启/重载世界后清零；爆炸威力提升是修改苦力怕的 `explosionRadius` 字段，高压苦力怕的原版翻倍仍会生效。
- **连锁判定基于实际承受的爆炸伤害事件**：如果爆炸被其它模组整体取消，则不会触发连锁。
- **刚用刷怪蛋放下就爆炸？** 旧版里“隔墙锁定 + 无路可走瞬间引爆”会让刚放下的苦力怕在目标（例如墙后的村民/魔像、或箱子/红石）不可达时立刻引爆。现在加入了 2 秒生成宽限期，并且阻塞路线改为先点燃引信（有嘶嘶声和膨胀过程）再爆炸；如果宽限期后附近确实存在隔墙的合法目标且路线仍被堵死，苦力怕依然会按设计去炸开障碍。

## 构建与运行

需要 **JDK 21**（`JAVA_HOME` 指向 JDK 21）。

```bash
# 构建发布 jar -> build/libs/creeperoptimizer-1.0.0.jar
./gradlew build

# 开发环境
./gradlew runClient
./gradlew runServer
```

Windows 使用 `gradlew.bat`。首次构建需要联网下载 NeoForge 21.1.80 与 Minecraft 1.21.1 的依赖；仓库不包含 `run/`、`build/` 等本地产物。

项目结构：

```text
src/main/java/io/github/zgxhzhr/creeperoptimizer/
  CreeperOptimizer.java          模组入口（注册配置、跟随距离属性默认值、事件）
  Config.java                    ModConfigSpec 与默认列表
  TargetRules.java               编译后的目标规则（方块/实体、容器判定）
  BlockRule.java / EntityRule.java  ID、标签、通配符匹配
  CreeperGoals.java              给苦力怕安装 AI 目标、设置跟随距离
  CreeperBlockTargetGoal.java    方块搜索（分块段扫描）、寻路、到达/阻塞引爆、箱子升级接入
  CreeperEntityHuntGoal.java     隔墙锁定的生物追猎、寻路与阻塞引爆
  CreeperSwellGoal.java          兼容原版的膨胀 AI（玩家原版行为；非玩家目标点燃引信+贴近+升级接入）
  FleePrimingCreeperGoal.java    同伴自爆时远离
  CreeperActions.java            瞬间引爆队列、原版爆炸调用
  CreeperReputation.java         苦力怕伤/杀村民时给剩余苦力怕记村民负声望
  IronGolemGoals.java            给铁傀儡安装低声望苦力怕索敌
  DefendVillageFromCreepersGoal.java  铁傀儡按村民声望判断并攻击苦力怕类实体
  SiegeEscalation.java           所有目标（方块/生物）的围猎等级与爆炸半径加成
  PlayerAggroTracker.java        玩家攻击记忆（逃跑豁免）
  CreeperEvents.java             事件监听
src/main/resources/META-INF/
  neoforge.mods.toml             模组元数据
  accesstransformer.cfg          放宽 Creeper#explodeCreeper() 与 explosionRadius 访问级别
```

## 许可证

本项目以 [Mozilla Public License 2.0](LICENSE) 开源。每个源文件头部均带有 MPL-2.0 声明。
