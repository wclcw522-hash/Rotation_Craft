package com.mcmodworkspace.rotationcraft;

import com.mcmodworkspace.rotationcraft.entity.BallProjectile;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.Display;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityTypes;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.phys.Vec3;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.entity.EntityJoinLevelEvent;
import net.neoforged.neoforge.event.tick.ServerTickEvent;
import org.joml.Quaternionf;
import org.joml.Vector3f;
import com.mojang.math.Transformation;

import java.util.ArrayList;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

/**
 * <b>【滚雪球 N】的子球控制器</b>（作者 2026-11-27 指定）。
 *
 * <h2>子球是什么</h2>
 * <p>用 {@code Display.ItemDisplay} 画 —— 和 {@code MobBallDisplay.ensureMulti} 同一套模式
 * （那边是「烈焰人八根棒子绕着转」，这边是「N 颗小球绕着母球转」）。</p>
 *
 * <p><b>为什么不用真正的球实体：</b>作者明确要求子球「无碰撞体积、无伤害」，
 * 本质是<b>视觉 + 词条载体</b>。真球实体会走整套物理与词条逻辑（掉耐久、进球数上限统计、
 * 互相碰撞反弹），反而要一路加例外去关掉它们。{@code ItemDisplay} 天生
 * {@code noPhysics}、不参与碰撞、不参与任何游戏逻辑。</p>
 *
 * <h2>运动</h2>
 * <p>主球速度垂直的平面上、半径 1 格、角速度 π 弧度/秒、逆时针匀速转。
 * 多个子球按圆周均分角度。</p>
 *
 * <p>平面由速度方向确定：取速度为单位法线 {@code n}，再取两个与它垂直的正交向量
 * {@code u}/{@code v}，子球位置 = 母球位置 + {@code (u·cosθ + v·sinθ) × 半径}。</p>
 *
 * <h2>生命周期</h2>
 * <p>母球静止（settled）、被移除、或不再携带该词条 → 全部子球一起 {@code discard()}。
 * 子球自身不存任何状态，全部记在 {@link #IDS} 里（母球 UUID → 展示实体 id 列表）。</p>
 */
@EventBusSubscriber(modid = RotationCraft.MOD_ID)
public final class BallSnowballRoller {

    private BallSnowballRoller() {
    }

    /** 子球绕母球的轨道半径（格） */
    private static final double ORBIT_RADIUS = 0.5D;

    /** 角速度：π 弧度/秒 ⇒ π/20 弧度/刻（作者指定「角速度 π」） */
    private static final double ANGULAR_SPEED_PER_TICK = Math.PI / 20.0D;

    /** 子球相对主球的尺寸（作者指定「变为原来的四分之一」） */
    private static final float ORBITER_SCALE = 0.25F;

    /** 母球移动太慢时用它当法线（避免 normalize 出 NaN） */
    private static final double MIN_SPEED_FOR_NORMAL = 0.01D;

    /** 打在所有子球展示实体上的标签，便于清理与调试 */
    public static final String TAG = "rotation_craft:snowball_orbiter";

    /** 子球绑定所属母球 UUID 的标签前缀 */
    public static final String OWNER_PREFIX = "rotation_craft:snowball_owner:";

    /** 「雪球类球」候选池缓存 */
    private static volatile List<Item> POOL = null;

    /** 等待在 ServerTickEvent.Post 销毁的孤儿/淘汰子球展示实体 UUID */
    private static final Set<UUID> PENDING_DISCARD = ConcurrentHashMap.newKeySet();

    /** 母球 UUID → 子球展示实体 UUID（LRU，避免无限增长；被淘汰时自动把旧子球排入销毁队列） */
    private static final Map<UUID, List<UUID>> IDS =
            Collections.synchronizedMap(new LinkedHashMap<>(32, 0.75F, true) {
                @Override
                protected boolean removeEldestEntry(Map.Entry<UUID, List<UUID>> eldest) {
                    if (size() > 256) {
                        List<UUID> evicted = eldest.getValue();
                        if (evicted != null) {
                            PENDING_DISCARD.addAll(evicted);
                        }
                        return true;
                    }
                    return false;
                }
            });

    /** 构造指定母球对应的宿主标签 */
    public static String ownerTag(UUID ballUuid) {
        return OWNER_PREFIX + ballUuid;
    }

    /** 判断某个展示实体 UUID 是否仍在对应母球的当前跟踪列表中 */
    public static boolean isTrackedOrbiter(UUID ballUuid, UUID iconUuid) {
        if (ballUuid == null || iconUuid == null) {
            return false;
        }
        synchronized (IDS) {
            List<UUID> tracked = IDS.get(ballUuid);
            return tracked != null && tracked.contains(iconUuid);
        }
    }

    /**
     * 每刻维护一次子球。
     *
     * <p>由 {@code BallPhysicsCore} 的 tick 调用；只在服务端跑（Display 的增删是服务端权威）。</p>
     */
    public static void tick(BallProjectile ball) {
        if (!(ball.level() instanceof ServerLevel level)) {
            return;
        }
        int rolls = ball.snowballRolls();

        // ===== 该不该有子球 =====
        // 停止条件（作者指定）：母球静止 或 已移除 或 没有词条
        boolean wanted = rolls > 0 && ball.isAlive() && !ball.isRemoved() && !ball.isSettled();
        if (!wanted) {
            clear(ball);
            return;
        }

        List<UUID> ids = IDS.get(ball.getUUID());
        if (ids == null || ids.size() != rolls) {
            clear(ball);
            List<UUID> fresh = new ArrayList<>(rolls);
            Transformation orbiterTransform = new Transformation(
                    null, new Quaternionf(), new Vector3f(Config.snowballOrbiterScale(), Config.snowballOrbiterScale(), Config.snowballOrbiterScale()), new Quaternionf());
            String ownerTag = ownerTag(ball.getUUID());
            for (int i = 0; i < rolls; i++) {
                Display.ItemDisplay icon = new Display.ItemDisplay(EntityTypes.ITEM_DISPLAY, level);
                icon.addTag(TAG);
                icon.addTag(ownerTag);
                ItemStack shown = ball.snowballOrbiterStack(i);
                if (!shown.isEmpty()) {
                    var slot = icon.getSlot(0);
                    if (slot != null) {
                        slot.set(shown);
                    }
                }
                icon.setTransformation(orbiterTransform);
                icon.setBillboardConstraints(Display.BillboardConstraints.CENTER);
                fresh.add(icon.getUUID());
                level.addFreshEntity(icon);
            }
            ids = fresh;
            IDS.put(ball.getUUID(), ids);
        }

        // ===== 轨道平面：以速度为单位法线，构造两个正交基 =====
        Vec3 motion = ball.getDeltaMovement();
        Vec3 normal = motion.length() > MIN_SPEED_FOR_NORMAL
                ? motion.normalize()
                : new Vec3(0.0D, 1.0D, 0.0D);   // 慢到没方向时就当沿 Y 轴（水平面）
        // 选一个与法线不平行的参考向量，避免叉乘退化为零
        Vec3 reference = Math.abs(normal.y) > 0.9D ? new Vec3(1.0D, 0.0D, 0.0D) : new Vec3(0.0D, 1.0D, 0.0D);
        Vec3 axisU = normal.cross(reference).normalize();
        Vec3 axisV = normal.cross(axisU).normalize();

        Vec3 center = ball.position();
        // ⚠️ 不要对 gameTime 取模：40 刻正好是 2π 的一个周期，取模在边界上会让角度瞬间归零，
        //    视觉上就是"转一圈突然顿一下"。直接乘，double 精度足够。
        double baseAngle = (double) ball.level().getGameTime() * Config.snowballOrbitAngularSpeedPerTick();

        for (int i = 0; i < ids.size(); i++) {
            if (!(level.getEntity(ids.get(i)) instanceof Display.ItemDisplay icon)) {
                continue;
            }
            // 均分角度 + 逆时针（θ 递增即逆时针，绕 normal 正向）
            double theta = baseAngle + (2.0D * Math.PI * i / ids.size());
            Vec3 offset = axisU.scale(Math.cos(theta)).add(axisV.scale(Math.sin(theta))).scale(Config.snowballOrbitRadius());
            Vec3 pos = center.add(offset);
            icon.setPos(pos.x, pos.y, pos.z);

            // ===== 飞行路径上的雪花 + 蓝白粒子（作者 2026-11-27）=====
            //
            // 作者要求「在飞行路径上留下持续 1 秒后淡出的雪花与蓝白粒子特效」。
            // 用的都是原版粒子，生命周期本身就是约 1 秒后消失 —— 不需要自己维护淡出。
            // 每 2 刻撒一次：每刻都撒在子球原地会堆成一团。
            if (level.getGameTime() % 2L == 0L) {
                // 雪花（白）
                level.sendParticles(net.minecraft.core.particles.ParticleTypes.SNOWFLAKE,
                        pos.x, pos.y, pos.z, 1, 0.06D, 0.06D, 0.06D, 0.0D);
                // 雪球碎屑（蓝白）—— 每隔一个粒子周期补一颗，密度不至于糊成一团
                if (level.getGameTime() % 4L == 0L) {
                    level.sendParticles(net.minecraft.core.particles.ParticleTypes.ITEM_SNOWBALL,
                            pos.x, pos.y, pos.z, 1, 0.05D, 0.05D, 0.05D, 0.0D);
                }
            }
        }
    }

    /**
     * 「雪球类球」的候选池 —— 子球从这里随机取。
     *
     * <p>判据：物品在 {@code #rotation_craft:balls} 总标签里，且<b>名字里带 snowball</b>
     * 或者就是原版雪球。这样既覆盖本模组那 5 颗雪球变体 + 红石雪球，
     * 也覆盖原版 {@code minecraft:snowball}，而且以后再加雪球变体<b>不用改这里</b>。</p>
     *
     * <p>只算一次并缓存 —— 注册表在游戏生命周期内不变。</p>
     */
    @SuppressWarnings("deprecation")
    public static List<Item> snowballBallPool() {
        if (POOL != null) {
            return POOL;
        }
        List<Item> found = new ArrayList<>();
        for (Item item : BuiltInRegistries.ITEM) {
            if (!item.builtInRegistryHolder().is(ModTags.Items.BALLS)) {
                continue;
            }
            String path = BuiltInRegistries.ITEM.getKey(item).getPath();
            if (path.contains("snowball")) {
                found.add(item);
            }
        }
        POOL = List.copyOf(found);
        return POOL;
    }

    public static void clearRuntimeCaches() {
        IDS.clear();
        PENDING_DISCARD.clear();
        POOL = null;
    }

    /** 在实体移除/区块卸载回调中调用：不能当场 discard 别的实体，先把关联子球排入服务端 tick 末尾队列 */
    public static void scheduleClear(BallProjectile ball) {
        if (ball == null) {
            return;
        }
        List<UUID> ids = IDS.remove(ball.getUUID());
        if (ids != null && !ids.isEmpty()) {
            PENDING_DISCARD.addAll(ids);
        }
    }

    /** 收掉这颗球的全部子球（母球静止 / 破碎 / 换状态时调） */
    public static void clear(BallProjectile ball) {
        if (ball == null) {
            return;
        }
        List<UUID> ids = IDS.remove(ball.getUUID());
        if (ids == null || !(ball.level() instanceof ServerLevel level)) {
            return;
        }
        for (UUID id : ids) {
            if (level.getEntity(id) instanceof Display.ItemDisplay icon) {
                icon.discard();
            }
        }
    }

    /** 从磁盘恢复任何带雪球子球标签的展示实体时一律安排销毁，不留孤儿，也避免与新生成的子球重叠 */
    @SubscribeEvent
    public static void onEntityJoin(EntityJoinLevelEvent event) {
        if (!event.loadedFromDisk() || event.getLevel().isClientSide()) {
            return;
        }
        Entity entity = event.getEntity();
        if (entity instanceof Display.ItemDisplay && entity.entityTags().contains(TAG)) {
            PENDING_DISCARD.add(entity.getUUID());
        }
    }

    /** 在服务端 tick 末尾集中销毁排队的子球展示实体 */
    @SubscribeEvent
    public static void onServerTickPost(ServerTickEvent.Post event) {
        if (PENDING_DISCARD.isEmpty()) {
            return;
        }
        List<UUID> batch = new ArrayList<>();
        var it = PENDING_DISCARD.iterator();
        while (it.hasNext()) {
            batch.add(it.next());
            it.remove();
        }
        if (batch.isEmpty()) {
            return;
        }
        for (ServerLevel level : event.getServer().getAllLevels()) {
            for (UUID uuid : batch) {
                if (level.getEntity(uuid) instanceof Display.ItemDisplay icon && !icon.isRemoved()) {
                    icon.discard();
                }
            }
        }
    }
}
