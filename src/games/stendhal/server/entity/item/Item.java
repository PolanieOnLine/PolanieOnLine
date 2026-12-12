/***************************************************************************
 *                   (C) Copyright 2003-2024 - Marauroa                    *
 ***************************************************************************
 ***************************************************************************
 *                                                                         *
 *   This program is free software; you can redistribute it and/or modify  *
 *   it under the terms of the GNU General Public License as published by  *
 *   the Free Software Foundation; either version 2 of the License, or     *
 *   (at your option) any later version.                                   *
 *                                                                         *
 ***************************************************************************/
package games.stendhal.server.entity.item;

import static games.stendhal.server.core.engine.Translate.getText;

import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.LinkedList;
import java.util.List;
import java.util.Map;
import java.util.Map.Entry;
import java.util.function.Predicate;

import org.apache.log4j.Logger;

import com.google.common.collect.ImmutableList;
import com.google.common.collect.ImmutableList.Builder;

import games.stendhal.common.MarkedScrollLabel;
import games.stendhal.common.Rand;
import games.stendhal.common.constants.ItemRarity;
import games.stendhal.common.constants.Nature;
import games.stendhal.common.constants.Testing;
import games.stendhal.server.core.engine.ItemLogger;
import games.stendhal.server.core.engine.SingletonRepository;
import games.stendhal.server.core.rule.damage.LifeTideService;
import games.stendhal.server.core.rule.damage.HuntingAffixService;
import games.stendhal.server.core.rule.rarity.AdditionalCombatAffixDefinition;
import games.stendhal.server.core.events.EquipListener;
import games.stendhal.server.core.events.TurnListener;
import games.stendhal.server.core.events.UseListener;
import games.stendhal.server.entity.PassiveEntity;
import games.stendhal.server.entity.RPEntity;
import games.stendhal.server.entity.item.behavior.UseBehavior;
import games.stendhal.server.entity.mapstuff.spawner.PassiveEntityRespawnPoint;
import games.stendhal.server.entity.player.Player;
import games.stendhal.server.core.rule.damage.TacticalAffixCombatService;
import games.stendhal.server.core.rule.rarity.WeaponAffixService;
import games.stendhal.server.entity.status.StatusAttacker;
import games.stendhal.server.entity.status.StatusType;
import games.stendhal.server.util.TimeUtil;
import marauroa.common.game.Definition;
import marauroa.common.game.Definition.Type;
import marauroa.common.game.RPClass;
import marauroa.common.game.RPObject;
import marauroa.common.game.RPSlot;

/**
 * This is an item.
 */
public class Item extends PassiveEntity implements TurnListener, EquipListener,
	UseListener {
	/** Persistent/wire attribute containing a stable rarity identifier. */
	public static final String RARITY_ID = "rarity_id";
	/** Persistent hidden map of the exact multipliers applied to this instance. */
	public static final String RARITY_MODIFIERS = "rarity_modifiers";
	/** Persistent hidden profile identifier used when the instance was created. */
	public static final String RARITY_PROFILE = "rarity_profile";
	/** Last definition description, separate from an instance's personal text. */
	public static final String DEFINITION_DESCRIPTION = "definition_description";
	/** Persistent instance value after the rarity multiplier. */
	public static final String VALUE = "value";
	/** Legacy persistent key for the current item upgrade level. */
	public static final String UPGRADE_LEVEL_ATTRIBUTE = "improve";
	/** Legacy XML/wire key for the maximum item upgrade level. */
	public static final String MAX_UPGRADE_LEVEL_ATTRIBUTE = "max_improves";

	private static final int DEFAULT_ATTACK_RATE = 5;

	/**
	 * max degree of deterioration
	 */
	private static final int MAX_DETERIORATION = 100;

	/**
	 * default value for deterioration implies each item is okay if ne
	 */
	private static final int DEFAULT_DETERIORATION = 0;

	/**
	 * mean time an item is constantly usable in hours
	 */
	private static final long MEAN_LIFETIME = 12 * TimeUtil.MILLISECONDS_IN_HOUR;

	// 10 minutes
	public static final int DEGRADATION_TIMEOUT = 10 * TimeUtil.SECONDS_IN_MINUTE;


	/** list of possible slots for this item. */
	private List<String> possibleSlots;

	/**
	 * The plant grower where this item was grown, until it has been picked.
	 * null if it wasn't grown by a plant grower, or if it has already been
	 * picked.
	 */
	private PassiveEntityRespawnPoint plantGrower;

	private double weight;

	/** The damage type of weapons */
	private Nature damageType = Nature.CUT;
	private ImmutableList<StatusAttacker> statusAttackers = ImmutableList.of();
	private Map<Nature, Double> susceptibilities;

	private boolean fromCorpse = false;

	/**
	 * Use behavior implementation, or <code>null</code> if the item does not
	 * have any, or if the behavior is implemented in a subclass.
	 */
	private UseBehavior useBehavior;

	/* Definition metadata. It is deliberately not an RP attribute: only the
	 * resulting rarity and modifiers belong to a persisted item instance. */
	private Boolean rarityEnabledOverride;
	private String rarityProfile = "default";
	private int definitionValue;
	private double definitionLifesteal;

	/**
	 *
	 * Creates a new Item.
	 *
	 * @param name
	 *            name of item
	 * @param clazz
	 *            class (or type) of item
	 * @param subclass
	 *            subclass of this item
	 * @param attributes
	 *            attributes (like attack). may be empty or <code>null</code>
	 */
	public Item(final String name, final String clazz, final String subclass,
			final Map<String, String> attributes) {
		this();

		setEntityClass(clazz);
		setEntitySubclass(subclass);

		put("name", name);

		if (attributes != null) {
			// store all attributes
			for (final Entry<String, String> entry : attributes.entrySet()) {
				put(entry.getKey(), entry.getValue());
			}
		}

		definitionLifesteal = has("lifesteal") ? getDouble("lifesteal") : 0.0;
		update();
	}

	/** Authored value, retained separately from saved rolls and affixes. */
	public double getDefinitionLifesteal() {
		return definitionLifesteal;
	}

	/** no public 'default' item. */
	private Item() {
		setRPClass("item");
		put("type", "item");
		possibleSlots = new LinkedList<String>();
		update();
	}

	/**
	 * copy constructor.
	 *
	 * @param item
	 *            item to copy
	 */
	public Item(final Item item) {
		super(item);
		setRPClass("item");
		possibleSlots = new ArrayList<String>(item.possibleSlots);
		weight = item.weight;
		damageType = item.damageType;
		susceptibilities = item.susceptibilities;
		rarityEnabledOverride = item.rarityEnabledOverride;
		rarityProfile = item.rarityProfile;
		definitionValue = item.definitionValue;
		definitionLifesteal = item.definitionLifesteal;
	}

	public static void generateRPClass() {
		final RPClass entity = new RPClass("item");
		entity.isA("entity");

		// class, sword/armor/...
		entity.addAttribute("class", Type.STRING);

		// subclass, long sword/leather/armor/...
		entity.addAttribute("subclass", Type.STRING);

		// name of item (ie 'Kings Sword')
		entity.addAttribute("name", Type.STRING);

		// Some items have attack values
		entity.addAttribute("atk", Type.SHORT, Definition.HIDDEN);

		// Some items have ranged attack values
		entity.addAttribute("ratk", Type.SHORT, Definition.HIDDEN);

		// Optional per-hit weapon damage range. Legacy items fall back to atk/ratk.
		entity.addAttribute("damage_min", Type.SHORT, Definition.HIDDEN);
		entity.addAttribute("damage_max", Type.SHORT, Definition.HIDDEN);

		// alters weapon accuracy by a percentage
		entity.addAttribute("accuracy_bonus", Type.FLOAT, Definition.HIDDEN);

		// Some items indicate how often you can attack.
		entity.addAttribute("rate", Type.SHORT, Definition.HIDDEN);

		// Some items have defense values
		entity.addAttribute("def", Type.SHORT, Definition.HIDDEN);

		//Some items can be damaged in combat or during use. This rises the degree of deterioration
		entity.addAttribute("deterioration", Type.INT, (byte) (Definition.HIDDEN | Definition.VOLATILE));

		// Some items(food) have amount of something
		// (a bottle, a piece of meat).
		entity.addAttribute("amount", Type.INT);

		// Some items (range weapons, ammunition, missiles, magia)
		// have a range.
		entity.addAttribute("range", Type.SHORT, Definition.HIDDEN);

		// Some items(food) have regeneration
		entity.addAttribute("regen", Type.INT, Definition.HIDDEN);

		// Some items(food) have regeneration speed
		entity.addAttribute("frequency", Type.INT, Definition.HIDDEN);

		// Some items(Stackable) have quantity
		entity.addAttribute("quantity", Type.INT);

		// Some items (Stackable) have maximum quantity
		entity.addAttribute("max_quantity", Type.INT, Definition.HIDDEN);

		// Some items have minimum use level values
		entity.addAttribute("min_use", Type.INT, Definition.HIDDEN);

		// Some items have minimum level to prevent spoiling
		// the fun for new players
		entity.addAttribute("min_level", Type.INT, Definition.HIDDEN);

		// Used for compatibility with existing database objects, has been replaced by itemdata
		entity.addAttribute("infostring", Type.STRING, Definition.HIDDEN);

		// To store addAttributeitional info with an item
		entity.addAttribute("itemdata", Type.STRING, Definition.HIDDEN);

		// Some items have individual values
		entity.addAttribute("persistent", Type.SHORT, Definition.HIDDEN);

		// Rarity is visible to clients; exact generation inputs stay server-side.
		entity.addAttribute(RARITY_ID, Type.STRING);
		entity.addAttribute(RARITY_MODIFIERS, Type.MAP, Definition.HIDDEN);
		entity.addAttribute(RARITY_PROFILE, Type.STRING, Definition.HIDDEN);
		entity.addAttribute(games.stendhal.server.core.rule.rarity.ItemAffixRerollService.ATTRIBUTE, Type.MAP, Definition.HIDDEN);
		entity.addAttribute(DEFINITION_DESCRIPTION, Type.STRING, Definition.HIDDEN);
		entity.addAttribute(VALUE, Type.INT);

		// Some items have lifesteal values
		entity.addAttribute("lifesteal", Type.FLOAT, Definition.HIDDEN);
		entity.addAttribute("lifesteal_effectiveness", Type.INT, Definition.HIDDEN);
		entity.addAttribute("lifesteal_version", Type.INT, Definition.HIDDEN);
		entity.addAttribute("lifesteal_legacy", Type.MAP, Definition.HIDDEN);

		// Items that protect against poisoning
		entity.addAttribute("antipoison", Type.FLOAT, (byte) (Definition.HIDDEN | Definition.VOLATILE));

		// Consumable items the heas status effects
		entity.addAttribute("immunization", Type.STRING, (byte) (Definition.HIDDEN | Definition.VOLATILE));

		// Some glyph items new attributes
		// Extra player attack bonus, affecting the player's overall attack strength.
		entity.addAttribute("skill_atk", Type.SHORT, Definition.HIDDEN);
		// Additional bonus to attack damage, applied as a floating-point value.
		entity.addAttribute("atk_additional_bonus", Type.FLOAT, Definition.HIDDEN);
		// Additional bonus to critical hit damage, applied as a floating-point value.
		entity.addAttribute("critical_additional_bonus", Type.FLOAT, Definition.HIDDEN);
		// Additional bonus to defense, enhancing the player's protective capabilities.
		entity.addAttribute("def_additional_bonus", Type.FLOAT, Definition.HIDDEN);
		// Keep the persisted legacy type: existing character blobs contain shorts.
		entity.addAttribute("rate_increase", Type.SHORT, Definition.HIDDEN);
		// Chance to land a critical hit, represented as a floating-point value that enhances damage potential.
		entity.addAttribute("critical_chance", Type.FLOAT, Definition.HIDDEN);
		// Increase in lifesteal effect, allowing the player to regain health based on dealt damage, expressed as a floating-point value.
		entity.addAttribute("lifesteal_increase", Type.FLOAT, Definition.HIDDEN);
		// Extra health provided by glyphs, helping to boost the player's survivability.
		entity.addAttribute("health", Type.SHORT, Definition.HIDDEN);
		for (String effect : new String[] { "critical_bonus_reduction",
				"out_of_combat_regen", "consumable_healing_bonus",
				"physical_dodge_chance", "low_health_damage_reduction", "nightmare_chance" }) {
			entity.addAttribute(effect, Type.FLOAT, Definition.HIDDEN);
		}

		// Some items are quest rewards that other players
		// don't deserve. Not hidden because the client uses it for an anti
		// theft hack
		entity.addAttribute("bound", Type.STRING);

		// Some items should not be dropped on death
		entity.addAttribute("undroppableondeath", Type.SHORT, Definition.HIDDEN);

		// Offers life support for certain environments (e. g. scuba gear)
		entity.addAttribute("life_support", Type.STRING, Definition.HIDDEN);

		// Unique database ID for logging
		entity.addAttribute("logid", Type.INT, Definition.HIDDEN);

		// Name of the container slot, if the item has one
		entity.addAttribute("slot_name", Type.STRING, (byte) (Definition.HIDDEN | Definition.VOLATILE));

		// Size of the container slot, if the item has one, and the size is
		// other than the default
		entity.addAttribute("slot_size", Type.STRING, Definition.VOLATILE);

		// Container slot
		entity.addRPSlot("content", -1, Definition.PRIVATE);

		// True for items that should be bound automatically at loot (or login)
		entity.addAttribute("autobind", Type.FLAG, (byte) (Definition.HIDDEN | Definition.VOLATILE));

		// number of times item can be used before chance of break ({@code BreakableWeapon})
		entity.addAttribute("durability", Type.INT, Definition.VOLATILE);
		// current number of times item has been used
		entity.addAttribute("uses", Type.INT);

		entity.addAttribute(MAX_UPGRADE_LEVEL_ATTRIBUTE, Type.INT,
				Definition.VOLATILE);
		entity.addAttribute(UPGRADE_LEVEL_ATTRIBUTE, Type.INT);

		entity.addAttribute("statusattack", Type.STRING, Definition.HIDDEN);

		// player that owns the item
		entity.addAttribute("owner", Type.STRING, Definition.HIDDEN);

		// name of itemset
		entity.addAttribute("itemset", Type.STRING);

		// sound played when item is used
		entity.addAttribute("use_sound", Type.STRING, Definition.VOLATILE);

		// marked scroll
		entity.addAttribute("dest", Type.STRING, Definition.VOLATILE);

		// state (e. g. broken)
		entity.addAttribute("state", Type.INT);

		entity.addAttribute("glyph_level", Type.BYTE, Definition.HIDDEN);
		entity.addAttribute("out_of_combat_regen_cap", Type.FLOAT, Definition.HIDDEN);
		entity.addAttribute("glyph_attack_rate_reduction", Type.FLOAT, Definition.HIDDEN);

		// Append new persisted fields to preserve existing serialization codes.
		entity.addAttribute(MarkedScrollLabel.ATTRIBUTE, Type.STRING);
	}

	/**
	 * on which slots may this item be equipped.
	 *
	 * @param slots
	 *            list of allowed slots
	 */
	public void setEquipableSlots(final List<String> slots) {
		// save slots
		possibleSlots = slots;
	}

	/**
	 * If this item is created by a PlantGrower, the item will notify it when
	 * picked from the ground.
	 *
	 * @param plantGrower
	 *            a plant grower
	 */
	public void setPlantGrower(final PassiveEntityRespawnPoint plantGrower) {
		this.plantGrower = plantGrower;
	}

	/**
	 * returns the PlantGrower which created this item or null if no plantgrower
	 * was involved.
	 *
	 * @return PlantGrower or null
	 */
	public PassiveEntityRespawnPoint getPlantGrower() {
		return plantGrower;
	}

	/**
	 * Returns the value of a specified attribute for the item, factoring in deterioration
	 * and possible upgrades. If the item has reached its maximum upgrade level, an additional
	 * value is added to the base attribute value. If the item has deteriorated beyond the
	 * allowed threshold, the default value is returned.
	 *
	 * @param attribute
	 *      The name of the attribute to retrieve (e.g., "atk" for attack, "def" for defense).
	 * @param defaultValue
	 *      The default value to return if the attribute is not found or the item is too deteriorated.
	 * @return
	 *      The base attribute value, with the requested upgrade level, or the default value.
	 */
	int getAttributeAtUpgradeLevel(final String attribute, final int defaultValue,
			final int upgradeLevel) {
		if (has(attribute) && getDeterioration() <= MAX_DETERIORATION) {
			final int baseValue = getInt(attribute);
			return hasUpgradeLimit() ? baseValue + Math.max(0, upgradeLevel)
					: baseValue;
		}
		return defaultValue;
	}

	int getAttributeWithUpgrade(final String attribute, final int defaultValue) {
		return getAttributeAtUpgradeLevel(attribute, defaultValue,
				getUpgradeLevel());
	}

	/**
	 * Returns the attack points of this item. Positive and negative values are
	 * allowed. If this item doesn't modify the attack it should return '0'.
	 *
	 * @return attack points
	 */
	public int getAttack() {
		return getAttackAtUpgradeLevel(getUpgradeLevel());
	}

	/** Returns attack points at a specified upgrade level. */
	public int getAttackAtUpgradeLevel(final int upgradeLevel) {
		return getAttributeAtUpgradeLevel("atk", 0, upgradeLevel);
	}

	/**
	 * Returns the defense points of this item. Positive and negative values are
	 * allowed. If this item doesn't modify the defense it should return '0'.
	 *
	 * @return defense points
	 */
	public int getDefense() {
		return getDefenseAtUpgradeLevel(getUpgradeLevel());
	}

	/** Returns defense points at a specified upgrade level. */
	public int getDefenseAtUpgradeLevel(final int upgradeLevel) {
		return getAttributeAtUpgradeLevel("def", 0, upgradeLevel);
	}

	/**
	 * Returns the ranged attack points of this item. Positive and negative
	 * values are allowed. If this item doesn't modify the ranged attack
	 * it should return '0'.
	 *
	 * @return ranged attack points
	 */
	public int getRangedAttack() {
		return getRangedAttackAtUpgradeLevel(getUpgradeLevel());
	}

	/** Returns ranged attack points at a specified upgrade level. */
	public int getRangedAttackAtUpgradeLevel(final int upgradeLevel) {
		return getAttributeAtUpgradeLevel("ratk", 0, upgradeLevel);
	}

	/** Minimum per-hit weapon damage. Falls back to the legacy attack value. */
	public int getDamageMin() {
		return getDamageMinAtUpgradeLevel(getUpgradeLevel());
	}

	/** Returns minimum weapon damage at a specified upgrade level. */
	public int getDamageMinAtUpgradeLevel(final int upgradeLevel) {
		final int minimum = getUnmodifiedDamageMin(upgradeLevel);
		final int maximum = getDamageMaxAtUpgradeLevel(upgradeLevel);
		final double bonus = AdditionalCombatAffixDefinition.STEADY_HAND.value(this);
		return (int) Math.min(maximum, Math.round(minimum * (1.0 + bonus)));
	}

	private int getUnmodifiedDamageMin(final int upgradeLevel) {
		final int fallback = Math.max(getAttackAtUpgradeLevel(upgradeLevel),
				getRangedAttackAtUpgradeLevel(upgradeLevel));
		return Math.max(0, getAttributeAtUpgradeLevel("damage_min", fallback,
				upgradeLevel));
	}

	/** Maximum per-hit weapon damage. Falls back to the legacy attack value. */
	public int getDamageMax() {
		return getDamageMaxAtUpgradeLevel(getUpgradeLevel());
	}

	/** Returns maximum weapon damage at a specified upgrade level. */
	public int getDamageMaxAtUpgradeLevel(final int upgradeLevel) {
		final int minimum = getUnmodifiedDamageMin(upgradeLevel);
		return Math.max(minimum, getAttributeAtUpgradeLevel("damage_max", minimum,
				upgradeLevel));
	}

	/** Average damage used for stable summaries such as DPS and character stats. */
	public float getAverageDamage() {
		return (getDamageMin() + getDamageMax()) / 2.0f;
	}

	/** Rolls this weapon's damage for one real server-side attack. */
	public int rollDamage() {
		return Rand.randUniform(getDamageMin(), getDamageMax());
	}

	/**
	 * Returns the range of this item. Positive values are allowed.
	 *
	 * @return range
	 */
	public int getRange() {
		return getRangeAtUpgradeLevel(getUpgradeLevel());
	}

	/** Returns range at a specified upgrade level. */
	public int getRangeAtUpgradeLevel(final int upgradeLevel) {
		if (has("range")) {
			if (hasUpgradeLimit()
					&& upgradeLevel >= getMaxUpgradeLevel()) {
				return getInt("range") + 1;
			} else {
				return getInt("range");
			}
		}

		return 0;
	}

	/**
	 * Returns each how many turns this item can attack.
	 *
	 * @return each how many turns this item can attack.
	 */
	public int getAttackRate() {
		return getAttackRateAtUpgradeLevel(getUpgradeLevel());
	}

	/** Returns attack rate at a specified upgrade level. */
	public int getAttackRateAtUpgradeLevel(final int upgradeLevel) {
		int rate = has("rate") ? getInt("rate") : DEFAULT_ATTACK_RATE;
		if (hasUpgradeLimit() && upgradeLevel >= getMaxUpgradeLevel()
				&& rate > 2) {
			return rate - 1;
		}
		return rate;
	}

	/**
	 * Returns turn delay for this item's attack.
	 *
	 * @param meleeDistance
	 * 		<code>true</code> if the entity is standing next to its attack target.
	 * @return
	 * 		Turn delay for this items attack.
	 */
	public int getAttackRate(final boolean meleeDistance) {
		// range weapons should not use modified attack rate for melee attacks
		if (meleeDistance && has("range")) {
			return DEFAULT_ATTACK_RATE;
		}

		return getAttackRate();
	}

	/**
	 * Retrieves default attack rate for items.
	 */
	public static int getDefaultAttackRate() {
		return DEFAULT_ATTACK_RATE;
	}

	/**
	 * Each Item is subject to deterioration that weakens the item
	 *
	 * @return the current degree of deterioration
	 */
	public int getDeterioration() {
		if (has("deterioration")) {
			return getInt("deterioration");
		}
		return DEFAULT_DETERIORATION;
	}

	/**
	 * Propose increase the degree of deterioration. If degree increases is decided by random
	 */
	public void deteriorate() {
		double propabilityForMeanExp = Rand.propabilityForMeanExp(MEAN_LIFETIME / 300 * this.getAttackRate());
		if(Rand.flipCoin(propabilityForMeanExp) && getDeterioration() <= MAX_DETERIORATION) {
			Logger.getLogger(getClass()).debug("The item " + this.getName() + " deteriorated from " + this.getDeterioration() + ".");
//			this.add("deterioration", 1);
		} else {
			Logger.getLogger(getClass()).debug("The item " + this.getName() + " did not deteriorate from " + this.getDeterioration() + ".");
		}
	}

	/**
	 * Can be overridden to handle actions on user entity.
	 *
	 * @param user
	 * 		Entity using the item.
	 */
	public void deteriorate(@SuppressWarnings("unused") final RPEntity user) {
		deteriorate();
	}

	/**
	 * repair this item
	 */
	public void repair() {
		if (has("deterioration")) {
			put("deterioration", DEFAULT_DETERIORATION);
		}
	}

	/**
	 * Returns if the item is persistent. Persistent items do not update their
	 * stats from the item database and thus can have individual stats
	 *
	 * @return true if item is persistent
	 */
	public boolean isPersistent() {
		if (has("persistent")) {
			return (getInt("persistent") == 1);
		}

		return false;
	}

	/**
	 * Set the item's persistence.
	 *
	 * @param persistent
	 *            If the item's stats are persistent.
	 */
	public void setPersistent(final boolean persistent) {
		if (persistent) {
			put("persistent", 1);
		} else if (has("persistent")) {
			remove("persistent");
		}
	}

	/**
	 * Configures transient metadata originating in the XML item definition.
	 */
	public void configureRarity(final Boolean enabledOverride,
			final String profile, final int baseValue) {
		rarityEnabledOverride = enabledOverride;
		rarityProfile = profile == null ? "default" : profile;
		definitionValue = baseValue;
	}

	public Boolean getRarityEnabledOverride() {
		return rarityEnabledOverride;
	}

	public String getRarityProfile() {
		return rarityProfile;
	}

	public int getDefinitionValue() {
		return definitionValue;
	}

	/** @return instance rarity, or {@code null} for legacy/excluded items */
	public ItemRarity getRarity() {
		if (!has(RARITY_ID)) {
			return null;
		}
		return ItemRarity.fromId(get(RARITY_ID));
	}

	/** @return item rarity with the legacy common fallback */
	public ItemRarity getRarityOrCommon() {
		return ItemRarity.fromIdOrCommon(has(RARITY_ID) ? get(RARITY_ID) : null);
	}

	public void setRarity(final ItemRarity rarity) {
		if (rarity == null) {
			throw new IllegalArgumentException("Rarity must not be null");
		}
		put(RARITY_ID, rarity.getId());
	}

	/**
	 * Stores one exact multiplier on the item instance.
	 */
	public void setRarityModifier(final String statistic, final double multiplier) {
		put(RARITY_MODIFIERS, statistic, Double.toString(multiplier));
	}

	/**
	 * Reads exact saved modifiers while tolerating malformed legacy data.
	 */
	public Map<String, Double> getRarityModifiers() {
		if (!hasMap(RARITY_MODIFIERS)) {
			return Collections.emptyMap();
		}
		final Map<String, Double> result = new LinkedHashMap<String, Double>();
		for (final Entry<String, String> entry : getMap(RARITY_MODIFIERS).entrySet()) {
			try {
				result.put(entry.getKey(), Double.valueOf(entry.getValue()));
			} catch (final NumberFormatException e) {
				// Ignore a damaged optional entry instead of breaking item loading.
			}
		}
		return Collections.unmodifiableMap(result);
	}

	public Double getRarityModifier(final String statistic) {
		return getRarityModifiers().get(statistic);
	}

	public void setValue(final int value) {
		put(VALUE, value);
	}

	/** @return rarity-adjusted value, or the XML definition value for legacy items */
	public int getValue() {
		return has(VALUE) ? getInt(VALUE) : definitionValue;
	}

	/**
	 * Sets the item weight value.
	 *
	 * @param weight
	 *			Item weight.
	 */
	public void setWeight(double weight) {
		this.weight = weight;
	}

	/**
	 * @return weight value of item.
	 */
	public double getWeight() {
		return weight;
	}

	/**
	 * gets the state of this item
	 *
	 * @return state
	 */
	public int getState() {
		if (!has("state")) {
			return 0;
		}
		return getInt("state");
	}

	/**
	 * sets the state of this item
	 *
	 * @param state state
	 */
	public void setState(int state) {
		put("state", state);
	}

	/**
	 * Checks if the item is of type <i>type</i>.
	 *
	 * @param clazz
	 *            the class to check
	 * @return true if the type matches, else false
	 */
	public boolean isOfClass(final String clazz) {
		return getItemClass().equals(clazz);
	}

	/** @return the type of the item */
	public String getItemClass() {
		if (has("class")) {
			return get("class");
		}

		throw new IllegalStateException("the item does not have a class: "
				+ this);
	}

	/** @return the subclass of the item */
	public String getItemSubclass() {
		if (has("subclass")) {
			return get("subclass");
		}

		throw new IllegalStateException("the item does not have a subclass: "
				+ this);
	}

	/**
	 * Checks if item can be used for non-melee ranged attacks.
	 */
	public boolean isNonMeleeWeapon() {
		return isOfClass("ranged") || isOfClass("wand") || isOfClass("missile");
	}

	/**
	 * Gets the name of the item.
	 *
	 * @return The programmatic item name.
	 */
	@Override
	public String getName() {
		return get("name");
	}

	/**
	 * Get item count.
	 *
	 * @return 1.
	 */
	public int getQuantity() {
		return 1;
	}

	/** @return the list of possible slots for this item */
	public List<String> getPossibleSlots() {
		return possibleSlots;
	}

	/**
	 * Get the player this is bound to. A bound item can only be used by that
	 * player.
	 *
	 * @return The player name, or <code>null</code>.
	 */
	public String getBoundTo() {
		return get("bound");
	}

	/**
	 * Check if the item is bound to a player
	 *
	 * @return <code>true</code> if the item is bound, otherwise
	 * 	<code>false</code>
	 */
	public boolean isBound() {
		return has("bound");
	}

	/**
	 * Bind the item to a player, if the item is one that should be
	 * automatically bound, and the item is not already bound.
	 *
	 * @param player player name
	 */
	public void autobind(String player) {
		if (!isBound() && has("autobind")) {
			setBoundTo(player);
		}
	}

	/**
	 * Get the item's itemdata. The itemdata contains context specific
	 * information that is used by the implementation.
	 *
	 * @return The itemdata.
	 */
	public String getItemData() {
		if (has("itemdata")) {
			return get("itemdata");
		} else {
			return null;
		}
	}

	/**
	 * Bind this item to a player. A bound item can only be used by that player.
	 *
	 * @param name
	 *            The player name, or <code>null</code>.
	 */
	public void setBoundTo(final String name) {
		if (name != null) {
			put("bound", name);
		} else if (has("bound")) {
			remove("bound");
		}
	}

	/**
	 * Is the item undroppable.
	 *
	 * On player death items carried may be dropped into the players corpse.
	 * unless this method returns true.
	 *
	 *
	 * @return true if item may not be dropped on death of players.
	 */
	public boolean isUndroppableOnDeath() {
		if (has("undroppableondeath")) {
			return (getInt("undroppableondeath") == 1);
		}

		return false;
	}

	/**
	 * Set is the item undroppable when player dies.
	 *
	 * @param unDroppableOnDeath
	 *            If true, the item won't be dropped if the player dies.
	 */
	public void setUndroppableOnDeath(final boolean unDroppableOnDeath) {
		if (unDroppableOnDeath) {
			put("undroppableondeath", 1);
		} else if (has("undroppableondeath")) {
			remove("undroppableondeath");
		}
	}

	/**
	 * Set behavior to follow when the item is used.
	 *
	 * @param behavior new behavior
	 */
	public void setUseBehavior(UseBehavior behavior) {
		useBehavior = behavior;
	}

	/**
	 * Set the item's itemdata. The itemdata contains context specific
	 * information that is used by the implementation.
	 *
	 * @param itemdata
	 *            The item's itemdata.
	 */
	public void setItemData(final String itemdata) {
		if (itemdata != null) {
			put("itemdata", itemdata);
		} else if (has("itemdata")) {
			remove("itemdata");
		}
	}

	/**
	 * Get the type of damage inflicted by this item.
	 *
	 * @return type of damage
	 */
	public Nature getDamageType() {
		return damageType;
	}

	/**
	 * Set the type of damage inflicted by this item
	 *
	 * @param type type of damage
	 */
	public void setDamageType(Nature type) {
		damageType = type;
	}

	/**
	 * Get this item's contribution to susceptibility to a
	 * type of damage.
	 *
	 * @param type type of damage to be checked
	 * @return susceptibility to damage of type <code>type</code>
	 */
	public double getSusceptibility(Nature type) {
		double value = 1.0;
		if (susceptibilities != null) {
			Double sus = susceptibilities.get(type);
			if (sus != null) {
				value = sus.doubleValue();
			}
		}

		return value;
	}

	/**
	 * Set the susceptibility data of this item.
	 *
	 * @param susceptibilities susceptibilities to be used
	 */
	public void setSusceptibilities(Map<Nature, Double> susceptibilities) {
		this.susceptibilities = susceptibilities;
	}

	/**
	 * Returns the elemental susceptibility profile configured by the item
	 * definition. The returned map is read-only so presentation code cannot
	 * accidentally change combat behaviour.
	 *
	 * @return susceptibility values keyed by damage nature
	 */
	public Map<Nature, Double> getSusceptibilities() {
		if (susceptibilities == null) {
			return Collections.emptyMap();
		}
		return Collections.unmodifiableMap(susceptibilities);
	}

	/**
	 * Add a status attack type to the item.
	 *
	 * @param statusAttacker
	 *     Inflictable status effect.
	 */
	public void addStatusAttacker(final StatusAttacker statusAttacker) {
		// the immutable statusAttackers list is shared between multiple instances of items to reduce memory usage
		Builder<StatusAttacker> builder = ImmutableList.builder();
		statusAttackers = builder.addAll(statusAttackers).add(statusAttacker).build();
	}

	public List<StatusAttacker> getStatusAttackers() {
		return statusAttackers;
	}

	/**
	 * Override in SlotActivatedItem sub-class.
	 */
	public void initializeActiveSlotsList(final List<String> slotList) {
		// Do nothing
	}

	/**
	 * Override in StatusResistantItem sub-class.
	 */
	public void initializeStatusResistancesList(Map<StatusType,
			Double> resistanceList) {
		// Do nothing
	}

	/**
	 * Get a weapon type identifier that can be used in attack events, so that
	 * the client can draw an appropriate item image for the attack.
	 *
	 * @return weapon identifier
	 */
	public String getWeaponType() {
		return getItemClass();
	}

	@Override
	public String toString() {
		return "Item, " + super.toString();
	}

	/**
	 * Is called when the item is moved to the ground.
	 *
	 * @param player the player who drops the Item.
	 *
	 */
	public void onPutOnGround(final Player player) {
		onPutOnGround(true);
	}

	/**
	 * Is called when the item is created.
	 *
	 * @param expire
	 * 		Set true if the item should expire normally, false otherwise.
	 */
	public void onPutOnGround(final boolean expire) {
		if (expire) {
			SingletonRepository.getTurnNotifier().notifyInSeconds(DEGRADATION_TIMEOUT, this);
		}
	}

	public void onRemoveFromGround() {
		// stop the timer so that the item won't degrade anymore
		SingletonRepository.getTurnNotifier().dontNotify(this);
		if (plantGrower != null) {
			plantGrower.onFruitPicked(this);
		}
	}

	public void onPickedUp(Player player) {
		if (fromCorpse && this.plantGrower != null) {
			this.plantGrower.onItemPickedUp(player);
			this.fromCorpse = false;
		}
	}

	@Override
	public void onTurnReached(final int currentTurn) {
		// remove this object from the zone where it's lying on the ground
		if (getZone() != null) {
			if (this.hasSlot("content")) {
				for (RPObject obj : getSlot("content")) {
					new ItemLogger().timeout((Item) obj);
				}
			}
			getZone().remove(getID());
			new ItemLogger().timeout(this);
		}
	}

	@Override
	public String describe() {
		String text = "Oto " + getTitle() + ".";
		StringBuilder stats = new StringBuilder();
		String levelwarning = "";
		if (hasDescription()) {
			text = getDescription();
		}
		if (hasUpgradeLimit()) {
			text = text + " " + getUpgradeDescription();
		}
		// Highlight the item name
		text = text.replace(getTitle(), "§'" + getTitle() + "'");

		final String boundTo = getBoundTo();

		if (boundTo != null) {
			text = text + " Oto specjalna nagroda dla " + boundTo
					+ ", która nie może być wykorzystana przez innych.";
		}

		final ItemRarity rarity = getRarity();
		if (rarity != null) {
			text = text + " " + getText("Rarity") + ": "
					+ getText(rarity.getEnglishDisplayName()) + ".";
		}

		if (has("atk")) {
			if (getAttack() != 0) {
				stats.append("ATK: ");
				stats.append(getAttack());
			}

			String dts = "";
			final Nature dt = getDamageType();
			// Show only special types
			if (dt != Nature.CUT) {
				dts = dt.toString();
			}
			for (final StatusAttacker sa: statusAttackers) {
				if (dts.length() > 0) {
					dts += ",";
				}
				dts += sa.getStatusName().toUpperCase();
			}
			if (dts.length() > 0) {
				stats.append(" [" + dts + "]");
			}
		}
		if (has("skill_atk")) {
			stats.append(" SIŁA-ATAKU: ");
			stats.append(get("skill_atk"));
		}
		if (has("atk_additional_bonus")) {
			stats.append(" BONUS-ATAKU: ");
			stats.append((getDouble("atk_additional_bonus") + "%").replaceFirst("\\.[0]+%$", "%"));
		}
		if (has("def")) {
			stats.append(" OBR: ");
			stats.append(getDefense());
		}
		if (has("def_additional_bonus")) {
			stats.append(" BONUS-OBRONY: ");
			stats.append((getDouble("def_additional_bonus") + "%").replaceFirst("\\.[0]+%$", "%"));
		}
		if (has("ratk")) {
			stats.append(" STR: ");
			stats.append(getRangedAttack());
			// Show only special types
			if (getDamageType() != Nature.CUT) {
				stats.append(" [");
				stats.append(getDamageType());
				stats.append("]");
			}
		}
		if (has("rate")) {
			stats.append(" WAGA: ");
			stats.append(getAttackRate());
		}
		if (has("rate_increase")) {
			stats.append(" ZMNIEJSZA-WAGĘ-BRONI: ");
			stats.append(get("rate_increase"));
			stats.append(" (minimum 2)");
		}
		if (has("amount")) {
			stats.append(" PZ: ");
			stats.append(get("amount"));
		}
		if (has("frequency")) {
			if (getInt("frequency") != 1) {
				stats.append(" CYKL: ");
				stats.append(get("frequency") + "s");
			}
		}
		if (has("regen")) {
			if (getInt("regen") != 0) {
				if (getInt("amount") != getInt("regen")) {
					stats.append(" REGEN: ");
					stats.append(get("regen"));
				}
			}
		}
		if (has("range")) {
			if (getRange() != 0) {
				stats.append(" ZASIĘG: ");
				stats.append(getRange());
			}
		}
		if (has("lifesteal")) {
			stats.append(" KRADZIEŻ-ŻYCIA: ");
			stats.append(get("lifesteal"));
		}
		if ((susceptibilities != null) && !susceptibilities.isEmpty()) {
			for (Entry<Nature, Double> entry : susceptibilities.entrySet()) {
				String attackType = entry.getKey().toString().toLowerCase();
				
				if (attackType.equals("light")) {
					attackType = "światło";
				} if (attackType.equals("dark")) {
					attackType = "mrok";
				} if (attackType.equals("fire")) {
					attackType = "ogień";
				} if (attackType.equals("ice")) {
					attackType = "lód";
				} if (attackType.equals("earth")) {
					attackType = "natura";
				} if (attackType.equals("water")) {
					attackType = "woda";
				}

				stats.append(" ");
				stats.append(attackType.toUpperCase());
				stats.append(": ");
				stats.append(Math.round(100*(1.0-entry.getValue())+100));
				stats.append("%");
			}
		}
		if (has("accuracy_bonus")) {
			stats.append(" BONUS-PRECYZJI: ");
			stats.append((getDouble("accuracy_bonus") + "%").replaceFirst("\\.[0]+%$", "%"));
		}

		if (has("min_use")) {
			stats.append(" MIN-UŻYCIE: ");
			stats.append(get("min_use"));
		}
		if (has("min_level")) {
			if (getInt("min_level") != 0) {
				stats.append(" MIN-POZIOM: ");
				stats.append(get("min_level"));
			}
		}
		if (has("life_support")) {
			stats.append(" PODTRZYMUJĄCE-ŻYCIE: ");
			stats.append(get("life_support"));
		}
		if (has("critical_chance")) {
			stats.append(" SZANSA-NA-ATAK-KRYTYCZNY: ");
			stats.append((getDouble("critical_chance") + "%").replaceFirst("\\.[0]+%$", "%"));
		}
		if (has("critical_additional_bonus")) {
			stats.append(" SILNIEJSZE-ATAKI-KRYTYCZNE: ");
			stats.append((getDouble("critical_additional_bonus") + "%").replaceFirst("\\.[0]+%$", "%"));
		}
		if (has("lifesteal_increase")) {
			stats.append(" ZWIĘKSZONA-KRADZIEŻ-ŻYCIA: ");
			stats.append((getDouble("lifesteal_increase") + "%").replaceFirst("\\.[0]+%$", "%"));
		}
		if (has("critical_bonus_reduction")) {
			stats.append(" ");
			stats.append((getDouble("critical_bonus_reduction") + "%").replaceFirst("\\.[0]+%$", "%"));
			stats.append(" redukcji dodatkowych obrażeń krytycznych");
		}
		if (has("out_of_combat_regen")) {
			stats.append(" ");
			stats.append((getDouble("out_of_combat_regen") + "%").replaceFirst("\\.[0]+%$", "%"));
			stats.append(" maksymalnych PW regeneracji co 5 s (limit 20 PW; po 10 s bez zadawania i otrzymywania obrażeń)");
		}
		if (has("consumable_healing_bonus")) {
			stats.append(" ");
			stats.append((getDouble("consumable_healing_bonus") + "%").replaceFirst("\\.[0]+%$", "%"));
			stats.append(" leczenia wyłącznie z przedmiotów zużywalnych");
		}
		if (has("physical_dodge_chance")) {
			stats.append(" ");
			stats.append((getDouble("physical_dodge_chance") + "%").replaceFirst("\\.[0]+%$", "%"));
			stats.append(" szansy uniku bezpośredniego, zwykłego fizycznego trafienia (bez krytyków)");
		}
		if (has("low_health_damage_reduction")) {
			stats.append(" ");
			stats.append((getDouble("low_health_damage_reduction") + "%").replaceFirst("\\.[0]+%$", "%"));
			stats.append(" redukcji otrzymanych obrażeń poniżej 35% PW");
		}
		if (has("nightmare_chance")) {
			stats.append(" ");
			stats.append((getDouble("nightmare_chance") + "%").replaceFirst("\\.[0]+%$", "%"));
			stats.append(" szansy po trafieniu na osłabienie ataku celu o 10% przez 6 s (odnowienie 12 s na źródło; bez kumulacji)");
		}
		if (has("health")) {
			stats.append(" ZDROWIE: ");
			stats.append(get("health"));
		}
		if (has(VALUE)) {
			stats.append(" ");
			stats.append(getText("Value"));
			stats.append(": ");
			stats.append(getValue());
		}
		if (Testing.WEIGHT && getWeight() > 0.0) {
			stats.append(" CIĘŻAR: ");
			stats.append(getWeight() + "kg");
		}
		String statString = "";
		if (stats.length() > 0) {
			statString =  " Parametry (" + stats.toString().trim() + ").";
		}
		return (text + levelwarning + statString);
	}

	/**
	 * Removes the item. In case of StackableItems only one is removed.
	 */
	public void removeOne() {
		removeFromWorld();
	}

	@Override
	public boolean canBeEquippedIn(final String slot) {
		if ("pouch_set".equals(slot)) {
			return false;
		}
		if (slot == null) {
			// ground
			return true;
		}

		if (possibleSlots.contains(slot)) {
			return true;
		}

		if (slot.endsWith("_set")) {
			final String primarySlot = slot.substring(0, slot.length() - 4);
			if (possibleSlots.contains(primarySlot)) {
				return true;
			}
		}

		return false;
	}

	public void removeFromWorld() {

		this.onUnequipped();

		if (isContained()) {
			// We modify the base container if the object change.
			RPObject base = getContainer();

			while (base.isContained()) {
				base = base.getContainer();
			}

			final RPSlot slot = getContainerSlot();
			slot.remove(getID());

			SingletonRepository.getRPWorld().modify(base);
		} else {
			SingletonRepository.getRPWorld().remove(getID());
		}
	}

	//
	// Entity
	//

	/**
	 * Returns the name or something that can be used to identify the entity for
	 * the player.
	 *
	 * @param definite
	 *            <code>true</code> for "the", and <code>false</code> for
	 *            "a/an" in case the entity has no name.
	 *
	 * @return The description name.
	 */
	@Override
	public String getDescriptionName() {
		final String name = getName();

		if (name != null) {
			return name;
		} else {
			return super.getDescriptionName();
		}
	}

	/**
	 * Get the nicely formatted entity title/name.
	 *
	 * @return The title, or <code>null</code> if unknown.
	 */
	@Override
	public String getTitle() {
		final String name = getName();

		if (name != null) {
			return name;
		} else {
			return super.getTitle();
		}
	}

	public void setFromCorpse(boolean fromCorpse) {
		this.fromCorpse = fromCorpse;
	}

	public boolean isFromCorpse() {
		return fromCorpse;
	}

	/**
	 * gets the min level
	 *
	 * @return minLevel
	 */
	public int getMinLevel() {
		if (super.has("min_level")) {
			return super.getInt("min_level");
		} else {
			return 0;
		}
	}

	/**
	 * gets the min min_use
	 *
	 * @return minUse
	 */
	public int getMinUse() {
		if (super.has("min_use")) {
			return super.getInt("min_use");
		} else {
			return 0;
		}
	}

	/**
	 * opportunity to affect the player when equipped
	 *
	 * currently returns boolean, to indicate whether it made any change
	 *
	 * TODO: should this return some sort of undoable thing (if it can be undone?)
	 *
	 * @param equipper entity equipping the item
	 * @param slot slot where the item is equipped
	 * @return unknown, see the note above
	 */
	public boolean onEquipped(RPEntity equipper, String slot) {
		if (equipper instanceof Player && WeaponAffixService.isWeapon(this)
				&& ("rhand".equals(slot) || "lhand".equals(slot))) {
			TacticalAffixCombatService.equipmentChanged((Player) equipper);
		}

		return false;
	}

	/**
	 * item is about to be removed from owner.
	 * at this time, we are still owned by the original owner.
	 * opportunity to affect the player when equipped
	 *
	 * note: use this.getContainerOwner(), rather than the equipper param
	 *
	 * TODO: i don't think the parameters are necessary.  can get
	 *       owner and slot from Item api
	 * @return needs documenting
	 */
	public boolean onUnequipped() {
		if (getContainer() instanceof Player) {
			LifeTideService.onUnequipped((Player) getContainer(), this);
			HuntingAffixService.onUnequipped((Player) getContainer(), this);
		}
		if (getContainer() instanceof Player && WeaponAffixService.isWeapon(this)
				&& ("rhand".equals(getContainerSlot().getName())
						|| "lhand".equals(getContainerSlot().getName()))) {
			TacticalAffixCombatService.equipmentChanged((Player) getContainer());
		}
		return false;
	}

	@Override
	public boolean onUsed(RPEntity user) {
		if (useBehavior != null) {
			return useBehavior.use(user, this);
		}

		return false;
	}

	/**
	 * Calculates the next upgrade level.
	 * 
	 * @return
	 * 		the next level, clamped to the configured maximum.
	 */
	private int nextUpgradeLevel() {
		if (isAtMaxUpgradeLevel()) {
			return getMaxUpgradeLevel();
		}
		if (isUpgradeable()) {
			return getUpgradeLevel() + 1;
		}
		return getUpgradeLevel();
	}

	/**
	 * Checks the item if can be upgraded.
	 *
	 * @return
	 * 		<code>true</code> if the item has a possibility to be upgraded.
	 */
	public boolean isUpgradeable() {
		return hasUpgradeLimit() && getMaxUpgradeLevel() > 0
				&& getMaxUpgradeLevel() > getUpgradeLevel()
				&& hasUpgradeableCombatStats();
	}

	/**
	 * Checks whether an upgrade can affect a combat statistic of this item.
	 * Utility and currency items must not become upgradeable merely because a
	 * legacy save or malformed definition contains {@code max_improves}.
	 *
	 * @return {@code true} for offensive equipment and armour
	 */
	public boolean hasUpgradeableCombatStats() {
		return has("atk") || has("ratk") || has("def")
				|| has("damage_min") || has("damage_max");
	}

	/** Checks whether this item definition has an upgrade limit. */
	public boolean hasUpgradeLimit() {
		return has(MAX_UPGRADE_LEVEL_ATTRIBUTE);
	}

	/**
	 * Sets the current item upgrade level while retaining the legacy persistent
	 * attribute name used by existing saves.
	 */
	public void setUpgradeLevel(final int upgradeLevel) {
		put(UPGRADE_LEVEL_ATTRIBUTE, Math.max(0, upgradeLevel));
		ItemTooltipService.update(this);
	}

	/**
	 * Gets the current item upgrade level.
	 *
	 * @return upgrade level
	 */
	public int getUpgradeLevel() {
		if (has(UPGRADE_LEVEL_ATTRIBUTE)) {
			return getInt(UPGRADE_LEVEL_ATTRIBUTE);
		}
		return 0;
	}

	/**
	 * Gets the maximum item upgrade level.
	 *
	 * @return maximum upgrade level
	 */
	public int getMaxUpgradeLevel() {
		if (hasUpgradeLimit()) {
			return getInt(MAX_UPGRADE_LEVEL_ATTRIBUTE);
		}
		return 0;
	}

	/**
	 * Checks whether the item reached its maximum upgrade level.
	 *
	 * @return
	 * 		<code>true</code> if the item cannot be upgraded any further.
	 */
	public boolean isAtMaxUpgradeLevel() {
		if (!hasUpgradeLimit()) {
			return false;
		}
		return getUpgradeLevel() >= getMaxUpgradeLevel();
	}

	/**
	 * Gets description about how many times the item has been upgraded.
	 *
	 * @return upgrade description
	 */
	private String getUpgradeDescription() {
		final String upgradeLevel = String.valueOf(getUpgradeLevel());

		return "Ulepszenie +" + upgradeLevel + ".";
	}

	/**
	 * Advances this item by one configured upgrade level.
	 */
	public void upgrade() {
		if (getUpgradeLevel() > getMaxUpgradeLevel()) {
			setUpgradeLevel(getMaxUpgradeLevel());
		} else {
			setUpgradeLevel(nextUpgradeLevel());
		}
	}

	/**
	 * Determines if an item can be submitted as quest item.
	 *
	 * Currently only makes special case for experimental sandwich rewarded from Meal for Groongo
	 * quest.
	 *
	 * @return
	 *   {@code false} if the item should not be submitted in quests.
	 */
	public boolean isSubmittable() {
		if ("kanapka".equals(getName()) && getDescription().contains("eksperymentalna")) {
			return false;
		}
		return true;
	}

	/**
	 * A convenience method for getting a method for matching item names.
	 *
	 * @param name
	 *   Item name to match.
	 * @return
	 *   A predicate for matching the name.
	 */
	public static Predicate<Item> nameMatches(String name) {
		return item -> name.equalsIgnoreCase(item.getName());
	}

	/**
	 * A convenience method for getting a method for matching item names and submittable status.
	 *
	 * @param name
	 *   Item name to match.
	 * @return
	 *   A predicate for matching the name.
	 */
	public static Predicate<Item> nameMatchesSubmittable(String name) {
		return item -> name.equalsIgnoreCase(item.getName()) && item.isSubmittable();
	}
}
