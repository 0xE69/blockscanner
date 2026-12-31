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

import com.mojang.brigadier.CommandDispatcher;
import com.mojang.brigadier.arguments.StringArgumentType;
import com.mojang.brigadier.builder.LiteralArgumentBuilder;
import com.mojang.brigadier.builder.RequiredArgumentBuilder;
import java.util.function.BiConsumer;
import java.util.function.Function;
import java.util.function.Predicate;

final class CommandTree {
    static <S> void register(CommandDispatcher<S> dispatcher, ServerCommands commands, Predicate<S> operator,
                             Function<S, WorldAccess.Origin> origin, BiConsumer<S, String> output) {
        for (String alias : new String[]{"blockscanner", "bscan"}) {
            LiteralArgumentBuilder<S> root = LiteralArgumentBuilder.<S>literal(alias).requires(operator)
                .executes(c -> commands.execute(origin.apply(c.getSource()), m -> output.accept(c.getSource(), m)));
            for (String name : ServerCommands.COMMANDS) {
                // A resource ID includes ':' which Brigadier's unquoted string argument rejects.
                root.then(LiteralArgumentBuilder.<S>literal(name)
                    .executes(c -> commands.execute(origin.apply(c.getSource()), m -> output.accept(c.getSource(), m), name))
                    .then(RequiredArgumentBuilder.<S, String>argument("arguments", StringArgumentType.greedyString())
                        .executes(c -> commands.execute(origin.apply(c.getSource()), m -> output.accept(c.getSource(), m),
                            (name + " " + StringArgumentType.getString(c, "arguments")).trim().split("\\s+")))));
            }
            dispatcher.register(root);
        }
    }
}
