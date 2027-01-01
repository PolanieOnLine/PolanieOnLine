/***************************************************************************
 *                   (C) Copyright 2026 - PolanieOnLine                   *
 ***************************************************************************/
package games.stendhal.server.maps.challengearena.weekly;

import games.stendhal.server.entity.player.Player;
import games.stendhal.server.maps.challengearena.ChallengeArenaRules;
import games.stendhal.server.maps.challengearena.ChallengeArenaTier;

final class ThreePotionsRules implements ChallengeArenaRules {
	private int potionsLeft = 3;

	@Override
	public String description() {
		return "Trzy eliksiry. Podczas całej walki możesz użyć tylko trzech eliksirów leczniczych.";
	}

	@Override
	public boolean canUseHealingPotion(final Player player) {
		if (potionsLeft == 0) {
			player.sendPrivateText("Wykorzystałeś już wszystkie eliksiry w tej próbie.");
			return false;
		}
		return true;
	}

	@Override
	public void onHealingPotionUsed(final Player player) {
		potionsLeft--;
		player.sendPrivateText("Pozostałe użycia eliksirów: " + potionsLeft + ".");
	}

	@Override
	public void recordVictory(final Player player, final ChallengeArenaTier tier,
			final long elapsedMillis, final boolean threeWavesOverlapped) {
		if (potionsLeft == 3) {
			WeeklyChallengeProgress.record(player, WeeklyChallengeProgress.THREE_POTIONS, WeeklyChallengeProgress.NO_POTIONS);
		} else {
			WeeklyChallengeProgress.record(player, WeeklyChallengeProgress.THREE_POTIONS);
		}
	}
}
