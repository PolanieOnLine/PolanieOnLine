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
import games.stendhal.server.entity.npc.quest.BringMultiItemsQuestBuilder;
import games.stendhal.server.entity.npc.quest.QuestManuscript;
import games.stendhal.server.maps.Region;
import games.stendhal.server.maps.tarnow.plains.StonemasonNPC;

public class TarnowMonumentBench implements QuestManuscript {
	private static final int REWARD_XP = 1500;
	private static final int REWARD_COINS = 200;

	@Override
	public BringMultiItemsQuestBuilder story() {
		final BringMultiItemsQuestBuilder quest = new BringMultiItemsQuestBuilder();
		quest.info()
			.name("Ławka przy pomniku")
			.description("Pomóż Radoszowi postawić ławkę przy pomniku na południe od Tarnowa.")
			.internalName("tarnow_monument_bench")
			.region(Region.TARNOW_VILLAGE)
			.rewards(new QuestRewards(REWARD_XP, REWARD_COINS).build())
			.questGiverNpc(StonemasonNPC.NAME);

		quest.history()
			.whenNpcWasMet("Radosza znajdziesz przy pomniku na południe od Tarnowa.")
			.whenQuestWasRejected("Radosz nadal potrzebuje materiałów na ławkę.")
			.whenQuestWasAccepted("Zdobądź trzy deski na siedzisko i jedną sztabkę żelaza na okucia. Deski zamówisz u Sambora w Lesie Gdańskim.")
			.whenTaskWasCompleted("Wróć do Radosza przy pomniku i powiedz mu, że masz materiały na ławkę.")
			.whenQuestWasCompleted("Radosz ma już deski i żelazo. Może zabrać się za ławkę.");

		quest.offer()
			.respondToRequest("Ludzie przystają przy pomniku, a nawet nie ma tu gdzie usiąść. Kamienie na podpory już mam. Pomożesz mi zrobić ławkę?")
			.respondToAccept("Przynieś mi trzy deski i sztabkę żelaza na okucia. Deski zamówisz w tartaku Sambora w Lesie Gdańskim. Jak wrócisz, zapytaj o #ławkę.")
			.respondToReject("Jasne. Jak zmienisz zdanie, będę przy pomniku.")
			.respondToUnrepeatableRequest("Deski i żelazo już mam. Resztą zajmę się sam.")
			.remind("Na #ławkę potrzebuję trzech desek i jednej sztabki żelaza.")
			.rejectionKarmaPenalty(0);

		quest.task().requestItem(3, "deski").requestItem(1, "sztabka żelaza");
		quest.complete()
			.reportOn("Masz materiały na #ławkę?",
					"Dzięki! Jeszcze dziś przymocuję deski do podpór. Jutro będzie już gdzie usiąść.",
					"Przynieś wszystko naraz. Potrzebuję trzech desek i jednej sztabki żelaza.",
					"ławka", "ławce", "ławkę", "ławki", "materiały", "bench", "banco")
			.rewardWith(new IncreaseXPAction(REWARD_XP))
			.rewardWith(new EquipItemAction("money", REWARD_COINS));
		return quest;
	}
}
