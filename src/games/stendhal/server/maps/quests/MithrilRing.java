/***************************************************************************
 *                   (C) Copyright 2020-2021 - Stendhal                    *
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

import java.util.List;
import java.util.Collections;

import games.stendhal.common.QuestMarker;
import games.stendhal.common.constants.ItemRarity;
import games.stendhal.server.entity.npc.SpeakerNPC;
import games.stendhal.server.entity.player.Player;
import games.stendhal.server.maps.Region;
import games.stendhal.server.maps.quests.mithrilring.MithrilRingQuest;
import games.stendhal.server.maps.quests.mithrilring.MithrilRingProgress;
import games.stendhal.server.maps.quests.mithrilring.MithrilRingInfo;

public class MithrilRing extends AbstractQuest {
	private static final String QUEST_SLOT = "mithril_ring";

	@Override
	public void addToWorld() {
		fillQuestInfo(
				"Sygnet z mithrilu",
				"Odtwórz z Amileuszem krasnoludzką księgę, rozpoznaj znak mistrza i wykuj z Wincentym epicki pierścień z mithrilu.",
				false);
		questInfo.setRewards(new QuestRewards(0, 0)
				.item(MithrilRingInfo.RING, 1, ItemRarity.EPIC, true).build());

		MithrilRingQuest mithrilring = new MithrilRingQuest();
		mithrilring.addToWorld();
	}

	@Override
	public List<String> getHistory(Player player) {
		return MithrilRingProgress.history(player);
	}

	@Override
	public String getSlotName() {
		return QUEST_SLOT;
	}

	@Override
	public String getName() {
		return "Sygnet z mithrilu";
	}

	@Override
	public int getMinLevel() {
		return 150;
	}

	@Override
	public String getNPCName() {
		return "Amileusz";
	}

	@Override
	public String getRegion() {
		return Region.KRAKOW_CITY;
	}

	@Override
	public List<String> getHint(Player player) {
		return Collections.singletonList("Amileusz w Krakowie odnalazł oprawę krasnoludzkiej księgi. Zapytaj go o księgę mithrilu.");
	}

	@Override
	public QuestMarker getNPCQuestMarker(Player p, SpeakerNPC npc) {
		if (p.getLevel() < getMinLevel() || "done".equals(MithrilRingProgress.phase(p))) return QuestMarker.NONE;
		String name = npc.getName();
		if (!p.hasQuest(QUEST_SLOT)) return MithrilRingInfo.NPC.equals(name) ? QuestMarker.AVAILABLE : QuestMarker.NONE;
		String phase = MithrilRingProgress.phase(p);
		if (!MithrilRingProgress.isActive(p)) return QuestMarker.NONE;
		if ("pages".equals(phase)) {
			if (MithrilRingInfo.FIRST_SCHEME_NPC.equals(name))
				return !MithrilRingProgress.hasPage(p, 0) || !p.isEquipped(MithrilRingInfo.PAGES[0]) ? QuestMarker.READY : QuestMarker.NONE;
			if (MithrilRingInfo.MAGE.equals(name)) {
				if (MithrilRingProgress.hasPage(p, 1)) return p.isEquipped(MithrilRingInfo.PAGES[1]) ? QuestMarker.NONE : QuestMarker.READY;
				return p.isSubmittableEquipped("węgiel drzewny", 1) && p.isSubmittableEquipped("butelka", 1) ? QuestMarker.READY : QuestMarker.IN_PROGRESS;
			}
			if (MithrilRingInfo.SMITH.equals(name) && MithrilRingProgress.hasPage(p, 1) && MithrilRingProgress.hasPage(p, 2))
				return !MithrilRingProgress.hasPage(p, 3) || !p.isEquipped(MithrilRingInfo.PAGES[3]) ? QuestMarker.READY : QuestMarker.NONE;
			if (MithrilRingInfo.NPC.equals(name)) {
				boolean all = true;
				for (String page : MithrilRingInfo.PAGES) all &= p.isEquipped(page);
				return all ? QuestMarker.READY : QuestMarker.IN_PROGRESS;
			}
		} else {
			if (MithrilRingInfo.NPC.equals(name) && !p.isEquipped(MithrilRingInfo.SCHEME)) return QuestMarker.READY;
			if (MithrilRingInfo.SMITH.equals(name)) {
				boolean ready = "ready".equals(phase) || (MithrilRingProgress.practiceIndex(p) == 4
						&& p.isEquipped(MithrilRingInfo.SCHEME) && p.isSubmittableEquipped("sztabka mithrilu", 1)
						&& p.isSubmittableEquipped("węgiel drzewny", MithrilRingInfo.CHARCOAL) && p.isSubmittableEquipped("money", MithrilRingInfo.FEE));
				return ready ? QuestMarker.READY : QuestMarker.IN_PROGRESS;
			}
		}
		return QuestMarker.NONE;
	}
}
