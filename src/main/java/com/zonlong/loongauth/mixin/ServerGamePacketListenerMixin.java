package com.zonlong.loongauth.mixin;

import com.zonlong.loongauth.guard.Guard;
import net.minecraft.network.protocol.game.ServerboundMovePlayerPacket;
import net.minecraft.network.protocol.game.ServerboundPlayerActionPacket;
import net.minecraft.network.protocol.game.ServerboundUseItemOnPacket;
import net.minecraft.network.protocol.game.ServerboundUseItemPacket;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.network.ServerGamePacketListenerImpl;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(ServerGamePacketListenerImpl.class)
abstract class ServerGamePacketListenerMixin {
    @Shadow public ServerPlayer player;
    @Shadow private boolean clientIsFloating;
    @Shadow private boolean clientVehicleIsFloating;

    @Inject(method = "tick", at = @At("HEAD"))
    private void loongauth$clearFloatingChecks(CallbackInfo ci) {
        if (Guard.blocked(player)) {
            clientIsFloating = false;
            clientVehicleIsFloating = false;
        }
    }

    // The second getX follows vanilla validation and updateAwaitingTeleport(). This keeps
    // position acknowledgements/retries alive and doesn't create a new teleport on every look.
    @Inject(method = "handleMovePlayer", at = @At(value = "INVOKE",
            target = "Lnet/minecraft/network/protocol/game/ServerboundMovePlayerPacket;getX(D)D",
            ordinal = 1), cancellable = true)
    private void loongauth$acceptLookOnly(ServerboundMovePlayerPacket packet, CallbackInfo ci) {
        if (Guard.blocked(player)) {
            Guard.acceptLook(player, packet);
            ci.cancel();
        }
    }

    @Inject(method = "handlePlayerAction", at = @At("HEAD"), cancellable = true)
    private void loongauth$rejectAction(ServerboundPlayerActionPacket packet, CallbackInfo ci) {
        if (!Guard.blocked(player)) return;
        switch (packet.getAction()) {
            case START_DESTROY_BLOCK, ABORT_DESTROY_BLOCK, STOP_DESTROY_BLOCK -> {
                Guard.rejectBlock(player, packet.getPos());
                player.connection.ackBlockChangesUpTo(packet.getSequence());
            }
            default -> Guard.resync(player);
        }
        ci.cancel();
    }

    @Inject(method = "handleUseItemOn", at = @At("HEAD"), cancellable = true)
    private void loongauth$rejectPlacement(ServerboundUseItemOnPacket packet, CallbackInfo ci) {
        if (!Guard.blocked(player)) return;
        var hit = packet.getHitResult();
        Guard.rejectBlock(player, hit.getBlockPos());
        Guard.rejectBlock(player, hit.getBlockPos().relative(hit.getDirection()));
        player.connection.ackBlockChangesUpTo(packet.getSequence());
        Guard.resync(player);
        ci.cancel();
    }

    @Inject(method = "handleUseItem", at = @At("HEAD"), cancellable = true)
    private void loongauth$rejectUse(ServerboundUseItemPacket packet, CallbackInfo ci) {
        if (Guard.blocked(player)) {
            player.connection.ackBlockChangesUpTo(packet.getSequence());
            Guard.resync(player);
            ci.cancel();
        }
    }

    @Inject(method = {
            "handleContainerClick", "handleContainerButtonClick", "handleContainerSlotStateChanged",
            "handlePickItem", "handleSetCarriedItem", "handleSetCreativeModeSlot",
            "handlePlayerAbilities", "handlePlaceRecipe", "handleSelectTrade",
            "handleRenameItem", "handleSetBeaconPacket", "handleInteract",
            "updateBookContents", "signBook"
    }, at = @At("HEAD"), cancellable = true, require = 14)
    private void loongauth$rejectInventoryChange(CallbackInfo ci) {
        if (Guard.blocked(player)) {
            Guard.resync(player);
            ci.cancel();
        }
    }

    @Inject(method = {
            "handlePlayerInput", "handlePlayerCommand", "handlePaddleBoat", "handleMoveVehicle",
            "handleTeleportToEntityPacket", "handleAnimate", "handleSetCommandBlock",
            "handleSetCommandMinecart", "handleSetStructureBlock", "handleSetJigsawBlock",
            "handleJigsawGenerate", "updateSignText", "handleChangeDifficulty", "handleLockDifficulty",
            "handleEntityTagQuery", "handleBlockEntityTagQuery"
    }, at = @At("HEAD"), cancellable = true, require = 16)
    private void loongauth$rejectWorldChange(CallbackInfo ci) {
        if (Guard.blocked(player)) ci.cancel();
    }
}
