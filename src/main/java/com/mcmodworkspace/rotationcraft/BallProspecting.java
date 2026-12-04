package com.mcmodworkspace.rotationcraft;

import com.mcmodworkspace.rotationcraft.entity.BallProjectile;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.tags.TagKey;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.animal.golem.CopperGolem;
import net.minecraft.world.entity.animal.golem.IronGolem;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.crafting.RecipeType;
import net.minecraft.world.item.crafting.SingleRecipeInput;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;
import org.jspecify.annotations.Nullable;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.function.BiPredicate;
import java.util.function.Predicate;
import java.util.function.ToDoubleFunction;
import java.util.function.ToIntFunction;

/**
 * 【感应】/【磁性】—— 「雪球？（铁粒）」的特殊能力。
 *
 * <h2>规则（作者指定）</h2>
 * <ol>
 *   <li>球扔出后探测<b>半径 7 格</b>范围</li>
 *   <li>范围内每格<b>金属类矿物</b>每刻提供 1 点热量</li>
 *   <li>球自身热量累计到<b>词条阈值</b>时立刻结算（融化消失 / 引雷放电），并 100% 掉 2 个铁粒
 *       —— 阈值已下沉到词条：雪球类【融化 {@link BallBehavior#DEFAULT_MELT_THRESHOLD}】(200)、
 *       空心铜球【引雷 {@link BallBehavior#THUNDER_THRESHOLD}】(120)</li>
 *   <li>范围内的<b>玩家</b>也会被加热：每穿一件金属护甲 +1/刻，手持金属装备再 +1/刻；
 *       停止被检测满 1 秒（{@code HEAT_DECAY_DELAY_TICKS} 宽限）后每刻消退
 *       {@link #PLAYER_HEAT_DECAY}（0.2）点；<b>超过 {@link #PLAYER_HEAT_IGNITE}（100）点点燃玩家</b></li>
 *   <li>范围内有<b>铁磁性装备</b>的玩家时，球的飞行路径向「最近且穿得最多」的那位偏移</li>
 * </ol>
 *
 * <h2>对接其他模组：零配置</h2>
 *
 * <h3>金属类矿物 —— 自动识别</h3>
 * <p>判据是「<b>可以用熔炉熔炼得到金属产物</b>」，所以这里不维护矿物清单，而是<b>运行时反查熔炼配方</b>：
 * 把那格方块做成物品、丢给 {@link RecipeType#SMELTING} 问一次，看产物是不是「锭 / 碎料 / 金属块」。
 * <b>任何模组只要把矿石接进熔炼配方就会被自动认出来。</b></p>
 *
 * <h3>金属装备 —— 按物品注册名判断</h3>
 * <p>护甲没法用熔炼配方反查（铁胸甲熔出来是铁粒、不是锭），所以走注册名关键字：
 * 只要 ID 里带 {@code iron} / {@code chain} / {@code gold} / {@code copper} 等金属词就算金属装备
 * —— <b>不检查 {@code EQUIPPABLE}</b>，铁镐 / 铁铲 / 铁剑这些工具同样算。</p>
 *
 * <h3>铁磁性 —— 关键字 + 可选标签</h3>
 * <p>主判据是注册名关键字（{@link #FERROMAGNETIC_KEYWORDS}），不需要任何配置；
 * {@link #FERROMAGNETIC_TAG} 是留给「命名不合惯例又想被识别」的模组的额外口子，不填也照跑。</p>
 */
public final class BallProspecting {

    private BallProspecting() {
    }

    /**
     * 检测半径（格）：超出这个范围连扫都不扫。
     *
     * <p>⚠️ **必须是 7，与 {@link #PULL_RADIUS} 一致**（作者 2026-10-09 性能修复）。</p>
     *
     * <p>原来写 15 —— 注释说「扫 15 格是为了提前看到远处的目标」，但 {@link #scan}
     * 里紧接着就有 {@code if (dist > PULL_RADIUS²) continue;}，**超出的方块当场丢弃**；
     * 下游的 {@code bestMagnetTarget} 又判了一次同样的条件。
     * 也就是说那 15 格里的外侧部分**读出来了、判定了、然后扔掉**，纯属白扫。</p>
     *
     * <p>代价有多大：{@code 15³ = 3375} 格/次，旧的 {@code SCAN_INTERVAL = 4} 刻一次，
     * 25 个球就是 **372 万次 {@code getBlockState} 每秒** ——
     * 实测 {@code prospecting} 阶段占 185.9ms / 2000 次采样，是其余四项总和的 20 倍。</p>
     */
    public static final int RADIUS = 7;

    /** 偏转半径（格）：进入这个范围才开始真正拽动轨迹（作者指定） */
    public static final int PULL_RADIUS = 7;

    /** 「磁吸」的作用半径（格）：空心铁球飞行时，这个范围内的金属会被拽向它 */
    public static final double MAGNET_RADIUS = 2.5D;

    /**
     * 「磁吸」施加的速度比例 —— 作者指定：给目标一个<b>等于自身速度一半</b>的瞬间速度。
     */
    public static final double MAGNET_SPEED_RATIO = 0.5D;

    /**
     * 融化时必掉的铁粒数量。
     *
     * <p>（球自身的热量上限已经下沉到「融化」词条
     * {@link BallBehavior#DEFAULT_MELT_THRESHOLD}，按球各自配置。）</p>
     */
    public static final int BURST_NUGGETS = 2;

    /** 玩家/生物热量上限：超过就会着火（作者指定 100） */
    public static final float PLAYER_HEAT_IGNITE = 100.0F;

    /** 玩家/生物脱离检测后的热量消退（1 点 / 5 刻 = 0.2 点/刻） */
    public static final float PLAYER_HEAT_DECAY = 0.2F;

    /**
     * 热量「停增就散」的宽限期（刻）—— 作者 2026-10-10 指定：<b>连续 1 秒没增加，才开始消散</b>。
     *
     * <p>生物与方块两套热量共用这一个值。原来的行为是「只要不是当前刻刚被加热，立刻开始散」，
     * 结果球一飞过、加热源一断，热量马上往下掉，攒不起来。</p>
     */
    public static final int HEAT_DECAY_DELAY_TICKS = 20;

    /** 泡在水里时的消退倍率（作者指定：10 倍速） */
    public static final float WATER_DECAY_MULTIPLIER = 10.0F;

    /**
     * 扫描间隔（刻）：半径 7 的<b>球形</b>范围 1419 格，每刻全扫太贵，
     * 每 8 刻扫一次、结果复用。
     *
     * <p>原来写 4 —— 太密了；8 刻（0.4 秒）对「提前看到矿物」完全够用。</p>
     */
    public static final int SCAN_INTERVAL = 8;

    /**
     * 铁磁性矿物的<b>数据包标签</b> —— 留给「命名不合惯例又想被识别」的模组的额外口子。
     *
     * <p><b>不填也照样跑</b>：主判据是下面的注册名关键字。</p>
     */
    public static final TagKey<Block> FERROMAGNETIC_TAG = ModTags.Blocks.FERROMAGNETIC_ORES;

    /** 金属矿物的补充标签：给「是金属但没接熔炼配方、命名也不合惯例」的方块显式声明 */
    public static final TagKey<Block> EXTRA_METAL_TAG = ModTags.Blocks.METAL_ORES;

    /** 运行时注册的金属识别扩展口（供联动模组在初始化阶段追加，保留既有逻辑零改动） */
    private static final Set<String> EXTRA_METAL_ITEM_KEYWORDS = ConcurrentHashMap.newKeySet();
    private static final Set<String> EXTRA_FERROMAGNETIC_KEYWORDS = ConcurrentHashMap.newKeySet();
    private static final List<Predicate<ItemStack>> METAL_ITEM_RULES = new CopyOnWriteArrayList<>();
    private static final List<Predicate<ItemStack>> METAL_BALL_RULES = new CopyOnWriteArrayList<>();
    private static final List<BiPredicate<ServerLevel, BlockState>> METAL_BLOCK_RULES = new CopyOnWriteArrayList<>();
    private static final List<Predicate<BlockState>> METAL_STORAGE_BLOCK_RULES = new CopyOnWriteArrayList<>();
    private static final List<ToDoubleFunction<Entity>> ENTITY_SENSE_HEAT_PROVIDERS = new CopyOnWriteArrayList<>();
    private static final List<InnateMetalArmorRule> INNATE_METAL_ARMOR_RULES = new CopyOnWriteArrayList<>();

    /** 生物天生等效的金属护甲规格（铁傀儡视作全身铁甲，铜傀儡视作全身铜甲，并预留联动注册） */
    public record InnateMetalArmor(int metalArmorPieces, int ferromagneticArmorPieces, int armorValue) {
        public static final InnateMetalArmor NONE = new InnateMetalArmor(0, 0, 0);
        public static final InnateMetalArmor IRON_GOLEM_ARMOR = new InnateMetalArmor(4, 4, 15);
        public static final InnateMetalArmor COPPER_GOLEM_ARMOR = new InnateMetalArmor(4, 0, 10);
    }

    private record InnateMetalArmorRule(Predicate<LivingEntity> matcher, InnateMetalArmor armor) {
    }

    /** 注册额外金属物品关键字（小写匹配物品注册名） */
    public static void registerMetalItemKeyword(String keyword) {
        if (keyword != null && !keyword.isBlank()) {
            EXTRA_METAL_ITEM_KEYWORDS.add(keyword.trim().toLowerCase(Locale.ROOT));
        }
    }

    /** 注册额外铁磁性关键字（同时影响方块与装备识别，并自动刷新方块缓存） */
    public static void registerFerromagneticKeyword(String keyword) {
        if (keyword != null && !keyword.isBlank()) {
            EXTRA_FERROMAGNETIC_KEYWORDS.add(keyword.trim().toLowerCase(Locale.ROOT));
            clearCache();
        }
    }

    /** 注册额外金属装备/掉落物判定规则（用于【感应】与【磁吸】等金属装备口径） */
    public static void registerMetalItemRule(Predicate<ItemStack> rule) {
        if (rule != null) {
            METAL_ITEM_RULES.add(rule);
        }
    }

    /** 注册额外金属球判定规则（用于【感应】识别掷出或手持的金属球） */
    public static void registerMetalBallRule(Predicate<ItemStack> rule) {
        if (rule != null) {
            METAL_BALL_RULES.add(rule);
        }
    }

    /** 注册额外金属方块判定规则（追加后清理方块缓存以保证即时生效） */
    public static void registerMetalBlockRule(BiPredicate<ServerLevel, BlockState> rule) {
        if (rule != null) {
            METAL_BLOCK_RULES.add(rule);
            clearCache();
        }
    }

    /** 注册额外金属储存块判定规则（追加后清理方块缓存以保证即时生效） */
    public static void registerMetalStorageBlockRule(Predicate<BlockState> rule) {
        if (rule != null) {
            METAL_STORAGE_BLOCK_RULES.add(rule);
            clearCache();
        }
    }

    /** 注册额外实体【感应】热量提供器（整数口径兼容，返回值 &gt; 0 时叠加到附近球的热量增量中） */
    public static void registerEntitySenseHeatProvider(ToIntFunction<Entity> provider) {
        if (provider != null) {
            ENTITY_SENSE_HEAT_PROVIDERS.add(entity -> (double) provider.applyAsInt(entity));
        }
    }

    /** 注册额外实体【感应】热量提供器（支持分数热量，返回值 &gt; 0 时叠加到附近球的热量增量中） */
    public static void registerEntitySenseHeatProvider(ToDoubleFunction<Entity> provider) {
        if (provider != null) {
            ENTITY_SENSE_HEAT_PROVIDERS.add(provider);
        }
    }

    /** 注册额外生物天生等效金属护甲规则（供第三方联动模组扩展傀儡或机械类生物） */
    public static void registerInnateMetalArmor(Predicate<LivingEntity> matcher, InnateMetalArmor armor) {
        if (matcher != null && armor != null) {
            InnateMetalArmor clamped = new InnateMetalArmor(
                    Math.max(0, armor.metalArmorPieces()),
                    Math.max(0, armor.ferromagneticArmorPieces()),
                    Math.max(0, armor.armorValue()));
            INNATE_METAL_ARMOR_RULES.add(new InnateMetalArmorRule(matcher, clamped));
        }
    }

    /**
     * 铁磁性关键字（全小写、按子串匹配方块注册名）—— <b>零配置直接生效的主力</b>。
     *
     * <p>收录依据分两档，<b>别混</b>：<b>①现实中确实有铁磁性</b> —— 铁、钴、镍、钆、钢、钕、
     * 铁氧体、磁铁矿 / 磁石、磁黄铁矿（赤铁矿、针铁矿是弱磁性，一并留着）；
     * <b>②原版铁基构件与合金</b> —— {@code chain}（锁链就是一圈铁环）、{@code netherite}（下界合金）。
     * 后者现实里没有对应材料，但词条承诺「铁、锁链、下界合金」都该被吸住，故一并收。</p>
     *
     * <p>铜、铝、锡、铅、银、金不是铁磁性；<b>锌、铬、铂、锰同样不是</b>
     * （锌抗磁、铬反铁磁、铂顺磁、锰顺磁）—— 名字像金属也不收，否则磁吸就没有意义了。</p>
     */
    private static final String[] FERROMAGNETIC_KEYWORDS = {
            "iron", "cobalt", "nickel", "magnetite", "lodestone", "steel",
            "neodymium", "ferrite", "hematite", "goethite", "pyrrhotite",
            "gadolinium", "chain", "netherite"
    };

    /**
     * 金属装备关键字（全小写、按子串匹配物品注册名）。
     *
     * <p>判断玩家/生物身上的护甲、工具、武器算不算「金属」——
     * 范围比铁磁性宽，因为带在身上就该被加热，不管它吸不吸磁铁。</p>
     */
    private static final String[] METAL_EQUIPMENT_KEYWORDS = {
            "iron", "chain", "gold", "golden", "copper", "steel", "bronze",
            "netherite", "silver", "tin", "lead", "aluminum", "aluminium", "titanium", "zinc"
    };

    /**
     * 铁磁性装备关键字 —— 决定「能不能把球吸过去」。
     *
     * <p>比加热用的关键字窄：现实里真能被磁铁吸住的金属及其常见工具形态，
     * 外加原版那几件「一看就是铁的」装备。</p>
     *
     * <p>⚠️ {@code chain}（锁链甲）与 {@code netherite}（下界合金装备）<b>必须在表里</b> ——
     * 少了它们，锁链甲与下界合金甲就吸不动球（词条承诺「铁、锁链、下界合金」都算）。
     * 铂、铬不是铁磁性，与上面那张表同理，不收。</p>
     */
    private static final String[] FERROMAGNETIC_EQUIPMENT_KEYWORDS = {
            "iron", "cobalt", "nickel", "steel", "magnetite", "lodestone",
            "neodymium", "ferrite", "gadolinium", "chain", "netherite"
    };

    /** 方块 → 是否算「金属矿」的缓存（判定要走配方表，不能每刻都查） */
    private static final Map<BlockState, Boolean> METAL_CACHE = new ConcurrentHashMap<>();

    /**
     * 「能吸热 / 会被烤爆」的独立缓存。
     *
     * <p>⚠️ <b>绝对不能再复用 {@link #METAL_CACHE}。</b>
     * 这两个判定内部会调 {@link #isMetalOre}，而后者自己就往 {@code METAL_CACHE} 写 ——
     * 如果外层再用 {@code METAL_CACHE.computeIfAbsent(...)}，就变成「在计算函数里
     * 递归更新同一个 ConcurrentHashMap」，直接抛
     * {@code IllegalStateException: Recursive update}，服务端 tick 实体时当场崩。
     * （2026-10-09 作者进世界就崩，就是这个。）</p>
     *
     * <p>分开两张表之后，外层只写 HEAT_CACHE，内层只写 METAL_CACHE，互不干扰。</p>
     */
    private static final Map<BlockState, Boolean> HEAT_CACHE = new ConcurrentHashMap<>();

    /**
     * 「会被烤爆」的独立缓存（第三张表）。
     *
     * <p>⚠️ 与 {@link #HEAT_CACHE} 分开的理由见 {@code isBreakableOre} ——
     * 两者是不同语义的判定，共用一张表会让金属储存块被判成可破坏。</p>
     */
    private static final Map<BlockState, Boolean> BREAK_CACHE = new ConcurrentHashMap<>();

    /** 一次矿物扫描的结果 —— 只统计与收集位置，磁吸目标另由 bestMagnetTarget 竞争得出 */
    public record ScanResult(int metalBlocks, List<BlockPos> orePositions) {

        public int heatPerTick() {
            return metalBlocks;
        }
    }

    /**
     * 紧邻六面有几个金属矿 —— 决定这格矿被加热的快慢。
     *
     * <p>作者指定的公式是「每刻积累 {@code 1 + 自身紧邻周围六格矿物数量}」，
     * 所以矿脉越密的地方被烤得越快。</p>
     */
    public static int countNeighborOres(ServerLevel level, BlockPos pos) {
        int count = 0;
        for (Direction dir : Direction.values()) {
            BlockPos neighbor = pos.relative(dir);
            if (!level.isLoaded(neighbor)) {
                continue;
            }
            if (isMetalOre(level, level.getBlockState(neighbor))) {
                count++;
            }
        }
        return count;
    }

    /**
     * 扫描球周围一圈，收集<b>生效范围内</b>的金属矿物。
     *
     * <h2>为什么只扫 {@link #PULL_RADIUS}（7 格）</h2>
     * 作者定的规则是「<b>7 格开始计算、7 格开始生效</b>」—— 扫描半径与生效半径一致，
     * 真正参与结算（叠加热量、烤矿物、吸附转向）的都在 7 格以内，超出的格子根本不进循环
     * （2026-10-09 性能修复：原先按更大的半径全扫一遍再逐个丢弃，纯属白扫）。
     *
     * <p>这不只是性能问题：热量是「生效范围内每格矿物每刻 +1」，半径一放大，
     * 范围体积就翻好几倍，球自身热量几刻就会顶到阈值当场炸开 ——
     * 表现就是「扔出去什么都不发生」，因为球在转向之前就已经碎了。</p>
     */
    public static ScanResult scan(ServerLevel level, Vec3 center) {
        BlockPos base = BlockPos.containing(center);
        BlockPos.MutableBlockPos cursor = new BlockPos.MutableBlockPos();
        double pullSqr = (double) Config.prospectPullRadius() * Config.prospectPullRadius();

        int metal = 0;
        List<BlockPos> ores = new ArrayList<>();

        // ⚠️ **球形遍历**：只在 dx²+dy²+dz² ≤ pullSqr 的格子里走。
        //
        //    原来是三层循环把整个立方体扫一遍再逐个 continue —— 立方体 3375 格，
        //    而球只占 1419 格，**一半以上是白读的**。
        //    改成「按半径收窄 dy/dz 的上界」，白读的部分根本不进循环。
        int r = Config.prospectPullRadius();
        int rSqr = r * r;
        for (int dx = -r; dx <= r; dx++) {
            int dyMax = (int) Math.sqrt(rSqr - dx * dx);
            for (int dy = -dyMax; dy <= dyMax; dy++) {
                int dzMax = (int) Math.sqrt(rSqr - dx * dx - dy * dy);
                for (int dz = -dzMax; dz <= dzMax; dz++) {
                    cursor.set(base.getX() + dx, base.getY() + dy, base.getZ() + dz);
                    if (!level.isLoaded(cursor)) {
                        continue;
                    }
                    BlockState state = level.getBlockState(cursor);
                    // 用 isHeatAbsorbing：金属储存块也要进热表（冒粒子 + 烫脚），只是永不破坏
                    if (state.isAir() || !isHeatAbsorbing(level, state)) {
                        continue;
                    }
                    metal++;
                    ores.add(cursor.immutable());
                }
            }
        }
        return new ScanResult(metal, ores);
    }

    /**
     * 这格方块算不算「金属类矿物」。
     *
     * <p>判定顺序：<b>显式标签</b> → <b>熔炼配方反查</b>（产物是「锭」或「金属块」）。
     * 结果按方块状态缓存。</p>
     *
     * <h2>为什么产物只看「锭」不够</h2>
     * <p>原版<b>只有粗矿有熔炼配方</b>（{@code raw_iron → iron_ingot}），
     * <b>粗矿块根本没有</b> —— {@code raw_iron_block.json} 是 crafting_shapeless
     * （拆成 9 个粗矿），不是 smelting。所以只认「产物是锭」的话，
     * <b>粗矿块会整个漏判</b>：既不在熔炼表里，名字也不合 {@code _ore} 惯例。
     * （作者 2026-10-08 报的正是这个。）</p>
     *
     * <p>于是放宽成「产物是<b>锭</b>或<b>金属储存块</b>」——
     * 后者同时兼容那些「粗矿块直接烧成金属块」的数据包与其它模组。</p>
     */
    public static boolean isMetalOre(ServerLevel level, BlockState state) {
        Boolean cached = METAL_CACHE.get(state);
        if (cached != null) {
            return cached;
        }

        boolean result;
        if (isMetalStorageBlock(state)) {
            // ⚠️ 金属储存块**本身不是矿**（作者 2026-10-08 报的：铁块被烤热后会被破坏）。
            //
            // 它们该走「其它方块」那条路 —— 攒到 200 封顶、一直冒火、踩上去烫脚，
            // 但**方块永远不会消失**。之前因为 isMetalProduct 会把金属块当成
            // 「粗矿块的熔炼产物」，连带把金属块自己也判成了矿，于是被 destroyBlock 掉了。
            result = false;
        } else {
            result = state.is(EXTRA_METAL_TAG);
            if (!result) {
                ItemStack asItem = new ItemStack(state.getBlock().asItem());
                if (!asItem.isEmpty() && !asItem.is(Items.AIR)) {
                    SingleRecipeInput input = new SingleRecipeInput(asItem);
                    result = level.recipeAccess()
                            .getRecipeFor(RecipeType.SMELTING, input, level)
                            .map(holder -> isMetalProduct(holder.value().assemble(input)))
                            .orElse(false);
                }
            }
            if (!result) {
                for (BiPredicate<ServerLevel, BlockState> rule : METAL_BLOCK_RULES) {
                    if (rule.test(level, state)) {
                        result = true;
                        break;
                    }
                }
            }
        }

        METAL_CACHE.put(state, result);
        return result;
    }

    /**
     * 「金属储存块」标签 —— 让第三方模组的金属块也能享受「吸热、冒粒子、踩上去烫脚，
     * 但永不消失」这套行为。
     *
     * <p>硬编码原版注册名管不到模组方块，所以判据以<b>标签优先</b>：
     * 数据包往 {@code #rotation_craft:metal_storage_blocks} 里塞什么，什么就按储存块处理。
     * 下面的注册名匹配只作为原版兜底。</p>
     */
    public static final TagKey<Block> METAL_STORAGE_TAG = ModTags.Blocks.METAL_STORAGE_BLOCKS;
    /**
     * 铜储存块家族的正则。
     *
     * <p>提成静态常量 —— {@code String.matches} 每次调用都会重新编译正则，
     * 而这个方法在热路径上（每刻对热表里每格方块的邻居做判定），
     * 每秒可能被调用上万次。</p>
     */
    private static final java.util.regex.Pattern COPPER_STORAGE_PATTERN =
            java.util.regex.Pattern.compile("(waxed_)?(exposed_|weathered_|oxidized_)?copper(_block)?");
    /**
     * 这格方块是不是<b>金属储存块本身</b>（铁块 / 金块 / 下界合金块，以及铜的一整族）。
     *
     * <p>必须先排掉 {@code raw_} 前缀 —— 粗矿块注册名 {@code raw_iron_block} 里
     * 也含有 {@code iron_block}，不排掉会把它一起误判成储存块。</p>
     *
     * <p>原版那三个单一名用<b>精确相等</b>比对（不是子串），其余交给标签与铜系正则兜底。</p>
     *
     * <p>⚠️ 铜的变体很多：{@code copper_block}、{@code exposed_copper}、
     * {@code weathered_copper}、{@code oxidized_copper}，外加四个打蜡版本
     * （{@code waxed_copper_block} 等）。原来这里只比对四个精确名，
     * 那 8 个铜变体全部漏网、被判成「金属矿」，于是攒够热量就被烤爆
     * （作者 2026-10-08 报的：金属块不该被破坏，只该冒粒子 + 烫脚）。</p>
     */
    private static boolean isMetalStorageBlock(BlockState state) {
        String path = state.getBlock().builtInRegistryHolder().key().identifier().getPath();
        if (path.startsWith("raw_")) {
            return false;
        }
        if (state.is(METAL_STORAGE_TAG)) {
            return true;
        }
        if (path.equals("iron_block") || path.equals("gold_block") || path.equals("netherite_block")) {
            return true;
        }
        if (COPPER_STORAGE_PATTERN.matcher(path).matches()) {
            return true;
        }
        for (Predicate<BlockState> rule : METAL_STORAGE_BLOCK_RULES) {
            if (rule.test(state)) {
                return true;
            }
        }
        return false;
    }

    /**
     * <b>能吸热</b>的方块 —— 金属矿 + 金属储存块。
     *
     * <p>「能不能被加热」和「会不会被烤爆」是两件事，必须分开判：</p>
     * <ul>
     *   <li><b>金属储存块</b>：吸热、冒粒子、踩上去烫脚，但<b>永远不消失</b></li>
     *   <li><b>金属矿 / 粗矿块</b>：吸热，攒够阈值会被烤熟破坏、掉金属产物</li>
     * </ul>
     *
     * <p>之前只有一个 {@code isMetalOre} 同时担这两件事，把储存块短路成「不是矿」
     * 之后，它连热都吸不到 —— 表现就是「不破坏」做到了，「冒粒子 + 烫脚」却没做到。</p>
     */
    public static boolean isHeatAbsorbing(ServerLevel level, BlockState state) {
        // 同上：结论只跟方块类型有关，缓存掉
        return HEAT_CACHE.computeIfAbsent(state, s ->
                isMetalOre(level, s) || isMetalStorageBlock(s));
    }

    /**
     * <b>会被烤爆</b>的方块 —— 是矿，<b>并且</b>能解析出金属产物。
     *
     * <p>判不出产物就不要爆：否则 {@code burstOre} 只能退回按原版掉落表掉出方块本身
     * （作者 2026-10-08 报的：粗矿块被熔炼后掉回粗矿块）。</p>
     */
    public static boolean isBreakableOre(ServerLevel level, BlockState state) {
        // 缓存 —— 这个方法在热路径上（每刻对热表里每格方块的邻居跑一遍），
        // 而 heatProduct 要查熔炼配方（RecipeManager 的多次哈希查找）。
        // 结论只跟方块类型有关、跟坐标无关，所以可以安全缓存。
        //
        // ⚠️⚠️ **必须用独立的缓存，不能复用 HEAT_CACHE**（作者 2026-11-01 通读时发现）。
        //
        //    「能吸热」（isHeatAbsorbing）与「会被烤爆」（本方法）是**两个不同语义**的判定：
        //      能吸热 = 矿 || 储存块
        //      会被烤爆 = !储存块 && 矿 && 有产物
        //    共用一张表就会串味：铁块先被 isHeatAbsorbing 问到时缓存成 true，
        //    之后本方法拿到那个 true 直接返回 ⇒ **金属储存块又被当成可破坏**，
        //    攒够热量就被 destroyBlock 掉 —— 正是注释里记录过的「铁块被烤热后会被破坏」。
        //    分开两张表之后两边互不干扰（与上面 METAL_CACHE / HEAT_CACHE 分开同一个道理）。
        return BREAK_CACHE.computeIfAbsent(state, s ->
                !isMetalStorageBlock(s)
                        && isMetalOre(level, s)
                        && !heatProduct(level, s).isEmpty());
    }


    /**
     * 「金属储存块」的判据关键字。
     *
     * <p>刻意带上 {@code _block} 后缀 —— 只写 {@code iron} 会把铁栏杆、铁门、
     * 铁轨这些全都算成「金属矿物」，那个概念就糊了。</p>
     */
    private static final List<String> METAL_BLOCK_KEYWORDS =
            List.of("iron_block", "copper_block", "gold_block", "netherite_block");

    /**
     * 熔炼产物算不算「金属」。
     *
     * <p>判据用<b>注册名</b>（不是翻译键）—— 翻译键是 {@code item.minecraft.iron_ingot}
     * 这种形式，拿它做子串匹配会把「名字里恰好带 ingot 的模组方块」也卷进来。</p>
     *
     * <p>认三种产物：</p>
     * <ul>
     *   <li>{@code <金属>_ingot} —— 锭（铁锭、金锭、铜锭…）</li>
     *   <li>{@code <金属>_scrap} —— 碎料。<b>下界残骸就是这个</b>：
     *       {@code ancient_debris} 熔炼出 {@code netherite_scrap}，
     *       它既不是锭也不是储存块，早先因此整个漏判、下界残骸根本不被加热
     *       （作者 2026-10-08 报的）</li>
     *   <li>金属储存块 —— 粗矿块被烤熟时掉的就是这个</li>
     * </ul>
     */
    private static boolean isMetalProduct(ItemStack product) {
        if (product.isEmpty()) {
            return false;
        }
        String path = product.getItem().builtInRegistryHolder().key().identifier().getPath();
        if (path.endsWith("_ingot") || path.endsWith("_scrap")) {
            return true;
        }
        for (String metal : METAL_BLOCK_KEYWORDS) {
            if (path.equals(metal)) {
                return true;
            }
        }
        return false;
    }

    /** 这格方块是不是铁磁性矿物（标签优先，注册名关键字与联动关键字兜底） */
    public static boolean isFerromagnetic(BlockState state) {
        if (state.is(FERROMAGNETIC_TAG)) {
            return true;
        }
        String path = state.getBlock().builtInRegistryHolder().key().identifier().getPath();
        return containsAny(path, FERROMAGNETIC_KEYWORDS) || containsAny(path, EXTRA_FERROMAGNETIC_KEYWORDS);
    }

    /**
     * 这格方块的熔炼产物 —— 也就是「对应的矿锭」。
     *
     * <p>矿物被烤炸时要掉的是<b>锭</b>而不是原版的粗矿，所以直接拿熔炼配方的产物来用；
     * 不是金属矿（或没有熔炼配方）则返回空。</p>
     */
    public static ItemStack smeltProduct(ServerLevel level, BlockState state) {
        ItemStack asItem = new ItemStack(state.getBlock().asItem());
        if (asItem.isEmpty() || asItem.is(Items.AIR)) {
            return ItemStack.EMPTY;
        }
        SingleRecipeInput input = new SingleRecipeInput(asItem);
        ItemStack smelted = level.recipeAccess()
                .getRecipeFor(RecipeType.SMELTING, input, level)
                .map(holder -> holder.value().assemble(input))
                .orElse(ItemStack.EMPTY);
        if (!smelted.isEmpty()) {
            return smelted;
        }
        // 粗矿块没有熔炼配方（原版 raw_iron_block 是 crafting_shapeless，拆成 9 个粗矿），
        // 直接查表会拿到空 —— 那样 burstOre 就只能掉原方块（作者 2026-10-08 报的）。
        // 这里补一条兜底：raw_X_block → X_block。
        return rawBlockProduct(state);
    }

    /**
     * 「粗矿块 → 对应的金属储存块」的兜底换算。
     *
     * <p>规则是把注册名里的 {@code raw_<金属>_block} 换成 {@code <金属>_block}，
     * 再按同一个命名空间去找那个方块。找不到（比如模组只加了粗矿块、没加金属块）
     * 就返回空，交给调用方决定退路。</p>
     *
     * <p>用注册表查找而不是硬编码物品列表 —— 任何模组只要按原版惯例命名，
     * 粗矿块被烤熟时就会掉它自己的金属块。</p>
     */
    private static ItemStack rawBlockProduct(BlockState state) {
        Identifier id = state.getBlock().builtInRegistryHolder().key().identifier();
        String path = id.getPath();
        if (!path.startsWith("raw_") || !path.endsWith("_block")) {
            return ItemStack.EMPTY;
        }
        String metal = path.substring("raw_".length(), path.length() - "_block".length());
        Identifier target = Identifier.fromNamespaceAndPath(id.getNamespace(), metal + "_block");
        Block block = BuiltInRegistries.BLOCK.getOptional(target).orElse(null);
        if (block == null || block == state.getBlock()) {
            return ItemStack.EMPTY;
        }
        return new ItemStack(block.asItem());
    }
    /**
     * <b>这格方块被烤熟后会掉什么</b> —— 唯一的产品解析入口。
     *
     * <p>三层，从可靠到兜底：</p>
     * <ol>
     *   <li><b>熔炼配方</b>：矿石 → 锭，最可靠</li>
     *   <li><b>粗矿块换算</b>：{@code raw_X_block} → {@code X_block}（原版粗矿块没有熔炼配方）</li>
     *   <li><b>命名推断</b>：{@code X_ore} → {@code X_ingot} / {@code X_block}</li>
     * </ol>
     *
     * <p>解析不出就返回空 —— 调用方据此决定「不破坏」，而不是掉回原方块。</p>
     */
    public static ItemStack heatProduct(ServerLevel level, BlockState state) {
        ItemStack smelted = smeltProduct(level, state);
        if (!smelted.isEmpty()) {
            return smelted;
        }
        return namedMetalProduct(state);
    }

    /**
     * 按注册名推断产物：{@code X_ore} → {@code X_ingot}，没有锭就找 {@code X_block}。
     *
     * <p>只处理 {@code _ore} 结尾的方块 —— 猜不出来就别猜，返回空让上层保留方块。</p>
     */
    private static ItemStack namedMetalProduct(BlockState state) {
        Identifier id = state.getBlock().builtInRegistryHolder().key().identifier();
        String path = id.getPath();
        if (!path.endsWith("_ore")) {
            return ItemStack.EMPTY;
        }
        String base = path.substring(0, path.length() - "_ore".length());
        net.minecraft.world.item.Item ingot = BuiltInRegistries.ITEM
                .getOptional(Identifier.fromNamespaceAndPath(id.getNamespace(), base + "_ingot"))
                .orElse(null);
        if (ingot != null && ingot != Items.AIR && ingot != state.getBlock().asItem()) {
            return new ItemStack(ingot);
        }
        Block block = BuiltInRegistries.BLOCK
                .getOptional(Identifier.fromNamespaceAndPath(id.getNamespace(), base + "_block"))
                .orElse(null);
        if (block != null && block != state.getBlock()) {
            return new ItemStack(block.asItem());
        }
        return ItemStack.EMPTY;
    }

    // ===== 玩家侧 =====

    /** 获取生物天生等效的金属护甲规格（铁傀儡 = 全身铁甲、铜傀儡 = 全身铜甲，并合并联动规则） */
    public static InnateMetalArmor innateMetalArmor(LivingEntity entity) {
        if (entity == null) {
            return InnateMetalArmor.NONE;
        }
        int metal = 0;
        int ferro = 0;
        int armor = 0;
        if (entity instanceof IronGolem) {
            metal = Math.max(metal, InnateMetalArmor.IRON_GOLEM_ARMOR.metalArmorPieces());
            ferro = Math.max(ferro, InnateMetalArmor.IRON_GOLEM_ARMOR.ferromagneticArmorPieces());
            armor = Math.max(armor, InnateMetalArmor.IRON_GOLEM_ARMOR.armorValue());
        }
        if (entity instanceof CopperGolem) {
            metal = Math.max(metal, InnateMetalArmor.COPPER_GOLEM_ARMOR.metalArmorPieces());
            ferro = Math.max(ferro, InnateMetalArmor.COPPER_GOLEM_ARMOR.ferromagneticArmorPieces());
            armor = Math.max(armor, InnateMetalArmor.COPPER_GOLEM_ARMOR.armorValue());
        }
        for (InnateMetalArmorRule rule : INNATE_METAL_ARMOR_RULES) {
            if (rule.matcher().test(entity)) {
                InnateMetalArmor matched = rule.armor();
                metal = Math.max(metal, matched.metalArmorPieces());
                ferro = Math.max(ferro, matched.ferromagneticArmorPieces());
                armor = Math.max(armor, matched.armorValue());
            }
        }
        if (metal == 0 && ferro == 0 && armor == 0) {
            return InnateMetalArmor.NONE;
        }
        return new InnateMetalArmor(metal, ferro, armor);
    }

    /** 模组内部使用的等效护甲值（不篡改实体属性；铁/铜傀儡按全身铁/铜甲计入，且不低于实体实际护甲值） */
    public static int effectiveArmorValue(LivingEntity entity) {
        if (entity == null) {
            return 0;
        }
        return Math.max(entity.getArmorValue(), innateMetalArmor(entity).armorValue());
    }

    private static boolean isHumanoidArmorSlot(EquipmentSlot slot) {
        return slot == EquipmentSlot.HEAD
                || slot == EquipmentSlot.CHEST
                || slot == EquipmentSlot.LEGS
                || slot == EquipmentSlot.FEET;
    }

    /**
     * 玩家/生物身上有几件「金属装备」—— 四个护甲位（含傀儡等天生等效金属甲）+ 主副手，每件算 1。
     *
     * <p>作者给出的例子：全套铁甲 = 4 点/刻，再拿把铁剑 = 5 点/刻。</p>
     */
    public static int countMetalEquipment(LivingEntity entity) {
        if (entity == null) {
            return 0;
        }
        int armorMetal = 0;
        int otherMetal = 0;
        for (EquipmentSlot slot : EquipmentSlot.values()) {
            ItemStack stack = entity.getItemBySlot(slot);
            if (isMetalEquipment(stack)) {
                if (isHumanoidArmorSlot(slot)) {
                    armorMetal++;
                } else {
                    otherMetal++;
                }
            }
        }
        int innateMetal = innateMetalArmor(entity).metalArmorPieces();
        return Math.max(armorMetal, innateMetal) + otherMetal;
    }

    /**
     * 玩家/生物身上有几件「铁磁性装备」—— 磁吸目标只认这一类
     * （判据是 {@link #FERROMAGNETIC_EQUIPMENT_KEYWORDS}：铁、钴、镍、钢、锁链、下界合金等；铁傀儡等效 4 件，铜傀儡 0 件）。
     *
     * <p><b>只看物品注册名，不要求能穿戴</b>：护甲、工具、武器一视同仁 ——
     * 铁镐铁铲铁剑都会让球偏过去（作者指定「只要是金属工具就要识别」）。</p>
     */
    public static int countFerromagneticEquipment(LivingEntity entity) {
        if (entity == null) {
            return 0;
        }
        int armorFerro = 0;
        int otherFerro = 0;
        for (EquipmentSlot slot : EquipmentSlot.values()) {
            if (isFerromagneticEquipment(entity.getItemBySlot(slot))) {
                if (isHumanoidArmorSlot(slot)) {
                    armorFerro++;
                } else {
                    otherFerro++;
                }
            }
        }
        int innateFerro = innateMetalArmor(entity).ferromagneticArmorPieces();
        return Math.max(armorFerro, innateFerro) + otherFerro;
    }

    /**
     * 这件东西算不算「金属」。
     *
     * <p>判据就是物品注册名里带没带金属词 —— <b>不检查 EQUIPPABLE</b>。
     * 早先我加过那道检查（本意是「只认穿戴的东西」），结果把铁镐、铁铲、铁剑
     * 这些没有该组件的工具全排除掉了，连带着磁吸也一起失效。</p>
     */
    public static boolean isMetalEquipment(ItemStack stack) {
        // ⚠️ **球不算金属装备**（作者 2026-10-11 报的 bug）。
        //
        //    球的注册名里带「铁 / 金 / 铜」，于是「手里拿着一颗铁球」会被算成
        //    「身上穿着金属装备」—— 而热量顶到 MAX_LIVING_HEAT 时的满热惩罚
        //    （熔融物烧伤）就挂在**自己**身上了。
        //
        //    烈焰人这一版能一次拿 12 颗球、又常在自己扔出去的球附近，
        //    于是被自己的球烤到 200 度、持续中熔融物烧伤 ——
        //    现象就是作者报的「拿手里的球互相干扰、还造成伤害」。
        //
        //    球是**弹药**，不是「贴着自己的金属盔甲」，本来就不该进这个判据。
        if (stack.isEmpty()
                || BallAmmo.isBall(stack)
                || stack.is(Items.LEAD)
                || stack.has(net.minecraft.core.component.DataComponents.FOOD)) {
            return false;
        }
        if (stack.is(ModTags.Items.METAL_ITEMS)) {
            return true;
        }
        String path = itemPath(stack);
        if (containsAny(path, METAL_EQUIPMENT_KEYWORDS) || containsAny(path, EXTRA_METAL_ITEM_KEYWORDS)) {
            return true;
        }
        for (Predicate<ItemStack> rule : METAL_ITEM_RULES) {
            if (rule.test(stack)) {
                return true;
            }
        }
        return false;
    }

    /** 这件东西算不算「铁磁性」—— 决定它能不能把球吸过去 */
    public static boolean isFerromagneticEquipment(ItemStack stack) {
        if (stack.isEmpty()) {
            return false;
        }
        if (stack.is(ModTags.Items.FERROMAGNETIC_ITEMS)) {
            return true;
        }
        String path = itemPath(stack);
        return containsAny(path, FERROMAGNETIC_EQUIPMENT_KEYWORDS) || containsAny(path, EXTRA_FERROMAGNETIC_KEYWORDS);
    }

    /**
     * 计算指定球类物品（或内嵌着球的流星锤）对附近【感应】球的基础热量（每刻）。
     *
     * <p>完整金属球为 {@code 1.0F}；组合球按 {@code 金属部件数 / 总部件数} 计算
     * （四合一按四分之金属部件数，二合一每个金属半球等同 2 份四分之一部件即 {@code 0.5F}）。</p>
     */
    public static float metalBallHeat(ItemStack stack) {
        if (stack.isEmpty()) {
            return 0.0F;
        }
        if (FlailItem.isFlail(stack)) {
            stack = FlailItem.ballOf(stack);
            if (stack.isEmpty()) {
                return 0.0F;
            }
        }
        if (!BallAmmo.isBall(stack)) {
            return 0.0F;
        }
        if (stack.is(ModItems.COMBO_BALL.get())) {
            List<Integer> indexes = BallFragments.parseIndexes(
                    stack.getOrDefault(ModComponents.COMBO_SOURCES.get(), ""));
            if (indexes.isEmpty()) {
                return 0.0F;
            }
            List<Item> sources = BallFragments.sources();
            int metalParts = 0;
            for (int idx : indexes) {
                if (idx >= 0 && idx < sources.size() && isMetalBall(new ItemStack(sources.get(idx)))) {
                    metalParts++;
                }
            }
            return metalParts / (float) indexes.size();
        }
        if (stack.is(ModTags.Items.METAL_BALLS)) {
            return 1.0F;
        }
        for (Predicate<ItemStack> rule : METAL_BALL_RULES) {
            if (rule.test(stack)) {
                return 1.0F;
            }
        }
        String path = itemPath(stack);
        return (containsAny(path, METAL_EQUIPMENT_KEYWORDS) || containsAny(path, EXTRA_METAL_ITEM_KEYWORDS))
                ? 1.0F : 0.0F;
    }

    /** 这件球类物品（或内嵌着球的流星锤）算不算「金属球」 —— 供【感应】识别掷出或手持的金属球 */
    public static boolean isMetalBall(ItemStack stack) {
        return metalBallHeat(stack) > 0.0F;
    }

    /** 计算生物主手 / 副手所持金属球（含内嵌金属球的流星锤）合计提供的基础热量（每刻） */
    public static float heldMetalBallHeat(LivingEntity entity) {
        return metalBallHeat(entity.getItemBySlot(EquipmentSlot.MAINHAND))
                + metalBallHeat(entity.getItemBySlot(EquipmentSlot.OFFHAND));
    }

    /** 统计生物主手 / 副手所持有的含金属成分球槽位数（含内嵌金属球的流星锤） */
    public static int countHeldMetalBalls(LivingEntity entity) {
        int count = 0;
        if (isMetalBall(entity.getItemBySlot(EquipmentSlot.MAINHAND))) {
            count++;
        }
        if (isMetalBall(entity.getItemBySlot(EquipmentSlot.OFFHAND))) {
            count++;
        }
        return count;
    }

    /**
     * 计算指定实体在半径 7 格内能为附近【感应】球提供的基础热量（每刻，未乘效率与感应倍率）。
     *
     * <p>包含：联动注册回调、生物身上的金属装备与手持金属球（组合球按金属部件比例折算）、
     * 掷出的金属球/金属流星锤锤头，以及 {@code #rotation_craft:metal_entities} 标签实体。</p>
     */
    @SuppressWarnings("deprecation")
    public static float senseHeatFromEntity(Entity entity) {
        if (entity == null || entity.isRemoved()) {
            return 0.0F;
        }
        float total = 0.0F;
        for (ToDoubleFunction<Entity> provider : ENTITY_SENSE_HEAT_PROVIDERS) {
            double extra = provider.applyAsDouble(entity);
            if (extra > 0.0D) {
                total += (float) extra;
            }
        }
        boolean taggedMetal = entity.getType().builtInRegistryHolder().is(ModTags.EntityTypes.METAL_ENTITIES);
        if (entity instanceof LivingEntity living) {
            total += countMetalEquipment(living) + heldMetalBallHeat(living);
            if (taggedMetal) {
                total += 1.0F;
            }
            return total;
        }
        if (entity instanceof BallProjectile ball) {
            float ballHeat = metalBallHeat(ball.getItem());
            if (ballHeat > 0.0F) {
                total += ballHeat;
            } else if (taggedMetal) {
                total += 1.0F;
            }
            return total;
        }
        if (taggedMetal) {
            total += 1.0F;
        }
        return total;
    }

    /**
     * 选出磁吸目标：范围内<b>穿/持铁磁装备最多</b>的生物；数量相同时取更近的那个。
     *
     * <p>玩家与生物一视同仁 —— 只拿一把铁剑的僵尸同样会把球吸过去。</p>
     *
     * @return 目标生物，没有则 null
     */
    public static @Nullable LivingEntity findMagneticTarget(List<? extends LivingEntity> candidates, Vec3 center) {
        LivingEntity best = null;
        int bestCount = 0;
        double bestDist = Double.MAX_VALUE;

        for (LivingEntity candidate : candidates) {
            int count = countFerromagneticEquipment(candidate);
            if (count <= 0) {
                continue;
            }
            double dist = candidate.position().distanceToSqr(center);
            if (count > bestCount || (count == bestCount && dist < bestDist)) {
                best = candidate;
                bestCount = count;
                bestDist = dist;
            }
        }
        return best;
    }

    // ===== 工具 =====

    private static String itemPath(ItemStack stack) {
        return stack.getItem().builtInRegistryHolder().key().identifier().getPath();
    }

    private static boolean containsAny(String path, String[] keywords) {
        for (String keyword : keywords) {
            if (path.contains(keyword)) {
                return true;
            }
        }
        return false;
    }

    private static boolean containsAny(String path, Iterable<String> keywords) {
        for (String keyword : keywords) {
            if (path.contains(keyword)) {
                return true;
            }
        }
        return false;
    }

    /**
     * 磁吸转向：把速度方向<b>直接指向目标</b>（只改方向、不改大小）。
     *
     * <h2>为什么不用螺旋收敛</h2>
     * 早先做过「以目标为圆心、半径每刻缩短」的螺旋逼近，那套是照着<b>大片矿脉</b>设计的：
     * 它每刻只沿切向挪一小步、半径逐刻收缩，碰上<b>孤零零一格矿物</b>就会出问题 ——
     * 球速 1.5 格/刻，等螺旋收拢时球早就掠过去了，表现就是「单格矿物完全不追」。
     * 现在改成每刻直接把速度方向掰向目标：一旦进入生效范围，无论目标多大都会立刻咬住，
     * 掠过头了也会掉头回来。
     *
     * <p>水平方向改向，竖直分量原样保留（球该落还是落）。</p>
     */
    public static Vec3 homeToward(Vec3 velocity, Vec3 from, Vec3 target) {
        double speed = velocity.horizontalDistance();
        if (speed < 1.0E-4D) {
            return velocity;
        }
        Vec3 toTarget = new Vec3(target.x - from.x, 0.0D, target.z - from.z);
        if (toTarget.lengthSqr() < 1.0E-6D) {
            return velocity; // 已经对准了，别在原地抽搐
        }
        Vec3 direction = toTarget.normalize();
        return new Vec3(direction.x * speed, velocity.y, direction.z * speed);
    }

    /** 磁吸目标：位置 + 优先级（热量积累速度） */
    public record MagnetTarget(Vec3 position, double priority) {
    }

    /**
     * 选出磁吸目标 —— <b>矿物与生物放在同一条赛道上，按「热量积累速度」比大小</b>。
     *
     * <p>作者给出的判据：一块六面全被铁矿包围的矿石，积累速度是 {@code 1 + 6 = 7}，
     * 优先级<b>高于</b>穿整套金属甲再拿金属工具的生物（5 点）。</p>
     *
     * <p>另外只有进入 {@link #PULL_RADIUS} 的候选才参与竞争 ——
     * 检测半径 {@link #RADIUS} 与偏转半径同为 7 格，进了范围就直接动手。</p>
     */
    public static @Nullable MagnetTarget bestMagnetTarget(ServerLevel level, Vec3 center,
                                                          List<BlockPos> ores,
                                                          List<? extends LivingEntity> entities) {
        MagnetTarget best = null;
        double pullSqr = (double) Config.prospectPullRadius() * Config.prospectPullRadius();

        for (BlockPos ore : ores) {
            if (ore.distToCenterSqr(center) > pullSqr || !level.isLoaded(ore)) {
                continue;
            }
            if (!isFerromagnetic(level.getBlockState(ore))) {
                continue;
            }
            double priority = 1.0D + countNeighborOres(level, ore);
            if (best == null || priority > best.priority()) {
                best = new MagnetTarget(Vec3.atCenterOf(ore), priority);
            }
        }

        for (LivingEntity entity : entities) {
            int count = countFerromagneticEquipment(entity);
            if (count <= 0 || entity.position().distanceToSqr(center) > pullSqr) {
                continue;
            }
            if (best == null || count > best.priority()) {
                best = new MagnetTarget(entity.position(), count);
            }
        }
        return best;
    }

    /** 清空缓存（数据包重载后调用，避免残留过期结论） */
    public static void clearCache() {
        METAL_CACHE.clear();
        HEAT_CACHE.clear();
        BREAK_CACHE.clear();
    }
}
