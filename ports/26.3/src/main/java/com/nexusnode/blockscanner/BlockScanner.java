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
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.block.Block;
import net.minecraft.server.MinecraftServer;
import net.minecraft.commands.Commands;
import net.minecraftforge.event.level.LevelEvent;
import net.minecraftforge.fml.javafmlmod.FMLJavaModLoadingContext;
import net.minecraftforge.event.RegisterCommandsEvent;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.event.level.ChunkEvent;
import net.minecraftforge.event.server.ServerAboutToStartEvent;
import net.minecraftforge.event.server.ServerStoppedEvent;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.fml.loading.FMLPaths;
import net.minecraftforge.registries.ForgeRegistries;

@Mod("blockscanner")
public final class BlockScanner {
    private final ServerCommands commands = new ServerCommands();
    private MinecraftServer server;

    public BlockScanner(FMLJavaModLoadingContext context) {
        ServerAboutToStartEvent.BUS.addListener(this::start);
        ServerStoppedEvent.BUS.addListener(this::stop);
        RegisterCommandsEvent.BUS.addListener(this::register);
        TickEvent.ServerTickEvent.Post.BUS.addListener(this::tick);
        ChunkEvent.Load.BUS.addListener(this::chunk);
        ChunkEvent.Unload.BUS.addListener(this::chunk);
        LevelEvent.Unload.BUS.addListener(this::unload);
    }

    public void start(ServerAboutToStartEvent event) {
        server = event.getServer();
        ModdedItemScanner registry = new ModdedItemScanner();
        for (Block block : ForgeRegistries.BLOCKS.getValues()) registry.block(block, ForgeRegistries.BLOCKS.getKey(block));
        ForgeRegistries.ITEMS.getKeys().forEach(registry::item);
        commands.start(FMLPaths.CONFIGDIR.get(), registry);
    }

    public void register(RegisterCommandsEvent event) {
        CommandTree.register(event.getDispatcher(), commands, Commands.hasPermission(Commands.LEVEL_GAMEMASTERS),
            s -> origin(s.getLevel(), BlockPos.containing(s.getPosition())),
            (s, m) -> s.sendSuccess(() -> Component.literal(m), false));
    }

    private static WorldAccess.Origin origin(ServerLevel world, BlockPos p) {
        return new WorldAccess.Origin(new MinecraftWorld(world), p.getX(), p.getY(), p.getZ());
    }

    public void tick(TickEvent.ServerTickEvent.Post event) {
        if (server != null) commands.tick(() -> {
            List<WorldAccess.Origin> players = new ArrayList<>();
            for (ServerPlayer player : server.getPlayerList().getPlayers())
                players.add(origin(player.level(), player.blockPosition()));
            return players;
        });
    }

    public void chunk(ChunkEvent event) {
        if (!(event.getLevel() instanceof ServerLevel)) return;
        if (!(event instanceof ChunkEvent.Load || event instanceof ChunkEvent.Unload)) return;
        ChunkPos pos = event.getChunk().getPos();
        commands.chunk(event.getLevel(), pos.x(), pos.z(), event instanceof ChunkEvent.Load);
    }

    public void unload(LevelEvent.Unload event) {
        if (event.getLevel() instanceof ServerLevel) commands.unload(event.getLevel());
    }

    public void stop(ServerStoppedEvent event) {
        commands.stop();
        server = null;
    }
}
