package com.mcmodworkspace.rotationcraft.mixin;

import com.mcmodworkspace.rotationcraft.ShockEffect;
import net.minecraft.world.entity.Mob;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * 在 {@link Mob#serverAiStep()} 结束后、{@code travel()} 迈步之前接入【震荡】效果，
 * 使生物保留索敌与移动意图的同时，其朝向与前进方向真正受震荡锁死或转向阻尼约束。
 */
@Mixin(Mob.class)
public abstract class MobMixin {

    @Inject(method = "serverAiStep()V", at = @At("TAIL"))
    private void rotationcraft$applyShockAfterAi(CallbackInfo ci) {
        ShockEffect.onMobAiStepTail((Mob) (Object) this);
    }
}
