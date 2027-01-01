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

import static org.junit.Assert.*;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import org.junit.BeforeClass;
import org.junit.Test;

import games.stendhal.server.core.engine.SingletonRepository;
import games.stendhal.server.core.engine.StendhalRPZone;
import games.stendhal.server.core.navigation.NavigationGoal;
import games.stendhal.server.core.rule.EntityManager;
import games.stendhal.server.core.rule.defaultruleset.DefaultCreature;
import games.stendhal.server.core.rule.defaultruleset.DefaultEntityManager;
import games.stendhal.server.entity.creature.Creature;
import games.stendhal.server.entity.creature.impl.DropItem;
import games.stendhal.server.entity.npc.SpeakerNPC;
import games.stendhal.server.entity.player.Player;
import games.stendhal.server.maps.quests.trail.TrailQuestLine.Step;
import marauroa.common.game.RPSlot;
import utilities.PlayerTestHelper;
import utilities.QuestHelper;

public class TrailMapTargetsTest {
	private static final String[][] VARIANTS = {
			{ "strażnik składu", "bandyta" }, { "człowiek Radana", "bandyta" },
			{ "strażnik więźnia", "bandyta" }, { "zbrojny Radana", "bandyta" },
			{ "wspólnik Radana", "bandyta" },
			{ "wartownik buntowników", "rycerz karmazynowy" },
			{ "zarządca Radomir", "czarny rycerz" },
			{ "rabuś wybrzeża", "pirat" },
			{ "herszt nadbrzeżnych rabusiów", "kapitan piratów" },
			{ "niszczyciel sygnałów", "pirat" },
			{ "strażnik milczącego dzwonu", "archanioł" },
			{ "echo strażnika", "archanioł" },
			{ "łącznik duergarów", "duergar" },
			{ "wysłannik duergarów", "duergar elitarny" },
			{ "dowódca duergarów", "duergar bohater" },
			{ "żywiołak solanki", "żywioł wody" },
			{ "strażnik warowni", "kamienny golem" },
			{ "strażnik łowców jaj", "bandyta" },
			{ "herszt łowców jaj", "barbarzyńca lider" },
			{ "solny szlam", "zielony glut" }, { "poległy wartownik", "duch" },
			{ "strażnik dawnej chorągwi", "duch" } };

	@BeforeClass
	public static void init() throws Exception {
		QuestHelper.setUpBeforeClass();
	}

	@Test
	public void ordinaryMapMarkersKeepTheirOriginalMonsters() {
		EntityManager manager = SingletonRepository.getEntityManager();
		assertEquals("duergar",
				manager.getCreature(
						"../../tileset/logic/creature/dwarf_duergar.png",
						6).getName());
		assertEquals("bandyta",
				manager.getCreature(
						"../../tileset/logic/creature/human_evil.png",
						1).getName());
		assertEquals("łowca",
				manager.getCreature(
						"../../tileset/logic/creature/human_evil.png",
						2).getName());
		assertEquals("kamienny golem",
				manager.getCreature("../../tileset/logic/creature/golem.png",
						0).getName());
	}

	@Test
	public void questVariantsAreAbsentFromTheGlobalCreatureRegistry() {
		EntityManager manager = SingletonRepository.getEntityManager();
		for (String[] variant : VARIANTS) {
			String name = variant[0];
			assertNull(name, manager.getDefaultCreature(name));
			Creature creature = TrailCreatureVariants.create(name);
			assertEquals(name, creature.getName());
			assertEquals(name, creature.getNewInstance().getName());
		}
	}

	@Test
	public void customizingAnEncounterLeavesNativeTemplatesAndOtherInstancesUntouched() {
		EntityManager manager = SingletonRepository.getEntityManager();
		for (String[] variant : VARIANTS) {
			DefaultCreature nativeDefinition = manager.getDefaultCreature(
					variant[1]);
			Creature nativeBefore = manager.getCreature(variant[1]);
			Map<String, String> profiles = new LinkedHashMap<>(
					nativeDefinition.getAiProfiles());
			List<DropItem> drops = new ArrayList<>(
					nativeDefinition.getDropItems());
			Creature first = TrailCreatureVariants.create(variant[0]);
			Creature second = TrailCreatureVariants.create(variant[0]);
			assertEquals(nativeBefore.get("class"), first.get("class"));
			assertEquals(nativeBefore.get("subclass"), first.get("subclass"));
			assertTrue(first.getAIProfiles().containsKey("no_elite"));
			assertTrue(first.getAllStatusAttackers().isEmpty());
			for (RPSlot slot : first.slots()) {
				assertEquals(variant[0] + ": inherited equipment", 0, slot.size());
			}
			int hp = second.getBaseHP();
			first.initHP(1);
			first.setName("changed encounter");
			first.getAIProfiles().clear();
			first.clearDropItemList();
			first.addDropItem("money", 100.0, 10, 10);
			assertEquals(hp, second.getBaseHP());
			assertEquals(variant[0], second.getName());
			assertTrue(second.getAIProfiles().containsKey("no_elite"));
			assertEquals(profiles, nativeDefinition.getAiProfiles());
			assertEquals(drops, nativeDefinition.getDropItems());
			Creature nativeAfter = manager.getCreature(variant[1]);
			assertEquals(nativeBefore.getName(), nativeAfter.getName());
			assertEquals(nativeBefore.getBaseHP(), nativeAfter.getBaseHP());
			assertEquals(nativeBefore.getAtk(), nativeAfter.getAtk());
			for (RPSlot slot : nativeBefore.slots()) {
				assertEquals(slot.size(), nativeAfter.getSlot(slot.getName()).size());
			}
		}
	}

	@Test
	public void explicitlyUnmappingAnExistingDefinitionClearsItsOldMarker() {
		DefaultEntityManager manager = new DefaultEntityManager();
		String marker = "../../tileset/logic/creature/binding-probe.png";
		DefaultCreature definition = new DefaultCreature("human", "bandit",
				"binding probe", marker + ":0");
		assertTrue(manager.addCreature(definition));
		assertTrue(manager.isCreature(marker, 0));
		definition.setTileId(DefaultCreature.NO_TILE_ID);
		assertTrue(manager.addCreature(definition));
		assertFalse(manager.isCreature(marker, 0));
		assertSame(definition, manager.getDefaultCreature("binding probe"));
		definition.setTileId(marker + ":0");
		assertTrue(manager.addCreature(definition));
		DefaultCreature renamed = new DefaultCreature("human", "bandit",
				"BINDING PROBE", DefaultCreature.NO_TILE_ID);
		assertTrue(manager.addCreature(renamed));
		assertFalse(manager.isCreature(marker, 0));
	}

	@Test
	public void aMovingNpcKeepsTheSameObjectiveIdentity() {
		Player player = PlayerTestHelper.createPlayer("compass_moving_npc");
		player.setQuest(Step.KEEP_RETURN.slot, "ready");
		StendhalRPZone zone = new StendhalRPZone("compass_julius", 20, 20);
		SpeakerNPC npc = new SpeakerNPC("Julius");
		npc.setPosition(5, 5);
		zone.add(npc);
		SingletonRepository.getNPCList().add(npc);
		try {
			NavigationGoal first = TrailNavigationTargets.targets(player).get(0);
			npc.setPosition(6, 5);
			NavigationGoal moved = TrailNavigationTargets.targets(player).get(0);
			assertEquals(first.identity, moved.identity);
			assertEquals("npc:Julius", moved.identity);
			assertEquals(6, moved.x);
		} finally {
			SingletonRepository.getNPCList().remove("Julius");
		}
	}

	@Test
	public void keepTracksUseAuthoredTileAndRemoveRecordedClue() {
		Player player = PlayerTestHelper.createPlayer("compass_keep");
		player.setQuest(Step.MOUNTAIN_RETURN.slot, "done");
		player.setQuest(Step.KEEP_TRAIL.slot, "clues;0");
		List<NavigationGoal> goals = TrailNavigationTargets.targets(player);
		assertTrue(
				goals.stream()
						.anyMatch(g -> g.x == 13 && g.y == 122 && AdosKeepProgress.OUTSIDE.equals(g.zone)));
		player.setQuest(Step.KEEP_TRAIL.slot, "clues;1");
		goals = TrailNavigationTargets.targets(player);
		assertFalse(goals.stream().anyMatch(g -> g.x == 13 && g.y == 122));
		assertEquals(1, goals.size());
	}

	@Test
	public void unacceptedRejectedAndCompletedQuestsDoNotNavigate() {
		Player player = PlayerTestHelper.createPlayer("compass_inactive");
		assertTrue(TrailNavigationTargets.targets(player).isEmpty());
		player.setQuest(Step.DELIVERY.slot, "rejected");
		assertTrue(TrailNavigationTargets.targets(player).isEmpty());
		player.setQuest(Step.DELIVERY.slot, "done");
		assertTrue(TrailNavigationTargets.targets(player).isEmpty());
	}

	@Test
	public void coastClueProgressRemainsPrivateToEachPlayer() {
		Player first = PlayerTestHelper.createPlayer("compass_coast1");
		Player second = PlayerTestHelper.createPlayer("compass_coast2");
		for (Player player : new Player[] {first, second}) {
			player.setQuest(Step.WARSAW_TRUCE.slot, "done");
			player.setQuest(Step.COAST_WRECK.slot, "traces;0");
		}
		first.setQuest(Step.COAST_WRECK.slot, "traces;1");
		assertEquals(1, TrailNavigationTargets.targets(first).size());
		assertEquals(2, TrailNavigationTargets.targets(second).size());
	}
}
