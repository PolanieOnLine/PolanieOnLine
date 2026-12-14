package games.stendhal.common;

import static org.junit.Assert.*;

import org.junit.Test;

public class NpcServiceTranslationTest {
	@Test public void equipmentAndInteractionErrorsTranslate() {
		check("Nie posiadasz zbyt wiele zwoi do zapisania.", "You do not have enough scrolls to mark.");
		check("Przedmiot jest zbyt daleko.", "The item is too far away.");
		check("Jedzenie jest zbyt daleko.", "The food is too far away.");
		check("Eliksir jest zbyt daleko.", "The potion is too far away.");
		check("Nie możesz zabrać wyposażenia z cudzej skrzyni zadania.",
				"You cannot take equipment from another player's quest chest.");
		check("Twoja oferta została zablokowana. Możesz anulować wymianę jeżeli chcesz coś zmienić.",
				"Your offer is locked. You can cancel the trade if you want to change something.");
		check("Twoja grupa jest w komplecie.", "Your group is full.");
		check("Nie ma tam miejsca.", "There is no room there.");
	}

	@Test public void capturedPlayerAndPetNamesRemainLiteral() {
		check("Ten przedmiot jest chroniony przez miecz", "This item is protected by miecz");
		check("Nie znaleziono jabłko.", "jabłko was not found.");
		check("Nie masz miecz", "You do not have miecz");
		check("jabłko nie jest ignorowany przez Ciebie.", "You are not ignoring jabłko.");
		check("Nie możesz wziąć przedmiotów ze skrzyni w banku miecz.",
				"You cannot take items from miecz's bank chest.");
	}

	@Test public void questRequirementsAndServicesTranslate() {
		check("Ukończ zadanie: ZZQuest (tak)", "Complete the quest: ZZQuest (yes)");
		check("Ukończ zadanie: ZZQuest (nie)", "Complete the quest: ZZQuest (no)");
		check("Pokonaj samodzielnie: ZZCreature (0/1)", "Defeat alone: ZZCreature (0/1)");
		check("Wybierz konkretny przedmiot w otwartym oknie ulepszania.",
				"Choose a specific item in the upgrade window.");
		check("Wróć z przedmiotem potrzebnym do ukończenia zlecenia.",
				"Come back with the item needed to complete the order.");
		check("Najpierw musisz ukończyć wcześniejsze zadania.",
				"You must complete the earlier quests first.");
	}

	@Test public void itemConditionIsTranslatedInsideTheFullDescription() {
		check("ZZDescription Jest nieużywany.", "ZZDescription It is unused.");
		check("ZZDescription Jest bardzo zużyty.", "ZZDescription It is very worn.");
		check("Zapisane miejsce w pierścieniu jest uszkodzone. Kamień stracił ten zapis i trzeba wskazać mu nowe miejsce.",
				"The location saved in the ring is corrupted. The stone has lost this record and needs a new location.");
		check("Portal utworzony przez kamień słabnie, odczuwasz wrażenie potrzeby powrotu do swojego świata!",
				"The portal created by the stone is weakening. You feel the need to return to your own world!");
	}

	private static void check(String source, String expected) {
		assertEquals(source, expected, Translation.getText("en", source));
		assertEquals(source, source, Translation.getText("pl", source));
	}

	@Test public void healerRepairerAndSellerRepliesTranslate() {
		check(new String[][] {
			{"Mogę #wyleczyć poniesione rany w walce.", "I can #heal the wounds you suffered in battle."},
			{"Mogę Ci #naprawić ten przedmiot.", "I can #repair this item for you."},
			{"Dobrze w czym jeszcze mogę pomóc?", "All right, what else can I help you with?"},
			{"Dobrze. W czym jeszcze mogę tobie pomóc?", "All right. What else can I help you with?"}
		});
		assertEquals("ulecz", Translation.getOriginalKeyword("en", "heal"));
	}

	@Test public void outfitWarningsAndCancellationRepliesTranslate() {
		check(new String[][] {
			{"Jesteś pewien? Stracisz swój specjalny strój.", "Are you sure? You will lose your special outfit."},
			{"Ok, jak jeszcze mogę Ci pomóc?", "OK, how else can I help you?"},
			{"Dobrze w czym mogę jeszcze pomóc?", "All right, how else can I help you?"}
		});
	}

	@Test public void sharedConstructionRepliesTranslateAndKeepTopicLinks() {
		check(new String[][] {
			{"Jeszcze raz dziękuję za pomoc. Robimy #progres. Miejmy nadzieję, że skończymy na czas.", "Thank you again for your help. We are making #progress. Let us hope we finish on time."},
			{"Przepraszam, jestem w tej chwili bardzo zajęty, próbując zakończyć ten #projekt na czas. Prosiłbym cię o pomoc, ale wydajesz się być bardzo #niedoświadczony.", "Sorry, I am very busy trying to finish this #project on time. I would ask for your help, but you seem very #inexperienced."},
			{"Dziękuję za pomoc! W tej chwili już nie będę ci przeszkadzać. Sprawdź ponownie jutro.", "Thank you for your help! I will not trouble you any further for now. Check again tomorrow."},
			{"Dzięki twojej pomocy otrzymaliśmy cały potrzebny materiał. W krótkim czasie zakończymy budowę. Sprawdź ponownie wkrótce.", "Thanks to your help, we have received all the materials we need. We will finish construction soon. Check again shortly."},
			{"Och dziękuje. Jakie przedmioty możesz mi dostarczyć?", "Oh, thank you. Which items can you bring me?"},
			{"Dziękuję za pomoc. Ale nie potrzebujemy tego przedmiotu. Czy jest jeszcze coś z listy potrzebnych pozycji, które chciałbyś przynieść?", "Thank you for your help, but we do not need that item. Is there anything else on the list of required items that you would like to bring?"}
		});
		assertEquals("progres", Translation.getOriginalKeyword("en", "progress"));
	}

	private void check(String[][] rows) {
		for (String[] row : rows) {
			check(row[0], row[1]);
		}
	}
}
