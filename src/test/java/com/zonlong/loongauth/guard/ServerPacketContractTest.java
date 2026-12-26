package com.zonlong.loongauth.guard;

import java.io.IOException;
import java.util.ArrayList;
import java.util.List;

import org.junit.jupiter.api.Test;
import org.objectweb.asm.ClassReader;
import org.objectweb.asm.tree.ClassNode;
import org.objectweb.asm.tree.MethodInsnNode;
import org.objectweb.asm.tree.MethodNode;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** Verify the vanilla threading and acknowledgement assumptions of the packet hooks without a live world. */
class ServerPacketContractTest {
    private static final String LISTENER = "/net/minecraft/server/network/ServerGamePacketListenerImpl.class";

    private static ClassNode read(String name) throws IOException {
        try (var stream = ServerPacketContractTest.class.getResourceAsStream(name)) {
            assertNotNull(stream, name);
            ClassNode node = new ClassNode();
            new ClassReader(stream).accept(node, ClassReader.SKIP_DEBUG | ClassReader.SKIP_FRAMES);
            return node;
        }
    }

    private static List<String> calls(MethodNode method) {
        List<String> names = new ArrayList<>();
        for (var instruction : method.instructions) {
            if (instruction instanceof MethodInsnNode call) names.add(call.owner + "." + call.name);
        }
        return names;
    }

    @Test
    void movementHookRunsAfterValidationAndPendingTeleportHandling() throws IOException {
        var move = read(LISTENER).methods.stream().filter(m -> m.name.equals("handleMovePlayer")).findFirst().orElseThrow();
        var sequence = calls(move).stream()
                .filter(s -> s.endsWith("ServerboundMovePlayerPacket.getX") || s.endsWith(".containsInvalidValues")
                        || s.endsWith(".updateAwaitingTeleport"))
                .map(s -> s.substring(s.lastIndexOf('.') + 1)).toList();
        assertEquals(List.of("getX", "containsInvalidValues", "updateAwaitingTeleport", "getX"), sequence);
    }

    @Test
    void guardedPacketHandlersRedispatchToTheServerThread() throws IOException {
        var targets = read(LISTENER).methods;
        var mixin = read("/com/zonlong/loongauth/mixin/ServerGamePacketListenerMixin.class");
        int checked = 0;
        for (var handler : mixin.methods) {
            if (handler.visibleAnnotations == null) continue;
            for (var annotation : handler.visibleAnnotations) {
                if (!annotation.desc.equals("Lorg/spongepowered/asm/mixin/injection/Inject;")) continue;
                var selectors = (List<?>) annotation.values.get(annotation.values.indexOf("method") + 1);
                for (var selector : selectors) {
                    String name = selector.toString();
                    // Book/sign filtering commits via a server executor callback, not the Netty handler.
                    if (!name.startsWith("handle")) continue;
                    var method = targets.stream().filter(m -> m.name.equals(name)).findFirst().orElseThrow();
                    assertTrue(calls(method).stream().anyMatch(s -> s.endsWith("PacketUtils.ensureRunningOnSameThread")), name);
                    checked++;
                }
            }
        }
        assertTrue(checked > 0, "No packet mixin selectors checked");
    }
}
