/* Copyright (C) 2026 - PolanieOnLine; GPL version 2 or later. */
package games.stendhal.server.maps.quests.mithrilring;

final class MakingScheme {
	void addToWorld() {
		MithrilRingDialogue.reply(MithrilRingInfo.SMITH, "karty mithrilu", p -> {
			if (MithrilRingProgress.hasPage(p, 3)) return MithrilRingProgress.recoverPage(p, 3);
			if (!MithrilRingProgress.hasPage(p, 1) || !MithrilRingProgress.hasPage(p, 2))
				return MithrilRingProgress.selectStamp(p, -1);
			return "Mam trzy stemple: #'zamknięty krąg', #'znak z kamieniem' i #'otwarty krąg'. "
					+ "Porównaj odcisk ze skrzyni z tym, co odczytał Czarnoksiężnik. Wybierz pasujący stempel.";
		});
		MithrilRingDialogue.reply(MithrilRingInfo.SMITH, "zamknięty krąg", p -> MithrilRingProgress.selectStamp(p, 0));
		MithrilRingDialogue.reply(MithrilRingInfo.SMITH, "znak z kamieniem", p -> MithrilRingProgress.selectStamp(p, 1));
		MithrilRingDialogue.reply(MithrilRingInfo.SMITH, "otwarty krąg", p -> MithrilRingProgress.selectStamp(p, 2));
		MithrilRingDialogue.reply(MithrilRingInfo.NPC, "złożenie schematu", MithrilRingProgress::assemble);
	}
}
