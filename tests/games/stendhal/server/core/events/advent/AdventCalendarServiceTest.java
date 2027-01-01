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
package games.stendhal.server.core.events.advent;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneOffset;
import java.util.Arrays;
import java.util.Collections;

import org.junit.After;
import org.junit.Before;
import org.junit.Test;

import games.stendhal.common.AdventCalendarAccess;
import games.stendhal.common.AdventCalendarLayout;
import games.stendhal.common.Translation;
import games.stendhal.server.core.engine.SingletonRepository;
import games.stendhal.server.core.engine.db.AdventCalendarDAO;
import games.stendhal.server.core.events.advent.AdventCalendarService.AccountState;
import games.stendhal.server.core.events.advent.AdventCalendarService.Result;
import games.stendhal.server.core.events.seasonal.SeasonalEventType;
import games.stendhal.server.entity.item.Item;
import games.stendhal.server.entity.item.StackableItem;
import games.stendhal.server.entity.player.Player;
import games.stendhal.server.events.AdventCalendarEvent;
import utilities.PlayerTestHelper;
import utilities.RPClass.ItemTestHelper;

public class AdventCalendarServiceTest {
	private static final String CHRISTMAS = SeasonalEventType.CHRISTMAS.getProperty();
	private static final String DEBUG = "stendhal.advent.debug";

	private String previousChristmas;
	private String previousDebug;

	@Before
	public void setUpProperties() {
		previousChristmas = System.getProperty(CHRISTMAS);
		previousDebug = System.getProperty(DEBUG);
		System.setProperty(CHRISTMAS, "true");
		System.clearProperty(DEBUG);
	}

	@After
	public void restoreProperties() {
		restoreProperty(CHRISTMAS, previousChristmas);
		restoreProperty(DEBUG, previousDebug);
	}

	private static void restoreProperty(final String property, final String value) {
		if (value == null) {
			System.clearProperty(property);
		} else {
			System.setProperty(property, value);
		}
	}

	@Test
	public void januaryBlocksEveryCommandBeforeLoadingTheAccountEvenWhenChristmasIsStillEnabled() throws Exception {
		final AdventCalendarService service = new AdventCalendarService(
				Clock.fixed(Instant.parse("2026-12-31T23:00:00Z"), ZoneOffset.UTC),
				(owner, year) -> { throw new AssertionError("Inactive calendar must not load accounts"); },
				day -> { throw new AssertionError("Inactive calendar must not create rewards"); });
		final Player player = PlayerTestHelper.createPlayer("advent_january");
		for (final String command : new String[] {"open", "refresh", "view", "claim"}) {
			assertEquals("inactive", service.process(player, command, 24).status);
		}
	}

	@Test
	public void menuAvailabilityFollowsWarsawMidnightAndEventChangesWithoutLoggingOut() {
		final Player player = PlayerTestHelper.createPlayer("advent_menu_year_boundary");
		final AdventCalendarService december = new AdventCalendarService(
				Clock.fixed(Instant.parse("2026-12-31T22:59:59Z"), ZoneOffset.UTC), null, null);
		final AdventCalendarService january = new AdventCalendarService(
				Clock.fixed(Instant.parse("2026-12-31T23:00:00Z"), ZoneOffset.UTC), null, null);
		december.updateAvailability(player);
		assertTrue(AdventCalendarAccess.isAvailable(player));
		january.updateAvailability(player);
		assertFalse(AdventCalendarAccess.isAvailable(player));
		december.updateAvailability(player);
		assertTrue(AdventCalendarAccess.isAvailable(player));
		System.clearProperty(CHRISTMAS);
		december.updateAvailability(player);
		assertFalse(AdventCalendarAccess.isAvailable(player));
	}

	@Test
	public void clientsAndDirectClaimsAllowOnlyTodayAndYesterday() throws Exception {
		final AdventCalendarService service = new AdventCalendarService(
				Clock.fixed(Instant.parse("2026-12-10T12:00:00Z"), ZoneOffset.UTC),
				(owner, year) -> new AccountState(78, 0), day -> Collections.singletonList(coins(5000)));
		final Player player = PlayerTestHelper.createPlayer("advent_one_day_late");
		final Result opened = service.process(player, "open", 0);
		assertEquals("expired", opened.stateForDay(8));
		assertEquals("available", opened.stateForDay(9));
		assertEquals("available", opened.stateForDay(10));
		final Result expired = service.process(player, "claim", 8);
		assertEquals("expired", expired.status);
		assertTrue(expired.items.isEmpty());
		assertFalse(player.hasQuest(AdventCalendarDAO.QUEST_SLOT));
		assertEquals("received", service.process(player, "claim", 9).status);
		assertEquals("received", service.process(player, "claim", 10).status);
		assertEquals(10000, player.getNumberOfEquipped("money"));
	}

	@Test
	public void endOfCalendarMessageFollowsTheLastAllowedCatchUpDate() throws Exception {
		final Player player = PlayerTestHelper.createPlayer("advent_last_catch_up");
		for (final int date : new int[] {25, 26}) {
			final AdventCalendarService service = new AdventCalendarService(
					Clock.fixed(Instant.parse("2026-12-" + date + "T12:00:00Z"), ZoneOffset.UTC),
					(owner, year) -> new AccountState(79, 0), day -> Collections.singletonList(coins(5000)));
			final Result opened = service.process(player, "open", 0);
			assertEquals(date == 25 ? "Możesz jeszcze odebrać zaległe prezenty."
					: "Tegoroczny kalendarz dobiegł końca. Do zobaczenia za rok!", opened.message);
			assertEquals(date == 25 ? "available" : "expired", opened.stateForDay(24));
		}
	}

	@Test
	public void equipmentAndTransformationStonesAreBoundButOrdinarySuppliesStayUnbound() throws Exception {
		final Player player = PlayerTestHelper.createPlayer("advent_recipient");
		final Item shield = SingletonRepository.getEntityManager().getItem("drewniana tarcza");
		final Item ring = SingletonRepository.getEntityManager().getItem("złoty pierścień");
		final Item material = SingletonRepository.getEntityManager().getItem("polano");
		final Item potion = SingletonRepository.getEntityManager().getItem("duży eliksir");
		final Item chest = SingletonRepository.getEntityManager().getItem("srebrna skrzynia");
		final Item money = coins(5000);
		final StackableItem stone = transformationStone(3, null);
		final AdventCalendarService service = new AdventCalendarService(
				Clock.fixed(Instant.parse("2026-12-10T12:00:00Z"), ZoneOffset.UTC),
				(owner, year) -> new AccountState(77, 0), day -> Arrays.asList(shield, ring, stone, material, money, potion, chest));
		assertEquals("received", service.process(player, "claim", 10).status);
		for (final Item equipment : new Item[] {shield, ring, stone}) {
			assertEquals(player.getName(), equipment.getBoundTo());
			assertTrue(player.isBoundTo(equipment));
			assertFalse(PlayerTestHelper.createPlayer("other_advent_character").isBoundTo(equipment));
			assertEquals(player.getName(), new Item(equipment).getBoundTo());
		}
		assertFalse(material.isBound());
		assertFalse(money.isBound());
		assertFalse(potion.isBound());
		assertFalse(chest.isBound());
	}

	@Test
	public void calendarStonesMergeOnlyWithTheReceivingCharactersBoundStack() throws Exception {
		final Player player = PlayerTestHelper.createPlayer("advent_stone_recipient");
		final StackableItem unbound = transformationStone(2, null);
		final StackableItem foreign = transformationStone(2, "other_character");
		final StackableItem own = transformationStone(1, player.getName());
		player.getSlot("bag").add(unbound);
		player.getSlot("bag").add(foreign);
		player.getSlot("bag").add(own);
		final AdventCalendarService service = new AdventCalendarService(
				Clock.fixed(Instant.parse("2026-12-12T12:00:00Z"), ZoneOffset.UTC),
				(owner, year) -> new AccountState(88, 0), day -> Collections.singletonList(transformationStone(1, null)));
		assertEquals("received", service.process(player, "claim", 12).status);
		assertEquals(2, own.getQuantity());
		assertEquals(2, unbound.getQuantity());
		assertFalse(unbound.isBound());
		assertEquals(2, foreign.getQuantity());
		assertEquals("other_character", foreign.getBoundTo());
		assertEquals(3, player.getSlot("bag").size());
	}

	private StackableItem transformationStone(final int quantity, final String owner) {
		ItemTestHelper.generateRPClasses();
		final StackableItem stone = new StackableItem("kamień przemiany", "resource", "transformation_stone", Collections.emptyMap());
		stone.setQuantity(quantity);
		stone.setBoundTo(owner);
		return stone;
	}

	@Test
	public void followsServerChristmasToggleWithoutRestartAndRejectsDirectClaims() throws Exception {
		final AdventCalendarService service = calendarWithCoins("2026-12-10T12:00:00Z");
		final Player player = PlayerTestHelper.createPlayer("advent_xmas");
		System.clearProperty(CHRISTMAS);
		for (final String command : new String[] {"open", "refresh", "claim", "view"}) {
			final Result result = service.process(player, command, 10);
			assertEquals("inactive", result.status);
			assertEquals(0, result.revealedDay);
			assertTrue(result.items.isEmpty());
		}
		assertEquals(0, player.getNumberOfEquipped("money"));
		assertFalse(player.hasQuest(AdventCalendarDAO.QUEST_SLOT));
		System.setProperty(CHRISTMAS, "true");
		assertEquals("received", service.process(player, "claim", 10).status);
		System.clearProperty(CHRISTMAS);
		assertEquals("inactive", service.process(player, "claim", 9).status);
		assertEquals(5000, player.getNumberOfEquipped("money"));
		System.setProperty(CHRISTMAS, "true");
		assertEquals("claimed", service.process(player, "claim", 10).status);
	}

	private StackableItem coins(final int quantity) {
		ItemTestHelper.generateRPClasses();
		final StackableItem item = new StackableItem("money", "money", "money", Collections.emptyMap());
		item.setQuantity(quantity);
		return item;
	}

	private void fillBackpack(final Player player) {
		ItemTestHelper.generateRPClasses();
		for (int count = 0; count < 100 && !player.getSlot("bag").isFull(); count++) {
			player.getSlot("bag").add(new Item("advent filler", "cloak", "test", Collections.emptyMap()));
		}
		assertTrue(player.getSlot("bag").isFull());
	}

	@Test
	public void twoCharactersCannotClaimTheSameDayBeforeTheirSaveFinishes() throws Exception {
		final AdventCalendarService service = new AdventCalendarService(
				Clock.fixed(Instant.parse("2026-12-10T12:00:00Z"), ZoneOffset.UTC),
				(player, year) -> new AccountState(17, 0), day -> Collections.singletonList(coins(5000)));
		final Player first = PlayerTestHelper.createPlayer("advent_first");
		final Player second = PlayerTestHelper.createPlayer("advent_second");
		assertEquals("received", service.process(first, "claim", 10).status);
		assertEquals("claimed", service.process(second, "claim", 10).status);
		assertEquals(5000, first.getNumberOfEquipped("money"));
		assertEquals(0, second.getNumberOfEquipped("money"));
		assertTrue(first.hasQuest(AdventCalendarDAO.QUEST_SLOT));
	}

	@Test
	public void anotherAccountCanReceiveItsOwnGift() throws Exception {
		final AdventCalendarService service = new AdventCalendarService(
				Clock.fixed(Instant.parse("2026-12-10T12:00:00Z"), ZoneOffset.UTC),
				(player, year) -> new AccountState(player.getName().endsWith("a") ? 1 : 2, 0),
				day -> Collections.singletonList(coins(5000)));
		assertEquals("received", service.process(PlayerTestHelper.createPlayer("advent_a"), "claim", 10).status);
		assertEquals("received", service.process(PlayerTestHelper.createPlayer("advent_b"), "claim", 10).status);
	}

	@Test
	public void fullBackpackKeepsGiftHiddenAndAllowsRetryAfterSpaceIsFreed() throws Exception {
		final AdventCalendarService service = new AdventCalendarService(
				Clock.fixed(Instant.parse("2026-12-10T12:00:00Z"), ZoneOffset.UTC),
				(player, year) -> new AccountState(21, 0), day -> Collections.singletonList(coins(5000)));
		final Player player = PlayerTestHelper.createPlayer("advent_full");
		fillBackpack(player);
		final Result blocked = service.process(player, "claim", 10);
		assertEquals("no_space", blocked.status);
		assertEquals(0, blocked.revealedDay);
		assertTrue(blocked.items.isEmpty());
		assertFalse(player.hasQuest(AdventCalendarDAO.QUEST_SLOT));
		assertEquals(0, blocked.mask);
		player.getSlot("bag").remove(player.getSlot("bag").getFirst().getID());
		assertEquals("received", service.process(player, "claim", 10).status);
	}

	@Test
	public void failedBundleRestoresMergedCoinsAndDoesNotDropAnything() {
		final Player player = PlayerTestHelper.createPlayer("advent_bundle");
		final StackableItem original = coins(100);
		player.getSlot("bag").add(original);
		fillBackpack(player);
		final int originalSize = player.getSlot("bag").size();
		final Item second = new Item("advent test cloak", "cloak", "test", Collections.emptyMap());
		assertFalse(AdventInventoryGrant.give(player, Arrays.asList(coins(5000), second)));
		assertEquals(100, original.getQuantity());
		assertEquals(originalSize, player.getSlot("bag").size());
	}

	@Test
	public void closedAndExpiredDaysNeverRevealTheirContents() throws Exception {
		final AdventCalendarService service = new AdventCalendarService(
				Clock.fixed(Instant.parse("2026-12-10T12:00:00Z"), ZoneOffset.UTC),
				(player, year) -> new AccountState(31, 0), day -> {
					throw new AssertionError("Closed rewards must not be created");
				});
		final Player player = PlayerTestHelper.createPlayer("advent_hidden");
		for (final int day : new int[] {0, 6, 11, 24, 25}) {
			final Result result = service.process(player, "claim", day);
			assertEquals(0, result.revealedDay);
			assertTrue(result.items.isEmpty());
		}
		assertEquals(0, service.process(player, "view", 10).revealedDay);
	}

	@Test
	public void layoutCoversThirtyCellsWithTwentyFourUniqueDays() {
		final boolean[][] occupied = new boolean[5][6];
		final boolean[] days = new boolean[25];
		for (final int[] door : AdventCalendarLayout.doors()) {
			assertFalse(days[door[0]]);
			days[door[0]] = true;
			for (int row = door[2]; row < door[2] + door[4]; row++) {
				for (int column = door[1]; column < door[1] + door[3]; column++) {
					assertFalse(occupied[row][column]);
					occupied[row][column] = true;
				}
			}
		}
		for (int day = 1; day <= 24; day++) {
			assertTrue(days[day]);
		}
		for (final boolean[] row : occupied) {
			for (final boolean cell : row) {
				assertTrue(cell);
			}
		}
	}

	@Test
	public void explicitlyEnabledAdminCanOpenAllDoorsOutsideChristmasWithoutChangingRealDate() throws Exception {
		System.setProperty(DEBUG, "true");
		System.clearProperty(CHRISTMAS);
		final Player admin = playerWithAdminLevel("advent_debug_admin", 35);
		final AdventCalendarService service = calendarWithCoins("2026-11-15T12:00:00Z");
		final Result opened = service.process(admin, "open", 0);
		assertEquals("ok", opened.status);
		assertEquals("2026-11-15", opened.date.toString());
		assertTrue(opened.message, opened.message.contains("Tryb testowy"));
		final AdventCalendarEvent event = new AdventCalendarEvent(opened, "debug-open");
		assertEquals(Collections.nCopies(24, "available"), event.getList("states"));
		assertEquals(0, event.getInt("today"));
		assertFalse(event.has("reward_names"));
		assertEquals(0, service.process(admin, "view", 24).revealedDay);
		assertEquals("received", service.process(admin, "claim", 1).status);
		assertEquals("received", service.process(admin, "claim", 24).status);
		assertEquals(10000, admin.getNumberOfEquipped("money"));
		final AdventCalendarEvent refreshed = new AdventCalendarEvent(service.process(admin, "refresh", 0), "debug-refresh");
		assertEquals("claimed", refreshed.getList("states").get(0));
		assertEquals("claimed", refreshed.getList("states").get(23));
		assertEquals("available", refreshed.getList("states").get(12));
	}

	@Test
	public void adminStillNeedsAnExplicitTrueFlag() throws Exception {
		final Player admin = playerWithAdminLevel("advent_debug_off", 5000);
		final AdventCalendarService service = calendarWithCoins("2026-11-15T12:00:00Z");
		for (final String value : new String[] { null, "false", "1", "" }) {
			restoreProperty(DEBUG, value);
			System.clearProperty(CHRISTMAS);
			assertEquals("inactive", service.process(admin, "claim", 24).status);
			System.setProperty(CHRISTMAS, "true");
			assertEquals("inactive", service.process(admin, "claim", 24).status);
		}
		assertEquals(0, admin.getNumberOfEquipped("money"));
	}

	@Test
	public void debugDoesNotUnlockDatesOrSeasonForOrdinaryPlayersOrSupportStaff() throws Exception {
		System.setProperty(DEBUG, "true");
		for (final int level : new int[] {0, 1, 34}) {
			final Player player = playerWithAdminLevel("advent_debug_player_" + level, level);
			final AdventCalendarService november = calendarWithCoins("2026-11-15T12:00:00Z");
			System.clearProperty(CHRISTMAS);
			assertEquals("inactive", november.process(player, "claim", 24).status);
			System.setProperty(CHRISTMAS, "true");
			final Result opened = november.process(player, "open", 0);
			assertFalse(opened.message.contains("Tryb testowy"));
			assertEquals(Collections.nCopies(24, "inactive"), new AdventCalendarEvent(opened, "normal-open").getList("states"));
			assertEquals("inactive", november.process(player, "claim", 24).status);
			final AdventCalendarService december = calendarWithCoins("2026-12-10T12:00:00Z");
			assertEquals("expired", december.process(player, "claim", 6).status);
			assertEquals("future", december.process(player, "claim", 11).status);
			assertEquals(0, player.getNumberOfEquipped("money"));
			assertFalse(player.hasQuest(AdventCalendarDAO.QUEST_SLOT));
		}
	}

	@Test
	public void adminCanAlsoTestExpiredAndFutureDecemberDoors() throws Exception {
		System.setProperty(DEBUG, "true");
		System.clearProperty(CHRISTMAS);
		final Player admin = playerWithAdminLevel("advent_debug_december", 35);
		final AdventCalendarService service = calendarWithCoins("2026-12-10T12:00:00Z");
		assertEquals("received", service.process(admin, "claim", 1).status);
		assertEquals("received", service.process(admin, "claim", 24).status);
	}

	@Test
	public void debugDoesNotBypassAccountClaimsOrResetThemWhenDisabled() throws Exception {
		System.setProperty(DEBUG, "true");
		final AdventCalendarService service = calendarWithCoins("2026-12-24T12:00:00Z");
		System.clearProperty(CHRISTMAS);
		final Player first = playerWithAdminLevel("advent_debug_first", 35);
		final Player second = playerWithAdminLevel("advent_debug_second", 5000);
		assertEquals("received", service.process(first, "claim", 24).status);
		assertEquals("claimed", service.process(first, "claim", 24).status);
		assertEquals("claimed", service.process(second, "claim", 24).status);
		System.clearProperty(DEBUG);
		System.setProperty(CHRISTMAS, "true");
		assertEquals("claimed", service.process(first, "claim", 24).status);
		assertEquals("claimed", service.process(second, "claim", 24).status);
		assertEquals(5000, first.getNumberOfEquipped("money"));
		assertEquals(0, second.getNumberOfEquipped("money"));
	}

	@Test
	public void invalidAndFullBagClaimsStayBlockedInDebug() throws Exception {
		System.setProperty(DEBUG, "true");
		System.clearProperty(CHRISTMAS);
		final Player admin = playerWithAdminLevel("advent_debug_full", 35);
		final AdventCalendarService service = calendarWithCoins("2026-11-15T12:00:00Z");
		for (final int day : new int[] {Integer.MIN_VALUE, -1, 0, 25, Integer.MAX_VALUE}) {
			final Result invalid = service.process(admin, "claim", day);
			assertEquals("invalid", invalid.status);
			assertEquals(0, invalid.revealedDay);
		}
		fillBackpack(admin);
		final Result full = service.process(admin, "claim", 24);
		assertEquals("no_space", full.status);
		assertEquals(0, full.revealedDay);
		assertEquals(0, full.mask);
		assertFalse(admin.hasQuest(AdventCalendarDAO.QUEST_SLOT));
		admin.getSlot("bag").remove(admin.getSlot("bag").getFirst().getID());
		assertEquals("received", service.process(admin, "claim", 24).status);
	}

	@Test
	public void debugMessagesTranslateBothTheNoticeAndNormalCalendarMessage() throws Exception {
		System.setProperty(DEBUG, "true");
		System.clearProperty(CHRISTMAS);
		final Player admin = playerWithAdminLevel("advent_debug_translated", 35);
		final AdventCalendarService service = calendarWithCoins("2026-11-15T12:00:00Z");
		final Result opened = service.process(admin, "open", 0);
		assertEquals("Administrator test mode. You can open any door. Gifts can only be collected once per account.",
				Translation.getText("en", opened.message));
		assertEquals("Modo de prueba del administrador. Puedes abrir cualquier casilla. Los regalos solo se pueden recoger una vez por cuenta.",
				Translation.getText("es", opened.message));
		final Result claimed = service.process(admin, "claim", 24);
		assertEquals("Administrator test mode. Your Christmas gift has been added to your backpack.",
				Translation.getText("en", claimed.message));
	}

	private Player playerWithAdminLevel(final String name, final int level) {
		final Player player = PlayerTestHelper.createPlayer(name);
		player.put("adminlevel", level);
		return player;
	}

	private AdventCalendarService calendarWithCoins(final String instant) {
		return new AdventCalendarService(Clock.fixed(Instant.parse(instant), ZoneOffset.UTC),
				(owner, year) -> new AccountState(42, 0), day -> Collections.singletonList(coins(5000)));
	}

	@Test
	public void allowsOnlyTodayAndYesterday() {
		final LocalDate today = LocalDate.of(2026, 12, 10);
		for (int day = 9; day <= 10; day++) {
			assertEquals("available", AdventCalendarRules.state(today, day, 0));
		}
		for (int day = 1; day <= 8; day++) {
			assertEquals("expired", AdventCalendarRules.state(today, day, 0));
		}
		assertEquals("future", AdventCalendarRules.state(today, 11, 0));
	}

	@Test
	public void christmasEveGiftCanBeCollectedUntilDecember25() {
		assertEquals("available", AdventCalendarRules.state(LocalDate.of(2026, 12, 25), 24, 0));
		assertEquals("expired", AdventCalendarRules.state(LocalDate.of(2026, 12, 26), 24, 0));
	}

	@Test
	public void claimsAreRecognisedWithoutOpeningFutureOrInvalidDays() {
		assertEquals("claimed", AdventCalendarRules.state(LocalDate.of(2026, 12, 10), 3, 1 << 2));
		assertEquals("invalid", AdventCalendarRules.state(LocalDate.of(2026, 12, 10), 0, 0));
		assertEquals("invalid", AdventCalendarRules.state(LocalDate.of(2026, 12, 10), 25, 0));
		assertEquals("future", AdventCalendarRules.state(LocalDate.of(2026, 11, 30), 1, 0));
		assertEquals("future", AdventCalendarRules.state(LocalDate.of(2027, 1, 1), 1, 0));
	}

	@Test
	public void midnightUsesWarsawInsteadOfMachineTimeZone() {
		assertEquals(LocalDate.of(2026, 12, 1),
				AdventCalendarRules.dateAt(Instant.parse("2026-11-30T23:00:00Z")));
		assertEquals(LocalDate.of(2026, 12, 10),
				AdventCalendarRules.dateAt(Instant.parse("2026-12-09T23:30:00Z")));
	}
}
