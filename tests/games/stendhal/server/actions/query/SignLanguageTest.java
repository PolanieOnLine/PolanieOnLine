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
package games.stendhal.server.actions.query;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;

import org.junit.BeforeClass;
import org.junit.Test;

import games.stendhal.server.core.engine.SingletonRepository;
import games.stendhal.server.core.engine.StendhalRPZone;
import games.stendhal.server.core.engine.Translate;
import games.stendhal.server.entity.mapstuff.office.RentedSign;
import games.stendhal.server.entity.mapstuff.sign.Sign;
import games.stendhal.server.entity.npc.CroupierNPC;
import games.stendhal.server.maps.MockStendlRPWorld;
import games.stendhal.server.maps.quests.BilliardGame;
import games.stendhal.server.maps.quests.DiceGambling;
import utilities.PlayerTestHelper;

public class SignLanguageTest {
	@BeforeClass public static void setUpClasses() {
		MockStendlRPWorld.get();
		PlayerTestHelper.generatePlayerRPClasses();
	}

	@Test public void authoredSignBodyUsesTheRequestedLanguageWithoutAnAmbientAction() {
		final Sign sign = new Sign();
		sign.setText("Witaj.");
		assertEquals("You read: \"Hello.\"", LookAction.getLookDescription(sign, "en"));
		assertEquals("Czytasz: \"Witaj.\"", LookAction.getLookDescription(sign, "pl"));
		assertEquals("Witaj.", sign.get("text"));
	}

	@Test public void multilineAuthoredSignTranslatesEachLineBeforeWrappingIt() {
		final Sign sign = new Sign();
		sign.setText("Witaj.\nWitaj.");
		assertEquals("You read:\n\"Hello.\nHello.\"", LookAction.getLookDescription(sign, "en"));
	}

	@Test public void pizzaDeliveryNoticeTranslatesItsAuthoredBody() {
		final Sign sign = new Sign();
		sign.setText("Potrzebna pomoc do roznoszenia pizzy.");
		Translate.setThreadLanguage("en");
		try {
			assertEquals("You read: \"Help wanted delivering pizzas.\"", LookAction.getLookDescription(sign, "en"));
			assertEquals("Potrzebna pomoc do roznoszenia pizzy.", sign.get("text"));
		} finally {
			Translate.setThreadLanguage(null);
		}
	}

	@Test public void rentedSignTextStaysVerbatimInAnEnglishAction() {
		final RentedSign sign = new RentedSign(PlayerTestHelper.createPlayer("Zamknij"), "Witaj.");
		Translate.setThreadLanguage("en");
		try {
			assertEquals("Witaj.", sign.getText());
			assertEquals("Witaj.", sign.getText("en"));
			assertTrue(LookAction.getLookDescription(sign, "en").contains("\"Witaj.\""));
			assertEquals("Witaj.", sign.get("text"));
			assertEquals("Zamknij", sign.getRenter());
		} finally {
			Translate.setThreadLanguage(null);
		}
	}

	@Test public void rentedMultilineSignDoesNotTranslatePlayerWrittenInnerLines() {
		final String body = "Witaj.\nWitaj.\nWitaj.";
		final RentedSign sign = new RentedSign(PlayerTestHelper.createPlayer("Witaj."), body);
		Translate.setThreadLanguage("en");
		try {
			assertTrue(LookAction.getLookDescription(sign, "en").contains("\"" + body + "\""));
		} finally {
			Translate.setThreadLanguage(null);
		}
	}

	@Test public void dicePrizeBoardsTranslateItemNamesAndPreserveScoresAndCanonicalText() {
		final StendhalRPZone zone = new StendhalRPZone("dice_prize_translation", 40, 20);
		final CroupierNPC npc = new CroupierNPC("Ricardo") { };
		zone.add(npc);
		try {
			new DiceGambling().addToWorld();
			final Sign sign = (Sign) zone.getEntityAt(25, 0);
			final String saved = sign.get("text");
			final String display = LookAction.getLookDescription(sign, "en");
			assertTrue(display, display.contains("18: killer helmet"));
			assertTrue(display, display.contains("16: longbow"));
			assertTrue(display, display.contains("PRIZES:"));
			Translate.setThreadLanguage("en");
			try {
				assertTrue(sign.getText().contains("18: killer helmet"));
			} finally { Translate.setThreadLanguage(null); }
			assertEquals(saved, sign.get("text"));
			assertTrue(saved.contains("18: hełm zabójcy"));
		} finally { SingletonRepository.getNPCList().remove(npc.getName()); }
	}

	@Test public void billiardsPrizeBoardsTranslateItemNamesWithoutChangingPrizes() {
		final StendhalRPZone zone = new StendhalRPZone("billiard_prize_translation", 40, 20);
		final CroupierNPC npc = new CroupierNPC("Maris") { };
		zone.add(npc);
		try {
			new BilliardGame().addToWorld();
			final Sign sign = (Sign) zone.getEntityAt(3, 1);
			final String display = LookAction.getLookDescription(sign, "en");
			assertTrue(display, display.contains("7: sandwich"));
			assertTrue(sign.get("text").contains("7: kanapka"));
		} finally { SingletonRepository.getNPCList().remove(npc.getName()); }
	}
}
