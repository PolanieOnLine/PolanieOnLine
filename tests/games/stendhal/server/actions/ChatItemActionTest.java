/***************************************************************************
 *                    (C) Copyright 2027 - PolanieOnLine                   *
 ***************************************************************************
 ***************************************************************************
 *                                                                         *
 *   This program is free software; you can redistribute it and/or modify  *
 *   it under the terms of the GNU General Public License as published by  *
 *   the Free Software Foundation; either version 2 of the License, or     *
 *   (at your option) any later version.                                   *
 *                                                                         *
 ***************************************************************************/
package games.stendhal.server.actions;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import java.util.Arrays;

import org.junit.BeforeClass;
import org.junit.Test;

import games.stendhal.common.constants.Actions;
import games.stendhal.common.constants.Events;
import games.stendhal.server.actions.chat.PublicChatAction;
import games.stendhal.server.core.engine.SingletonRepository;
import games.stendhal.server.core.engine.StendhalRPZone;
import games.stendhal.server.entity.item.Item;
import games.stendhal.server.entity.player.Player;
import games.stendhal.server.maps.MockStendlRPWorld;
import games.stendhal.server.maps.MockStendhalRPRuleProcessor;
import marauroa.common.game.RPAction;
import marauroa.common.game.RPEvent;
import utilities.PlayerTestHelper;
import utilities.RPClass.ItemTestHelper;

public class ChatItemActionTest {
	@BeforeClass
	public static void setup() {
		MockStendlRPWorld.get();
		MockStendhalRPRuleProcessor.get();
		ItemTestHelper.generateRPClasses();
		ChatItemAction.register();
	}

	@Test
	public void viewerReceivesOnlyTheOriginalSnapshotOnRequest() {
		final StendhalRPZone zone = new StendhalRPZone("chat_item_test");
		final Player owner = PlayerTestHelper.createPlayer("owner");
		final Player reader = PlayerTestHelper.createPlayer("reader");
		zone.add(owner);
		zone.add(reader);
		final Item sword = SingletonRepository.getEntityManager().getItem("miecz");
		sword.setUpgradeLevel(2);
		assertTrue(owner.equip("rhand", sword));
		final RPAction share = new RPAction();
		share.put(Actions.TYPE, Actions.SHARE_ITEM);
		share.put(Actions.TARGET_PATH, Arrays.asList(Integer.toString(owner.getID().getObjectID()),
				"rhand", Integer.toString(sword.getID().getObjectID())));
		share.put(Actions.TEXT, "[Inny przedmiot]");
		assertTrue(CommandCenter.execute(reader, share));
		assertFalse(reader.has(Events.CHAT_ITEM_ID));
		assertTrue(CommandCenter.execute(owner, share));
		assertEquals("[miecz]", owner.get("text"));
		final String token = owner.get(Events.CHAT_ITEM_ID);
		assertTrue(owner.events().isEmpty());
		assertTrue(reader.events().isEmpty());
		sword.setUpgradeLevel(3);
		assertTrue(owner.drop(sword));
		final RPAction request = new RPAction();
		request.put(Actions.TYPE, Actions.CHAT_ITEM_PREVIEW);
		request.put("token", token);
		assertTrue(CommandCenter.execute(reader, request));
		assertTrue(owner.events().isEmpty());
		assertEquals(1, reader.events().size());
		final RPEvent event = reader.events().get(0);
		assertEquals(Events.CHAT_ITEM_PREVIEW, event.getName());
		assertEquals(token, event.get("token"));
		final String snapshot = event.get("snapshot");
		assertTrue(snapshot.contains("\"improve\":\"2\""));
		assertFalse(snapshot.contains("itemdata"));
		assertFalse(snapshot.contains("bound"));
		final RPAction plain = new RPAction();
		plain.put(Actions.TEXT, "[miecz]");
		new PublicChatAction().onAction(owner, plain);
		assertFalse(owner.has(Events.CHAT_ITEM_ID));
	}
}
