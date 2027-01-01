/***************************************************************************
 *                   (C) Copyright 2003-2023 - Marauroa                    *
 ***************************************************************************
 ***************************************************************************
 *                                                                         *
 *   This program is free software; you can redistribute it and/or modify  *
 *   it under the terms of the GNU General Public License as published by  *
 *   the Free Software Foundation; either version 2 of the License, or     *
 *   (at your option) any later version.                                   *
 *                                                                         *
 ***************************************************************************/
package games.stendhal.server.entity.player;

import static games.stendhal.common.constants.Actions.AUTOWALK;
import static games.stendhal.common.constants.Actions.MOVE_CONTINUOUS;
import static games.stendhal.server.entity.player.PlayerLootedItemsHandler.LOOTED_ITEMS;

import games.stendhal.common.QuestMarker;
import games.stendhal.common.constants.CombatStat;
import games.stendhal.common.constants.Events;
import games.stendhal.server.core.rule.damage.SurvivalAffixService;
import games.stendhal.server.entity.status.PlayerStatusPersistence;
import marauroa.common.game.Definition;
import marauroa.common.game.Definition.Type;
import marauroa.common.game.RPClass;

/**
 * Handles the RPClass registration.
 */
public class PlayerRPClass {

	/**
	 * Generates the RPClass and specifies slots and attributes.
	 */
	static void generateRPClass() {
		final RPClass player = new RPClass("player");
		player.isA("dressed_entity");

		// Note: text and private_text need to be kept because volatile
		//       attributes have been stored to the database in the past.
		//       And old characters, who logged out in the same turn as a
		//       private_text was set, cannot be loaded without this definition.
		player.addAttribute("text", Type.LONG_STRING, Definition.VOLATILE);
//		player.addAttribute("private_text", Type.LONG_STRING, (byte) (Definition.HIDDEN | Definition.VOLATILE));

		player.addRPEvent(Events.CHAT_OPTIONS, Definition.PRIVATE);
		player.addRPEvent(Events.PRIVATE_TEXT, Definition.PRIVATE);
		player.addRPEvent(Events.PLAYER_LOGGED_ON, Definition.PRIVATE);
		player.addRPEvent(Events.PLAYER_LOGGED_OUT, Definition.PRIVATE);
		player.addRPEvent(Events.TRADE_STATE_CHANGE, Definition.PRIVATE);
		player.addRPEvent(Events.REACHED_ACHIEVEMENT, Definition.PRIVATE);
		player.addRPEvent(Events.BESTIARY, Definition.PRIVATE);
		player.addRPEvent(Events.DROPPEDLIST, Definition.PRIVATE);

		player.addRPEvent(Events.ACHIEVEMENT_LOG, Definition.PRIVATE);
		player.addRPEvent(Events.ITEM_UPGRADE, Definition.PRIVATE);
		player.addRPEvent(Events.AFFIX_REROLL, Definition.PRIVATE);

		player.addAttribute("dead", Type.FLAG, Definition.PRIVATE);
		player.addAttribute(SurvivalAffixService.IRON_RESOLVE_COOLDOWN_ATTRIBUTE, Type.STRING, Definition.HIDDEN);

		player.addAttribute("away", Type.LONG_STRING, Definition.VOLATILE);
		player.addAttribute("grumpy", Type.LONG_STRING, Definition.VOLATILE);

		/* Player movement. */
		player.addAttribute(AUTOWALK, Type.FLAG, Definition.VOLATILE);
		player.addAttribute(MOVE_CONTINUOUS, Type.FLAG, Definition.VOLATILE);

		// Use this for admin menus and usage.
		player.addAttribute("admin", Type.FLAG);
		player.addAttribute("adminlevel", Type.INT);
		player.addAttribute("invisible", Type.FLAG, Definition.HIDDEN);
		player.addAttribute("ghostmode", Type.FLAG);
		player.addAttribute("teleclickmode", Type.FLAG, Definition.HIDDEN);

		player.addAttribute("release", Type.STRING, Definition.PRIVATE);
		player.addAttribute("language", Type.STRING, Definition.PRIVATE);

		player.addAttribute("age", Type.INT, Definition.HIDDEN);

		// Permanent reborn progression. Values are server-side only and are not
		// represented as quest states.
		player.addAttribute("reborns", Type.INT, Definition.HIDDEN);
		player.addAttribute("reborn_rewards", Type.INT, Definition.HIDDEN);
		player.addAttribute("reborn_migration_version", Type.INT, Definition.HIDDEN);
		// One-shot restoration of Deathmatch trophy defense lost in version 1.43.
		player.addAttribute("deathmatch_helmet_recovery_v1", Type.INT, Definition.HIDDEN);
		// Public, volatile mirror used only by clients to draw the reborn badge.
		player.addAttribute(RebornBadgeSynchronizer.ATTR_REBORN_BADGE, Type.INT, Definition.VOLATILE);

		// Store sheep at DB
		player.addRPSlot("#flock", 1, Definition.HIDDEN);
		player.addAttribute("sheep", Type.INT);
		// Store goat at DB
		player.addRPSlot("#goat", 1, Definition.HIDDEN);
		player.addAttribute("goat", Type.INT);

		// Store pets at DB
		player.addRPSlot("#pets", 1, Definition.HIDDEN);
		player.addAttribute("pet", Type.INT);
		player.addAttribute("cat", Type.INT);
		player.addAttribute("owczarek", Type.INT);
		player.addAttribute("owczarek_podhalanski", Type.INT);
		player.addAttribute("baby_dragon", Type.INT);
		player.addAttribute("purple_dragon", Type.INT);

		// Bank system
		player.addRPSlot("bank", 36, Definition.HIDDEN);
		player.addRPSlot("bank_ados", 36, Definition.HIDDEN);
		player.addRPSlot("bank_deniran", 36, Definition.HIDDEN);
		player.addRPSlot("bank_fado", 36, Definition.HIDDEN);
		player.addRPSlot("bank_kirdneh", 36, Definition.HIDDEN);
		player.addRPSlot("bank_magic", 36, Definition.HIDDEN);
		player.addRPSlot("bank_nalwor", 36, Definition.HIDDEN);
		player.addRPSlot("bank_gdansk", 36, Definition.HIDDEN);
		player.addRPSlot("bank_krakow", 36, Definition.HIDDEN);
		player.addRPSlot("bank_zakopane", 36, Definition.HIDDEN);
		player.addRPSlot("zaras_chest_ados", 36, Definition.HIDDEN);
		// Private vault
		player.addRPSlot("vault", 36, Definition.HIDDEN);

		// Kills recorder - needed for quest
		player.addRPSlot("!kills", 1, Definition.HIDDEN);

		// Count looted items
		player.addAttribute(LOOTED_ITEMS, Type.MAP, Definition.HIDDEN);

		// We use this for the buddy system
		player.addRPSlot("!buddy", 1, Definition.PRIVATE);
		// using additionally a proof of concept for buddies here
		player.addAttribute("buddies", Type.MAP, Definition.PRIVATE);

		player.addRPSlot("!ignore", 1, Definition.PRIVATE);
		player.addAttribute("online", Type.LONG_STRING,
				(byte) (Definition.PRIVATE | Definition.VOLATILE));
		player.addAttribute("offline", Type.LONG_STRING,
				(byte) (Definition.PRIVATE | Definition.VOLATILE));

		player.addRPSlot("!quests", 1, Definition.HIDDEN);
		player.addAttribute(QuestMarker.ATTRIBUTE, Type.MAP,
				(byte) (Definition.PRIVATE | Definition.VOLATILE));
		player.addAttribute("compass_unlocked", Type.INT, Definition.PRIVATE);
		player.addAttribute(games.stendhal.common.AdventCalendarAccess.ATTRIBUTE, Type.INT,
				(byte) (Definition.PRIVATE | Definition.VOLATILE));
		player.addAttribute("compass_hidden", Type.INT, Definition.PRIVATE);
		player.addAttribute("compass_tracked", Type.STRING, Definition.PRIVATE);
		player.addAttribute("compass_tracked_title", Type.STRING,
				(byte) (Definition.PRIVATE | Definition.VOLATILE));
		player.addAttribute("compass_available", Type.INT,
				(byte) (Definition.PRIVATE | Definition.VOLATILE));
		player.addAttribute("compass_targets", Type.MAP,
				(byte) (Definition.PRIVATE | Definition.VOLATILE));
		player.addRPSlot("!tutorial", 1, Definition.HIDDEN);

		player.addAttribute("karma", Type.FLOAT, Definition.PRIVATE);
		player.addAttribute(CombatStat.ATTRIBUTE, Type.MAP,
				(byte) (Definition.PRIVATE | Definition.VOLATILE));
		player.addAttribute("tradescore", Type.INT, Definition.PRIVATE);
		player.addAttribute("sentence", Type.STRING, Definition.HIDDEN);

		player.addRPSlot("skills", 1, Definition.HIDDEN);

		// Non-removable while stored ones have values
		player.addRPSlot("!skills", 1,
				(byte) (Definition.HIDDEN | Definition.VOLATILE));

		player.addRPSlot("!visited", 1, Definition.HIDDEN);

		// This is the RPSlot for the spells. It's main purpose is to let us add
		// a GUI for the spells later on.
		player.addRPSlot("spells", 9, Definition.PRIVATE);

		player.addRPSlot("trade", 4);

		// special slot to carry money
		player.addRPSlot("pouch", 1, Definition.PRIVATE);
		// Legacy schema only: needed to deserialize old characters before migration.
		// New players never create this slot; deposits and set swaps are forbidden.
		player.addRPSlot("pouch_set", 1, Definition.PRIVATE);

		// The guild name
		player.addAttribute("guild", Type.STRING);

		// Player features
		player.addAttribute("features", Type.MAP, Definition.PRIVATE);
		// deprecated
		player.addRPSlot("!features", 1, Definition.PRIVATE);

		// Last time this player attacked another player
		player.addAttribute("last_pvp_action_time", Type.FLOAT, Definition.HIDDEN);
		player.addAttribute("last_player_kill_time", Type.FLOAT, Definition.STANDARD);

		player.addRPEvent("transition_graph", Definition.PRIVATE);
		player.addRPEvent("examine", Definition.PRIVATE);
		player.addRPEvent("show_item_list", Definition.PRIVATE);
		player.addRPEvent(Events.OUTFIT_LIST, Definition.PRIVATE);
		player.addRPEvent(Events.VIEW_CHANGE, Definition.PRIVATE);
		player.addRPEvent(Events.GROUP_CHANGE, Definition.PRIVATE);
		player.addRPEvent(Events.GROUP_INVITE, Definition.PRIVATE);
		player.addRPEvent(Events.PROGRESS_STATUS_CHANGE, Definition.PRIVATE);
		player.addRPEvent(Events.GLOBAL_VISUAL, Definition.PRIVATE);

		// Maps
		player.addAttribute("source_usage", Type.MAP, Definition.HIDDEN);

		// client menu override
		player.addAttribute("menu", Type.STRING, Definition.VOLATILE);

		// commerce
		player.addAttribute("npc_purchases", Type.MAP, Definition.PRIVATE);
		player.addAttribute("npc_sales", Type.MAP, Definition.PRIVATE);
		player.addAttribute(EconomyCorrection1432.RECORD, Type.MAP, Definition.HIDDEN);

		// Append new definitions to preserve the numeric codes in character saves.
		player.addRPEvent(Events.PRODUCTION, Definition.PRIVATE);

		// Keep the new event last to preserve existing saved attribute codes.
		player.addRPEvent(Events.NPC_SHOP, Definition.PRIVATE);
		player.addRPEvent(Events.ADMIN_INSPECT, (byte) (Definition.PRIVATE | Definition.VOLATILE));
		// Temporary HP must not change the codes or binary types of saved fields.
		player.addAttribute("modified_hp", Type.INT, Definition.VOLATILE);
		player.addAttribute("life_tide_decay", Type.INT, Definition.VOLATILE);
		player.addRPEvent(Events.ADVENT_CALENDAR, Definition.PRIVATE);

		// Append persisted status fields without changing earlier field and event codes.
		player.addAttribute(PlayerStatusPersistence.POISON,
				Type.LONG_STRING, Definition.HIDDEN);
		player.addAttribute(PlayerStatusPersistence.SHOCK,
				Type.STRING, Definition.HIDDEN);

		player.addAttribute(Events.CHAT_ITEM_ID, Type.STRING, Definition.VOLATILE);
		player.addRPEvent(Events.CHAT_ITEM_PREVIEW, Definition.PRIVATE);
	}
}
