package com.zonlong.loongauth.mixin;

import com.zonlong.loongauth.guard.Guard;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(Entity.class)
abstract class EntityMixin {
    // Block vanilla portals without cancelling server-directed spawn or dimension changes.
    @Inject(method = "canUsePortal", at = @At("HEAD"), cancellable = true)
    private void loongauth$pausePortals(boolean allowPassengers, CallbackInfoReturnable<Boolean> cir) {
        if ((Object) this instanceof ServerPlayer player && Guard.blocked(player)) cir.setReturnValue(false);
    }
}
