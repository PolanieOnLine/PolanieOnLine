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
package games.stendhal.server.maps.quests.trail;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import games.stendhal.common.QuestMarker;
import games.stendhal.server.entity.npc.ChatAction;
import games.stendhal.server.entity.npc.ChatCondition;
import games.stendhal.server.entity.npc.ConversationPhrases;
import games.stendhal.server.entity.npc.ConversationStates;
import games.stendhal.server.entity.npc.EventRaiser;
import games.stendhal.server.entity.npc.SpeakerNPC;
import games.stendhal.server.entity.npc.action.EquipItemAction;
import games.stendhal.server.entity.player.Player;
import games.stendhal.server.maps.quests.AbstractQuest;
import games.stendhal.server.maps.quests.QuestRewards;
import games.stendhal.common.constants.ItemRarity;

/** Common journal metadata, consent and one-time rewards for the chapter. */
abstract class TrailQuest extends AbstractQuest {
	protected final TrailQuestLine.Step step;
	private final Map<String, List<ChatAction>> followUps = new LinkedHashMap<>();

	TrailQuest(final TrailQuestLine.Step step) {
		this.step = step;
	}

	@Override
	public final void addToWorld() {
		followUps.clear();
		fillQuestInfo(step.title, step.description, false);
		questInfo.setMainQuest(step.chapter, step.order, step.hint);
		QuestRewards rewards = new QuestRewards(step.xp, step.coins);
		switch (step) {
		case RADAN_FINALE:
			rewards.item("buty żelazne", 1, ItemRarity.RARE, true);
			break;
		case MINE_DISPATCH:
			rewards.item("duży eliksir", 5, null, false);
			break;
		case MOUNTAIN_RETURN:
			rewards.item("cuha góralska", 1, ItemRarity.RARE, true);
			break;
		case KEEP_RETURN:
			rewards.item("hełm chaosu", 1, ItemRarity.RARE, true);
			break;
		case OATH_BURIAL:
			rewards.item("magiczna tarcza płytowa", 1, ItemRarity.RARE, true);
			break;
		case WARSAW_TRUCE:
			rewards.item("magiczna zbroja płytowa", 1, ItemRarity.RARE, true);
			break;
		case COAST_RETURN:
			rewards.item("płaszcz chaosu", 1, ItemRarity.RARE, true);
			break;
		case SALT_RETURN:
			rewards.item("hełm wampirzy", 1, ItemRarity.RARE, true);
			break;
		case BELL_ESCAPE:
		case EMBER_RETURN:
			rewards.item("złota skrzynia", 1, null, true);
			break;
		default:
			break;
		}
		if (step == TrailQuestLine.Step.BELL_ESCAPE) {
			rewards.note("Osiągnięcie: Milczący dzwon.");
		}
		questInfo.setRewards(rewards.build());
		addDialogs();
		addFollowUps();
	}

	protected abstract void addDialogs();

	protected void reply(String npc, ChatAction action, String... triggers) {
		npcs.get(npc).add(ConversationStates.ATTENDING, Arrays.asList(triggers),
				null, ConversationStates.ATTENDING, null, action);
		followUps.computeIfAbsent(npc, name -> new ArrayList<>()).add(action);
	}

	private void addFollowUps() {
		final ChatCondition active = (player, sentence, speaker) -> player.hasQuest(step.slot)
				&& !player.isQuestCompleted(step.slot)
				&& player.isQuestCompleted(step.previousSlot());
		for (Map.Entry<String, List<ChatAction>> entry : followUps.entrySet()) {
			final SpeakerNPC npc = npcs.get(entry.getKey());
			npc.add(ConversationStates.ATTENDING,
					Arrays.asList("co dalej", "co mam zrobić", "co mam zrobic"),
					active, ConversationStates.ATTENDING, null,
					(player, sentence, speaker) -> remind(player, speaker));
			// A witness can have several different topics. Do not guess which
			// action a generic report refers to in that case.
			final ChatAction report = entry.getValue().size() == 1 ? entry.getValue().get(0)
					: (player, sentence, speaker) -> remind(player, speaker);
			npc.add(ConversationStates.ATTENDING,
					Arrays.asList("mam wieści", "mam wiesci", "wróciłem", "wrocilem",
							"wróciłam", "wrocilam", "jestem z powrotem"),
					active, ConversationStates.ATTENDING, null, report);
		}
	}

	protected void offer(final String accepted) {
		offer(accepted, ConversationStates.QUEST_3_OFFERED);
	}

	protected void offer(final String accepted,
			final ConversationStates state) {
		final SpeakerNPC npc = npcs.get(step.npc);
		// The ordinary QUEST_OFFERED state already belongs to Brzezdom's
		// riddles.
		final ChatCondition awaitingOffer = (player, sentence,
				speaker) -> step.available(player)
						&& !player.hasQuest(step.slot);
		npc.add(state, ConversationPhrases.YES_MESSAGES, awaitingOffer,
				ConversationStates.ATTENDING, null,
				(player, sentence, speaker) -> {
					if (!step.available(player) || player.hasQuest(step.slot)) {
						remind(player, speaker);
						return;
					}
					player.setQuest(step.slot, step.initial);
					speaker.say(accepted);
				});
		npc.add(state, ConversationPhrases.NO_MESSAGES, awaitingOffer,
				ConversationStates.ATTENDING,
				"Dobrze. Jeśli zmienisz zdanie, wiesz, gdzie mnie szukać.",
				null);
	}

	protected void request(final Player player, final EventRaiser speaker,
			final String question) {
		request(player, speaker, question, ConversationStates.QUEST_3_OFFERED);
	}

	protected void request(final Player player, final EventRaiser speaker,
			final String question, final ConversationStates state) {
		if (!step.available(player) || player.hasQuest(step.slot)) {
			remind(player, speaker);
			return;
		}
		speaker.say(question);
		speaker.setCurrentState(state);
	}

	protected void remind(final Player player, final EventRaiser speaker) {
		speaker.say(TrailDialogue.reminder(player, step, TrailSceneRegistry.speakerName(speaker.getEntity())));
	}

	protected abstract String completedText();

	protected void complete(final Player player, final EventRaiser speaker,
			final String requiredState) {
		if (!player.isQuestInState(step.slot, requiredState)) {
			remind(player, speaker);
			return;
		}
		player.setQuest(step.slot, "done");
		player.addXP(step.xp);
		player.addKarma(5);
		new EquipItemAction("money", step.coins).fire(player, null, speaker);
		speaker.say(completedText());
	}

	@Override
	public final String getSlotName() {
		return step.slot;
	}

	@Override
	public final String getName() {
		return step.title;
	}

	@Override
	public final String getNPCName() {
		return step.npc;
	}

	@Override
	public final int getMinLevel() {
		return step.minimumLevel;
	}

	@Override
	public final String getRegion() {
		return step.region;
	}

	@Override
	public final boolean isVisibleOnQuestStatus(final Player player) {
		return step.available(player) || player.hasQuest(step.slot);
	}

	@Override
	public QuestMarker getNPCQuestMarker(final Player player, final SpeakerNPC npc) {
		if (player.hasQuest(step.slot)) {
			return null;
		}
		// These checkpoints start automatically during the Radan expedition.
		if (step == TrailQuestLine.Step.RADAN_RESCUE
				|| step == TrailQuestLine.Step.RADAN_TRANSPORT
				|| step == TrailQuestLine.Step.RADAN_FINALE) {
			return QuestMarker.NONE;
		}
		return step.available(player) && step.npc.equals(TrailSceneRegistry.speakerName(npc))
				? QuestMarker.AVAILABLE : QuestMarker.NONE;
	}

	@Override
	public List<String> getHistory(final Player player) {
		return TrailQuestLine.history(player, step);
	}
}
