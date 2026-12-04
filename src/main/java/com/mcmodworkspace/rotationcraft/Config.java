package com.mcmodworkspace.rotationcraft;

import net.neoforged.neoforge.common.ModConfigSpec;

/**
 * <b>旋转工艺的配置</b>（作者 2026-12-04 指定）。
 *
 * <h2>设计原则</h2>
 * <ul>
 *   <li><b>默认值与原先硬编码的常量完全一致</b> —— 装了这个版本、什么都不改，手感必须一点不变。</li>
 *   <li><b>只暴露「玩家/整合包作者会想调」的东西</b>。位掩码、UI 布局、渲染几何、缓存容量、
 *       算法内部的 epsilon 一律不进来 —— 那些改了只会崩，不会好玩。</li>
 *   <li>全部挂在 {@link ModConfig.Type#COMMON}：两端加载同一份文件，读 {@code get()} 永远不会抛
 *       「配置尚未加载」。这些参数都是玩法数值，客户端读到不同值也不影响判定（判定在服务端）。</li>
 * </ul>
 *
 * <h2>怎么用</h2>
 * <p>代码里读 {@code Config.xxx()} 这样的静态方法，<b>不要在 {@code static final} 初始化时调用</b> ——
 * 那时配置还没加载。方法内部会兜底返回默认值。</p>
 *
 * <h2>分段</h2>
 * <ul>
 *   <li>{@code ball} —— 球本体的物理与通用数值</li>
 *   <li>{@code traits} —— 各词条的行为参数</li>
 *   <li>{@code mob} —— 怪物捡球 / 用球</li>
 *   <li>{@code dog} —— 狗的捡球与拦截</li>
 *   <li>{@code flail} —— 流星锤</li>
 *   <li>{@code crossbow} —— 弩与弹药</li>
 *   <li>{@code heat} —— 热量与感应</li>
 *   <li>{@code loot} —— 战利品概率</li>
 *   <li>{@code effect} —— 状态效果</li>
 *   <li>{@code enchant} —— 附魔</li>
 *   <li>{@code misc} —— 其余（苦力怕、猪灵、雷击、脉冲、收纳袋等）</li>
 * </ul>
 */
public final class Config {

    /** 整个配置的规格。在 mod 构造器里 {@code modContainer.registerConfig(COMMON, Config.SPEC)}。 */
    public static final ModConfigSpec SPEC;

    // ==================================================================
    // ball —— 球本体的物理与通用数值
    // ==================================================================
    private static final ModConfigSpec.IntValue BALL_STACK_SIZE;
    private static final ModConfigSpec.IntValue BALL_CAP;
    private static final ModConfigSpec.IntValue BALL_CAP_CHECK_INTERVAL;
    private static final ModConfigSpec.IntValue SETTLED_LIFETIME_TICKS;
    private static final ModConfigSpec.IntValue DEFAULT_MELT_THRESHOLD;
    private static final ModConfigSpec.IntValue MOLTEN_THRESHOLD;
    private static final ModConfigSpec.IntValue THUNDER_THRESHOLD;
    private static final ModConfigSpec.IntValue BREAKER_BUDGET;
    private static final ModConfigSpec.DoubleValue TRANSMUTE_CHANCE;
    private static final ModConfigSpec.IntValue MOLTEN_BURN_TICKS;
    private static final ModConfigSpec.IntValue SNOWBALL_QUESTION_COOLDOWN;
    private static final ModConfigSpec.DoubleValue CUT_TOUGHNESS_RATIO;
    private static final ModConfigSpec.IntValue GOLD_LURE_WINDOW_TICKS;
    private static final ModConfigSpec.DoubleValue TIDAL_SPEED_MULTIPLIER;
    private static final ModConfigSpec.DoubleValue WATER_INERTIA;
    private static final ModConfigSpec.IntValue DROP_LOCK_TICKS;

    // 滚动手感（BallRoll）
    private static final ModConfigSpec.DoubleValue ROLL_NORMAL_FRICTION;
    private static final ModConfigSpec.DoubleValue ROLL_BASE_LOSS;
    private static final ModConfigSpec.DoubleValue ROLL_SMOOTH_BONUS;
    private static final ModConfigSpec.DoubleValue ROLL_MIN_WEIGHT_FACTOR;
    private static final ModConfigSpec.DoubleValue ROLL_MAX_WEIGHT_FACTOR;

    // 重量系统（BallWeight）
    private static final ModConfigSpec.IntValue WEIGHT_BASELINE;
    private static final ModConfigSpec.DoubleValue WEIGHT_SNOWBALL_GRAVITY;
    private static final ModConfigSpec.DoubleValue WEIGHT_ARROW_GRAVITY;
    private static final ModConfigSpec.DoubleValue WEIGHT_HEAVY_MULTIPLIER;

    // ==================================================================
    // traits —— 词条参数
    // ==================================================================
    // 【智慧】
    private static final ModConfigSpec.DoubleValue WISDOM_RADIUS;
    private static final ModConfigSpec.IntValue WISDOM_RELOCK_INTERVAL;
    private static final ModConfigSpec.IntValue WISDOM_GIVEUP_TICKS;
    private static final ModConfigSpec.IntValue WISDOM_HIT_GRACE_TICKS;
    private static final ModConfigSpec.DoubleValue WISDOM_GLOW_WEIGHT;
    private static final ModConfigSpec.IntValue WISDOM_GLOW_CHASE_MAX_TICKS;

    // 【滚雪球】
    private static final ModConfigSpec.DoubleValue SNOWBALL_ORBIT_RADIUS;
    private static final ModConfigSpec.DoubleValue SNOWBALL_ORBIT_ANGULAR_SPEED;
    private static final ModConfigSpec.DoubleValue SNOWBALL_ORBITER_SCALE;

    // 【尖啸】
    private static final ModConfigSpec.DoubleValue SHRIEK_PATH_RADIUS;
    private static final ModConfigSpec.DoubleValue SHRIEK_IMPACT_RADIUS;
    private static final ModConfigSpec.DoubleValue SHRIEK_PATH_DAMAGE;
    private static final ModConfigSpec.DoubleValue SHRIEK_IMPACT_DAMAGE;
    private static final ModConfigSpec.DoubleValue SHRIEK_MAX_RANGE;
    private static final ModConfigSpec.DoubleValue SHRIEK_SPEED_FOR_TRAITS;
    private static final ModConfigSpec.IntValue SHRIEK_SUBSTEPS;

    // 【招蜂引蝶】
    private static final ModConfigSpec.DoubleValue BEE_HEALTH;
    private static final ModConfigSpec.DoubleValue BEE_SPAWN_RADIUS;

    // 【敛财】【滋养】【封印】
    private static final ModConfigSpec.IntValue MONEY_TICKS;
    private static final ModConfigSpec.IntValue NURTURE_TICKS;
    private static final ModConfigSpec.IntValue SEAL_PLAYER_TICKS;
    private static final ModConfigSpec.IntValue SEAL_MOB_TICKS;

    // 【尖刺】
    private static final ModConfigSpec.IntValue SPIKE_COUNT;
    private static final ModConfigSpec.DoubleValue SPIKE_ANGLE_DEG;
    private static final ModConfigSpec.DoubleValue SPIKE_APEX;

    // 【导电】
    private static final ModConfigSpec.DoubleValue CONDUCTION_RADIUS;

    // 【金光闪闪】吸引
    private static final ModConfigSpec.DoubleValue PIGLIN_LURE_RADIUS;
    private static final ModConfigSpec.IntValue PIGLIN_LURE_NAV_INTERVAL;

    // ==================================================================
    // mob —— 怪物用球
    // ==================================================================
    private static final ModConfigSpec.DoubleValue MOB_CARRY_CHANCE;
    private static final ModConfigSpec.DoubleValue MOB_PICKUP_RADIUS;
    private static final ModConfigSpec.DoubleValue MOB_PICKUP_CHANCE;
    private static final ModConfigSpec.IntValue MOB_PICKUP_TRY_INTERVAL;
    private static final ModConfigSpec.DoubleValue MOB_SEEK_RADIUS;
    private static final ModConfigSpec.DoubleValue MOB_SEEK_SPEED;
    private static final ModConfigSpec.IntValue MOB_SEEK_SCAN_INTERVAL;
    private static final ModConfigSpec.DoubleValue MOB_CATCH_CHANCE_EASY;
    private static final ModConfigSpec.DoubleValue MOB_CATCH_CHANCE_NORMAL;
    private static final ModConfigSpec.DoubleValue MOB_CATCH_CHANCE_HARD;
    private static final ModConfigSpec.DoubleValue MOB_CHARGE_NONE_CHANCE;
    private static final ModConfigSpec.DoubleValue MOB_CHARGE_ONE_CHANCE;
    private static final ModConfigSpec.DoubleValue MOB_CHARGE_TWO_CHANCE;
    private static final ModConfigSpec.IntValue DISPLAY_SWEEP_DELAY_TICKS;
    private static final ModConfigSpec.IntValue DISPLAY_SWEEP_INTERVAL;

    // 掠夺者（作者 2026-11-27 加的口袋机制）
    private static final ModConfigSpec.DoubleValue PILLAGER_AMMO_CHANCE;

    // 烈焰人（特殊规则区，单独暴露）
    private static final ModConfigSpec.DoubleValue BLAZE_CARRY_CHANCE;
    private static final ModConfigSpec.IntValue BLAZE_CARRY_MIN;
    private static final ModConfigSpec.IntValue BLAZE_CARRY_MAX;
    private static final ModConfigSpec.DoubleValue BLAZE_PICKUP_CHANCE;
    private static final ModConfigSpec.DoubleValue BLAZE_PICKUP_XZ;
    private static final ModConfigSpec.DoubleValue BLAZE_PICKUP_Y;
    private static final ModConfigSpec.IntValue BLAZE_MAX_BALLS;
    private static final ModConfigSpec.IntValue BLAZE_BURST_MIN;
    private static final ModConfigSpec.IntValue BLAZE_CHARGE_TICKS;
    private static final ModConfigSpec.IntValue BLAZE_SHOT_INTERVAL;
    private static final ModConfigSpec.IntValue BLAZE_COOLDOWN_TICKS;
    private static final ModConfigSpec.DoubleValue BLAZE_ROD_LENGTH;
    private static final ModConfigSpec.DoubleValue BLAZE_ROD_BALL_SCALE;

    // 幻翼
    private static final ModConfigSpec.DoubleValue PHANTOM_DIVE_ALIGN;
    private static final ModConfigSpec.DoubleValue PHANTOM_BALL_SEARCH_RADIUS;
    private static final ModConfigSpec.DoubleValue PHANTOM_PICKUP_RANGE_SQR;
    private static final ModConfigSpec.DoubleValue PHANTOM_BALL_CHASE_SPEED;
    private static final ModConfigSpec.DoubleValue PHANTOM_CLIMB_SPEED;
    private static final ModConfigSpec.DoubleValue PHANTOM_SPEED_BONUS;
    private static final ModConfigSpec.DoubleValue PHANTOM_LEAD_TICKS;
    private static final ModConfigSpec.DoubleValue PHANTOM_CLIMB_HEIGHT;
    private static final ModConfigSpec.IntValue PHANTOM_CLIMB_TICKS;
    private static final ModConfigSpec.IntValue PHANTOM_GLOW_TICKS;
    private static final ModConfigSpec.IntValue PHANTOM_GLOW_REFRESH;
    private static final ModConfigSpec.IntValue PHANTOM_PICKUP_COOLDOWN_TICKS;
    private static final ModConfigSpec.DoubleValue PHANTOM_BOMB_THROW_DISTANCE;
    private static final ModConfigSpec.DoubleValue PHANTOM_BOMB_ACCEL;
    private static final ModConfigSpec.DoubleValue PHANTOM_BOMB_MIN_SPEED;
    private static final ModConfigSpec.DoubleValue PHANTOM_BOMB_MAX_SPEED;

    // 瞄准补偿（怪物投球）
    private static final ModConfigSpec.DoubleValue AIM_DROP_RATIO;
    private static final ModConfigSpec.DoubleValue AIM_LIFT_BASE;
    private static final ModConfigSpec.DoubleValue AIM_LIFT_PER_BLOCK;
    private static final ModConfigSpec.DoubleValue AIM_LIFT_MAX;

    // 苦力怕
    private static final ModConfigSpec.IntValue CREEPER_MAX_SWELL;
    private static final ModConfigSpec.IntValue CREEPER_THROW_BEFORE_TICKS;
    private static final ModConfigSpec.DoubleValue CREEPER_THROW_FORWARD_OFFSET;
    private static final ModConfigSpec.DoubleValue CREEPER_PUSH_HAND_MULTIPLIER;
    private static final ModConfigSpec.DoubleValue CREEPER_EXPLOSION_RADIUS;
    private static final ModConfigSpec.DoubleValue CREEPER_HEAD_ICON_LIFT;

    // 嘎枝
    private static final ModConfigSpec.IntValue CREAKING_CHARGE_TICKS;
    private static final ModConfigSpec.IntValue CREAKING_CHARGE_LEVEL_TIMES;

    // ==================================================================
    // dog —— 狗
    // ==================================================================
    private static final ModConfigSpec.DoubleValue DOG_SCAN_RADIUS;
    private static final ModConfigSpec.DoubleValue DOG_DELIVER_DISTANCE;
    private static final ModConfigSpec.DoubleValue DOG_INTERCEPT_PATH_RADIUS;
    private static final ModConfigSpec.DoubleValue DOG_INTERCEPT_BALL_DIST;
    private static final ModConfigSpec.DoubleValue DOG_INTERCEPT_MIN_SPEED;
    private static final ModConfigSpec.IntValue DOG_CD_PICKUP_HIGH;
    private static final ModConfigSpec.IntValue DOG_CD_PICKUP_MID;
    private static final ModConfigSpec.IntValue DOG_CD_PICKUP_LOW;
    private static final ModConfigSpec.IntValue DOG_CD_INTERCEPT;
    private static final ModConfigSpec.IntValue DOG_INTERCEPT_BUFF_TICKS;
    private static final ModConfigSpec.IntValue DOG_INTERCEPT_SPEED_AMP;
    private static final ModConfigSpec.IntValue DOG_INTERCEPT_JUMP_AMP;
    private static final ModConfigSpec.IntValue DOG_LOW_HP_SPEED_AMP;
    private static final ModConfigSpec.DoubleValue DOG_NAV_SPEED;
    private static final ModConfigSpec.DoubleValue DOG_PICKUP_REACH;
    private static final ModConfigSpec.DoubleValue DOG_INTERCEPT_CHASE_SPEED;
    private static final ModConfigSpec.DoubleValue DOG_INTERCEPT_JUMP_HORIZ;
    private static final ModConfigSpec.DoubleValue DOG_INTERCEPT_JUMP_HEIGHT;
    private static final ModConfigSpec.DoubleValue DOG_INTERCEPT_MAX_LEAD_TICKS;

    // ==================================================================
    // flail —— 流星锤
    // ==================================================================
    private static final ModConfigSpec.DoubleValue FLAIL_MAX_LINE_LENGTH;
    private static final ModConfigSpec.DoubleValue FLAIL_SPIN_RADIUS;
    private static final ModConfigSpec.DoubleValue FLAIL_SPIN_HEIGHT;
    private static final ModConfigSpec.IntValue FLAIL_SPIN_PERIOD_TICKS;
    private static final ModConfigSpec.DoubleValue FLAIL_RECOVER_SPEED_NUMERATOR;
    private static final ModConfigSpec.DoubleValue FLAIL_MIN_RECOVER_WEIGHT;
    private static final ModConfigSpec.DoubleValue FLAIL_MAX_RECOVER_SPEED;
    private static final ModConfigSpec.IntValue FLAIL_RECOVER_TOGGLE_COOLDOWN_TICKS;
    private static final ModConfigSpec.IntValue FLAIL_MAX_HEAD_LIFE;
    private static final ModConfigSpec.IntValue FLAIL_RECOVER_LOCK_TICKS;
    private static final ModConfigSpec.DoubleValue FLAIL_ROPE_TENSION;

    // ==================================================================
    // crossbow —— 弩与弹药
    // ==================================================================
    private static final ModConfigSpec.DoubleValue CROSSBOW_BASE_VELOCITY;
    private static final ModConfigSpec.DoubleValue AMMO_DAMAGE_MULTIPLIER;
    private static final ModConfigSpec.DoubleValue ENDER_PEARL_AMMO_DAMAGE;

    // ==================================================================
    // heat —— 热量与感应
    // ==================================================================
    private static final ModConfigSpec.DoubleValue HEAT_SCALDING;
    private static final ModConfigSpec.DoubleValue HEAT_BLOCK_MAX;
    private static final ModConfigSpec.DoubleValue HEAT_LIVING_MAX;
    private static final ModConfigSpec.DoubleValue HEAT_BREAK_THRESHOLD;
    private static final ModConfigSpec.DoubleValue HEAT_RAW_BLOCK_MULTIPLIER;
    private static final ModConfigSpec.DoubleValue HEAT_DECAY_PER_TICK;
    private static final ModConfigSpec.DoubleValue HEAT_PLAYER_DECAY;
    private static final ModConfigSpec.IntValue HEAT_DECAY_DELAY_TICKS;
    private static final ModConfigSpec.DoubleValue HEAT_WATER_DECAY_MULTIPLIER;
    private static final ModConfigSpec.DoubleValue HEAT_PLAYER_IGNITE;
    private static final ModConfigSpec.IntValue PROSPECT_RADIUS;
    private static final ModConfigSpec.IntValue PROSPECT_PULL_RADIUS;
    private static final ModConfigSpec.DoubleValue PROSPECT_MAGNET_RADIUS;
    private static final ModConfigSpec.DoubleValue PROSPECT_MAGNET_SPEED_RATIO;
    private static final ModConfigSpec.IntValue PROSPECT_BURST_NUGGETS;
    private static final ModConfigSpec.IntValue PROSPECT_SCAN_INTERVAL;
    private static final ModConfigSpec.DoubleValue LENS_FLAME_HEAT;
    private static final ModConfigSpec.DoubleValue LENS_IGNITE_HEAT;
    private static final ModConfigSpec.DoubleValue LENS_HEAT_PER_STEP;

    // ==================================================================
    // loot —— 战利品
    // ==================================================================
    private static final ModConfigSpec.IntValue LOOT_IRON_TRIES;
    private static final ModConfigSpec.IntValue LOOT_GOLD_TRIES;
    private static final ModConfigSpec.IntValue LOOT_DIAMOND_TRIES;
    private static final ModConfigSpec.IntValue LOOT_ECHO_TRIES;
    private static final ModConfigSpec.IntValue LOOT_LAPIS_TRIES;
    private static final ModConfigSpec.IntValue LOOT_AMETHYST_TRIES;
    private static final ModConfigSpec.DoubleValue LOOT_GOLD_CHANCE;
    private static final ModConfigSpec.DoubleValue LOOT_TIDAL_CHANCE;
    private static final ModConfigSpec.DoubleValue LOOT_ECHO_CHANCE;
    private static final ModConfigSpec.DoubleValue LOOT_LAPIS_CHANCE;
    private static final ModConfigSpec.DoubleValue LOOT_AMETHYST_CHANCE;
    private static final ModConfigSpec.DoubleValue LOOT_FOLLOW_RATIO;
    private static final ModConfigSpec.IntValue LOOT_AMETHYST_MAX_Y;

    // ==================================================================
    // effect —— 状态效果
    // ==================================================================
    private static final ModConfigSpec.IntValue IMMORTAL_REWARD_TICKS;
    private static final ModConfigSpec.DoubleValue MONEY_DROP_CHANCE;
    private static final ModConfigSpec.IntValue MONEY_DROP_COUNT;
    private static final ModConfigSpec.IntValue MOLTEN_BURN_MAX_AMPLIFIER;
    private static final ModConfigSpec.DoubleValue MOLTEN_BURN_ARMOR_PER_LEVEL;
    private static final ModConfigSpec.IntValue MOLTEN_BURN_DAMAGE_INTERVAL;
    private static final ModConfigSpec.IntValue SHOCK_MAX_AMPLIFIER;
    private static final ModConfigSpec.IntValue BEE_LIFETIME_TICKS;
    private static final ModConfigSpec.IntValue SPIDER_EFFECT_TICKS;
    private static final ModConfigSpec.IntValue SPIDER_SLOW_AMPLIFIER;
    private static final ModConfigSpec.IntValue CAVE_SPIDER_POISON_AMPLIFIER;

    // ==================================================================
    // enchant —— 附魔
    // ==================================================================
    private static final ModConfigSpec.DoubleValue ENCH_RANGE_BONUS_PER_LEVEL;
    private static final ModConfigSpec.IntValue ENCH_RANGE_MAX_LEVEL;
    private static final ModConfigSpec.DoubleValue ENCH_AERODYNAMIC_SELF_DAMAGE;
    private static final ModConfigSpec.IntValue ENCH_REPEATER_MAX_LEVEL;
    private static final ModConfigSpec.DoubleValue ENCH_REPEATER_PENALTY_PER_LEVEL;
    private static final ModConfigSpec.DoubleValue ENCH_VANILLA_CHARGE_SECONDS;
    private static final ModConfigSpec.DoubleValue ENCH_QUICK_CHARGE_PER_LEVEL;
    private static final ModConfigSpec.DoubleValue ENCH_REPEATER_CHARGE_PER_LEVEL;
    private static final ModConfigSpec.DoubleValue ENCH_REPEATER_DAMAGE_PER_LEVEL;

    // ==================================================================
    // misc —— 其余
    // ==================================================================
    private static final ModConfigSpec.IntValue ANVIL_MAX_REPAIR_COST;
    private static final ModConfigSpec.DoubleValue ANVIL_REPAIR_BONUS_RATIO;
    private static final ModConfigSpec.IntValue POUCH_MAX_BALLS;
    private static final ModConfigSpec.IntValue POUCH_COLLECT_INTERVAL_TICKS;
    private static final ModConfigSpec.DoubleValue POUCH_COLLECT_RADIUS;
    private static final ModConfigSpec.IntValue CLUSTER_MAX_BALLS;
    private static final ModConfigSpec.IntValue CLUSTER_DROP_PICKUP_DELAY;
    private static final ModConfigSpec.DoubleValue CLUSTER_SCATTER_RADIUS;
    private static final ModConfigSpec.IntValue THUNDER_MIN_BOLTS;
    private static final ModConfigSpec.IntValue THUNDER_MAX_BOLTS;
    private static final ModConfigSpec.DoubleValue THUNDER_TOTAL_DAMAGE;
    private static final ModConfigSpec.DoubleValue THUNDER_MIN_PER_BRANCH;
    private static final ModConfigSpec.DoubleValue THUNDER_MAX_PER_BRANCH;
    private static final ModConfigSpec.DoubleValue THUNDER_PLAYER_DAMAGE_FACTOR;
    private static final ModConfigSpec.DoubleValue THUNDER_RADIUS;
    private static final ModConfigSpec.DoubleValue PULSE_RADIUS;
    private static final ModConfigSpec.IntValue PULSE_DURATION_BASE;
    private static final ModConfigSpec.IntValue PULSE_DURATION_STRONG;
    private static final ModConfigSpec.IntValue PULSE_ARMOR_TO_QUALIFY;
    private static final ModConfigSpec.IntValue PULSE_METAL_FOR_STRONG;
    private static final ModConfigSpec.IntValue PULSE_ARMOR_FOR_STRONG;
    private static final ModConfigSpec.DoubleValue DRIPSTONE_BASE_DAMAGE;

    static {
        ModConfigSpec.Builder b = new ModConfigSpec.Builder();

        // ---------------------------------------------------------- ball
        b.comment("球本体的物理与通用数值").push("ball");

        BALL_STACK_SIZE = b.comment("球的最大堆叠数")
                .defineInRange("stackSize", 64, 1, 64);
        BALL_CAP = b.comment("单个维度内球实体的上限；超出时按存在时长从久到近清掉（无掉落）")
                .defineInRange("ballCap", 50, 0, 4096);
        BALL_CAP_CHECK_INTERVAL = b.comment("球上限检查的间隔（刻）")
                .defineInRange("ballCapCheckInterval", 100, 1, 1200);
        SETTLED_LIFETIME_TICKS = b.comment("球静止后多久自动消失（刻）。默认 2400 = 2 分钟")
                .defineInRange("settledLifetimeTicks", 2400, 20, 200000);

        DEFAULT_MELT_THRESHOLD = b.comment("默认【融化】阈值")
                .defineInRange("defaultMeltThreshold", 200, 1, 100000);
        MOLTEN_THRESHOLD = b.comment("默认【熔融】阈值")
                .defineInRange("moltenThreshold", 120, 1, 100000);
        THUNDER_THRESHOLD = b.comment("默认【引雷】阈值")
                .defineInRange("thunderThreshold", 120, 1, 100000);
        BREAKER_BUDGET = b.comment("【破坏王】默认可破坏方块数")
                .defineInRange("breakerBudget", 10, 0, 4096);
        TRANSMUTE_CHANCE = b.comment("【点金】默认触发概率")
                .defineInRange("transmuteChance", 0.20D, 0.0D, 1.0D);
        MOLTEN_BURN_TICKS = b.comment("【熔融】灼烧效果的持续时间（刻）")
                .defineInRange("moltenBurnTicks", 20, 1, 20000);
        SNOWBALL_QUESTION_COOLDOWN = b.comment("「雪球？（铁粒）」的冷却（刻）")
                .defineInRange("snowballQuestionCooldown", 7, 0, 2000);
        CUT_TOUGHNESS_RATIO = b.comment("切割后保留的耐久比例")
                .defineInRange("cutToughnessRatio", 0.80D, 0.0D, 1.0D);
        GOLD_LURE_WINDOW_TICKS = b.comment("【金光闪闪】吸引猪灵的时间窗（刻）")
                .defineInRange("goldLureWindowTicks", 100, 0, 20000);
        TIDAL_SPEED_MULTIPLIER = b.comment("【潮涌】入水后的速度倍率")
                .defineInRange("tidalSpeedMultiplier", 3.0D, 1.0D, 20.0D);
        WATER_INERTIA = b.comment("水中的惯性系数")
                .defineInRange("waterInertia", 0.8D, 0.0D, 1.0D);
        DROP_LOCK_TICKS = b.comment("主人丢出后多久内不会被自己捡回（刻）")
                .defineInRange("dropLockTicks", 100, 0, 20000);

        b.comment("滚动手感").push("roll");
        ROLL_NORMAL_FRICTION = b.comment("地面摩擦系数")
                .defineInRange("normalFriction", 0.6D, 0.0D, 1.0D);
        ROLL_BASE_LOSS = b.comment("每次落地的速度损失基准")
                .defineInRange("baseLoss", 0.10D, 0.0D, 1.0D);
        ROLL_SMOOTH_BONUS = b.comment("平滑地面上的额外损耗修正")
                .defineInRange("smoothBonus", 0.086D, 0.0D, 1.0D);
        ROLL_MIN_WEIGHT_FACTOR = b.comment("重量影响系数的下限")
                .defineInRange("minWeightFactor", 0.3D, 0.01D, 10.0D);
        ROLL_MAX_WEIGHT_FACTOR = b.comment("重量影响系数的上限")
                .defineInRange("maxWeightFactor", 2.5D, 0.01D, 100.0D);
        b.pop();

        b.comment("重量系统").push("weight");
        WEIGHT_BASELINE = b.comment("重量基准值（等于它时不受额外影响）")
                .defineInRange("baseline", 4, 0, 100);
        WEIGHT_SNOWBALL_GRAVITY = b.comment("雪球系的重力")
                .defineInRange("snowballGravity", 0.03D, 0.0D, 1.0D);
        WEIGHT_ARROW_GRAVITY = b.comment("箭矢的重力")
                .defineInRange("arrowGravity", 0.05D, 0.0D, 1.0D);
        WEIGHT_HEAVY_MULTIPLIER = b.comment("最重档的重力倍率")
                .defineInRange("heavyMultiplier", 29.76D, 1.0D, 200.0D);
        b.pop();

        b.pop();

        // -------------------------------------------------------- traits
        b.comment("各词条的行为参数").push("traits");

        b.comment("【智慧】").push("wisdom");
        WISDOM_RADIUS = b.comment("索敌半径（格）")
                .defineInRange("radius", 10.0D, 1.0D, 128.0D);
        WISDOM_RELOCK_INTERVAL = b.comment("重新索敌的间隔（刻）")
                .defineInRange("relockInterval", 10, 1, 200);
        WISDOM_GIVEUP_TICKS = b.comment("空追多久后放弃并放开重力（刻）")
                .defineInRange("giveUpTicks", 100, 1, 200000);
        WISDOM_HIT_GRACE_TICKS = b.comment("命中后「暂不判静止」的宽限（刻）")
                .defineInRange("hitGraceTicks", 10, 0, 200);
        WISDOM_GLOW_WEIGHT = b.comment("发光目标的距离权重（越小越优先）。0.5 = 10 格算 5 格")
                .defineInRange("glowWeight", 0.5D, 0.01D, 1.0D);
        WISDOM_GLOW_CHASE_MAX_TICKS = b.comment("对发光目标连续追踪的硬上限（刻），防止咬住不放")
                .defineInRange("glowChaseMaxTicks", 400, 20, 200000);
        b.pop();

        b.comment("【滚雪球】").push("snowball");
        SNOWBALL_ORBIT_RADIUS = b.comment("子球绕母球的半径（格）")
                .defineInRange("orbitRadius", 0.5D, 0.0D, 8.0D);
        SNOWBALL_ORBIT_ANGULAR_SPEED = b.comment("子球的角速度（弧度/秒）。默认 π ≈ 3.1416")
                .defineInRange("orbitAngularSpeed", Math.PI, 0.0D, 100.0D);
        SNOWBALL_ORBITER_SCALE = b.comment("子球相对主球的尺寸倍率")
                .defineInRange("orbiterScale", 0.25D, 0.01D, 2.0D);
        b.pop();

        b.comment("【尖啸】").push("shriek");
        SHRIEK_PATH_RADIUS = b.comment("路径上的判定半径（格）")
                .defineInRange("pathRadius", 3.0D, 0.0D, 32.0D);
        SHRIEK_IMPACT_RADIUS = b.comment("碰撞点的范围伤害半径（格）")
                .defineInRange("impactRadius", 10.0D, 0.0D, 64.0D);
        SHRIEK_PATH_DAMAGE = b.comment("路径上的伤害")
                .defineInRange("pathDamage", 10.0D, 0.0D, 10000.0D);
        SHRIEK_IMPACT_DAMAGE = b.comment("碰撞点的范围伤害")
                .defineInRange("impactDamage", 20.0D, 0.0D, 10000.0D);
        SHRIEK_MAX_RANGE = b.comment("总射程（格）")
                .defineInRange("maxRange", 256.0D, 8.0D, 4096.0D);
        SHRIEK_SPEED_FOR_TRAITS = b.comment("计算词条时用的等效速度")
                .defineInRange("speedForTraits", 32.0D, 1.0D, 1024.0D);
        SHRIEK_SUBSTEPS = b.comment("同一刻内叠加的物理步数（与上面的速度相乘 = 射程）")
                .defineInRange("substeps", 8, 1, 64);
        b.pop();

        b.comment("【招蜂引蝶】").push("bees");
        BEE_HEALTH = b.comment("召唤出的蜜蜂血量")
                .defineInRange("health", 3.0D, 0.5D, 200.0D);
        BEE_SPAWN_RADIUS = b.comment("蜜蜂生成的散布半径")
                .defineInRange("spawnRadius", 1.6D, 0.0D, 16.0D);
        b.pop();

        b.comment("【敛财】【滋养】【封印】").push("misc_traits");
        MONEY_TICKS = b.comment("【敛财】的持续时间（刻）")
                .defineInRange("moneyTicks", 200, 1, 200000);
        NURTURE_TICKS = b.comment("【滋养】的持续时间（刻）")
                .defineInRange("nurtureTicks", 60, 1, 200000);
        SEAL_PLAYER_TICKS = b.comment("【封印】对玩家的持续时间（刻）")
                .defineInRange("sealPlayerTicks", 60, 0, 200000);
        SEAL_MOB_TICKS = b.comment("【封印】对生物的持续时间（刻）")
                .defineInRange("sealMobTicks", 200, 0, 200000);
        b.pop();

        b.comment("【尖刺】").push("spike");
        SPIKE_COUNT = b.comment("尖刺数量")
                .defineInRange("count", 8, 1, 64);
        SPIKE_ANGLE_DEG = b.comment("尖刺张开角度（度）")
                .defineInRange("angleDeg", 60.0D, 1.0D, 179.0D);
        SPIKE_APEX = b.comment("尖刺顶点高度（格）")
                .defineInRange("apex", 2.0D, 0.0D, 16.0D);
        b.pop();

        CONDUCTION_RADIUS = b.comment("【导电】的传递半径（格）")
                .defineInRange("conductionRadius", 32.0D, 1.0D, 256.0D);

        b.comment("【金光闪闪】对猪灵的吸引").push("piglin");
        PIGLIN_LURE_RADIUS = b.comment("吸引半径（格）")
                .defineInRange("lureRadius", 32.0D, 1.0D, 256.0D);
        PIGLIN_LURE_NAV_INTERVAL = b.comment("寻路重算间隔（刻）")
                .defineInRange("navInterval", 5, 1, 200);
        b.pop();

        b.pop();

        // ----------------------------------------------------------- mob
        b.comment("怪物捡球 / 用球").push("mob");

        MOB_CARRY_CHANCE = b.comment("生成时携带球的概率（通用怪）")
                .defineInRange("carryChance", 0.10D, 0.0D, 1.0D);
        MOB_PICKUP_RADIUS = b.comment("捡球半径（格）")
                .defineInRange("pickupRadius", 1.5D, 0.0D, 32.0D);
        MOB_PICKUP_CHANCE = b.comment("每次尝试的捡球概率")
                .defineInRange("pickupChance", 0.01D, 0.0D, 1.0D);
        MOB_PICKUP_TRY_INTERVAL = b.comment("捡球尝试的间隔（刻）")
                .defineInRange("pickupTryInterval", 2, 1, 200);
        MOB_SEEK_RADIUS = b.comment("主动去找球的搜索半径（格）")
                .defineInRange("seekRadius", 8.0D, 0.0D, 64.0D);
        MOB_SEEK_SPEED = b.comment("去拿球时的移动速度")
                .defineInRange("seekSpeed", 1.0D, 0.0D, 10.0D);
        MOB_SEEK_SCAN_INTERVAL = b.comment("寻球扫描间隔（刻）")
                .defineInRange("seekScanInterval", 10, 1, 200);
        MOB_CATCH_CHANCE_EASY = b.comment("简单难度下接住球的概率")
                .defineInRange("catchChanceEasy", 0.05D, 0.0D, 1.0D);
        MOB_CATCH_CHANCE_NORMAL = b.comment("普通难度下接住球的概率")
                .defineInRange("catchChanceNormal", 0.10D, 0.0D, 1.0D);
        MOB_CATCH_CHANCE_HARD = b.comment("困难难度下接住球的概率")
                .defineInRange("catchChanceHard", 0.25D, 0.0D, 1.0D);
        MOB_CHARGE_NONE_CHANCE = b.comment("怪物投球时不蓄力的概率")
                .defineInRange("chargeNoneChance", 0.30D, 0.0D, 1.0D);
        MOB_CHARGE_ONE_CHANCE = b.comment("蓄力一级的概率")
                .defineInRange("chargeOneChance", 0.40D, 0.0D, 1.0D);
        MOB_CHARGE_TWO_CHANCE = b.comment("蓄力两级的概率")
                .defineInRange("chargeTwoChance", 0.20D, 0.0D, 1.0D);
        DISPLAY_SWEEP_DELAY_TICKS = b.comment("开服后等多久再清扫遗留图标（刻）")
                .defineInRange("displaySweepDelayTicks", 60, 0, 12000);
        DISPLAY_SWEEP_INTERVAL = b.comment("周期性「宿主校验」清扫的间隔（刻）")
                .defineInRange("displaySweepInterval", 100, 1, 12000);

        AIM_DROP_RATIO = b.comment("投球时按距离下压的比例")
                .defineInRange("aimDropRatio", 0.5D, 0.0D, 5.0D);
        AIM_LIFT_BASE = b.comment("瞄准抬升的基准量")
                .defineInRange("aimLiftBase", 0.02D, 0.0D, 1.0D);
        AIM_LIFT_PER_BLOCK = b.comment("每格距离的抬升量")
                .defineInRange("aimLiftPerBlock", 0.005D, 0.0D, 0.5D);
        AIM_LIFT_MAX = b.comment("抬升的上限")
                .defineInRange("aimLiftMax", 0.08D, 0.0D, 2.0D);

        b.comment("掠夺者 · 弩弹药").push("pillager");
        PILLAGER_AMMO_CHANCE = b.comment("生成时被打上「用球当弹药」标记的概率")
                .defineInRange("ammoChance", 0.20D, 0.0D, 1.0D);
        b.pop();

        b.comment("烈焰人 · 特殊规则").push("blaze");
        BLAZE_CARRY_CHANCE = b.comment("生成时携带球的概率")
                .defineInRange("carryChance", 0.60D, 0.0D, 1.0D);
        BLAZE_CARRY_MIN = b.comment("携带数量下限")
                .defineInRange("carryMin", 1, 0, 64);
        BLAZE_CARRY_MAX = b.comment("携带数量上限")
                .defineInRange("carryMax", 11, 0, 64);
        BLAZE_PICKUP_CHANCE = b.comment("每次捡球尝试的概率")
                .defineInRange("pickupChance", 0.30D, 0.0D, 1.0D);
        BLAZE_PICKUP_XZ = b.comment("捡球范围的水平半径（格）")
                .defineInRange("pickupXZ", 15.0D, 0.0D, 64.0D);
        BLAZE_PICKUP_Y = b.comment("捡球范围的垂直半径（格）")
                .defineInRange("pickupY", 5.0D, 0.0D, 64.0D);
        BLAZE_MAX_BALLS = b.comment("最多同时持有几颗球")
                .defineInRange("maxBalls", 12, 1, 256);
        BLAZE_BURST_MIN = b.comment("一轮连射的最少发数")
                .defineInRange("burstMin", 3, 1, 64);
        BLAZE_CHARGE_TICKS = b.comment("蓄力时长（刻）")
                .defineInRange("chargeTicks", 60, 1, 2000);
        BLAZE_SHOT_INTERVAL = b.comment("连射间隔（刻）")
                .defineInRange("shotInterval", 6, 1, 200);
        BLAZE_COOLDOWN_TICKS = b.comment("射击后的冷却（刻）")
                .defineInRange("cooldownTicks", 100, 0, 20000);
        BLAZE_ROD_LENGTH = b.comment("八肢的杆长（渲染，像素）")
                .defineInRange("rodLength", 8.0D, 0.0D, 64.0D);
        BLAZE_ROD_BALL_SCALE = b.comment("八肢上球的缩放")
                .defineInRange("rodBallScale", 0.4D, 0.01D, 4.0D);
        b.pop();

        b.comment("幻翼").push("phantom");
        PHANTOM_DIVE_ALIGN = b.comment("俯冲判定的朝向对齐阈值")
                .defineInRange("diveAlign", 0.7D, 0.0D, 1.0D);
        PHANTOM_BALL_SEARCH_RADIUS = b.comment("找球的半径（格）")
                .defineInRange("ballSearchRadius", 5.5D, 0.0D, 64.0D);
        PHANTOM_PICKUP_RANGE_SQR = b.comment("捡球范围的平方（格²）")
                .defineInRange("pickupRangeSqr", 4.0D, 0.0D, 4096.0D);
        PHANTOM_BALL_CHASE_SPEED = b.comment("追球的速度")
                .defineInRange("ballChaseSpeed", 0.5D, 0.0D, 10.0D);
        PHANTOM_CLIMB_SPEED = b.comment("爬升速度")
                .defineInRange("climbSpeed", 1.0D, 0.0D, 10.0D);
        PHANTOM_SPEED_BONUS = b.comment("拿到球后的速度加成")
                .defineInRange("speedBonus", 0.5D, 0.0D, 10.0D);
        PHANTOM_LEAD_TICKS = b.comment("提前量（刻）")
                .defineInRange("leadTicks", 8.0D, 0.0D, 200.0D);
        PHANTOM_CLIMB_HEIGHT = b.comment("爬升高度（格）")
                .defineInRange("climbHeight", 40.0D, 0.0D, 512.0D);
        PHANTOM_CLIMB_TICKS = b.comment("爬升持续时长（刻）")
                .defineInRange("climbTicks", 60, 1, 5000);
        PHANTOM_GLOW_TICKS = b.comment("发光时长（刻）")
                .defineInRange("glowTicks", 40, 0, 20000);
        PHANTOM_GLOW_REFRESH = b.comment("发光刷新的间隔（刻）")
                .defineInRange("glowRefresh", 20, 1, 2000);
        PHANTOM_PICKUP_COOLDOWN_TICKS = b.comment("两次捡球之间的冷却（刻）")
                .defineInRange("pickupCooldownTicks", 600, 0, 200000);
        PHANTOM_BOMB_THROW_DISTANCE = b.comment("投弹的距离（格）")
                .defineInRange("bombThrowDistance", 10.0D, 0.0D, 256.0D);
        PHANTOM_BOMB_ACCEL = b.comment("投弹加速度")
                .defineInRange("bombAccel", 1.60D, 0.0D, 64.0D);
        PHANTOM_BOMB_MIN_SPEED = b.comment("投弹速度下限")
                .defineInRange("bombMinSpeed", 0.35D, 0.0D, 64.0D);
        PHANTOM_BOMB_MAX_SPEED = b.comment("投弹速度上限")
                .defineInRange("bombMaxSpeed", 3.0D, 0.0D, 64.0D);
        b.pop();

        b.comment("苦力怕").push("creeper");
        CREEPER_MAX_SWELL = b.comment("引信总长（刻）")
                .defineInRange("maxSwell", 30, 1, 2000);
        CREEPER_THROW_BEFORE_TICKS = b.comment("爆炸前多少刻把球甩出去（刻）")
                .defineInRange("throwBeforeTicks", 2, 0, 2000);
        CREEPER_THROW_FORWARD_OFFSET = b.comment("甩出位置的前移量（格）")
                .defineInRange("throwForwardOffset", 0.7D, 0.0D, 8.0D);
        CREEPER_PUSH_HAND_MULTIPLIER = b.comment("被推手时的投掷速度倍率")
                .defineInRange("pushHandThrowMultiplier", 5.0D, 1.0D, 64.0D);
        CREEPER_EXPLOSION_RADIUS = b.comment("爆炸半径（格）")
                .defineInRange("explosionRadius", 3.0D, 0.0D, 64.0D);
        CREEPER_HEAD_ICON_LIFT = b.comment("头顶图标的抬升（格）")
                .defineInRange("headIconLift", 0.42D, 0.0D, 8.0D);
        b.pop();

        b.comment("嘎枝").push("creaking");
        CREAKING_CHARGE_TICKS = b.comment("蓄力时长（刻）")
                .defineInRange("chargeTicks", 20, 1, 2000);
        CREAKING_CHARGE_LEVEL_TIMES = b.comment("蓄力等级倍数")
                .defineInRange("chargeLevelTimes", 2, 1, 32);
        b.pop();

        b.pop();

        // ----------------------------------------------------------- dog
        b.comment("狗的捡球与拦截").push("dog");
        DOG_SCAN_RADIUS = b.comment("找球的搜索半径（格）")
                .defineInRange("scanRadius", 12.0D, 0.0D, 128.0D);
        DOG_DELIVER_DISTANCE = b.comment("送到主人身边多近算送达（格）")
                .defineInRange("deliverDistance", 2.5D, 0.0D, 32.0D);
        DOG_INTERCEPT_PATH_RADIUS = b.comment("拦截时认定的「球→主人」路径半径（格）")
                .defineInRange("interceptPathRadius", 8.0D, 0.0D, 64.0D);
        DOG_INTERCEPT_BALL_DIST = b.comment("多远的球才值得去拦（格）")
                .defineInRange("interceptBallDist", 28.0D, 0.0D, 256.0D);
        DOG_INTERCEPT_MIN_SPEED = b.comment("球速低于它就懒得拦")
                .defineInRange("interceptMinSpeed", 0.15D, 0.0D, 16.0D);
        DOG_CD_PICKUP_HIGH = b.comment("高血量档的捡球冷却（刻）")
                .defineInRange("cdPickupHigh", 100, 0, 20000);
        DOG_CD_PICKUP_MID = b.comment("中血量档的捡球冷却（刻）")
                .defineInRange("cdPickupMid", 60, 0, 20000);
        DOG_CD_PICKUP_LOW = b.comment("低血量档的捡球冷却（刻）")
                .defineInRange("cdPickupLow", 30, 0, 20000);
        DOG_CD_INTERCEPT = b.comment("拦截的冷却（刻）")
                .defineInRange("cdIntercept", 200, 0, 20000);
        DOG_INTERCEPT_BUFF_TICKS = b.comment("拦截成功后的加速持续（刻）")
                .defineInRange("interceptBuffTicks", 60, 0, 20000);
        DOG_INTERCEPT_SPEED_AMP = b.comment("拦截加速的等级（amplifier，4 = 速度 V）")
                .defineInRange("interceptSpeedAmp", 4, 0, 32);
        DOG_INTERCEPT_JUMP_AMP = b.comment("拦截跳跃的等级（amplifier，2 = 跳跃提升 III）")
                .defineInRange("interceptJumpAmp", 2, 0, 32);
        DOG_LOW_HP_SPEED_AMP = b.comment("低血量时的加速等级（amplifier，1 = 速度 II）")
                .defineInRange("lowHpSpeedAmp", 1, 0, 32);
        DOG_NAV_SPEED = b.comment("寻路速度")
                .defineInRange("navSpeed", 1.1D, 0.0D, 10.0D);
        DOG_PICKUP_REACH = b.comment("捡起球的实际距离（格）")
                .defineInRange("pickupReach", 1.6D, 0.0D, 16.0D);
        DOG_INTERCEPT_CHASE_SPEED = b.comment("去拦截时的移动速度")
                .defineInRange("interceptChaseSpeed", 1.6D, 0.0D, 10.0D);
        DOG_INTERCEPT_JUMP_HORIZ = b.comment("拦截起跳的水平分量")
                .defineInRange("interceptJumpHoriz", 2.5D, 0.0D, 10.0D);
        DOG_INTERCEPT_JUMP_HEIGHT = b.comment("拦截起跳的垂直分量")
                .defineInRange("interceptJumpHeight", 1.0D, 0.0D, 10.0D);
        DOG_INTERCEPT_MAX_LEAD_TICKS = b.comment("拦截预测的最大提前量（刻）")
                .defineInRange("interceptMaxLeadTicks", 20.0D, 0.0D, 200.0D);
        b.pop();

        // --------------------------------------------------------- flail
        b.comment("流星锤").push("flail");
        FLAIL_MAX_LINE_LENGTH = b.comment("绳子的最大长度（格）")
                .defineInRange("maxLineLength", 30.0D, 1.0D, 256.0D);
        FLAIL_SPIN_RADIUS = b.comment("蓄力环绕的半径（格）")
                .defineInRange("spinRadius", 1.5D, 0.0D, 32.0D);
        FLAIL_SPIN_HEIGHT = b.comment("蓄力环绕的高度（格）")
                .defineInRange("spinHeight", 1.75D, 0.0D, 32.0D);
        FLAIL_SPIN_PERIOD_TICKS = b.comment("环绕一圈的刻数")
                .defineInRange("spinPeriodTicks", 10, 1, 200);
        FLAIL_RECOVER_SPEED_NUMERATOR = b.comment("回收速度的分子（越大收得越快）")
                .defineInRange("recoverSpeedNumerator", 30.0D, 1.0D, 500.0D);
        FLAIL_MIN_RECOVER_WEIGHT = b.comment("回收速度计算里的重量下限")
                .defineInRange("minRecoverWeight", 0.5D, 0.01D, 32.0D);
        FLAIL_MAX_RECOVER_SPEED = b.comment("回收速度上限")
                .defineInRange("maxRecoverSpeed", 120.0D, 1.0D, 1024.0D);
        FLAIL_RECOVER_TOGGLE_COOLDOWN_TICKS = b.comment("收放切换的冷却（刻）")
                .defineInRange("recoverToggleCooldownTicks", 6, 0, 2000);
        FLAIL_MAX_HEAD_LIFE = b.comment("锤头的最长存活时间（刻）")
                .defineInRange("maxHeadLife", 6000, 20, 200000);
        FLAIL_RECOVER_LOCK_TICKS = b.comment("回收后的锁定时间（刻）")
                .defineInRange("recoverLockTicks", 10, 0, 2000);
        FLAIL_ROPE_TENSION = b.comment("绳子的张力系数")
                .defineInRange("ropeTension", 0.06D, 0.0D, 10.0D);
        b.pop();

        // ------------------------------------------------------ crossbow
        b.comment("弩与弹药").push("crossbow");
        CROSSBOW_BASE_VELOCITY = b.comment("弩箭的基础速度")
                .defineInRange("baseVelocity", 3.15D, 0.1D, 64.0D);
        AMMO_DAMAGE_MULTIPLIER = b.comment("球当弹药时的伤害倍率")
                .defineInRange("ammoDamageMultiplier", 2.0D, 0.0D, 64.0D);
        ENDER_PEARL_AMMO_DAMAGE = b.comment("末影珍珠当弹药时的伤害")
                .defineInRange("enderPearlAmmoDamage", 5.0D, 0.0D, 1000.0D);
        b.pop();

        // ---------------------------------------------------------- heat
        b.comment("热量与感应").push("heat");
        HEAT_SCALDING = b.comment("烫伤阈值")
                .defineInRange("scalding", 50.0D, 0.0D, 100000.0D);
        HEAT_BLOCK_MAX = b.comment("普通方块的热量上限")
                .defineInRange("blockMax", 200.0D, 1.0D, 100000.0D);
        HEAT_LIVING_MAX = b.comment("生物的热量上限")
                .defineInRange("livingMax", 200.0D, 1.0D, 100000.0D);
        HEAT_BREAK_THRESHOLD = b.comment("方块被熔化的热量阈值")
                .defineInRange("breakThreshold", 200.0D, 1.0D, 100000.0D);
        HEAT_RAW_BLOCK_MULTIPLIER = b.comment("粗矿块的热量倍率")
                .defineInRange("rawBlockMultiplier", 8.0D, 1.0D, 1000.0D);
        HEAT_DECAY_PER_TICK = b.comment("每刻衰减的热量")
                .defineInRange("decayPerTick", 0.2D, 0.0D, 1000.0D);
        HEAT_PLAYER_DECAY = b.comment("玩家身上热量的衰减")
                .defineInRange("playerDecay", 0.2D, 0.0D, 1000.0D);
        HEAT_DECAY_DELAY_TICKS = b.comment("离开热源后多久开始衰减（刻）")
                .defineInRange("decayDelayTicks", 20, 0, 20000);
        HEAT_WATER_DECAY_MULTIPLIER = b.comment("水中的衰减倍率")
                .defineInRange("waterDecayMultiplier", 10.0D, 1.0D, 1000.0D);
        HEAT_PLAYER_IGNITE = b.comment("玩家被点燃的热量阈值")
                .defineInRange("playerIgnite", 100.0D, 1.0D, 100000.0D);
        PROSPECT_RADIUS = b.comment("【感应】的扫描半径（格）")
                .defineInRange("prospectRadius", 7, 1, 64);
        PROSPECT_PULL_RADIUS = b.comment("把金属拽过来的半径（格）")
                .defineInRange("pullRadius", 7, 1, 64);
        PROSPECT_MAGNET_RADIUS = b.comment("【磁吸】的半径（格）")
                .defineInRange("magnetRadius", 2.5D, 0.0D, 64.0D);
        PROSPECT_MAGNET_SPEED_RATIO = b.comment("【磁吸】的拽动速度比例")
                .defineInRange("magnetSpeedRatio", 0.5D, 0.0D, 10.0D);
        PROSPECT_BURST_NUGGETS = b.comment("一次爆出的粒数")
                .defineInRange("burstNuggets", 2, 1, 64);
        PROSPECT_SCAN_INTERVAL = b.comment("扫描间隔（刻）")
                .defineInRange("scanInterval", 8, 1, 200);
        b.comment("【透镜】").push("lens");
        LENS_FLAME_HEAT = b.comment("火焰粒子的热量")
                .defineInRange("flameParticleHeat", 50.0D, 0.0D, 100000.0D);
        LENS_IGNITE_HEAT = b.comment("点燃阈值")
                .defineInRange("igniteHeat", 100.0D, 1.0D, 100000.0D);
        LENS_HEAT_PER_STEP = b.comment("每步加热量")
                .defineInRange("heatPerStep", 1.0D, 0.0D, 1000.0D);
        b.pop();
        b.pop();

        // ---------------------------------------------------------- loot
        b.comment("战利品概率").push("loot");
        LOOT_IRON_TRIES = b.comment("铁球：每个区块的尝试次数")
                .defineInRange("ironTries", 3, 0, 64);
        LOOT_GOLD_TRIES = b.comment("金球：尝试次数")
                .defineInRange("goldTries", 3, 0, 64);
        LOOT_DIAMOND_TRIES = b.comment("钻石球：尝试次数")
                .defineInRange("diamondTries", 3, 0, 64);
        LOOT_ECHO_TRIES = b.comment("回响球：尝试次数")
                .defineInRange("echoTries", 2, 0, 64);
        LOOT_LAPIS_TRIES = b.comment("青金石球：尝试次数")
                .defineInRange("lapisTries", 2, 0, 64);
        LOOT_AMETHYST_TRIES = b.comment("紫水晶球：尝试次数")
                .defineInRange("amethystTries", 3, 0, 64);
        LOOT_GOLD_CHANCE = b.comment("金球：每次尝试的命中概率")
                .defineInRange("goldChance", 0.20D, 0.0D, 1.0D);
        LOOT_TIDAL_CHANCE = b.comment("潮汐球：概率")
                .defineInRange("tidalChance", 0.30D, 0.0D, 1.0D);
        LOOT_ECHO_CHANCE = b.comment("回响球：概率")
                .defineInRange("echoChance", 0.02D, 0.0D, 1.0D);
        LOOT_LAPIS_CHANCE = b.comment("青金石球：概率")
                .defineInRange("lapisChance", 0.10D, 0.0D, 1.0D);
        LOOT_AMETHYST_CHANCE = b.comment("紫水晶球：概率")
                .defineInRange("amethystChance", 0.10D, 0.0D, 1.0D);
        LOOT_FOLLOW_RATIO = b.comment("跟随其他矿物的比例")
                .defineInRange("followRatio", 0.30D, 0.0D, 1.0D);
        LOOT_AMETHYST_MAX_Y = b.comment("紫水晶球的最高生成 Y")
                .defineInRange("amethystMaxY", 30, -64, 320);
        b.pop();

        // -------------------------------------------------------- effect
        b.comment("状态效果").push("effect");
        IMMORTAL_REWARD_TICKS = b.comment("【不朽】的奖励时长（刻）")
                .defineInRange("immortalRewardTicks", 1200, 0, 200000);
        MONEY_DROP_CHANCE = b.comment("【敛财】每次掉钱的概率")
                .defineInRange("moneyDropChance", 0.25D, 0.0D, 1.0D);
        MONEY_DROP_COUNT = b.comment("【敛财】每次掉几个")
                .defineInRange("moneyDropCount", 1, 1, 64);
        MOLTEN_BURN_MAX_AMPLIFIER = b.comment("【熔融物烧伤】的最高等级（amplifier）")
                .defineInRange("moltenBurnMaxAmplifier", 4, 0, 32);
        MOLTEN_BURN_ARMOR_PER_LEVEL = b.comment("每多少点护甲提升一级")
                .defineInRange("moltenBurnArmorPerLevel", 10.0D, 1.0D, 1000.0D);
        MOLTEN_BURN_DAMAGE_INTERVAL = b.comment("灼烧的伤害间隔（刻）")
                .defineInRange("moltenBurnDamageInterval", 20, 1, 2000);
        SHOCK_MAX_AMPLIFIER = b.comment("【电击】的最高等级（amplifier）")
                .defineInRange("shockMaxAmplifier", 4, 0, 32);
        BEE_LIFETIME_TICKS = b.comment("召唤蜜蜂的存活时间（刻）")
                .defineInRange("beeLifetimeTicks", 160, 1, 200000);
        SPIDER_EFFECT_TICKS = b.comment("蜘蛛球附加效果的时长（刻）")
                .defineInRange("spiderEffectTicks", 100, 0, 200000);
        SPIDER_SLOW_AMPLIFIER = b.comment("蜘蛛：缓慢等级（amplifier，3 = 缓慢 IV）")
                .defineInRange("spiderSlowAmplifier", 3, 0, 32);
        CAVE_SPIDER_POISON_AMPLIFIER = b.comment("洞穴蜘蛛：中毒等级（amplifier）")
                .defineInRange("caveSpiderPoisonAmplifier", 1, 0, 32);
        b.pop();

        // ------------------------------------------------------- enchant
        b.comment("附魔").push("enchant");
        ENCH_RANGE_BONUS_PER_LEVEL = b.comment("每级增加的射程比例")
                .defineInRange("rangeBonusPerLevel", 0.30D, 0.0D, 10.0D);
        ENCH_RANGE_MAX_LEVEL = b.comment("射程附魔的最高等级")
                .defineInRange("rangeMaxLevel", 3, 1, 32);
        ENCH_AERODYNAMIC_SELF_DAMAGE = b.comment("空气动力球的自伤")
                .defineInRange("aerodynamicSelfDamage", 1.0D, 0.0D, 1000.0D);
        ENCH_REPEATER_MAX_LEVEL = b.comment("连发附魔的最高等级")
                .defineInRange("repeaterMaxLevel", 3, 1, 32);
        ENCH_REPEATER_PENALTY_PER_LEVEL = b.comment("连发每级的惩罚比例")
                .defineInRange("repeaterPenaltyPerLevel", 0.30D, 0.0D, 10.0D);
        ENCH_VANILLA_CHARGE_SECONDS = b.comment("原版弩的蓄力秒数")
                .defineInRange("vanillaChargeSeconds", 1.25D, 0.01D, 60.0D);
        ENCH_QUICK_CHARGE_PER_LEVEL = b.comment("快速装填每级减少的秒数")
                .defineInRange("quickChargePerLevel", 0.2D, 0.0D, 10.0D);
        ENCH_REPEATER_CHARGE_PER_LEVEL = b.comment("连发每级增加的秒数")
                .defineInRange("repeaterChargePerLevel", 0.15D, 0.0D, 10.0D);
        ENCH_REPEATER_DAMAGE_PER_LEVEL = b.comment("连发每级增加的伤害比例")
                .defineInRange("repeaterDamagePerLevel", 0.10D, 0.0D, 10.0D);
        b.pop();

        // ---------------------------------------------------------- misc
        b.comment("其余").push("misc");
        ANVIL_MAX_REPAIR_COST = b.comment("铁砧修理的最大经验成本")
                .defineInRange("anvilMaxRepairCost", 30, 0, 2000);
        ANVIL_REPAIR_BONUS_RATIO = b.comment("铁砧修理的额外耐久比例")
                .defineInRange("anvilRepairBonusRatio", 0.12D, 0.0D, 1.0D);
        POUCH_MAX_BALLS = b.comment("收纳袋每段能装多少格")
                .defineInRange("pouchMaxBalls", 54, 1, 512);
        POUCH_COLLECT_INTERVAL_TICKS = b.comment("收纳袋自动吸球的间隔（刻）")
                .defineInRange("pouchCollectIntervalTicks", 10, 1, 2000);
        POUCH_COLLECT_RADIUS = b.comment("收纳袋的吸球半径（格）")
                .defineInRange("pouchCollectRadius", 2.0D, 0.0D, 64.0D);
        CLUSTER_MAX_BALLS = b.comment("球堆的最大容量")
                .defineInRange("clusterMaxBalls", 64, 1, 4096);
        CLUSTER_DROP_PICKUP_DELAY = b.comment("球堆掉落物多久后才能被捡（刻）")
                .defineInRange("clusterDropPickupDelay", 40, 0, 20000);
        CLUSTER_SCATTER_RADIUS = b.comment("破碎时掉落物的散布半径（格）")
                .defineInRange("clusterScatterRadius", 0.6D, 0.0D, 8.0D);

        b.comment("【引雷】").push("thunder");
        THUNDER_MIN_BOLTS = b.comment("最少雷击数")
                .defineInRange("minBolts", 4, 1, 64);
        THUNDER_MAX_BOLTS = b.comment("最多雷击数")
                .defineInRange("maxBolts", 9, 1, 64);
        THUNDER_TOTAL_DAMAGE = b.comment("总伤害")
                .defineInRange("totalDamage", 60.0D, 0.0D, 10000.0D);
        THUNDER_MIN_PER_BRANCH = b.comment("每条分支的最小伤害")
                .defineInRange("minPerBranch", 5.0D, 0.0D, 10000.0D);
        THUNDER_MAX_PER_BRANCH = b.comment("每条分支的最大伤害")
                .defineInRange("maxPerBranch", 20.0D, 0.0D, 10000.0D);
        THUNDER_PLAYER_DAMAGE_FACTOR = b.comment("对玩家的伤害系数")
                .defineInRange("playerDamageFactor", 0.2D, 0.0D, 10.0D);
        THUNDER_RADIUS = b.comment("索敌半径（格）")
                .defineInRange("radius", 16.0D, 0.0D, 256.0D);
        b.pop();

        b.comment("【脉冲】").push("pulse");
        PULSE_RADIUS = b.comment("作用半径（格）")
                .defineInRange("radius", 7.0D, 0.0D, 64.0D);
        PULSE_DURATION_BASE = b.comment("基础持续（刻）")
                .defineInRange("durationBase", 60, 1, 20000);
        PULSE_DURATION_STRONG = b.comment("强化版的持续（刻）")
                .defineInRange("durationStrong", 100, 1, 20000);
        PULSE_ARMOR_TO_QUALIFY = b.comment("达到多少护甲才算「有装备」")
                .defineInRange("armorToQualify", 20, 0, 200);
        PULSE_METAL_FOR_STRONG = b.comment("多少件金属才触发强化")
                .defineInRange("metalForStrong", 4, 1, 64);
        PULSE_ARMOR_FOR_STRONG = b.comment("多少护甲触发强化")
                .defineInRange("armorForStrong", 40, 1, 200);
        b.pop();

        DRIPSTONE_BASE_DAMAGE = b.comment("滴水石碎片的基础伤害")
                .defineInRange("dripstoneBaseDamage", 3.0D, 0.0D, 1000.0D);

        b.pop();

        SPEC = b.build();
    }

    private Config() {
    }

    // ==================================================================
    // 取值方法 —— 代码里一律读这些，别直接碰 ConfigValue
    // ==================================================================

    // ---------- ball ----------
    public static int ballStackSize() { return BALL_STACK_SIZE.get(); }
    public static int ballCap() { return BALL_CAP.get(); }
    public static int ballCapCheckInterval() { return BALL_CAP_CHECK_INTERVAL.get(); }
    public static int settledLifetimeTicks() { return SETTLED_LIFETIME_TICKS.get(); }
    public static int defaultMeltThreshold() { return DEFAULT_MELT_THRESHOLD.get(); }
    public static int moltenThreshold() { return MOLTEN_THRESHOLD.get(); }
    public static int thunderThreshold() { return THUNDER_THRESHOLD.get(); }
    public static int breakerBudget() { return BREAKER_BUDGET.get(); }
    public static float transmuteChance() { return TRANSMUTE_CHANCE.get().floatValue(); }
    public static int moltenBurnTicks() { return MOLTEN_BURN_TICKS.get(); }
    public static int snowballQuestionCooldown() { return SNOWBALL_QUESTION_COOLDOWN.get(); }
    public static float cutToughnessRatio() { return CUT_TOUGHNESS_RATIO.get().floatValue(); }
    public static int goldLureWindowTicks() { return GOLD_LURE_WINDOW_TICKS.get(); }
    public static float tidalSpeedMultiplier() { return TIDAL_SPEED_MULTIPLIER.get().floatValue(); }
    public static float waterInertia() { return WATER_INERTIA.get().floatValue(); }
    public static int dropLockTicks() { return DROP_LOCK_TICKS.get(); }

    public static double rollNormalFriction() { return ROLL_NORMAL_FRICTION.get(); }
    public static double rollBaseLoss() { return ROLL_BASE_LOSS.get(); }
    public static double rollSmoothBonus() { return ROLL_SMOOTH_BONUS.get(); }
    public static double rollMinWeightFactor() { return ROLL_MIN_WEIGHT_FACTOR.get(); }
    public static double rollMaxWeightFactor() { return ROLL_MAX_WEIGHT_FACTOR.get(); }

    public static int weightBaseline() { return WEIGHT_BASELINE.get(); }
    public static double weightSnowballGravity() { return WEIGHT_SNOWBALL_GRAVITY.get(); }
    public static double weightArrowGravity() { return WEIGHT_ARROW_GRAVITY.get(); }
    public static double weightHeavyMultiplier() { return WEIGHT_HEAVY_MULTIPLIER.get(); }

    // ---------- traits ----------
    public static double wisdomRadius() { return WISDOM_RADIUS.get(); }
    public static int wisdomRelockInterval() { return WISDOM_RELOCK_INTERVAL.get(); }
    public static int wisdomGiveUpTicks() { return WISDOM_GIVEUP_TICKS.get(); }
    public static int wisdomHitGraceTicks() { return WISDOM_HIT_GRACE_TICKS.get(); }
    public static double wisdomGlowWeight() { return WISDOM_GLOW_WEIGHT.get(); }
    public static int wisdomGlowChaseMaxTicks() { return WISDOM_GLOW_CHASE_MAX_TICKS.get(); }

    public static double snowballOrbitRadius() { return SNOWBALL_ORBIT_RADIUS.get(); }
    /** 子球的角速度（弧度/刻）—— 配置里写的是「弧度/秒」，这里换算成每刻。 */
    public static double snowballOrbitAngularSpeedPerTick() { return SNOWBALL_ORBIT_ANGULAR_SPEED.get() / 20.0D; }
    public static float snowballOrbiterScale() { return SNOWBALL_ORBITER_SCALE.get().floatValue(); }

    public static double shriekPathRadius() { return SHRIEK_PATH_RADIUS.get(); }
    public static double shriekImpactRadius() { return SHRIEK_IMPACT_RADIUS.get(); }
    public static float shriekPathDamage() { return SHRIEK_PATH_DAMAGE.get().floatValue(); }
    public static float shriekImpactDamage() { return SHRIEK_IMPACT_DAMAGE.get().floatValue(); }
    public static double shriekMaxRange() { return SHRIEK_MAX_RANGE.get(); }
    public static double shriekSpeedForTraits() { return SHRIEK_SPEED_FOR_TRAITS.get(); }
    public static int shriekSubsteps() { return SHRIEK_SUBSTEPS.get(); }

    public static float beeHealth() { return BEE_HEALTH.get().floatValue(); }
    public static double beeSpawnRadius() { return BEE_SPAWN_RADIUS.get(); }

    public static int moneyTicks() { return MONEY_TICKS.get(); }
    public static int nurtureTicks() { return NURTURE_TICKS.get(); }
    public static int sealPlayerTicks() { return SEAL_PLAYER_TICKS.get(); }
    public static int sealMobTicks() { return SEAL_MOB_TICKS.get(); }

    public static int spikeCount() { return SPIKE_COUNT.get(); }
    public static double spikeAngleDeg() { return SPIKE_ANGLE_DEG.get(); }
    public static double spikeApex() { return SPIKE_APEX.get(); }

    public static double conductionRadius() { return CONDUCTION_RADIUS.get(); }

    public static double piglinLureRadius() { return PIGLIN_LURE_RADIUS.get(); }
    public static int piglinLureNavInterval() { return PIGLIN_LURE_NAV_INTERVAL.get(); }

    // ---------- mob ----------
    public static float mobCarryChance() { return MOB_CARRY_CHANCE.get().floatValue(); }
    public static double mobPickupRadius() { return MOB_PICKUP_RADIUS.get(); }
    public static float mobPickupChance() { return MOB_PICKUP_CHANCE.get().floatValue(); }
    public static int mobPickupTryInterval() { return MOB_PICKUP_TRY_INTERVAL.get(); }
    public static double mobSeekRadius() { return MOB_SEEK_RADIUS.get(); }
    public static double mobSeekSpeed() { return MOB_SEEK_SPEED.get(); }
    public static int mobSeekScanInterval() { return MOB_SEEK_SCAN_INTERVAL.get(); }
    public static float mobCatchChanceEasy() { return MOB_CATCH_CHANCE_EASY.get().floatValue(); }
    public static float mobCatchChanceNormal() { return MOB_CATCH_CHANCE_NORMAL.get().floatValue(); }
    public static float mobCatchChanceHard() { return MOB_CATCH_CHANCE_HARD.get().floatValue(); }
    public static float mobChargeNoneChance() { return MOB_CHARGE_NONE_CHANCE.get().floatValue(); }
    public static float mobChargeOneChance() { return MOB_CHARGE_ONE_CHANCE.get().floatValue(); }
    public static float mobChargeTwoChance() { return MOB_CHARGE_TWO_CHANCE.get().floatValue(); }
    public static int displaySweepDelayTicks() { return DISPLAY_SWEEP_DELAY_TICKS.get(); }
    public static int displaySweepInterval() { return DISPLAY_SWEEP_INTERVAL.get(); }
    public static float pillagerAmmoChance() { return PILLAGER_AMMO_CHANCE.get().floatValue(); }

    public static float blazeCarryChance() { return BLAZE_CARRY_CHANCE.get().floatValue(); }
    public static int blazeCarryMin() { return BLAZE_CARRY_MIN.get(); }
    public static int blazeCarryMax() { return BLAZE_CARRY_MAX.get(); }
    public static float blazePickupChance() { return BLAZE_PICKUP_CHANCE.get().floatValue(); }
    public static double blazePickupXZ() { return BLAZE_PICKUP_XZ.get(); }
    public static double blazePickupY() { return BLAZE_PICKUP_Y.get(); }
    public static int blazeMaxBalls() { return BLAZE_MAX_BALLS.get(); }
    public static int blazeBurstMin() { return BLAZE_BURST_MIN.get(); }
    public static int blazeChargeTicks() { return BLAZE_CHARGE_TICKS.get(); }
    public static int blazeShotInterval() { return BLAZE_SHOT_INTERVAL.get(); }
    public static int blazeCooldownTicks() { return BLAZE_COOLDOWN_TICKS.get(); }
    public static float blazeRodLength() { return BLAZE_ROD_LENGTH.get().floatValue(); }
    public static float blazeRodBallScale() { return BLAZE_ROD_BALL_SCALE.get().floatValue(); }

    public static double phantomDiveAlign() { return PHANTOM_DIVE_ALIGN.get(); }
    public static double phantomBallSearchRadius() { return PHANTOM_BALL_SEARCH_RADIUS.get(); }
    public static double phantomPickupRangeSqr() { return PHANTOM_PICKUP_RANGE_SQR.get(); }
    public static double phantomBallChaseSpeed() { return PHANTOM_BALL_CHASE_SPEED.get(); }
    public static double phantomClimbSpeed() { return PHANTOM_CLIMB_SPEED.get(); }
    public static double phantomSpeedBonus() { return PHANTOM_SPEED_BONUS.get(); }
    public static double phantomLeadTicks() { return PHANTOM_LEAD_TICKS.get(); }
    public static double phantomClimbHeight() { return PHANTOM_CLIMB_HEIGHT.get(); }
    public static int phantomClimbTicks() { return PHANTOM_CLIMB_TICKS.get(); }
    public static int phantomGlowTicks() { return PHANTOM_GLOW_TICKS.get(); }
    public static int phantomGlowRefresh() { return PHANTOM_GLOW_REFRESH.get(); }
    public static int phantomPickupCooldownTicks() { return PHANTOM_PICKUP_COOLDOWN_TICKS.get(); }
    public static double phantomBombThrowDistance() { return PHANTOM_BOMB_THROW_DISTANCE.get(); }
    public static double phantomBombAccel() { return PHANTOM_BOMB_ACCEL.get(); }
    public static double phantomBombMinSpeed() { return PHANTOM_BOMB_MIN_SPEED.get(); }
    public static double phantomBombMaxSpeed() { return PHANTOM_BOMB_MAX_SPEED.get(); }

    public static double aimDropRatio() { return AIM_DROP_RATIO.get(); }
    public static double aimLiftBase() { return AIM_LIFT_BASE.get(); }
    public static double aimLiftPerBlock() { return AIM_LIFT_PER_BLOCK.get(); }
    public static double aimLiftMax() { return AIM_LIFT_MAX.get(); }

    public static int creeperMaxSwell() { return CREEPER_MAX_SWELL.get(); }
    public static int creeperThrowBeforeTicks() { return CREEPER_THROW_BEFORE_TICKS.get(); }
    public static double creeperThrowForwardOffset() { return CREEPER_THROW_FORWARD_OFFSET.get(); }
    public static double creeperPushHandMultiplier() { return CREEPER_PUSH_HAND_MULTIPLIER.get(); }
    public static float creeperExplosionRadius() { return CREEPER_EXPLOSION_RADIUS.get().floatValue(); }
    public static double creeperHeadIconLift() { return CREEPER_HEAD_ICON_LIFT.get(); }

    public static int creakingChargeTicks() { return CREAKING_CHARGE_TICKS.get(); }
    public static int creakingChargeLevelTimes() { return CREAKING_CHARGE_LEVEL_TIMES.get(); }

    // ---------- dog ----------
    public static double dogScanRadius() { return DOG_SCAN_RADIUS.get(); }
    public static double dogDeliverDistance() { return DOG_DELIVER_DISTANCE.get(); }
    public static double dogInterceptPathRadius() { return DOG_INTERCEPT_PATH_RADIUS.get(); }
    public static double dogInterceptBallDist() { return DOG_INTERCEPT_BALL_DIST.get(); }
    public static double dogInterceptMinSpeed() { return DOG_INTERCEPT_MIN_SPEED.get(); }
    public static int dogCdPickupHigh() { return DOG_CD_PICKUP_HIGH.get(); }
    public static int dogCdPickupMid() { return DOG_CD_PICKUP_MID.get(); }
    public static int dogCdPickupLow() { return DOG_CD_PICKUP_LOW.get(); }
    public static int dogCdIntercept() { return DOG_CD_INTERCEPT.get(); }
    public static int dogInterceptBuffTicks() { return DOG_INTERCEPT_BUFF_TICKS.get(); }
    public static int dogInterceptSpeedAmp() { return DOG_INTERCEPT_SPEED_AMP.get(); }
    public static int dogInterceptJumpAmp() { return DOG_INTERCEPT_JUMP_AMP.get(); }
    public static int dogLowHpSpeedAmp() { return DOG_LOW_HP_SPEED_AMP.get(); }
    public static double dogNavSpeed() { return DOG_NAV_SPEED.get(); }
    public static double dogPickupReach() { return DOG_PICKUP_REACH.get(); }
    public static double dogInterceptChaseSpeed() { return DOG_INTERCEPT_CHASE_SPEED.get(); }
    public static double dogInterceptJumpHoriz() { return DOG_INTERCEPT_JUMP_HORIZ.get(); }
    public static double dogInterceptJumpHeight() { return DOG_INTERCEPT_JUMP_HEIGHT.get(); }
    public static double dogInterceptMaxLeadTicks() { return DOG_INTERCEPT_MAX_LEAD_TICKS.get(); }

    // ---------- flail ----------
    public static double flailMaxLineLength() { return FLAIL_MAX_LINE_LENGTH.get(); }
    public static double flailSpinRadius() { return FLAIL_SPIN_RADIUS.get(); }
    public static double flailSpinHeight() { return FLAIL_SPIN_HEIGHT.get(); }
    public static int flailSpinPeriodTicks() { return FLAIL_SPIN_PERIOD_TICKS.get(); }
    public static double flailRecoverSpeedNumerator() { return FLAIL_RECOVER_SPEED_NUMERATOR.get(); }
    public static double flailMinRecoverWeight() { return FLAIL_MIN_RECOVER_WEIGHT.get(); }
    public static double flailMaxRecoverSpeed() { return FLAIL_MAX_RECOVER_SPEED.get(); }
    public static int flailRecoverToggleCooldownTicks() { return FLAIL_RECOVER_TOGGLE_COOLDOWN_TICKS.get(); }
    public static int flailMaxHeadLife() { return FLAIL_MAX_HEAD_LIFE.get(); }
    public static int flailRecoverLockTicks() { return FLAIL_RECOVER_LOCK_TICKS.get(); }
    public static double flailRopeTension() { return FLAIL_ROPE_TENSION.get(); }

    // ---------- crossbow ----------
    public static float crossbowBaseVelocity() { return CROSSBOW_BASE_VELOCITY.get().floatValue(); }
    public static float ammoDamageMultiplier() { return AMMO_DAMAGE_MULTIPLIER.get().floatValue(); }
    public static float enderPearlAmmoDamage() { return ENDER_PEARL_AMMO_DAMAGE.get().floatValue(); }

    // ---------- heat ----------
    public static float heatScalding() { return HEAT_SCALDING.get().floatValue(); }
    public static float heatBlockMax() { return HEAT_BLOCK_MAX.get().floatValue(); }
    public static float heatLivingMax() { return HEAT_LIVING_MAX.get().floatValue(); }
    public static float heatBreakThreshold() { return HEAT_BREAK_THRESHOLD.get().floatValue(); }
    public static float heatRawBlockMultiplier() { return HEAT_RAW_BLOCK_MULTIPLIER.get().floatValue(); }
    public static float heatDecayPerTick() { return HEAT_DECAY_PER_TICK.get().floatValue(); }
    public static float heatPlayerDecay() { return HEAT_PLAYER_DECAY.get().floatValue(); }
    public static int heatDecayDelayTicks() { return HEAT_DECAY_DELAY_TICKS.get(); }
    public static float heatWaterDecayMultiplier() { return HEAT_WATER_DECAY_MULTIPLIER.get().floatValue(); }
    public static float heatPlayerIgnite() { return HEAT_PLAYER_IGNITE.get().floatValue(); }
    public static int prospectRadius() { return PROSPECT_RADIUS.get(); }
    public static int prospectPullRadius() { return PROSPECT_PULL_RADIUS.get(); }
    public static double prospectMagnetRadius() { return PROSPECT_MAGNET_RADIUS.get(); }
    public static double prospectMagnetSpeedRatio() { return PROSPECT_MAGNET_SPEED_RATIO.get(); }
    public static int prospectBurstNuggets() { return PROSPECT_BURST_NUGGETS.get(); }
    public static int prospectScanInterval() { return PROSPECT_SCAN_INTERVAL.get(); }
    public static float lensFlameHeat() { return LENS_FLAME_HEAT.get().floatValue(); }
    public static float lensIgniteHeat() { return LENS_IGNITE_HEAT.get().floatValue(); }
    public static float lensHeatPerStep() { return LENS_HEAT_PER_STEP.get().floatValue(); }

    // ---------- loot ----------
    public static int lootIronTries() { return LOOT_IRON_TRIES.get(); }
    public static int lootGoldTries() { return LOOT_GOLD_TRIES.get(); }
    public static int lootDiamondTries() { return LOOT_DIAMOND_TRIES.get(); }
    public static int lootEchoTries() { return LOOT_ECHO_TRIES.get(); }
    public static int lootLapisTries() { return LOOT_LAPIS_TRIES.get(); }
    public static int lootAmethystTries() { return LOOT_AMETHYST_TRIES.get(); }
    public static float lootGoldChance() { return LOOT_GOLD_CHANCE.get().floatValue(); }
    public static float lootTidalChance() { return LOOT_TIDAL_CHANCE.get().floatValue(); }
    public static float lootEchoChance() { return LOOT_ECHO_CHANCE.get().floatValue(); }
    public static float lootLapisChance() { return LOOT_LAPIS_CHANCE.get().floatValue(); }
    public static float lootAmethystChance() { return LOOT_AMETHYST_CHANCE.get().floatValue(); }
    public static float lootFollowRatio() { return LOOT_FOLLOW_RATIO.get().floatValue(); }
    public static int lootAmethystMaxY() { return LOOT_AMETHYST_MAX_Y.get(); }

    // ---------- effect ----------
    public static int immortalRewardTicks() { return IMMORTAL_REWARD_TICKS.get(); }
    public static float moneyDropChance() { return MONEY_DROP_CHANCE.get().floatValue(); }
    public static int moneyDropCount() { return MONEY_DROP_COUNT.get(); }
    public static int moltenBurnMaxAmplifier() { return MOLTEN_BURN_MAX_AMPLIFIER.get(); }
    public static float moltenBurnArmorPerLevel() { return MOLTEN_BURN_ARMOR_PER_LEVEL.get().floatValue(); }
    public static int moltenBurnDamageInterval() { return MOLTEN_BURN_DAMAGE_INTERVAL.get(); }
    public static int shockMaxAmplifier() { return SHOCK_MAX_AMPLIFIER.get(); }
    public static int beeLifetimeTicks() { return BEE_LIFETIME_TICKS.get(); }
    public static int spiderEffectTicks() { return SPIDER_EFFECT_TICKS.get(); }
    public static int spiderSlowAmplifier() { return SPIDER_SLOW_AMPLIFIER.get(); }
    public static int caveSpiderPoisonAmplifier() { return CAVE_SPIDER_POISON_AMPLIFIER.get(); }

    // ---------- enchant ----------
    public static float enchRangeBonusPerLevel() { return ENCH_RANGE_BONUS_PER_LEVEL.get().floatValue(); }
    public static int enchRangeMaxLevel() { return ENCH_RANGE_MAX_LEVEL.get(); }
    public static float enchAerodynamicSelfDamage() { return ENCH_AERODYNAMIC_SELF_DAMAGE.get().floatValue(); }
    public static int enchRepeaterMaxLevel() { return ENCH_REPEATER_MAX_LEVEL.get(); }
    public static float enchRepeaterPenaltyPerLevel() { return ENCH_REPEATER_PENALTY_PER_LEVEL.get().floatValue(); }
    public static float enchVanillaChargeSeconds() { return ENCH_VANILLA_CHARGE_SECONDS.get().floatValue(); }
    public static float enchQuickChargePerLevel() { return ENCH_QUICK_CHARGE_PER_LEVEL.get().floatValue(); }
    public static float enchRepeaterChargePerLevel() { return ENCH_REPEATER_CHARGE_PER_LEVEL.get().floatValue(); }
    public static float enchRepeaterDamagePerLevel() { return ENCH_REPEATER_DAMAGE_PER_LEVEL.get().floatValue(); }

    // ---------- misc ----------
    public static int anvilMaxRepairCost() { return ANVIL_MAX_REPAIR_COST.get(); }
    public static float anvilRepairBonusRatio() { return ANVIL_REPAIR_BONUS_RATIO.get().floatValue(); }
    public static int pouchMaxBalls() { return POUCH_MAX_BALLS.get(); }
    public static int pouchCollectIntervalTicks() { return POUCH_COLLECT_INTERVAL_TICKS.get(); }
    public static double pouchCollectRadius() { return POUCH_COLLECT_RADIUS.get(); }
    public static int clusterMaxBalls() { return CLUSTER_MAX_BALLS.get(); }
    public static int clusterDropPickupDelay() { return CLUSTER_DROP_PICKUP_DELAY.get(); }
    public static double clusterScatterRadius() { return CLUSTER_SCATTER_RADIUS.get(); }
    public static int thunderMinBolts() { return THUNDER_MIN_BOLTS.get(); }
    public static int thunderMaxBolts() { return THUNDER_MAX_BOLTS.get(); }
    public static float thunderTotalDamage() { return THUNDER_TOTAL_DAMAGE.get().floatValue(); }
    public static float thunderMinPerBranch() { return THUNDER_MIN_PER_BRANCH.get().floatValue(); }
    public static float thunderMaxPerBranch() { return THUNDER_MAX_PER_BRANCH.get().floatValue(); }
    public static float thunderPlayerDamageFactor() { return THUNDER_PLAYER_DAMAGE_FACTOR.get().floatValue(); }
    public static double thunderRadius() { return THUNDER_RADIUS.get(); }
    public static double pulseRadius() { return PULSE_RADIUS.get(); }
    public static int pulseDurationBase() { return PULSE_DURATION_BASE.get(); }
    public static int pulseDurationStrong() { return PULSE_DURATION_STRONG.get(); }
    public static int pulseArmorToQualify() { return PULSE_ARMOR_TO_QUALIFY.get(); }
    public static int pulseMetalForStrong() { return PULSE_METAL_FOR_STRONG.get(); }
    public static int pulseArmorForStrong() { return PULSE_ARMOR_FOR_STRONG.get(); }
    public static float dripstoneBaseDamage() { return DRIPSTONE_BASE_DAMAGE.get().floatValue(); }
}
