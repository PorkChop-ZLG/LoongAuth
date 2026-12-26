package com.zonlong.loongauth.mixin;

import com.zonlong.loongauth.guard.Guard;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.player.Player;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(Player.class)
abstract class PlayerMixin {
    // touch() also handles arrows and other non-item pickup entities.
    @Inject(method = {"touch", "causeFoodExhaustion"}, at = @At("HEAD"), cancellable = true, require = 2)
    private void loongauth$preventContactAndExhaustion(CallbackInfo ci) {
        if ((Object) this instanceof ServerPlayer player && Guard.blocked(player)) ci.cancel();
    }
}
