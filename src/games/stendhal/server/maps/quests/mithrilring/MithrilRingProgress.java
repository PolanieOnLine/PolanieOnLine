/* Copyright (C) 2026 - PolanieOnLine; GPL version 2 or later. */
package games.stendhal.server.maps.quests.mithrilring;

import java.util.ArrayList;
import java.util.List;
import games.stendhal.server.core.engine.SingletonRepository;
import games.stendhal.server.core.rule.rarity.ItemCreationContext;
import games.stendhal.server.entity.item.Item;
import games.stendhal.server.entity.player.Player;

/** Durable knowledge is separate from possession of replaceable documents. */
public final class MithrilRingProgress {
	private static final int WORKSHOP_WON = 16;
	private static final String[] TRIAL = {"heat", "shape", "quench", "stamp"};
	private static final String[] PAGE_LABELS = {"Karta kształtu", "Karta stopu", "Karta hartowania", "Karta znaku mistrza"};

	private MithrilRingProgress() { }

	public static String phase(Player p) {
		return p.hasQuest(MithrilRingInfo.SLOT) ? p.getQuest(MithrilRingInfo.SLOT, 0) : "";
	}
	public static boolean isActive(Player p) {
		String phase = phase(p);
		return p.getLevel() >= MithrilRingInfo.MIN_LEVEL && ("pages".equals(phase)
				|| "scheme".equals(phase) || "practice".equals(phase) || "ready".equals(phase));
	}
	private static int number(Player p, int index) {
		try { return Integer.parseInt(p.getQuest(MithrilRingInfo.SLOT, index)); }
		catch (NumberFormatException exception) { return 0; }
	}
	private static int mask(Player p) { return number(p, 1) & 31; }
	private static void save(Player p, String phase, int mask, int trial) {
		p.setQuest(MithrilRingInfo.SLOT, phase + ";" + mask + ";" + trial);
	}
	public static boolean hasPage(Player p, int page) {
		return page >= 0 && page < 4 && (mask(p) & (1 << page)) != 0;
	}
	public static String start(Player p) {
		if ("done".equals(phase(p))) return "Księga jest już odtworzona, a pierścień należy do ciebie. Drugiego nie wykonamy.";
		if (p.getLevel() < MithrilRingInfo.MIN_LEVEL) return "W krasnoludzkiej kopalni jest niebezpiecznie. Wróć po osiągnięciu 150. poziomu.";
		if (!isActive(p)) save(p, "pages", 0, 0);
		return "To pusta oprawa krasnoludzkiej księgi. Brakuje kart o kształcie obrączki, składzie stopu, hartowaniu i znaku mistrza. "
				+ "Mieczysław w muzeum w Gdańsku ma kartę kształtu, a Czarnoksiężnik w wieży w Zakopanem może odczytać kartę stopu. "
				+ "Możesz odwiedzić ich w dowolnej kolejności. Zapytaj każdego o #'karty mithrilu'.";
	}
	public static String selectCast(Player p, int cast) {
		if (!isActive(p) || !"pages".equals(phase(p))) return inactive();
		if (hasPage(p, 0)) return recoverPage(p, 0);
		if (cast != 1) return "Spójrz jeszcze raz: dwa rowki po wewnętrznej stronie i żadnego kamienia. Spróbuj wybrać inny odlew.";
		return earnPage(p, 0) + " Odrys jest na odwrocie karty. Ten sam znak znajdziesz na drzwiach dawnego warsztatu "
				+ "na drugim poziomie krasnoludzkiej kopalni pod Orril, obok schodów do kuźni Hogarta.";
	}
	public static String revealAlloy(Player p) {
		if (!isActive(p) || !"pages".equals(phase(p))) return inactive();
		if (hasPage(p, 1)) return recoverPage(p, 1);
		if (!p.isSubmittableEquipped("węgiel drzewny", 1) || !p.isSubmittableEquipped("butelka", 1))
			return "Do odczytania karty przy palenisku potrzebuję jednej sztuki węgla drzewnego i jednej pustej butelki. Nie przynoś butelki z wodą.";
		p.dropSubmittable("węgiel drzewny", 1);
		p.dropSubmittable("butelka", 1);
		return "Pocierasz kartę węglem i zbierasz do butelki odrobinę sadzy. Płomień przy palenisku zmienia kolor na błękitny. "
				+ "Wyblakłe litery stają się czytelne. Nie trzeba się spieszyć. " + earnPage(p, 1)
				+ " Pieczęć mistrza to otwarty krąg z trzema promieniami. Zachowaj tę wskazówkę dla Wincentego.";
	}
	public static boolean canEnterWorkshop(Player p) { return isActive(p) && hasPage(p, 0); }
	public static void markWorkshopVictory(Player p) {
		if (canEnterWorkshop(p) && "pages".equals(phase(p))) save(p, phase(p), mask(p) | WORKSHOP_WON, practiceIndex(p));
	}
	public static String collectWorkshopSpoils(Player p) {
		if (!isActive(p) || !"pages".equals(phase(p))) return inactive();
		if ((mask(p) & WORKSHOP_WON) == 0) return "Skrzynia pozostaje zamknięta. Pomóż w pokonaniu strażnika i odetnij dopływ powietrza z miecha.";
		return earnPage(p, 2) + " Dociskasz miękki wosk do pieczęci w skrzyni. Odcisk zachowujesz na odwrocie karty. "
				+ "Zanieś go Wincentemu w Wieliczce. Do rozpoznania stempla przyda się też wskazówka Czarnoksiężnika.";
	}
	public static String selectStamp(Player p, int stamp) {
		if (!isActive(p) || !"pages".equals(phase(p))) return inactive();
		if (hasPage(p, 3)) return recoverPage(p, 3);
		if (!hasPage(p, 1) || !hasPage(p, 2)) return "Potrzebuję wskazówki Czarnoksiężnika i odcisku pieczęci ze skrzyni w dawnym warsztacie. Wtedy rozpoznamy rękę mistrza.";
		if (stamp != 2) return "Ten stempel nie pasuje. Porównaj odcisk z kartą stopu: krąg jest otwarty i ma trzy promienie. Możesz spróbować ponownie.";
		return "Wincenty tłoczy na czystej karcie znak dawnego mistrza. " + earnPage(p, 3)
				+ " Masz już cztery karty. Wróć do Amileusza i poproś o #'złożenie schematu'.";
	}
	private static String earnPage(Player p, int page) {
		save(p, phase(p), mask(p) | (1 << page), practiceIndex(p));
		return recoverPage(p, page);
	}
	public static String recoverPage(Player p, int page) {
		if (!isActive(p) || !"pages".equals(phase(p)) || !hasPage(p, page)) return inactive();
		String name = MithrilRingInfo.PAGES[page];
		if (p.isEquipped(name)) return "Masz już tę kartę przy sobie. Gdyby zginęła, odtworzę ją bez powtarzania próby.";
		if (!p.equip("bag", document(p, name))) return "Karta czeka na ciebie. Zwolnij miejsce w plecaku i ponownie zapytaj o #'karty mithrilu'.";
		return "Otrzymujesz kartę krasnoludzkiej księgi. Jest przypisana do twojej postaci.";
	}
	private static Item document(Player p, String name) {
		Item item = SingletonRepository.getEntityManager().getItem(name, ItemCreationContext.quest());
		item.setBoundTo(p.getName());
		return item;
	}
	public static String assemble(Player p) {
		if (!isActive(p)) return inactive();
		if (!"pages".equals(phase(p))) {
			if (!p.isEquipped(MithrilRingInfo.SCHEME) && !p.equip("bag", document(p, MithrilRingInfo.SCHEME)))
				return "Odtworzony schemat czeka u mnie. Zwolnij miejsce w plecaku i poproś o #'złożenie schematu'.";
			return smithDirections();
		}
		if ((mask(p) & 15) != 15) return "Do złożenia schematu potrzebuję czterech kart: kształtu, stopu, hartowania i znaku mistrza. Dziennik przypomni ci, gdzie ich szukać.";
		boolean pageInBag = false;
		for (String name : MithrilRingInfo.PAGES) {
			if (!p.isEquipped(name)) return "Przynieś wszystkie cztery karty. Zgubioną kartę odtworzy ten, od kogo ją otrzymujesz.";
			for (marauroa.common.game.RPObject object : p.getSlot("bag"))
				if (object instanceof Item && name.equals(((Item) object).getName())) pageInBag = true;
		}
		if (!pageInBag && p.getSlot("bag").isFull())
			return "Zwolnij jedno miejsce w głównym plecaku na złożony schemat. Karty na razie zostają u ciebie.";
		Item scheme = document(p, MithrilRingInfo.SCHEME);
		for (String name : MithrilRingInfo.PAGES) p.drop(name);
		p.equip("bag", scheme);
		save(p, "scheme", mask(p), 0);
		return "Amileusz składa cztery karty i osadza je w oprawie księgi. Otrzymujesz pełny schemat. " + smithDirections();
	}
	public static String smithDirections() {
		return "Zanieś schemat Wincentemu w kuźni w Wieliczce. Na właściwy pierścień potrzebuje jednej sztabki mithrilu, pięciu sztuk węgla drzewnego "
				+ "i 100000 monet za robotę. Zapytaj o #'próbę kowalską'. Złoty pierścień może posłużyć jako wzór rozmiaru, "
				+ "ale nie jest wymagany ani zużywany. Zamiast niego Wincenty użyje swojego trzpienia.";
	}
	public static String beginPractice(Player p) {
		if (!isActive(p) || "pages".equals(phase(p))) return "Najpierw odtwórz z Amileuszem pełny schemat. Potem przyjdź do kuźni w Wieliczce.";
		if ("ready".equals(phase(p))) return claimRing(p);
		if (!p.isEquipped(MithrilRingInfo.SCHEME)) return "Brakuje schematu. Amileusz odtworzy go, gdy poprosisz o #'złożenie schematu'.";
		if (!"practice".equals(phase(p))) save(p, "practice", mask(p), 0);
		return "Wincenty podaje ci tanią próbną obrączkę. Najpierw #'rozgrzej obrączkę', potem #'uformuj obrączkę', "
				+ "następnie #'zahartuj obrączkę' i na końcu #'odciśnij znak'. Kieruj się schematem. "
				+ "Pomyłka zniszczy tylko próbną obrączkę. Mithril, węgiel i opłatę pobiorę dopiero po udanej próbie i twoim potwierdzeniu.";
	}
	public static int practiceIndex(Player p) { return Math.max(0, Math.min(4, number(p, 2))); }
	private static String practiceHint(Player p) {
		switch (practiceIndex(p)) {
		case 0: return "Pracę trzeba zacząć od rozgrzania obrączki.";
		case 1: return "Po rozgrzaniu obrączkę trzeba uformować.";
		case 2: return "Po uformowaniu obrączkę trzeba zahartować.";
		default: return "Po hartowaniu trzeba odcisnąć znak mistrza.";
		}
	}
	public static String practiceStep(Player p, String step) {
		if (!isActive(p) || !"practice".equals(phase(p))) return "Poproś Wincentego o #'próbę kowalską'. Nie zaczynaj pracy bez jego wskazówek.";
		if (!p.isEquipped(MithrilRingInfo.SCHEME)) return "Nie masz schematu. Odtwórz go u Amileusza, zanim wrócisz do próbnej obrączki.";
		int index = practiceIndex(p);
		if (index == 4) return "Próbna obrączka jest gotowa. Jeśli chcesz wykonać właściwy pierścień, powiedz #'wykuj z mithrilu'.";
		if (!TRIAL[index].equals(step)) {
			String hint = practiceHint(p);
			save(p, "practice", mask(p), 0);
			return "Ten krok jest wykonany w złej kolejności. " + hint
					+ " Wincenty daje ci nową próbną obrączkę. Nie tracisz żadnych materiałów. Zacznij od #'rozgrzej obrączkę'.";
		}
		save(p, "practice", mask(p), index + 1);
		switch (index) {
		case 0: return "Próbna obrączka rozgrzewa się równomiernie. Teraz powiedz #'uformuj obrączkę'.";
		case 1: return "Formujesz obrączkę na trzpieniu. Rozmiar jest dobry. Teraz powiedz #'zahartuj obrączkę'.";
		case 2: return "Hartujesz obrączkę zgodnie z kartą z warsztatu. Teraz powiedz #'odciśnij znak'.";
		default: return "Znak mistrza jest wyraźny, a próbna obrączka zachowuje kształt. Próba się udała. "
				+ "Przynieś właściwe materiały i potwierdź zamówienie słowami #'wykuj z mithrilu'.";
		}
	}
	public static String forge(Player p) {
		synchronized (p) {
			if ("ready".equals(phase(p))) return claimRing(p);
			if (!isActive(p) || !"practice".equals(phase(p)) || practiceIndex(p) != 4)
				return "Najpierw ukończ próbę kowalską. Właściwego mithrilu nie używamy do ćwiczeń.";
			if (!p.isEquipped(MithrilRingInfo.SCHEME)) return "Przynieś schemat od Amileusza. Bez niego nie rozpocznę wykucia.";
			if (!p.isSubmittableEquipped("sztabka mithrilu", 1) || !p.isSubmittableEquipped("węgiel drzewny", MithrilRingInfo.CHARCOAL)
					|| !p.isSubmittableEquipped("money", MithrilRingInfo.FEE)) return smithDirections();
			p.dropSubmittable("sztabka mithrilu", 1);
			p.dropSubmittable("węgiel drzewny", MithrilRingInfo.CHARCOAL);
			p.dropSubmittable("money", MithrilRingInfo.FEE);
			save(p, "ready", mask(p), 4);
			return claimRing(p);
		}
	}
	public static String claimRing(Player p) {
		synchronized (p) {
			if (!isActive(p) || !"ready".equals(phase(p))) return "Nie czeka tu na ciebie drugi pierścień. Jedna odtworzona księga wystarczy na jedno zamówienie.";
			// Check before creating the affix roll. No ground fallback for this reward.
			if (p.getSlot("bag").isFull())
				return "Twój epicki pierścień jest gotowy i czeka u Wincentego. Zwolnij miejsce w plecaku i powiedz #'odbierz mithril'. Materiały i opłata są już rozliczone.";
			Item ring = SingletonRepository.getEntityManager().getItem(MithrilRingInfo.RING, ItemCreationContext.questReward());
			ring.setBoundTo(p.getName());
			if (!p.equip("bag", ring)) return "Pierścień czeka u Wincentego. Zwolnij miejsce w plecaku i powiedz #'odbierz mithril'.";
			p.drop(MithrilRingInfo.SCHEME);
			p.setQuest(MithrilRingInfo.SLOT, "done");
			return "Wincenty podaje ci pierścień z mithrilu o epickiej rzadkości. Jest przypisany do twojej postaci. Odtworzona księga wraca na półkę w kuźni.";
		}
	}
	private static String inactive() {
		return "O krasnoludzką księgę zapytaj Amileusza w Krakowie. Powiedz mu #'księga mithrilu'.";
	}
	public static List<String> history(Player p) {
		List<String> r = new ArrayList<String>();
		if (phase(p).isEmpty()) return r;
		if ("done".equals(phase(p))) {
			r.add("Odtworzona krasnoludzka księga pozwoliła Wincentemu wykuć dla mnie epicki pierścień z mithrilu. Nagroda odebrana.");
			return r;
		}
		r.add("Amileusz w Krakowie odnalazł pustą oprawę krasnoludzkiej księgi. Cztery karty opisują kształt obrączki, stop, hartowanie i znak mistrza.");
		for (int i = 0; i < 4; i++) {
			String status = !hasPage(p, i) ? ": do odnalezienia."
					: "pages".equals(phase(p)) && !p.isEquipped(MithrilRingInfo.PAGES[i])
							? ": zdobyta, czeka na odbiór lub odtworzenie." : ": zdobyta.";
			r.add(PAGE_LABELS[i] + status);
		}
		if ("pages".equals(phase(p))) {
			if (!hasPage(p, 0)) r.add("Mieczysław w muzeum w Gdańsku pomoże dobrać odlew. Wskazówka: dwa rowki po wewnętrznej stronie, żadnego kamienia. Zapytaj o karty mithrilu.");
			if (!hasPage(p, 1)) r.add("Czarnoksiężnik na trzecim piętrze wieży w Zakopanem odsłoni tekst przy palenisku. Przygotuj jedną sztukę węgla drzewnego i pustą butelkę. Zapytaj o karty mithrilu. Kolejność tych dwóch wizyt jest dowolna.");
			if (hasPage(p, 0) && !hasPage(p, 2)) r.add((mask(p) & WORKSHOP_WON) != 0
					? "Strażnik warsztatu pokonany. Moja karta hartowania i odcisk pieczęci czekają w skrzyni, także po powrocie do kopalni."
					: "Odrys na odwrocie karty kształtu wskazuje drzwi dawnego warsztatu na drugim poziomie krasnoludzkiej kopalni pod Orril, obok schodów do Hogarta. Po rozbiciu osłony strażnik cofnie się pod miech. Trzeba odciąć powietrze, żeby osłona nie wróciła. Można poprosić innych o pomoc.");
			if (hasPage(p, 2)) r.add("Odcisk ze skrzyni zachowany na odwrocie karty hartowania. Pieczęć trzeba porównać ze wskazówką maga: otwarty krąg z trzema promieniami. Wincenty w kuźni w Wieliczce ma trzy stemple.");
			if ((mask(p) & 15) == 15) r.add("Zanieś cztery karty Amileuszowi. Powiedz: złożenie schematu.");
			r.add("Zgubioną kartę odtworzy jej poprzedni opiekun bez powtarzania próby. Przed odbiorem zwolnij miejsce w plecaku.");
		} else if ("ready".equals(phase(p))) {
			r.add("Wincenty wykuł epicki pierścień. Materiały i 100000 monet są już pobrane. Zwolnij miejsce w plecaku i powiedz: odbierz mithril.");
		} else {
			r.add(smithDirections());
			if ("practice".equals(phase(p))) r.add(practiceIndex(p) == 4
					? "Próba kowalska udana. Potwierdź wykucie właściwego pierścienia: wykuj z mithrilu."
					: "Próbna obrączka: najpierw rozgrzanie, potem formowanie, hartowanie i odciśnięcie znaku. Błąd nie zużywa materiałów; można zacząć ponownie.");
			if ("practice".equals(phase(p)) && practiceIndex(p) < 4) r.add(practiceHint(p));
			r.add("Zgubiony schemat odtworzy Amileusz. Poproś o złożenie schematu.");
		}
		return r;
	}
}
