/* Copyright (C) 2026 - PolanieOnLine; GPL version 2 or later. */
package games.stendhal.server.maps.quests.mithrilring;

final class MakingRing {
	void addToWorld() {
		MithrilRingDialogue.reply(MithrilRingInfo.SMITH, "rozgrzej obrączkę", p -> MithrilRingProgress.practiceStep(p, "heat"));
		MithrilRingDialogue.reply(MithrilRingInfo.SMITH, "uformuj obrączkę", p -> MithrilRingProgress.practiceStep(p, "shape"));
		MithrilRingDialogue.reply(MithrilRingInfo.SMITH, "zahartuj obrączkę", p -> MithrilRingProgress.practiceStep(p, "quench"));
		MithrilRingDialogue.reply(MithrilRingInfo.SMITH, "odciśnij znak", p -> MithrilRingProgress.practiceStep(p, "stamp"));
		MithrilRingDialogue.reply(MithrilRingInfo.SMITH, "wykuj z mithrilu", MithrilRingProgress::forge);
		MithrilRingDialogue.reply(MithrilRingInfo.SMITH, "odbierz mithril", MithrilRingProgress::claimRing);
	}
}
