/* Copyright (C) 2026 - PolanieOnLine; GPL version 2 or later. */
package games.stendhal.server.maps.quests.mithrilring;

/** The museum and mage leads are intentionally independent. */
final class SearchingSchemes {
	void addToWorld() {
		MithrilRingDialogue.reply(MithrilRingInfo.NPC, "księga mithrilu", player -> {
			if ("done".equals(MithrilRingProgress.phase(player))) return MithrilRingProgress.start(player);
			if (MithrilRingProgress.isActive(player))
				return "pages".equals(MithrilRingProgress.phase(player)) ? MithrilRingProgress.start(player) : MithrilRingProgress.assemble(player);
			return "Mam pustą oprawę krasnoludzkiej księgi. Jej cztery karty opisują dawny sposób wykuwania pierścienia z mithrilu. "
					+ "To osobna wyprawa, do której potrzeba 150. poziomu. Jeśli chcesz odtworzyć księgę, powiedz #'odtworzę księgę'.";
		});
		MithrilRingDialogue.reply(MithrilRingInfo.NPC, "odtworzę księgę", MithrilRingProgress::start);
		MithrilRingDialogue.reply(MithrilRingInfo.FIRST_SCHEME_NPC, "karty mithrilu", player -> {
			if (!MithrilRingProgress.isActive(player)) return "Amileusz w Krakowie szuka kart krasnoludzkiej księgi. Najpierw porozmawiaj z nim o księdze mithrilu.";
			if (MithrilRingProgress.hasPage(player, 0)) return MithrilRingProgress.recoverPage(player, 0);
			return "W gablocie są trzy odlewy: #'odlew z kamieniem', #'odlew z rowkami' i #'gładki odlew'. "
					+ "Na karcie zapisano: dwa rowki po wewnętrznej stronie, żadnego kamienia. Który wybierasz? Pomyłka niczego nie zniszczy.";
		});
		MithrilRingDialogue.reply(MithrilRingInfo.FIRST_SCHEME_NPC, "odlew z kamieniem", p -> MithrilRingProgress.selectCast(p, 0));
		MithrilRingDialogue.reply(MithrilRingInfo.FIRST_SCHEME_NPC, "odlew z rowkami", p -> MithrilRingProgress.selectCast(p, 1));
		MithrilRingDialogue.reply(MithrilRingInfo.FIRST_SCHEME_NPC, "gładki odlew", p -> MithrilRingProgress.selectCast(p, 2));
		MithrilRingDialogue.reply(MithrilRingInfo.MAGE, "karty mithrilu", p -> {
			if (MithrilRingProgress.hasPage(p, 1)) return MithrilRingProgress.recoverPage(p, 1);
			return "Pismo na karcie stopu wyblakło. Przy palenisku odsłonimy je węglem, a sadzę zbierzemy do pustej butelki. "
					+ "Przynieś jedną sztukę węgla drzewnego i pustą butelkę, a potem powiedz #'odsłoń kartę' lub użyj paleniska. Zmianę koloru płomienia zobaczysz w palenisku i opisie.";
		});
		MithrilRingDialogue.reply(MithrilRingInfo.MAGE, "odsłoń kartę", MithrilRingHearth::revealAlloy);
	}
}
