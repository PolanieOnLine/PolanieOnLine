/***************************************************************************
 *                   (C) Copyright 2018-2021 - Stendhal                    *
 ***************************************************************************
 ***************************************************************************
 *                                                                         *
 *   This program is free software; you can redistribute it and/or modify  *
 *   it under the terms of the GNU General Public License as published by  *
 *   the Free Software Foundation; either version 2 of the License, or     *
 *   (at your option) any later version.                                   *
 *                                                                         *
 ***************************************************************************/
package games.stendhal.server.maps.quests;

import java.util.ArrayList;
import java.util.LinkedList;
import java.util.List;

import games.stendhal.server.entity.npc.ChatAction;
import games.stendhal.server.entity.npc.ConversationPhrases;
import games.stendhal.server.entity.npc.ConversationStates;
import games.stendhal.server.entity.npc.SpeakerNPC;
import games.stendhal.server.entity.npc.action.DropItemAction;
import games.stendhal.server.entity.npc.action.EquipItemAction;
import games.stendhal.server.entity.npc.action.IncreaseKarmaAction;
import games.stendhal.server.entity.npc.action.IncreaseXPAction;
import games.stendhal.server.entity.npc.action.MultipleActions;
import games.stendhal.server.entity.npc.action.SetQuestAction;
import games.stendhal.server.entity.npc.action.SetQuestAndModifyKarmaAction;
import games.stendhal.server.entity.npc.condition.AndCondition;
import games.stendhal.server.entity.npc.condition.GreetingMatchesNameCondition;
import games.stendhal.server.entity.npc.condition.NotCondition;
import games.stendhal.server.entity.npc.condition.PlayerHasItemWithHimCondition;
import games.stendhal.server.entity.npc.condition.QuestCompletedCondition;
import games.stendhal.server.entity.npc.condition.QuestInStateCondition;
import games.stendhal.server.entity.npc.condition.QuestNotCompletedCondition;
import games.stendhal.server.entity.npc.condition.QuestNotStartedCondition;
import games.stendhal.server.entity.player.Player;
import games.stendhal.server.maps.Region;

public class NaprawaLodzi extends AbstractQuest {
	private static final String QUEST_SLOT = "naprawa_lodzi";
	private final SpeakerNPC npc = npcs.get("Tomasz");

	private static final int ILOSC_DESEK = 20;
	private static final String DESKI = "deski";
	private static final int ILOSC_RYB = 3;

	private void step_1() {
		npc.add(ConversationStates.ATTENDING,
			ConversationPhrases.QUEST_MESSAGES, 
			new QuestCompletedCondition(QUEST_SLOT),
			ConversationStates.ATTENDING, 
			"Łódź już nie przecieka. Dziękuję za pomoc!",
			null);

		npc.add(ConversationStates.ATTENDING,
			ConversationPhrases.QUEST_MESSAGES, 
			new QuestNotStartedCondition(QUEST_SLOT),
			ConversationStates.QUEST_OFFERED,
			"Wczoraj na rzece uderzyłem łodzią o kamień. Teraz nabiera wody. Pomożesz mi ją naprawić?",
			null);

		npc.add(
			ConversationStates.QUEST_OFFERED,
			ConversationPhrases.YES_MESSAGES,
			null,
			ConversationStates.ATTENDING,
			"Muszę wymienić część poszycia. Przynieś mi 20 desek. Zamówisz je u Sambora w Lesie Gdańskim.",
			new SetQuestAndModifyKarmaAction(QUEST_SLOT,"start", 5.0));

		npc.add(ConversationStates.ATTENDING, ConversationPhrases.QUEST_MESSAGES,
			new QuestInStateCondition(QUEST_SLOT, "start"), ConversationStates.ATTENDING,
			"Do naprawy łodzi potrzebuję 20 desek. Sambor przytnie je dla ciebie w tartaku w Lesie Gdańskim.", null);

		npc.add(ConversationStates.QUEST_OFFERED,
			ConversationPhrases.NO_MESSAGES, null,
			ConversationStates.ATTENDING,
			"Rozumiem. Jeśli zmienisz zdanie, znajdziesz mnie tutaj.",
			new SetQuestAndModifyKarmaAction(QUEST_SLOT, "rejected", -5.0));
	}

	private void step_2() {
		/** Complete the quest */
		final List<ChatAction> reward = new LinkedList<ChatAction>();
		reward.add(new DropItemAction(DESKI, ILOSC_DESEK));
		reward.add(new EquipItemAction("błazenek", ILOSC_RYB, true));
		reward.add(new EquipItemAction("skrzydlica", ILOSC_RYB, true));
		reward.add(new EquipItemAction("pokolec", ILOSC_RYB, true));
		reward.add(new EquipItemAction("palia alpejska", ILOSC_RYB, true));
		reward.add(new EquipItemAction("dorsz", ILOSC_RYB, true));
		reward.add(new EquipItemAction("makrela", ILOSC_RYB, true));
		reward.add(new EquipItemAction("okoń", ILOSC_RYB, true));
		reward.add(new EquipItemAction("płotka", ILOSC_RYB, true));
		reward.add(new EquipItemAction("pstrąg", ILOSC_RYB, true));
		reward.add(new IncreaseXPAction(7500));
		reward.add(new SetQuestAction(QUEST_SLOT, "done"));
		reward.add(new IncreaseKarmaAction(15));

		npc.add(ConversationStates.IDLE, ConversationPhrases.GREETING_MESSAGES,
			new AndCondition(new GreetingMatchesNameCondition(npc.getName()),
				new QuestInStateCondition(QUEST_SLOT, "start"),
				new PlayerHasItemWithHimCondition(DESKI, ILOSC_DESEK)),
			ConversationStates.ATTENDING,
			"Dzięki za deski! Zabieram się do naprawy. Weź te ryby w podzięce za pomoc.",
			new MultipleActions(reward));

		npc.add(ConversationStates.IDLE, ConversationPhrases.GREETING_MESSAGES,
			new AndCondition(new GreetingMatchesNameCondition(npc.getName()),
				new QuestInStateCondition(QUEST_SLOT, "start"),
				new NotCondition(new PlayerHasItemWithHimCondition(DESKI, ILOSC_DESEK))),
			ConversationStates.ATTENDING,
			"Do naprawy łodzi potrzebuję 20 desek. Sambor przytnie je dla ciebie w tartaku w Lesie Gdańskim.",
			null);
	}

	private void offerSteps() {
		// player returns after finishing the quest and says offer
		npc.add(ConversationStates.ATTENDING,
			ConversationPhrases.OFFER_MESSAGES,
			new QuestCompletedCondition(QUEST_SLOT),
			ConversationStates.ATTENDING,
			"Sprzedaję tuńczyka po 5 monet. Jeśli potrzebujesz nowej wędki, przynieś mi deskę i linę. Powiedz #'zrób wędkę'.",
			null);

		// player returns when the quest is in progress and says offer
		npc.add(ConversationStates.ATTENDING,
			ConversationPhrases.OFFER_MESSAGES,
			new QuestNotCompletedCondition(QUEST_SLOT),
			ConversationStates.ATTENDING,
			"Najpierw pomóż mi naprawić łódkę, a później będziesz mógł kupić ode mnie tuńczyka!",
			null);
	}

	@Override
	public void addToWorld() {
		fillQuestInfo(
				"Naprawa Łodzi",
				"Pomóż Tomaszowi w Krakowie naprawić łódź. Potrzebuje 20 desek.",
				false);
		step_1();
		step_2();
		offerSteps();
	}

	@Override
	public List<String> getHistory(final Player player) {
		final List<String> res = new ArrayList<String>();
		if (!player.hasQuest(QUEST_SLOT)) {
			return res;
		}
		res.add("Łódź Tomasza przecieka. Rybak potrzebuje pomocy przy wymianie poszycia.");
		final String questState = player.getQuest(QUEST_SLOT);
		if ("rejected".equals(questState)) {
			res.add("Nie chcę pomagać rybakowi.");
		} else if ("start".equals(questState)) {
			if (player.isSubmittableEquipped(DESKI, ILOSC_DESEK)) {
				res.add("Zanieś 20 desek Tomaszowi w Krakowie. Przywitaj się z nim, żeby oddać deski.");
			} else {
				res.add("Zamów 20 desek przy stole z piłą w tartaku Sambora w Lesie Gdańskim. Na każdą deskę potrzebujesz jednego polana.");
			}
		} else if ("done".equals(questState)) {
			res.add("Tomasz dostał deski na naprawę łodzi. W podzięce podarował mi ryby.");
		}
		return res;
	}

	@Override
	public String getSlotName() {
		return QUEST_SLOT;
	}

	@Override
	public String getName() {
		return "Naprawa Łodzi";
	}

	@Override
	public String getRegion() {
		return Region.KRAKOW_CITY;
	}

	@Override
	public String getNPCName() {
		return npc.getName();
	}
}
