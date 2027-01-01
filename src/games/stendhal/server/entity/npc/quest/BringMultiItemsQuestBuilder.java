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
package games.stendhal.server.entity.npc.quest;

public class BringMultiItemsQuestBuilder extends QuestBuilder<BringMultiItemsTask, SimpleQuestOfferBuilder,
		SimpleQuestCompleteBuilder, QuestHistoryBuilder> {
	public BringMultiItemsQuestBuilder() {
		super(new BringMultiItemsTask());
		offer = new SimpleQuestOfferBuilder();
		complete = new SimpleQuestCompleteBuilder();
		history = new QuestHistoryBuilder();
	}
}
