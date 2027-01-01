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
package games.stendhal.server.entity.npc;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNotNull;

import java.util.Collections;
import java.util.HashMap;
import java.util.Map;

import org.junit.After;
import org.junit.BeforeClass;
import org.junit.Test;

import games.stendhal.common.Translation;
import games.stendhal.common.constants.ItemRarity;
import games.stendhal.server.core.engine.SingletonRepository;
import games.stendhal.server.core.engine.StendhalRPZone;
import games.stendhal.server.core.rule.defaultruleset.DefaultItem;
import games.stendhal.server.core.rule.rarity.ItemAffixGenerator;
import games.stendhal.server.core.rule.rarity.ItemAffixState;
import games.stendhal.server.core.rule.rarity.ItemRarityProfile;
import games.stendhal.server.core.rule.rarity.ItemRarityService;
import games.stendhal.server.entity.item.Item;
import games.stendhal.server.entity.item.StackableItem;
import games.stendhal.server.entity.player.Player;
import games.stendhal.server.maps.MockStendlRPWorld;
import games.stendhal.server.maps.quests.DiceGambling;
import marauroa.common.Pair;
import utilities.PlayerTestHelper;
import utilities.SpeakerNPCTestHelper;

public class CroupierTest {
	@BeforeClass public static void setUpClasses() { MockStendlRPWorld.get(); }

	@After public void clearCroupiers() {
		SingletonRepository.getNPCList().remove("TranslationCroupier");
		SingletonRepository.getNPCList().remove("TranslationBilliardCroupier");
	}

	@Test public void dicePrizeMessageTranslatesAuthoredRewardWithoutTranslatingTheWinnerName() {
		final Player player = PlayerTestHelper.createPlayer("Witaj.");
		final CroupierNPC npc = new CroupierNPC("TranslationCroupier") { };
		final Map<Integer, Pair<String, String>> prizes = new HashMap<Integer, Pair<String, String>>();
		prizes.put(12, new Pair<String, String>("kanapka", "Wygrałeś pyszną kanapkę!"));
		npc.setPrizes(prizes);
		npc.processWin(player, 12);
		assertEquals("Congratulations Witaj., you scored 12 points. You won a delicious sandwich!",
				Translation.getText("en", SpeakerNPCTestHelper.getReply(npc)));
		assertEquals("kanapka", player.getFirstEquipped("kanapka").getName());
	}

	@Test public void billiardPrizeMessageTranslatesAuthoredRewardWithoutTranslatingTheWinnerName() {
		final Player player = PlayerTestHelper.createPlayer("Witaj.");
		final CroupierNPC npc = new CroupierNPC("TranslationBilliardCroupier") { };
		final Map<Integer, Pair<String, String>> prizes = new HashMap<Integer, Pair<String, String>>();
		prizes.put(7, new Pair<String, String>("kanapka", "Wygrałeś pyszną kanapkę!"));
		npc.setPrizes(prizes);
		npc.processWinBill(player, 7);
		assertEquals("Congratulations Witaj., you potted ball number 7. You won a delicious sandwich!",
				Translation.getText("en", SpeakerNPCTestHelper.getReply(npc)));
	}

	@Test public void diceDealerInstructionsTranslateAfterThePlayerPays() {
		final Player player = PlayerTestHelper.createPlayer("Gambler");
		final StackableItem money = (StackableItem) SingletonRepository.getEntityManager().getItem("money");
		money.setQuantity(100);
		player.equipOrPutOnGround(money);
		final StendhalRPZone zone = new StendhalRPZone("dice_dialogue_translation", 40, 20);
		final CroupierNPC npc = new CroupierNPC("Ricardo") { };
		zone.add(npc);
		try {
			new DiceGambling().addToWorld();
			npc.getEngine().setCurrentState(ConversationStates.QUESTION_1);
			npc.getEngine().step(player, "tak");
			assertEquals("All right, here are the dice. Throw them onto the table when you are ready. Good luck!",
					Translation.getText("en", SpeakerNPCTestHelper.getReply(npc)));
			assertEquals("kości do gry", player.getFirstEquipped("kości do gry").getName());
		} finally { SingletonRepository.getNPCList().remove(npc.getName()); }
	}

	@Test
	public void dicePrizesHaveAffixesForTheirRolledRarity() {
		for (final ItemRarity rarity : ItemRarity.values()) {
			assertPrizeAffixes(false, rarity);
		}
	}

	@Test
	public void billiardPrizesHaveAffixesForTheirRolledRarity() {
		for (final ItemRarity rarity : ItemRarity.values()) {
			assertPrizeAffixes(true, rarity);
		}
	}

	private void assertPrizeAffixes(final boolean billiard, final ItemRarity rarity) {
		final String name = billiard ? "AffixBilliardCroupier" : "AffixDiceCroupier";
		final CroupierNPC npc = new CroupierNPC(name) { };
		final Player player = PlayerTestHelper.createPlayer("Gambler");
		final DefaultItem definition = SingletonRepository.getEntityManager()
				.getDefaultItems().stream()
				.filter(item -> "hełm zabójcy".equals(item.getItemName()))
				.findFirst().get();
		final String originalProfile = definition.getRarityProfile();
		final String profileId = "croupier-test-" + rarity;
		final ItemRarityProfile.Builder profile = ItemRarityProfile.builder(profileId);
		for (final ItemRarity tier : ItemRarity.values()) {
			profile.tier(tier, tier == rarity ? 100 : 0, 1, 1, 1);
		}
		ItemRarityService.getInstance().registerProfile(profile.build());
		definition.setRarityProfile(profileId);
		try {
			npc.setPrizes(Collections.singletonMap(18,
					new Pair<String, String>("hełm zabójcy", "Oto twoja nagroda.")));
			if (billiard) {
				npc.processWinBill(player, 18);
			} else {
				npc.processWin(player, 18);
			}
			final Item prize = player.getFirstEquipped("hełm zabójcy");
			assertNotNull(prize);
			assertEquals(rarity, prize.getRarity());
			assertEquals(ItemAffixGenerator.getSlotCount(rarity)
					+ ItemAffixGenerator.getLegendarySlotCount(rarity),
					ItemAffixState.getValues(prize).size());
		} finally {
			definition.setRarityProfile(originalProfile);
			SingletonRepository.getNPCList().remove(name);
		}
	}
}
