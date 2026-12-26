package com.zonlong.loongauth.guard;

import java.util.Map;
import java.util.function.Predicate;

import com.google.common.collect.MapMaker;
import net.minecraft.core.BlockPos;
import net.minecraft.network.protocol.game.ClientboundBlockUpdatePacket;
import net.minecraft.network.protocol.game.ClientboundSetCarriedItemPacket;
import net.minecraft.network.protocol.game.ServerboundMovePlayerPacket;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.bus.api.ICancellableEvent;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.common.util.TriState;
import net.neoforged.neoforge.event.entity.EntityMountEvent;
import net.neoforged.neoforge.event.entity.living.LivingChangeTargetEvent;
import net.neoforged.neoforge.event.entity.living.LivingIncomingDamageEvent;
import net.neoforged.neoforge.event.entity.player.AttackEntityEvent;
import net.neoforged.neoforge.event.entity.player.ItemEntityPickupEvent;
import net.neoforged.neoforge.event.entity.player.PlayerInteractEvent;
import net.neoforged.neoforge.event.entity.player.PlayerXpEvent;
import net.neoforged.neoforge.event.level.BlockEvent;

/** Server-thread protection for a particular player entity, never for a name or a saved player NBT. */
public final class Guard {
    private static Predicate<ServerPlayer> pending = player -> false;
    // Weak identity keys distinguish a new player entity after respawn from its predecessor,
    // even though vanilla gives both the same numeric entity id and Entity.equals returns true.
    private static final Map<ServerPlayer, Anchor> anchors = new MapMaker().weakKeys().makeMap();

    private Guard() {}

    public static void install(Predicate<ServerPlayer> predicate) {
        pending = predicate;
        var bus = NeoForge.EVENT_BUS;
        bus.addListener(EventPriority.HIGHEST, (LivingIncomingDamageEvent e) -> {
            if (e.getEntity() instanceof ServerPlayer player && blocked(player)) e.setCanceled(true);
        });
        bus.addListener(EventPriority.HIGHEST, (LivingChangeTargetEvent e) -> {
            if (e.getNewAboutToBeSetTarget() instanceof ServerPlayer player && blocked(player)) {
                e.setCanceled(true);
            }
        });
        bus.addListener(EventPriority.HIGHEST, (AttackEntityEvent e) -> {
            if (e.getEntity() instanceof ServerPlayer player && blocked(player)) e.setCanceled(true);
        });
        bus.addListener(EventPriority.HIGHEST, PlayerInteractEvent.LeftClickBlock.class, Guard::onInteraction);
        bus.addListener(EventPriority.HIGHEST, PlayerInteractEvent.RightClickBlock.class, Guard::onInteraction);
        bus.addListener(EventPriority.HIGHEST, PlayerInteractEvent.RightClickItem.class, Guard::onInteraction);
        bus.addListener(EventPriority.HIGHEST, PlayerInteractEvent.EntityInteract.class, Guard::onInteraction);
        bus.addListener(EventPriority.HIGHEST, PlayerInteractEvent.EntityInteractSpecific.class, Guard::onInteraction);
        bus.addListener(EventPriority.HIGHEST, (BlockEvent.BreakEvent e) -> {
            if (e.getPlayer() instanceof ServerPlayer player && blocked(player)) e.setCanceled(true);
        });
        bus.addListener(EventPriority.HIGHEST, (EntityMountEvent e) -> {
            // Vanilla must finish restoring RootVehicle before we dismount at login.
            if (e.isMounting() && e.getEntityMounting() instanceof ServerPlayer player
                    && blocked(player) && anchors.containsKey(player)) e.setCanceled(true);
        });
        bus.addListener(EventPriority.HIGHEST, (PlayerXpEvent.PickupXp e) -> {
            if (e.getEntity() instanceof ServerPlayer player && blocked(player)) e.setCanceled(true);
        });
        bus.addListener(EventPriority.LOWEST, (ItemEntityPickupEvent.Pre e) -> {
            if (e.getPlayer() instanceof ServerPlayer player && blocked(player)) e.setCanPickup(TriState.FALSE);
        });
    }

    private static <T extends PlayerInteractEvent & ICancellableEvent> void onInteraction(T event) {
        if (event.getEntity() instanceof ServerPlayer player && blocked(player)) event.setCanceled(true);
    }

    public static boolean blocked(ServerPlayer player) {
        // Vanilla re-dispatches packet handlers from Netty onto the server thread.
        return player != null && player.server.isSameThread() && pending.test(player);
    }

    public static void freeze(ServerPlayer player) {
        if (player.getCamera() != player) player.setCamera(player);
        if (player.isPassenger()) player.stopRiding();
        if (player.isUsingItem()) player.stopUsingItem();
        player.setSprinting(false);
        player.setShiftKeyDown(false);
        player.setDeltaMovement(Vec3.ZERO);
        // Let vanilla settle the carried stack and crafting slots exactly once, including /logout.
        if (player.containerMenu != player.inventoryMenu || !player.containerMenu.getCarried().isEmpty()
                || !player.inventoryMenu.getCraftSlots().isEmpty()) {
            player.closeContainer();
        }
        anchors.put(player, new Anchor(player));
        player.inventoryMenu.sendAllDataToRemote();
    }

    public static void tick(ServerPlayer player) {
        Anchor anchor = anchors.get(player);
        if (anchor == null || !anchor.dimension.equals(player.level().dimension())) {
            freeze(player);
            return;
        }
        if (player.containerMenu != player.inventoryMenu) player.closeContainer();
        if (player.isPassenger()) player.stopRiding();
        if (player.isUsingItem()) player.stopUsingItem();
        player.setDeltaMovement(Vec3.ZERO);
        if (player.position().distanceToSqr(anchor.pos) > 1.0E-10) anchor.correct(player);
        if (anchor.resync) {
            anchor.resync = false;
            syncState(player);
        }
    }

    public static void release(ServerPlayer player) {
        Anchor old = anchors.remove(player);
        if (old != null && old.resync && !player.hasDisconnected()) syncState(player);
    }

    private static void syncState(ServerPlayer player) {
        player.inventoryMenu.sendAllDataToRemote();
        player.connection.send(new ClientboundSetCarriedItemPacket(player.getInventory().selected));
        player.onUpdateAbilities();
    }

    /** Coalesce client-predicted inventory changes to one full update per player tick. */
    public static void resync(ServerPlayer player) {
        Anchor anchor = anchors.get(player);
        if (anchor != null) anchor.resync = true;
    }

    public static void rejectBlock(ServerPlayer player, BlockPos pos) {
        if (player.canInteractWithBlock(pos, 1.0)
                && player.serverLevel().getChunkSource().hasChunk(pos.getX() >> 4, pos.getZ() >> 4)) {
            player.connection.send(new ClientboundBlockUpdatePacket(player.level(), pos));
        }
    }

    /** Vanilla has validated position/rotation and handled any outstanding teleport before this call. */
    public static void acceptLook(ServerPlayer player, ServerboundMovePlayerPacket packet) {
        if (packet.hasRotation()) {
            player.absRotateTo(packet.getYRot(player.getYRot()), packet.getXRot(player.getXRot()));
            player.setYHeadRot(player.getYRot());
        }
        Anchor anchor = anchors.get(player);
        if (anchor != null && anchor.dimension.equals(player.level().dimension()) && packet.hasPosition()
                && anchor.pos.distanceToSqr(packet.getX(0), packet.getY(0), packet.getZ(0)) > 1.0E-10) {
            anchor.correct(player);
        }
    }

    private static final class Anchor {
        private final ResourceKey<Level> dimension;
        private final Vec3 pos;
        private boolean resync;

        private Anchor(ServerPlayer player) {
            dimension = player.level().dimension();
            pos = player.position();
        }

        private void correct(ServerPlayer player) {
            player.connection.teleport(pos.x, pos.y, pos.z, player.getYRot(), player.getXRot());
        }
    }
}
