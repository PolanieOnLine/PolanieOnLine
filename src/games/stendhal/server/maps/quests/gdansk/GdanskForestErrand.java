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
package games.stendhal.server.maps.quests.gdansk;

import java.util.Arrays;
import java.util.Collections;
import java.util.List;

import games.stendhal.server.entity.npc.ConversationPhrases;
import games.stendhal.server.entity.npc.ConversationStates;
import games.stendhal.server.entity.npc.SpeakerNPC;
import games.stendhal.server.entity.npc.action.EquipItemAction;
import games.stendhal.server.entity.npc.action.IncreaseXPAction;
import games.stendhal.server.entity.npc.action.MultipleActions;
import games.stendhal.server.entity.npc.action.SetQuestAction;
import games.stendhal.server.entity.npc.condition.QuestInStateCondition;
import games.stendhal.server.entity.npc.condition.QuestNotStartedCondition;
import games.stendhal.server.entity.player.Player;
import games.stendhal.server.maps.Region;
import games.stendhal.server.maps.gdansk.forest.ForestNPCs;
import games.stendhal.server.maps.quests.AbstractQuest;
import games.stendhal.server.maps.quests.QuestRewards;

/** A short errand that starts and ends with the same person. */
public final class GdanskForestErrand extends AbstractQuest {
	private static final String STARTED = "started";
	private static final String RETURN = "return";
	private static final String DONE = "done";

	private final String slot;
	private final String name;
	private final String giver;
	private final String contact;
	private final List<String> contactTopics;
	private final List<String> returnTopics;
	private final String offer;
	private final String acceptance;
	private final String goal;
	private final String reply;
	private final String returnGoal;
	private final String returnPrompt;
	private final String completion;
	private final String completedHistory;
	private final int xp;
	private final int coins;

	private GdanskForestErrand(final String slot, final String name, final String giver, final String contact,
			final List<String> contactTopics, final List<String> returnTopics, final String offer,
			final String acceptance, final String goal, final String reply, final String returnGoal,
			final String returnPrompt, final String completion,
			final String completedHistory, final int xp, final int coins) {
		this.slot = slot;
		this.name = name;
		this.giver = giver;
		this.contact = contact;
		this.contactTopics = contactTopics;
		this.returnTopics = returnTopics;
		this.offer = offer;
		this.acceptance = acceptance;
		this.goal = goal;
		this.reply = reply;
		this.returnGoal = returnGoal;
		this.returnPrompt = returnPrompt;
		this.completion = completion;
		this.completedHistory = completedHistory;
		this.xp = xp;
		this.coins = coins;
	}

	public static GdanskForestErrand mushroomPicker() {
		return new GdanskForestErrand("gdansk_mushroom_picker", "Grzybiarz z gdańskiego lasu", "Adela",
				ForestNPCs.MUSHROOM_PICKER, Arrays.asList("adela", "adeli", "siostra", "sister", "hermana"),
				Arrays.asList("jarek", "jarka", "jarku"),
				"Jarek, mój brat, poszedł rano na grzyby. Miał wrócić na obiad, a wciąż go nie ma. Rozejrzysz się za nim?",
				"Szukaj go w Lesie Gdańskim. Zwykle chodzi od zachodu aż na wschód. Jak go znajdziesz, powiedz mu, że szuka go #siostra.",
				"Poszukaj Jarka w Lesie Gdańskim między zachodnią a wschodnią częścią. Przywitaj się i wspomnij o Adeli.",
				"To Adela cię przysłała? Miałem wrócić na obiad. Powiedz jej, że nic mi nie jest. Zbiorę jeszcze parę grzybów i wracam.",
				"Wróć do Adeli w północno-zachodniej części Gdańska i opowiedz jej o Jarku.",
				"Wiesz coś o #Jarku?",
				"Cały Jarek. Jak znajdzie grzyby, to zapomina o całym świecie. Dobrze, że nic mu nie jest. Dziękuję za wieści.",
				"Adela wie już, że Jarek jest cały i wkrótce wróci z lasu.",
				500, 150);
	}

	public static GdanskForestErrand foresterMessage() {
		return new GdanskForestErrand("gdansk_forester_message", "Wiadomość dla leśniczego", "Hermina",
				ForestNPCs.FORESTER, Arrays.asList("zamówienie", "hermina", "herminy", "order", "pedido"),
				Arrays.asList("miłowan", "miłowana", "miłowanie"),
				"Miłowan zamówił u mnie zapasy. Już je spakowałam, ale dziś sama nie ruszę się z rynku. Możesz mu dać znać?",
				"Miłowan obchodzi wschodnią część Lasu Gdańskiego. Powiedz mu, że jego #zamówienie jest gotowe do odbioru.",
				"Znajdź Miłowana we wschodniej części Lasu Gdańskiego. Przywitaj się i powiedz mu o zamówieniu Herminy.",
				"Już gotowe? To dobrze, bo kończą mi się zapasy. Powiedz Herminie, że wpadnę na rynek, jak skończę obchód.",
				"Wróć do Herminy na rynek w północno-wschodniej części Gdańska i powiedz jej, co odpowiedział Miłowan.",
				"Masz jakieś wieści od #Miłowana?",
				"Dzięki za wiadomość. Zostawię mu paczkę pod ladą.",
				"Miłowan odbierze zapasy po obchodzie. Hermina odłożyła dla niego paczkę.",
				350, 150);
	}

	@Override
	public void addToWorld() {
		fillQuestInfo(name, goal, false);
		questInfo.setRewards(new QuestRewards(xp, coins).build());

		final SpeakerNPC giverNpc = npcs.get(giver);
		final SpeakerNPC contactNpc = npcs.get(contact);
		final QuestNotStartedCondition notStarted = new QuestNotStartedCondition(slot);
		final QuestInStateCondition started = new QuestInStateCondition(slot, STARTED);
		final QuestInStateCondition returning = new QuestInStateCondition(slot, RETURN);
		final MultipleActions reward = new MultipleActions(new IncreaseXPAction(xp),
				new EquipItemAction("money", coins), new SetQuestAction(slot, DONE));

		giverNpc.add(ConversationStates.ATTENDING, ConversationPhrases.QUEST_MESSAGES, notStarted,
				ConversationStates.QUEST_OFFERED, offer, null);
		giverNpc.add(ConversationStates.QUEST_OFFERED, ConversationPhrases.YES_MESSAGES, notStarted,
				ConversationStates.ATTENDING, acceptance, new SetQuestAction(slot, STARTED));
		giverNpc.add(ConversationStates.QUEST_OFFERED, ConversationPhrases.NO_MESSAGES, notStarted,
				ConversationStates.ATTENDING, "Dobrze, daj znać, jeśli zmienisz zdanie.", null);
		giverNpc.add(ConversationStates.ATTENDING, ConversationPhrases.QUEST_MESSAGES, started,
				ConversationStates.ATTENDING, acceptance, null);
		giverNpc.add(ConversationStates.ATTENDING, ConversationPhrases.QUEST_MESSAGES, returning,
				ConversationStates.ATTENDING, returnPrompt, null);
		giverNpc.add(ConversationStates.ATTENDING, returnTopics, returning,
				ConversationStates.ATTENDING, completion, reward);
		giverNpc.add(ConversationStates.ATTENDING, ConversationPhrases.QUEST_MESSAGES, new QuestInStateCondition(slot, DONE),
				ConversationStates.ATTENDING, "Dziękuję za pomoc.", null);

		contactNpc.add(ConversationStates.ATTENDING, contactTopics, started,
				ConversationStates.ATTENDING, reply, new SetQuestAction(slot, RETURN));
	}

	@Override
	public List<String> getHistory(final Player player) {
		if (!player.hasQuest(slot)) {
			return Collections.emptyList();
		}
		switch (player.getQuest(slot, 0)) {
		case STARTED:
			return Collections.singletonList(goal);
		case RETURN:
			return Collections.singletonList(returnGoal);
		case DONE:
			return Collections.singletonList(completedHistory);
		default:
			return Collections.emptyList();
		}
	}

	@Override
	public String getName() {
		return name;
	}

	@Override
	public String getSlotName() {
		return slot;
	}

	@Override
	public String getRegion() {
		return Region.GDANSK_CITY;
	}

	@Override
	public String getNPCName() {
		return giver;
	}
}
