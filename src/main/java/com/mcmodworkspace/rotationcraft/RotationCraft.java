package com.mcmodworkspace.rotationcraft;

import com.mcmodworkspace.shared.core.ModLog;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.fml.ModContainer;
import net.neoforged.fml.common.Mod;
import net.neoforged.fml.event.lifecycle.FMLCommonSetupEvent;
import net.neoforged.fml.event.lifecycle.FMLLoadCompleteEvent;
import net.neoforged.neoforge.common.NeoForge;
import org.slf4j.Logger;

/**
 * [旋转工艺] Rotation_Craft —— 入口类（NeoForge 26.2 版本线）。
 *
 * <p>本文件位于各版本线的 {@code src/} 中，属于「版本特有」代码，不参与跨版本同步。</p>
 */
@Mod(RotationCraft.MOD_ID)
public class RotationCraft {

    public static final String MOD_ID = "rotation_craft";
    public static final Logger LOGGER = ModLog.of(MOD_ID);

    public RotationCraft(IEventBus modEventBus, ModContainer modContainer) {
        ModItems.register(modEventBus);
        ModRecipes.register(modEventBus);
        ModComponents.register(modEventBus);
        ModAttachments.register(modEventBus);
        ModEntities.ENTITIES.register(modEventBus);
        ModCreativeTabs.TABS.register(modEventBus);
        ModMenus.register(modEventBus);
        ModEffects.register(modEventBus);

        // ===== 配置（作者 2026-12-04 指定）=====
        //
        // 挂在 COMMON：两端加载同一份文件，代码里读 Config.xxx() 永远不会撞上
        // 「配置尚未加载」。这里暴露的都是玩法数值（球上限、手感、词条参数、怪物 AI、
        // 流星锤、弩、热量、战利品、效果、附魔）。位掩码 / UI 布局 / 渲染几何 / 缓存容量
        // 一律不进 —— 那些改了只会崩，不会好玩。
        //
        // ⚠️ 默认值与原先硬编码的常量**完全一致**：不填任何东西时手感一点不变。
        modContainer.registerConfig(net.neoforged.fml.config.ModConfig.Type.COMMON, Config.SPEC);

        // 右键投掷 + 蓄力链路（全部走官方事件，无 Mixin）
        // 战利品箱里生成球（作者 2026-10-18）—— LootTableLoadEvent 属于 GAME 总线，
        // 而且 26.2 的 @EventBusSubscriber 没能把它挂上（实测一条规则都没生效），
        // 所以这里显式挂到 NeoForge.EVENT_BUS 上，双保险。
        NeoForge.EVENT_BUS.addListener(BallLootTables::onLootTableLoad);

        NeoForge.EVENT_BUS.addListener(BallThrowHandler::onRightClickItem);
        NeoForge.EVENT_BUS.addListener(BallThrowHandler::onStartUsing);
        NeoForge.EVENT_BUS.addListener(BallThrowHandler::onStopUsing);

        // 属性表里要引用本模组的物品，必须等注册完成才能取到实例，
        // 所以 BallBehavior.init() 放到 common setup 阶段执行。
        modEventBus.addListener((FMLCommonSetupEvent event) -> BallBehavior.init());

        // 「新球适配自检」不挂在这个阶段 —— 物品标签要等世界数据包加载完才可用。
        // 实测：挂在 FMLLoadCompleteEvent 上时标签仍是空的，自检会误报「球不在标签里」。
        // 所以挪到 BallIntegrationCheck 自己的服务端启动钩子里（见那个类）。

        // ===== 组合球的 special 渲染器 + 资源包重载缓存 =====
        //
        // ⚠️⚠️ 这两件事**不在这里注册** —— 它们在客户端专属的
        //     `client/RotationCraftClientModBus`（标注 `value = Dist.CLIENT` + `bus = Bus.MOD`）。
        //
        //     原来这里是 `modEventBus.addListener(RotationCraftClient::registerSpecialModelRenderers)`，
        //     注释还断言「方法引用是延迟解析的，专用服务器永远不会加载到 RotationCraftClient」——
        //     **那句话是错的**：方法引用会触发目标类的解析与校验，而 RotationCraftClient 的
        //     成员签名里带着 LocalPlayer / GuiGraphicsExtractor / Font 等客户端专属类型
        //     ⇒ **专用服务端启动时直接**
        //
        //         java.lang.NoClassDefFoundError: net/minecraft/client/player/LocalPlayer
        //         Caused by: Attempted to load class … which is not present on the dedicated server
        //
        //     **这一线在专用服务端上根本起不来**（作者 2026-10-15，runServer 实测 FAILED）。
        //     修法见 `RotationCraftClientModBus` 的类注释。
        //
        //     顺带：那两条注册必须挂在 **mod 总线**上 —— 它们的事件都声明了
        //     `implements IModBusEvent`，挂错总线的症状极其隐蔽（模型静默变空白、日志无报错）。

        LOGGER.info("[{}] 初始化完成：分类「球」、标签 #{}:balls、右键投掷（含蓄力）、弩弹药",
                MOD_ID, MOD_ID);
    }
}
