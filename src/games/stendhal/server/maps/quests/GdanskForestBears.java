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
import games.stendhal.server.maps.gdansk.forest.ForestNPCs;

public class GdanskForestBears implements QuestManuscript {
	private static final int REWARD_XP = 1000;
	private static final int REWARD_COINS = 250;

	@Override
	public KillCreaturesQuestBuilder story() {
		final KillCreaturesQuestBuilder quest = new KillCreaturesQuestBuilder();
		quest.info()
			.name("Niedźwiedzie przy drodze")
			.description("Usuń zagrożenie przy drodze, którą Sambor wozi drewno do Gdańska.")
			.internalName("gdansk_road_bears")
			.minLevel(5)
			.region(Region.GDANSK_CITY)
			.rewards(new QuestRewards(REWARD_XP, REWARD_COINS).build())
			.questGiverNpc(ForestNPCs.WOODCUTTER);

		quest.history()
			.whenNpcWasMet("Sambor wozi drewno do Gdańska.")
			.whenQuestWasRejected("Sambor nadal szuka kogoś do pomocy przy leśnej drodze.")
			.whenQuestWasAccepted("Do pokonania są trzy niedźwiedzie. Można je spotkać w Lesie Gdańskim.")
			.whenTaskWasCompleted("Wróć do Sambora na północnym skraju Lasu Gdańskiego i opowiedz mu o niedźwiedziach.")
			.whenQuestWasCompleted("Sambor wypłacił nagrodę za pomoc przy leśnej drodze.");

		quest.offer()
			.respondToRequest("Ostatnio niedźwiedzie podchodzą pod samą drogę. Wczoraj koń tak się spłoszył, że prawie wywrócił wóz. Pomożesz mi?")
			.respondToAccept("Upoluj trzy niedźwiedzie w Lesie Gdańskim. Jak wrócisz, powiedz mi, co z tymi #niedźwiedziami.")
			.respondToReject("Rozumiem. Na razie zostawię wóz tutaj.")
			.respondToUnrepeatableRequest("Od twojego polowania droga jest spokojniejsza. Na razie radzę sobie sam.")
			.remind("Daj znać, co z #niedźwiedziami. Umawialiśmy się na trzy.")
			.rejectionKarmaPenalty(0);

		quest.task().requestKill(3, "niedźwiedź");
		quest.complete()
			.reportOn("Wracasz z lasu? Jak tam #niedźwiedzie?",
					"Wszystkie trzy? To mogę wreszcie załadować wóz. Trzymaj, to za pomoc.",
					"Wróć, kiedy upolujesz wszystkie trzy. Ja w tym czasie przygotuję wóz.",
					"niedźwiedzie", "niedźwiedziami", "niedźwiedziach", "polowanie", "bears", "osos")
			.rewardWith(new IncreaseXPAction(REWARD_XP))
			.rewardWith(new EquipItemAction("money", REWARD_COINS));
		return quest;
	}
}
