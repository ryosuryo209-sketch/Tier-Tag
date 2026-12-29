package com.tiertag.mixin;

import com.tiertag.TierTag;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.player.Player;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(Player.class)
public abstract class PlayerMixin {

    @Inject(method = "getDisplayName", at = @At("RETURN"), cancellable = true)
    private void tiertag$addTier(CallbackInfoReturnable<Component> cir) {
        Player self = (Player) (Object) this;
        if (self.level().isClientSide()) {
            cir.setReturnValue(TierTag.decorate(self.getScoreboardName(), cir.getReturnValue()));
        }
    }
}
