/*
 * Crafting Dead
 * Copyright (C) 2022  NexusNode LTD
 *
 * This Non-Commercial Software License Agreement (the "Agreement") is made between
 * you (the "Licensee") and NEXUSNODE (BRAD HUNTER). (the "Licensor").
 * By installing or otherwise using Crafting Dead (the "Software"), you agree to be
 * bound by the terms and conditions of this Agreement as may be revised from time
 * to time at Licensor's sole discretion.
 *
 * If you do not agree to the terms and conditions of this Agreement do not download,
 * copy, reproduce or otherwise use any of the source code available online at any time.
 *
 * https://github.com/nexusnode/crafting-dead/blob/1.18.x/LICENSE.txt
 *
 * https://craftingdead.net/terms.php
 */
package com.nexusnode.blockscanner;

import java.util.Optional;
import net.minecraft.block.Block;
import net.minecraft.block.BlockState;
import net.minecraft.nbt.CompoundNBT;
import net.minecraft.state.Property;
import net.minecraft.tileentity.TileEntity;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.server.ServerWorld;
import net.minecraft.world.chunk.Chunk;

final class MinecraftWorld implements WorldAccess {
    private final ServerWorld level;
    private Chunk chunk;
    private final BlockPos.Mutable cursor = new BlockPos.Mutable();

    MinecraftWorld(ServerWorld level) { this.level = level; }

    public Object dimension() { return level; }
    public int minY() { return 0; }
    public int maxY() { return 256; }

    public boolean openChunk(int x, int z, boolean load) {
        chunk = load ? level.getChunk(x, z) : level.getChunkSource().getChunkNow(x, z);
        return chunk != null;
    }

    public Object block(int x, int y, int z) {
        return chunk.getBlockState(cursor.set(x, y, z)).getBlock();
    }

    private static <T extends Comparable<T>> String value(BlockState state, Property<T> property) {
        return property.getName(state.getValue(property));
    }

    private static <T extends Comparable<T>> BlockState copy(BlockState state, Property<T> property, String value) {
        Optional<T> parsed = property.getValue(value);
        return parsed.isPresent() ? state.setValue(property, parsed.get()) : state;
    }

    public boolean replace(int x, int y, int z, Object target) {
        BlockPos pos = new BlockPos(x, y, z);
        BlockState before = chunk.getBlockState(pos);
        BlockState after = ((Block) target).defaultBlockState();
        for (Property<?> src : before.getProperties()) {
            for (Property<?> dest : after.getProperties()) {
                if (src.getName().equals(dest.getName())) after = copy(after, dest, value(before, src));
            }
        }
        TileEntity original = level.getBlockEntity(pos);
        if (original == null) return level.setBlock(pos, after, 3);

        // Validate and deserialize a compatible copy before touching the original inventory.
        if (!original.getType().isValid(after.getBlock())) return false;
        CompoundNBT data = original.save(new CompoundNBT());
        TileEntity copy = TileEntity.loadStatic(after, data);
        if (copy == null || copy.getType() != original.getType()) return false;
        // Detach before running the old block's removal hook so it cannot spill a second inventory.
        level.removeBlockEntity(pos);
        boolean placed = false;
        try {
            placed = level.setBlock(pos, after, 3);
            return placed;
        } finally {
            TileEntity entity = placed ? copy : original;
            if (!placed) original.clearRemoved();
            level.setBlockEntity(pos, entity);
            entity.setChanged();
        }
    }
}
