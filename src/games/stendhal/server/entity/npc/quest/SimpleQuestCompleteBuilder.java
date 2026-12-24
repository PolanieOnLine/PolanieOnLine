/***************************************************************************
 *                   (C) Copyright 2022 - Faiumoni e.V.                    *
 ***************************************************************************
 ***************************************************************************
 *                                                                         *
 *   This program is free software; you can redistribute it and/or modify  *
 *   it under the terms of the GNU General Public License as published by  *
 *   the Free Software Foundation; either version 2 of the License, or     *
 *   (at your option) any later version.                                   *
 *                                                                         *
 ***************************************************************************/
package games.stendhal.server.entity.npc.quest;

import java.util.Arrays;
import java.util.LinkedList;
import java.util.List;

import games.stendhal.server.entity.npc.ChatAction;
import games.stendhal.server.entity.npc.ChatCondition;
import games.stendhal.server.entity.npc.ConversationPhrases;
import games.stendhal.server.entity.npc.ConversationStates;
import games.stendhal.server.entity.npc.SpeakerNPC;
import games.stendhal.server.entity.npc.action.IncrementQuestAction;
import games.stendhal.server.entity.npc.action.MultipleActions;
import games.stendhal.server.entity.npc.action.SetQuestAction;
import games.stendhal.server.entity.npc.action.SetQuestToTimeStampAction;
import games.stendhal.server.entity.npc.condition.AndCondition;
import games.stendhal.server.entity.npc.condition.GreetingMatchesNameCondition;
import games.stendhal.server.entity.npc.condition.NotCondition;
import games.stendhal.server.entity.npc.condition.QuestActiveCondition;

/**
 * defines how the NPC react after the player completes the quest
 *
 * @author hendrik
 */
public class SimpleQuestCompleteBuilder extends QuestCompleteBuilder {
	private String greet = "Dziękuję.";
	private String respondToReject = null;
	private String respondToAccept = null;
	private List<String> reportTopics;
	private String incompleteReport;
	private String reportPrompt;
	private List<ChatAction> rewardWith = new LinkedList<>();

	// hide constructor
	SimpleQuestCompleteBuilder() {
		super();
	}

	public SimpleQuestCompleteBuilder greet(String greet) {
		this.greet = greet;
		return this;
	}

	/** Complete the quest when a player reports back during the conversation. */
	public SimpleQuestCompleteBuilder reportOn(String prompt, String reply, String incompleteReply, String... topics) {
		this.greet = reply;
		this.reportPrompt = prompt;
		this.incompleteReport = incompleteReply;
		this.reportTopics = Arrays.asList(topics);
		return this;
	}

	public SimpleQuestCompleteBuilder respondToReject(String respondToReject) {
		this.respondToReject = respondToReject;
		return this;
	}

	public SimpleQuestCompleteBuilder respondToAccept(String respondToAccept) {
		this.respondToAccept = respondToAccept;
		return this;
	}

	public SimpleQuestCompleteBuilder rewardWith(ChatAction action) {
		this.rewardWith.add(action);
		return this;
	}

	@Override
	void simulate(String npc, QuestSimulator simulator) {
		simulator.playerSays("hi");
		if (reportTopics != null) {
			simulator.playerSays(reportTopics.get(0));
		}
		simulator.npcSays(npc, greet);

		if (reportTopics == null && (respondToReject != null || respondToAccept != null)) {
			simulator.playerSays("no");
			simulator.npcSays(npc, respondToReject);
			simulator.playerSays("bye");
			simulator.info("");

			simulator.playerSays("hi");
			simulator.npcSays(npc, greet);
			simulator.playerSays("yes");
			simulator.npcSays(npc, respondToAccept);

		}
		simulator.info("Player was rewarded with " + this.rewardWith.toString());
		simulator.playerSays("bye");
		simulator.info("");
	}

	@Override
	void build(SpeakerNPC npc, String questSlot, ChatCondition questCompletedCondition, ChatAction questCompleteAction) {
		List<ChatAction> actions = new LinkedList<ChatAction>();
		if (questCompleteAction != null) {
			actions.add(questCompleteAction);
		}
		actions.add(new SetQuestAction(questSlot, 0, "done"));
		actions.add(new SetQuestToTimeStampAction(questSlot, 1));
		actions.add(new IncrementQuestAction(questSlot, 2, 1));
		actions.addAll(rewardWith);

		final QuestActiveCondition active = new QuestActiveCondition(questSlot);
		if (reportTopics != null) {
			final ChatCondition ready = new AndCondition(active, questCompletedCondition);
			npc.add(ConversationStates.ATTENDING, ConversationPhrases.QUEST_MESSAGES, ready,
					ConversationStates.ATTENDING, reportPrompt, null);
			npc.add(ConversationStates.ATTENDING, reportTopics, ready,
					ConversationStates.ATTENDING, greet, new MultipleActions(actions));
			npc.add(ConversationStates.ATTENDING, reportTopics,
					new AndCondition(active, new NotCondition(questCompletedCondition)),
					ConversationStates.ATTENDING, incompleteReport, null);
			return;
		}

		final ChatCondition mayCompleteCondition = new AndCondition(
				new GreetingMatchesNameCondition(npc.getName()), active, questCompletedCondition);
		npc.registerPrioritizedGreetingTransition(mayCompleteCondition, this);

		if (respondToAccept != null || respondToReject != null) {
			buildWithConfirmation(npc, mayCompleteCondition, actions);
		} else {
			buildWithoutConfirmation(npc, mayCompleteCondition, actions);
		}
	}

	void buildWithConfirmation(SpeakerNPC npc, ChatCondition mayCompleteCondition, List<ChatAction> actions) {

		// player returns while quest is still active
		npc.add(
			ConversationStates.IDLE,
			ConversationPhrases.GREETING_MESSAGES,
			mayCompleteCondition,
			ConversationStates.QUEST_ITEM_BROUGHT,
			greet,
			null);

		npc.add(
			ConversationStates.QUEST_ITEM_BROUGHT,
			ConversationPhrases.YES_MESSAGES,
			// make sure the player isn't cheating by putting the armor
			// away and then saying "yes"
			mayCompleteCondition,
			ConversationStates.ATTENDING,
			respondToAccept,
			new MultipleActions(actions));

		npc.add(
			ConversationStates.QUEST_ITEM_BROUGHT,
			ConversationPhrases.NO_MESSAGES,
			null,
			ConversationStates.ATTENDING,
			respondToReject,
			null);

	}

	void buildWithoutConfirmation(SpeakerNPC npc, ChatCondition mayCompleteCondition, List<ChatAction> actions) {
		npc.add(ConversationStates.IDLE, ConversationPhrases.GREETING_MESSAGES,
				mayCompleteCondition,
				ConversationStates.ATTENDING,
				greet,
				new MultipleActions(actions));
	}
}
