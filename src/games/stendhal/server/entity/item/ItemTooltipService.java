/***************************************************************************
 *                   (C) Copyright 2003-2026 - Stendhal                    *
 ***************************************************************************/
/***************************************************************************
 *                                                                         *
 *   This program is free software; you can redistribute it and/or modify  *
 *   it under the terms of the GNU General Public License as published by  *
 *   the Free Software Foundation; either version 2 of the License, or     *
 *   (at your option) any later version.                                   *
 *                                                                         *
 ***************************************************************************/
package games.stendhal.server.entity.item;

import java.util.Arrays;
import java.util.Collections;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.Locale;
import java.util.Map;
import java.util.Set;

import org.json.simple.JSONValue;

import games.stendhal.common.Constants;
import games.stendhal.common.MarkedScrollLabel;
import games.stendhal.common.constants.GameTiming;
import games.stendhal.common.constants.ItemTooltip;
import games.stendhal.common.constants.Nature;
import games.stendhal.server.core.rule.glyph.GlyphExperienceService;
import games.stendhal.server.core.rule.glyph.GlyphProgressionService;
import games.stendhal.server.core.rule.rarity.LegendaryWeaponAffixService;
import games.stendhal.server.core.rule.rarity.ItemAffixState;
import games.stendhal.server.core.rule.rarity.ItemAffixRerollService;
import games.stendhal.server.core.rule.rarity.AdditionalCombatAffixDefinition;
import games.stendhal.server.core.rule.rarity.EquipmentUtilityAffixDefinition;
import games.stendhal.server.core.rule.rarity.ItemLifestealService;
import games.stendhal.server.entity.status.StatusAttacker;
import games.stendhal.server.entity.status.StatusType;

/** Builds a presentation-safe map of final item statistics for clients. */
public final class ItemTooltipService {
	/* Keep item value calculation/persistence available for future economy UI,
	 * but do not expose it in player-facing tooltips for now. */
	private static final boolean PUBLISH_ITEM_VALUE = false;

	private static final Set<String> WEAPON_CLASSES = Collections.unmodifiableSet(
			new HashSet<String>(Arrays.asList("club", "sword", "dagger",
					"axe", "ranged", "wand", "whip")));
	private static final Set<String> ARMOUR_CLASSES = Collections.unmodifiableSet(
			new HashSet<String>(Arrays.asList("armor", "shield", "helmet",
					"cloak", "boots", "glove", "gloves", "legs", "belt", "belts")));
	private static final Set<String> ACCESSORY_CLASSES = Collections.unmodifiableSet(
			new HashSet<String>(Arrays.asList("ring", "necklace")));
	private static final Set<String> EQUIPMENT_SLOTS = Collections.unmodifiableSet(
			new HashSet<String>(Arrays.asList(Constants.EQUIPMENT_SLOTS)));

	private ItemTooltipService() {
		// utility class
	}

	/** Build a detached display copy. Only a shop needs the original item data and owner. */
	public static String snapshot(final Item source, final boolean forShop) {
		// Rebuilding a live item's tooltip would create perception deletions.
		final Item item = (Item) source.clone();
		update(item);
		final Map<String, Object> fields = new LinkedHashMap<>();
		for (final String key : new String[] {"name", "class", "subclass", "rarity_id", "improve", "max_improves"}) {
			if (item.has(key)) {
				fields.put(key, item.get(key));
			}
		}
		if (forShop) {
			for (final String key : new String[] {"itemdata", "bound"}) {
				if (item.has(key)) {
					fields.put(key, item.get(key));
				}
			}
		} else {
			fields.put("quantity", item.getQuantity());
			if (item.has("dest") && "scroll".equals(item.getItemClass())) {
				fields.put("dest", item.get("dest"));
				fields.put(MarkedScrollLabel.ATTRIBUTE, MarkedScrollLabel.getLabel(item));
			}
		}
		if (item.hasMap(ItemTooltip.ATTRIBUTE)) {
			fields.put(ItemTooltip.ATTRIBUTE, item.getMap(ItemTooltip.ATTRIBUTE));
		}
		return JSONValue.toJSONString(fields);
	}

	public static void update(final Item item) {
		if (item == null) {
			return;
		}

		if (item.hasMap(ItemTooltip.ATTRIBUTE)) {
			// removeMap only schedules deletion until the next RPObject reset.
			// Clear entries now so rebuilding this map cannot retain old effects.
			for (final String key : new HashSet<String>(item.getMap(ItemTooltip.ATTRIBUTE).keySet())) {
				item.remove(ItemTooltip.ATTRIBUTE, key);
			}
		}

		put(item, ItemTooltip.CATEGORY, resolveCategory(item));
		final String rerolled = ItemAffixRerollService.state(item).get("locked");
		if (rerolled != null && ItemAffixState.has(item, rerolled)) {
			put(item, ItemTooltip.REROLLED_AFFIX, rerolled);
		}
		publishEquipmentSlots(item);
		// Publish computed zero too, so clients do not fall back to raw penalties
		// that have already been cancelled by upgrades or deterioration.
		if (item.has("atk")) {
			put(item, ItemTooltip.ATTACK, Integer.toString(displayedAttack(item)));
		}
		if (item.has("ratk")) {
			put(item, ItemTooltip.RANGED_ATTACK,
					Integer.toString(item.getAttributeWithUpgrade("ratk", 0)));
		}
		putPositiveInt(item, ItemTooltip.DAMAGE_MIN, item.getDamageMin());
		putPositiveInt(item, ItemTooltip.DAMAGE_MAX, item.getDamageMax());
		if (item.has("atk") || item.has("ratk")) {
			final int attackRate = item.getAttackRate();
			putPositiveInt(item, ItemTooltip.ATTACK_RATE, attackRate);
			if (attackRate > 0) {
				final double interval = attackRate * GameTiming.SECONDS_PER_TURN;
				put(item, ItemTooltip.ATTACK_INTERVAL_SECONDS,
						Double.toString(interval));
				put(item, ItemTooltip.ATTACKS_PER_SECOND,
						Double.toString(1.0 / interval));
			}
		}
		putPositiveInt(item, ItemTooltip.DEFENSE, displayedDefense(item));
		for (final Map.Entry<Nature, Double> entry
				: item.getSusceptibilities().entrySet()) {
			final int resistance = (int) Math.round(
					200.0 - (100.0 * entry.getValue().doubleValue()));
			put(item, ItemTooltip.RESISTANCE_PREFIX
					+ entry.getKey().name().toLowerCase(Locale.ROOT),
					Integer.toString(resistance));
		}
		putPositiveInt(item, ItemTooltip.RANGE, displayedRange(item));
		if (item instanceof StatusResistantItem) {
			final StatusResistantItem resistantItem = (StatusResistantItem) item;
			// Tooltips may be refreshed before subclass construction has finished.
			if (resistantItem.getStatusResistancesList() != null) {
				for (final StatusType type : StatusType.values()) {
					final double resistance = resistantItem.getStatusResistanceValue(type);
					if (resistance > 0.0) {
						put(item, ItemTooltip.STATUS_RESISTANCE_PREFIX + type.getName(),
								Double.toString(resistance));
					}
				}
			}
		}

		copyDouble(item, "lifesteal", ItemTooltip.LIFESTEAL);
		if (item.has("lifesteal")) {
			final double value = item.getDouble("lifesteal");
			final double affix = ItemAffixState.has(item, "lifesteal")
					? Double.parseDouble(ItemAffixState.getValues(item).get("lifesteal")) : 0.0;
			put(item, ItemTooltip.BASE_LIFESTEAL, Double.toString(value - affix));
			put(item, ItemTooltip.AFFIX_LIFESTEAL, Double.toString(affix));
			put(item, ItemTooltip.EFFECTIVE_LIFESTEAL,
					Double.toString(ItemLifestealService.getEffectiveLifesteal(item)));
			copyInt(item, ItemLifestealService.EFFECTIVENESS, ItemTooltip.LIFESTEAL_EFFECTIVENESS);
		}
		copyDouble(item, ItemTooltip.PARRY_CHANCE, ItemTooltip.PARRY_CHANCE);
		copyDouble(item, ItemTooltip.ARMOR_PENETRATION,
				ItemTooltip.ARMOR_PENETRATION);
		copyDouble(item, ItemTooltip.CRITICAL_DAMAGE_BONUS,
				ItemTooltip.CRITICAL_DAMAGE_BONUS);
		copyDouble(item, ItemTooltip.BLEED_ON_HIT, ItemTooltip.BLEED_ON_HIT);
		copyDouble(item, ItemTooltip.LEGENDARY_DEEP_WOUNDS,
				ItemTooltip.LEGENDARY_DEEP_WOUNDS);
		copyDouble(item, ItemTooltip.LEGENDARY_ARMOR_BREAKER,
				ItemTooltip.LEGENDARY_ARMOR_BREAKER);
		copyDouble(item, ItemTooltip.LEGENDARY_LONGSHOT,
				ItemTooltip.LEGENDARY_LONGSHOT);
		copyDouble(item, ItemTooltip.LEGENDARY_EXECUTIONER,
				ItemTooltip.LEGENDARY_EXECUTIONER);
		copyDouble(item, ItemTooltip.LEGENDARY_DUEL_MASTER,
				ItemTooltip.LEGENDARY_DUEL_MASTER);
		copyDouble(item, ItemTooltip.LEGENDARY_CRUSHING_BLOW,
				ItemTooltip.LEGENDARY_CRUSHING_BLOW);
		copyDouble(item, ItemTooltip.LEGENDARY_STUNNING_FORCE,
				ItemTooltip.LEGENDARY_STUNNING_FORCE);
		copyDouble(item, ItemTooltip.LEGENDARY_BINDING_STRIKE,
				ItemTooltip.LEGENDARY_BINDING_STRIKE);
		copyDouble(item, ItemTooltip.LEGENDARY_MERCILESS_REACH,
				ItemTooltip.LEGENDARY_MERCILESS_REACH);
		copyDouble(item, ItemTooltip.LEGENDARY_FALCON_EYE,
				ItemTooltip.LEGENDARY_FALCON_EYE);
		copyDouble(item, ItemTooltip.LEGENDARY_FIRST_SALVO,
				ItemTooltip.LEGENDARY_FIRST_SALVO);
		copyDouble(item, ItemTooltip.LEGENDARY_POWER_OVERLOAD,
				ItemTooltip.LEGENDARY_POWER_OVERLOAD);
		copyDouble(item, ItemTooltip.LEGENDARY_ARCANE_FOCUS,
				ItemTooltip.LEGENDARY_ARCANE_FOCUS);
		copyInt(item, ItemTooltip.LEGENDARY_BASTION_BONUS,
				ItemTooltip.LEGENDARY_BASTION_BONUS);
		copyDouble(item, ItemTooltip.LEGENDARY_WALL_OF_GORD,
				ItemTooltip.LEGENDARY_WALL_OF_GORD);
		copyDouble(item, ItemTooltip.LEGENDARY_IRON_WILL,
				ItemTooltip.LEGENDARY_IRON_WILL);
		copyDouble(item, ItemTooltip.LEGENDARY_UNYIELDING_PROTECTION,
				ItemTooltip.LEGENDARY_UNYIELDING_PROTECTION);
		copyInt(item, ItemTooltip.LEGENDARY_RELIC_POWER,
				ItemTooltip.LEGENDARY_RELIC_POWER);
		copyDouble(item, ItemTooltip.LEGENDARY_HERO_EYE,
				ItemTooltip.LEGENDARY_HERO_EYE);
		copyDouble(item, ItemTooltip.LEGENDARY_GUARDIAN_SEAL,
				ItemTooltip.LEGENDARY_GUARDIAN_SEAL);
		copyDouble(item, ItemTooltip.EXECUTE_DAMAGE, ItemTooltip.EXECUTE_DAMAGE);
		copyDouble(item, ItemTooltip.POISON_ON_HIT, ItemTooltip.POISON_ON_HIT);
		copyDouble(item, ItemTooltip.DISTANCE_DAMAGE, ItemTooltip.DISTANCE_DAMAGE);
		copyInt(item, ItemTooltip.FLAT_ATTACK_BONUS,
				ItemTooltip.AFFIX_FLAT_ATTACK_BONUS);
		copyInt(item, ItemTooltip.FLAT_DEFENSE_BONUS,
				ItemTooltip.AFFIX_FLAT_DEFENSE_BONUS);
		copyDouble(item, ItemTooltip.SPIKED_PLATING, ItemTooltip.SPIKED_PLATING);
		copyDouble(item, ItemTooltip.HUNTER_MARK, ItemTooltip.HUNTER_MARK);
		copyDouble(item, ItemTooltip.GIANT_SLAYER, ItemTooltip.GIANT_SLAYER);
		copyDouble(item, ItemTooltip.ARMOR_CRUSHING, ItemTooltip.ARMOR_CRUSHING);
		copyDouble(item, ItemTooltip.CRITICAL_HARDENING, ItemTooltip.CRITICAL_HARDENING);
		copyDouble(item, ItemTooltip.LEGENDARY_CLEAVE, ItemTooltip.LEGENDARY_CLEAVE);
		copyDouble(item, ItemTooltip.LEGENDARY_TENACITY, ItemTooltip.LEGENDARY_TENACITY);
		copyDouble(item, ItemTooltip.LEGENDARY_BREACH, ItemTooltip.LEGENDARY_BREACH);
		copyDouble(item, ItemTooltip.LEGENDARY_QUICK_RECOVERY, ItemTooltip.LEGENDARY_QUICK_RECOVERY);
		copyDouble(item, ItemTooltip.LEGENDARY_LIFE_TIDE, ItemTooltip.LEGENDARY_LIFE_TIDE);
		for (final AdditionalCombatAffixDefinition affix : AdditionalCombatAffixDefinition.values()) {
			final double value = affix.value(item);
			if (value > 0.0) {
				put(item, affix.getId(), Double.toString(value));
			}
		}
		for (final EquipmentUtilityAffixDefinition affix : EquipmentUtilityAffixDefinition.values()) {
			final double value = affix.value(item);
			if (value > 0.0) {
				put(item, affix.getId(), Double.toString(value));
			}
		}
		copyDouble(item, ItemTooltip.RESIST_POISONED, ItemTooltip.RESIST_POISONED);
		copyDouble(item, ItemTooltip.RESIST_BLEEDING, ItemTooltip.RESIST_BLEEDING);
		copyDouble(item, ItemTooltip.RESIST_SHOCKED, ItemTooltip.RESIST_SHOCKED);
		copyDouble(item, ItemTooltip.RESIST_CONFUSED, ItemTooltip.RESIST_CONFUSED);
		copyDouble(item, ItemTooltip.RESIST_HEAVY, ItemTooltip.RESIST_HEAVY);
		copyDouble(item, ItemTooltip.RESIST_STUNNED, ItemTooltip.RESIST_STUNNED);
		copyDouble(item, "accuracy_bonus", ItemTooltip.ACCURACY_BONUS);
		copyInt(item, "skill_atk", ItemTooltip.SKILL_ATTACK);
		copyDouble(item, "atk_additional_bonus", ItemTooltip.ATTACK_BONUS);
		copyDouble(item, "def_additional_bonus", ItemTooltip.DEFENSE_BONUS);
		copyDouble(item, item.has("glyph_attack_rate_reduction")
                ? "glyph_attack_rate_reduction" : "rate_increase", ItemTooltip.RATE_INCREASE);
		copyDouble(item, "critical_chance", ItemTooltip.CRITICAL_CHANCE);
		copyDouble(item, "critical_additional_bonus", ItemTooltip.CRITICAL_BONUS);
		copyDouble(item, "lifesteal_increase", ItemTooltip.LIFESTEAL_INCREASE);
		copyDouble(item, ItemTooltip.CRITICAL_BONUS_REDUCTION, ItemTooltip.CRITICAL_BONUS_REDUCTION);
		copyDouble(item, ItemTooltip.OUT_OF_COMBAT_REGEN, ItemTooltip.OUT_OF_COMBAT_REGEN);
		copyDouble(item, ItemTooltip.OUT_OF_COMBAT_REGEN_CAP, ItemTooltip.OUT_OF_COMBAT_REGEN_CAP);
		if (item.has(ItemTooltip.GLYPH_LEVEL)
				&& GlyphProgressionService.isUpgradeable(item)) {
			put(item, ItemTooltip.GLYPH_LEVEL, Integer.toString(
					GlyphProgressionService.getLevel(item)));
		}
		copyDouble(item, ItemTooltip.CONSUMABLE_HEALING_BONUS, ItemTooltip.CONSUMABLE_HEALING_BONUS);
		copyDouble(item, ItemTooltip.PHYSICAL_DODGE_CHANCE, ItemTooltip.PHYSICAL_DODGE_CHANCE);
		copyDouble(item, ItemTooltip.LOW_HEALTH_DAMAGE_REDUCTION, ItemTooltip.LOW_HEALTH_DAMAGE_REDUCTION);
		copyDouble(item, ItemTooltip.NIGHTMARE_CHANCE, ItemTooltip.NIGHTMARE_CHANCE);
		if (GlyphExperienceService.isKnowledgeGlyph(item)) {
			put(item, ItemTooltip.COMBAT_EXPERIENCE_BONUS, Integer.toString(
					GlyphExperienceService.BONUS_PERCENT));
		}
		copyInt(item, "health", ItemTooltip.HEALTH);
		copyInt(item, "min_level", ItemTooltip.MIN_LEVEL);
		copyInt(item, "min_use", ItemTooltip.MIN_USE);
		copyInt(item, Item.UPGRADE_LEVEL_ATTRIBUTE, ItemTooltip.UPGRADE_LEVEL);
		copyInt(item, Item.MAX_UPGRADE_LEVEL_ATTRIBUTE,
				ItemTooltip.MAX_UPGRADE_LEVEL);
		copyInt(item, "durability", ItemTooltip.DURABILITY);
		copyInt(item, "uses", ItemTooltip.USES);
		publishConsumableHealing(item);
		publishConsumablePoison(item);
		if (item instanceof RingOfTeleportation) {
			// Keep an empty value after use to avoid a contained-object deletion delta.
			put(item, ItemTooltip.SAVED_POSITION,
					((RingOfTeleportation) item).getSavedPositionForTooltip());
		}

		if (PUBLISH_ITEM_VALUE && item.getValue() > 0) {
			put(item, ItemTooltip.VALUE, Integer.toString(item.getValue()));
		}
		if (item.getDamageType() != null) {
			put(item, ItemTooltip.DAMAGE_TYPE,
					item.getDamageType().name().toLowerCase());
		}

		final StringBuilder statuses = new StringBuilder();
		for (final StatusAttacker attacker : item.getStatusAttackers()) {
			appendStatus(statuses, attacker.getStatusName());
		}
		if (statuses.length() > 0) {
			put(item, ItemTooltip.STATUS_ATTACK, statuses.toString());
		}
	}

	private static void publishConsumablePoison(final Item item) {
		if (!(item instanceof Food) && !(item instanceof Drink)) {
			return;
		}
		final ConsumableItem consumable = (ConsumableItem) item;
		final String name = item.getName() == null ? "" : item.getName();
		// These are routed to other feeders even when they have negative regen.
		if (item instanceof StatusHealer || name.contains("eliksir") || name.contains("mana")) {
			return;
		}
		final long amount = -(long) consumable.getAmount();
		final long damage = -(long) consumable.getRegen();
		final int frequency = consumable.getFrecuency();
		if (amount <= 0 || damage <= 0 || frequency <= 0) {
			return;
		}
		final double frequencySeconds = frequency * GameTiming.SECONDS_PER_TURN;
		// PoisonStatus consumes a partial final tick when the total is not divisible.
		final long ticks = (amount + damage - 1L) / damage;
		put(item, ItemTooltip.CONSUMABLE_POISON_AMOUNT, Long.toString(amount));
		put(item, ItemTooltip.CONSUMABLE_POISON_DAMAGE, Long.toString(damage));
		put(item, ItemTooltip.CONSUMABLE_POISON_FREQUENCY_SECONDS,
				Double.toString(frequencySeconds));
		put(item, ItemTooltip.CONSUMABLE_POISON_DURATION_SECONDS,
				Double.toString(ticks * frequencySeconds));
	}

	private static void publishConsumableHealing(final Item item) {
		if (!(item instanceof ConsumableItem)) {
			return;
		}
		final ConsumableItem consumable = (ConsumableItem) item;
		final int amount = consumable.getAmount();
		if (amount <= 0) {
			return;
		}

		final String itemName = item.getName() == null ? ""
				: item.getName().toLowerCase(Locale.ROOT);
		if (itemName.contains("eliksir")) {
			put(item, ItemTooltip.CONSUMABLE_HEALING_AMOUNT,
					Integer.toString(amount));
			put(item, ItemTooltip.CONSUMABLE_HEALING_INSTANT, "true");
			return;
		}
		if ((!(item instanceof Food) && !(item instanceof Drink))
				|| itemName.contains("mana")) {
			return;
		}

		final int regen = consumable.getRegen();
		final int frequency = consumable.getFrecuency();
		if (regen <= 0 || frequency <= 0) {
			return;
		}
		put(item, ItemTooltip.CONSUMABLE_HEALING_REGEN,
				Integer.toString(regen));
		final double frequencySeconds = frequency * GameTiming.SECONDS_PER_TURN;
		put(item, ItemTooltip.CONSUMABLE_HEALING_FREQUENCY_SECONDS,
				Double.toString(frequencySeconds));
		final long healingTicks = ((long) amount + regen - 1L) / regen;
		final double durationSeconds = healingTicks * frequencySeconds;
		put(item, ItemTooltip.CONSUMABLE_HEALING_DURATION_SECONDS,
				Double.toString(durationSeconds));
	}

	private static void publishEquipmentSlots(final Item item) {
		final StringBuilder slots = new StringBuilder();
		for (final String slot : item.getPossibleSlots()) {
			if (!EQUIPMENT_SLOTS.contains(slot)) {
				continue;
			}
			if (slots.length() > 0) {
				slots.append(';');
			}
			slots.append(slot);
		}
		if (slots.length() > 0) {
			put(item, ItemTooltip.EQUIPMENT_SLOTS, slots.toString());
		}
	}

	private static int displayedAttack(final Item item) {
		int attack = item.getAttributeWithUpgrade("atk", 0);
		attack -= intAttribute(item, ItemTooltip.FLAT_ATTACK_BONUS);
		attack -= intAttribute(item, ItemTooltip.LEGENDARY_RELIC_POWER);
		return attack;
	}

	private static int displayedDefense(final Item item) {
		int defense = item.getAttributeWithUpgrade("def", 0);
		defense -= intAttribute(item, ItemTooltip.FLAT_DEFENSE_BONUS);
		defense -= intAttribute(item, ItemTooltip.LEGENDARY_BASTION_BONUS);
		return Math.max(0, defense);
	}

	private static int displayedRange(final Item item) {
		int range = item.getRange();
		if (item.has(ItemTooltip.LEGENDARY_MERCILESS_REACH)) {
			range -= LegendaryWeaponAffixService.MERCILESS_REACH_RANGE_BONUS;
		}
		return Math.max(0, range);
	}

	private static int intAttribute(final Item item, final String attribute) {
		return item.has(attribute) ? item.getInt(attribute) : 0;
	}

	private static void appendStatus(final StringBuilder statuses,
			final String status) {
		if (status == null || status.length() == 0) {
			return;
		}
		if (statuses.length() > 0) {
			statuses.append(';');
		}
		statuses.append(status);
	}

	private static String resolveCategory(final Item item) {
		if (item.has(ItemTooltip.CATEGORY_OVERRIDE)) {
			final String override = item.get(ItemTooltip.CATEGORY_OVERRIDE);
			if (ItemTooltip.isValidCategory(override)) {
				return override;
			}
		}
		final String itemClass = item.getItemClass();
		if (WEAPON_CLASSES.contains(itemClass)) {
			return ItemTooltip.CATEGORY_WEAPON;
		}
		if (ARMOUR_CLASSES.contains(itemClass)) {
			return ItemTooltip.CATEGORY_ARMOUR;
		}
		if (ACCESSORY_CLASSES.contains(itemClass)) {
			return ItemTooltip.CATEGORY_ACCESSORY;
		}
		return ItemTooltip.CATEGORY_OTHER;
	}

	private static void putPositiveInt(final Item item, final String key,
			final int value) {
		if (value > 0) {
			put(item, key, Integer.toString(value));
		}
	}

	private static void copyInt(final Item item, final String source,
			final String target) {
		if (item.has(source)) {
			put(item, target, Integer.toString(item.getInt(source)));
		}
	}

	private static void copyDouble(final Item item, final String source,
			final String target) {
		if (item.has(source)) {
			put(item, target, Double.toString(item.getDouble(source)));
		}
	}

	private static void put(final Item item, final String key,
			final String value) {
		item.put(ItemTooltip.ATTRIBUTE, key, value);
	}
}
