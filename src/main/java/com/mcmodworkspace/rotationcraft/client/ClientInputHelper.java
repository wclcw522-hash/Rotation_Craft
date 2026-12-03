package com.mcmodworkspace.rotationcraft.client;

import com.mojang.blaze3d.platform.InputConstants;
import com.mojang.blaze3d.platform.Window;
import net.minecraft.client.Minecraft;
import org.lwjgl.glfw.GLFW;

/**
 * 客户端按键与玩家状态读取助手。
 *
 * <p>把 {@link Minecraft}、{@link Window}、{@link GLFW} 等客户端专属类集中到这里，
 * 供公共物品类（{@code BallItem} / {@code BallClusterItem}）在确认处于客户端后安全调用，
 * 避免在专用服务器上触发类解析异常。</p>
 */
public final class ClientInputHelper {

    private ClientInputHelper() {
    }

    public static boolean isClientCreative() {
        Minecraft minecraft = Minecraft.getInstance();
        return minecraft != null && minecraft.player != null && minecraft.player.isCreative();
    }

    public static boolean isShiftDown() {
        Minecraft minecraft = Minecraft.getInstance();
        return minecraft != null && minecraft.hasShiftDown();
    }

    public static boolean isAltDown() {
        Minecraft minecraft = Minecraft.getInstance();
        if (minecraft == null) {
            return false;
        }
        Window window = minecraft.getWindow();
        if (window == null) {
            return false;
        }
        return InputConstants.isKeyDown(window, GLFW.GLFW_KEY_LEFT_ALT)
                || InputConstants.isKeyDown(window, GLFW.GLFW_KEY_RIGHT_ALT);
    }
}
