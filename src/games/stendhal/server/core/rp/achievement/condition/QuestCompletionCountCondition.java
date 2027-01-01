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
package games.stendhal.server.core.rp.achievement.condition;

import games.stendhal.common.parser.Sentence;
import games.stendhal.server.entity.Entity;
import games.stendhal.server.entity.npc.ChatCondition;
import games.stendhal.server.entity.player.Player;
import games.stendhal.server.maps.quests.IQuest;

/** Uses the quest's own completion rules, including custom progress formats. */
public final class QuestCompletionCountCondition implements ChatCondition {
	private final IQuest quest;
	private final int required;

	public QuestCompletionCountCondition(final IQuest quest, final int required) {
		this.quest = quest;
		this.required = required;
	}

	@Override
	public boolean fire(final Player player, final Sentence sentence, final Entity npc) {
		return quest.getCompletedCount(player) >= required;
	}
}
