package com.mcmodworkspace.rotationcraft;

import net.minecraft.core.particles.DustParticleOptions;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.TamableAnimal;
import net.minecraft.world.entity.animal.golem.CopperGolem;
import net.minecraft.world.entity.animal.golem.SnowGolem;
import net.minecraft.world.entity.monster.Enemy;
import net.minecraft.world.entity.npc.villager.AbstractVillager;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;

import java.util.List;

/**
 * 【照明】—— 雪球-红石的专属词条（作者 2026-10-10 指定的规格）。
 *
 * <h2>判定区：倒扣的正四棱锥 + 地面以下的正四棱柱</h2>
 * <p>上半段以<b>球心为顶点</b>，向下张开四条棱、一直到地面，再把底面四个顶点连起来 ——
 * 这就是正四棱锥。作者给的夹角是「斜边与邻边成 60°」，换成计算式就是：
 * 底面半对角线 = 高度 × tan(30°)。</p>
 *
 * <p>下半段是作者 2026-10-13 追加的：把锥底那个正方形<b>竖直向下平推
 * {@link #PRISM_DEPTH} 格</b>，中间这一段是正四棱柱，横截面与锥底完全相同。</p>
 *
 * <pre>
 *         ●  ← 球心（顶点）
 *        /|\
 *       / | \
 *      /  |  \
 *     ▙▄▄▄▄▄▟ ← 地面（锥的底面，也是棱柱的顶面）
 *     |  |  |
 *     |  |  |   ← 正四棱柱，高 60 格
 *     ▙▄▄▄▄▄▟ ← 棱柱底面
 * </pre>
 *
 * <h2>效果：区域内的生物被染色发光</h2>
 * <ul>
 *   <li>每在区内待 <b>1 tick</b>，就叠 <b>2 秒</b>的发光（持续待在区内＝一直亮着）</li>
 *   <li>颜色按阵营区分：<b>友好 → 蓝</b>、<b>中立 → 黄</b>、<b>敌对 / 有仇恨 → 红</b></li>
 *   <li><b>对隐身与穿墙的目标同样有效</b> —— 全程不做视线检测，
 *       只按坐标判是否在锥内，所以躲墙后面、喝了隐身药水都照得出来</li>
 * </ul>
 *
 * <h2>关于「颜色」是怎么实现的</h2>
 * <p>原版的 {@code GLOWING} 效果本身<b>只有一种描边颜色</b>：由实体所属的
 * <b>计分板队伍颜色</b>决定，没队伍就是白色。要让同一片区域里的生物显示三种颜色，
 * 得给每个生物临时塞进一个染色队伍 —— 那会改动玩家的计分板数据，属于侵入式做法。</p>
 *
 * <p>所以这里用两条腿走路：</p>
 * <ul>
 *   <li><b>发光效果</b>：保证「看得见」，也让隐蔽目标现形</li>
 *   <li><b>彩色粒子</b>：按阵营在生物身上裹一层对应颜色的点，把「蓝 / 黄 / 红」这个区分度补上</li>
 * </ul>
 * <p>观感上就是「被照到的东西全身发光，还罩着一层对应颜色的光点」。</p>
 */
public final class BallIlluminate {

    private BallIlluminate() {
    }

    /** 锥底张角的换算系数：底面半对角线 = 高度 × tan(30°) */
    private static final double SPREAD = Math.tan(Math.toRadians(30.0D));

    /** 高度太小时不点火（球几乎贴着地面） */
    private static final double MIN_HEIGHT = 0.75D;

    /** 向下找地面的最大距离 */
    private static final double MAX_GROUND_SEARCH = 48.0D;

    /**
     * 地面以下额外延伸的正四棱柱高度（作者 2026-10-13 指定：60 格）。
     *
     * <p>棱柱横截面就是棱锥的底面那个正方形，所以总判定区 =
     * <b>棱锥（球心 → 地面）+ 棱柱（地面往下 60 格）</b>。</p>
     */
    private static final double PRISM_DEPTH = 60.0D;

    /** 每次叠多少刻的发光（作者 2026-10-13 指定翻倍：2 秒） */
    private static final int GLOW_TICKS = 40;

    /** 友好阵营的颜色（蓝） */
    private static final int COLOR_FRIENDLY = 0x4A90FF;

    /** 中立阵营的颜色（黄） */
    private static final int COLOR_NEUTRAL = 0xFFD93B;

    /** 敌对 / 有仇恨阵营的颜色（红） */
    private static final int COLOR_HOSTILE = 0xFF3B3B;

    /** 每只生物每 tick 撒多少颗染色粒子 */
    private static final int PARTICLES_PER_ENTITY = 2;

    /**
     * 球的每刻照明逻辑 —— 由 {@code BallProjectile} 在实体状态时调用。
     *
     * @param level   服务端世界
     * @param ballPos 球心（棱锥的顶点）
     */
    public static void tick(ServerLevel level, Vec3 ballPos) {
        double groundY = findGroundY(level, ballPos);
        if (Double.isNaN(groundY)) {
            return;   // 下面没有可站的地面（悬空在虚空上）
        }
        double height = ballPos.y - groundY;
        if (height < MIN_HEIGHT) {
            return;   // 球几乎贴地了，锥体退化成一条线，没意义
        }
        double halfDiagonal = height * SPREAD;

        // 用锥体外接立方体粗筛，再做精确的锥内判定
        double reach = Math.max(halfDiagonal, 1.0D);
        AABB box = new AABB(
                ballPos.x - reach, groundY - PRISM_DEPTH - 1.0D, ballPos.z - reach,
                ballPos.x + reach, ballPos.y + 1.0D, ballPos.z + reach);

        List<LivingEntity> nearby = level.getEntitiesOfClass(LivingEntity.class, box);
        for (LivingEntity target : nearby) {
            if (!target.isAlive()) {
                continue;
            }
            if (!insideRegion(ballPos, groundY, halfDiagonal, target)) {
                continue;
            }

            // 【照明】触发概率（当前 100% 必触发；以后调这个常量即可）
            // 叠 2 秒发光（作者 2026-10-13 指定翻倍）。每 tick 都会走到：
            // 等价于「只要还在区内就一直亮着，离开后 2 秒熄灭」。
            target.addEffect(new MobEffectInstance(
                    MobEffects.GLOWING, GLOW_TICKS, 0, false, false, false));

            emitFactionParticles(level, target);
        }
    }


    /**
     * 判断目标是否落在棱锥内。
     *
     * <p>做法：先按高度求出这一层的「允许半对角线」，再看目标的水平偏移是否在正方形截面内。
     * 正方形用 {@code max(|dx|, |dz|) <= 半边长} 判，其中半边长 = 半对角线 / √2。</p>
     *
     * <p><b>取样高度取的是目标碰撞箱顶面</b>（{@code maxY} 再向下让开一点点浮点误差），
     * 并且夹在顶点高度以内。锥体自顶点向下是**越走越宽**的，所以顶面这一层是
     * 目标所占据的整段高度里**锥体最窄的一层**，容许的半边长最小；
     * 拿它去比目标**中心**的水平偏移，等于把容差压到最小 —— 这是**最严**的一种取法。</p>
     *
     * <p>也就是说这个判据是<b>偏保守</b>的：它宁可漏判、也不放进误判。
     * 代价落在<b>锥体边缘</b>上 —— 又高又宽的实体（碰撞箱顶面高、中心又偏）
     * 会被判成「不在区内」，哪怕它的下半身确实在锥内的；判定返回 {@code false}
     * 只说明目标中心超出了这一层的容许范围，<b>不能反推目标一定站在锥外</b>。
     * （若改成取碰撞箱中心高度，那一层更宽、判得宽松得多。）
     * epsilon 只用来避免「恰好贴边」被浮点误差判出去。</p>
     */
    private static boolean insideRegion(Vec3 apex, double groundY, double halfDiagonal, LivingEntity target) {
        AABB targetBox = target.getBoundingBox();
        double halfSideGround = halfDiagonal / Math.sqrt(2.0D);
        double dx = targetBox.getCenter().x - apex.x;
        double dz = targetBox.getCenter().z - apex.z;
        // 先过最宽那一层（地面那个正方形）：过不了就哪个段都进不去
        if (Math.max(Math.abs(dx), Math.abs(dz)) > halfSideGround) {
            return false;
        }

        double sampleY = Math.min(targetBox.maxY - 1.0E-3D, apex.y);

        // ① 地面以下 —— 棱柱段，截面恒等于地面正方形
        if (sampleY < groundY) {
            return sampleY >= groundY - PRISM_DEPTH;
        }

        // ② 地面以上 —— 棱锥段，越往上越窄
        double height = apex.y - groundY;
        if (height <= 0.0D) {
            return false;
        }
        double t = (apex.y - sampleY) / height;
        t = Math.max(0.0D, Math.min(1.0D, t));
        return Math.max(Math.abs(dx), Math.abs(dz)) <= halfDiagonal * t / Math.sqrt(2.0D);
    }

    /** 按阵营给生物裹一层对应颜色的粒子 */
    private static void emitFactionParticles(ServerLevel level, LivingEntity target) {
        int color = factionColor(target);
        AABB box = target.getBoundingBox();
        var random = target.getRandom();
        for (int i = 0; i < PARTICLES_PER_ENTITY; i++) {
            double x = box.minX + random.nextDouble() * (box.maxX - box.minX);
            double y = box.minY + random.nextDouble() * (box.maxY - box.minY);
            double z = box.minZ + random.nextDouble() * (box.maxZ - box.minZ);
            level.sendParticles(new DustParticleOptions(color, 1.0F), x, y, z, 1, 0.0D, 0.0D, 0.0D, 0.0D);
        }
    }

    /**
     * 阵营 → 颜色。
     *
     * <p>判据（作者指定三类，这里给出具体怎么归）：</p>
     * <ul>
     *   <li><b>红</b>：实现了 {@link Enemy} 的敌对生物，或任何<b>当前有攻击目标</b>的生物
     *       （后者就是「有仇恨的中立生物」，比如被打过的猪）</li>
     *   <li><b>蓝</b>：村民及其变体、铜傀儡、雪傀儡、已驯服的宠物、玩家</li>
     *   <li><b>黄</b>：其余（猪、牛、羊、流浪商人、无仇恨铁傀儡这类中立）</li>
     * </ul>
     */
    public static int factionColor(LivingEntity entity) {
        if (entity instanceof Enemy) {
            return COLOR_HOSTILE;
        }
        if (entity instanceof Mob mob && mob.getTarget() != null && mob.getTarget().isAlive()) {
            return COLOR_HOSTILE;
        }
        if (isFriendly(entity)) {
            return COLOR_FRIENDLY;
        }
        return COLOR_NEUTRAL;
    }

    /** 友好生物 —— 原版没有统一接口，按「会不会主动帮玩家 / 是不是自己人」列出来（铜傀儡归为友好，铁傀儡归为中立） */
    public static boolean isFriendly(LivingEntity entity) {
        if (entity instanceof AbstractVillager || entity instanceof CopperGolem || entity instanceof SnowGolem) {
            return true;
        }
        if (entity instanceof TamableAnimal tamable && tamable.isTame()) {
            return true;
        }
        return entity instanceof Player;
    }

    /**
     * 从球的位置向下找出「地面」的高度。
     *
     * <p>用原版的射线检测（{@link ClipContext}），命中方块就取命中点的 y。
     * 没命中（悬空在虚空上）返回 {@code NaN}，调用方据此跳过。</p>
     */
    private static double findGroundY(ServerLevel level, Vec3 from) {
        Vec3 to = from.add(0.0D, -MAX_GROUND_SEARCH, 0.0D);
        // ⚠️ 最后一个参数是 **CollisionContext**，不是 Entity。
        //    那个收 Entity 的重载内部会走 `CollisionContext.of(entity)`，
        //    传 null 就是 Objects.requireNonNull 直接 NPE（作者 2026-10-10 实测崩服）。
        //    「只想知道地面高度」用空上下文即可。
        BlockHitResult hit = level.clip(new ClipContext(
                from, to, ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, CollisionContext.empty()));
        if (hit.getType() == HitResult.Type.MISS) {
            return Double.NaN;
        }
        return hit.getLocation().y;
    }
}
