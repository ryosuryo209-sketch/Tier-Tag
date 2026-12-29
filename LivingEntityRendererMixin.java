package com.tiertag.mixin;

import com.tiertag.TierTag;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.entity.LivingEntityRenderer;
import net.minecraft.world.entity.LivingEntity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** Tampilkan nama sendiri di F5 kalau kamu punya tier. */
@Mixin(LivingEntityRenderer.class)
public abstract class LivingEntityRendererMixin {

    @Inject(method = "shouldShowName(Lnet/minecraft/world/entity/LivingEntity;D)Z", at = @At("HEAD"), cancellable = true)
    private void tiertag$showOwnName(LivingEntity entity, double distance, CallbackInfoReturnable<Boolean> cir) {
        Minecraft client = Minecraft.getInstance();
        if (client.player != null && entity == client.player && !client.options.hideGui
                && !client.options.getCameraType().isFirstPerson() && !entity.isInvisible()
                && TierTag.has(client.player.getScoreboardName())) {
            cir.setReturnValue(true);
        }
    }
}
