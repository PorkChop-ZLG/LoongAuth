package com.zonlong.loongauth.mixin;

import com.zonlong.loongauth.LoongAuth;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.network.ServerCommonPacketListenerImpl;
import net.minecraft.server.network.ServerGamePacketListenerImpl;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(ServerCommonPacketListenerImpl.class)
abstract class ServerCommonPacketListenerMixin {
    @Shadow @Final protected MinecraftServer server;

    // NeoForge handles channel negotiation before this call. Only gate mod dispatch in PLAY;
    // configuration listeners and vanilla payloads must retain their normal behavior.
    @Inject(method = "handleCustomPayload", at = @At(value = "INVOKE", remap = false,
            target = "Lnet/neoforged/neoforge/network/registration/NetworkRegistry;handleModdedPayload("
                    + "Lnet/minecraft/network/protocol/common/ServerCommonPacketListener;"
                    + "Lnet/minecraft/network/protocol/common/ServerboundCustomPayloadPacket;)V"), cancellable = true)
    private void loongauth$rejectUnauthenticatedPayload(CallbackInfo ci) {
        if ((Object) this instanceof ServerGamePacketListenerImpl listener
                && LoongAuth.blockModdedPayload(server, listener)) ci.cancel();
    }
}
