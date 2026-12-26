package com.zonlong.loongauth.hooks;

import com.zonlong.loongauth.LoongAuth;
import net.minecraft.network.DisconnectionDetails;
import net.minecraft.server.network.ServerCommonPacketListenerImpl;
import net.minecraft.server.network.ServerGamePacketListenerImpl;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(ServerCommonPacketListenerImpl.class)
abstract class DisconnectMixin {
    @Inject(method="disconnect(Lnet/minecraft/network/DisconnectionDetails;)V", at=@At("HEAD"))
    private void loongauth$onServerDisconnect(CallbackInfo ci) {
        if ((Object)this instanceof ServerGamePacketListenerImpl listener) LoongAuth.kicked(listener.player);
    }
}
