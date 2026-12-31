/***************************************************************************
 *                    (C) Copyright 2003-2020 - Stendhal                   *
 ***************************************************************************
 ***************************************************************************
 *                                                                         *
 *   This program is free software; you can redistribute it and/or modify  *
 *   it under the terms of the GNU General Public License as published by  *
 *   the Free Software Foundation; either version 2 of the License, or     *
 *   (at your option) any later version.                                   *
 *                                                                         *
 ***************************************************************************/
package games.stendhal.server.core.engine.db;

import java.io.IOException;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Timestamp;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

import org.apache.log4j.Logger;

import games.stendhal.common.Constants;
import games.stendhal.common.MathHelper;
import games.stendhal.common.Version;
import games.stendhal.server.core.engine.StendhalRPZone;
import games.stendhal.server.entity.item.Item;
import games.stendhal.server.entity.player.Player;
import games.stendhal.server.entity.player.RebornSystem;
import marauroa.common.game.RPObject;
import marauroa.common.game.RPSlot;
import marauroa.server.db.DBTransaction;
import marauroa.server.db.TransactionPool;
import marauroa.server.game.db.DAORegister;
import marauroa.server.game.db.RPObjectDAO;


/**
 * database access for the redundant tables used on the website
 */
public class StendhalWebsiteDAO {
	private static Logger logger = Logger.getLogger(StendhalWebsiteDAO.class);

	private static final String RUNE_STATS_COLUMNS = buildRuneStatsColumns();
	private static final String RUNE_STATS_VALUES = buildRuneStatsValues();
	private static final String RUNE_STATS_SET_CLAUSE = buildRuneStatsSetClause(false);
	private final boolean includeRebornStats;
	private final String profileStatsUpdateQuery;
	private final String incompleteProfileStatsQuery;

	public StendhalWebsiteDAO() {
		this(Version.VERSION);
	}

	StendhalWebsiteDAO(final String serverVersion) {
		includeRebornStats = supportsRebornStats(serverVersion);
		profileStatsUpdateQuery = "UPDATE character_stats SET "
				+ (includeRebornStats ? "reborns=COALESCE(reborns, [reborns]), " : "")
				+ buildRuneStatsSetClause(true) + " WHERE name='[name]'";
		incompleteProfileStatsQuery = buildIncompleteProfileStatsQuery();
	}

	public static boolean supportsRebornStats(final String serverVersion) {
		return Version.compare(serverVersion, "1.45") >= 0;
	}

	private static String buildRuneStatsColumns() {
		final StringBuilder result = new StringBuilder();
		for (final String slot : Constants.RUNE_SLOTS) {
			if (result.length() > 0) {
				result.append(", ");
			}
			result.append(slot);
		}
		return result.toString();
	}

	private static String buildRuneStatsValues() {
		final StringBuilder result = new StringBuilder();
		for (final String slot : Constants.RUNE_SLOTS) {
			if (result.length() > 0) {
				result.append(", ");
			}
			result.append("'[").append(slot).append("]'");
		}
		return result.toString();
	}

	private static String buildRuneStatsSetClause(final boolean onlyMissing) {
		final StringBuilder result = new StringBuilder();
		for (final String slot : Constants.RUNE_SLOTS) {
			if (result.length() > 0) {
				result.append(", ");
			}
			final String value = "'[" + slot + "]'";
			result.append(slot).append("=").append(onlyMissing ? "COALESCE(" + slot + ", " + value + ")" : value);
		}
		return result.toString();
	}

	private String buildIncompleteProfileStatsQuery() {
		final StringBuilder result = new StringBuilder(
				"SELECT characters.object_id FROM character_stats, characters"
				+ " WHERE character_stats.name=characters.charname AND (");
		if (includeRebornStats) {
			result.append("character_stats.reborns IS NULL OR ");
		}
		for (int i = 0; i < Constants.RUNE_SLOTS.length; i++) {
			if (i > 0) {
				result.append(" OR ");
			}
			result.append("character_stats.").append(Constants.RUNE_SLOTS[i]).append(" IS NULL");
		}
		return result.append(")").toString();
	}

	/**
	 * clears the online status of all players (used on server startup)
	 *
	 * @param transaction DBTransaction
	 * @throws SQLException in case of an database error
	 */
	public void clearOnlineStatus(DBTransaction transaction) throws SQLException {
		transaction.execute("UPDATE character_stats SET online=0", null);
	}

	/**
	 * sets the online status of a particular player
	 *
	 * @param transaction DBTransaction
	 * @param playerName name of player
	 * @param online true, if the player is online; false otherwise
	 * @throws SQLException in case of an database error
	 */
	public void setOnlineStatus(final DBTransaction transaction, final String playerName, final boolean online) throws SQLException {
		String onlinestate;
		if (online) {
			onlinestate = "1";
		} else {
			onlinestate = "0";
		}
		// first try an update
		final String query = "UPDATE character_stats SET online='[onlinestate]'"
			+ " WHERE name='[name]'";
		Map<String, Object> params = new HashMap<String, Object>();
		params.put("onlinestate", onlinestate);
		params.put("name", playerName);
		logger.debug("setOnlineStatus is running: " + query);

		transaction.execute(query, params);
	}

	/**
	 * clears the online status of all players (used on server startup)
	 */
	public void clearOnlineStatus() {
		DBTransaction transaction = TransactionPool.get().beginWork();
		try {
			clearOnlineStatus(transaction);
			TransactionPool.get().commit(transaction);
		} catch (SQLException e) {
			TransactionPool.get().rollback(transaction);
		}
	}

	/**
	 * logs a trade event
	 *
	 * @param transaction DBTransaction
	 * @param charname name of character
	 * @param itemname name of item
	 * @param itemid   id of item
	 * @param quantity quantity
	 * @param price    price
	 * @param stats    description of item
	 * @param timestamp timestamp
	 * @throws SQLException in case of an database error
	 */
	public void logTradeEvent(final DBTransaction transaction, String charname, String itemname, int itemid, 
			int quantity, int price, String stats, Timestamp timestamp) throws SQLException {
		String sql = "INSERT INTO trade(charname, itemname, itemid, quantity, price, stats, timedate) "
				+ " VALUES ('[charname]', '[itemname]', [itemid], [quantity], [price], '[stats]', '[timedate]')";
		Map<String, Object> params = new HashMap<String, Object>();
		params.put("charname", charname);
		params.put("itemname", itemname);
		params.put("itemid", itemid);
		params.put("quantity", quantity);
		params.put("price", price);
		params.put("stats", stats);
		params.put("timedate", timestamp);
		transaction.execute(sql, params);
	}

	/**
	 * updates the statistics information about a player
	 *
	 * @param transaction DBTransaction
	 * @param player Player
	 * @param timestamp timestamp
	 * @return number of updates rows
	 * @throws SQLException in case of an database error
	 */
	protected int updateCharStats(final DBTransaction transaction, final Player player, Timestamp timestamp) throws SQLException {
		final String query = "UPDATE character_stats SET "
			+ " admin=[admin], sentence='[sentence]', age=[age], gender='[gender]', level=[level],"
			+ (includeRebornStats ? " reborns=[reborns]," : "")
			+ " outfit=[outfit], outfit_colors='[outfit_colors]', outfit_layers='[outfit_layers]', xp=[xp], money='[money]',"
			+ " married='[married]', atk='[atk]', def='[def]', ratk='[ratk]', mining='[mining]', hp='[hp]', karma='[karma]',"
			+ " neck='[neck]', head='[head]', armor='[armor]', lhand='[lhand]', rhand='[rhand]', pas='[pas]',"
			+ " legs='[legs]', feet='[feet]', cloak='[cloak]',"
			+ " glove='[glove]', finger='[finger]', fingerb='[fingerb]', "
			+ RUNE_STATS_SET_CLAUSE + ","
			+ " zone='[zone]', lastseen='[lastseen]'"
			+ " WHERE name='[name]'";

		Map<String, Object> params = getParamsFromPlayer(player);
		params.put("lastseen", timestamp);
		logger.debug("storeCharacter is running: " + query);
		final int count = transaction.execute(query, params);
		return count;
	}

	/**
	 * gets the attributes from a player object.
	 *
	 * @param player Player
	 * @return Map with key value pairs
	 */
	private Map<String, Object> getParamsFromPlayer(final Player player) {
		Map<String, Object> params = new HashMap<String, Object>();
		params.put("admin", player.getAdminLevel());
		params.put("sentence", player.getSentence());
		params.put("age", player.getAge());
		params.put("gender", player.getGender());
		params.put("level", player.getLevel());
		if (includeRebornStats) {
			params.put("reborns", RebornSystem.getRebornCount(player));
		}
		params.put("outfit", player.getOutfit().getCode());
		params.put("outfit_colors", getOutfitColors(player));
		params.put("outfit_layers", player.getOutfit().getData(player.getOutfitColors()));
		params.put("xp", player.getXP());
		params.put("money", player.getTotalNumberOf("money"));
		params.put("married", extractSpouseOrNull(player));
		params.put("atk", player.getAtk());
		params.put("def", player.getDef());
		params.put("ratk", player.getRatk());
		params.put("mining", player.getMining());
		params.put("hp", player.getHP());
		params.put("karma", (int) player.getKarma());
		params.put("neck", extractName(player.getNecklace()));
		params.put("head", extractName(player.getHelmet()));
		params.put("armor", extractName(player.getArmor()));
		params.put("lhand", extractSlotItemName(player, "lhand"));
		params.put("rhand", extractSlotItemName(player, "rhand"));
		params.put("pas", extractName(player.getBelt()));
		params.put("legs", extractName(player.getLegs()));
		params.put("feet", extractName(player.getBoots()));
		params.put("cloak", extractName(player.getCloak()));
		params.put("glove", extractName(player.getGloves()));
		params.put("finger", extractSlotItemName(player, "finger"));
		params.put("fingerb", extractName(player.getRingB()));
		for (final String runeSlot : Constants.RUNE_SLOTS) {
			params.put(runeSlot, extractRuneName(player, runeSlot));
		}
		params.put("name", player.getName());
		String zoneName = "";
		StendhalRPZone zone = player.getZone();
		if (zone != null) {
			zoneName = zone.getName();
		}
		params.put("zone", zoneName);
		return params;
	}

	/**
	 * Insert statistics information about a new player
	 *
	 *
	 * @param transaction DBTransaction
	 * @param player Player
	 * @throws SQLException in case of an database error
	 */
	protected void insertIntoCharStats(final DBTransaction transaction, final Player player, Timestamp timestamp) throws SQLException {
		final String query = "INSERT INTO character_stats"
			+ " (name, admin, sentence, age, gender, level,"
			+ (includeRebornStats ? " reborns," : "")
			+ " outfit, outfit_colors, outfit_layers, xp, money, married, atk, def, ratk, mining, hp,"
			+ " karma, neck, head, armor, lhand, rhand, pas,"
			+ " legs, feet, cloak, glove, finger, fingerb, "
			+ RUNE_STATS_COLUMNS + ", zone, lastseen)"
			+ " VALUES ('[name]', '[admin]', '[sentence]', '[age]', '[gender]', '[level]',"
			+ (includeRebornStats ? " '[reborns]'," : "")
			+ " '[outfit]', '[outfit_colors]', '[outfit_layers]', '[xp]', '[money]', '[married]',"
			+ " '[atk]', '[def]', '[ratk]', '[mining]', '[hp]', '[karma]', '[neck]', '[head]', '[armor]',"
			+ " '[lhand]', '[rhand]', '[pas]', '[legs]', '[feet]', '[cloak]', '[glove]', '[finger]', '[fingerb]', "
			+ RUNE_STATS_VALUES + ", '[zone]', '[lastseen]')";
		Map<String, Object> params = getParamsFromPlayer(player);
		params.put("lastseen", timestamp);
		logger.debug("storeCharacter is running: " + query);
		transaction.execute(query, params);
	}

	/**
	 * Fills missing profile fields from a persisted player without requiring a login.
	 *
	 * @param transaction DBTransaction
	 * @param player player object
	 * @return number of updated rows
	 * @throws SQLException in case of a database error
	 */
	protected int updateMissingProfileStats(final DBTransaction transaction, final RPObject player) throws SQLException {
		final Map<String, Object> params = new HashMap<String, Object>();
		for (final String runeSlot : Constants.RUNE_SLOTS) {
			params.put(runeSlot, extractRuneName(player, runeSlot));
		}
		params.put("name", player.get("name"));
		if (includeRebornStats) {
			params.put("reborns", RebornSystem.getSavedRebornCount(player));
		}
		return transaction.execute(profileStatsUpdateQuery, params);
	}

	/**
	 * Backfills missing rebirth counts and rune names. Zero and empty slots are valid values.
	 *
	 * @param transaction DBTransaction
	 * @return number of updated character_stats rows
	 * @throws SQLException in case of a database error
	 * @throws IOException in case a persisted RPObject cannot be loaded
	 */
	public int backfillProfileStats(final DBTransaction transaction) throws SQLException, IOException {
		final List<Integer> objectIds = new ArrayList<Integer>();
		final ResultSet result = transaction.query(incompleteProfileStatsQuery, null);
		try {
			while (result.next()) {
				objectIds.add(Integer.valueOf(result.getInt("object_id")));
			}
		} finally {
			result.close();
		}

		if (objectIds.isEmpty()) {
			return 0;
		}

		final RPObjectDAO rpObjectDAO = DAORegister.get().get(RPObjectDAO.class);
		int updated = 0;
		for (final Integer objectId : objectIds) {
			final RPObject player = rpObjectDAO.loadRPObject(transaction, objectId.intValue(), false);
			if (player != null && player.has("name")) {
				updated += updateMissingProfileStats(transaction, player);
			}
		}
		return updated;
	}

	/**
	 * Gets the equipped rune name from either a live Player or a raw persisted
	 * RPObject. Missing rune slots are represented by an empty string so NULL
	 * remains reserved for records that still require migration.
	 *
	 * @param instance player object
	 * @param slotName rune slot name
	 * @return rune name, or an empty string if the slot is empty
	 */
	private String extractRuneName(final RPObject instance, final String slotName) {
		if (instance != null && slotName != null && instance.hasSlot(slotName)) {
			final RPSlot rpslot = instance.getSlot(slotName);
			for (final RPObject object : rpslot) {
				if (object.has("name")) {
					return object.get("name");
				}
			}
		}
		return "";
	}

	/**
	 * Gets the first item name from an equipment-like player slot.
	 *
	 * @param instance player
	 * @param slotName slot name
	 * @return item name
	 */
	private String extractSlotItemName(final Player instance, final String slotName) {
		if (instance != null && slotName != null) {
			if (instance.hasSlot(slotName)) {
				final RPSlot rpslot = instance.getSlot(slotName);
					// traverse all slot items
					for (final RPObject object : rpslot) {
						// is it the right type
						if (object instanceof Item) {
							final Item item = (Item) object;
							return item.getName();
						}
					}
					return null;
			}
			return null;
		}
		return null;
	}

	private String extractName(final Item item) {
		if (item != null) {
			return item.getName();
		}
		return null;
	}

	private String extractSpouseOrNull(final Player instance) {
		if (!instance.hasSlot("!quests")) {
			// first login, Player object has not been fully constructed (fixes https://sourceforge.net/tracker/index.php?func=detail&aid=2854092&group_id=1111&atid=101111 )
			return null;
		}
		if (instance.hasQuest("spouse")) {
			return instance.getQuest("spouse");
		} else {
			return null;
		}
	}

	private String getOutfitColors(final Player player) {
		Map<String, String> colors = player.getOutfitColors();
		if (colors == null) {
			return "";
		}
		StringBuilder res = new StringBuilder();
		res.append(Integer.toHexString(MathHelper.parseIntDefault(colors.get("detail"), 0)));
		res.append("_");
		res.append(Integer.toHexString(MathHelper.parseIntDefault(colors.get("hair"), 0)));
		res.append("_");
		res.append(Integer.toHexString(MathHelper.parseIntDefault(colors.get("head"), 0)));
		res.append("_");
		res.append(Integer.toHexString(MathHelper.parseIntDefault(colors.get("dress"), 0)));
		res.append("_");
		res.append(Integer.toHexString(MathHelper.parseIntDefault(colors.get("skin"), 0)));
		return res.toString();
	}
}
