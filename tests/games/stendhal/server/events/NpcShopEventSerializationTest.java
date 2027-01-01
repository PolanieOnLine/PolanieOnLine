/***************************************************************************
 *                    (C) Copyright 2026 - PolanieOnLine                   *
 ***************************************************************************
 ***************************************************************************
 *                                                                         *
 *   This program is free software; you can redistribute it and/or modify  *
 *   it under the terms of the GNU General Public License as published by  *
 *   the Free Software Foundation; either version 2 of the License, or     *
 *   (at your option) any later version.                                   *
 *                                                                         *
 ***************************************************************************/
package games.stendhal.server.events;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertTrue;

import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;

import org.junit.BeforeClass;
import org.junit.Test;

import games.stendhal.common.constants.Events;
import games.stendhal.server.core.engine.RPClassGenerator;
import marauroa.common.game.Definition.DefinitionClass;
import marauroa.common.game.DetailLevel;
import marauroa.common.game.RPClass;
import marauroa.common.game.RPEvent;
import marauroa.common.game.RPObject;
import marauroa.common.net.InputSerializer;
import marauroa.common.net.OutputSerializer;

public class NpcShopEventSerializationTest {
    @BeforeClass
    public static void setUpClass() {
        new RPClassGenerator().createRPClassesWithoutBaking();
    }

    @Test
    public void playerCanSendNpcShopEvent() throws Exception {
        final RPClass playerClass = RPClass.getRPClass("player");
        assertNotNull(playerClass.getDefinition(
                DefinitionClass.RPEVENT, Events.NPC_SHOP));

        final RPObject player = new RPObject();
        player.setRPClass("player");
        player.put("dead", "");
        player.put("npc_sales", "Test", "12");
        player.put("economy_correction_1432", "schema-test", "1");
        final RPEvent shop = new RPEvent(Events.NPC_SHOP);
        shop.put("phase", "open");
        shop.put("npc_id", 1);
        shop.put("npc_name", "Test");
        shop.put("sell_requirement", "Zakupy odblokujesz po ukończeniu zadania dla tego kupca.");
        shop.put("buy_requirement", "");
        player.addEvent(shop);

        final ByteArrayOutputStream bytes = new ByteArrayOutputStream();
        player.writeObject(new OutputSerializer(bytes), DetailLevel.FULL);

        final RPObject restored = new RPObject();
        restored.readObject(new InputSerializer(
                new ByteArrayInputStream(bytes.toByteArray())));
        // FULL saves persist these attributes by name, not by their protocol codes.
        assertTrue(restored.has("dead"));
        assertEquals("12", restored.get("npc_sales", "Test"));
        assertEquals("1", restored.get("economy_correction_1432", "schema-test"));
        assertEquals(1, restored.events().size());
        assertEquals(Events.NPC_SHOP, restored.events().get(0).getName());
        assertEquals(shop.get("sell_requirement"), restored.events().get(0).get("sell_requirement"));
        assertEquals("", restored.events().get(0).get("buy_requirement"));
    }
}
