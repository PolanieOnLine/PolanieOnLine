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
package games.stendhal.server.maps.challengearena;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;

import games.stendhal.common.Direction;
import games.stendhal.server.core.engine.StendhalRPZone;
import games.stendhal.server.entity.npc.ConversationPhrases;
import games.stendhal.server.entity.npc.ConversationStates;
import games.stendhal.server.entity.npc.SpeakerNPC;
import games.stendhal.server.maps.challengearena.weekly.WeeklyChallenge;

/** Creates the master of the Challenge Arena in Tarnow. */
public final class ChallengeArenaNPC {
	private ChallengeArenaNPC() {
	}

	public static void create(final StendhalRPZone zone, final int x, final int y) {
		final SpeakerNPC npc = new SpeakerNPC("Mistrz Wyzwań") {
			@Override
			protected void createPath() {
				setPath(null);
			}

			@Override
			protected void createDialog() {
				addGreeting(null, (player, sentence, raiser) -> raiser.say(ChallengeArenaPendingRewards.hasPending(player)
						? "Witaj, wojowniku. Czekają tu na ciebie nagrody z areny. Powiedz #'odbierz nagrody'."
						: "Witaj, wojowniku. Powiedz #arena, jeśli chcesz stanąć do walki, albo #tydzień, jeśli ciekawi cię wyzwanie tygodnia."));
				add(ConversationStates.ANY, Arrays.asList("odbierz nagrody", "odbierz nagrodę", "claim rewards",
						"recoger recompensas"), null, ConversationStates.ATTENDING, null,
						(player, sentence, raiser) -> raiser.say(ChallengeArenaPendingRewards.claim(player)));
				addJob("Prowadzę Arenę Wyzwań w Tarnowie.");
				addHelp("Powiedz #arena, żeby wybrać zwykłą próbę, albo #tydzień, żeby poznać wyzwanie tygodnia. Gdy wybierzesz próbę, powiedz #wejście albo #tak.\n"
						+ "Na arenie walczysz w pojedynkę. Możesz się poddać przy południowej bramie, ale wtedy stracisz wpisowe. Po zwycięstwie masz 60 sekund na zebranie łupów. Bramą możesz wrócić wcześniej bez utraty nagrody.\n"
						+ "Jeśli chcesz jeszcze raz spróbować swoich sił na tym samym poziomie, powiedz #'powtórz ostatnią próbę'. Swoje postępy sprawdzisz, mówiąc #wyniki.");
				addGoodbye("Wróć, gdy zechcesz znów stanąć do walki.");

				add(ConversationStates.ANY,
						Arrays.asList("arena", "arenę", "wyzwania"),
						null, ConversationStates.QUESTION_1,
						arenaOffer(),
						null);

				add(ConversationStates.ANY,
						Arrays.asList("tydzień", "tydzien", "wyzwanie tygodnia", "week", "weekly challenge",
								"semana", "desafío semanal"),
						null, ConversationStates.QUESTION_3, null, (player, sentence, raiser) -> {
							player.setQuest(SelectChallengeArenaTierAction.SELECTION_SLOT, "");
							raiser.say(WeeklyChallenge.current().description()
									+ " Wybierz poziom: #próba, #potyczka, #łowca, #weteran, #czempion albo #legenda.");
						});

				add(ConversationStates.ANY,
						Arrays.asList("wyniki", "wynik", "rekord"),
						null, ConversationStates.ATTENDING, null,
						new ShowChallengeArenaStatsAction());

				addTier(ChallengeArenaTier.TRIAL, "proba", "50k");
				addTier(ChallengeArenaTier.SKIRMISH, "125k");
				addTier(ChallengeArenaTier.HUNTER, "lowca", "250k");
				addTier(ChallengeArenaTier.VETERAN, "500k");
				addTier(ChallengeArenaTier.CHAMPION, "1m25");
				addTier(ChallengeArenaTier.LEGEND, "2m5");

				add(ConversationStates.ANY,
						Arrays.asList("powtórz ostatnią próbę", "powtorz ostatnia probe",
								"repeat last trial", "repetir la última prueba"),
						null, ConversationStates.QUESTION_2, null, SelectChallengeArenaTierAction::repeat);

				final StartSelectedChallengeArenaAction confirmEntry = new StartSelectedChallengeArenaAction();
				for (final ConversationStates confirmation : Arrays.asList(
						ConversationStates.QUESTION_2, ConversationStates.QUESTION_4)) {
					add(confirmation, Arrays.asList("wejście", "wejscie", "wchodzę", "wchodze",
							"wejście na arenę", "wejscie na arene"), null, confirmation, null,
							confirmEntry);
					add(confirmation, ConversationPhrases.YES_MESSAGES, null, confirmation, null,
							confirmEntry);
				}

				add(ConversationStates.ANY,
						Arrays.asList("rezygnuję", "rezygnuje", "poddaję", "poddaje"),
						null, ConversationStates.ATTENDING, null,
						new ForfeitChallengeArenaAction());
				add(ConversationStates.ANY,
						Arrays.asList("wyjdź", "wyjdz", "wyjście", "wyjscie",
								"wychodzę", "wychodze", "opuścić", "opuscic"),
						null, ConversationStates.IDLE, null,
						new LeaveChallengeArenaAction());
				addKnownChatOptions("arena", "tydzień", "próba", "potyczka", "łowca",
						"weteran", "czempion", "legenda", "wyniki", "wejście",
						"rezygnuję", "wyjdź", "powtórz ostatnią próbę");
			}

			private void addTier(final ChallengeArenaTier tier, final String... aliases) {
				final List<String> options = new ArrayList<>();
				options.add(tier.getLabel());
				options.addAll(Arrays.asList(aliases));
				options.add(Integer.toString(tier.getEntryFee()));
				final SelectChallengeArenaTierAction weeklySelection = new SelectChallengeArenaTierAction(tier, true);
				add(ConversationStates.QUESTION_3, options, null,
						ConversationStates.QUESTION_4, null, weeklySelection);
				add(ConversationStates.QUESTION_4, options, null,
						ConversationStates.QUESTION_4, null, weeklySelection);
				add(ConversationStates.ANY, options, null,
						ConversationStates.QUESTION_2, null,
						new SelectChallengeArenaTierAction(tier));
			}
		};

		npc.setEntityClass("barracksbuyernpc");
		npc.setGender("M");
		npc.setPosition(x, y);
		npc.setDirection(Direction.DOWN);
		npc.setDescription("Oto Mistrz Wyzwań prowadzący tarnowską arenę dla najodważniejszych wojowników.");
		npc.initHP(100);
		npc.setPerceptionRange(100);
		zone.add(npc);
	}

	private static String arenaOffer() {
		return "Mam sześć prób. #próba kosztuje " + ChallengeArenaTier.TRIAL.getEntryFee()
				+ " sztuk złota. #potyczka kosztuje " + ChallengeArenaTier.SKIRMISH.getEntryFee()
				+ " sztuk złota. #łowca kosztuje " + ChallengeArenaTier.HUNTER.getEntryFee()
				+ " sztuk złota. #weteran kosztuje " + ChallengeArenaTier.VETERAN.getEntryFee()
				+ " sztuk złota. #czempion kosztuje " + ChallengeArenaTier.CHAMPION.getEntryFee()
				+ " sztuk złota. #legenda kosztuje " + ChallengeArenaTier.LEGEND.getEntryFee()
				+ " sztuk złota. Im wyższe wpisowe, tym więcej wrogów czeka na ciebie w kolejnych falach. Będą też silniejsi.";
	}
}
