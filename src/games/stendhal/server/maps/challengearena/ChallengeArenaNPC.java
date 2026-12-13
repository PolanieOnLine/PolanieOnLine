/***************************************************************************
 *                   (C) Copyright 2026 - PolanieOnLine                   *
 ***************************************************************************/
package games.stendhal.server.maps.challengearena;

import java.time.LocalDate;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;

import games.stendhal.common.Direction;
import games.stendhal.server.core.engine.StendhalRPZone;
import games.stendhal.server.entity.npc.ConversationPhrases;
import games.stendhal.server.entity.npc.ConversationStates;
import games.stendhal.server.entity.npc.SpeakerNPC;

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
						: "Witaj wojowniku. Zapytaj o #arenę lub powiedz #tydzień, aby poznać specjalne wyzwanie."));
				add(ConversationStates.ANY, Arrays.asList("odbierz nagrody", "odbierz nagrodę", "claim rewards",
						"recoger recompensas"), null, ConversationStates.ATTENDING, null,
						(player, sentence, raiser) -> raiser.say(ChallengeArenaPendingRewards.claim(player)));
				addJob("Prowadzę Arenę Wyzwań w Tarnowie.");
				addHelp("Powiedz #arena aby wybrać stawkę. Po wybraniu próby powiedz #wejście albo #tak. Każdy walczy na własnej arenie, bez kolejki i pomocy innych graczy. O osiągnięcia zapytaj mówiąc #wyniki. Aby się poddać podczas walki, użyj południowej bramy. Wpisowe wtedy przepada. Po zwycięstwie masz 60 sekund na łupy; bramą możesz wrócić wcześniej bez utraty nagrody.");
				addGoodbye("Wróć gdy będziesz gotowy na kolejną walkę.");

				add(ConversationStates.ANY,
						Arrays.asList("arena", "arenę", "wyzwania"),
						null, ConversationStates.QUESTION_1,
						arenaOffer(),
						null);

				add(ConversationStates.ANY,
						Arrays.asList("tydzień", "tydzien", "wyzwanie tygodnia", "week", "weekly challenge",
								"semana", "desafío semanal"),
						null, ConversationStates.QUESTION_3, null, (player, sentence, raiser) -> {
							final LocalDate week = ChallengeArenaWeekly.weekAt(System.currentTimeMillis());
							player.setQuest(SelectChallengeArenaTierAction.SELECTION_SLOT, "");
							raiser.say(ChallengeArenaWeekly.forWeek(week).description()
									+ " Wybierz poziom: #próba, #potyczka, #łowca, #weteran, #czempion albo #legenda.");
						});

				add(ConversationStates.ANY,
						Arrays.asList("wyniki", "wynik", "rekord"),
						null, ConversationStates.ATTENDING, null,
						new ShowChallengeArenaStatsAction());

				addTier(Arrays.asList("próba", "proba", "50k"),
						ChallengeArenaTier.TRIAL);
				addTier(Arrays.asList("potyczka", "125k"),
						ChallengeArenaTier.SKIRMISH);
				addTier(Arrays.asList("łowca", "lowca", "250k"),
						ChallengeArenaTier.HUNTER);
				addTier(Arrays.asList("weteran", "500k"),
						ChallengeArenaTier.VETERAN);
				addTier(Arrays.asList("czempion", "1m25"),
						ChallengeArenaTier.CHAMPION);
				addTier(Arrays.asList("legenda", "2m5"),
						ChallengeArenaTier.LEGEND);

				for (final ConversationStates confirmation : Arrays.asList(
						ConversationStates.QUESTION_2, ConversationStates.QUESTION_4)) {
					add(confirmation, Arrays.asList("wejście", "wejscie", "wchodzę", "wchodze",
							"wejście na arenę", "wejscie na arene"), null, confirmation, null,
							new StartSelectedChallengeArenaAction());
					add(confirmation, ConversationPhrases.YES_MESSAGES, null, confirmation, null,
							new StartSelectedChallengeArenaAction());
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
						"rezygnuję", "wyjdź");
			}

			private void addTier(final List<String> triggers,
					final ChallengeArenaTier tier) {
				final List<String> options = new ArrayList<>(triggers);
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
				+ " sztuk złota. Większa stawka oznacza więcej silniejszych przeciwników oraz trudniejsze fale.";
	}
}
