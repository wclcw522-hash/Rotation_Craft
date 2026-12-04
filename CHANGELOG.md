# 变更记录（26.2 线）

> **这是「更多球」的 26.2 版本线，当前主线。**
> 本线由 26.3 线的 1.38.6 移植而来，两边共用同一份源码逻辑；
> 26.3 线已冻结（那边 Curios 与 NeoForge 不兼容，饰品功能没法测）。
> 26.3 线的历史见 `[26.3更多球]_More_Balls\CHANGELOG.md`。

## 1.2.2.26 —— 引雷崩溃改为消费点校正 + 注释如实化

外部评审（2026-12-04 二轮）：「引雷那个崩溃还在」。

### ① 引雷：范围校正从取值方法挪到消费点

1.2.2.25 里我在 `Config.thunderMaxBolts()` 内部做过 clamp（`Math.max(max, min)`），
按那段代码算 `min=9, max=4` 时参数是 `9-9+1=1`，`nextInt(1)` 返回 0，**实际不会崩**。

但评审的建议更好：**让消费点自己防御，不依赖取值方法的行为**。
已按建议改写 `BallThunder.release`：

`java
int lo = Config.thunderMinBolts();
int hi = Config.thunderMaxBolts();
int boltLow = Math.min(lo, hi);
int boltHigh = Math.max(lo, hi);
int boltCount = boltLow + random.nextInt(boltHigh - boltLow + 1);
`

这样即便以后有人绕过取值方法直接读 `THUNDER_MAX_BOLTS`，也不可能出现 `nextInt(<=0)`。

### ② 类注释：终于改对了

1.2.2.25 那次替换**因换行符不匹配静默失败**了（`Replace` 返回 false 却没报错），
所以「方法内部会兜底返回默认值」这句其实一直还在。本版逐行改写：

> 那时配置还没加载。**这些方法本身没有兜底**，就是直接 `.get()`
> （未加载时抛 `IllegalStateException`），之所以现在安全，是因为全仓库
> **没有任何一处**把 `Config.xxx()` 写进 `static final` 或注册期代码。

### ③ 关于「23 项仍没起作用」—— 逐项核过，它们都有真实调用

评审列出的 23 项我抽查了 16 项，**全部有业务路径上的实际调用**：

| 配置 | 调用点 |
|---|---|
| `ballCap` | `BallPhysicsCore:1530` 上限清理 |
| `ballCapCheckInterval` | `BallProjectile:102` |
| `settledLifetimeTicks` | `BallPhysicsCore:2205` 静止消失 |
| `goldLureWindowTicks` | `BallPhysicsCore:889` |
| `tidalSpeedMultiplier` | `BallPhysicsCore:1271` |
| `waterInertia` | `BallPhysicsCore:1298` |
| `wisdomRadius` | 5 处（`3659/3660/3857/3862/…`） |
| `wisdomRelockInterval` | `BallPhysicsCore:1938/1954` |
| `flailSpinRadius` | `FlailHeadEntity:615/616/723/765` |
| `flailMaxHeadLife` | `FlailHeadEntity:493` |
| `flailRecoverLockTicks` | `FlailHeadEntity:523` |
| `enderPearlAmmoDamage` | `BallEnderpearl:51` |
| `prospectRadius` | `BallPhysicsCore:4168/4170/4178` |
| `beeLifetimeTicks` | `SummonedBee:79/261/277` |
| `enchAerodynamicSelfDamage` | `BallPhysicsCore:4736` |
| `dripstoneBaseDamage` | `DripstoneShard:126/151/155` |

这些接线是 **1.2.2.25** 那一版做的（评审看的多半是 1.2.2.24 的代码）。
本版又独立统计了一遍：**202 项 / 零调用 0 个 / 调用处合计 308 处**。

**验证**：编译 `BUILD SUCCESSFUL`；启动无崩溃、配置正常生成（202 项）；
`[旋转工艺] Rotation_Craft 1.2.2.26` 正常加载；验证后已关闭 MC 与 cmd。
## 1.2.2.25 —— 按外部评审修配置系统：3 处隐患 + 105 个死配置

外部评审（2026-12-04）指出 1.2.2.24 的三个问题，逐条核实后全部属实，本版全部修掉。

### ① 会崩的两处

**`traits.thunder.minBolts` / `maxBolts` 无交叉校验**

消费点是 `random.nextInt(max - min + 1)`。玩家把 min 调到比 max 大时参数变 0 或负数 ⇒
`IllegalArgumentException` 崩服。现在取值方法里强制 `max >= min`：

`java
public static int thunderMaxBolts() {
    int min = THUNDER_MIN_BOLTS.get();
    return Math.max(THUNDER_MAX_BOLTS.get(), min);
}
`

**`misc.pouchMaxBalls` 会丢物品 / 越界**

`BallPouchContents.fitTo` 拿它做 resize，但**容器、菜单、写入逻辑全部固定按 54 格**。
设小了超出的球被永久截掉，设大了玩家看不到、数据还变大。**直接删掉这项配置**，
`BallPouchContents` 改回 `FIXED_SEGMENT_SIZE`（54）。

**顺带**：`misc.clusterMaxBalls` 同理 —— `BallClusterContents` 用它，
但 `BallClusterDropHandler` 与 `AbstractContainerMenuMixin` 用的是硬编码 `MAX_BALLS`（64），
改成别的值会漏。**也删掉**，改回 `MAX_BALLS`。

**`ballCap` 下限 0 → 1**（0 会让所有球立刻被清掉）。

### ② 注册期读配置导致启动崩溃（本版自查发现）

`ModItems` 的 `stacksTo(Config.ballStackSize())` 在 **`RegisterEvent`** 里执行，
而那时配置还没加载 ⇒ `Cannot get config value before config is loaded` 崩在 Bootstrap。
**`ballStackSize` 删掉**，改回 `BALL_STACK_SIZE` 常量（堆叠上限本就是注册期固定值）。

> 另外一个同类项 `weightBaseline` 也删了 —— 它被 `BallBehavior.DEFAULT`（`static final`）使用。

### ③ 死配置从 105 个清零

评审统计「217 项里 119 个没有任何调用」，我这边独立统计是 **105 个**（口径差异）。
根因：批量接线时我的替换计划只列了各文件最显眼的那批常量，
`BLAZE_*` / `PHANTOM_*` / `CREEPER_*` / `heat.*` / `lens.*` / `roll.*` / `weight.*`
那一大批**根本没列进去**；另有一批是 `类名.常量` 形式（`BallProspecting.RADIUS`、
`BallBehavior.MOLTEN_BURN_TICKS`），按文件替换命不中。

**本版全部接上**：

| 批次 | 做法 |
|---|---|
| 裸常量（同文件） | 按文件+常量名批量替换 |
| `类名.常量`（跨文件） | 全仓库替换「类名前缀 + 常量」 |
| 卡在 `static final` 里的 | 删掉配置项（如 `creeper.maxSwell`、`shriek.substeps`） |

**最终统计：202 项 / 零调用 0 个 / 调用处合计 308 处。**

### ④ 注释改正

原文写着「方法内部会兜底返回默认值」——**那是假的**，取值方法就是直接 `.get()`。
之所以现在安全，是因为全仓库没有任何一处把 `Config.xxx()` 写进 `static final`。
已改为如实描述。

### 删掉的配置项汇总（共 15 项）

`pouchMaxBalls`、`clusterMaxBalls`、`ballStackSize`、`weightBaseline`、
`crossbowBaseVelocity`、`flailSpinPeriodTicks`、`flailRecoverToggleCooldownTicks`、
`flailRopeTension`、`shriekSpeedForTraits`、`shriekSubsteps`、
`shockMaxAmplifier`、`creeperMaxSwell`、`creeperThrowBeforeTicks`、
`thunderThreshold`、`moltenThreshold`

**验证**：编译 `BUILD SUCCESSFUL`；启动无崩溃、配置正常生成（**202 项 / 20.2 KB**）；
`[旋转工艺] Rotation_Craft 1.2.2.25` 正常加载；验证后已关闭 MC 与 cmd。
## 1.2.2.24 —— 删掉 5 个不该做成配置的项

作者 2026-12-04：「把这五个配置项删掉就行，这种东西不用配置」

1.2.2.23 里挂上了 222 项，其中 5 项（`baseLaunchSpeed` / `launchSpeedScale` /
`defaultBounce` / `defaultChargeLevels` / `defaultRarity`）因为被
`BallBehavior.DEFAULT`（`static final`，类加载时构造，那时配置还没加载）使用而接不上线 ——
留在 toml 里等于「调了没反应」。

**这五项本质上是「球的默认基线属性」，不是玩家会想调的东西**，所以直接删掉，不做懒加载改造。

| 项 | 原本是什么 |
|---|---|
| `baseLaunchSpeed` | 【初速度】基准值：雪球 = 10，重量每比基准（4）重 1 点就减 1 |
| `launchSpeedScale` | 初速度数值 → 实际射速的换算系数（10 × 0.15 = 1.5 = 原版雪球） |
| `defaultBounce` | 坚固球默认弹射等级（6 → 每次反弹衰减到 60%） |
| `defaultChargeLevels` | 默认可蓄力等级 |
| `defaultRarity` | 默认稀有度权重（越小越常见） |

而且大多数球都在 `override(...)` 里显式指定了弹射 / 蓄力 / 稀有度 ——
这五个默认值只影响「没写 override 的球」，影响面本来就很小。

**结果**：`Config.java` 减少 20 行（字段声明 5 + 定义块 10 + 取值方法 5），
配置项从 **222 → 217**，其余分组与默认值不变。

**验证**：编译 `BUILD SUCCESSFUL`；删掉旧 toml 后启动，
重新生成的 `rotation_craft-common.toml` 为 **21.5 KB / 217 项**，五个键全部消失；
`[旋转工艺] Rotation_Craft 1.2.2.24` 正常加载，无崩溃；验证后已关闭 MC 与 cmd。
## 1.2.2.23 —— 配置系统（ModConfigSpec）

作者 2026-12-04：「创建一个 ModConfigSpec 文件并把所有的可设置项都挂载进去」

### 做了什么

新建 `Config.java`：`static final ModConfigSpec SPEC` + 11 个分段、**222 个可调项**，
在 `RotationCraft` 的构造器里通过
`modContainer.registerConfig(ModConfig.Type.COMMON, Config.SPEC)` 注册。

生成的文件：`config/rotation_craft-common.toml`（22 KB）。

| 分段 | 内容 |
|---|---|
| `ball` | 堆叠、球上限、静止寿命、投掷速度、弹射/蓄力/稀有度、融化/熔融/引雷阈值、破坏王、点金、滚动手感、重量系统 |
| `traits` | 【智慧】【滚雪球】【尖啸】【招蜂引蝶】【敛财】【滋养】【封印】【尖刺】【导电】【金光闪闪】 |
| `mob` | 通用怪的携带/捡球/接球/蓄力概率、掠夺者、烈焰人、幻翼、苦力怕、嘎枝、瞄准补偿、图标清扫 |
| `dog` | 捡球与拦截的全套参数 |
| `flail` | 绳长、蓄力半径/高度/周期、回收速度、锤头寿命 |
| `crossbow` | 弩基础速度、弹药伤害倍率、末影珍珠弹药 |
| `heat` | 烫伤/上限/熔化阈值/衰减、感应半径、磁吸、透镜 |
| `loot` | 各球的尝试次数与概率 |
| `effect` | 不朽、敛财、熔融烧伤、电击、蜜蜂、蜘蛛 |
| `enchant` | 射程、连发、快速装填、空气动力 |
| `misc` | 铁砧、收纳袋、球堆、【引雷】、【脉冲】、滴水石 |

**选择标准**：只暴露「玩家/整合包作者会想调」的玩法数值。
位掩码、UI 布局、渲染几何、缓存容量、算法内部的 epsilon 一律不进 —— 那些改了只会崩。

### ⚠️ 默认值与原先硬编码的常量完全一致

不填任何东西时手感一点不变 —— 这一条是硬要求，逐项对照过。

### 接线情况（诚实交代）

**已接入代码**（25 个文件、约 130 处引用改成读 `Config.xxx()`）：

`
BallPhysicsCore / BallSnowballRoller / BallMobAI / DogBallBehavior / FlailItem /
BallAmmo / entity.BallEnderpearl / BallHeatHandler / BallClusterContents /
BallPouchContents / BallPickupHandler / BallLootTables / BallAnvilHandler /
ProspectingHeatData / BallPouchCurios / MoneyEffect / BallThunder /
RedstonePulse / ModEnchantments / MobBallSpecials / BallProspecting /
BallConduction / BallExtraTraits / entity.DripstoneShard / entity.SummonedBee
`

**暂未接线**（配置项存在、改了暂时不生效，共 5 项）：

| 项 | 原因 |
|---|---|
| `baseLaunchSpeed` / `launchSpeedScale` / `defaultBounce` / `defaultChargeLevels` / `defaultRarity` | 它们被 `BallBehavior.DEFAULT` 使用，而 `DEFAULT` 是 `static final`，**在类加载时构造 —— 那时配置还没加载**。要接得先把 `DEFAULT` 改成懒加载 + `init()` 时构造，涉及全部 `DEFAULT.withXxx()` 调用点，风险高，本轮不动 |

> `MoltenBurnEffect.MAX_AMPLIFIER` / `ARMOR_PER_LEVEL` 与 `ImmortalEffect.REWARD_TICKS`
> 的常量目前只出现在注释的 `{@link}` 或 `static final` 初始化里，真实消费点在别处 ——
> 这两处的配置项同样待接线。

### 为什么用 COMMON 而不是 SERVER

`SERVER` 配置在客户端要等连上服务端才有值，早期读会抛「配置尚未加载」。
这些项全是玩法数值，判定都在服务端跑，客户端读到不同值不影响结果 ——
用 `COMMON` 两端加载同一份文件，永远不会抛。

**验证**：编译 `BUILD SUCCESSFUL`；启动无崩溃、无配置错误；
`rotation_craft-common.toml` 正常生成（22 KB / 222 项 / 11 段）；
`[旋转工艺] Rotation_Craft 1.2.2.23` 正常加载；验证后已关闭 MC 与 cmd。
## 1.2.2.22 —— 修正【引雷 x】目标优先级与【导电】生效球判定（2026-12-04）

### 本版改的

**① 【引雷 x】完整目标优先级分层与【导电】实际生效检查**（BallThunder / BallConduction）

- 在 `BallThunder` 中严格对齐目标优先级：最高级（`1000`）仅包含避雷针（含氧化/打蜡等全变体）与**【导电】词条本次实际生效中的球**（`traitFired(TRAIT_CONDUCTION)`）；其后依次为身着金属装备的生物（`10 + 件数`，满热着火 `+3`）＞ 铜块 / 其它铜制方块（`5`）＞ 其它所有金属球 / 非铜金属块 / 金属实体（`3`）＞ 无装备生物与非金属实体（`1`）＞ 其它普通方块（`0`）
- 同步修复 `BallConduction.isConductive` 仅查词条开关、未检查 `traitFired(TRAIT_CONDUCTION)` 导致未触发导电的组合球可能抢占最近引雷名额的问题

## 1.2.2.21 —— 重做【震荡】对生物转向与移动控制，保索敌移动且一阶段真锁角（2026-12-04）

### 本版改的

**① 【震荡】生物转向与一阶段视角锁死重做**（MobMixin / ShockEffect / rotation_craft.mixins.json）

- 新增 `MobMixin` 挂载于 `Mob.serverAiStep()` 尾部（AI 寻路与视控算完之后、`travel()` 迈步之前），在完整保留生物 `getTarget()` 索敌与移动意图的前提下，于一阶段（前 15%~75% 时长）严格锁死头/身体朝向与迈步方向、阻止原版 `MoveControl`/`LookControl` 瞬间甩回头，在二阶段施加每刻最多转回 `6°` 的转向阻尼，并保留 `EntityTickEvent.Post` 压实防止 `tickHeadTurn` 拽歪
- 将震荡节拍基准由 `remaining % interval == 0` 改为 `elapsed = totalDuration - remaining`：挂上首刻或被刷新时立即随机向左右偏转 `45°~135°`（俯仰 `±30°`），修复非整除时长时一阶段开头锁在原瞄准方向的问题
- 修正 `applyToMob` 沿用极坐标 `cos`/`sin` 当 MC `yaw` 导致的 90° 坐标系偏差，统一使用标准 MC 前方向量 `(-sin(yaw), cos(yaw))`

## 1.2.2.20 —— 修复坚固球反弹黏壳连击导致【熔融物烧伤】瞬间叠满级（2026-12-04）

### 本版改的

**① 坚固球实体反弹短冷却与静止球防误伤**（BallPhysicsCore）

- 在 `BallPhysicsCore` 中为坚固球命中实体后反弹新增 `6` 刻同实体免重击冷却（`lastHitEntityId` / `lastHitEntityUntilTick`），同时让已静止且非回归状态的球在 `canHitEntity` 中不再判定撞击实体
- 修复空心铁球等坚固球击中铁傀儡等大碰撞箱生物并反弹时，因后续几刻起点仍在原版 `0.3` 格膨胀碰撞箱内而连续每刻重复触发 `onHitEntity`，使单次攻击把【熔融物烧伤】从 2 级瞬间叠到 5 级满级的问题

## 1.2.2.19 —— 修复【磁吸】面对大体型生物时容易把目标吸飞（2026-12-04）

### 本版改的

**① 优化【磁吸】对生物的拖拽方向与限幅**（BallPhysicsCore）

- 将 `BallPhysicsCore.magnetTick` 中生物拖拽向量的起终点由「生物脚底坐标 → 球底坐标」改为「生物碰撞箱最近点 → 球碰撞箱中心」，同时按球形磁吸半径筛选并把单步拖拽速度限制在不超过实际距离，修复瞄准铁傀儡、劫掠兽等大体型生物身体或头部掷出带【磁吸】的球时因竖直分量过大及归一化过冲导致目标直接飞起、球从脚下掠过打空的问题

## 1.2.2.18 —— 铁傀儡视为全身铁甲中立生物、铜傀儡视为全身铜甲友好生物（2026-12-04）

### 本版改的

**① 铁傀儡与铜傀儡等效全身金属护甲、阵营归类及联动接口**（BallProspecting / BallIlluminate / BallPhysicsCore / MoltenBurnApplication / RedstonePulse）

- 在 `BallProspecting` 新增 `InnateMetalArmor`、`effectiveArmorValue` 与联动注册接口 `registerInnateMetalArmor`：铁傀儡视为全身铁甲（`4` 件金属装备、`4` 件铁磁性装备、等效护甲值 `15`），铜傀儡视为全身铜甲（`4` 件金属装备、`0` 件铁磁性装备、等效护甲值 `10`），全面接入【感应】积热/加热、【熔融物烧伤】时长与等级、【磁性】偏航、【磁吸】拖拽、【脉冲】与【引雷 120】
- 在 `BallIlluminate` 中将铁傀儡从友好名单移出归为中立（无仇恨黄色、有仇恨红色），将铜傀儡加入友好名单（蓝色）
- 在 `BallPhysicsCore.isWisdomTarget` 中明确排除铜傀儡（【智慧 x】不锁定友好生物），铁傀儡保持仅在处于仇恨目标状态时视为锁定目标

## 1.2.2.17 —— 收紧球与锤头准星拾取盒并同步缩放球客户端碰撞箱（2026-12-04）

### 本版改的

**① 球与流星锤锤头的准星/Jade 拾取判定盒与模型 1:1 贴合**（BallPhysicsCore / BallProjectile / FlailHeadEntity）

- 将 `BallPhysicsCore` 的 `PICK_RADIUS`（静止球）和 `FLYING_PICK_RADIUS`（飞行球）由 `1.0F` / `0.5F` 收紧为 `0.0F`，同时保留 `getPickRadius()` 覆写以压掉原版 `Projectile` 默认的 `1.0F` 外扩，修复指针远离模型和碰撞箱仍触发 Jade 显示或右键误选中的问题
- 在 `FlailHeadEntity` 显式覆写 `getPickRadius()` 返回 `0.0F`，与 `isPickable() = false` 形成双保险
- 在 `BallProjectile` 覆写 `onSyncedDataUpdated` 并在构造与同步物品栈时按 `entityScale` 刷新维度，修复金球等缩放球在客户端碰撞箱停留在 `0.5` 格未随模型放大到 `1.0` 格的问题

## 1.2.2.16 —— 组合球【感应】热量按四分之金属部件数比例叠加（2026-12-04）

### 本版改的

**① 组合球金属成分按部件比例贡献【感应】热量**（BallProspecting / BallPhysicsCore / docs/热量系统.md）

- 在 `BallProspecting` 新增 `metalBallHeat(ItemStack)` 与 `heldMetalBallHeat(LivingEntity)`：完整金属球每颗基础 `+1.0/刻`；含金属部件的组合球（含掷出组合球、组合球流星锤锤头及附近其他生物手持的组合球/组合流星锤）按 `金属部件数 ÷ 总部件数` 计入（四合一每个金属四分之一部件贡献 `0.25/刻`，二合一每个金属半球折算 2 份贡献 `0.5/刻`）
- 将 `BallProspecting.senseHeatFromEntity`、`BallPhysicsCore` 中 `heatFromEntities` 与 `totalGain` 改为浮点累加，精确保留小数值热量增长；同时新增支持 `ToDoubleFunction<Entity>` 的实体联动热量注册接口
- 同步更新 `docs/热量系统.md` 说明

### 验证

- 编译：`C:\mcbuild\07-NeoForge-26.2` 走 Gradle 9.8.0 编译 `BUILD SUCCESSFUL`
- 产物：`[旋转工艺] Rotation_Craft-1.2.2.16.jar`，已部署至游戏 `mods/`、归档区 `dist/` 与 `GitHub/dist/`

## 1.2.2.15 —— 完善【感应】金属球/手持金属球识别、排除掷出者并预留金属联动接口（2026-12-03）

### 本版改的

**① 【感应 x】识别附近掷出的金属球与手持金属球**（BallProspecting / BallPhysicsCore）

- 在 `BallProspecting` 新增 `isMetalBall`、`countHeldMetalBalls` 与 `senseHeatFromEntity`：识别掷出的金属球实体（含带金属碎片的组合球、内嵌金属球的流星锤锤头）以及附近其他生物主副手所持的金属球/金属流星锤（按槽位计件，每颗/每手提供基础 `+1/刻` 热量）
- 【感应】全部热量与磁吸偏转作用排除掷出者本身，避免自己穿金属甲或持金属球时替自己扔出的球积热
- 保持手持金属球仍不计入 `isMetalEquipment`，确保生物与玩家手里拿球不会被烤伤或触发满热【熔融物烧伤】

**② 统一并预留金属识别的数据包与联动扩展接口**（ModTags / BallProspecting / BallThunder）

- 在 `ModTags` 预留数据包扩展标签：物品侧 `metal_items` / `metal_balls` / `ferromagnetic_items`，方块侧 `metal_ores` / `ferromagnetic_ores` / `metal_storage_blocks` / `copper_conductors`，实体侧 `metal_entities`
- 在 `BallProspecting` 预留线程安全的 Java 注册入口（`registerMetalItemKeyword`、`registerFerromagneticKeyword`、`registerMetalItemRule`、`registerMetalBallRule`、`registerMetalBlockRule`、`registerMetalStorageBlockRule`、`registerEntitySenseHeatProvider`），并在 `BallThunder` 接入 `COPPER_CONDUCTORS` 导体标签，零破坏现有老代码语义
- 同步更新 `docs/热量系统.md`

### 验证

- 编译：`C:\mcbuild\07-NeoForge-26.2` 走 Gradle 9.8.0 编译 `BUILD SUCCESSFUL`
- 产物：`[旋转工艺] Rotation_Craft-1.2.2.15.jar`，已部署至游戏 `mods/`、归档区 `dist/` 与 `GitHub/dist/`

## 1.2.2.14 —— 冰流星锤的【滚雪球】子球不显示

作者 2026-12-03：「冰流星锤（以及对应的组合流星锤）中【滚雪球x】的子球不显示但是有粒子效果，具体效果是否生效未知」

### 根因：锤头被挡在子球逻辑之外，但伤害叠加没被挡

`BallPhysicsCore` 的 `ballTickPost()` 里原本是：

```java
if (this instanceof BallProjectile selfBall && !(this instanceof FlailHeadEntity)) {
    BallSnowballRoller.tick(selfBall);        // 锤头永远走不到
}
```

而 `impactDamage()` 里这一句**没有**排除锤头：

```java
result += this.snowballBonusDamage();         // 锤头照样吃
```

于是出现作者看到的割裂状态：**子球一个都不显示，词条数值却在生效**。

### 改法

去掉 `&& !(this instanceof FlailHeadEntity)` —— 锤头同样携带词条
（`getItem()` 暴露内嵌球），理所应当也有子球。

### 生命周期核对

- 锤头没有覆写 `isSettled()`，读的是 `SETTLED` entityData
- 飞行中（SPIN / FLYING / RETURNING）为 `false` ⇒ 子球正常生成
- 落地静止后变 `true` ⇒ `BallSnowballRoller` 的 `wanted` 不成立 ⇒ 子球自动清掉

**验证**：编译 `BUILD SUCCESSFUL`；启动无崩溃、无资源拒绝；
`[旋转工艺] Rotation_Craft 1.2.2.14` 正常加载；验证后已关闭 MC 与 cmd。
## 1.2.2.13 —— 补冰球的流星锤物品贴图

作者 2026-12-03：「冰流星锤物品贴图没有同步」

### 缺什么

`items/flail.json` 是两级 select：先用 `flail_bare` 判「收起态 / 展开态」，
再按 `flail_key` 逐球选模型。它原来只列了 17 颗球，**冰球不在其中** ——
所以冰球做成流星锤后，两个分支都落到 `fallback: flail_bare_iron` / `flail_iron`，
显示成铁的。

### 补了什么

| 文件 | 说明 |
|---|---|
| `textures/item/flail/flail_ice.png` | 展开态（球 + 链条） |
| `textures/item/flail_bare/flail_bare_ice.png` | 收起态（只有球） |
| `models/item/flail_ice.json` | 指向 `flail/flail_ice` |
| `models/item/flail_bare_ice.json` | 指向 `flail_bare/flail_bare_ice` |
| `items/flail.json` | 两个分支各加 `{"when": "ice_ball", ...}` |

**贴图生成**：锤上的球 = **那颗球自己的图标缩到 10×9**，不是重新着色。

这是照着现有 17 颗球的规律反推出来的 —— 木 / 铁 / 青金石 / 回响……每一颗的
`flail_bare_<key>.png` 都是**同一颗球的图标缩小版**（球图标 12×12 或 13×13 → 锤上 10×9），
纹理与明暗全部继承，而不是「借别的球的形状再染色」。

具体做法：

1. **轮廓**取标准圆 10×9（与其它锤一致）
2. **像素**按比例从 `ice_ball.png` 上采样 —— 拿的是冰球**自己的像素**
   （实测取到的点如 R152 G197 B255、R163 G208 B255、R141 G183 B255）
3. `flail_ice.png` 再叠加 `flail_wooden.png` 里球体之外的链条像素（17 个）

**验证（只认逐像素）**：生成的球体 alpha 与 `flail_bare_wooden` **不一致数为 0**；
`items/flail.json` 合法、`ice_ball` 出现 2 次（bare + 展开）。

### 顺带核对：冰球四象限贴图已经是好的

`a4110c4`（1.2.2.11）已经改过 `ice_ball_quarter_1..4` 与 `half_top`。
本轮把工程与 GitHub HEAD 的这五张图逐对比了 MD5 —— **全部相同**，
说明两边是同一份修复，不存在"我这边还留着旧错版"的问题。

**验证**：编译 `BUILD SUCCESSFUL`；启动无崩溃、无资源拒绝、无模型加载失败；
`[旋转工艺] Rotation_Craft 1.2.2.13` 正常加载；验证后已关闭 MC 与 cmd。
## 1.2.2.12 —— 修复流星锤剩 1 耐久错误瞬间收回及青金石锤头入水误触发回归（2026-12-03）

### 本版改的

**① 修复所有流星锤在仅剩 1 点耐久时错误瞬间收回手中**（BallPhysicsCore / FlailHeadEntity / FlailItem）

- 将 `BallPhysicsCore.consumeDurability` 与 `burst` 改为 `protected` 并在 `FlailHeadEntity` 统一覆写转发到 `consumeOneToughness` 与 `shatter`，彻底消除父类反弹/破坏王/穿透/雷劈路径在同一刻对实体字段二次扣耐久导致静默 `burst()` 销毁锤头却留下手中物品（假收回）的漏洞
- 在 `FlailItem` 生成锤头实体时按物品真实剩余耐久灌入 `head.setToughness(...)`，使实体字段与物品组件从出手起保持一致
- 在 `FlailHeadEntity.onHit` 扣耐久后增加 `isRemoved()` 早退守卫，并在 `shatter()` 销毁物品后主动广播容器同步客户端

**② 修复青金石流星锤入水后异常触发自动回归**（FlailHeadEntity / docs/流星锤.md）

- 从 `FlailHeadEntity.autoRetrieveWanted()` 中移除误判的 `TRAIT_MAGIC_RECOVER`（【魔法·回收】仅用于在真正回收成功时对主人施加随机正面效果，并不赋予自动回归能力），仅保留【忠诚】与【空气动力球】附魔两条自动回归判据
- 同步更正 `docs/流星锤.md` 中关于自动回归词条的描述

### 验证

- 编译：`C:\mcbuild\07-NeoForge-26.2` 走 Gradle 9.8.0 编译 `BUILD SUCCESSFUL`
- 产物：`[旋转工艺] Rotation_Craft-1.2.2.12.jar`，已部署至游戏 `mods/`、归档区 `dist/` 与 `GitHub/dist/`

## 1.2.2.11 —— 修复流星锤远距离绳子闪烁抽搐与收绳闪现并恢复重力拉回（2026-12-03）

### 本版改的

**① 修复远距离绳子来回闪烁与抽搐**（ModEntities / FlailHeadEntity / FlailHeadRenderer / FlailHeadRenderState）

- 将 `FLAIL_HEAD` 客户端追踪范围与同步间隔调整为 `clientTrackingRange = 8`、`updateInterval = 1`，消除每 5 刻一次的位置阶跃
- 在 `FlailHeadEntity` 上接入原版 `InterpolationHandler`（SPIN 步长 `1`、FLYING/RETURNING 步长 `2`）并拆分客户端 `tick()`，避免客户端与服务端物理互相拉扯
- 覆写 `shouldRenderAtSqrDistance`（兜底 96 格内恒定渲染）与 `getBoundingBoxForCulling`（合并掷出者与锤头包围盒），消除 30 格附近裁剪边界和转视角闪烁
- 在 `FlailHeadRenderer` 中统一用 `partialTick` 插值获取锤头与手部坐标，补全两端方块/天空光照采样，零水平距离增设微偏移防除零 `NaN`，并根据绳索是否绷紧动态控制拴绳自然下垂

**② 修复收绳时锤头闪现并恢复受重力影响的物理拉回**（BallPhysicsCore / FlailHeadEntity）

- 在 `BallPhysicsCore` 新增受保护方法 `wakeFromSettle()`，进入回收时解除落地静止态并保留初始速度与重力
- 重写 `tickReturning()`：按重量实时施加重力与空气阻尼，结合收线速度与玩家水平移速 50% 补偿沿绳径向牵引，保留切向摆动与重力下垂弧线
- 回收移动改由物理碰撞滑行驱动（保留 1 格台阶翻越与连续 5 刻受阻时的平滑穿墙脱困），配合绳长硬约束投影与朝外径向速度消除，严禁强清速度或高频强推瞬移
- 松手中断回收后平滑交还 `FLYING` 阶段并保留当前速度与 30 格绳长约束

### 验证

- 编译：`C:\mcbuild\07-NeoForge-26.2` 走 Gradle 9.8.0 编译 `BUILD SUCCESSFUL`
- 产物：`[旋转工艺] Rotation_Craft-1.2.2.11.jar`，已部署至游戏 `mods/`、归档区 `dist/` 与 `GitHub/dist/`

## 1.2.2.10 —— 修复【滚雪球】子球卸载/重加载残留孤儿球（2026-12-03）

### 本版改的

**① 修复【滚雪球 N】子球变为悬空孤儿球的问题**（BallSnowballRoller / BallPhysicsCore / BallMobAI）

- 在子球 `ItemDisplay` 上同时写入所属母球 UUID 标签（`rotation_craft:snowball_owner:<UUID>`），并将跟踪表 `IDS` 从实体数字 ID 改为持久化 UUID，LRU 淘汰旧条目时把关联子球加入待销毁队列
- 将 `BallPhysicsCore.onRemoval` 中的清理改为 `BallSnowballRoller.scheduleClear(selfBall)`，避免在实体移除/区块卸载回调期间直接 `discard()` 其他实体导致漏清或并发修改异常，统一延后至 `ServerTickEvent.Post` 集中销毁
- 监听 `EntityJoinLevelEvent`：当从磁盘加载带 `rotation_craft:snowball_orbiter` 标签的展示实体时一律排入待销毁队列（母球仍在飞行时会在下一 tick 重新生成绑定子球，彻底杜绝区块卸载/重进存档残留孤儿或叠双份子球）
- 将 `BallSnowballRoller.TAG` 与 `BallSnowballRoller.OWNER_PREFIX` 纳入 `BallMobAI` 周期性展示实体清扫器，严格校验宿主 `BallProjectile` 存活、未静止且仍在跟踪列表中，作为孤儿清扫兜底

### 验证

- 编译：`C:\mcbuild\07-NeoForge-26.2` 走 Gradle 9.8.0 编译 `BUILD SUCCESSFUL`
- 产物：`[旋转工艺] Rotation_Craft-1.2.2.10.jar`，已部署至游戏 `mods/`、归档区 `dist/` 与 `GitHub/dist/`

## 1.2.2.9 —— 稳定性修复、性能优化、Wiki 同步与三处机制统一（2026-12-03）

### 本版改的

**① 稳定性修复与专服隔离**

- 补全 
eoforge.mods.toml 的 [[accessTransformers]] 声明并清理无用规则，使服务端与客户端正常应用可见性放开配置
- 修复 powerful_crossbow.json 非整数经验值（9.5 -> 9），消除数据包加载警告
- 将客户端专属键鼠输入检测拆入 ClientInputHelper，隔离专服类加载风险
- 全面排查并修复实体物理、苦力怕、闪电与脉动粒子、怪物 AI、球堆收纳、切石机与铁砧、流星锤状态机等边界隐患，保持老存档兼容与既有玩法数值不变

**② 性能优化**

- 优化高频实体与方块扫描、缓存与节流逻辑，降低多球同屏、怪物检索与粒子结算时的主线程开销

**③ 对照 Wiki 的三处机制统一**

- 修复【熔融物烧伤】护甲等级双重叠加（统一由 MoltenBurnApplication.onEffectAdded 结算一次 min(已有等级 + ⌊护甲值 ÷ 10⌋, 4)）
- 为方块侧热量补齐 senseMultiplier()，使球自身、生物、方块三条热量链对称享受【感应 N】倍率
- 为冰球【滚雪球 N】子球词条合并补齐【感应】字段

**④ 文档与 Wiki 同步**

- 全量更新 docs/ 下全部详细资料页（清除 more_balls 旧名、修正过时数值与内部冲突），新增《流星锤》《狗与球》页面，并同步更新 	ools/push-wiki.ps1

### 验证

- 编译：C:\mcbuild\07-NeoForge-26.2 走 Gradle 9.8.0 编译 BUILD SUCCESSFUL
- 产物：[旋转工艺] Rotation_Craft-1.2.2.9.jar，已部署至游戏 mods/、归档区 dist/ 与 GitHub/dist/

## 1.2.2.0 ~ 1.2.2.8 —— 冰球与【滚雪球】/【智慧】发光联动 / 掠夺者口袋（补录，2026-11-27 ~ 2026-11-28）

补录 1.2.1.11 之后尚未记入 CHANGELOG.md 的 1.2.2.x 版本线改动（版本号因新增「冰球 / 【滚雪球】」大类由 1.2.1.x 升至 1.2.2.x）。

### 本阶段改的

**① 新增「冰球」与【滚雪球 4】**（BallBehavior / BallSnowballRoller / ModItems / 完整 3D 与碎片贴图配方）

- 实心球，基础数值：伤害 1、坚固 5、重量 5、弹性 3、蓄力 3、词条【融化 500】【滚雪球 4】
- 掷出后围绕母球旋转生成 4 颗无碰撞随机雪球类子球并留下雪花与雪球粒子，子球伤害与特殊词条（除【融化】外）叠加至母球
- 1.2.2.8（2026-11-28）补修冰球四象限 3D 模型（all3d_ice_q1..4.json）

**② 【智慧】发光目标联动**（BallPhysicsCore）

- 选目标时带发光效果的生物优先级更高（有效距离权重 ×0.5）
- 锁定发光目标期间不消耗次数并进入必中追踪（400 刻硬上限防死追）
- 命中发光目标时一次性消耗全部剩余追踪次数，并将最终伤害乘以剩余次数

**③ 掠夺者口袋与灾厄村民规则**（BallMobAI / ModAttachments）

- 明确卫道士与唤魔者不捡球
- 未带球弹药的掠夺者捡球时存入独立口袋（PILLAGER_POCKET_BALL，上限 1 颗），下一次射弩优先发射口袋里的球；已有球弹药或口袋有球时不再重复捡球

## 1.2.1.11 —— 包名与类名的旧名清理（作者 2026-11-22）

作者原话：「那就一块改了」「那些 id 什么的，之前改名的时候不是从头改过一次吗？为什么会有残留」

### 先说清楚「残留」是什么

改名当时改的是**对外标识**，那部分早就彻底做完了：

| 项目 | 状态 |
|---|---|
| `mod_id` | `rotation_craft`（`RotationCraft.java` L20） |
| 资源命名空间 | `assets/rotation_craft/`、`data/rotation_craft/` |
| 显示名 / jar 名 | `[旋转工艺] Rotation_Craft` |
| 代码里硬编码的 `"more_balls"` 字符串 | **0 处**（全部走 `MOD_ID` 常量） |

**残留的只是 Java 内部标识**：包名 `com.mcmodworkspace.moreballs` 与类名 `MoreBalls*`。
它们跟 `mod_id` 是两回事 —— 包名只是代码组织方式，改了不影响任何游戏内行为。

### 本版改的

**① 包名**

`
com.mcmodworkspace.moreballs          ->  com.mcmodworkspace.rotationcraft
                                         （含 client / compat / entity / mixin / network 全部子包）
`

**② 类名**（4 个 + 全部引用）

| 旧 | 新 |
|---|---|
| `MoreBalls` | `RotationCraft` |
| `MoreBallsClient` | `RotationCraftClient` |
| `MoreBallsClientModBus` | `RotationCraftClientModBus` |
| `MoreBallsJeiPlugin` | `RotationCraftJeiPlugin` |

引用面包括 `RotationCraft.MOD_ID`（100+ 处）、`RotationCraft.LOGGER`、
以及 `@EventBusSubscriber(modid = ...)` 等全部注解。

**③ Mixin 唯一方法名前缀**

历史上混用了两种写法，这次统一：

`
moreballs   ->  rotationcraft
moreBalls   ->  rotationcraft      ← 大小写本来就不一致
`

涉及 `AbstractContainerMenuMixin` / `CrossbowItemMixin` / `InventoryMixin` /
`LocalPlayerMixin` / `ServerPlayerMixin` / `StonecutterMenuMixin` /
`BallCuttingRecipe`。

**④ 配置同步**

- `rotation_craft.mixins.json` 的 `"package"` -> `com.mcmodworkspace.rotationcraft.mixin`
- `gradle.properties` 的 `mod_group_id` -> `com.mcmodworkspace.rotationcraft`
- `neoforge.mods.toml` **不用改**（入口走 `@Mod` 注解 + `` 变量）

### 风险点（改之前逐项确认过）

改包名真正会崩的地方只有三处，都在本版处理了：

1. **`mixins.json` 的 `package`** —— 漏了 Mixin 全部找不到目标，游戏起不来
2. **122 个 .java 的 `package` / `import`** —— 漏一个就编译失败（这个反而容易发现）
3. **`mod_group_id`** —— 只影响 Gradle 的 Maven 坐标，本项目不发布到 Maven

`accesstransformer.cfg` 里没有包名引用，不用动。

### 验证

- 全仓扫描：`src` 下已**彻底没有** `moreballs` / `moreBalls` / `MoreBalls`
- 编译：`BUILD SUCCESSFUL`
- **启动**：无 `Preparing crash report`、无 `Mixin apply ... failed`、
  `[旋转工艺] Rotation_Craft 1.2.1.11 (rotation_craft)` 正常加载到主菜单
- 验证完成后已关闭 Minecraft 与其 cmd 窗口
## 1.2.1.10 —— 坐下的狗也不捡球（作者 2026-11-22）

作者原话：「一起禁」

在 `onWolfTick` 的捡球分支（③）前加了判据：

`java
if (wolf.isOrderedToSit()) {
    return;
}
`

### 有意保留的例外

**① 吐球那条不受限制** —— 狗嘴里叼着球时被命令坐下，它会**先把球交给主人再坐**。
不这样的话球就永远含在嘴里（`DOG_HELD_BALL` 附件一直挂着），既捡不了新的也扔不出来。

### 现在的坐姿判据总表（5 处）

| # | 位置 | 坐着的狗 |
|---|---|---|
| ① | `onWolfTick` 拦截分支 | 不追 |
| ② | `tryStartInterceptChase` | 不追、不给速度 V / 跳跃 buff |
| ③ | `tryIntercept`（模组球命中） | 不拦，正常挨打 |
| ④ | `onIncomingDamage`（原版弹射物命中） | 不拦，正常挨打 |
| ⑤ | `onWolfTick` 捡球分支（本版新增） | 不捡 |

**验证**：编译 BUILD SUCCESSFUL；重启后无崩溃，`[旋转工艺] Rotation_Craft 1.2.1.10` 正常加载到主菜单；
验证完成后已关闭 Minecraft 与其 cmd 窗口。
## 1.2.1.9 —— 坐下的狗不拦截（作者 2026-11-22）

作者原话：「狗在坐下的时候也会拦截，修一下」

### 判据选的是哪个

`TamableAnimal` 里有两个相关方法：

| 方法 | 含义 |
|---|---|
| `isOrderedToSit()` | <b>主人命令它坐下</b>（意图，坐下动画期间就为 true） |
| `isInSittingPose()` | 当前姿势确实是坐着（实际） |

用 **`isOrderedToSit()`** —— 主人让它坐，它就不该动，比等动画播完更符合语义。

### 四个入口全加

| # | 位置 | 作用 |
|---|---|---|
| ① | `onWolfTick` 的拦截分支 | `else if (!wolf.isOrderedToSit() && tryStartInterceptChase(...))` |
| ② | `tryStartInterceptChase` 开头 | 坐着的直接 false ⇒ **不追、也不给速度 V / 跳跃 buff** |
| ③ | `tryIntercept`（模组球命中） | 坐着的返回 false ⇒ 正常挨打 |
| ④ | `onIncomingDamage`（原版弹射物命中） | 坐着的直接 return ⇒ 正常挨打 |

② 是关键：拦截的加速 buff 是**每 tick 给**的，如果坐着的狗还能进这个分支，
会一直挂着速度 V 却原地不动 —— 看着比不拦还怪。

**验证**：编译 BUILD SUCCESSFUL；重启后无崩溃，`[旋转工艺] Rotation_Craft 1.2.1.9` 正常加载到主菜单。
## 1.2.1.8 —— 中键归还原版（作者 2026-11-19）

作者原话：「中键的所有功能都被你静默了？把原版的那些功能放出来，只把这个 mod 的功能静默」

### 中键在原版是干什么的

`java
// AbstractContainerScreen（原版）
if (button == 2) → ClickType.CLONE      // 创造模式：中键复制物品
`

游戏里没开界面时，中键是**选取方块（pick block）**。

### 我漏掉的那一处

`AbstractContainerMenuMixin` 里的 `TIDY_ON_CLICK_ENABLED` **早就按作者 2026-11-02
的要求关掉了**（「中键整理功能静默，留一个接口备用」）。

但 `BallTidyButton` 里有**第二条路**没跟着关：

- `onClientTick` —— KeyMapping 那条（`TIDY_KEY.consumeClick()`）
- `onMouseButton` —— **鼠标事件直拦那条**，命中后 `event.setCanceled(true)`

第二条一旦取消，那次点击**再也到不了原版** ⇒ 背包里中键复制物品的功能就没了。
这就是「中键所有功能都被静默」的来源。

### 改法

新增总开关，与 Mixin 里那个同一语义：

`java
private static final boolean TIDY_ON_MIDDLE_ENABLED = false;
`

两处拦截各自开头加 `if (!TIDY_ON_MIDDLE_ENABLED) return;` ——

- `onClientTick` 直接返回 ⇒ 不 consume，KeyMapping 也不吃这次点击
- `onMouseButton` 直接返回 ⇒ **不 setCanceled**，原版照常收到这次中键

逻辑一条没删，改回 `true` 即恢复。

### 核查

全仓库扫 `button == 2` / `ClickType.CLONE` / `PICKUP_ALL` / `MouseButton.Pre` / `setCanceled`，
除这两处之外，其余 `setCanceled` 全部指向别的功能（苦力怕爆炸、箭矢替换、不死效果、
猪灵引诱、狗拦截），**没有任何一处再碰中键**。

**验证**：编译 BUILD SUCCESSFUL；重启后无崩溃，`[旋转工艺] Rotation_Craft 1.2.1.8` 正常加载到主菜单。
## 1.2.1.7 —— 拦截 CD 期间不做拦截动作（作者 2026-11-19）

作者原话：「在拦截 cd 的时候就不要让狗做出拦截动作了」

**原来其实已经判了一次 CD**：`onWolfTick` 里 `now >= DOG_INTERCEPT_READY_AT` 才进
`tryStartInterceptChase`。所以**追球**这条在 CD 中是停的。

**那为什么还会看到「狗在拦」**：拦截成功时给的那 3 秒速度 V + 跳跃提升 III **会残留**——
CD 是 10 秒、buff 是 3 秒，这 3 秒里狗还在高速跑跳，视觉上就是「CD 中还在拦」。

### 改了三处

1. **CD 期间主动清掉拦截 buff**（新增 `clearInterceptBuff`）——
   只认**等级正好对上**的那一档（速度 V = amplifier 4、跳跃提升 III = amplifier 2），
   所以低血量档给的速度 II（amplifier 1）不会被误删
2. **CD 期间连「站到路线上」都不做** —— `onWolfTick` 改成
   `if (CD 中) { clearInterceptBuff(); } else if (tryStartInterceptChase(...)) { return; }`，
   走 CD 分支时直接落到捡球逻辑
3. **`tryStartInterceptChase` 内部再判一次 CD**（双保险，防将来别处调用绕过外层）

**验证**：编译 BUILD SUCCESSFUL；重启后无崩溃、java 正常到主菜单。
## 1.2.1.6 —— 拦截三项修正（作者 2026-11-19）

### ① 不拦主人自己扔的东西

原来狗会把主人刚甩出去的球当成「飞向主人的威胁」去拦。两处都加了判据：

`java
if (proj.getOwner() == owner) continue;   // tryStartInterceptChase（不要追）
if (ball.getOwner() == owner) return false;   // tryIntercept（真的不拦）
`

### ② 拦截对原版弹射物生效

**实现方式**：挂在 `LivingIncomingDamageEvent` 上，不 Mixin 弹射物。

理由：原版弹射物继承链各不相同（`AbstractArrow` 下有 `Arrow` / `SpectralArrow` /
`ThrownTrident`，火球那边还有 `LargeFireball` / `SmallFireball`），
逐个 Mixin `onHitEntity` 侵入面太大；而伤害事件是官方扩展点、一处覆盖全部，
且**天然就是「已经命中了」那一刻**，正好对应「被击中才算触发拦截」的语义。

**掉落物映射**（`interceptLootFor`）：

| 弹射物 | 拦下后嘴里变成 |
|---|---|
| `SpectralArrow`（光灵箭） | `Items.SPECTRAL_ARROW` |
| `Arrow`（箭） | `Items.ARROW` |
| `Fireball`（烈焰弹 / 大火球 / 小火球） | `Items.FIRE_CHARGE` |

⚠️ **先判 `SpectralArrow` 再判 `Arrow`** —— 两者是兄弟（都 extends `AbstractArrow`），
顺序写反会把光灵箭当成普通箭。

拦截成功：取消伤害 + 叼住掉落物 + 拦截 CD 10 秒 + 捡球 CD 一起重置 + `discard()` 弹射物。

### ③ 拦不住的也会去挡（但正常受伤）

`tryStartInterceptChase` 的扫描对象从 `BallProjectile` 放宽到**所有 `Projectile`** ——
狗对任何飞向主人的弹射物都会按实时预判去挡。

但**能不能真拦住**由两处判据决定：

- **球** → 走 `BallPhysicsCore.onHitEntity`（那边还会置 `interceptedByDog` 沉默命中效果）
- **箭 / 光灵箭 / 烈焰弹** → 走 `LivingIncomingDamageEvent`
- **其余**（三叉戟、潜影贝弹、凋零头……）→ `interceptLootFor` 返回空栈 ⇒ **放行**，
  正常造成伤害、效果不沉默

这正是作者要的「无法被拦截的弹射物狗也会试图挡住，但是会正常造成伤害」。

**验证**：编译 BUILD SUCCESSFUL；重启后无 `Preparing crash report`、无 Mixin 错误、游戏正常到主菜单。
## 1.2.1.5 —— 修「启动失败」（Mixin 跨包访问的两个错）

作者 2026-11-19：「启动失败了」

### 错误一：把 Mixin 模板类当真实类型强转

`
Resolution error: unable to find corresponding type for
com/mcmodworkspace/moreballs/mixin/client/WolfRenderStateMixin
in hierarchy of net/minecraft/client/renderer/entity/WolfRenderer
`

我写的是 `((WolfRenderStateMixin) (Object) state).rotationCraft`。

**Mixin 类在运行时不作为真实类型存在** —— 它只是编译期模板，成员会被织入目标类
（`WolfRenderState`）。所以对它做强转必然解析失败。

**修法**：定义接口 → Mixin 让目标类 `implements` 它 → 调用方强转成**接口**。
新增 `client.DogHeldBallAccess` / `client.WolfHeadAccess` 两个接口。

### 错误二：接口被放进了 Mixin 专有包

`
com.mcmodworkspace.moreballs.mixin.client.WolfHeadAccess is in a defined mixin package
com.mcmodworkspace.moreballs.mixin.* owned by rotation_craft.mixins.json
and cannot be referenced directly
`

`mixins.json` 里的 `package` 是 `com.mcmodworkspace.moreballs.mixin` ——
**那个包是 Mixin 的专有领地，放在里面的类不能被普通代码直接引用**。

**修法**：两个接口从 `mixin/client/` 移到 `client/` 包；三个 Mixin 按需 import。

### 最终结构

| 文件 | 位置 | 作用 |
|---|---|---|
| `DogHeldBallAccess` | `client/` | 接口：读狗嘴里的球 |
| `WolfHeadAccess` | `client/` | 接口：读 `WolfModel.head` |
| `WolfRenderStateMixin` | `mixin/client/` | implements 前者，挂字段 |
| `WolfModelMixin` | `mixin/client/` | implements 后者，暴露 head |
| `WolfRendererMixin` | `mixin/client/` | 每帧填充状态（转接口读） |
| `DogHeldBallLayer` | `client/` | 画出来（转接口读） |

**验证**：编译 BUILD SUCCESSFUL；重启后日志无 `Preparing crash report`、
无 `Mixin apply ... failed`、无 `cannot be referenced directly`，游戏正常到主菜单。
## 1.2.1.3 —— 版本号归位（按四大类规则重编）

作者 2026-11-19：「版本号应该改成 1.2.1.3 了吧，按照规则」

**为什么该动 C 位**：狗（Wolf）的捡球与拦截是**一整套新的行为体系** ——
扫描 → 稀有度排序 → 寻路 → 叼取 → 交付，外加拦截的路线预判与命中判定。
按 `AGENTS.md` 的版本号规则：

| 位 | 触发条件 |
|---|---|
| **C** | **新增一个大类内容**（新物品大类 / 新维度 / **新体系**）✓ 就是这一批 |

所以本批从 `1.2.0.x` 提升到 `1.2.1.x`（B 位不动 —— 这不是玩法大改版，
而是在既有玩法上多了一类生物行为；A 位更不该动）。

**重编结果**（同日三条，均未对外发布过，属更正而非改写历史）：

| 原编号 | 新编号 | 内容 |
|---|---|---|
| 1.2.0.140 | **1.2.1.0** | 狗的捡球 / 拦截首发（含叼球渲染） |
| 1.2.0.141 | **1.2.1.1** | 拦截不再摆到预判点 |
| 1.2.0.142 | **1.2.1.2** | 拦截改为实时预判 |
| —— | **1.2.1.3** | 本版：版本号归位 |

**`mod_version` 已同步为 `1.2.1.3`。**
## 1.2.1.2 —— 狗拦截改为「实时预判」（作者 2026-11-19）

作者原话：「不要追，就实时预判」

**三个版本的演进**（都是为了同一个目标：狗不该被摆来摆去，却又能真的拦到球）：

| 版本 | 做法 | 问题 |
|---|---|---|
| 1.2.0.140 | moveTo(球前方 2 格的固定预判点) | 那个点在半空，狗够不到只能反复起跳/贴墙，**看着像被瞬移过去** |
| 1.2.0.141 | moveTo(球的当前位置) | 变成追尾，球一快就**永远差一步** |
| **1.2.0.142** | **每 tick 重算球的未来位置** | 目标点是移动的，狗按自己的能力跑 |

### 现在的算法

`java
// ① 狗自己的实际水平速度（格/刻）：基础属性 × 速度 V 加成 × 寻路倍率
double baseSpeed = wolf.getAttributeValue(Attributes.MOVEMENT_SPEED);
double speedBuff = 1.0D + 0.2D * (INTERCEPT_SPEED_AMP + 1);   // 速度 V = 每级 +20%
double dogSpeedPerTick = Math.max(0.05D, baseSpeed * speedBuff * INTERCEPT_CHASE_SPEED);

// ② 抵达时长 = 水平距离 / 狗速，封顶 1 秒（免得球在天边时算出荒唐的点）
double ticksToArrive = Math.min(INTERCEPT_MAX_LEAD_TICKS, dist / dogSpeedPerTick);

// ③ 预判点 = 球当前位置 + 球速 × 抵达时长；y 用狗自身高度（可站立）
Vec3 predicted = ballPos.add(ballVel.scale(ticksToArrive));
wolf.getNavigation().moveTo(predicted.x, wolf.getY(), predicted.z, INTERCEPT_CHASE_SPEED);
`

要点：

- **每 tick 重算** —— 不是一次性固定点（那会在空气里），也不是跟着球屁股跑
- **预判时长按狗自己的能力算** —— 手里有速度 V 就跑得快、预判得远，这正是
  作者说的「根据自己的 buff 计算拦截」
- **y 用狗自己的高度** —— 目标点永远落在可站立的地面上，狗不会为了够空中点而乱跳
- **封顶 1 秒**（INTERCEPT_MAX_LEAD_TICKS = 20）—— 距离远时不把点推到天边

起跳逻辑不变：只在水**平 2.5 格内且球比狗高 1 格以上**时跳。

**验证**：编译 BUILD SUCCESSFUL；	eleport 全文件零命中。
## 1.2.1.1 —— 狗拦截不再「摆到预判点」（作者 2026-11-19）

作者原话：「拦截过程中不要让狗瞬移过去，就让狗根据自己的 buff 计算拦截。」

**原来**（1.2.0.140）：

`java
Vec3 spot = ballPos.add(toOwner.scale(2.0D));          // 球前方 2 格的「预判点」
wolf.getNavigation().moveTo(spot.x, spot.y, spot.z, 1.3D);
`

那个预判点**通常在半空中** —— 狗为了够到它只能不停起跳、或者贴墙卡住，
视觉上就像被「瞬移」过去摆在那儿。

**现在**：只把**球的水平位置**当目标，y 用**狗自己的高度**（永远是可站立的）：

`java
wolf.getNavigation().moveTo(ballPos.x, wolf.getY(), ballPos.z, INTERCEPT_CHASE_SPEED);
`

追不追得上完全由狗自己的移动能力决定 —— 它手里有「进入拦截时给的速度 V」，
这才符合「根据 buff 计算拦截」的意思。

**起跳也改成按实际距离判**：只有「水平 2.5 格内 **且** 球比狗高 1 格以上」才跳。
平飞过来的球不需要跳，狗跑过去就能撞上。

新增三个常量：INTERCEPT_CHASE_SPEED = 1.6、INTERCEPT_JUMP_HORIZ = 2.5、
INTERCEPT_JUMP_HEIGHT = 1.0。

**验证**：全文件扫描 	eleport 无命中；moveTo 只剩三处（捡球、叼球回主人、拦截追球），
拦截那处已改为水平定位。
## 1.2.1.0 —— 狗的捡球 / 拦截（作者 2026-11-19 指定）

### 前置审计：接球确实没有「击中效果」

| 路径 | 位置 | 现状 |
|---|---|---|
| 玩家接球 | `BallPhysicsCore` `interact()` | 结算一半伤害 + 音效 + 扣耐久 + 收进手里，**没有任何词条效果** |
| 怪接球 | `BallMobAI.tryCatchBall` | 设主手 + 设 target + `discard()`，**伤害和效果都不结算**（`onHitEntity` 早退） |

命中效果的真实入口是 `BallPhysicsCore.onHitEntity`（【脉冲】在 `onHit` 里走 `RedstonePulse.detonate`）。

### 新增 `DogBallBehavior`（服务端）

**捡球**：扫主人 12 格内的「静止球实体」+「掉落物形态的球」→ 按稀有度取最优 → 寻路过去叼起 → 回主人身边抛给他。CD 从抛出那刻起算。

**稀有度**（`rarityOf`）：普通球读 `profile.rarity()`；**组合球必须单独算**
（`comboProfile` 把它的 rarity 恒设为 0，直接用会让所有组合球都算最稀有）——
读 `combo_sources`，**任一份是 0 则整颗视为 0**，否则取算术平均。

**血量三档**：狼铠短路成 HIGH；MID 只在捡球 CD 期间清掉「不是打我的人」的目标（保留挨打还手）；LOW 清空目标、叼球时挂速度 II。

**拦截**（`tryIntercept`，由 `onHitEntity` 在伤害结算前调用，与 `tryCatchBall` 同一位置）：
成功率按**难度** —— 简单 100% / 普通 90% / 困难 75%。成功时狗不掉血、叼球、拦截 CD 10 秒 + 捡球 CD 一起重置；失败返回 false，球正常打在狗身上。

**加速的位置**（作者 2026-11-19 明确纠正）：3 秒速度 V + 跳跃提升 III 是
**「进入拦截动作」时给**（`tryStartInterceptChase` 选定目标之后），
**不是拦截成功后才给** —— 狗要靠这个加速才追得上球。

### 新增叼球渲染

- `mixin/client/WolfRenderStateMixin` —— 给 `WolfRenderState` 挂 `ItemStackRenderState` 字段
  （原版 `HoldingEntityRenderState` 是一个**类**而不是接口，Mixin 改不了父类）
- `mixin/client/WolfRendererMixin` —— `extractRenderState` TAIL 里填它，
  用的是 `Minecraft.getInstance().getItemModelResolver().updateForLiving(..., GROUND, entity)`
  （原版狐狸那一行的同构写法）
- `mixin/client/WolfModelMixin` —— 暴露 `WolfModel.head`（它是 `protected`，
  而本模组渲染层在别的包）
- `client/DogHeldBallLayer` —— 结构照抄 `FoxHeldItemLayer`，偏移量按狗的吻部调成 `(0, 0.22, -0.55)`

四者都带 `require = 0`，原版改签名时安静跳过。

### 编译期踩到的 26.2 改名（都记在代码注释里）

| 写法 | 26.2 实际 |
|---|---|
| `animal.Wolf` | `animal.wolf.Wolf` |
| `MobEffects.MOVEMENT_SPEED` | `MobEffects.SPEED` |
| `client.model.ModelPart` | `client.model.geom.ModelPart` |
| `EntityType.WOLF` | **`EntityTypes.WOLF`**（复数类） |
| `wolf.hasImpulse` | 字段已移除 |
| `@Shadow EntityRenderer.itemModelResolver` | 影子不到父类字段，改用 `Minecraft.getItemModelResolver()` |
## 1.2.0.137 —— 按作者要求回退 136

**作者 2026-11-18**：「改回上一版吧」

**回退内容**：删除 1.2.0.136 加在 `BallPhysicsCore.ballTickPre()` 里的那句
`if (this.shriekDone && this.returnToOwner && this.homingToOwner()) return;`
（连注释一起），回到 1.2.0.135 的状态。

**保留不动**：1.2.0.135 的线长屏障方案 ——
`BallExtraTraits.shriek()` 里的 `range`（有绳长约束的锤头把射程收到剩余绳长，
球本体仍是 256 格）。作者已确认这个方案可行。

### 当前状态

- 【尖啸】打空气 → 锤头停在线长球面上（屏障）✓ 保留
- 停住之后的回归：**回到 135 的行为**（不再有 136 那条额外入口）

### 验证

- 编译 BUILD SUCCESSFUL
- `shriekDone && this.returnToOwner` 全文件扫描：无残留
- `BallExtraTraits` L349 `double range = SHRIEK_MAX_RANGE` 仍在
## 1.2.0.136 —— 打空气的锤头改为走**同一条**回归代码

**作者 2026-11-18 反馈**：「这个回归和撞地回归感觉上不一样，撞地是正常回归，
打空气回归的时候绳子会抽搐，更像是强制收绳，你确定这两处使用的都是回归代码吗？」
（并确认 135 的线长屏障方案可行）

### 回答：确实不是同一处

| 场景 | 走的路 |
|---|---|
| **撞地** | 锤头脚下有方块 ⇒ 落定判定通过 ⇒ 进落定分支那句 `if (returnToOwner && homingToOwner())` ⇒ `homingToOwner0()`：0.6 起、每刻 +0.09、封顶 4.0，并开 `noPhysics` + `noGravity` 平滑飞行 |
| **打空气（135 之后）** | 尖啸被线长屏障收尾，锤头停在 30 格**半空**，脚下没有方块 ⇒ `hasSupportBelow()` 恒 false ⇒ **永远不落定** ⇒ 落定分支那四个 `homingToOwner()` 调用点**一个都进不去** ⇒ 只剩 `applyRopeConstraint` 在原地反复投影 |

**「绳子抽搐 / 更像强制收绳」就是第二行**：它压根没进回归，是绳子约束在下落与投影之间来回拉扯。

### 修法

`BallPhysicsCore.ballTickPre()`（L1785，紧跟忠诚段之后）补一条入口：

`java
if (this.shriekDone && this.returnToOwner && this.homingToOwner()) {
    return;   // 本 tick 已由回归接管，常规静止处理让路
}
`

尖啸这一趟既然已经收尾（`shriekDone`），就不存在「还没飞完」，直接交给**同一个**
`homingToOwner()` —— 与撞地路径共用全部回归逻辑：加速曲线、穿墙、无重力一模一样。

### 与 132 的关系

132 加过同一行，当时按作者要求删掉了（因为那版同时还在改别的）。
本版重新加回，理由不同：**这次的目标就是让两条路径共用同一处回归代码**，
不再是「另开一条回归捷径」。

### 影响面

`shriekDone` 在没触发尖啸时**恒为 false** ⇒ 潮汐 / 铁球等其余球种完全不受影响。

### 验证

- 编译 BUILD SUCCESSFUL
- 回读确认入口在 `BallPhysicsCore` L1785
## 1.2.0.135 —— 【尖啸】在线长上限处立「一次性屏障」

**作者 2026-11-18 报**：「还是打空气回归会慢。要不然这样，【尖啸】触发的时候在线长上限处
先生成一个屏障，让锤头可以撞到屏障后正常回归，屏障在接受一次撞击后立即消失。」

### 根因（打空气为什么和撞墙不一样）

`BallExtraTraits.shriek()` 的射线每段射 `SHRIEK_MAX_RANGE = 256` 格：

- **撞到方块**：`level.clip` 命中，落点就在墙面上（通常远小于 30 格）⇒ 锤头停在近处 ⇒ 回归正常
- **打空气**：`clip` 返回 MISS，`end = to`（**256 格外**）⇒ 循环末尾
  `shriekLand(lastPoint, null)` 把锤头**直接钉在那儿** ⇒ 线长判定被越过 ⇒
  全靠绳子把它从 256 格拽回 30 格球面 ⇒ 就是「回归非常慢」

### 修法：把线长上限当成一道一次性屏障

`shriek()` 里新增局部量 `range`：

`java
double range = SHRIEK_MAX_RANGE;
if (ball instanceof com.mcmodworkspace.moreballs.entity.FlailHeadEntity ropeHead) {
    double rope = Math.max(1.0D, ropeHead.maxRopeLength());
    double used = owner != null
            ? owner.getEyePosition().distanceTo(from)
            : from.distanceTo(ball.position());
    range = Math.max(0.0D, Math.min(range, rope - used));
}
`

量的是**剩余绳长**（`线长 - 已用`），不是固定 30 —— 出手点本身就在主人前方几格，
固定 30 会落到 35 格上，照样超线长。

射程与「总射程用完」两处都改用 `range`：

`java
Vec3 to = cursor.add(dir.scale(range));                 // 每段射程
if (bounce >= maxBounces || cursor.distanceTo(from) >= range) break;
`

### 为什么这就是「屏障」

- 屏障的语义 = **锤头飞不出这个球面**，射线走到那儿就收尾
- 屏障只活这一趟：`range` 是本次调用里的局部量，**算完即弃**，
  不需要往世界里生成任何实体，也就没有「撞完要清掉」的收尾问题
- 撞击照常结算：`shriekSegment` 的 `miss` 参数在方法体里**根本没用到**
  （只决定调用方要不要继续走下一段），所以落点音效 / 音爆 / 范围伤害都照旧

### 影响面

- **球本体（回响球，没有绳子）**：`instanceof FlailHeadEntity` 不进，
  `range` 仍是 256 ⇒ **行为一个字节没变**
- **流星锤锤头**：射程收紧到剩余绳长 ⇒ 打空气也停在 30 格内 ⇒ 回归正常
- **带回响组件的组合球做的锤头**：同样是 `FlailHeadEntity`，同样生效

### 验证

- 编译 BUILD SUCCESSFUL
- 回读确认：`owner` 在 L320 声明、`range` 在 L349 使用（顺序正确）；
  两处射程判断都已改用 `range`
## 1.2.0.134 —— 【尖啸】锤头的判定线长放宽到 40（实际仍停在 30）

**作者 2026-11-18 报的现象**：「回响流星锤的线长限制确认一下，是不是经常没有正确的停在
30 格而是更远的距离，导致回归代码出现 bug。」

### 确认：线长确实会被尖啸绕过

`BallExtraTraits` 里：

- `SHRIEK_MAX_RANGE = 256.0D`（尖啸射线的距离上限，作者 2026-10-16 指定）
- `shriek()` 是「把整条轨迹算完、**球直接停到落点**」

所以锤头一触发尖啸，位置**直接跳到最多 256 格外的落点**，`lineLength()` 远远越过 30。
之后绳子约束又把它拉回 30 格球面上 —— 于是「刚过 30 判一次 → 拉回来 → 下一 tick 又 30.x」
反复触发，线长上限与回归的时序就错乱了。

1.2.0.130 的诊断日志也印证过：`tick=40 line=30.20/30.00 dist=28.31` ——
记录到的线长确实超过 30。

### 修法（按作者方案）

`FlailHeadEntity`：

- 新增常量 `SHRIEK_SNAP_THRESHOLD = 40.0D`
- 新增字段 `private double snapThreshold = -1.0D;`（首次 `tickFlying` 时按 profile 定值）
- 线长弹回判定从 `this.lineLength() >= this.maxRopeLength`
  改成 `this.lineLength() >= this.snapThreshold`
- `snapThreshold` 的取值：`profile().hasFlag(FLAG_SHRIEK)` ⇒ **40**，否则 ⇒ `this.maxRopeLength`（30）

### 「隐藏 40 / 实际 30」是怎么保证的

| 项 | 值 | 说明 |
|---|---|---|
| 判定阈值 `snapThreshold` | 尖啸球 **40** | 留余量，避免 30.x 反复触发 |
| 实际约束 `maxRopeLength` | **30**（未改动） | 球面半径、收线、`ropeLimit` 全走它 |
| 物品面板「线长」 | **30** | `FlailItem` L366-367 用的是 `MAX_LINE_LENGTH` 常量，没动 |

所以：**玩家看到的数字是 30，锤头真正停下的位置也是 30**，只有内部「什么时候算到顶」
这一条判断放宽到了 40。

### 验证

- 编译 BUILD SUCCESSFUL
- 回读确认：`snapThreshold` 在 L206（字段）/ L955-956（定值）/ L960（判定）；
  `maxRopeLength` 仍在 L175 且值未变；`FlailItem` 的 tooltip 仍读 `MAX_LINE_LENGTH`
## 1.2.0.133 —— 只保留「让等待失效」这一条（作者 2026-11-18 更正）

作者原话：「不是让你改回归逻辑，是改成【尖啸】会让落地后的等待这一条失效，
不需要添加额外功能的代码。」

**132 里多做了一件**：在 `ballTickPre()` 加了一个「到达尽头就直接起回归」的入口
（`if (shriekDone && returnToOwner && homingToOwner()) return;`）—— 那等于**改了回归的启动条件**，
属于额外功能。**本版删除**。

**现在只剩一处改动**，`BallPhysicsCore.homingToOwner0()` L4134：

`java
if (!this.shriekDone && ++this.homingDelayTicks < HOMING_DELAY_TICKS) {
    return false;
}
`

原来是无条件 `++homingDelayTicks < HOMING_DELAY_TICKS`。加一个 `!this.shriekDone` 之后：

- **触发过尖啸的球**（回响球 / 带回响组件的组合球）：`shriekDone == true` ⇒ 短路 ⇒
  **落地后不再等那 0.5 秒**，落定即起飞
- **其余球种**：`shriekDone` 恒为 false ⇒ 判定与原来完全一致，**一个字节没变**

回归的启动条件（落定）没有动 —— 尖啸球照样要落地落定才回家，只是不再额外等 0.5 秒。

### 验证

- 编译 BUILD SUCCESSFUL
- 全仓库扫描 `shriekDone`：除本处外全是原有代码（L1539 / L1561 / L1620 / L3104 / L1617 注释）
- `FlailHeadEntity` 已无 `homingToOwner()` 调用（129/131 那段回退干净）
## 1.2.0.132 —— 回退 129/131 的做法，改由【尖啸】词条处理（作者 2026-11-18 指定）

### 回退

**删掉 1.2.0.129 / 131 加在 `FlailHeadEntity.tickFlying()` 里的那段**：

`java
// 已删除
if (this.stage() == Stage.FLYING && this.autoRetrieveWanted()
        && this.lineLength() >= this.maxRopeLength
        && this.homingToOwner()) { return; }
`

那段是「锤头一到线长就走回归」，判据挂在**锤头**上，会连带影响所有带自动回收词条的锤头。

### 新做法：给【尖啸】加一个隐藏效果

作者原话：「给【尖啸】词条添加一个隐藏效果，即不受等待一秒后开始回归的判定，
而是到达尽头就开始回归，这样不管是回响球还是带有回响组件的组合球触发了尖啸
都可以避免这个 bug。」

判据改到**词条**上（`shriekDone`），两处改动都在 `BallPhysicsCore`：

**① `ballTickPre()`（L1780）—— 到达尽头就直接起回归，不经过落定分支**

`java
if (this.shriekDone && this.returnToOwner && this.homingToOwner()) {
    return;
}
`

回归原来的四个启动点全在落定判定之后，而落定要求「速度 < 0.03 + 脚下有支撑」。
锤头被绳子吊着时 `hasSupportBelow()` 恒为 false，永远进不去 —— 这就是「均匀地慢」的根。
尖啸这一趟既然已经打完（`shriekDone`），就不存在「继续飞完」这回事，直接交给回归。

**② `homingToOwner0()`（L4160）—— 跳过 `HOMING_DELAY_TICKS` 的 0.5 秒等待**

`java
if (!this.shriekDone && ++this.homingDelayTicks < HOMING_DELAY_TICKS) {
    return false;
}
`

原判定是「落地后等 0.5 秒再起飞」，尖啸球这时已经停在落点上了，再拖一下手感就是「迟迟不走」。

### 影响面

`shriekDone` 在没触发尖啸时**恒为 false**，所以：

- 潮汐球、铁球等**不带【尖啸】的球种**：两个判据都短路，**行为一个字节没变**
- **回响球**：触发尖啸后到达尽头即回归
- **带回响组件的组合球**：判据在词条上（`profile.hasFlag(FLAG_SHRIEK)`），组合同样生效

### 验证

- 编译 BUILD SUCCESSFUL
- 修复后遍历确认：`FlailHeadEntity` 已无 `homingToOwner` 调用（回退干净）；
  两处新判据分别在 `BallPhysicsCore` L1780 / L4160；无诊断日志残留
## 1.2.0.131 —— 回响流星锤回收修复（实测验证通过）

**1.2.0.130 是带诊断日志的验证版**（[flail-diag]，只在服务端每 10 刻打一行），
本版把它删干净，逻辑与 130 完全一致。

**实测数据**（1.2.0.130，回响流星锤投出后松手）：

`
tick=30  stage=FLYING retrieving=false line=1.61/30.00  dist=31.00 speed=0.000 noGravity=false
tick=40  stage=FLYING retrieving=false line=30.20/30.00 dist=28.31 speed=0.780 noGravity=true
tick=50  stage=FLYING retrieving=false line=19.25/30.00 dist=16.47 speed=1.680 noGravity=true
`

- 	ick=40 时 line=30.20 ≥ maxRopeLength(30.00) → 1.2.0.129 加的判断触发 → 回归接管
  （
oGravity=true 是 homingToOwner0 的特征）
- 距离 31.00 → 28.31 → 16.47，速度 0 → 0.78 → 1.68（ .6 + homingTicks × 0.09 的加速曲线）
- 10 刻走了 11.84 格 = **1.18 格/刻**，原来是 SNAP_BACK_SPEED 的 0.35 格/刻，**快 3.4 倍**

**修复内容**（FlailHeadEntity.tickFlying()，utoRetrieveWanted() 置位之后）：

`java
if (this.stage() == Stage.FLYING && this.autoRetrieveWanted()
        && this.lineLength() >= this.maxRopeLength
        && this.homingToOwner()) {
    return;
}
`

**根因回顾**：球的回归只在落定分支启动（BallPhysicsCore L2050/2064/2108/2114 四处，
全在 hasSupportBelow() 判定之后），而锤头被绳子吊着时 hasSupportBelow() 恒为 false，
永远不落定 ⇒ 回归一次都不启动，只剩 SNAP_BACK_SPEED = 0.35 格/刻的飘。
回响 weight=0 初速 14，弹回后在空中飘得最久，所以只有它明显；
潮汐 weight=6 很快落地落定，回归正常。

**遗留**：本次只覆盖「超出线长」这一条路径。若锤头在 30 格**以内**悬空（不落地）时
仍然慢，说明还有第二条路径 —— 届时加回 [flail-diag] 日志按同样方法定位。
## 1.2.0.129 —— 回响流星锤回收「均匀地慢」修复

**现象**（作者 2026-11-13）：「回响流星锤的回收有变慢了，这次是很均匀的慢，不是一顿一顿的；潮汐流星锤的正常。」
补充：「松手以后锤头自己飘回来，很慢」「有时正常有时很慢」「之前很快」。

**根因**：球的「回归」（homingToOwner0）**只在落定分支里启动** ——
BallPhysicsCore 里 if (returnToOwner && homingToOwner()) 一共四处
（L2050 / L2064 / L2108 / L2114），全都在落定判定之后，而落定要求
`hasSupportBelow()`（脚下有方块）**且**速度低于阈值。

锤头是被绳子吊着的：到达线长上限（30 格）时只拿到 SNAP_BACK_SPEED（0.35 格/刻）
的初速，之后**一直在空中飘** —— hasSupportBelow() 恒为 false，**永远不落定**，
于是回归一次都不会启动，全程只剩 0.35 格/刻（= 7 格/秒），表现为「均匀地慢」。

**为什么只有回响受影响**：它 weight = 0，withWeight 把初速度抬到 14
（`BASE_LAUNCH_SPEED - (0 - 4)`），弹回后在空中飘得更久、更难落地；
潮汐 weight = 6 初速 8，很快砸到地上落定，回归正常启动。
这也解释了「有时正常有时很慢」—— 只要锤头恰好落地了，回归就正常。

**修法**：锤头本来就有绳子约束，不需要靠「落地」判断该不该回家 ——
**绳子绷紧（到达线长）就是「该回家了」**。在 `tickFlying()` 里
（`autoRetrieveWanted()` 置位之后）加一段：

`java
if (this.stage() == Stage.FLYING && this.autoRetrieveWanted()
        && this.lineLength() >= this.maxRopeLength
        && this.homingToOwner()) {
    return;
}
`

交给回归接管后速度是 0.6 起、每刻 +0.09、封顶 4.0 格/刻，比 0.35 的飘快一个量级。

**遍历过的链路**（改前 / 改后都读过全文）：
	ickReturning（L1103-1193）、ecoverSpeed（30 / weight）、
profileOf / allOf、homingToOwner0（L4053-4180）、homingToOwner 四个调用点、
utoRetrieveWanted、线长弹回（L927-946）、SNAP_BACK_SPEED、
isShriekFlying / effectiveSpeed（确认它们**不**参与移动判定）。

**修复后遍历抓到一处编译错误**：eturnToOwner 是 BallPhysicsCore 的 private 字段，
子类访问不到 —— 改用本类的 utoRetrieveWanted()。编译已通过。

**待作者实测确认**：本次只改了「超出线长」这一条路径。若松手后（未到线长）仍然慢，
说明还有另一条路径，需要加日志观测 stage / isRetrieving / homingBack / homingTicks。
## 1.2.0.128 —— 移除组合球诊断日志（验证完成后的清理）

- 删除 1.2.0.127 加在 `BallComboRecipe.Vertical/Square.matches()` 开头的两行 INFO 诊断日志。
- **组合球真实合成验证通过**（1.2.0.127 上实测）：
  - `Square.matches` 收到 `w=2 h=2 size=4`，四格均为带 `fragment_source` 的 `ball_quarter` → 匹配
  - 结果格产出四色组合球（木 / 圆石 / 铁 / 金），`combo_slot_3 = 2` 与左下格来源一致
  - 玩家背包确认为 1 个 `rotation_craft:combo_ball`
- 同时确认的设计事实：
  - `CraftingInput.ofPositioned` **按非空包围盒裁剪**（1 格 → 1×1，横排 2 格 → 2×1，四格 → 2×2），
    所以 `Vertical`（要求 1×2 竖排）与 `Square`（要求 2×2）的条件都是可满足的
  - `RecipeMap.getRecipesFor` 在 `container.isEmpty()` 时直接返回空流 —— **合成格空着时 matches 不会被调用**
  - 绕开 GUI 操作的办法：`/item replace entity @s player.crafting.0..3 with ...`
## 1.2.0.127 —— 组合球配方诊断（仅日志，无逻辑改动）

- 在 `BallComboRecipe.Vertical.matches()` / `Square.matches()` 开头各加一行 **INFO** 级诊断日志，
  打印 `width` / `height` / `size` / 首格物品。
- 目的：确认 26.2 的 `CustomRecipe.matches()` 在玩家 2×2 合成格上**是否被调用**，
  以及 `CraftingInput` 裁边后的真实尺寸（`ofPositioned` 会按非空包围盒裁剪）。
- 已验证事实：配方确实在 `RecipeManager` 里（`[ball][JEI] isHandled(...) -> true`）、
  `getType()` 返回 `RecipeType.CRAFTING`、`/recipe give` 能识别、`fragment_source` 组件写入正常。
- **无逻辑改动**，诊断完可整段删除。


### 1.2.0.125 ~ 1.2.0.126 · 修「装填不扣球」的刷球漏洞

**现象**（作者 2026-11-13 实测）：主手弩 + 副手收纳袋，轮盘选过弹后装填能成功，但**袋里的球一颗不少** —— 装几次就白拿几颗。

**根因**（`BallPouchItem.takeOneFromSlot`）：散球分支写的是

```java
segment.remove(index);
return slot;      // slot 可能是一叠（count = 20）
```

**整格拿走了**。袋里是「一格 20 颗」时，这一行等于一次交出 20 颗：袋子瞬间清空、副手拿到一叠，弩装填只消耗其中 1 颗，剩下的又被还袋逻辑收回去 —— 所以数字看起来没变。

球堆分支早在 2026-10-15 就改成了「掏一颗、壳留剩」，**散球这一支漏了同样的处理**。

**改法**：散球也只取一颗，剩下的留在原格（空了才清掉那一格）。

**实测证据**（诊断日志）：

```
修复前：[借球] 候选袋球数 20 -> 0
修复后：[借球] 候选袋球数 20 -> 19，取到=木球
       [借球] 写回stash后：stash里球数=19，countOf=19
       [还袋] 副手此刻=wooden_ball x1（isBall=true）
       [还袋] 取出袋子，球数=20，副手现在=空
       [还袋] 袋子已放回副手
```

**说明一点**：创造模式下原版**不消耗弹药**，所以装填完袋里会回到 20 —— 那是原版行为，不是本模组的 bug。

**顺带加的诊断日志**（`[ball][借球]` / `[ball][还袋]`）：把「取球前后袋里几颗、副手拿着什么、写回 stash 后多少」逐项打出来。这次定位靠的就是它们——之前几轮全靠猜，绕了很多弯路。

### 1.2.0.124 · 副手收纳袋也能装填（作者 2026-11-12 指定）

**现象**：主手弩 + 副手收纳袋时，长按 R 有轮盘，但右键装不上弹，也看不到弹药槽。

**根因**（`BallAmmoAutoLoader`）：

1. 「副手拿非球物品就不碰」那条护栏本意是保护火把 / 盾牌，**把收纳袋也一起挡了** ——
   还没走到从袋里抽球那一步就 return；
2. 而原版 `CrossbowItem.tryLoadProjectiles` 只认**手持的球**，副手拎着袋子时什么都找不到，
   装填根本起不来。这恰好是作者最自然的用法。

**改法**（照作者指定的流程）：

- `ModAttachments` 新增隐藏槽 `POUCH_STASH` —— **只放收纳袋、只能经由装填这一条路径进出**，
  玩家没有任何别的办法往里塞东西
- 蓄力开始的那一刻：袋子挪进隐藏槽 → 从袋里抽一颗选中种类的球顶上副手 →
  原版装填照常跑完（上膛动画、贴图、音效全走原版）
- 装填结束（球已进膛）或蓄力中断（松手）：**先把副手剩的球收回袋子，再把袋子换回副手**
  （顺序不能反 —— `unstashPouch` 会立刻清空隐藏槽，先取袋子的话球会落进背包而不是袋子）
- 抽不到球时**整段回滚**，袋子原样放回，绝不出现「袋子挪走了、球也没拿到」两头空
- `BallPouchHelper.allPouchStacks` 把隐藏槽的袋子也算进去 ——
  否则装填期间「袋里还剩多少」这类统计会漏掉整整一个袋子
- 玩家登出时把袋子还回副手 —— 否则装填中途退出会让袋子**永久卡在隐藏槽**里，
  下次登录背包找不到、副手也是空的

**注**：轮盘里选过弹药仍是前提。没选弹时副手不会被自动填充，`BallPouchHud` 也整块不画 ——
这是原有设计，不是缺陷。

### 组合球数值回调 · 弩外观重写 · JEI 插件（0.3.3.50 ~ 0.3.3.53）

**① 组合球数值全部回调到上一版**（作者要求）

把 0.3.3.48 改过的三处合成规则原样退回：基础数值（伤害/重量/弹跳/蓄力/不精确度）取**算术平均**；
阈值类（融化/引雷/磁吸）在 `Fragment.plus()` 里**直接相加**；【变形】按**第一份有值的来源**决定。
同时删掉了那轮新加的 `averageThresholds()`。

**② 弩上的组合球外观：两轮重写，最后定位到「事件挂错总线」**

重写过程中排掉一串问题，记录在此以免重蹈：

```java
// 反编译 NeoForge：
public class RegisterSpecialModelRendererEvent extends Event implements IModBusEvent {
    // "This event is fired on the mod event bus"
}
```

- **注册挂在了 `@EventBusSubscriber`（GAME 总线）** → 事件从不触发 → `bake()` 不被调用 →
  **模型是空的，整把弩消失，而且日志里一条报错都没有**。改为在入口类
  `modEventBus.addListener(...)`。**这类「静默空白」只能靠日志埋点定位，不能靠猜。**
- **`base` 模型不参与渲染** —— `SpecialModelWrapper` 只用它提供 display 变换与纹理依赖
  （`resolver.markDependency(this.base)`），几何必须由渲染器自己画。
- **坐标空间是 0..16**（照原版 `ItemModelGenerator` 的 `from=(0,0,7.5)` / `to=(16,16,8.5)`），
  而 `submitCustomGeometry` 的 pose **不带物品缩放** → 必须自己 `scale(1/16)`。
  写成 `0..1` 会小到看不见，写成 `0..16` 不缩放会变成几百倍大的巨物。
- **贴图管线要用 `RenderTypes.itemCutout`**（原版 `ItemFeatureRenderer` 走 `ITEM_CUTOUT`），
  用实体管线 `entityCutout` 画物品会明显偏暗。
- **组件读取要能回退**：四个 `combo_slot_N` 是派生物，`ensureComboSlots` 只在物品待在背包里时补，
  **装在弩上就不会触发** —— 渲染层改为读不到就从 `combo_sources` 现算。
- **空象限用 -1 表示**：二合一球的 `slot3/slot4` 是刻意移除的，原来「遇 null 就整体返回 null」
  会让二合一球永远只画底图。

**③ JEI 不显示组合球配方：缺「配方扩展」**

反编译 JEI 的筛选逻辑，答案只有一行：

```java
// mezz.jei.library.plugins.vanilla.crafting.CraftingRecipeCategory
public boolean isHandled(RecipeHolder<CraftingRecipe> recipe) {
    return this.extendableHelper.getOptionalRecipeExtension(recipe).isPresent();
}
```

**JEI 只显示「注册过扩展」的配方类。** 原版 `ShapedRecipe` 自带扩展，自定义配方不自带 →
被整个丢掉 → 表现是「点上去点不动、跟没配方一样」。

新增 `compat/MoreBallsJeiPlugin.java`，照 JEI 官方做法实现 `IModPlugin`：

```java
registration.getCraftingCategory().addExtension(
        BallComboRecipe.Vertical.class, comboExtension(1, 2, ModItems.EXAMPLE_HALF.get()));
registration.getCraftingCategory().addExtension(
        BallComboRecipe.Square.class,   comboExtension(2, 2, ModItems.EXAMPLE_QUARTER.get()));
```

只依赖 JEI 的 API（`compileOnly`），靠 `@JeiPlugin` 注解被发现 —— **没装 JEI 时这个类不会被加载**。

**④ README 精简**

拆出「AI 提示」「作者的话」两块，其下加项目简介；其余章节压缩表达、合并许可与声明一节。
### 首测修复续 · 【变形】改造与自动装填失效（作者实测反馈）

**① 自动装填「几乎完全失效」—— 一个 `Integer.MAX_VALUE` 初始化陷阱**

```java
int bestLeft = Integer.MAX_VALUE;        // 初始值
int left = remainingToughness(slot);     // 满耐久 → 也是 Integer.MAX_VALUE
if (left < bestLeft) { ... }             // MAX < MAX 恒为 false！
```

满耐久的球返回 `Integer.MAX_VALUE`，正好等于初始值，于是**一颗都选不中**。
而「袋里全是满耐久的球」正是最常见的情况，所以看起来整个功能都坏了。
判据改成 `best < 0 || left < bestLeft`。

> **这一条是我自己引入的**：上一版这个函数读的是原版 `DataComponents.DAMAGE`
> （球的耐久根本不在那儿，永远读到 `null`），所有球都成了 `MAX_VALUE - 1`，
> **歪打正着地低于初始值**，反而能取到第一颗。我把它「修对」成读 `TOUGHNESS_LEFT` 之后，
> 隐藏的初始化缺陷才暴露出来。**修对一个 bug 时，要想到它之前「能跑」是靠什么歪打正着的。**

**② 副手替换条件太宽**

`sameKind(offhand, wanted)` 只判断「同种」，副手拿着满耐久球时直接返回，
袋里那颗刚回收、用过的同类球永远轮不上。补上耐久比较：
副手那颗**不比袋里最旧的那颗更差**时才跳过。

**③ 取球判据同样按 item 比**（`BallAmmo` 里找更旧那颗时）——
组合球全是同一个 item，会误判同种。改用 `sameKind`。

**④ 多重射击的附属弹不再变形** —— 它连掉落都没有，变方块更奇怪。

**⑤ 组合球掉落改为「等权重随机取一份」** —— 先随机挑一个来源，只跑那一个的掉落表。
「铁-金球」碎了要么按铁球掉、要么按金球掉，不会两边都掉。

**⑥ 【变形】改为随机变成自身材质之一**

| 球 | 候选方块 |
|---|---|
| 金球 | 金块（单材质） |
| 木-金-圆石-铁球 | 木板 / 金块 / 圆石 / 铁块 四选一 |

放不下时同样随机退化成对应方块的物品形式。新增 `BallMorph` 负责候选推算 ——
`BallProfile.morphBlock` 只能存一个方块，所以它的职责收敛成「表示有变形特质」。

文本按作者指定：常显 `【变形】变得好方……`，Shift 展开
`耐久耗尽后，将随机变为自身材质对应的方块。`

**⑦ 【熔融】词条里的药水效果带颜色了**

原来是 lang 里写死的纯文本。改成引用药水效果自己的名字，
于是按原版规则上色（有害=红、有益=蓝）—— 「熔融物烧伤」是
`MobEffectCategory.HARMFUL`，会以**红色**显示。

**⑧ 分页文本的占位符写错了**

`"第 %1s / %2s 页"` 少了 `$`，MC 解析时把 `%1` 当参数索引、后面的 `s` 丢掉，
显示成乱码似的数字。改成 `%1$s / %2$s`，并全库扫了一遍没有同类写错。

## [2.8.0] - 2026-10-08

### 重构 · 热量系统

作者一次提了六点，全部落地。

**① 修好一处半成品改动**（上一轮改到一半，编译不过）：
`SCALDING_HEAT` 常量与 `scaldPlayersStandingOnHotBlocks` 方法都补上了。

**② 金属块也算「金属矿物」** —— `#more_balls:metal_ores` 从 3 项扩到 **14 项**：

```
粗铁块 / 粗铜块 / 粗金块
铁块 / 金块 / 下界合金块
铜块 + 氧化铜 3 档 + 涂蜡铜块 4 种
```

> **顺带修了一个真 bug**：原版**粗矿块根本没有熔炼配方**
> （`raw_iron_block.json` 是 crafting_shapeless 拆成 9 个粗矿，不是 smelting），
> 而原来的判据是「熔炼产物名含 ingot」—— 于是**粗矿块完全认不出来**（作者 2026-10-08 报的）。
> 现在判据放宽成「产物是**锭 或 金属储存块**」，再加上显式标签兜底。

**③ 生物热量上限 200 + 熔融物烧伤**

热量顶到 200 就不再涨；若身上**穿着金属盔甲**（四护甲位 + 主副手，每件算 1），
**每 20 刻续一次「熔融物烧伤」** —— 相当于把自己的盔甲烤成了烙铁。光着身子不中招。

> 实现上有个坑：满热判定必须放在「刚被加热就 return」那条**之前**，
> 否则正被球烤着的生物永远走不到那里 —— 而满热恰恰只在被烤时成立。

**④ 热量叠加改为双向**

原来只有「球烤生物」这一半。现在**球自己也会从旁边的生物积热**，
速度与生物侧完全一致（`countMetalEquipment(living)`，每件金属装备 1 点/刻）。
所以一身铁甲的玩家贴着一颗空心铜球走，球的热量也会蹭蹭往上涨。

**⑤ 非金属方块被加热时不会被破坏**

结算时区分两类：

- **金属矿 / 粗矿块** → 攒够阈值**被烤熟破坏**（照旧）
- **其它方块**（如果因任何原因带上了热量）→ 到 200 封顶，**只冒火、踩上去烫脚，方块本身不消失**

> ⚠️ **这里我一开始理解反了**：作者说明的是「除矿和矿块外的其它方块，[被加热时]阈值 200、
> 到顶冒粒子、不被破坏」，我把前提读成了「其它方块也要被加热」，
> 于是加了一套「球周围 2 格内的普通方块一律升温」的逻辑 ——
> 实测表现是**扔一颗铜球，周围 3×3 的地面全被烤热**（作者 2026-10-08 报的）。
> 那套逻辑已经**整个删除**，现在会被加热的方块只有金属矿 / 粗矿块 / 金属块。
> 保留的只是「非金属即便被加热也不会被破坏」这条安全兜底。

**⑥ 方块粒子门槛改成绝对热量 50**

原先是 `ratio > 0.5`（= 200 × 0.5 = **100 点**），作者要求的是**绝对 50 点**。
现在：热量 < 50 冒烟、≥ 50 冒火焰。

**⑦ 热量积累效率（作者 2026-10-08 追加）**

修掉一个历史遗留问题：**停在地上的【感应】球也会一直积热**。

做法是给热量叠加加一个效率系数：

```
实际增量 = 基础增量 × (当前速度 / 自身初速度)
```

- **停住 → 速度为 0 → 效率 0 → 不再凭空积热**
- 飞得越快积得越快，扔出去那一下增量最大
- 初速度取球自己的 `profile.velocity()`，所以慢球与快球各自以「自己扔出去时的速度」为基准
- **四个入口（球自身 / 金属矿 / 普通方块 / 生物）全部走同一个 `heatEfficiency()`** ——
  这是「所有热量的叠加都是双向的、且两侧同速」这条要求的实现保障

> ⚠️ 顺带把 `BallProjectile.heat` 从 `int` 改成了 **`float`**：
> 慢速飞行时每刻增量可能远小于 1，用 int 会被截成 0 ——
> 表现就是「球慢下来之后完全不再积热」，等于把效率这个功能整个抹掉。

**⑧ 碰撞箱改成球的外接正方体**

球的贴图是 16×16，圆体占 x2..13 / y2..13 共 **12 像素 = 0.75 格**。
判定盒原来是 `0.25 × 0.25`（照抄原版雪球），和外观明显不符；
现在两个实体类型（`more_balls:ball` 与 `more_balls:ball_ender_pearl`）都改成 **`0.75 × 0.75`**。
### 热量系统现状（三层）

| 层 | 存储 | 上限/阈值 | 出口 |
|---|---|---|---|
| **球自身** | 实体字段（不进 NBT） | 融化 200 / 引雷 300 / 熔融 1000 | 自化、放电、烫别人 |
| **方块** | SavedData（进存档） | 矿物 200（粗矿块 1600）/ 普通方块 200 封顶 | 矿物被烤熟破坏；普通方块冒火烫脚 |
| **生物** | 实体 attachment | 着火 100 / 上限 200 | 着火；满热且穿金属甲 → 熔融物烧伤 |
## [2.7.0] - 2026-10-08

### 新增 · 成就系统（14 个）

**根成就「玩个球啊」**（木球图标 / 「你怎么不方啊」）—— 拿到第一颗球就解锁，
同时打开本模组的成就页。

| 成就 | 层级 | 条件 | 图标 |
|---|---|---|---|
| 玩个球啊 | 根 | 获得第一颗球 | 木球 |
| 有点石粒 | 1 | 第一次获得碎石 | 碎石 |
| 你奢侈，有钱，会享受！ | 1 | 第一次用铁块合成铁球 | 铁块 |
| 对不起……你在听吗？ | 1 | 金球砸中猪灵并用**同一只**猪灵触发交易 | 金锭 |
| 这真的科学吗？ | 1 | 首次用热量系统把矿物烤熟 | 烈焰粉 |
| 谁**掺石子了？ | 1 | 被任意雪球类球打掉血 | 雪球 |
| 进不去，怎么想都进不去吧！ | 1 | 首次把球装到弩上 | 弩 |
| 身轻如燕 | 2 | 首次为弩附魔【轻盈】（前置=进不去） | 羽毛 |
| 它怎么回来的？ | 2 | 用附魔空气动力球的弩打出并回收（前置=进不去） | 铁球 |
| 三军听令！ | 3 | 用多重射击首次打出球（前置=进不去） | 光灵箭 |
| **自刎归天！** | 3 | **被自己回收的球砸死**（前置=它怎么回来的）**传奇** | 骷髅头 |
| 受过高等教育的球 | 1 | 首次触发【智慧】 | 紫水晶球 |
| 你咋也有？ | 1 | 被怪物用球击中 | 圆石球 |
| 排列组合 | 1 | 第一次做出组合球 | 组合球 |

**两种触发策略**：能用原版表达的（获得物品、合成指定配方）走 `inventory_changed` /
`recipe_crafted`；其余走 `minecraft:impossible` + 代码里调 `ModAdvancements.award`。

**几个值得一提的判定点**

- **「它怎么回来的？」与「自刎归天！」共用同一个判定点** —— 作者指定的「回收受伤时」。
  受伤返回 true 就发前者，`!victim.isAlive()` 再发后者，两个成就的标准因此天然一致。
- **「你咋也有？」与「谁**掺石子了？」都要求真的掉血** —— `hurtServer` 返回 true 才算，
  被无敌帧挡住、被盾牌挡下这类情况不发。
- **「进不去」与「身轻如燕」用周期巡查而不是事件**（`BallAchievementWatcher`，每 20 刻）：
  装弹有多条路（手动上膛 / 自动装填 / 轮盘选弹），附魔途径更多（附魔台 / 铁砧 / 创造 / 指令 /
  其它模组），都没有统一钩子能覆盖。改成「看一眼状态」最稳，且状态达成后不会自己变回去。
- **「这真的科学吗？」需要给方块热量记录加「加热者」字段** —— 矿物被烤熟是在世界 tick 里
  由余热结算的，那时球早飞走了。所以 `ProspectingHeatData.Entry` 加了 `heater`（UUID 字符串），
  **用 `optionalFieldOf` 保证旧存档读得进来**（不加 optional 会让整份 SavedData 解析失败，
  等于热量系统整个坏掉）。

### 调整 · 创造模式分类与 JEI 展示

- **半球与四分之一球不再是 `balls` 的子分类** —— 它们是**部件**不是球，
  移到独立的 `#more_balls:fragments` 大类下（`/half`、`/quarter` 两个小类）
- **创造分类从 5 页收敛到 3 页**：「球」（实心/空心/雪球合起来）、「半成品」（两种切球合起来）、「更多球」
- **组合球材质改用木球** —— 模型四层的 `fallback` 从全透明改成木球的对应象限，
  所以裸模板看起来就是一颗木球
- **组合球示例不再出现在创造模式**，只保留在 JEI
- **JEI 展示改用 `TagSlotDisplay`** —— 配方页显示的从「某一个具体半球」变成
  **「任意半球」**，二合一与四合一是两个独立条目
## [2.6.0] - 2026-10-07

### 新增 · 四颗铜与水晶系球（作者指定）

**一颗新球 = 一组参数 + 若干底层词条**，所以这次没有为新球写任何专属代码分支 ——
全部走 `BallProfile` 的字段与 `withXxx()`，以后任何球加一行就能具备同样的能力。

| 球 | 伤害 | 坚固 | 重量 | 弹射 | 蓄力 | 权重 | 词条 |
|---|---|---|---|---|---|---|---|
| 紫水晶球 | 5 | 15 | 5 | 7 | 4 | 5 | 【智慧】【善良】 |
| 铜球 | 10 | 20 | 7 | — | — | 20 | 【感应2】【导电】 |
| 空心铜球 | 1 | 5 | 2 | 3 | — | — | 【感应2】【引雷300】 |
| 雪球-铜粒 | 3 | 不坚固 | 5 | 0 | — | 20 | 【融化200】【感应2】【电击】 |

**合成表**（数字是九宫格坐标，不是数量）：

| 配方 | 摆法 | 产出 |
|---|---|---|
| 紫水晶球 | 十字**紫水晶块** + 中心**紫水晶** | 4 |
| 铜球 | 十字带中心全是**铜块** | 8 |
| 空心铜球 | **只有十字、中心留空**（呼应「空心」） | 8 |
| 雪球-铜粒 | 十字**雪球** + 中心**铜锭** | 4 |

**「兼容所有水晶」的做法**：原版没有紫水晶标签，所以自建
`#more_balls:amethyst_gems` 与 `#more_balls:amethyst_blocks`，配方引用标签而不是物品 id ——
其它模组往这两个标签里加自己的水晶就自动兼容，不需要改本模组代码。

**贴图**全部取自原版素材（紫水晶球 ← `amethyst_block`、铜球 ← `copper_block`、
空心铜球 ← `copper_ingot`、雪球-铜粒 ← `snowball`），按既有的球面明暗标准处理，没有自己画。

### 新增 · 五个底层词条

| 词条 | 效果 | 实现位置 |
|---|---|---|
| **【智慧】** | 发射后扫描 10 格内无遮挡可直达的敌对（或仇恨中的中立）生物，锁定并转向 | `BallProjectile.tryWisdomLock` |
| **【善良】** | 碰到友好与中立生物改为反弹，不结算伤害 | `BallProjectile.bounceOffEntity` |
| **【导电】** | 实体状态下像避雷针一样让自然闪电优先击中自己（**吸引半径 32 格**），每次消耗 1 耐久 | `BallConduction` |
| **【引雷x】** | 热量满阈值释放 4–9 道闪电并清空热量 | `BallThunder` |
| **【电击】** | 直接伤害按闪电类型结算 | `BallProjectile.damageFromOwner` |

**几处值得记住的实现决策**

- **【智慧】的「仇恨中」用 `getTarget() != null` 判定** —— 也就是「你打了它、它记恨了谁」，
  而不是路过的猪牛羊。「无遮挡可直达」用一次方块射线，瞄胸口而不是脚底（贴地球会从腿边擦过）。
- **【善良】的判据用原版 `Enemy` 接口** —— 敌对生物都实现它，中立与友好都不实现，
  比按 `MobCategory` 枚举更准，也自动涵盖其它模组的生物。
- **【善良】的反弹是标准向量反射**（`r = v - 2(v·n)n`），不是原路折回 ——
  后者会让球沿来路飞回去打在投掷者身上。
- **【导电】自己没有现成机制可复用**：避雷针**确实会吸引**闪电
  （`ServerLevel.findLightningTargetAround` 里先查避雷针，半径 128 格、优先级最高），
  但那条路走的是 **`PoiManager`（POI 只登记方块）**，球是**实体**、蹭不上。
  所以只能自己接管：监听 `EntityJoinLevelEvent`，在闪电实体加入世界时把它挪到最近的导电球身上。
- **【引雷】的闪电用 `setVisualOnly(true)` 生成** —— 原版那道自带 5 点伤害，9 道就是几十点、
  完全不可控，而作者要求的是「总伤固定 60」。所以关掉原版伤害，自己按「60 ÷ 命中分支数」平摊，
  并用一个 `Set<UUID>` 保证**同一个实体一次雷击只中一次**（粒度是所有实体，不只是生物）。
- **【电击】用 `source(类型, 归属)` 而不是 `lightningBolt()`** —— 前者保住击杀归属，
  后者会把击杀与仇恨都丢给「闪电」。

### 作者校准（22:36）

- **【导电】的吸引半径 10 → 32 格**。依据是原版避雷针的实际水平：
  `ServerLevel.findLightningRod` 用 PoI 搜索半径 **128 格**且优先级最高；
  球取 32 格，既保留「像避雷针」的手感，又不会让一片雷雨区的雷全被同一颗球抢走。
- **【引雷】的「只中一次」粒度：生物 → 所有实体**。
  候选池同步放宽到 `getEntitiesOfClass(Entity.class, ...)`，
  非生物实体（箭 / 船 / 矿车 / 别的投射物）按「无装备生物」同级打分，
  **只参与去重与落点，不参与那 60 点的伤害分摊**（它们没有受伤这回事）。
  **掉落物除外** —— 闪电不去追地上的物品，否则一场雷会把周围的掉落物全当靶子。

### 26.2 的 API 差异（这次踩到的）

| 直觉写法 | 26.2 实际 |
|---|---|
| `EntityType.LIGHTNING_BOLT` | **`EntityTypes.LIGHTNING_BOLT`** |
| `.create(level)` | `.create(level, EntitySpawnReason.EVENT)` |
| `bolt.moveTo(x,y,z)` | `bolt.setPos(x,y,z)` |
| `Blocks.LIGHTNING_ROD` | 是 `WeatheringCopperCollection<Block>`（**不是 `Block`**）→ 改按方块 id 判断 |
| `entity.hasImpulse = true` | **已移除**，`setDeltaMovement()` 自身就会同步 |

## [2.5.0] - 2026-10-07

### 首测修复 · 三个问题（作者实测反馈）

**① 无法合成 —— 自定义配方漏了 json 声明**

自定义配方**光注册序列化器不够**，还必须有一份 json 声明告诉游戏「有这么一条配方」。
就像原版 `RepairItemRecipe` 对应着 `data/minecraft/recipe/repair_item.json`
（内容只有一行 `{"type": "minecraft:crafting_special_repairitem"}`）。
已补 `ball_combo_vertical.json` 与 `ball_combo_square.json`。

**② 四分之一球的切法错了**

我做成了**横着切三刀**（四条横带），作者要求的是**横一刀 + 竖一刀**的**四个象限**。已按象限重做：

| | 象限 |
|---|---|
| `quarter_1` | 左上（x 2..7, y 2..7） |
| `quarter_2` | 右上（x 8..13, y 2..7） |
| `quarter_3` | 左下（x 2..7, y 8..13） |
| `quarter_4` | 右下（x 8..13, y 8..13） |

验证：每象限 **28 px**，四者合计 **112** = 圆的全部像素，既不遗漏也不重叠。
650 张拼图按新象限全部重做。

**③ 半成品贴图错 —— 被我硬编码成了铁球**

`ball_half` / `ball_quarter` 的贴图原本写死指向铁球的段落，所以拿任何球的半球都显示铁球的图。
已改成**按 `fragment_source` 组件选图**（`minecraft:select`，与组合球同一套机制）。

**④ 组合球不能扔出、不能当弹药 —— 我漏了往标签里加它**

投掷与弩弹药全部由 `#more_balls:balls` 标签驱动（`BallAmmo.isBall` 就是一句
`stack.is(ModTags.Items.BALLS)`，没有任何硬编码判断）。
我把「**半成品不该进标签**」这条落实了，却**漏了组合球** —— 它可是真正的球。
已把 `more_balls:combo_ball` 加进标签。半成品仍然不进，所以它们依旧不能投掷。

### 新增 · 半球 / 四分之一球 / 组合球整套体系

上一版生成的那 6 张分段贴图，就是为这一版准备的。

**切石机**：任意一颗参与球切成 **2 个半球**或 **4 个四分之一球**（10 条配方）。
产出的半成品带 `fragment_source` 组件记住自己从哪颗球切的 —— 词条全靠它算。

**合成**（作者指定要**有形状**，不是无序）：

| 配方 | 摆法 | 格位 → 贴图 |
|---|---|---|
| `ball_combo_vertical` | **上下两格** | 上格 ↦ `half_top`，下格 ↦ `half_bottom` |
| `ball_combo_square` | **2×2** | 依次 ↦ `quarter_1 / _2 / _3 / _4` |

**「一件物品装下所有组合」**（参考匠魂的「模板 + 组件」）：组合球只有 **1 个物品 id**，
由 `combo_sources` 组件记录来源顺序。同一个「铁+金」组合，铁放上面得到「铁-金球」、
放下面的得到「金-铁球」—— **是同一件物品**，但名字与贴图跟着位置走。

于是 85 种组合（25 种二合一 + 625 种四合一，按位置算）只占 **3 个物品 id**。

### 词条规则（作者指定）

| 阶段 | 数值词条 | 无数值特质 |
|---|---|---|
| **半球**（1/2） | × 0.5，**暂不取整** | 直接继承 |
| **四分之一球**（1/4） | × 0.25，**暂不取整** | **藏起来**（只不显示，数据仍在） |
| **二合一** | 两份叠加后**向下取整** | 任一份有即继承 |
| **四合一** | 四份之和后**向下取整** | **要出现 ≥2 份才保留**，否则视为失去 |

「感应」按作者说明明算**数值词条**。半成品的词条不进 `BallProfile`（那里是 int，
存不下小数），而是每次由来源现算 —— 这是「暂不取整」能成立的前提。

### 贴图与模型

- **650 张**按位置拼图的贴图（25 种二合一 + 625 种四合一），拼图方向做了像素级验证：
  `combo_2_3`（上铁下金）与 `combo_3_2`（上金下铁）**112/256 像素不同** ——
  恰好等于两个半圆的像素总数，说明上下确实被完整换过来了
- **650 个模型** + 一个 `minecraft:select` 的 `items/combo_ball.json`（650 条 case），
  按 `combo_sources` 组件值选模型

### 实现要点

- **自定义配方**：原版 `crafting_shaped` 没法把「哪颗球放哪格」带进产物组件，
  所以写了 `BallComboRecipe`（`CustomRecipe` 子类，无状态单例写法抄的 `RepairItemRecipe`）。
  API 是先挖原版源码核对过的，不是凭记忆写
- **组合球对既有机制完全透明**：`profileFor(stack)` 加了组合球分支并带缓存，
  于是投掷、蓄力、弩弹药、坚固、碎裂、热量、磁吸**全部直接可用**，一行都没改
- **不能投掷/不能作弹药**：靠「半成品不进 `#more_balls:balls` 标签」天然满足，不需要拦截代码

## [2.4.2] - 2026-10-07

### 新增 · 每颗球配 **6 张分段贴图**（作者指定，后续会用到）

**规格**：贴图确定后，为每颗球生成两组共 **6 张**附属贴图 ——

| 切法 | 文件名 |
|---|---|
| 上下 2 等分 | `<球名>_half_top.png` / `<球名>_half_bottom.png` |
| 上下 4 等分 | `<球名>_quarter_1.png` ~ `<球名>_quarter_4.png` |

**做法**：按 y 轴切段，**只保留该段像素、其余留透明**，输出仍是 16×16 ——
所以它们能直接与原图叠着用，**不需要改任何 UV**。

**本次生成 48 张**（8 颗球 × 6）。以铁球为例：

| 贴图 | 非空像素 | y 范围 |
|---|---|---|
| `iron_ball_half_top` | 56 | 2..7 |
| `iron_ball_half_bottom` | 56 | 8..13 |
| `iron_ball_quarter_1` | 12 | 2..3 |
| `iron_ball_quarter_2` | 44 | 4..7 |
| `iron_ball_quarter_3` | 44 | 8..11 |
| `iron_ball_quarter_4` | 12 | 12..13 |

上半 56 + 下半 56 ＝ 四段 12+44+44+12 ＝ **112** —— 两套切法覆盖的像素完全一致，可以放心互换。

### 工具 · `_tools\split-ball-textures.ps1`

生成脚本已固化成工具，**以后加新球贴图之后直接跑一次就行**（会自动跳过已生成的段、
`crossbow_*` 覆盖层和 `*_pouch` 图标）：

```powershell
powershell -ExecutionPolicy Bypass -File "E:\ds用\MCmod编辑用\_tools\split-ball-textures.ps1"
```

## [2.4.1] - 2026-10-07

### 清理 · 去掉几处已经没人用的代码

作者要求求「检查 mod 文件里有没有冗余部分清理一下」。逐项扫了一遍符号引用，删掉四处：

| 删掉的东西 | 为什么 |
|---|---|
| `mixin/CreeperMixin.java` | 2.3.0 换成事件实现后已从 `more_balls.mixins.json` 摘除，文件留着只剩编译负担 |
| `ModAttachments.CREEPER_CHARGE_START` | 用来记「持球苦力怕蓄了多久」；后来发现原版 `Creeper.getSwelling()` 能直接读，就没人用了 |
| `BallProjectile.SPEED_DAMAGE_CAP` | 伤害上限已按要求去掉；常量留着会让人以为还有 clamp |
| `BallMobAI.canParticipate` | 空的预留接口，全文无调用 |

**扫到但确认在用、因此保留的**：`isMultishotSide`（`BallMobAI` 在用）、
`deliverReturned`（换弹与空气动力球两条路在用）、`pushNearbyBalls`（爆炸推球）。

**效果**：jar 从 214.3 KB 降到 **212.0 KB**；`mixin` 目录只剩 `CrossbowItemMixin` 一个文件。

### 备份

按上次的方式做了编号 **2** 的完整备份：

```
E:\ds用\ds写的mod\通用-物品与方块\更多球26.2备份2-2026.10.7-17：31\
├── [26.2更多球]_More_Balls\     模组本体（归档目录完整内容）
├── 工程本体\                    源码 + 构建配置（不含 build/run）
└── 游戏内实装\                  游戏 mods 里那份 jar
```

三份结构与「备份1」一致，编号顺延。

## [2.4.0] - 2026-10-07

### 新增 · 苦力怕用爆炸甩出的球，**静止后破碎**

作者指定。理由很实在：这颗球是被爆炸「打」出去的，速度快、方向由爆炸决定，
**落点基本是随机的** —— 让它静静躺在地上可捡，就变成「炸一次白送一颗球」。碎掉就干净了。

**实现上复用现成机制**：多重射击的附属弹本来就是「落定即碎」，两处落定判定直接扩成

```java
if (this.multishotSide || this.shatterOnSettle) {
    this.burst();
    return;
}
```

新加的 `shatterOnSettle` 与它走同一套落定判定，**区别只在掉落**：
附属弹碎掉不掉材料，这颗**照常掉**（`burst()` 里那条 `!multishotSide` 判断自然满足）。

顺手把 `BallMobAI.throwBall` 的返回类型从 `void` 改成 `BallProjectile` ——
调用方（苦力怕那一路）需要拿到刚丢出去的球才能补设这个标记。

## [2.3.9] - 2026-10-07

### 调整 · 爆炸推球力度改成「**手扔速度的 5 倍**」

作者指定。原来是固定的 `BLAST_PUSH = 4.5`（一个绝对速度值），现在改成**相对于球自己的手扔速度**：

```java
double handThrow = BallBehavior.profileFor(ball.getItem()).physicalVelocity();
double strength = PUSH_HAND_THROW_MULTIPLIER * handThrow * (1.0 - dist / reach);   // ×5
```

`physicalVelocity()` 就是这颗球**手扔时的物理射速**（初速度 × 0.15）。

**为什么用「球自己的」而不是固定值**：不同球的初速度不一样（受重量影响）——
雪球 1.5、铁球 1.05、空心铁球 1.65。用固定值的话，重球被炸一下会显得异常飞快；
用「自己的手扔速度 × 5」则是**等比例放大**，各球的手感一致。

举几颗球的实算值（近距离、衰减 0.88 左右）：

| 球 | 手扔速度 | 被炸后 |
|---|---|---|
| 雪球 | 1.50 | ≈ 6.6 |
| 空心铁球（重量 3） | 1.65 | ≈ 7.3 |
| 铁球（重量 7） | 1.05 | ≈ 4.6 |

## [2.3.8] - 2026-10-07

### 修复 · 球被炸出去「特别容易偏」—— 推力方向用错了参照

作者：「飞的确实快，但好像特别容易偏。」

**根因**：推力方向一直用的是「**爆心 → 球**」：

```java
Vec3 direction = delta.normalize();   // delta = 球位置 - 苦力怕位置
```

球只要有一点点偏离连线（散布、上一 tick 的位移、重力下坠），
这点偏差**就会被当成推力方向**，于是**越推越偏** —— 一个自我放大的过程。

**改成「爆心 → 目标」**：

```java
Vec3 toTarget = new Vec3(target.getX() - cx,
                         target.getY() + target.getBbHeight() / 3.0D - cy,
                         target.getZ() - cz);
direction = toTarget.normalize();
```

这样无论球当前偏到哪，**推力永远朝着目标** —— 等于拿爆炸把球「钉」在连线上打出去。
`aimTarget` 为空（目标跑了／死了）时才退回原来的「爆心 → 球」。

**顺带去掉了垂直分量压制**：原来有个 `maxVy = strength * 0.40`，那是给「爆心→球」
兜底时加的（防止球被顶上天）。现在方向已经由目标决定，再压一次只会让球朝地面偏，
所以改成直接按方向给垂直分量。

## [2.3.7] - 2026-10-07

### 调整 · 爆炸推球力度 2.5 → **4.5** + 加推球诊断日志

作者：「看下是不是速度这块被限制了，感觉速度也没到我想象的速度。」

**查过了：速度没有被限制。** 整份 `BallProjectile` 里没有速度钳制，唯一的上限
`RETURN_MAX_SPEED = 4.0` 只用于「【空气动力球】回家」那条，与投掷、与爆炸推球都无关。
飞行阻力走的是原版投射物标准值（`getAirDrag()` 只在滚动/静止时改成 1.0）。
**所以问题不在「被限制」，而在推力本身就那么大。**

`BLAST_PUSH` **2.5 → 4.5**。参照系：球的物理射速 ≈ `初速度 × 0.15`（雪球 1.5），
所以这是「相对正常投掷多少倍」—— 4.5 差不多是 3 倍于手扔，被炸一下应该明显起飞。

### 新增 · 推球诊断日志

```
[ball] 爆炸推球：速度 1.05 → 4.12（距爆心 0.7，强度 3.98，波及半径 6.0）
```

推前速度、推后速度、距爆心距离、实际强度、波及半径全在里面 ——
「到底推没推动」「推力衰减了多少」一眼就能看出来，不用再靠手感猜。

## [2.3.6] - 2026-10-07

### 调整 · 去掉伤害上限 + 加命中诊断日志

作者：「伤害还是不对，从底层检查。**不需要上限**，可以参考原版箭矢。」

**去掉上限**：`impactDamage()` 现在就是最朴素的

```java
damage × (击中速度 / 出手速度)
```

没有 clamp、没有 max/min —— 和作者说明的一致（原版箭矢也是直接按速度算的）。

**加了诊断日志**：这条链上有三个量（基础伤害、出手速度、击中速度），
光看画面分不清是哪一环不对：

```
[ball] 命中伤害 2.4 = 基础 1.0 × 速度比 2.4（击中速度 3.6 / 出手速度 1.5）
```

**「从底层查」这次做了什么**：把命中路径整条读了一遍 ——

| 环节 | 结论 |
|---|---|
| `shoot()` 记录出手速度 | ✓ 玩家/怪物/弩都走这里 |
| 命中那一刻取速度（`onHitEntity` → `getDeltaMovement().length()`） | ✓ 与原版箭矢同一取法 |
| `hitTargetOrDeflectSelf` 会不会先改速度 | ✓ 只对**方块**偏转，实体命中不动速度 |
| `damage` 的写入时机 | ✓ 都在 `addFreshEntity` 之前 |
| 蓄力是否被算两次 | ✓ 已修（基准用实际出手速度） |

代码层面没查出问题，所以这次的**日志就是下一步**：作者测一次，把那行贴出来，
基础伤害 / 出手速度 / 击中速度三个数一对，就能确定是哪一环偏了。

## [2.3.5] - 2026-10-07

### 调整 · 伤害比例改成**可缩可放**，基准换成「实际出手速度」

作者明确：「**要缩小的**，所有的 balls 都要根据**击中速度与出手速度之比**计算伤害」。

上一版是「只放大、不缩小」（`max(1, ratio)`），这版把那个 max 拿掉 —— 变成纯比例：

| 情况 | 结果 |
|---|---|
| 击中速度 = 出手速度 | 伤害不变 |
| 击中速度 > 出手速度（被爆炸打飞） | 按比例**放大** |
| 击中速度 < 出手速度（飞久了被重力、阻力减速） | 按比例**缩小** |

### 同时修掉一个隐藏的「双重计算」

上一版的除数是 `profile.physicalVelocity()`（**不含**蓄力与附魔的裸速度），
而 `this.damage` 里**已经包含蓄力倍率** —— 拿裸速度当除数，**蓄力会被算两次**。

现在基准改成「实际出手速度」，在 `BallProjectile.shoot()` 里自动记录：

```java
super.shoot(x, y, z, velocity * this.launchMultiplier, inaccuracy);
this.launchSpeed = this.getDeltaMovement().length();
```

放在 `shoot()` 而不是各个投掷点，是因为**玩家手扔、怪物投掷、弩发射全部走这里** ——
一处记录就全覆盖，也不会漏掉 `launchMultiplier`（附魔倍率）刚乘进去的那一层。

`SPEED_DAMAGE_CAP = 3.0` 作为**防秒杀上限**保留（被炸飞的球能到 1.6 倍以上）。

## [2.3.4] - 2026-10-07

### 新增 · 命中伤害按**实际速度**加成（被爆炸打飞的球会明显更疼）

作者反馈「伤害不对」，查完确认**公式本身没问题**，问题在设计：
伤害是「出手那一刻」定死的，之后球被怎么加速都不影响 ——
而持球苦力怕那套正是**拿爆炸当发射药**，球会被炸到远超正常投掷的速度，伤害却还是原来那个数。

作者选定方案：**按实际速度加成**。

现在命中伤害走新的 `impactDamage()`：

```java
float base  = profile.physicalVelocity();                   // 这颗球正常扔出去该有的速度
float ratio = getDeltaMovement().length() / base;           // 命中那一刻的实际速度比
return damage * min(SPEED_DAMAGE_CAP, max(1.0F, ratio));    // 只放大、不缩小，且有上限
```

两个关键取舍：

- **只放大、不缩小**（`max(1, ratio)`）：正常飞行会因重力与阻力减速，
  纯按比例算的话，平飞的球命中时反而比原来更弱。取 max 就只奖励加速
- **封顶 3 倍**（`SPEED_DAMAGE_CAP`）：被炸飞的球速度能到正常的 1.6 倍以上，
  不封顶的话贴脸被炸飞的球会一发放倒

基准取「这颗球自己的正常出手速度」，所以重球（本来就慢）与轻球的相对收益一致，不会失衡。

## [2.3.3] - 2026-10-07

### 调整 · 投掷点真正落在「爆炸中心 → 目标」的连线上

作者澄清：「是**投掷点**改在这条连线上，不然容易偏」。

上一版我只把**水平方向**沿连线前移，高度还是照眼睛算 —— 球其实**没在线上**。
而爆炸推力是沿「爆心 → 球」方向推的，球一旦偏离连线，就会被推着越偏越远。

现在**整点都在线上**：

```java
Vec3 origin = new Vec3(mob.getX(), mob.getY(), mob.getZ());       // 爆心
Vec3 aim    = 目标位置上三分之一处;
Vec3 start  = origin + normalize(aim - origin) * 0.7;             // 连线上距爆心 0.7 格
```

球站在连线上、爆炸在它身后，推力**正好沿连线**把它朝目标送出去 ——
就是作者要求的「拿爆炸当发射药，打出一颗超快的 balls」。

### 修复 · 「向第一个球发射」

作者反馈：主动捡球那个特性触发后，第二个球被接到时，它会朝**第一个球**发射。

原因在**没有目标时也照扔** —— 那时方向退回视线，而它正盯着刚要去捡的那颗球，
于是球朝那颗球飞。现在**没目标就不甩**（连线上没有终点，扔出去只会偏）。

### 检查 · 两处「速度 → 伤害」的计算

作者要求求核对。结论：**数值上一致，但有一处写法隐患，已修**。

| 位置 | 公式 | 判定 |
|---|---|---|
| 玩家投掷 `BallThrowHandler` | `damage × (velocity / baseVelocity)`，`velocity = base × BallCharge.velocityMultiplier(level)` | ✓ |
| 怪物投掷 `BallMobAI` | 同样公式，但 `velocity` **硬编码**成 `base × (1 + level × 0.10)` | ✗ 隐患 |

`BallCharge.VELOCITY_PER_LEVEL = 0.10` —— **碰巧**和硬编码那个 0.10 相等，所以现在结果一样。
但哪天一调常量，玩家投掷和怪物投掷就会分家。**现在两边共用同一条公式。**

> **顺带说明**：这两处算的都是「**出手速度**」—— 球出手后即使被爆炸加速，
> 伤害也**不会**跟着涨。物理上说得通（伤害代表球本身的威力），
> 但如果作者希望「炸飞的球更疼」，那就得改成按**当前速度**缩放；那是玩法改动，等作者定。

## [2.3.2] - 2026-10-07

### 调整 · 甩球时机回到爆炸前 **2 tick**（试手感）

作者指定：「扔出的时机改在爆炸前 2 tick 试试」。

`THROW_BEFORE_TICKS` 1 → 2，判定阈值随之 `29/30 → 28/30`。
这个数直接影响球离爆心多远 —— 1 的时候球刚出手就炸、与爆心几乎重合，
爆炸推力会把它顶得偏上；改成 2 会让它有 1 刻的飞行距离，出手位置也更自然。

## [2.3.1] - 2026-10-07

### 修复 · 球被炸得「上天」—— 它刚出手 1 tick 就炸，跟爆心几乎重合

作者反馈「这次好了，不过球上天了」。

**两个原因叠在一起**：

1. **投掷起点贴着身体**：`throwBall` 原本从 `mob.getX()/getZ()` 出手，
   而球 **1 tick 后就爆炸** —— 爆心也在这个位置，两者几乎重合
2. **爆炸推力在「距离 ≈ 0」时退化成纯向上**：`pushNearbyBalls` 里原本是
   `if (dist < 0.05) delta = (0, 1, 0);` —— 球正好压在爆心上，就被**垂直冲天**

**修正**：

- **投掷起点挪到苦力怕面前 0.7 格**（作者指定「把球投出的位置设定为苦力怕面前」）——
  给 `throwBall` 加了 `forwardOffset` 重载，默认 0，别的怪物一字不变
- **推力不再用「向上」兜底**：改成沿球自己的飞行方向推；实在没速度才随机一个**水平**方向
- **垂直分量封顶**：`vy` 最多给到强度的 40%（原来是 `y + strength*0.25`，没有任何上限）

顺带把 `dy` 的基准从「苦力怕位置」改成「球的出手位置」—— 起点前移后，瞄准方向得跟着走。

## [2.3.0] - 2026-10-07

### 修复 · 换掉 Mixin，改用事件实现特制爆炸（伤害/冲击终于能生效）

作者第四次反馈「还是不行」。前面 `@Redirect` **连试三轮全部静默失败**
（owner 写错 → handler 参数写错 → 两个都改对了仍然没注进去），
说明**这条路在当前环境下走不通**，继续抠描述符也是白费。

现在整个换掉：**用 `ExplosionEvent.Start` 拦下原版那一炸，再用自己的计算器重放一次**。
纯 NeoForge 事件，**不依赖任何 Mixin 注入匹配**，一次就通。

```java
event.setCanceled(true);                        // 挡掉原版那一炸
level.explode(creeper, null, CALCULATOR, ...);  // 用伤害×0.1、冲击×5 的参数重放
```

`replayingBallBlast` 布尔做递归保护 —— 重放产生的新爆炸会被它放过去。

**`CreeperMixin` 已从 `more_balls.mixins.json` 摘除**（文件保留以备回滚）。
`explodeCreeper()` 的后续收尾（`spawnLingeringCloud()`、`discard()`）本来就不受事件 cancel 影响，
所以「原版流程一字不动」这条依然成立。

### 调整 · 甩球瞄准点改成目标「上三分之一处」

作者指定。原来是「眼睛下压 1 格」，现在按身高算：

```java
double aimY = target.getY() + target.getBbHeight() * 2.0D / 3.0D;
double drop = target.getEyeY() - aimY;      // 玩家 ≈ 0.42 格
```

玩家身高 1.8、眼睛 1.62 → 瞄准高度 1.2（身高的 2/3）→ 从眼睛往下压 0.42 格。
按比例算的好处是**不同体型的生物都能对上**，不用为每种生物调常数。

> **教训**：一条路连试三次都失败，就该换路，而不是继续在同一处打磨。
> `@Redirect` 那三轮我每次都在改描述符 / 改参数类型，其实问题根本不在细节上。
> **换个机制（事件 / 别的注入点）往往一步到位** —— 判断标准是**失败是否静默**：
> 静默失败的东西最多只值得试两轮。

## [2.2.0] - 2026-10-07

### 修复 · 爆炸威力与冲击始终没生效 —— 整条链查下来是**两处同时错**

作者说明「还是没生效，整个检查一下」。这次从「Mixin 到底注没注进去」一路查到
「判据本身成不成立」，找到**两个各自独立、任何一个都会导致失效**的原因：

**① `@Redirect` 的 handler 第一个参数类型写错 → 依然注入失败**

`@Redirect` 的 handler，第一个参数必须是**被调用方法的 owner 实例**。
2.1.8 我把 target 的 owner 从 `ServerLevel` 改成了 `Level`（这步是对的），
但 handler 的第一个参数**还是 `ServerLevel`** —— 于是又匹配失败、又静默：

```java
// ❌ owner 改成 Level 了，handler 却还是 ServerLevel
private void moreBalls$ballBlast(ServerLevel level, Entity source, ...)
// ✅ 两边必须一致
private void moreBalls$ballBlast(Level level, Entity source, ...)
```

**② 判据本身永远不成立（我自己设计出来的矛盾）**

`@Redirect` 里我用的是「主手有没有球」：

```java
if (!BallAmmo.isBall(creeper.getMainHandItem())) { 走原版; return; }
```

可是**球在爆炸前 1 tick 就已经甩出去了** —— 爆炸这一刻主手必然是空的，
于是**永远走原版分支**。哪怕 ① 修好了也照样不生效。

现在判据改成实体 tag `more_balls:ball_blast`（持球时打上、甩球后仍然保留）——
这个 tag 本来就是为「爆炸时手上已经没球」这个事实准备的，我却没在 `@Redirect` 里用它。

### 新增 · 两条诊断日志（前几轮反复的根源就是「看不见」）

- 走特制分支时：`[ball] 持球苦力怕特制爆炸：伤害×0.1、冲击×5（半径 3.0）`
- 清方块时：`[ball] 持球苦力怕的爆炸已免掉 N 个方块`

这样作者一测就能确认**走没走特制分支**，不用靠感觉判断；我这边也能直接看日志定位。

> **教训（第 32 条的补充）**：
> 1. **`@Redirect` 的 handler 第一个参数必须与 target 的 owner 一致** ——
>    只改 target 不改 handler，一样静默失败
> 2. **加了「提前发生」的机制后，所有「看当时状态」的判据都要重新过一遍**：
>    球提前 1 tick 甩出 ⇒ 爆炸时主手为空 ⇒ 任何「看主手」的判据都不成立。
>    这类矛盾是自己造出来的，通篇读一遍代码就能发现
> 3. **行为不可见的功能必须配一条日志** —— 否则「有没有生效」只能靠猜

## [2.1.8] - 2026-10-07

### 修复 · 爆炸伤害与冲击一直没生效（`@Redirect` 的 owner 写错了）

作者反馈「爆炸冲击和伤害好像没改」。

**去 `debug.log` 一查就明白了**：`CreeperMixin` 只有
`Mixing CreeperMixin ... into Creeper` 这一行，**没有任何 `->@Redirect::xxx` 的注入点记录** ——
对比别的 Mixin，每个成功的注入都会打一行。也就是说 **`@Redirect` 静默匹配失败了**
（有 `require = 0` 兜着，所以不报错）。

**原因是 target 的 owner 写错了**：

```java
// ❌ 原来写的
"Lnet/minecraft/server/level/ServerLevel;explode(Lnet/minecraft/world/entity/Entity;DDDFLnet/minecraft/world/level/Level$ExplosionInteraction;)V"
// ✅ 正确
"Lnet/minecraft/world/level/Level;explode(Lnet/minecraft/world/entity/Entity;DDDFLnet/minecraft/world/level/Level$ExplosionInteraction;)V"
```

`explodeCreeper()` 调的那个 **6 参数版 `explode` 声明在 `Level` 上**，
`ServerLevel` 里只有带 `ParticleOptions` 的 **11 参数版本**。
owner 写错 → 匹配不到 → 静默跳过 → 伤害与冲击维持原版。

### 修复 · 球被炸时不飞反停

上一版用的是 `ball.push(...)` 累加冲量，而球有**自己的重量 / 阻力那套物理**，
叠加式冲量很快被吃掉 —— 表现就是「被炸了却飞不远」。

现在**直接设定速度**（`setDeltaMovement`），强度上限也从 1.4 提到 **2.5**：
球的物理射速基准是 `初速度 × 0.15`（雪球 = 1.5），所以 2.5 已经比正常扔出去还快，
被炸一下应该飞得比投掷远。再抬一点仰角，让它真的能飞出去。

> **教训**：`require = 0` 是「宁可失效也别崩」的保险，代价就是**静默**。
> 所以「改了却不生效」时，**第一步永远是去 `debug.log` 里数自己的注入点**：
> 有 `Mixing XxxMixin ... into Xxx` 只说明**类**被接受了，
> **真正落地要看到 `->@Redirect::xxx` 那几行**。

## [2.1.7] - 2026-10-07

### 调整 · 持球苦力怕甩球：爆炸前 **1 tick**、**0 级蓄力**

作者指定，两处都是数值：

- `THROW_BEFORE_TICKS` **2 → 1** —— 判定阈值跟着变成 `29/30 ≈ 0.967`，
  球基本是在爆炸的前一刻才脱手
- 蓄力等级 **球自己的上限 → 0** —— 也就是不蓄力、直接甩，
  初速度就是球的基础初速度（`throwBall` 里 0 级不加成）

> 这条规格从 2.1.0 起改了三轮（5 tick 满级 → 2 tick 满级 → 1 tick 零级），
> 每一轮都只是 `THROW_BEFORE_TICKS` 和 `throwBall` 的那个参数 ——
> 因为判定挂在原版 `Creeper.getSwelling()` 上、投掷复用 `BallMobAI.throwBall`，
> **调手感不需要动任何流程代码**。这是当初「复用 + 挂原版进度」的回报。

## [2.1.6] - 2026-10-07

### 修复 · 苦力怕「捡起球后不正常索敌移动」

真凶是**引信在 0/1 之间抖动**。

我原来写的是：

```java
if (creeper.getSwellDir() <= 0 && creeper.getSwelling(0.0F) > 0.0F) {
    creeper.setSwellDir(1);      // 跌到 0 才按回
}
```

也就是引信在「跌到 0 → 按回 1 → 下一 tick 又被原版设成 -1 → 再跌到 0」之间循环。
而原版 `CreeperSwellGoal` 的 `canUse()` 判据里带 `getSwellDir() > 0`：

- 跌到 0 时 goal 停 → 下一 tick 又「可用」→ **再次 `start()`**
- 而 **`start()` 里有一句 `getNavigation().stop()`**

于是寻路被反复清空 —— 苦力怕被**钉在原地**，表现就是「捡球后不会正常索敌移动」。

现在改成**每刻确认稳定为 1**：

```java
if (chasing && creeper.getSwelling(0.0F) > 0.0F && creeper.getSwellDir() != 1) {
    creeper.setSwellDir(1);
}
```

稳定保持 1 之后 goal 只 `start()` 一次，寻路照常、追击恢复。
另外补了 `chasing`（目标存在且活着）这个前提 —— 没目标就不干预，让它照原版游荡，
也免得在野外一直保持点燃状态。

### 调整 · 甩球瞄准点向下压一格

作者指定。给 `BallMobAI.throwBall` 加了个 `aimDrop` 重载（默认 0 = 照原样瞄眼睛），
**只有持球苦力怕这一路传 1.0** —— 别的怪物投掷行为一个字没变。

球是抛物线飞出去的，照着眼睛瞄会从头顶飘过去；压低一格正好落在身体上。

> **教训**：跟原版 AI 打交道时，**状态值不要让它来回抖**。
> 原版很多目标（Goal）的判据就是读这些值，抖动会让它反复 start/stop ——
> 而 `start()` 里往往带着副作用（这里就是 `getNavigation().stop()`）。
> 「每刻确认稳定在目标值」比「掉了再拉回来」安全得多。

## [2.1.5] - 2026-10-07

### 调整 · 持球苦力怕甩球时机：爆炸前 **5 tick → 2 tick**

作者指定。`THROW_BEFORE_TICKS` 从 5 改成 2，判定阈值随之变成 `28/30 ≈ 0.933`
（原来是 `25/30 ≈ 0.833`）—— 也就是球几乎贴着爆炸那一瞬间才甩出去。

顺带说明这个值为什么好调：它和原版自己的蓄力进度 `Creeper.getSwelling()` 挂钩
（原版蓄满 30 刻），所以改的只是「在进度条的哪个位置触发」这一个数，
投掷本身、引信维持、爆炸那些流程一个字都不用动。

## [2.1.4] - 2026-10-07

### 修复 · 球甩出去之后蓄力被取消（要第二次才炸）

作者反馈：「球扔出后没有正常爆炸，反而是扔出后取消蓄力，然后第二次蓄力是我要的这种爆炸。」

**根因在我上一版的 tick 里**：球一甩出去主手就空了，而代码写的是

```java
if (!BallAmmo.isBall(hand)) {
    removeHeadIcon(creeper);
    return;          // ← 就此收工
}
```

于是**再也不按引信**了 —— 原版的 `CreeperSwellGoal` 立刻因为「目标距离不够近」把引信掐掉，
表现就是「扔完球、火灭了」；等它下一轮重新点着（**第二次蓄力**）才炸出正确效果。

**现在甩完球继续按住引信**，直到它真的炸：

```java
if (!holdingBall) {
    removeHeadIcon(creeper);
    if (!ballBlast) return;                        // 本来就不是持球自爆 → 不干预
    if (引信已彻底熄灭) { removeTag(...); return; }  // 被水浇灭之类 → 这一轮作废
    if (creeper.getSwellDir() <= 0) creeper.setSwellDir(1);   // 继续按
    return;
}
```

顺带把 `BALL_BLAST_TAG` 的生命周期补全：**持球时打上、引信彻底熄灭时清掉** ——
不然一只苦力怕只要拿过一次球，以后每次自爆都会被当成「持球自爆」而免掉方块破坏。

> **教训**：改「引爆流程」这种**跨 tick 的连续过程**时，
> 别把「某个条件不再成立」当成「这段逻辑结束」。
> 这里「主手没有球」只是过程中的一个中间状态（球已经甩出去了），
> 而过程本身要到**爆炸**才算完。

## [2.1.3] - 2026-10-07

### 修复 · 苦力怕该追人 —— 撤掉上一版对仇恨的干预

作者澄清了完整规格：**「保留原版的苦力怕所有机制」**、**「他得会追着我跑」**。

所以上一版把 `tryCatchBall` 里对苦力怕的 `setTarget` 排除掉是**错的** ——
原版苦力怕本来就会追玩家，那句 `setTarget` 与它的原版行为一致，不该拦。
现在撤掉，苦力怕恢复原样的索敌与追击。

> 教训：**「莫名其妙的仇恨」这个描述，我没先确认「原本应该是什么样」就动手了。**
> 作者的意思其实是「按原版走」，我却理解成「别设目标」。下次遇到「行为不对」，
> 先问一句「原本应该是什么表现」，比猜一个方向去改更省事。

### 变更 · 甩球改成「满级蓄力」并复用现成的投掷流程

作者指定的规格是「爆炸前 5 tick 用**满级蓄力（无需蓄力）**像目标扔出 balls」。

上一版我自己手搓了一套投掷（自己算方向、自己给速度），既不必要也不统一。
现在直接调 `BallMobAI.throwBall`（怪物投掷那套）——
**初速度、伤害、音效、消耗手上的球全在里面做完了**，我们只把蓄力等级给到球自己的上限：

```java
int maxLevel = Math.max(1, BallBehavior.profileFor(stack).chargeLevels());
BallMobAI.throwBall(creeper, stack, creeper.getTarget(), maxLevel);
```

顺带给 `throwBall` 加了两处：

- `private` → `public`（给苦力怕复用）
- **支持 `target == null`**（朝当前视线方向甩）——
  蓄力到一半目标跑掉时也得把球甩出去，这是「爆炸前一定要扔」这条规格的兜底

### 持球苦力怕的完整规格（作者这次说全了）

| 项 | 行为 |
|---|---|
| 原版机制 | **全部保留**（索敌、追击、引信、收尾……一行不动） |
| 捡球 / 接球 | 可以 |
| 头顶 | 挂起手持的 balls |
| 索敌 | **原版那套**（会追玩家） |
| 蓄力 | 点燃之后**不因目标远离而取消**（原版会取消） |
| 爆炸前 5 tick | **满级蓄力**把球朝目标甩出去，紧接着爆炸 |
| 该次爆炸 | **不破坏方块**、伤害 10%（2.1.0 定的那条仍在）、**冲击 ×5** |
| 爆炸推球 | 所有 ball 会被推飞 |

## [2.1.2] - 2026-10-07

### 修复 · 苦力怕爆炸改成「只替换那一句」，不再动原版流程

作者反馈两点：**「原本逻辑不要变」**、**「根本炸不开，没有爆炸效果」**。

根子在我上一版**把整个方法都拦下来自己重放**了 —— 那是过度干预：

- `@Inject(HEAD, cancellable)` 拦掉 `explodeCreeper()` → 原方法的每一步都得自己重放，
  漏一步就出问题（2.1.1 漏了 `discard()`，苦力怕炸完还站着）
- 自己拼的爆炸参数又不完整 → 干脆**连爆炸都没了**（作者这次看到的）

**现在改成 `@Redirect`：只把「那一句 explode」换掉，原方法的其它每一步照跑。**
原版怎么收尾就怎么收尾 —— 这才是「原本逻辑不要变」的正确姿势。

### 修复 · 爆炸不再传 `ExplosionInteraction.NONE`

上一版为了「不破坏方块」把 interaction 换成 `NONE`，结果**粒子与音效跟着一起没了** ——
原版爆炸的观感就挂在这个参数上。现在分两处实现，各管各的：

| 要的效果 | 在哪做 |
|---|---|
| 伤害 10%、冲击 5 倍 | Mixin 里换 `ExplosionDamageCalculator` |
| **不破坏方块** | `ExplosionEvent.Detonate` 里把「要炸掉的方块」清空 |
| 粒子 / 音效 | **保持原版**（interaction 照旧传 `MOB`） |

判据用实体 tag：持球期间给苦力怕打 `more_balls:ball_blast`。
不能靠「主手有没有球」判断 —— 球在爆炸前 5 刻就甩出去了，爆炸那一刻手上是空的。

### 修复 · 苦力怕「莫名其妙的仇恨」

`tryCatchBall` 里有一句「记住是谁扔的，接着蓄力扔回去」：

```java
if (ball.getOwner() instanceof LivingEntity owner) {
    mob.setTarget(owner);
}
```

2.1.0 让苦力怕也能接球之后，这句对它同样生效 —— 于是**谁扔球它就追谁**，
而这**不是苦力怕原本的仇恨机制**（原版只有「玩家靠近才点燃引信」那一套）。

现在给苦力怕排除了这一句：它只捡球、不还手、仇恨照原版走。

> **教训（配合第 22 条一起看）**：改原版行为时，**能替换一句就别拦整个方法**。
> 拦截面越大，要自己补的副作用越多，越容易把原本好好的东西改坏。
> 优先级：`@ModifyArg` / `@Redirect`（只动一个点）> `@Inject`（补副作用）> `@Inject(cancellable)`（接管整个方法）。

## [2.1.1] - 2026-10-07

### 修复 · 持球苦力怕「没有正常爆炸」

作者反馈「苦力怕没有正常爆炸」。查日志：**Mixin 注入其实是成功的** ——

```
[mixin/]: Mixing CreeperMixin from more_balls.mixins.json into net.minecraft.world.entity.monster.Creeper
[mixin/]: more_balls.mixins.json:CreeperMixin ... @Inject::moreBalls$ballBlast(...)V does use it's CallbackInfo
```

问题在我把原方法 `cancel` 之后**漏了原版的收尾动作**：

原版 `explodeCreeper()` 里除了 `serverLevel.explode(...)`，还有一句 **`this.discard()`** ——
把自己从世界里移除。我 `ci.cancel()` 掉整个方法，这句也跟着没了 ——
于是**爆炸照常发生、苦力怕却还站在原地**，看起来就像"没炸"。

现在补回来了，并在代码里留了一行注释钉死这个坑。

> **教训**：`@Inject(cancellable = true)` 拦掉一个方法时，**必须把原方法里除了你要改的那句
> 之外的所有副作用都自己重放一遍** —— 尤其是「移除实体」「清状态」「发奖」这类收尾。
> 只盯着自己关心的那一句就 cancel，最容易留下这种「主效果对了、周边全丢」的毛病。

### 变更 · 熔融致死的死亡消息改成「融化了」

作者指定：玩家因【熔融物烧伤】（及其附属效果）致死时写成「xxx 融化了」，
战斗中（被别人用熔融烧死）也同步改。

| 语言 | 无攻击者 | 有攻击者 |
|---|---|---|
| 中文 | `%1$s 融化了` | `%1$s 被 %2$s 融化了` |
| 英文 | `%1$s melted` | `%1$s was melted by %2$s` |

键：`death.attack.moltenBurn` 与 `death.attack.moltenBurn.player`

### 顺带从日志看到的热量实况（供调参参考）

作者那局打出来的：

```
[ball] more_balls:hollow_iron_ball 热量 100 / 500（邻近金属矿 2 格）
[ball] more_balls:hollow_iron_ball 热量 1 / 500（邻近金属矿 1 格）
```

**身边只有 1~2 格金属矿** —— 那一刻只加 1~2 点，攒到 500 要 250~500 刻（12~25 秒）。
球静止后仍在积热（静止上限 2400 刻），所以等得起，但想快还是得贴着矿脉扔。

## [2.1.0] - 2026-10-07

### 新增 · 持球苦力怕（一整套机制）

作者指定的六条：

1. **苦力怕能接球、能捡球，但不主动扔** —— `hasHands()` 里原来专门把它排除在外
   （注释还写着「苦力怕没手，接球很滑稽」），现在放开；同时投掷流程里给它单开一个「直接 return」
2. **手上的球显示在头顶** —— 它没有手臂，主手物品本来是看不见的
3. **自爆蓄力不会因为目标远离而中断** —— 原版由 `CreeperSwellGoal` 控制，目标跑远就掐引信；
   现在每刻按回去
4. **持球时的爆炸**：不破坏方块、**伤害 10%**、**冲击 5 倍**
5. **爆炸前 5 刻**，把手里的球朝目标方向甩出去
6. **爆炸能把球打飞** —— 原版爆炸不推投射物，这条单独补

### 实现要点

- **爆炸改造走 Mixin**（`CreeperMixin`）：原版 `explodeCreeper()` 里的
  `ExplosionInteraction.MOB` 写死了会破坏方块，外部改不了 ——
  所以在 `@At("HEAD")` 拦下来、用自己的参数重放一次再 cancel
- **伤害与冲击都走原版的 `ExplosionDamageCalculator`**：它原生就有
  `getEntityDamageAmount(...)`（伤害）与 `getKnockbackMultiplier(...)`（冲击）两个钩子，
  所以「伤害打一折、冲击乘五」只是覆写两个方法 —— 不用自己算击退、更不用手动推实体
- **蓄力进度直接读 `Creeper.getSwelling(0)`**（0~1），不另开计时器 ——
  这样充能苦力怕（被雷劈那种）、中途被打断之类都会自动对上；
  「爆炸前 5 刻」就是 `swelling >= 25/30`
- **头顶图标用原版 `ItemDisplay` 实体**（原版现成的「悬浮展示一个物品」），
  不写任何客户端渲染代码

### 三个实测踩到的坑

1. **`ItemDisplay` 的 setter 全是 private**（`setItemStack` / `setTransformation` /
   `setBillboardConstraints`），外部只能用公开的 `getSlot(0)` 拿 `SlotAccess` 塞物品；
   所以位置只能**自己每刻摆** —— 靠 `setTransformation` 不行、骑乘又只会坐到脚下
2. **26.x 把 `EntityType` 拆成了 `EntityTypes`（类型）与 `EntityTypeIds`（id）** ——
   display 的常量在 `EntityTypes.ITEM_DISPLAY`，不在 `EntityType`
3. `net.minecraft.util.Transformation` 不存在，实际是 `com.mojang.math.Transformation`

### 变更 · 空心铁球【熔融1000】→ **【熔融500】**

实测攒不到 1000：球自身热量是「每刻 + 生效范围 7 格内的金属矿格数」，
而球飞不了那么久 —— 10 格矿要 5 秒、3 格矿要 16.7 秒，后者球早落地静止了。作者改成 500。

## [2.0.8] - 2026-10-07

### 新增 · 【熔融】球的热量诊断日志

作者问「看一下刚才世界里的空心铁球叠了多少点热量了」—— 翻了日志**答不上来**：

**热量是球实体的内部字段**（`BallProjectile.heat`），既没写日志、也没同步进 NBT，
所以游戏外面**压根没有途径**能看到它。这个盲点是这次才补上的。

现在带【熔融】的球，热量**每跨过 100 点**记一条：

```
[ball] more_balls:hollow_iron_ball 热量 300 / 1000（邻近金属矿 12 格）
```

- 用「档位」而不是逐刻打：一条日志对应 100 点，既看得到攒热过程，也不会刷屏
- 顺手把「**邻近金属矿格数**」也带上 —— 那是热量增长的唯一来源，
  数值不动时一眼就能看出是「身边没矿」还是别的地方坏了
- 查日志：
  `Select-String -Path "D:\Minecraft\.minecraft\versions\26.2-NeoForge测试\logs\latest.log" -Pattern '热量'`

### 顺带弄清的热量机制（供调参参考）

- 球自身热量**每刻** +`nearbyMetalBlocks`（**生效半径 7 格**内的金属矿格数）
- 空心铁球的【熔融】阈值是 **1000**
- 攒到阈值所需的刻度 ≈ `1000 ÷ 邻近矿格数`：
  **10 格矿 → 100 刻（5 秒）**；**3 格矿 → 333 刻（16.7 秒）**

> 后一种情况球通常撑不到 —— 它早落地静止了。也就是说 **1000 对「零星矿脉」偏苛刻**，
> 得贴着密集矿脉飞才行。有了日志先实测一次，再决定要不要降阈值或改积热速率。

## [2.0.7] - 2026-10-07

### 新增 · 【熔融】状态的火焰粒子（环绕 + 拖尾）

作者指定：进入【熔融】状态的球要有火焰粒子环绕以及拖尾。

- **判据与伤害那边同一条**：`profile.hasMolten()` 且自身热量已攒到 `moltenThreshold`
  （空心铁球 1000）—— 没到这个温度就是普通球
- **环绕**：球身边随机方位上冒一点火（半径 0.28 格、高度随机），看着像整颗球被火焰包着
- **拖尾**：顺着速度反方向拖一串火，**飞得越快火线越明显**；再偶尔掺一缕烟，像烧红的铁在冒
- **隔刻发射**（`tickCount % 2`）—— 逐刻发会把球糊成一团光斑，反而看不出是球
- 走服务端 `sendParticles`，附近玩家都能看到

### 修复 · 骷髅捡球会把弓丢在地上

作者反馈「小白怎么接球了，还把弓扔了」。

- `tryPickUpBall` 的 javadoc 里明明写着「**前提是怪的手空着**」，**代码里却没有这条判断** ——
  于是拿着弓的骷髅也会跑来捡球
- `pickUpBall` 里那段「手里原本拿着的掉在脚边」本来是为**猪灵金剑**写的
  （【金光闪闪】的设计：猪灵丢剑接金球），结果对骷髅也生效了 → 弓被丢在地上
- 现在只给**猪灵接金球**开这个特例，其它怪物**手上拿着东西就不捡**：

  ```java
  boolean piglinTrade = stack.is(ModItems.GOLD_BALL.get()) && mob instanceof Piglin;
  if (!previous.isEmpty() && !piglinTrade) {
      return;
  }
  ```

> **教训**：javadoc 写了前提、代码里没实现 —— 这种「文档与实现分家」最难查，
> 因为读起来完全是对的。**改这类逻辑时，先把 javadoc 里列的每条前提逐条对着代码数一遍。**

### 杂项 · 26.2 的随手坑

`Level.random` 是 **protected**（直接用它编译报错），实体取随机数要用 `this.getRandom()`
（内部同一个源）。同理，`Player.displayClientMessage` 没了、改用 `sendOverlayMessage`（见 2.0.4）。

## [2.0.6] - 2026-10-07

### 修复 · 空心铁球会自己飞出去（偏航挂错了词条）

作者问「空心铁球咋还是会飞出去？你是不是把磁吸的代码改了？」

**磁吸的代码没动** —— 问题出在**偏航**上：

- **偏航**（自动朝最近、优先级最高的铁磁性目标拐弯）原来挂在 `hasSense()`（【感应】）下面：
  `BallProjectile.prospectingTick()` 里无条件选一个「偏航目标」，之后每刻把速度方向指向它
- 2.0.0 我给空心铁球按作者要求求加了【感应】→ **它也跟着开始拐弯了**
- 而【感应】的语义只管**积热**（词条说明就是「周围每一件金属物品与每一格金属矿物都会为双方积累热量」），
  **不该影响飞行方向**

现在新增独立的底层词条字段 **`magnetic`（【磁性】）**，偏航只认它：

| 词条 | 字段 | 效果 | 归属 |
|---|---|---|---|
| **【感应】** | `sense` | 只积热，**不改航向** | 雪球-铁粒、空心铁球 |
| **【磁性】** | `magnetic`（新） | 球**自己拐弯**去追铁磁性目标 | 雪球-铁粒 |
| **【磁吸】** | `magnetRadius` | 球**不改向**，把身边 2.5 格内的金属**拽过来** | 空心铁球 |

改动点：

- `BallProfile` **末尾**追加 `boolean magnetic`（末尾追加，避免打乱既有参数位）
- `BallProjectile.prospectingTick()` 里选偏航目标那行改成
  `hasMagnetic() ? bestMagnetTarget(...) : null`
- `BallTooltip` 里【磁性】的判据从「物品是不是雪球-铁粒」换成 `profile.hasMagnetic()`，
  回到「底层词条驱动」的正路

**结果**：空心铁球恢复 2.0.0 之前的飞行手感（不拐弯），雪球-铁粒照旧会追。

## [2.0.5] - 2026-10-07

### 修复 · 【磁吸】被误改成【磁性】，而【磁性】还挂错了球

2.0.0 我理解岔了两处：

1. **把空心铁球原有的【磁吸】改名成了【磁性】** —— 这俩**不是一回事**：
   - **【磁吸】**（`magnetRadius`）：空心铁球**原有**的词条，飞行时把身边的金属拽向自己
   - **【磁性】**：**雪球-铁粒**的词条，由原来的【探寻】改来
2. **把【磁性】挂到了空心铁球上** —— 它该挂在**雪球-铁粒**上

现在的归属：

| 球 | 词条 |
|---|---|
| **空心铁球** | **【磁吸】吸引路径上的金属**（恢复原样）、【感应】、【熔融1000】 |
| **雪球-铁粒** | 【感应】、**【磁性】芜——吸走了**（Shift 展开：飞行途中会被铁磁性物品与矿石吸引）、【融化200】 |

lang 同步：`entry.magnet` 恢复成「【磁吸】吸引路径上的金属」，
新增 `entry.magnetic`（【磁性】芜——吸走了）与 `desc.magnetic`（Shift 说明）。

> **教训**：作者当时的原话是「将【探寻】**移到词条位置**，变为【磁性】」，
> 我却顺手把旁边的【磁吸】也改了名 —— **改一条词条时，先确认它和相邻那条是不是同一个东西**；
> 两个词条只要名字相近、又都跟金属有关，就越容易混。

## [2.0.4] - 2026-10-07

### 修复 · 换弹时被换下来的满耐久球错误进入中转区

作者原话：**「满耐久进备用区啊」**。袋子里本来就是两段各管各的：
**满耐久的球该进备用区**（弹药段），只有**用过的球**才进**中转区**（转运段）。

`BallPouchHelper.deliverReturned` 之前**无条件先试中转槽**，于是换弹时被换下来的
满耐久球也塞进了中转区 —— 就是作者看到的那个现象。修成分流：

- **满耐久 → 备用区**（`insertToAmmo`）
- **用过的 → 中转区**（`insertToTransit`）
- 对应那一段满了 → 落背包；**只有中转区满**时才额外给玩家一句提示

### 新增 · 中转区满时在物品栏上方提示

作者指定：当中转区满、副手上即将被替换的**耐久不满**的球改放进背包时，
在**物品栏上方**用一串白字提醒「**当前中转区已满，本次替换弹药进入背包**」。

- 文案键：`message.more_balls.transit_full`
- 载体：`Player.sendOverlayMessage(Component)` —— 26.2 里「物品栏上方」这个方法叫这个名，
  老的 `displayClientMessage(msg, true)` **已经不存在了**（编译报「找不到符号」，翻源码才发现）
- 只在「用过的球 + 身上戴了袋子 + 中转区满」三条同时成立时才提示；
  满耐久的球、或者压根没戴袋子，都算正常去向，不打扰玩家

### 重构 · `deliverReturned` 改用返回枚举

原来是 `boolean`（安置好没有），现在返回 `Delivery`，
把「去了哪儿」这件事告诉调用方：`AMMO`／`TRANSIT`／`INVENTORY`／
`INVENTORY_TRANSIT_FULL`（要提示）／`NOWHERE`（掉地上）。
两处调用方都同步了：`BallAmmoAutoLoader`（换弹）与 `BallProjectile`（空气动力球回收）。

## [2.0.3] - 2026-10-07

### 修复 · 切换弹药没把副手的球换掉（2.0.2 我把意思读反了）

**2.0.2 我读错了作者的意思。** 作者原话里的「**不能**」是在**描述当前的问题**
（切换弹药做不到替换），我却当成了要加的限制，还在 `BallAmmoAutoLoader` 里把「不介入」写死、
加了注释强调「别放宽」—— 方向正好相反。

作者实测反馈：**副手拿了个掉耐久的空心铁球，切到木球 / 铁球 / 圆石球，副手都不换。**

现在按真实需求改成 **「副手的弹药跟着轮盘选的种类走」**：

| 副手拿着 | 动作 |
|---|---|
| 空的 | 从袋子抽一颗选中种类的放进去 |
| **别的种类的球** | **换掉** —— 旧球收回袋子中转槽（收不下退背包、再不行掉地上），换上选中种类的 |
| 就是选中种类的球 | 不动（手上这颗按玩家的来） |
| 非球物品（火把之类） | 不动 |

两个安全措施：

- **换之前先确认袋子里抽得到目标种类的球**，抽不到就整段不动 —— 不白收走玩家副手那颗
- 旧球**一定收好**（中转槽 → 背包 → 掉落），绝不凭空消失 —— 那是玩家的东西，多半还是用过的球

## [2.0.2] - 2026-10-07

### 变更 · R 键展开轮盘的门槛 0.5 秒 → **0.2 秒**

作者指定。配合「按住显示、松手关闭」的交互，现在轻搭一下 R 就出轮盘。

### 变更 · 把「切换弹药不许改副手手上的球」钉成硬规则

作者指定：**副手拿着别的低耐久弹药时，切换选中弹药不许把那颗换成新选中种类的满耐久球**
—— 轮盘只负责改「选中什么」，不负责改「手上有什么」；那颗旧球是该先打出去的。

核对过现状：这条**本来就没被违反** —— `SelectAmmoPayload` 只写 `selected_ammo` 一个附件，
`BallAmmoAutoLoader` 也要求「副手为空」才介入（副手有东西就整段退掉）。
但为了防止以后被改宽，做了两件事：

- `BallAmmoAutoLoader` 第②步的判断处**把这条规格写在注释里**，并点明
  「别为了『自动换成新选的弹药』把条件放宽 —— 那正是作者否掉的行为」
- `BallAmmo.swapHeldAmmoForLowestDurability` 顺手去掉一个无效动作：
  遍历背包时会把**副手槽自身**也算进候选，于是可能出现「拿副手那颗换副手」，
  加一句引用比较跳过它

## [2.0.1] - 2026-10-07

### 调整 · 【熔融物烧伤】图标：按作者的两轮细化描述重做

- **第一轮**（作者）：铁锭放稍微靠上的位置、上半部分是正常铁锭、下半从中心到边缘变黄再迅速变红、
  最下方的角做出融化流下来的质感、最下面的边界上有红热铁水堆起的小堆
- **第二轮**（作者）：**铁锭缩小**一些、红热质感扩展到**两条向下的边的全部长度**、
  只有**上边两条边连成的三角形**是原本材质、向下逐渐红热、再向下变成**明黄**、
  两条向下的边有**好几处滴落**、最下面流一摊**暗红明黄交错混合**的液体

最终做法：

- **铁锭缩小**：量出原版铁锭实占 16×12，**最近邻缩到 12×9**（取代表像素，不做重采样）
- **顶部三角保持原色**：占铁锭高度上 **40%**，像素与原版逐点一致
- **向下红热 → 明黄**：40%~75% 由原色过渡到红 (238,42,14)；75%~100% 再到明黄 (255,230,78)
- **下边 4 处滴落**：量出铁锭每列最深的像素，取「靠下边 + 间隔 3 列」的 4 处，各往下滴 2~3 格
- **底部一摊**：y 15~17 三层，暗红 (170,25,8)／红／橙／明黄 按坐标哈希**交错混合**，
  边缘压暗红、中间偏亮

> 中间那版的问题：原色区只占 1/3（三角没体现出来）、滴落列取了 8 处（像整条边都在滴）、
> 液摊成条纹状。三条都在这一轮改掉了。

> **踩到的部署问题**：第一次装 2.0.1 时作者正在游戏里，`mods` 里的旧 jar 被进程占用，
> 部署脚本删不掉、卡在中途。**游戏运行时没法替换 jar** —— 这条记进交接单第 21 条。

## [2.0.0] - 2026-10-07

### 新增 · 状态效果【熔融物烧伤】

作者指定的一整套规格，英文 id `molten_burn`：

- **五级**，持续时间内让拥有者一直烧着，每秒结算 **2 / 4 / 7 / 10 / 15** 点伤害
- 伤害是**火焰伤害，但不受火焰保护减免**；抗火效果与天生火焰免疫照样挡得住
- **挂上去时按目标当场的情况算**：时长 = 基础时长 × 目标身上的**金属装备数**；
  等级 = 目标**护甲值 ÷ 15**（向下取整，不超过五级）
- 图标：原版铁锭烧红、下半熔融、底边两点铁水；粒子用亮红色
- **暂时不做对应的药水**（按作者要求求），效果由球的【熔融】词条触发

> **实现要点**：原版的「火焰保护减免」与「抗火免疫」都挂在伤害类型的 `minecraft:is_fire`
> 标签上，绑在一起、没法只满足一半。所以这里用**自己的伤害类型** `more_balls:molten_burn`
> ——它不进那个标签，火焰保护自然不减免；抗火与火焰免疫则在代码里**手动判定一次**补齐那半边。

### 新增 · 空心铁球【熔融1000】与【感应】

- 新增底层词条 **【熔融1000】**（`BallProfile.moltenThreshold`，默认 `NOT_MOLTEN`）：
  热量攒到 1000 之后，击中目标挂上熔融物烧伤（基础时长 1 秒）
- 空心铁球同时补上 **【感应】**（1 级）—— 它原先只有磁吸、攒不了热量，
  也就永远够不到 1000 那个门槛；现在两条连起来了

### 变更 · 词条体系分成两层

- **常显**：只给词条名（`【坚固3】`、`【感应】`…）
- **按住 Shift**：在词条下面**追加说明**（缩进一行）——【磁性】【融化x】【感应x】三条的说明挪进了这一层

### 变更 · 文案与命名

- **【探寻】拆成独立词条【磁性】**，常显 `【磁性】芜——吸走了`，正经说明收在 Shift 里
  （`tooltip.more_balls.entry.prospect` 已移除）
- **雪球系列改用连字符**：`雪球_碎石` / `雪球_铁粒` / `雪球_金粒`
  → **`雪球-碎石` / `雪球-铁粒` / `雪球-金粒`**
  （物品 id 仍是下划线写法 —— Identifier 只允许 `[a-z0-9_.-]` 且 mod id 禁连字符，这是另一回事）
- **【感应】确认为底层词条**：不写就是没有；`【感应】` 与 `【感应1】` 都指 1 级、默认 1 级

### 新增文件

`ModEffects`（效果注册）／`MoltenBurnEffect`（效果本体与施加逻辑）／
`data/more_balls/damage_type/molten_burn.json`／
`assets/more_balls/textures/mob_effect/molten_burn.png`

## [1.9.2] - 2026-10-07

### 调整 · 木球 / 圆石球的明暗调暗一档

作者反馈「是有点亮了」，把亮度系数从 `0.75 + 0.45 × n·L`（0.75~1.20）
收到 **`0.66 + 0.40 × n·L`（0.66~1.06）**。

实测平均亮度：

| 球 | 原图 | 本版 | 变化 |
|---|---|---|---|
| 木球 | 124 | 110 | −11% |
| 圆石球 | 117 | 104 | −11% |

做法上有个细节：**从备份的原图重新调制**，而不是在上一版的产物上再乘一次系数 ——
否则两版系数会相乘，既难预测也难回退。弩贴图里的球同样跟着更新。

## [1.9.1] - 2026-10-07

### 变更 · 木球 / 圆石球也加了球面明暗

作者要求求：把现有的木球、圆石球纹理也加明暗。

用的是与铁球金球**同一套光照**（光源在左上前方，按球体法线算 `n · L`），差别只在基准：

- 铁球金球的源素材（原版铁块 / 金块）本身很亮，所以用 `0.62 + 0.5 × n·L`（压暗后仍够亮）
- 木球 / 圆石球的原图偏暗，基准提一档：**`0.75 + 0.45 × n·L`**（约 0.75~1.20），
  免得整体变黑
- **原有像素与形状一点没动**，只按法线乘了亮度系数；圆外与半透明边缘原样保留
- 弩贴图里的木球 / 圆石球同步改（球区域 x 2..7 / y 2..7，用新球 12×12 降采样填入）

备份：`E:\ds用\MCmod编辑用\_archive\贴图备份-木球圆石球-2026-10-07\`

## [1.9.0] - 2026-10-07

### 修复 + 调整 · 铁球金球贴图：尺寸改回 12 像素、加球面明暗

上一版（1.8.9）我把球做成了 14×14，**比其它球大**。量过一遍才确认标准尺寸：
**所有球都是 12×12、范围 x 2..13 / y 2..13**（木球、圆石球、空心铁球、三种雪球无一例外）。

- **尺寸**：直径 14 → **12**（圆心 7.5、半径 6），与其它球对齐
- **明暗**：作者松口加了球面光照 —— 按球体法线算（光源在左上前方，
  `ndotl = n · L`），亮度系数 `0.62 + 0.5 × ndotl`（0.62~1.12），
  把原版纹理的像素**乘上这个系数**。**颜色仍全部来自原版铁块/金块，只做明暗调制**，
  没有自己调配色
- 高光由 5 个点减到 **3 个点** —— 光照本身已经在左上产生亮区，不必再堆
- 弩贴图里的球同步改：球区域 x 2..7 / y 2..7，用新球 **12×12 降采样**填入
  （每个目标像素取源 2×2 的左上角），保留球面明暗；同样只换颜色、不动形状与 alpha

### 备忘

**这些尺寸是量出来的，不是猜的** —— 下次做新球的贴图，直接对齐 **12×12 / x 2..13** 这个标准。

## [1.8.9] - 2026-10-07

### 变更 · 铁球 / 金球贴图改成从原版纹理取材

作者要求求：**严格采用从原版铁块、金块截的图**，只允许加少量高光凸显球体。
这是「素材来源」规矩立起来之后的第一次实操。

做法：

- 从 `minecraft-patched-*.jar` 取出原版 `assets/minecraft/textures/block/iron_block.png`
  与 `gold_block.png`
- 用半径 7.5 的**圆形遮罩**裁出球体，**圆内像素原封不动取自原版纹理**
  —— 不调色、不打光、不加渐变
- 只在左上角叠 **5 个点**的白色高光（叠加强度 0.85 / 0.85 / 0.55 / 0.55 / 0.35），
  这就是「少量高光」的全部
- 金球因此自带原版金块那种斜向明暗，立体感是原版纹理自己给的，不是我画的
- 顺带查到：**弩拉满时显示装载的球**用的是另一套贴图（`crossbow_ball_*.png`，
  是「弩身 + 球」的整张图，不是单独一个球）。拿木球那张做逐像素 diff 定出
  **球区域 = x 2..7 / y 2..7 的 6×6 圆**，再用新球贴图的对应像素换掉颜色 ——
  **只换颜色、保留原有形状与透明度，没有重采样、也没有重画**，
  否则会出现「物品栏里是新球、弩上装的还是旧球」这种不一致

改前的两张贴图 + 原版两张源纹理都备份在
`E:\ds用\MCmod编辑用\_archive\贴图备份-铁球金球-2026-10-07\`（要回滚直接覆盖回
`src\main\resources\assets\more_balls\textures\item\` 即可）

## [1.8.8] - 2026-10-07

### 变更 · 轮盘去掉自绘的圆底，只留分割线

作者立了一条硬规矩（见交接单第五节「素材来源」）：**优先用原版与已装 mod 的现成素材，
严禁自己画自己写，找不到就问**。照这条回头自查，全模组只有一处明确违规 ——
轮盘里那些「用 `fill` 一行行拼出来的圆盘底 / 半圆底」
（原版 GUI 精灵里没有大圆盘或圆环、Curios 只有 16×16 的槽位小图标，确实没有现成替代）。

作者给出的处置是「**只留下分割线（包括中间那两个翻页的）**」，于是：

- 删掉 `renderDisc`（逐行拼出来的大圆盘底）与 `COLOR_DISC`
- 中心区不再填左右半圆的底色（连带删掉 `COLOR_HALF` / `COLOR_HALF_DISABLED` /
  `COLOR_HALF_HOVER`）：只画一条**竖直分隔线**把两个翻页键分开，
  可不可用靠**文字颜色**区分、悬停变金色
- 保留：各格图标（原版 `graphics.item`）、三行文字（原版字体）、全屏轻压暗、
  以及槽位悬停的小高亮块（原版 GUI 里槽位悬停也是这么画的，属原版惯例）

## [1.8.7] - 2026-10-07

### 修复

- **空气动力球回收的球没进收纳袋** —— 根因在 `BallPouchHelper.findPouch`：
  那个方法**只扫背包**（`player.getInventory()`），而袋子现在装在**饰品栏**
  （背饰 / 腰带 / 护符），于是它返回空，回收流程就一路落到背包去了。
  这是 1.8.0 加 Curios 槽位时留下的隐患 —— 当时只把「统计弹药」那条线
  （`allPouchStacks`）补上了饰品栏，**「找袋子收球」这条线漏了**，
  于是静默失效了六版。现在 `findPouch` 扫完背包会再问一遍饰品栏

### 变更

- **收球 / 取球改成认「所有袋子」**：`deliverReturned`（空气动力球回收）、
  `giveToPlayer`（右键拾起）、`takeSameKind`（消耗同类）、`hasSameKind`、`allBalls`
  全部从「只看第一个袋子」改成遍历 `allPouchStacks` —— 背饰 / 腰带 / 护符各戴一个时，
  第一个装满了能往第二个里放，找同种弹药也不会翻一个袋子就放弃

## [1.8.6] - 2026-10-07

### 修复

- **轮盘每行字数的算法搞错了** —— 上一版按「字符数」截断（`String.length()`），
  而作者说明的是**显示宽度**：**每行 10 个字 = 20 个半角位**，汉字占 2、数字与字母占 1。
  按字符数算时混排的行会被误判（`【基础伤害】3` 实际 13 位、却按 7 个"字"在算），
  多词条的特性行常常被截得过短。
  现在 `limit()` 逐字累计显示宽度（按 Unicode East Asian Width，CJK 汉字与全角标点算 2），
  预算 **20 位**，超出才补 `..`
- 半径放宽：文字块 78 → **84**、底盘圆 108 → **112**。按 20 位预算，最宽一行
  （10 汉字 + 两个数字 ≈ 61 像素）在半径 78 处的弧距正好也是 61 像素，太贴；
  移到 84 后弧距 66 像素，留出余量

## [1.8.5] - 2026-10-07

### 变更 · 轮盘文字改成「一坨三行」，并去掉【蓄力】

- **文字不再按半径散成三层，而是一整个块**：名称 / 基础属性 / 特性竖着排三行、
  按实际行数整体居中贴在图标外侧。散着放时三行各自居中，横向上会互相错开压住；
  成块之后行与行、格与格都不会再撞
- **每行最多 10 个字**（超出截断补 `..`），三行统一字号 **0.6**。这个字号是算过的：
  10 个汉字约 54 像素宽，而半径 78 处相邻两格的弧距是 61 像素 —— 塞得下且留 7 像素余量，
  再大一号就会跟邻格压上
- 文字块只有一行或两行时（没属性 / 没特性）按实际行数居中，不留空行
- **轮盘里去掉【蓄力】** —— `BallTooltip` 新增 `Kind.CHARGE` 类别：物品提示照旧显示蓄力，
  只有轮盘跳过它（轮盘里挑的球都是拿弩打出去的，蓄力在那儿没有意义）

### 细节

- 半径：图标 46、文字块中心 78，底盘圆 108（比上一版的 114 收了一点）
- 删掉不再需要的按像素宽度截断逻辑（`fit`）与三个层级字号常量

## [1.8.4] - 2026-10-07

### 变更 · 轮盘改成「8 位一圈 + 中心翻页盘」

作者指定：

- **一页 8 个弹药位**，沿圆周均匀铺开（每 45° 一个）—— 不再在一圈里塞 10 个位置
- **中心留一个圆**，用一条竖直中线切成**左右两个半圆**：**左半 = 上一页、右半 = 下一页**
  - 首页 / 末页对应的半边画灰、点不动；鼠标压上去对应半边高亮
- 翻页键从圆周上撤走，圆周上那 8 个位置**全是弹药**

### 细节

- 半径整体重排（中心圆 32、图标 46、名称 60、属性 72、特性 84，底盘圆 114）——
  中心多了个圆，外圈就得往外让
- **每层文字加了宽度上限**（名称 42 / 属性 50 / 特性 58），按该半径处相邻两格的弧距留余量，
  超出截断补 `..`。一圈 8 份文字不限宽必然互相压
- **数量从名称里挪到图标右下角**（与原版物品格的画法一致）—— 给名称腾宽度，
  否则「雪球_金粒 x12」这种必然撞到邻格

## [1.8.3] - 2026-10-07

### 修复

- **轮盘「闪一下就没了」** —— 1.8.2 我在 `BallPouchKeys` 里多加了一道「第二道保险」：
  松手分支里也调一次关闭。问题是**界面打开时 `KeyMapping.isDown()` 会变成 false**
  （GUI 一开按键状态就不再更新），于是轮盘刚弹出来就被这道保险当成「已松手」关掉。
  现在改成：**轮盘开着时 `tickRadialMenu` 直接早退**，松手检测全部交给
  `RadialMenuScreen` 用 GLFW 原始键状态（`InputConstants.isKeyDown`）做，那边不受界面影响。
  （坑记进交接单第 19 条：**GUI 打开时不要信 `KeyMapping`**）

### 变更 · 副手栏上方那颗格子（HUD 重做）

按现场纠正重做，早先两个东西都删掉：

- ~~自己复制的「常驻副手栏」~~ —— 原版已经有副手栏，再画一个纯属重复
- ~~带物品名的大黑框弹药栏~~ —— 作者只要图标和数量

现在是：**在副手栏位置的正上方复制一个与副手栏同款的单格**（同样用原版精灵
`hud/hotbar_offhand_right`），格子里放**当前选中弹药的图标** + **收纳袋里这种球的总剩余数**
（压在右下角，与原版物品格画法一致）。拿弩且挑过弹药时才出现，间距 3 像素、两块不重叠。

## [1.8.2] - 2026-10-07

### 变更 · 轮盘与 HUD 按现场反馈调整

- **轮盘改成「按住显示、松手关闭」** —— 松手时指针停在哪种弹药上就顺手选中它；
  点选保留（点翻页键只翻页、不关菜单）。判定用的是 **GLFW 原始键状态**
  （`InputConstants.isKeyDown`）而不是 `KeyMapping.isDown()` ——
  界面打开时后者不一定还在更新，一旦停在「按下」上不落地，松手就永远检测不到；
  另外在 `BallPouchKeys` 的松手分支里也补了一次关闭，两边都调是幂等的
- **轮盘只占一个圆** —— 圆内才有底盘（逐行 `fill` 拼的近似圆，半径 104），
  圆外只轻轻压暗一层（`0x38000000`），正常游戏画面保留，不再整屏压黑
- **每个位置改成三层信息**（由内到外）：**图标 + 名称（带数量）** → **基础属性** → **特性**；
  特性**只显示词条名**（`【坚固3】` 这种中括号部分），不再把整句说明塞进轮盘
- **弹药栏挪到副手栏正上方** —— 左边缘与副手栏对齐、上方留 4 像素缝，
  不再横向错位；尺寸与间距抽成常量

### 新增（源码）

- `BallTooltip.java` —— 词条生成从 `BallItem.appendHoverText` 里抽出来，
  **物品提示与径向菜单共用同一份**。两处要显示的本来就是同一批词条
  （伤害 / 坚固 / 融化 / 磁吸 / 变形 / 点金 / 感应 …），抄第二份迟早对不上。
  词条按 `BASIC` / `TRAIT` 分类，`nameOf()` 负责截出 `【…】` 那一段

## [1.8.1] - 2026-10-07

### 修复

- **长按 R 弹不出轮盘** —— 1.7.0 我给轮盘加了一道「身上有收纳袋才弹」的守卫，
  它要靠**客户端**去查 Curios 饰品栏：袋子装在饰品栏时背包里扫不到，
  客户端这条查询一旦拿不到数据，守卫就一直拦住轮盘。这道守卫本来就没人要求，
  现在整个去掉 —— **轮盘随时能弹**（身上没袋子时弹出来是空的，但至少不再是死的）。
  另外留了一条诊断日志：长按判定达标时会打印「身上袋子数」，
  下次真出问题，翻 `logs/latest.log` 就能看出走到哪一步断的

- **用弩时副手栏不常驻** —— HUD 原先把两个条件捆在一起（`主手是弩` **且** `选过弹药`）
  才画，于是没选过弹药时连副手栏一起消失。按作者 1.6.0 的原始规格拆开：
  **主手拿弩就常驻副手栏**，选过弹药才在它上方多加一条弹药栏

> 排查备注：这两个功能「没实现」不是注册问题。`debug.log` 里 FML 的订阅清单显示
> `BallPouchKeys.onClientTick → game event bus`、`BallPouchHud.onRegisterLayers →
> event bus of mod more_balls` 全部订阅成功，`@EventBusSubscriber` 工作正常。
> （一条经验：`debug.log` 里 mod 总线订阅印的是 `to the event bus of mod xxx`，
> 游戏总线订阅印的是 `to the game event bus`，两者用词不同，搜日志时别只搜 modid ——
> 类名 `...moreballs.client.X` 里没有下划线，只搜 `more_balls` 会漏掉。）

## [1.8.0] - 2026-10-07

### 新增 · 收纳袋能戴在背饰 / 腰带 / 护符三个位置

之前收纳袋只实现了 Curios 的 `ICurioItem`，实际上**一个槽都进不去**。原因有两层，
叠在一起才看得出问题：

1. **物品得进标签才让放。** Curios 的槽位自带 `validators: ["curios:tag"]` ——
   「物品必须出现在 `#curios:<槽位 id>` 物品标签里」才允许放入，而本模组从没提供过这类标签。
2. **槽位注册了 ≠ 玩家有格子。** Curios 的预设槽位默认**不加到任何实体上**，
   要由数据包加到玩家身上。实例里只有精妙背包提供了 `back`
   （`data/sophisticatedbackpacks/curios/entities/entities.json`）——
   这就是「饰品栏只剩个背饰」的由来。

现在两件事一起补齐：

- **给玩家加三个槽位**：`data/more_balls/curios/entities/player_slots.json`
  声明 `back` / `belt` / `charm`。`replace` 为 false，所以与精妙背包那份是**合并**
  而不是覆盖 —— 背包与收纳袋都能进背饰格。槽位默认各 1 格（Curios 的 `size` 缺省值）
- **让收纳袋能进这三个槽**：`data/curios/tags/item/{back,belt,charm}.json`，
  三份都引用本模组的 `#more_balls:ball_pouches`（`data/more_balls/tags/item/ball_pouches.json`
  登记七个等级）—— 以后加新袋子只改那一个标签

### 变更

- `BallPouchHelper.allPouchStacks()` 改成遍历饰品栏里**所有**收纳袋
  （原先只取 `findFirstCurio` 那一个）。三个槽位可以同时各戴一个袋子，
  统计弹药、找最低耐久弹时不能漏掉第二个袋子里的球

## [1.7.0] - 2026-10-07

### 新增 · 副手的收纳袋 = 随身弹药仓

作者指定：**副手拿着收纳袋时，右键不再打开界面**，但袋子照常能用。

- **副手的袋子不开界面** —— 副手在本模组里是「弹药位」，袋子摆在那儿就是当弹药仓用的。
  界面入口留在 **主手**（想看内容物就把它拿到主手右键），右键从此不跟弩和球的操作打架
- **副手的袋子照常能用轮盘挑弹** —— 径向菜单统计的是身上**所有**收纳袋
  （背包 / 快捷栏 / 副手 / 饰品栏），所以没装 Curios、或者没往饰品栏里放的玩家，
  把袋子放副手一样能选弹药，与戴在饰品栏里一视同仁
- **轮盘改成「身上有收纳袋才弹」** —— 以前不管有没有袋子，长按 R 都会弹出一个空菜单；
  现在没有袋子就不弹

### 按键归属（一次说清）

| 操作 | 作用 | 生效条件 |
|---|---|---|
| **R**（长按 0.5 秒） | 展开径向菜单挑弹药 | 身上有收纳袋 —— 背包 / 快捷栏 / **副手** / 饰品栏任一 |
| **G** | 打开袋子界面 | **只认饰品栏** —— 袋子拿在手里（主手或副手）时按 G 不生效 |
| **右键** | 打开袋子界面 | **只认主手** —— 副手的袋子右键不开 |

---

## [1.6.0] - 2026-10-07

### 新增 · 弹药轮盘与自动装填

作者指定的整条「选中弹药 → 不持弹也能射」链路，一次做完：

- **R 键长按 0.5 秒**展开径向菜单：
  - 一圈 10 个位置均匀铺开，**正右是「下一页」、正左是「上一页」**，中间一条垂直分隔线
  - 首页 / 末页对应的翻页键画成灰色且不可交互
  - **点翻页键只翻页、不关菜单**；点任一种弹药即选中并关闭
  - 每格内容分内外两层：**球图标靠圆心、名称与数量靠外**，字号缩到 0.75
  - 弹药按**数量从多到少**排列
- **选中后不必副手持弹**：主手拿弩、弩未装填、副手为空时，自动从收纳袋抽一颗
  选中的球放进副手，弩照常装填与发射
- **消耗顺序按耐久从低到高** —— 先把用过的旧球打出去（`takeLowestDurability`）
- **HUD**：用弩时副手栏常驻（用原版精灵 `hud/hotbar_offhand_left/right`），
  正上方加一条弹药栏，显示选中弹药的名字与剩余数量
- 新按键 **R**（展开轮盘），G 键（打开袋子）保持不变

### 技术要点

- 选中弹药存在玩家身上的 `selected_ammo` 附件并**同步到客户端**（HUD 要用）
- 网络包新增 `select_ammo`（客户端选中 → 服务端写数据）
- HUD 用 26.x 的 **GUI 层**机制挂到所有原版层之上（`registerAboveAll`），
  不需要知道原版快捷栏那层叫什么 id，也不用 Mixin 改 `Hud`
- 自动装填完全不碰弩的类，只往副手塞弹，全程走原版流程，不会跟别的模组冲突
- 顺手抹平的两处 26.x API 改名：`Options.hideGui` → `Hud.isHidden()`、
  `Minecraft.screen` → `Minecraft.gui.screen()`
## [1.5.0] - 2026-10-07

> **说明**：本版**未单独发布**。构建产物 `[更多球] More_Balls-1.5.0.jar`
> 与 1.6.0 的 jar 逐条目比对完全一致（源码当时已经包含轮盘那一批），
> 只是版本号判断从 1.5.0 改口成 1.6.0（加机制算大版本）。
> 这条记录的是 1.4.8 之后的那一批改动。

### 新增

- **魔丸收纳袋界面改版**（作者指定的「两个箱子叠起来」结构）：
  - 上面一个带标题「**备用区**」的槽位区，下面一个带标题「**中转区**」的槽位区，
    底下接玩家物品栏 —— 那条第二个标题栏本身就是两段的分隔，不再另画线
  - 标题区、槽位行、玩家背包全部取自原版容器纹理 `generic_54.png`（不自己画）
  - **行数随等级变**：1 级 1+1 行、2~4 级 2+2 行、5~7 级 3+3 行
  - 每段按格数向上取整占位，**末行用不到的格子从右往左用银灰色盖住并禁止交互**
    （例如 2 级 12 格 = 第 2 行只占 3 格，右边 6 格盖灰）

- **升级时保留袋子里的球**。有形状配方本身不保留数据组件，所以加了合成事件监听：
  合成出更高级的袋子时，从合成格里找到输入的低级袋子，把内容物原样搬过来。

- **Curios 饰品联动**：
  - 收纳袋可以挂在饰品栏（`belt` / `charm` 等槽位）
  - **G 键**打开饰品栏里的袋子（服务端开界面，客户端只发请求）
  - 挂在身上时**自动收纳**身边停着的球（2 格内、每 10 刻扫一次、有空格才收）

### 兼容性

- Curios 只做 **compileOnly** 依赖，运行时用 `ModList` 判断：
  装了就用带饰品能力的物品类，没装就用普通类。JVM 懒加载保证没装时
  不会去解析 Curios 的接口，**所以「没装 Curios 也能正常玩」这条一直成立**。
- 按键用了不带 `InputConstants.Type` 的三参数构造 —— 那个常量在两条线上改过名
  （26.2 是 `KEYSYM`、26.3 是 `KEYBOARD`），用三参数构造可以一条代码兼容两版。

### 待办

- 用弩时副手栏常驻 + 上方弹药栏
- **R 长按 0.5 秒**的径向菜单（10 位置/页、左右翻页键、球图标靠圆心）

## [1.4.8] - 2026-10-07

### 修复

- **「备用区」标题显示的不是「备用区」** —— 第一个标题区的内容跟着界面标题走，
  而界面标题当时传的是**物品名**（上一版只改了 Screen，没改真正传标题的那处）。
  现在打开界面的地方统一改传 `container.more_balls.ball_pouch`（备用区）翻译键，
  与第二个标题区的「中转区」各管一段。
## [1.4.7] - 2026-10-07

### 新增

- **两段式标题**：界面按作者说明的做成「两个箱子界面叠起来」的样子 ——
  上面一条标题区写「**备用区**」、接弹药段、中间再来一条**同款标题栏**写「**中转区**」、
  接转运段、最后是玩家物品栏
- 中间那条标题栏**同时充当两段的分隔**，所以把上一版画的那条分隔线去掉了
- 语言文件补 `container.more_balls.ball_pouch`（备用区）/ `.transit`（中转区）
## [1.4.6] - 2026-10-07

### 修复

- **标题栏被贴成了格子** —— 画标题栏时误用了取槽位区（`v = 17`）的辅助方法。
  原版纹理的 `v = 0 ~ 17` 才是标题区（实心），改成从那儿取
- **盖灰留缝** —— 多画的那圈 `outline` 描边就是那道缝。去掉，只留 `fill`，
  并从 `slot.x - 1` 起铺满 **18×18**（原版槽位内容区 16 + 外框 1），相邻格子正好相接
## [1.4.5] - 2026-10-07

### 变更

- **界面尺寸改成随等级变**（上一版按恒定尺寸做，判断错了）：
  每段**行数 = 向上取整(格数 ÷ 9)**，所以 1 级是 1+1 行、2 级是 2+2 行、满级是 3+3 行，
  界面高度跟着变
- 每段的行**照样占满 9 格宽度**，用不到的位置在菜单里标成「不激活」：
  界面上从右往左涂银灰，`isActive()` 返回 false（**放不进也拿不出**）

| 等级 | 每段格数 | 每段行数 | 末行情况 |
|---|---|---|---|
| 1 皮革 | 9 | 1 行 | 满 |
| 2 铁 | 12 | 2 行 | 用 3 格，右边 6 格盖灰 |
| 3 金 | 15 | 2 行 | 用 6 格，右边 3 格盖灰 |
| 4 绿宝石 | 18 | 2 行 | 满 |
| 5 钻石 | 21 | 3 行 | 用 3 格，右边 6 格盖灰 |
| 6 黑曜石 | 24 | 3 行 | 用 6 格，右边 3 格盖灰 |
| 7 下界合金 | 27 | 3 行 | 满 |
## [1.4.4] - 2026-10-07

### 修复

- **界面尺寸与原版对不齐** —— 根源是我自己在两段之间塞了 10 像素空隙，
  纹理一旦对不上就只能分段拼接，于是又顺手写了一套拼接逻辑（自己给自己挖坑）。
  现在标题栏 18 → **17**（原版尺寸）、两段间距 → **0**、玩家区 → **96**，
  满级界面高度正好 **221 = 原版大箱子**；背景从分段拼接改成**一行 `blit` 整块贴**
- 图标：带子整体右移一格
## [1.4.3] - 2026-10-07

### 修复

- **界面只有格子、没有背景** —— 上一版删自绘代码时删过头了：
  `AbstractContainerScreen` 的默认渲染**不会自己画背景**，得子类提供。
  现在覆盖 `extractBackground`，照原版 `ContainerScreen` 的做法贴容器纹理
  `generic_54.png`，按实际行数分段取（标题栏 / 槽位行 / 玩家背包）
- 图标：带子改成**两端都落在主体的上角** —— 左端接左上角、往上拱起、中段放平、
  再落回右上角，不再一路飞到画面角上
## [1.4.2] - 2026-10-07

### 变更

- 图标：带子改成左端接主体**左上角**，上升途中**中段放平一小段**（那个「弯」就在这），
  再收到右上角；主体（三面明暗 + 铁底 + 扣子）没动
## [1.4.1] - 2026-10-07

### 变更

- 图标：主体挪到左下，带子从主体右上角斜着伸向右上，扣子在正面中央
## [1.4.0] - 2026-10-07

### 变更

- 图标改成**横躺的长方体**：宽 10 × 高 7 的主体，顶面最亮、正面次之、右侧面最暗，
  左侧 1 像素带子，扣子在正面中央
## [1.3.9] - 2026-10-07

### 变更

- 图标：长方体主体，三个面明暗分开（**顶面最亮**、正面中等、右侧面最暗）、带子 1 像素、
  下 1/3 铁底，铁底与皮革之间留一条暗色分界线
## [1.3.8] - 2026-10-07

### 变更

- 图标改成**腰包造型**：横向鼓形主体（右宽左窄）、左侧跨带绕成环、
  中间偏右一枚黑框金心扣、下 1/3 铁色
## [1.3.7] - 2026-10-07

### 变更

- 图标加**顶面透视**：长方体主体（顶面菱形）+ 正面皮革 + 下 1/3 铁底 + 右上跨带，
  扣子骑在带子与顶面交界处
## [1.3.6] - 2026-10-07

### 变更

- 图标按作者描述重画：长方体 + 铁底 + 右上跨带
  （这一版没留下汇报 —— 那几轮正好赶上正文输出出问题）
## [1.3.5] - 2026-10-07

### 变更

- 图标按作者草图的**带提手的包**重画：上半 2/3 是弧形提手 + 袋口（提手上带缝线）、
  扣子骑在提手上、下半 1/3 是袋子主体（带斜纹褶皱）；
  七件同一轮廓，只有上半部分随等级换色

## [1.3.4] - 2026-10-07

### 修复

- **收纳袋没贴图、没名字、配方也解析失败** —— 根因是**物品 id 注册错了**。
  `BallPouchTier.id()` 那个字段我写的是材质短名（`leather` / `iron` / `gold` …），
  而注册物品时直接拿它当 id 用，于是物品成了 `more_balls:leather` ——
  跟按 `ball_pouch` / `iron_ball_pouch` 命名的那整套资源（items 定义、模型、纹理）
  完全对不上。游戏日志里写得很清楚：

  ```
  Missing item model for location more_balls:leather
  Couldn't parse data file 'more_balls:ball_pouch'   ← 配方引用的物品根本不存在
  ```

  现在 `id()` 改成完整物品名，七件物品与七套资源一一对上。

- **界面删掉自绘，改由原版默认渲染**（作者指出：现成的东西别自己造）。
  之前用 `fill()` 手搓背景和槽位框，风格跟原版不一致、尺寸一变还要跟着维护。
  现在 `BallPouchScreen` 只剩一个构造 —— 背景、槽位、物品、提示、拖拽
  全部交给 `AbstractContainerScreen` 的默认实现。
## [1.3.3] - 2026-10-07

### 修复

- **收纳袋贴图没了（紫黑方块）** —— 26.x 多了一层物品定义文件
  `assets/more_balls/items/<id>.json`。之前只建了模型（`models/item/`）和纹理
  （`textures/item/`），**漏了这层 `items/` 定义**，游戏就不知道去哪找模型。
  补上之后 7 个等级的定义文件都齐了（本模组其它物品本来都有这个文件，只有新加的袋子漏了）。

### 变更

- **改成七件各自独立的物品**（参考精妙背包的做法）：七个等级各有自己的物品 id、名称、
  容量与资源，不再是同一件物品靠组件区分等级

## [1.3.2] - 2026-10-07

### 修复

- **收纳袋在创造模式里找不到**（作者反馈的）。
  原因：原来那个「球」分类是**标签驱动**的 —— 它每次打开时遍历物品注册表、
  只列出带 `#more_balls:balls` 标签的物品。而收纳袋不是球（本就不该进那个标签），
  于是它一个地方都去不了。

  现在**新增一个本模组专属分类「更多球」**：先按标签摆出全部球，
  再遍历本模组自己的物品注册器、把其余物品（收纳袋、碎石）补上。
  **直接遍历注册器**，所以以后再加新物品不用回来改这里。

  物品**可以同时出现在多个分类里**，所以球会既在「球」页、也在「更多球」页，不算重复。
## [1.3.1] - 2026-10-07

### 修正 —— 按作者复述的完整规格重做

上一版我有多处是「自己揣摩」的，作者把规格复述清楚后逐条改正：

**① 合成配方**（原来是我编的「皮革+线」，完全不对）
现在按作者给出的九宫格：
```
铁锭 铁锭 铁锭
皮革 箱子 皮革
皮革 木台阶 皮革
```
其中「木台阶」用的是 `#minecraft:wooden_slabs` 标签，所以各种木头的台阶都行。

**② 升级配方**（原来是「袋子 + 4 材料」的 transmute，位置和数量都不对）
现在全部按作者给出的九宫格，外圈放升级材料、正中放上一级袋子：
- 铁质：外圈铁块×3 + 铁锭×5，中心皮革袋
- 金质：外圈金块×3 + 金锭×5，中心铁质袋
- 绿宝石：外圈绿宝石块×3 + 绿宝石×5，中心金质袋
- 钻石：**外圈 8 个钻石**，中心绿宝石袋
- 黑曜石：**外圈 8 个黑曜石**，中心钻石袋
- 下界合金：锻造台 —— 下界合金锭 + 黑曜石袋 + 下界合金升级模板

**③ 图标**（原来画成了一个方块，太呆板）
按作者草图的样式重画：**皮革包的翻盖造型**（带受光面与深色缝线）、
下 1/3 是铁色、顶部一枚外圈黑中心黄金的长方形扣子。

**④ 拾取与回收顺序**（原来一律「优先塞袋子」）
作者指定的是**两条方向相反**的规则，现在各归各位：
- **右键拾起**：快捷栏最前面的空位 → 手里 → 袋子的中转槽 → 背包最前面
- **空气动力球回收**：袋子的中转槽 → 背包最靠前 → 快捷栏最靠前 → 掉成掉落物
  （附魔回收时玩家多半没空手接，所以先试图收起来）

**⑤ 消耗优先级**（原来只按「转运 → 弹药」分段取，没管种类）
作者指定：**同种弹药不看耐久，先取袋子里中转槽的同类，再取背包里的同类**。
现在 `takeSameKind` 按这个顺序找，最后才退到袋子的弹药段。

### 待办

- 合成升级时**保留袋子里的球**（有形状配方本身不保留组件，需要额外处理）
- **Curios 联动**（belt / trinkets 饰品槽、G 键打开、经过实体球自动收纳、
  用弩时副手栏常驻 + 上方弹药栏、R 长按 0.5s 径向菜单翻页选弹）
## [1.3.0] - 2026-10-07

### 新增 —— 魔丸收纳袋

球专用的收纳容器，作者指定的规格：

**等级体系**（7 级，18 格起步，每级 +3 弹药格 +3 转运格）

| 级 | 材质 | 弹药格 | 转运格 | 合计 |
|---|---|---|---|---|
| 1 | 皮革 | 9 | 9 | 18 |
| 2 | 铁 | 12 | 12 | 24 |
| 3 | 金 | 15 | 15 | 30 |
| 4 | 绿宝石 | 18 | 18 | 36 |
| 5 | 钻石 | 21 | 21 | 42 |
| 6 | 黑曜石 | 24 | 24 | 48 |
| 7 | 下界合金 | 27 | 27 | 54 |

**两段式设计**：弹药格只收**满耐久**的球、转运格只收**用过**的球。
这不只是分类 —— 它是「消耗优先拿旧的」这件事在数据层就成立的前提。

**界面**：右键打开。每行 9 格，上面弹药、下面转运，中间一条加粗分隔线。
**全部用代码画**（背景、槽位框、分隔线都按当前等级实时算位置）——
用固定 PNG 的话得准备七张不同尺寸的图，维护起来太别扭。

**升级链**：皮革 → 铁 → 金 → 绿宝石 → 钻石 → 黑曜石 → 下界合金。
前六级在合成台，**末级走锻造台**（下界合金锭 + 下界合金升级模板）。

**升级不会丢东西**：2~6 级用的是原版的 `crafting_transmute` 配方类型 ——
翻它的字节码确认过，`createWithOriginalComponents()` 会保留输入物品的全部组件，
所以袋子里的球原样带上去，只覆盖等级那一项。

**入库优先级**：捡球、以及空气动力球回收时，**优先塞进身上的收纳袋**
（快捷栏里的袋子优先），塞不下才进普通背包。

**图标**：上 2/3 皮革色、下 1/3 铁色，中间一枚黑色描边、金色中心的矩形扣。

### 待办（下一步）

- 弩装填时**优先从袋子取球**（转运段 → 弹药段）
- 英文语言
- Curios 饰品槽联动（G 键打开、径向菜单）
## [1.2.9] - 2026-10-07

### 修复

- **猪灵捡不起金球、球反而被僵尸抢走**（作者反馈的，作者也猜中了方向）。
  根因在 `onMobTick` 的分流条件：

  ```java
  if (hand.isEmpty()) {      // ← 猪灵天生握着金剑，永远不满足
      tryPickUpBall(mob);
      return;
  }
  ```

  **猪灵永远走不到捡球那段代码**，而僵尸多半空着手，所以球全被它抢走了。
  改成「**手里不是球就能捡**」—— 原版猪灵捡金锭时本来也是直接替换手里物品的
  （金剑换金锭），所以允许替换才符合原版行为。

- **被换下来的手持物不再凭空消失**：掉在脚边。
  （原版猪灵是把原物收进背包，这里简化成掉落 —— 效果等价，实现干净。）

## [1.2.8] - 2026-10-07

### 修复

- **拾取判定去掉了「静止」要求**（作者指定）。现在只要球活着、在 1.5 格内就能捡。

- **拾取判定与寻球扫描解耦**（这是我自己写错的地方）。
  作者早就定好了「1.5 格 / **每刻** / 2%」，而我在 1.2.6 加"主动寻球"时顺手在方法头部
  塞了一句节流 `if (mob.tickCount % 10 != 0) return;` —— **把你指定的每刻判定一并挡掉了**，
  实际概率掉成「每 10 刻 2%」，平均 12.5 秒才捡一颗。日志里怪物贴着球站了很久却一颗没捡起来，
  就是这个原因。现在拾取判定恢复每刻，只有我自己加的那个"决定要不要走过去"保留 10 刻节流。
## [1.2.7] - 2026-10-07

### 修复

- **手动连射被误判成多重射击**（作者反馈的）。日志里计数一路涨到 45 就是铁证：

  ```
  02:37:36.698  兜底识别：同一次发射的第 38 颗 -> 判定为附属弹
  02:37:36.848  兜底识别：同一次发射的第 39 颗 -> 判定为附属弹
  ```

  原因是我把「同一次发射」的窗口设成了 **5 刻**（当时担心原版分刻创建那几颗）。
  而**手动连射大约每 3 刻一发** —— 全落进窗口里，一整个连射被当成同一次发射，
  除第一颗外全被判成附属弹。

  窗口收到 **1 刻（严格同一个游戏刻）**。多重射击那几颗本来就由
  `CrossbowItemMixin` 夹 `performShooting` 的 ThreadLocal 序号精确处理，
  这条路只是兜底 —— **兜底宁可漏判也不该误判**。

- **怪物捡不起球**。`tryPickUpBall` 原先要求球 `isSettled()`，但那个状态很严格
  （速度 &lt; 0.03、脚下有支撑、不在脉冲保护期）。实测日志里 **`settled` 从头到尾
  没变成过 `true`** —— 于是球明明躺在怪物脚边，它却「看不见」。
  现在放宽成「**贴地且速度低**」，足够排除飞在空中的球，又不会漏掉地上的。

### 新增（诊断）

- 怪物扫描到球时打一行：`[ball] <生物> 发现可捡的球：N 颗，最近 X 格（手=空）`
- 猪灵拾起金球并交易时打一行：`[ball] 猪灵拾起金球并完成交易（特殊=...）`
  这两条频率低（前者 10 刻一次且需附近有球，后者只在真发生时），不会刷屏，
  下次再出问题可以直接看日志定位
## [1.2.6] - 2026-10-07

### 修复

- **猪灵捡不起金球**（作者反馈的）。查完的结论是：**功能本身没问题，缺的是「走过去」这一步**。

  日志里有铁证 —— 作者测试时其实成功过一次：

  ```
  [0710月2026 02:29:47.850] wclcw取得了进度[金光闪闪]
  ```

  这条成就只有「猪灵捡起金球并交易」才会解锁，说明拾取 → 特殊交易 → 成就
  整条链路是通的。

  真正的毛病在于：`tryPickUpBall` 要求球**已停稳**且猪灵**恰好站在 1.5 格内**，
  再加 2% 掷骰。而**原版「猪灵看见金锭就跑过去捡」那套 AI 是写死给 `ItemEntity`
  （掉落物实体）的** —— 我们的球是自定义投射物，压根不在它的视野里。
  结果就是只有球恰好砸在它脚边才可能被捡。

  现在给怪物补上缺的那一步：**主动走向 8 格内停稳的球**，走到跟前才掷那 2%。
  扫描每 10 刻一次（不是逐刻），避免每 tick 遍历实体列表。有手的怪都适用。
## [1.2.5] - 2026-10-07

### 清理（作者指定：删掉没用或重复的代码）

用脚本扫了一遍（28 个源文件 + 74 个资源文件），三类问题都清掉了：

**死代码 3 处**
- `BallMobAI.serverSide()` —— 定义了但从未调用
- `BallProjectile.RETURN_TICKET_RADIUS` / `RETURN_TICKET` —— 改用
  `ServerLevel.setChunkForced` 之后遗留的票据常量，已经没用

**未使用的 import 8 条**
- `BallProspecting` 3 条（DataComponents / Mth / Player）
- `BallProjectile` 2 条（DataComponents / EquipmentSlot）
- `BallThrowHandler` / `ProspectingHeatData` / `CrossbowItemMixin` 各 1 条

**高频诊断日志 3 处**（当初为排查穿墙卡顿加的，问题已解决）
- 落定判定日志、耐久变化日志（原来每次扣耐久都刷屏）、回归状态日志（每 10 刻一行）
- **保留**了低频且有长期价值的：附属弹识别、初始化完成、同刻重复扣减的异常记录

### 检查结果（无需改动）

- **重复代码**：扫了全项目，没有真正意义的坏重复。
  `new BallProfile(...)` 出现 11 次是每个球各自的配置（参数都不同），
  `if (level instanceof ServerLevel ...)` 之类是常见模式，都不该合并
- **资源文件**：74 个全部有引用，没有孤儿纹理或孤儿模型
- 仍有 **5 个过时 API 警告**（`builtInRegistryHolder` / `getSoundType`），
  属 26.x API 演进，功能无影响，暂不动
## [1.2.4] - 2026-10-07

### 修复

- **远距离扔出的球不回来 —— 是区块卸载，不是没着陆**。
  作者问「最后三发是没着陆还是卸载了」，读日志就能分辨：

  ```
  02:12:08  来源=反弹 tick=40 rolling=true pos=(149.9, 65.1, 507.7)   ← 球停在 Z≈507
  02:12:13  pos=(79.98, 72.26, 409.82)                                ← 作者已在 Z≈410
  （那几颗球此后再无任何输出）
  ```

  球停在 Z≈507、作者在 Z≈410，**直线距离约 100 格**，早就出了模拟距离。
  **它们不是没着陆，是压根没再被 tick 过** —— 区块一卸载球就冻结，自然等不落定、
  也就不会启动回归。

  **根因是我的加载挂太晚了**：票据原先只在 `homingToOwner()` 里挂，
  也就是「回归已启动」之后 —— 而球真正需要被加载的，恰恰是它停下来
  **等着落定**的那段时间。顺序反了。

  现在带【空气动力球】的球**从落地前（每 tick）就一路挂着**，判据仍是
  `returnToOwner`，普通球不参与、不浪费加载。
## [1.2.2] - 2026-10-07

### 修复

- **回归途中撞上方块卡住 —— 找到真凶了：`Projectile` 的命中链**。

  作者实测后我读了日志，那两行是决定性的：

  ```
  t=20  pos=(56.9, 70.7, 385.0)  实际速度=2.34  所在格实心=true
  t=210 pos=(57.3, 71.3, 384.9)  实际速度=4.00  所在格实心=true
  ```

  **190 刻（9.5 秒）位置只挪了 0.8 格，而速度一直显示 4.0** ——
  开关（`homingBack` / `noPhysics` / `noGravity`）**全都是对的**，速度也对，
  **就是位移不兑现**。也就是有一只「手」每刻把它按回方块表面。

  那只手就是 `hitTargetOrDeflectSelf`：投射物撞到方块时，
  **它在调用 `onHit` 之前**就会把球按到方块表面并把速度改掉。
  我之前只在 `onHit` 里 `return`，拦到的是**第二道工序**，球早在那之前就被按住了 ——
  难怪前面几版怎么调都没用。

  现在覆盖 `hitTargetOrDeflectSelf`，回归期间直接返回 `ProjectileDeflection.NONE`
  （不偏转、什么都不做），让它老老实实一路穿过去。
  穿墙的耐久代价由 `chargeForPhasing` 独立记账，不受影响。
## [1.2.0] - 2026-10-07

### 修复

- **球「卡住不回家」的真正原因 —— 它从来没落定过**。
  读了作者游戏实例的 `logs\latest.log`（**日志我自己读，不用作者去找**），
  里面 `[ball]` 那几十行有一个决定性的规律：**`settled` 从头到尾没有出现过一次 `true`**。

  回归的启动条件正是「落定」，而落定要求严格（速度 < 0.03 格/刻 + 脚下有支撑 + 不在脉冲保护期）。
  球卡进方块边缘、贴着墙打转时，速度常在 0.05~0.08 之间晃，**这个条件永远凑不齐** ——
  于是球既不落定（不启动回归）、也不碎，就那么干卡在原地。

  现在给带【空气动力球】的球加一条**兜底落定**：
  **连续 20 刻（1 秒）速度都低于 0.1 格/刻，就当它停下了，直接起飞回家。**
  阈值比严格静止宽三倍多，并且有 `returnToOwner` 守卫，普通球的落定手感不受影响。

### 记录（从诊断日志里确认无误的两件事）

- **穿墙扣耐久在工作**：日志里 `来源=穿墙` 正常出现，说明回归时确实按穿墙记账
- **多重射击识别在工作**：`[ball] 同一次发射的第 2 颗 -> 判定为多重射击附属弹` 正常输出

### 更正

- **`isAffectedByBlocks` 的误解**（1.1.9 已改注释）：翻 `Vex.isAffectedByBlocks()` 字节码，
  它其实是 `return !isRemoved();` —— 返回 `true`，**恼鬼压根没改过这个方法**。
  我先前断定「它靠这个穿墙」纯属误判，还照着改了两版
## [1.1.8] - 2026-10-07

### 调整

- **回归加速更快**：起始速度 0.35 → **0.6**，每刻加速度 0.045 → **0.09**（翻倍），
  速度上限 2.6 → **4.0** 格/刻

### 变更

- **伤害来源改为投掷者本人**（作者指定：不要挂在球上）。
  原来是 {@code thrown(球, 投掷者)} —— 那是「投射物伤害源」，来源实体仍是那颗球。
  现在按投掷者类型分派：
  - 玩家投的 → `playerAttack(玩家)`
  - 生物投的 → `mobAttack(生物)`
  - 找不到投掷者（已下线）→ 退回 `thrown`，总比没有来源好
  这样**击杀归属、仇恨归属、各类「玩家/生物击杀」判定与成就**才算在正确的对象头上 ——
  比如猪灵记恨的该是扔球的人，而不是那颗球

### 说明（未改动，确认已符合要求）

- **回收的球对作者伤害固定 1 点**：`deliverToOwner` 里用的就是 `AERODYNAMIC_SELF_DAMAGE = 1.0F`，
  与球的伤害值无关（只有伤害为 0 的球才不造成）
- **对路径上其他生物伤害正常**：走 `onHitEntity` 的常规分支，按 `this.damage` 结算
## [1.1.7] - 2026-10-07

### 修复

- **还是会卡方块 —— 这次把恼鬼的 tick 顺序也抄对了**。
  重读了 `Vex.tick()` 的字节码，它的开关是这么压的：

  ```
  2:  putfield noPhysics            ← 父类 tick 之前设一次
  6:  invokespecial Monster.tick()  ← 才是父类 tick
  11: putfield noPhysics            ← 之后再设一次
  16: invokevirtual setNoGravity    ← 重力也是每刻重设
  ```

  **恼鬼在父类 tick 的「前后各压一次」** —— 说明这些开关在父类 tick 过程里会被动到。
  而我的写法**全在事后设**，于是「这一 tick 里跑的物理」用的还是旧值，球照样被方块卡住。
  现在在 `super.tick()` 之前也压一遍，顺序与恼鬼一致。
## [1.1.6] - 2026-10-07

### 变更

- **回归改成「仿恼鬼」的走法**（作者指定的方案，替换掉上一版那个僵硬的实现）。
  上一版为了治穿墙，干脆**绕开物理引擎**手动推位置 —— 结果飞得死板、没有惯性，
  作者一句话点破：不该绕开引擎，而该换成恼鬼那种「对着目标持续加速」的走法。
  现在：
  - **方向** —— 每刻立即对齐目标（锐角转弯，不兜圈子）
  - **速度** —— 在旧速度基础上持续累加（全程加速，越飞越快，上限 2.6）
  - **物理** —— 照常交给 `move()`，惯性和位移都由引擎算
  配合恼鬼三件套（`noPhysics` / `noGravity` / `isAffectedByBlocks` 覆盖），
  就是「一路穿墙 + 朝作者加速冲过来」的效果
## [1.1.5] - 2026-10-07

### 变更（激进方案，作者指定）

- **回归期间绕过物理引擎**：前面三版一直在**引擎内部**和它斗 —— `noPhysics`、`noGravity`、
  `isAffectedByBlocks` 逐个加上去，但引擎里总有别的阻力、推挤、碰撞环节能插一手，修一个漏一个。
  这次釜底抽薪：
  1. **把速度清零** —— 于是这一 tick 的 `move()` 什么也不会移动
  2. **位置由我们自己 `setPos` 推进**
  物理引擎彻底没有插手的机会，穿墙自然「和不存在一样」
- **区块加载改用 `ServerLevel.setChunkForced`**：放弃票据那套分级，
  直接用原版最硬的强制加载。只作用**一个区块**（比票据半径 1 的 3×3 还省，更不会在外面刷怪）。
  回归结束、球被移除时都会 `setChunkForced(false)` —— 否则那一格会永久留在 forcedchunks 里

### 编译修正

- `ChunkPos` 在 26.x 是 record，字段是私有的，坐标要用 `x()` / `z()` 访问
## [1.1.4] - 2026-10-07

### 变更

- **回归转向改成立即转向**（作者指定：要锐角转弯，不要弧线）。
  之前的「保留旧速度 + 叠一点目标方向」是照着忠诚附魔调的手感，但它**拐弯半径大** ——
  球的位置一旦偏了、或者绕行方向变了，就会绕着作者兜圈子，表现就是**满天乱飞**。
  现在每刻直接朝目标方向拍一个速度，直角、锐角都在一瞬间完成。
  连带把 `RETURN_STEER_KEEP` / `RETURN_STEER_GAIN` 两个参数删掉了

### 顺带说明

- 作者反馈的「区块加载后球在原地、等过去时已经满天乱飞」是同一个原因：
  那个「绕圈」现象本来就是平滑转向造成的，换成立即转向后就不会了。
  至于球在区块未加载期间「消失」—— 那是必然的，实体不 tick 期间不渲染；
  区块加载恰恰是为了让它继续 tick，这两件事分开看
## [1.1.3] - 2026-10-07

### 变更

- **区块加载加显式守卫**（作者要求求）：票据只给**带【空气动力球】的球**挂，普通球不加载区块。
  逻辑上本来就是这样（`updateLoadTicket` 在 `homingToOwner` 里，而那里只有 `returnToOwner`
  为真才会走到），但**显式写出 `returnToOwner` 判断**，让这条规矩在代码里一眼可见 ——
  区块加载有实际开销，不能因为将来某次重构就漏给所有球
## [1.1.2] - 2026-10-07

### 修复

- **还是会卡方块**：恼鬼三件套之前只在「起飞那一刻」设一次，中途任何一步把它还原、
  或者别的逻辑碰了这些开关，球就重新被方块卡住。现在改成**回归期间每刻硬维持**
  （`homingBack` 为真时，每 tick 检查并补上 `noPhysics` 与 `noGravity`）——
  作者指定：从开始回归到重新回收为止，全程都必须带着恼鬼特性

- **区块加载没生效**：之前用的是原版的 `TicketType.ENDER_PEARL`，而那个票据是为
  「让末影珍珠本体继续存在」设计的，标志位很可能**只带加载、不带模拟** ——
  区块被读进内存了，但里面不 tick，球照样飞不出去。
  改成自定义票据类型，标志明确写全 **`FLAG_LOADING | FLAG_SIMULATION`**；
  `NO_TIMEOUT` 表示不自动过期，释放由我们自己控制（跨区块换票据、移除时释放），不会泄漏
## [1.1.1] - 2026-10-07

### 修复

- **回归穿墙时还是被减速**（作者给出的思路：给球叠加恼鬼的特性）。翻了 `Vex` 的字节码，
  它能在方块里自由穿行靠的是**三件套**，而我之前**只做了一件**：
  1. `noPhysics = true` —— move() 不做碰撞推挤（早就做了）
  2. **`setNoGravity(true)`** —— 彻底关掉重力（光让 `getDefaultGravity` 返回 0 不够）
  3. **`isAffectedByBlocks()` 覆盖成 false** —— **这才是「一进墙就慢」的真正元凶**：
     方块对这行实体的减速/摩擦仍然照算，光设 noPhysics 挡不住
  回归结束（交付 / 作者不在）时三样一起还原，不会留下一个穿墙飘着的球
## [1.1.0] - 2026-10-07

### 新增

- **回归时加载区块**（作者指定：让球能飞越未加载区域，又不至于在外面刷一堆怪）。
  做法**照抄原版末影珍珠** —— 翻了它的字节码，`ThrownEnderpearl` 里有个
  `private long ticketTimer` 字段，用的正是 `TicketType.ENDER_PEARL` 这套票据机制：
  - 用**同一个** `TicketType.ENDER_PEARL` 加票据，开销与刷怪行为和末影珍珠一致
  - **半径取 1（3×3 区块）**：够球在飞出当前块之前把下一块加载好，
    又不像传送门票据那样一次拉一大片、把外头的怪全刷出来
  - **票据跟着球走**：球每跨一个区块就撤掉旧票据、在新块挂上
  - **移除时释放**（覆盖 `onRemoval`），不会留下「球早没了、区块还挂着」的泄漏

### 调整

- **回归速度上限 1.6 → 2.6 格/刻** —— 作者反馈穿墙时还是太慢

## [1.0.9] - 2026-10-07

### 修复

- **球被打进水里之后无法回收**（两层原因叠出来的）：
  1. 水里的球**被浮力托着一直在动**，速度永远压不到静止阈值以下，
     而回归挂在「落定」之后触发 —— 掉进水里就永远等不到那一步
  2. 上一版为了治「别闪回原位」，我在回归入口加了一道「球在水里就别拉」，
     等于**把回收彻底堵死**
  现在改成：**去掉那道阻挡**，另给水里一个替代的落定条件 ——
  **连着泡够 1 秒就当它落定**，该回家回家。`tickInWater` 一出水就清零，
  所以刚掉进水里那一秒**仍然跟着水流走**，不会被硬拽

## [1.0.8] - 2026-10-07

### 修复

- **附属弹仍不碎 → 改到「第二次静止」之后再判定**（作者指定的实现时机）：
  第一次静止判定那一瞬球往往还悬在地面上方一点点、状态没稳定，检查有可能被别的分支抢先返回掉。
  现在挪到「坐实 5 刻」走完之后 —— 只要它真的停稳，就一定裂
- **回归穿墙被减速**：根因在「平滑转向」—— 它拿上一刻的速度当基准，
  而穿墙时方块阻力会把那个速度压小，于是越穿越慢。现在给速度加**下限兜底**：
  每刻算完转向后若不达本刻目标速度，按当前朝向强行补回去
- **苦力怕也会接球**（作者反馈的，很滑稽）：加了 `hasHands()` 前置判断 ——
  没手的怪不接球、也不捡球。用排除法（苦力怕 / 史莱姆 / 恶魂 / 烈焰人 / 潜影贝），
  因为原版给**每种**生物都留了主手槽，苦力怕的槽位也存在（只是永远空着、不显示），
  从槽位看不出有没有手

## [1.0.7] - 2026-10-07

### 修复

- **回归虚化没实现**：`noPhysics` 只让 `move()` 不再做碰撞推挤，
  **但投射物自己的射线检测完全不受它影响**，照样命中方块并回落到 `onHit` ——
  于是球回归时仍会撞墙、被弹开甚至撞碎。现在在 `onHit` 开头直接返回，
  回归期间不结算任何碰撞（穿墙的耐久代价由 `chargeForPhasing` 独立记账，不受影响）
- **附属弹兜底识别的窗口放宽**：从「同一游戏刻」改成「同一射手 5 刻内」——
  原版那几颗之间很可能隔着刻，同刻计数永远只看到一颗
## [1.0.6] - 2026-10-07

### 修复（附属弹识别，第四次尝试）

- **反推出的根因**：作者确认「不碎」是在干净环境测的，那就能倒推 ——
  球既然走到了落定，就**必然经过静止判定**，而判定里第一件事就是查 `multishotSide`。
  它一直是 false，说明 `CrossbowItemMixin` 夹 `performShooting` 的那两个注入**根本没生效**
  （`require = 0` 会静默跳过，所以既没报错也没日志）。

- **新增兜底识别路径**（完全不碰 Mixin）：在 `EntityJoinLevelEvent` 里，球加入世界时
  数一下「**这一 tick、这个射手已经投出几颗**」，第 2 颗起标记为附属弹。
  记录表用**强引用 HashMap**（上一版在这上面栽过：弱引用 key 会被 GC 无声清掉）。
  两条路径任一认出即算，主路径失效也还有这条兜住。

- **新增落定诊断日志**：球每次走到落定判定时打一行
  `[ball] 落定判定: multishotSide=X returnToOwner=Y toughness=Z`。

### 怎么用日志定位（重要）

测的时候出了状况，翻 `logs/latest.log` 搜 `[ball]`：

- 只有 `兜底识别：同刻第 N 颗` → 认出来了，但碎的逻辑没跑，我去查落定那一段
- 有 `落定判定: multishotSide=false` → 两条路都没认出，我换成「从装填组件数弹药数量」的判据
- 一条 `[ball]` 都没有 → 球压根没走到静止判定（速度或支撑条件不满足），换判据条件
## [1.0.5] - 2026-10-07

### 新增

- **回归期间「虚化」**（作者指定）：球在回家路上开启 `noPhysics`，**不再参与方块碰撞** ——
  之前太容易一头扎进方块里被卡住甚至撞碎，现在直接穿过去。
  代价照旧：穿墙仍按次数扣耐久，所以不是白穿。
  回归结束（交付 / 作者不在 / 进水）时会把虚化和记账状态一起清掉

### 变更

- **穿墙耐久改成按「实心段」计数**（作者给出的算法）：
  - 一堵 1 格厚的实心墙 → **扣 1 点**
  - 一堵 3 格厚、连成一片的实心墙 → 全程都在实心里 → **仍然只扣 1 点**
  - 3 格厚但中间夹着空气（实-空-实）→ 空气把它分成两段 → **扣 2 点**
  - 判据是「**从空气跨进实心**」那一下；另外路径沿这一 tick 的位移<b>采样</b>检测，
    因为回归时球一格/刻能飞 1.6 格，只看落点会把整堵墙漏过去

### 排查提示

- 上一轮「附属弹还是不碎」的结论**可能是旧版测出来的**：当时实例里 5 个版本共存
  （1.0.0~1.0.4），加载哪一份并不确定。现在实例已经干净（只剩一个 jar），
  这版（1.0.5）的识别逻辑用 ThreadLocal 夹住 `performShooting` 的生命周期，
  值得在干净环境里重新验一次
- 识别日志：`logs/latest.log` 搜 `[ball]`，能看到
  `[ball] 同一次发射的第 N 颗 -> 判定为多重射击附属弹`
## [1.0.4] - 2026-10-07

### 变更

- **附属弹识别换了第三种思路**：前两版都不行（Mixin 读 index 会静默失败、
  同刻计数的 `WeakHashMap` 被 GC 清掉）。这次改用 **Mixin 夹住 `performShooting`
  的生命周期**：进方法把序号置零、出方法清掉，区间内的第 1 颗是主弹药、之后的是复制品。
  状态存在 `ThreadLocal` 里，**生命周期由两个注入点保证**，不再依赖任何会被回收的东西。
  拿不到序号时一律当作主弹药 —— 退化了也不会崩
- **回归改成平滑转向（流畅度）**：之前每刻直接 `setDeltaMovement(方向 × 速度)`，
  球的朝向每刻硬切，飞起来一顿一顿。现在改成「**保留大部分旧速度 + 叠一点目标方向**」，
  球会画着弧线自然追上作者 —— 原版忠诚附魔就是这个手感
- **路线不再逐刻重算**：每隔 5 刻定一次方向。之前逐刻重算，贴着障碍边缘时会左右横跳，
  也是一卡一卡的来源之一，顺带省掉大量射线检测

### 修复

- **打到水里不再被硬拽回去**（作者指定）：球在水里时不启动回归，跟着水流漂是合理的。
  等它漂出水面或被冲到岸边，回归会自然接上 —— 之前硬拉会让球在水里反复抖
## [1.0.3] - 2026-10-07

### 修复

- **附属弹不碎的真正原因：我自己写的 `WeakHashMap`**。上一版把「同刻计数」的记录表
  写成了 `WeakHashMap<UUID, ShotStamp>` —— 而 `shooter.getUUID()` 每次返回的是**新对象**，
  方法一结束就没人引用它，**弱引用 key 会被 GC 回收、整条记录凭空消失**。
  于是「同一刻的第二发」时灵时不灵，附属弹基本认不出来。
  改成强引用的 `HashMap`，过期条目手动清理（超过 256 条时清掉非当前刻的）
- **回归全程无视重力**（作者补充）：判定从 `homingBack` 放宽成
  「**只要已经起飞过就一直算回归状态**」（`homingTicks > 0`）——
  哪怕中途拿不到作者（下线、切维度），也不会突然被重力拽下去

### 诊断

- 在 `BallAmmo.isSideProjectile` 里加了一条日志：认到附属弹时会打
  `[ball] 同刻第 N 发 -> 判定为多重射击附属弹`。作者测的时候如果附属弹还有问题，
  翻 `logs/latest.log` 搜 `[ball]` 就能确认识别有没有生效
## [1.0.2] - 2026-10-07

### 修复

- **【空气动力球】回归只弹一下就停**（根因，是个结构性问题）：回归逻辑原本挂在
  「静止态」那个分支里，可它自己又会把球拉出静止态（`setSettled(false)` 才能起飞）——
  于是球只飞一 tick 就掉回普通物理、落地、再判定静止、再飞一 tick……
  **现在回归独立成一段**，只要在回家路上就每刻接管，不再依赖静止态
- **多重射击的附属弹不碎、只是停下**：原先靠 Mixin 读 `shootProjectile` 的 `index` 参数
  来认附属弹，而那条注入带 `require = 0` —— **匹配失败会静默跳过**，出了事看不到任何报错。
  现在改成在 `BallAmmo` 里按「**同一刻、同一射手创建的第一颗是主弹药，之后的是复制品**」判断，
  逻辑集中在自己代码里

### 变更

- **回归逻辑按作者要求求重写**（观感参考忠诚附魔）：
  - **先找无任何障碍的路线**：沿途按 0.5 格采样检测方块，直线通就直飞
  - **绕行**：直线被挡就**往作者上方逐格试探**（最多 8 格），找一个能直通的抬头点绕过去
  - **加速飞回**：起步 0.35 格/刻，每刻 +0.045，上限 1.6 格/刻
  - **实在绕不过才穿墙**：每**新进入一格**方块扣 1 点耐久 —— 按格记账而不是按刻，
    否则在方块里待三刻就被扣三次，耐久瞬间见底，「尽量保留耐久」也就无从谈起
## [1.0.1] - 2026-10-07

### 修复

- **多重射击的附属弹碎裂时掉东西**：附属弹现在**碎裂无掉落**（作者指定）。
  主弹药的掉落不受影响
- **附属弹被【空气动力球】回收**：打附属弹标记的时候会**一并清掉回归标记** ——
  作者指定附属弹不享受空气动力球
- **空气动力球回家时进不了背包、只在作者身边弹**（根因）：球飞回来会**先撞在作者身上**，
  撞到实体就走 `onHitEntity` 结算伤害并把球弹开，于是它永远走不到「静止」那一步，
  也就永远触发不了交付。现在在 `onHitEntity` 里加了判断：**回家途中撞到的如果是作者，
  那这一下就是「到家」**，直接交付进背包，不再结算伤害、不再弹开

## [1.0.0] - 2026-10-06

### 新增

- **26.2 版本线建立**：从 26.3 的 1.38.6 完整移植，功能一致
  - 八个球：木球、圆石球、铁球、空心铁球、金球、雪球_碎石、雪球_铁粒、雪球_金粒
  - 底层词条体系：坚固 / 弹性 / 蓄力 / 重量 / 初速度 / 感应 / 融化 / 磁吸 / 变形 / 点金 / 实体尺寸
  - 弩弹药全套：球当弹药、拉满显示对应弹药的模型、多重射击与穿透、上膛优先扣最旧的那颗
  - 三个附魔：强弩、轻盈、极速、空气动力球
  - 猪灵全套：金球不结仇、被吸引、被捡起、特殊交易、金光闪闪成就
  - 怪物 AI：捡球、接球、蓄力投掷、掠夺者弩弹药
  - 点金（雪球_金粒把石头点成矿）、磁吸（空心铁球拽金属）、探寻（雪球_铁粒追踪矿物）
