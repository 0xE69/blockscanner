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

import java.util.ArrayList;
import java.util.List;
import net.minecraft.block.Block;
import net.minecraft.entity.player.ServerPlayerEntity;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.ChunkPos;
import net.minecraft.util.text.StringTextComponent;
import net.minecraft.world.server.ServerWorld;
import net.minecraft.server.MinecraftServer;
import net.minecraftforge.common.MinecraftForge;
import net.minecraftforge.event.world.WorldEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.event.RegisterCommandsEvent;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.event.world.ChunkEvent;
import net.minecraftforge.fml.event.server.FMLServerAboutToStartEvent;
import net.minecraftforge.fml.event.server.FMLServerStoppedEvent;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.fml.loading.FMLPaths;
import net.minecraftforge.registries.ForgeRegistries;

@Mod("blockscanner")
public final class BlockScanner {
    private final ServerCommands commands = new ServerCommands();
    private MinecraftServer server;

    public BlockScanner() {
        MinecraftForge.EVENT_BUS.register(this);
    }

    @SubscribeEvent
    public void start(FMLServerAboutToStartEvent event) {
        server = event.getServer();
        ModdedItemScanner registry = new ModdedItemScanner();
        for (Block block : ForgeRegistries.BLOCKS.getValues()) registry.block(block, ForgeRegistries.BLOCKS.getKey(block));
        ForgeRegistries.ITEMS.getKeys().forEach(registry::item);
        commands.start(FMLPaths.CONFIGDIR.get(), registry);
    }

    @SubscribeEvent
    public void register(RegisterCommandsEvent event) {
        CommandTree.register(event.getDispatcher(), commands, s -> s.hasPermission(2),
            s -> origin(s.getLevel(), new BlockPos(s.getPosition())),
            (s, m) -> s.sendSuccess(new StringTextComponent(m), false));
    }

    private static WorldAccess.Origin origin(ServerWorld world, BlockPos p) {
        return new WorldAccess.Origin(new MinecraftWorld(world), p.getX(), p.getY(), p.getZ());
    }

    @SubscribeEvent
    public void tick(TickEvent.ServerTickEvent event) {
        if (event.phase == TickEvent.Phase.END && server != null) commands.tick(() -> {
            List<WorldAccess.Origin> players = new ArrayList<>();
            for (ServerPlayerEntity player : server.getPlayerList().getPlayers())
                players.add(origin(player.getLevel(), player.blockPosition()));
            return players;
        });
    }

    @SubscribeEvent
    public void chunk(ChunkEvent event) {
        if (!(event.getWorld() instanceof ServerWorld)) return;
        if (!(event instanceof ChunkEvent.Load || event instanceof ChunkEvent.Unload)) return;
        ChunkPos pos = event.getChunk().getPos();
        commands.chunk(event.getWorld(), pos.x, pos.z, event instanceof ChunkEvent.Load);
    }

    @SubscribeEvent
    public void unload(WorldEvent.Unload event) {
        if (event.getWorld() instanceof ServerWorld) commands.unload(event.getWorld());
    }

    @SubscribeEvent
    public void stop(FMLServerStoppedEvent event) {
        commands.stop();
        server = null;
    }
}
