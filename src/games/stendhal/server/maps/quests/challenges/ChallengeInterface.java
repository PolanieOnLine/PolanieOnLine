/***************************************************************************
 *                    (C) Copyright 2023 - PolanieOnLine                   *
 ***************************************************************************
 ***************************************************************************
 *                                                                         *
 *   This program is free software; you can redistribute it and/or modify  *
 *   it under the terms of the GNU General Public License as published by  *
 *   the Free Software Foundation; either version 2 of the License, or     *
 *   (at your option) any later version.                                   *
 *                                                                         *
 ***************************************************************************/
package games.stendhal.server.maps.quests.challenges;

import games.stendhal.server.entity.player.Player;

public interface ChallengeInterface {
	/**
	 * Gets QUEST_SLOT index.
	 *
	 * @param player
	 * 		The player.
	 * @param index
	 * 		Index of QUEST_SLOT.
	 * @return value from QUEST_SLOT indexing.
	 */
	String getQuestSlot(final Player player, int index);
	/**
	 * Get entities to record.
	 *
	 * @return array
	 */
	String[] getEntitiesToRecord();
}
