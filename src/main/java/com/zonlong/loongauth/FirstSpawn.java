package com.zonlong.loongauth;

import com.google.gson.Gson;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.level.block.Blocks;

record FirstSpawn(String dimension, double x, double y, double z, float yaw, float pitch) {
    static FirstSpawn at(ServerPlayer p) {
        return new FirstSpawn(p.serverLevel().dimension().location().toString(),p.getX(),p.getY(),p.getZ(),p.getYRot(),p.getXRot());
    }

    static FirstSpawn read(Path file) throws IOException {
        if (Files.notExists(file)) return null;
        var spawn = new Gson().fromJson(Files.readString(file),FirstSpawn.class);
        if (spawn == null || spawn.dimension == null || !Double.isFinite(spawn.x + spawn.y + spawn.z)
                || !Float.isFinite(spawn.yaw + spawn.pitch)) throw new IOException("Invalid first spawn");
        return spawn;
    }

    void write(Path file) throws IOException {
        Files.createDirectories(file.getParent());
        Path temp = Files.createTempFile(file.getParent(), "spawn", ".tmp");
        try {
            Files.writeString(temp,new Gson().toJson(this));
            Files.move(temp,file,StandardCopyOption.REPLACE_EXISTING,StandardCopyOption.ATOMIC_MOVE);
        } finally { Files.deleteIfExists(temp); }
    }

    boolean place(ServerPlayer p) {
        var key = ResourceLocation.tryParse(dimension);
        if (key == null) return false;
        var world = p.server.getLevel(ResourceKey.create(Registries.DIMENSION,key));
        var pos = BlockPos.containing(x,y,z);
        if (world == null || !world.isInWorldBounds(pos) || !world.getWorldBorder().isWithinBounds(pos)) return false;
        var box = p.getBoundingBox().move(new Vec3(x,y,z).subtract(p.position()));
        if (!world.noCollision(p,box) || world.containsAnyLiquid(box)
                || world.getBlockState(pos.below()).is(Blocks.MAGMA_BLOCK)
                || !world.getBlockState(pos.below()).isSolidRender(world,pos.below())
                || !world.getBlockState(pos).isAir() || !world.getBlockState(pos.above()).isAir()) return false;
        p.teleportTo(world,x,y,z,yaw,pitch);
        return p.serverLevel() == world && p.distanceToSqr(x,y,z) < 0.01;
    }
}
