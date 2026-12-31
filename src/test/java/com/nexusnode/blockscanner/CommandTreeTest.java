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

import static org.junit.Assert.*;
import com.mojang.brigadier.CommandDispatcher;
import org.junit.Test;

public class CommandTreeTest extends ScannerFixture {
    @Test public void bothAliasesRequirePermissionAndParseResourceIds() throws Exception {
        CommandDispatcher<Boolean> dispatcher = new CommandDispatcher<>();
        CommandTree.register(dispatcher, commands, op -> op, op -> origin, (op, message) -> messages.add(message));
        for (String alias : new String[]{"blockscanner", "bscan"}) {
            assertFalse(dispatcher.getRoot().getChild(alias).canUse(false));
            assertEquals(ServerCommands.COMMANDS.length, dispatcher.getRoot().getChild(alias).getChildren().size());
            assertEquals(1, dispatcher.execute(alias + " status", true));
        }
        assertEquals(1, dispatcher.execute("bscan replace test:ore minecraft:stone 1", true));
        for (int i = 0; i < 20; i++) commands.tick(java.util.Collections::emptyList);
        assertEquals(27, world.replaced.size());
    }
}
