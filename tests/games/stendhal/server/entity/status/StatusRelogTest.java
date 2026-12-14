/***************************************************************************
 *                   (C) Copyright 2026 - Stendhal                         *
 ***************************************************************************/
package games.stendhal.server.entity.status;

import static org.junit.Assert.*;

import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.util.HashSet;
import java.util.Set;

import org.junit.BeforeClass;
import org.junit.Test;

import games.stendhal.common.constants.ItemTooltip;
import games.stendhal.server.core.engine.SingletonRepository;
import games.stendhal.server.core.engine.StendhalRPZone;
import games.stendhal.server.core.events.TurnListener;
import games.stendhal.server.core.events.TurnNotifier;
import games.stendhal.server.entity.creature.Creature;
import games.stendhal.server.entity.item.Item;
import games.stendhal.server.entity.player.Player;
import games.stendhal.server.maps.MockStendlRPWorld;
import marauroa.common.game.DetailLevel;
import marauroa.common.game.RPObject;
import marauroa.common.net.InputSerializer;
import marauroa.common.net.OutputSerializer;
import marauroa.server.game.db.DatabaseFactory;
import utilities.PlayerTestHelper;

public class StatusRelogTest {
	@BeforeClass
	public static void setUpWorld() throws Exception {
		new DatabaseFactory().initializeDatabase();
		MockStendlRPWorld.get();
	}

	@Test
	public void poisonSurvivesRelogWithOnlyItsRemainingDamage() {
		Player player = PlayerTestHelper.createPlayer("poison-relog");
		new StendhalRPZone("status-poison-test", 10, 10).add(player);
		player.initHP(1000);
		player.getStatusList().inflictStatus(new PoisonStatus(-21, 1, -5), null);
		tick();
		assertEquals(995, player.getHP());
		Player restored = relog(player);
		assertTrue(restored.hasStatus(StatusType.POISONED));
		assertEquals(1, restored.getStatusList().countStatusByType(StatusType.POISONED));
		for (int i = 0; i < 6; i++) {
			tick();
		}
		assertEquals("logout must not damage the old player", 995, player.getHP());
		assertEquals("relog must neither reset nor duplicate poison damage", 979, restored.getHP());
		assertFalse(restored.hasStatus(StatusType.POISONED));
		Player afterExpiry = relog(restored);
		assertFalse(afterExpiry.hasStatus(StatusType.POISONED));
	}

	@Test
	public void shockSurvivesRelogWithoutRerollingItsDeadline() {
		Player player = PlayerTestHelper.createPlayer("shock-relog");
		player.getStatusList().inflictStatus(new ShockStatus(), null);
		Player restored = relog(player);
		assertTrue(restored.hasStatus(StatusType.SHOCKED));
		assertTrue(restored.has("status_shock"));
		assertEquals(1, restored.getStatusList().countStatusByType(StatusType.SHOCKED));
		assertEquals(player.get("persistent_shock_expires"), restored.get("persistent_shock_expires"));
		restored.getStatusList().removeAll();
	}

	@Test
	public void partialAntidoteAndCureSurviveRelog() {
		Player player = PlayerTestHelper.createPlayer("antidote-relog");
		player.initHP(1000);
		player.getStatusList().inflictStatus(new PoisonStatus(-20, 1, -5), null);
		assertEquals(13, player.getStatusList().neutralizePoison(13));
		Player restored = relog(player);
		for (int i = 0; i < 4; i++) {
			tick();
		}
		assertEquals(993, restored.getHP());
		restored.getStatusList().inflictStatus(new PoisonStatus(-10, 1, -5), null);
		restored.getStatusList().inflictStatus(new ShockStatus(), null);
		restored.getStatusList().removeAll(StatusType.POISONED);
		restored.getStatusList().removeAll(StatusType.SHOCKED);
		Player cured = relog(restored);
		assertFalse(cured.hasStatus(StatusType.POISONED));
		assertFalse(cured.hasStatus(StatusType.SHOCKED));
	}

	@Test
	public void restoredShockKeepsItsRemainingTurnDuration() {
		Player player = PlayerTestHelper.createPlayer("shock-short-deadline");
		player.put("persistent_shock_expires", Long.toString(System.currentTimeMillis() + 3000));
		Player restored = new Player(new RPObject(player));
		for (int i = 0; i < 9; i++) {
			tick();
		}
		assertTrue("three seconds takes ten 300ms turns", restored.hasStatus(StatusType.SHOCKED));
		tick();
		assertFalse(restored.hasStatus(StatusType.SHOCKED));
		assertFalse(restored.has("persistent_shock_expires"));
	}

	@Test
	public void expiredShockAndMalformedSavedEffectsDoNotReturn() {
		Player player = PlayerTestHelper.createPlayer("expired-effects");
		player.put("persistent_shock_expires", Long.toString(System.currentTimeMillis() - 1));
		player.put("persistent_poison", "-20,0,-5;broken;20,1,-5;-20,1,5;"
				+ "-2147483648,1,-5;-20,1,-2147483648");
		player.put("status_shock", 0);
		player.put("poisoned", 0);
		Player restored = new Player(new RPObject(player));
		assertFalse(restored.hasStatus(StatusType.SHOCKED));
		assertFalse(restored.hasStatus(StatusType.POISONED));
		assertFalse(restored.has("status_shock"));
		assertFalse(restored.has("poisoned"));
		assertFalse(restored.has("persistent_shock_expires"));
		assertFalse(restored.has("persistent_poison"));
	}

	@Test
	public void binarySaveRestoresMultiplePoisonBudgetsWithoutSourceObjects() throws Exception {
		Player player = PlayerTestHelper.createPlayer("binary-effects");
		player.initHP(1000);
		player.setID(new RPObject.ID(100, "status-binary-test"));
		player.getStatusList().inflictStatus(new PoisonStatus(-11, 1, -3, player), null);
		player.getStatusList().inflictStatus(new PoisonStatus(-9, 1, -2, player), null);
		player.getStatusList().inflictStatus(new ShockStatus(), null);
		ByteArrayOutputStream bytes = new ByteArrayOutputStream();
		player.writeObject(new OutputSerializer(bytes), DetailLevel.FULL);
		RPObject saved = new RPObject();
		saved.readObject(new InputSerializer(new ByteArrayInputStream(bytes.toByteArray())));
		Player restored = new Player(saved);
		new StendhalRPZone("status-binary-test", 10, 10).add(restored);
		assertTrue(restored.hasStatus(StatusType.SHOCKED));
		assertEquals(2, restored.getStatusList().countStatusByType(StatusType.POISONED));
		for (PoisonStatus poison : restored.getStatusList().getAllStatusByClass(PoisonStatus.class)) {
			assertNull("source entities must not be serialized", poison.getSource());
		}
		for (int i = 0; i < 7; i++) {
			tick();
		}
		assertEquals(980, restored.getHP());
		player.getStatusList().removeAll();
		restored.getStatusList().removeAll();
	}

	@Test
	public void curingOnePlayersShockDoesNotCancelAnotherPlayersExpiry() {
		Player first = PlayerTestHelper.createPlayer("shock-first");
		Player second = PlayerTestHelper.createPlayer("shock-second");
		first.put("resist_shocked", 1.0);
		second.put("resist_shocked", 1.0);
		first.getStatusList().inflictStatus(new ShockStatus(), null);
		second.getStatusList().inflictStatus(new ShockStatus(), null);
		first.getStatusList().removeAll(StatusType.SHOCKED);
		tick();
		assertFalse(second.hasStatus(StatusType.SHOCKED));
	}

	@Test
	public void staleLogoutCallbacksCannotDamageOrClearRestoredEffects() {
		Player player = PlayerTestHelper.createPlayer("stale-effects");
		player.initHP(1000);
		player.getStatusList().inflictStatus(new PoisonStatus(-10, 1, -5), null);
		ShockStatus shock = new ShockStatus();
		player.getStatusList().inflictStatus(shock, null);
		StatusList oldStatuses = player.getStatusList();
		Player restored = relog(player);
		new PoisonStatusTurnListener(oldStatuses).onTurnReached(100);
		new ShockStatusTurnListener(oldStatuses).onTurnReached(100);
		new StatusRemover(oldStatuses, shock).onTurnReached(100);
		assertEquals(1000, player.getHP());
		assertTrue(restored.hasStatus(StatusType.SHOCKED));
		tick();
		assertEquals(995, restored.getHP());
		restored.getStatusList().removeAll();
	}

	@Test
	public void deathClearsBothSavedEffects() {
		Player player = PlayerTestHelper.createPlayer("dead-effects");
		Player killer = PlayerTestHelper.createPlayer("effect-killer");
		StendhalRPZone zone = new StendhalRPZone("status-death-test", 10, 10);
		StendhalRPZone afterlife = new StendhalRPZone("int_afterlife", 10, 10);
		afterlife.setEntryPoint(2, 2);
		MockStendlRPWorld.get().addRPZone(afterlife);
		zone.add(player);
		zone.add(killer);
		player.getStatusList().inflictStatus(new PoisonStatus(-10, 1, -5), null);
		player.getStatusList().inflictStatus(new ShockStatus(), null);
		player.onDead(killer);
		assertFalse(player.has("persistent_poison"));
		assertFalse(player.has("persistent_shock_expires"));
		Player restored = new Player(new RPObject(player));
		assertFalse(restored.hasStatus(StatusType.POISONED));
		assertFalse(restored.hasStatus(StatusType.SHOCKED));
	}

	@Test
	public void poisonRelogBetweenTicksKeepsTheExistingGlobalTurnCadence() {
		TurnNotifier notifier = TurnNotifier.get();
		while (notifier.getCurrentTurnForDebugging() % 3 != 0) {
			tick();
		}
		Player player = PlayerTestHelper.createPlayer("poison-cadence");
		new StendhalRPZone("status-cadence-test", 10, 10).add(player);
		player.initHP(1000);
		player.getStatusList().inflictStatus(new PoisonStatus(-10, 3, -5), null);
		tick();
		Player restored = relog(player);
		tick();
		assertEquals(1000, restored.getHP());
		tick();
		assertEquals(995, restored.getHP());
		restored.getStatusList().removeAll();
	}

	@Test
	public void zeroDurationShockStillSurvivesUntilItsAlreadyScheduledTurn() {
		Player player = PlayerTestHelper.createPlayer("shock-one-turn");
		player.put("resist_shocked", 1.0);
		player.getStatusList().inflictStatus(new ShockStatus(), null);
		Player restored = relog(player);
		assertTrue(restored.hasStatus(StatusType.SHOCKED));
		tick();
		assertFalse(restored.hasStatus(StatusType.SHOCKED));
	}

	@Test
	public void restoredPoisonWaitsForWorldPlacementBeforeApplyingDamage() {
		Player player = PlayerTestHelper.createPlayer("not-yet-placed");
		player.initHP(1000);
		player.getStatusList().inflictStatus(new PoisonStatus(-10, 1, -5), null);
		player.getStatusList().suspendPersistentStatuses();
		Player restored = new Player(new RPObject(player));
		tick();
		assertEquals(1000, restored.getHP());
		new StendhalRPZone("status-placement-test", 10, 10).add(restored);
		tick();
		assertEquals(995, restored.getHP());
		restored.getStatusList().removeAll();
	}

	private Player relog(Player player) {
		StendhalRPZone zone = player.getZone();
		if (zone == null) {
			zone = new StendhalRPZone("status-relog-test", 10, 10);
			zone.add(player);
		}
		Player.destroy(player);
		// Reconstruct from the saved RPObject, as login does, without a live source.
		Player restored = new Player(new RPObject(player));
		zone.add(restored);
		return restored;
	}

	private void tick() {
		TurnNotifier notifier = TurnNotifier.get();
		notifier.logic(notifier.getCurrentTurnForDebugging() + 1);
	}

	@Test
	public void eachSupportedStatusSchedulesItsShorterExpiryAndCanStillBeRemovedNormally() {
		Status[] statuses = {new StunnedStatus(6), new ConfuseStatus()};
		for (Status status : statuses) {
			Player player = PlayerTestHelper.createPlayer("quick recovery");
			Item armour = new Item("recovery armour", "armor", "test", null);
			armour.put(ItemTooltip.LEGENDARY_QUICK_RECOVERY, 1.0);
			player.getSlot("armor").add(armour);
			TurnNotifier notifier = TurnNotifier.get();
			Set<TurnListener> before = listeners(notifier);
			assertTrue(player.getStatusList().inflictStatus(status, null));
			Set<TurnListener> added = listeners(notifier);
			added.removeAll(before);
			assertEquals(1, added.size());
			TurnListener expiry = added.iterator().next();
			try {
				assertTrue(player.getStatusList().hasStatus(status.getStatusType()));
				assertEquals(status instanceof ConfuseStatus ? 141 : 15, notifier.getRemainingTurns(expiry));
				expiry.onTurnReached(notifier.getCurrentTurnForDebugging() + notifier.getRemainingTurns(expiry));
				assertFalse(player.getStatusList().hasStatus(status.getStatusType()));
			} finally {
				notifier.dontNotify(expiry);
			}
		}
	}

	@Test
	public void quickRecoveryDoesNotShortenAuthoredCreatureSlow() {
		for (HeavyStatus status : new HeavyStatus[] {new HeavyStatus(6), new HeavyStatus()}) {
			Player player = PlayerTestHelper.createPlayer("creature slow target");
			Item armour = new Item("recovery armour", "armor", "test", null);
			armour.put(ItemTooltip.LEGENDARY_QUICK_RECOVERY, 1.0);
			player.getSlot("armor").add(armour);
			Creature attacker = new Creature();
			attacker.setName("slow creature");
			double originalSpeed = player.getBaseSpeed();
			TurnNotifier notifier = TurnNotifier.get();
			Set<TurnListener> before = listeners(notifier);
			assertTrue(player.getStatusList().inflictStatus(status, attacker));
			Set<TurnListener> added = listeners(notifier);
			added.removeAll(before);
			assertEquals(1, added.size());
			TurnListener expiry = added.iterator().next();
			try {
				assertEquals(originalSpeed / 2, player.getBaseSpeed(), 0.0);
				int turns = notifier.getRemainingTurns(expiry);
				if (status.getDurationSeconds() != null) {
					assertEquals(21, turns);
				} else {
					assertTrue(turns >= SingletonRepository.getRPWorld().getTurnsInSeconds(99) + 1);
					assertTrue(turns <= SingletonRepository.getRPWorld().getTurnsInSeconds(990) + 1);
				}
				assertTrue(player.getStatusList().inflictStatus(new HeavyStatus(1), attacker));
				assertEquals(originalSpeed / 2, player.getBaseSpeed(), 0.0);
				assertEquals(turns, notifier.getRemainingTurns(expiry));
				expiry.onTurnReached(notifier.getCurrentTurnForDebugging() + turns);
				assertFalse(player.getStatusList().hasStatus(StatusType.HEAVY));
				assertEquals(originalSpeed, player.getBaseSpeed(), 0.0);
			} finally {
				player.getStatusList().removeAll(StatusType.HEAVY);
				notifier.dontNotify(expiry);
			}
		}
	}

	private Set<TurnListener> listeners(final TurnNotifier notifier) {
		Set<TurnListener> result = new HashSet<TurnListener>();
		for (Set<TurnListener> listeners : notifier.getEventListForDebugging().values()) {
			result.addAll(listeners);
		}
		return result;
	}
}
