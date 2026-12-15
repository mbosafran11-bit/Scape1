package com.scape.mixin;

import com.scape.cape.CapeManager;
import net.minecraft.client.player.AbstractClientPlayer;
import net.minecraft.world.entity.player.PlayerSkin;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(AbstractClientPlayer.class)
public abstract class AbstractClientPlayerMixin {

    @Inject(method = "getSkin", at = @At("RETURN"), cancellable = true)
    private void scape$applyCape(CallbackInfoReturnable<PlayerSkin> cir) {
        if (!CapeManager.hasAnyCapes()) {
            return;
        }
        PlayerSkin original = cir.getReturnValue();
        PlayerSkin modified = CapeManager.getModifiedSkin(((AbstractClientPlayer) (Object) this).getUUID(), original);
        if (modified != original) {
            cir.setReturnValue(modified);
        }
    }
}
