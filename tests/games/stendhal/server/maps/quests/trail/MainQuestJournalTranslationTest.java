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

import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

import org.junit.BeforeClass;
import org.junit.Test;

import games.stendhal.common.Translation;
import games.stendhal.server.core.rule.quest.StarterQuestLine;
import games.stendhal.server.entity.player.Player;
import games.stendhal.server.maps.MockStendlRPWorld;
import games.stendhal.server.maps.quests.trail.TrailQuestLine.Step;
import utilities.PlayerTestHelper;

/** Coverage follows the actual story metadata and read-only journal builders. */
public class MainQuestJournalTranslationTest {

	@BeforeClass
	public static void setUpClasses() {
		MockStendlRPWorld.get();
		PlayerTestHelper.generatePlayerRPClasses();
	}

	@Test
	public void everyStoryTitleChapterDescriptionAndStartHintHasEnglishText() throws Exception {
		Set<String> text = new LinkedHashSet<>();
		text.add(StarterQuestLine.CHAPTER);
		text.addAll(Arrays.asList(StarterQuestLine.PIETREK, StarterQuestLine.ADAS,
				StarterQuestLine.FRYDERYK, StarterQuestLine.STASEK));
		for (Step step : Step.values()) {
			text.addAll(Arrays.asList(step.title, step.chapter, step.description, step.hint));
			if (step.minimumLevel > 0) {
				text.add(Character.toLowerCase(step.hint.charAt(0)) + step.hint.substring(1));
			}
		}
		assertEnglishCoverage("metadata", text);
	}

	@Test
	public void acceptedCompletedAndPartiallyFinishedStagesHaveTranslatedJournalEntries() throws Exception {
		Player player = PlayerTestHelper.createPlayer("journal-translation");
		player.setLevel(600);
		for (String slot : Arrays.asList("meet_pietrek", "pomoc_adasiowi", "scythe_fryderyk", "wegiel_na_opal")) {
			player.setQuest(slot, "done");
		}
		for (Step step : Step.values()) player.setQuest(step.slot, "done");
		Set<String> text = new LinkedHashSet<>();
		Set<String> states = journalStates();
		for (Step step : Step.values()) {
			for (String state : states) {
				for (int progress : new int[] {0, 1, 2}) {
					String questState = state + ";" + progress + ";" + progress + ";0";
					player.setQuest(step.slot, questState);
					if (!"done".equals(state)) text.add(TrailQuestLine.objective(player, step.slot));
					text.addAll(TrailQuestLine.history(player, step));
					assertEquals("Reading a journal must preserve its quest state", questState, player.getQuest(step.slot));
				}
			}
			player.setQuest(step.slot, "done");
		}
		assertEnglishCoverage("stages", text);
	}

	@Test
	public void unacceptedAndLevelGatedHintsTranslateWithoutAcceptingTheQuest() {
		Player player = PlayerTestHelper.createPlayer("journal-level-gates");
		player.setQuest("wegiel_na_opal", "done");
		for (Step step : Step.values()) {
			String source = TrailQuestLine.objective(player, step.slot);
			String expected = step.minimumLevel > 0
					? "Reach level " + step.minimumLevel + ". Then "
							+ Translation.getText("en", Character.toLowerCase(step.hint.charAt(0)) + step.hint.substring(1))
					: Translation.getText("en", step.hint) + " To accept the quest, reply: tak.";
			assertEquals(step.slot, expected, Translation.getText("en", source));
			assertFalse("Reading an offered quest must not accept it", player.hasQuest(step.slot));
			player.setQuest(step.slot, "done");
		}
	}

	@Test
	public void nestedCountersAndOneRemainingWitnessTranslateCompletely() {
		assertEquals("Current objective: Collect coal for Stasek: 12/50. Then return to his shop in Zakopane C.",
				Translation.getText("en", "Aktualny cel: Zbierz węgiel dla Staska: 12/50. Następnie wróć do jego sklepu w Zakopanem C."));
		assertEquals("Show the notes to Jagna at the tavern in Zakopane NE. Ask about the evidence.",
				Translation.getText("en", "Pokaż zapiski Jagnie w karczmie w Zakopanem NE. Zapytaj o dowody."));
		assertEquals("Show the notes to Stasek at his shop in Zakopane C and Jagna at the tavern in Zakopane NE. Ask about the evidence.",
				Translation.getText("en", "Pokaż zapiski Staskowi w sklepie w Zakopanem C oraz Jagnie w karczmie w Zakopanem NE. Zapytaj o dowody."));
	}

	@Test
	public void composedChapterAndObjectiveTranslateWithoutChangingIdentifiers() {
		String objective = StarterQuestLine.PIETREK;
		assertEquals("Current objective: Talk to Pietrek in the heroes' cottage in southern Zakopane.",
				Translation.getText("en", "Aktualny cel: " + objective));
		assertEquals("meet_pietrek", Translation.getText("en", "meet_pietrek"));
		assertEquals("start;1;2;0", Translation.getText("en", "start;1;2;0"));
		assertEquals("Aktualny cel: " + objective, Translation.getText("pl", "Aktualny cel: " + objective));
		String chapter = "Rozdział: " + Step.KEEP_TRAIL.chapter + ". " + Step.KEEP_TRAIL.description;
		assertEquals("Chapter: The Old Keep. " + Translation.getText("en", Step.KEEP_TRAIL.description),
				Translation.getText("en", chapter));
		String invitation = Step.DELIVERY.hint + " Aby podjąć zadanie, odpowiedz: tak.";
		assertEquals(Translation.getText("en", Step.DELIVERY.hint) + " To accept the quest, reply: tak.",
				Translation.getText("en", invitation));
	}

	private static Set<String> journalStates() throws Exception {
		Set<String> states = new LinkedHashSet<>(Arrays.asList("start", "rejected", "done"));
		Pattern equality = Pattern.compile("\"([a-z_]+)\"\\.equals\\((?:state|stage)\\)");
		List<Path> sources = new ArrayList<>();
		Path sourceRoot = Paths.get(System.getProperty("journal.source.root", "."));
		try (java.util.stream.Stream<Path> paths = Files.list(sourceRoot.resolve("src/games/stendhal/server/maps/quests/trail"))) {
			paths.filter(path -> path.getFileName().toString().endsWith("Progress.java")
					|| path.getFileName().toString().equals("TrailQuestLine.java")).forEach(sources::add);
		}
		for (Path source : sources) {
			Matcher matcher = equality.matcher(new String(Files.readAllBytes(source), StandardCharsets.UTF_8));
			while (matcher.find()) states.add(matcher.group(1));
		}
		for (Step step : Step.values()) states.add(step.initial.split(";")[0]);
		return states;
	}

	private static void assertEnglishCoverage(String group, Set<String> sources) throws Exception {
		List<String> missing = new ArrayList<>();
		for (String source : sources) {
			if (source != null && !source.trim().isEmpty() && source.equals(Translation.getText("en", source))) missing.add(source);
		}
		String audit = System.getProperty("journal.translation.audit");
		if (audit != null) Files.write(Paths.get(audit + "-" + group + ".txt"), missing, StandardCharsets.UTF_8);
		assertTrue(group + ": missing English journal entries (" + missing.size() + "): "
				+ missing.subList(0, Math.min(5, missing.size())), missing.isEmpty());
	}
}
