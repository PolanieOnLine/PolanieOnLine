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

/**
 * Follow the false delivery's payment to Semos without requiring Dagobert's
 * side quest.
 */
public final class LetterFromZakopaneQuest extends TrailQuest {
	private static final String OFFER = "Wojtek przysłał cię z tym listem? Pokaż... "
			+ "O dostawie nic nie słyszałem, ale jeśli ktoś za nią zapłacił, Dagobert będzie miał zapis w banku. "
			+ "Sprawdzisz to u niego?";

	public LetterFromZakopaneQuest() {
		super(TrailQuestLine.Step.SEMOS_LETTER);
	}

	@Override
	protected void addDialogs() {
		offer("Weź ten #'list' do banku w Semos. Dagobert sprawdzi #'kwit' za transport z Zakopanego. "
				+ "Jeśli wpłacono zaliczkę, będzie wiedział, kiedy i na czyje nazwisko. Wróć, gdy się czegoś dowiesz.");
		reply("Lieutenant Drilenun", (player, sentence, speaker) -> {
			if (player.isQuestInState(step.slot, "checked"))
				complete(player, speaker, "checked");
			else
				request(player, speaker, OFFER);
		}, "list", "list z Zakopanego", "listem");
		reply("Dagobert", (player, sentence, speaker) -> {
			if (player.isQuestInState(step.slot, "bank")) {
				speaker.say(
						"Transport z Zakopanego? Ktoś rzeczywiście zostawił na niego zaliczkę. "
								+ "Księga leży przy mojej ladzie, możesz zajrzeć. Dziwna rzecz: zamiast nazwiska wpisano tam jakiś znak. "
								+ "Może tobie coś powie.");
			} else
				remind(player, speaker);
		}, "kwit", "zaliczka");
	}

	@Override
	protected String completedText() {
		return "Czyli pieniądze już czekają. Poproszę Dagoberta, żeby na razie ich nikomu nie wypłacał. "
				+ "Zanim zatrzymamy odbiorcę, trzeba wiedzieć, kogo szukać. "
				+ "Zapytaj Dagoberta o #'trzy kółka'. Może już kiedyś widział ten znak.";
	}
}
