package com.zonlong.loongauth.mixin;

import com.zonlong.loongauth.guard.Guard;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.food.FoodData;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(FoodData.class)
abstract class FoodDataMixin {
    @Inject(method = "tick", at = @At("HEAD"), cancellable = true)
    private void loongauth$pauseHunger(Player owner, CallbackInfo ci) {
        if (owner instanceof ServerPlayer player && Guard.blocked(player)) ci.cancel();
    }
}
