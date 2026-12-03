package com.mcmodworkspace.rotationcraft.client;

import com.mcmodworkspace.rotationcraft.entity.FlailHeadEntity;

import com.mojang.blaze3d.vertex.PoseStack;

import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.block.dispatch.BlockStateModelPart;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.entity.ThrownItemRenderer;
import net.minecraft.client.renderer.entity.state.EntityRenderState;
import net.minecraft.client.renderer.entity.state.ThrownItemRenderState;
import net.minecraft.client.renderer.state.level.CameraRenderState;
import net.minecraft.core.BlockPos;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.level.LightLayer;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

/**
 * <b>流星锤锤头的渲染器</b> —— 锤头本体 + 那根连向掷出者的线（作者 2026-10-19 规格）。
 *
 * <h2>为什么锤头本体一行代码都不用写</h2>
 * <p>父类 {@link ThrownItemRenderer} 会按实体携带的物品栈渲染，而锤头携带的就是
 * 「那把流星锤」—— 流星锤的物品模型会按内嵌球选图标，所以世界里看起来
 * 就是「那颗球 + 绳子」。这里只在它上面**多画一根线**。</p>
 *
 * <h2>线的画法（26.2 的渲染管线）</h2>
 * <p>26.2 换成了「状态抽取 → 提交」三分段，老的 {@code VertexConsumer} 直连没了。画自定义几何要用</p>
 * <pre>
 * collector.submitLeash(poseStack, leashState);   // 走原版拴绳，不再手画直线
 * </pre>
 * <p>这是原版 {@code GuardianRenderer}（守卫者光束）的写法，不是我自己拼的。</p>
 *
 * <p>⚠️ 线的两个端点都在 {@link #extractRenderState} 里**预先算成「相对锤头」的坐标**，
 * 因为 {@code submit} 阶段拿不到实体（只有状态对象）。</p>
 */
public class FlailHeadRenderer extends ThrownItemRenderer<FlailHeadEntity> {

    /** 光照兜底：`state.lightCoords` 为 0 时用全亮，避免整颗锤头全黑 */
    private static final int LIGHT_FULL = 0x00F000F0;

    /** 【潮涌】的环绕模型 —— 和球共用同一个（作者 2026-11-01：「潮汐流星锤水下特效丢失」） */
    private TidalSurgeModel surgeModel;

    private TidalSurgeModel surgeModel() {
        if (this.surgeModel == null) {
            this.surgeModel = new TidalSurgeModel(
                    net.minecraft.client.Minecraft.getInstance().getEntityModels()
                            .bakeLayer(net.minecraft.client.model.geom.ModelLayers.PLAYER_SPIN_ATTACK));
        }
        return this.surgeModel;
    }

    public FlailHeadRenderer(EntityRendererProvider.Context context) {
        // 缩放参数用 1.0：锤头的「球」大小由物品图标本身决定，
        // 与球的实体缩放（金球那套 entityScale）无关。
        super(context, 1.0F, true);
    }

    @Override
    public ThrownItemRenderState createRenderState() {
        return new FlailHeadRenderState();
    }

    @Override
    protected AABB getBoundingBoxForCulling(FlailHeadEntity entity) {
        AABB box = super.getBoundingBoxForCulling(entity);
        Entity owner = entity.getOwner();
        if (owner != null && owner.level() == entity.level()) {
            box = box.minmax(owner.getBoundingBox());
        }
        return box.inflate(1.0D);
    }

    /**
     * 抽取状态：把插值后的锤头端与掷出者手部端连成拴绳状态，并补充两端光照采样。
     */
    @Override
    public void extractRenderState(FlailHeadEntity entity, ThrownItemRenderState state, float partialTick) {
        super.extractRenderState(entity, state, partialTick);
        if (!(state instanceof FlailHeadRenderState flailState)) {
            return;
        }

        // 锤头的外观 = 内嵌那颗球的 3D 模型（2026-10-29）。
        flailState.ball3dKey = Ball3DModels.keyOf(entity.getItem());

        // 【潮涌】：锤头在水里时也要画那圈激流水纹（作者 2026-11-01）
        flailState.tidalSurge = entity.isTidalSurge();
        Vec3 surgeVelocity = entity.getDeltaMovement();
        if (surgeVelocity.lengthSqr() <= 1.0E-6D) {
            surgeVelocity = entity.position().subtract(entity.xo, entity.yo, entity.zo);
        }
        if (surgeVelocity.lengthSqr() > 1.0E-6D) {
            flailState.surgeYaw = (float) (net.minecraft.util.Mth.atan2(surgeVelocity.x, surgeVelocity.z)
                    * 180.0D / Math.PI);
            flailState.surgePitch = (float) (net.minecraft.util.Mth.atan2(surgeVelocity.y,
                    Math.sqrt(surgeVelocity.x * surgeVelocity.x + surgeVelocity.z * surgeVelocity.z))
                    * 180.0D / Math.PI);
        }

        Entity owner = entity.getOwner();
        if (owner == null || owner.level() != entity.level()) {
            flailState.flailLeash = null;
            return;
        }

        Vec3 headPos = entity.getPosition(partialTick);
        Vec3 handPos = owner.getRopeHoldPosition(partialTick);
        double dx = handPos.x - headPos.x;
        double dz = handPos.z - headPos.z;
        if (dx * dx + dz * dz < 1.0E-5D) {
            handPos = handPos.add(0.005D, 0.0D, 0.0D);
        }

        BlockPos headBlock = BlockPos.containing(entity.getEyePosition(partialTick));
        BlockPos ownerBlock = BlockPos.containing(owner.getEyePosition(partialTick));

        var leash = new EntityRenderState.LeashState();
        leash.offset = Vec3.ZERO;
        leash.start = headPos;
        leash.end = handPos;
        leash.startBlockLight = this.getBlockLightLevel(entity, headBlock);
        leash.endBlockLight = entity.level().getBrightness(LightLayer.BLOCK, ownerBlock);
        leash.startSkyLight = this.getSkyLightLevel(entity, headBlock);
        leash.endSkyLight = entity.level().getBrightness(LightLayer.SKY, ownerBlock);
        leash.slack = !entity.isRopeTaut();
        flailState.flailLeash = leash;
    }

    /**
     * 提交：先让父类画锤头本体，再叠一根白色的线。
     */
    @Override
    public void submit(ThrownItemRenderState state, PoseStack poseStack, SubmitNodeCollector collector,
                       CameraRenderState cameraState) {
        // ⚠️ 不要在这里加 poseStack.scale（作者 2026-10-23 报「锤头跟金球一样大」）。
        //
        //    我上一版为了让 0.2 的碰撞箱看起来正常，在这里乘了 2.5 倍 ——
        //    而球自己的碰撞箱是 0.25，锤头 0.2×2.5 = 0.5，**比球整整大一倍**。
        //    `ThrownItemRenderer` 本来就是按实体尺寸画物品模型的，
        //    保持 1:1 就对了：锤头 0.2 比球 0.25 略小一点，观感正好。
        // ===== 锤头也用 3D 模型（作者 2026-10-29：「锤头又又又变成旧版了」）=====
        //
        // 之前退回 2D 是因为「回收后锤头消失」怀疑是 3D 分支引入的 —— 但逻辑侧
        // （FlailCastHandler / shatter / finishReturn / returnFlailToOwner / isCasting）
        // 逐条查过都没问题，且 2D 版同样报这个现象，所以不是 3D 的锅。
        //
        // 这里做成「3D 优先、失败退回 2D」：
        //   · part != null → 画 3D（和球实体同一个模型，贴图一致）
        //   · part == null（模型没烘焙好 / 找不到 key）→ 走 super.submit 的 2D 图标，
        //     绝不整帧不画 —— 那才会真的"消失"
        String key = (state instanceof FlailHeadRenderState flailState) ? flailState.ball3dKey : null;
        BlockStateModelPart part = (key == null) ? null : Ball3DModels.part(key);

        if (part != null) {
            poseStack.pushPose();
            // 球模型 0.5 格，锤头碰撞箱**已经改成 0.5**（作者 2026-10-30：「碰撞箱变了但是模型没变」）
            // ⇒ 不再缩放，1:1 画出来
            final float shrink = 1.0F;
            poseStack.scale(shrink, shrink, shrink);
            int light = state.lightCoords == 0 ? LIGHT_FULL : state.lightCoords;
            collector.submitBlockModel(
                    poseStack,
                    Ball3DModels.renderType(key),
                    java.util.List.of(part),
                    new int[] { -1 },
                    light,
                    net.minecraft.client.renderer.texture.OverlayTexture.NO_OVERLAY,
                    0);
            poseStack.popPose();
        } else {
            super.submit(state, poseStack, collector, cameraState);
        }

        // 【潮涌】环绕水纹（与球同一套模型/纹理，朝向对齐速度方向）
        if (state instanceof FlailHeadRenderState flailSurge && flailSurge.tidalSurge) {
            TidalSurgeModel model = this.surgeModel();
            model.setupAnim(state);
            int surgeLight = state.lightCoords == 0 ? LIGHT_FULL : state.lightCoords;
            poseStack.pushPose();
            poseStack.mulPose(com.mojang.math.Axis.YP.rotationDegrees(flailSurge.surgeYaw));
            poseStack.mulPose(com.mojang.math.Axis.XP.rotationDegrees(90.0F - flailSurge.surgePitch));
            collector.submitModel(model, state, poseStack, TidalSurgeModel.TEXTURE,
                    surgeLight, net.minecraft.client.renderer.texture.OverlayTexture.NO_OVERLAY, 0, null);
            poseStack.popPose();
        }

        if (!(state instanceof FlailHeadRenderState flailState) || flailState.flailLeash == null) {
            return;
        }

        // ⚠️ 物品栈空了就别画绳（作者 2026-10-19 报「锤头消失只剩绳」）：
        //    回收完成那一瞬 `discard()` 已下发，但客户端这一帧还可能留着实体壳，
        //    此时 getItem() 为空 ⇒ 锤头本体不渲染、绳却照画。加这一道闸。
        if (flailState.item.isEmpty()) {   // ItemStackRenderState.isEmpty()
            return;
        }

        collector.submitLeash(poseStack, flailState.flailLeash);
    }


}
