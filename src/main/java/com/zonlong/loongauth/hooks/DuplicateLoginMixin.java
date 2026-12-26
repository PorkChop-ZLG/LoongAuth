package com.zonlong.loongauth.hooks;

import com.mojang.authlib.GameProfile;
import com.zonlong.loongauth.LoongAuth;
import java.net.SocketAddress;
import net.minecraft.network.chat.Component;
import net.minecraft.server.players.PlayerList;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(PlayerList.class)
abstract class DuplicateLoginMixin {
    @Inject(method="canPlayerLogin", at=@At("HEAD"), cancellable=true)
    private void loongauth$protectExistingConnection(SocketAddress address, GameProfile profile,
                                                      CallbackInfoReturnable<Component> cir) {
        if (LoongAuth.rejectDuplicate(((PlayerList)(Object)this).getServer(),profile.getId(),profile.getName()))
            cir.setReturnValue(Component.translatable("multiplayer.disconnect.duplicate_login"));
    }
}
