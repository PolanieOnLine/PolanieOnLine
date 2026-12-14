package games.stendhal.server.core.rp.pvp;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNotEquals;

import org.junit.Test;

import utilities.PlayerTestHelper;

public class PlayerVsPlayerChallengeTest {
	@Test
	public void acceptanceKeepsChallengeIdentityAndHashCode() {
		final PlayerVsPlayerChallenge original = challenge(0, "a", "b");
		final PlayerVsPlayerChallenge matching = challenge(0, "a", "b");
		assertSameIdentity(original, matching);
		matching.accept(1, matching.getChallenged());
		assertSameIdentity(original, matching);
	}

	@Test
	public void changingEitherParticipantChangesChallengeIdentity() {
		final PlayerVsPlayerChallenge original = challenge(0, "a", "b");
		assertNotEquals(original, challenge(0, "a", "c"));
		assertNotEquals(original, challenge(0, "c", "b"));
	}

	@Test
	public void changingOpeningTurnChangesChallengeIdentity() {
		assertNotEquals(challenge(0, "a", "b"), challenge(1, "a", "b"));
	}

	@Test
	public void debugTextShowsParticipantsAndAcceptance() {
		final PlayerVsPlayerChallenge challenge = challenge(0, "bob", "barney");
		assertEquals("PlayerVsPlayerChallenge{challenger=bob, challenged=barney, accepted=false}", challenge.toString());
		challenge.accept(1, challenge.getChallenged());
		assertEquals("PlayerVsPlayerChallenge{challenger=bob, challenged=barney, accepted=true}", challenge.toString());
	}

	private static void assertSameIdentity(final PlayerVsPlayerChallenge first, final PlayerVsPlayerChallenge second) {
		assertEquals(first, second);
		assertEquals(second, first);
		assertEquals(first.hashCode(), second.hashCode());
	}

	private static PlayerVsPlayerChallenge challenge(final long opened, final String challenger, final String challenged) {
		return new PlayerVsPlayerChallenge(opened, PlayerTestHelper.createPlayer(challenger),
				PlayerTestHelper.createPlayer(challenged));
	}
}
