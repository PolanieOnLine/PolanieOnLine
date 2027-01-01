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
package games.stendhal.server.maps.quests;

import games.stendhal.server.entity.npc.action.EquipItemAction;
import games.stendhal.server.entity.npc.action.IncreaseXPAction;
import games.stendhal.server.entity.npc.quest.KillCreaturesQuestBuilder;
import games.stendhal.server.entity.npc.quest.QuestManuscript;
import games.stendhal.server.maps.Region;
import games.stendhal.server.maps.warszawa.forest.ForestWatchmanNPC;

public class WarsawRoadBandits implements QuestManuscript {
	private static final int REWARD_XP = 3000;
	private static final int REWARD_COINS = 500;

	@Override
	public KillCreaturesQuestBuilder story() {
		final KillCreaturesQuestBuilder quest = new KillCreaturesQuestBuilder();
		quest.info()
			.name("Zbójnicy na trakcie")
			.description("Pomóż wartownikowi Dargomirowi przepędzić zbójników spod Warszawy.")
			.internalName("warsaw_road_bandits")
			.minLevel(30)
			.region(Region.WARSZAWA)
			.rewards(new QuestRewards(REWARD_XP, REWARD_COINS).build())
			.questGiverNpc(ForestWatchmanNPC.NAME);

		quest.history()
			.whenNpcWasMet("Dargomir patroluje las na południowy zachód od Warszawy.")
			.whenQuestWasRejected("Dargomir nadal szuka pomocy przy rozprawieniu się ze zbójnikami.")
			.whenQuestWasAccepted("We wschodniej części lasu pokonaj dwóch zbójników leśnych i jednego starszego zbójnika leśnego.")
			.whenTaskWasCompleted("Odszukaj Dargomira w lesie na południowy zachód od Warszawy i opowiedz mu o zbójnikach.")
			.whenQuestWasCompleted("Dargomir wypłacił nagrodę za przepędzenie zbójników z traktu.");

		quest.offer()
			.respondToRequest("Wczoraj zbójnicy napadli na kupca i zabrali mu cały utarg. Sam ich nie przepędzę. Pomożesz mi?")
			.respondToAccept("Szukaj ich we wschodniej części lasu. Pokonaj dwóch zbójników leśnych i jednego starszego. Jak wrócisz, powiedz mi, co ze #zbójnikami.")
			.respondToReject("Rozumiem. Ostrzegę podróżnych, których spotkam po drodze.")
			.respondToUnrepeatableRequest("Od twojego powrotu nikt nie zgłaszał napadu. Dla pewności jeszcze raz obejdę las.")
			.remind("Chodzi o dwóch zbójników leśnych i jednego starszego. Szukaj ich we wschodniej części lasu.")
			.rejectionKarmaPenalty(0);

		quest.task().requestKill(2, "zbójnik leśny").requestKill(1, "zbójnik leśny starszy");
		quest.complete()
			.reportOn("Masz wiadomości o #zbójnikach?",
					"To przy następnej zmianie dam znać w mieście, że można tędy przejechać. Trzymaj, to za pomoc.",
					"Jeszcze nie wszyscy. Wróć, gdy pokonasz dwóch zbójników leśnych i jednego starszego.",
					"zbójnicy", "zbójnikami", "zbójnikach", "zbójników", "bandits", "bandidos")
			.rewardWith(new IncreaseXPAction(REWARD_XP))
			.rewardWith(new EquipItemAction("money", REWARD_COINS));
		return quest;
	}
}
