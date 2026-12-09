package net.runelite.client.plugins.microbot.accountbuilder;

import net.runelite.api.Skill;
import net.runelite.api.coords.WorldPoint;

import java.util.Arrays;
import java.util.Collections;
import java.util.List;
import java.util.stream.Collectors;

final class SkillPlan
{
	enum Method
	{
		AUTOMATIC("Automatic", 1),
		TREE("Tree", 1), OAK("Oak tree", 15), WILLOW("Willow tree", 30),
		MAPLE("Maple tree", 45), YEW("Yew tree", 60),
		COPPER("Copper ore", 1), TIN("Tin ore", 1), IRON("Iron ore", 15),
		SILVER("Silver ore", 20), COAL("Coal", 30), GOLD("Gold ore", 40),
		MITHRIL("Mithril ore", 55), ADAMANTITE("Adamantite ore", 70), RUNITE("Runite ore", 85),
		BRONZE_BAR("Smelt bronze bars", 1), IRON_BAR("Smelt iron bars", 15),
		SILVER_BAR("Smelt silver bars", 20), STEEL_BAR("Smelt steel bars", 30),
		GOLD_BAR("Smelt gold bars", 40), MITHRIL_BAR("Smelt mithril bars", 50),
		ADAMANTITE_BAR("Smelt adamantite bars", 70), RUNITE_BAR("Smelt runite bars", 85),
		BRONZE_PLATEBODY("Forge bronze platebody", 18), IRON_PLATEBODY("Forge iron platebody", 33),
		STEEL_PLATEBODY("Forge steel platebody", 48), MITHRIL_PLATEBODY("Forge mithril platebody", 68),
		ADAMANTITE_PLATEBODY("Forge adamantite platebody", 88), RUNITE_PLATEBODY("Forge runite platebody", 99),
		NORMAL_LOGS("Logs", 1), OAK_LOGS("Oak logs", 15), WILLOW_LOGS("Willow logs", 30),
		MAPLE_LOGS("Maple logs", 45), YEW_LOGS("Yew logs", 60),
		BONES("Bones", 1), BIG_BONES("Big bones", 1), VILE_ASHES("Vile ashes", 1),
		SHRIMPS("Raw shrimps", 1), ANCHOVIES("Raw anchovies", 1), SARDINE("Raw sardine", 1),
		HERRING("Raw herring", 5), TROUT("Raw trout", 15), PIKE("Raw pike", 20),
		SALMON("Raw salmon", 25), TUNA("Raw tuna", 30), LOBSTER("Raw lobster", 40),
		SWORDFISH("Raw swordfish", 45),
		LEATHER_GLOVES("Leather gloves", 1), LEATHER_BOOTS("Leather boots", 7),
		LEATHER_COWL("Leather cowl", 9), LEATHER_VAMBRACES("Leather vambraces", 11),
		LEATHER_BODY("Leather body", 14), LEATHER_CHAPS("Leather chaps", 18),
		HARD_LEATHER_BODY("Hard leather body", 28),
		AIR_RUNE("Air runes", 1), MIND_RUNE("Mind runes", 2), WATER_RUNE("Water runes", 5),
		EARTH_RUNE("Earth runes", 9), FIRE_RUNE("Fire runes", 14), BODY_RUNE("Body runes", 20);

		private final String label;
		private final int requiredLevel;

		Method(String label, int requiredLevel)
		{
			this.label = label;
			this.requiredLevel = requiredLevel;
		}

		int getRequiredLevel()
		{
			return requiredLevel;
		}

		@Override
		public String toString()
		{
			return label;
		}
	}

	enum Area
	{
		NEAREST("Nearest / nearby", null),
		ANYWHERE("Anywhere (no station required)", null),
		DRAYNOR("Draynor Village", new WorldPoint(3084, 3232, 0)),
		VARROCK("Varrock", new WorldPoint(3184, 3424, 0)),
		LUMBRIDGE("Lumbridge", new WorldPoint(3222, 3218, 0)),
		AL_KHARID("Al Kharid", new WorldPoint(3298, 3312, 0)),
		FALADOR("Falador", new WorldPoint(2907, 3362, 0)),
		BARBARIAN_VILLAGE("Barbarian Village", new WorldPoint(3078, 3421, 0)),
		EDGEVILLE("Edgeville", new WorldPoint(3094, 3495, 0)),
		RIMMINGTON("Rimmington", new WorldPoint(2977, 3240, 0)),
		GRAND_EXCHANGE("Grand Exchange", new WorldPoint(3164, 3487, 0)),
		CORSAIR_COVE("Corsair Cove (Dragon Slayer I access)", new WorldPoint(2564, 2856, 0)),
		WILDERNESS_RUNITE("Wilderness runite mine (dangerous)", new WorldPoint(3060, 3888, 0)),
		BARBARIAN_MINE("Barbarian Village mine", new WorldPoint(3080, 3420, 0)),
		VARROCK_EAST("Varrock east mine", new WorldPoint(3286, 3365, 0)),
		LUMBRIDGE_SWAMP("Lumbridge Swamp mine", new WorldPoint(3226, 3146, 0)),
		FALADOR_WEST_MINE("Falador west mine", new WorldPoint(2907, 3362, 0)),
		VARROCK_FURNACE("Varrock west furnace / anvil", new WorldPoint(3188, 3425, 0)),
		AL_KHARID_FURNACE("Al Kharid furnace / anvil", new WorldPoint(3275, 3186, 0)),
		FALADOR_FURNACE("Falador furnace / anvil", new WorldPoint(2975, 3369, 0)),
		LUMBRIDGE_RANGE("Lumbridge range", new WorldPoint(3208, 3215, 0)),
		AL_KHARID_RANGE("Al Kharid range", new WorldPoint(3270, 3180, 0)),
		VARROCK_RANGE("Varrock range", new WorldPoint(3186, 3443, 0)),
		LUMBRIDGE_CHICKENS("Lumbridge chickens", new WorldPoint(3180, 3290, 0)),
		LUMBRIDGE_COWS("Lumbridge cows", new WorldPoint(3250, 3250, 0)),
		VARROCK_GOBLINS("Varrock goblins", new WorldPoint(3240, 3230, 0)),
		AIR_ALTAR("Air altar (south of Falador)", new WorldPoint(2985, 3293, 0)),
		MIND_ALTAR("Mind altar (north of Falador)", new WorldPoint(2982, 3514, 0)),
		WATER_ALTAR("Water altar", new WorldPoint(3185, 3165, 0)),
		EARTH_ALTAR("Earth altar (north-east of Varrock)", new WorldPoint(3306, 3474, 0)),
		FIRE_ALTAR("Fire altar (north of Al Kharid)", new WorldPoint(3313, 3255, 0)),
		BODY_ALTAR("Body altar (north of Barbarian Village)", new WorldPoint(3053, 3445, 0));

		private final String label;
		private final WorldPoint destination;

		Area(String label, WorldPoint destination)
		{
			this.label = label;
			this.destination = destination;
		}

		WorldPoint getDestination()
		{
			return destination;
		}

		@Override
		public String toString()
		{
			return label;
		}
	}

	static List<Method> methodsFor(Skill skill)
	{
		switch (skill)
		{
			case WOODCUTTING:
				return methods(Method.AUTOMATIC, Method.TREE, Method.OAK, Method.WILLOW, Method.MAPLE, Method.YEW);
			case MINING:
				return methods(Method.AUTOMATIC, Method.COPPER, Method.TIN, Method.IRON, Method.SILVER,
					Method.COAL, Method.GOLD, Method.MITHRIL, Method.ADAMANTITE, Method.RUNITE);
			case SMITHING:
				return methods(Method.AUTOMATIC, Method.BRONZE_BAR, Method.IRON_BAR, Method.SILVER_BAR,
					Method.STEEL_BAR, Method.GOLD_BAR, Method.MITHRIL_BAR, Method.ADAMANTITE_BAR,
					Method.RUNITE_BAR, Method.BRONZE_PLATEBODY, Method.IRON_PLATEBODY,
					Method.STEEL_PLATEBODY, Method.MITHRIL_PLATEBODY, Method.ADAMANTITE_PLATEBODY,
					Method.RUNITE_PLATEBODY);
			case FIREMAKING:
				return methods(Method.AUTOMATIC, Method.NORMAL_LOGS, Method.OAK_LOGS, Method.WILLOW_LOGS,
					Method.MAPLE_LOGS, Method.YEW_LOGS);
			case PRAYER:
				return methods(Method.AUTOMATIC, Method.BONES, Method.BIG_BONES, Method.VILE_ASHES);
			case COOKING:
				return methods(Method.AUTOMATIC, Method.SHRIMPS, Method.ANCHOVIES, Method.SARDINE,
					Method.HERRING, Method.TROUT, Method.PIKE, Method.SALMON, Method.TUNA,
					Method.LOBSTER, Method.SWORDFISH);
			case CRAFTING:
				return methods(Method.AUTOMATIC, Method.LEATHER_GLOVES, Method.LEATHER_BOOTS,
					Method.LEATHER_COWL, Method.LEATHER_VAMBRACES, Method.LEATHER_BODY,
					Method.LEATHER_CHAPS, Method.HARD_LEATHER_BODY);
			case RUNECRAFT:
				return methods(Method.AUTOMATIC, Method.AIR_RUNE, Method.MIND_RUNE, Method.WATER_RUNE,
					Method.EARTH_RUNE, Method.FIRE_RUNE, Method.BODY_RUNE);
			default:
				return Collections.singletonList(Method.AUTOMATIC);
		}
	}

	static List<Area> areasFor(Skill skill)
	{
		switch (skill)
		{
			case WOODCUTTING:
				return areas(Area.NEAREST, Area.DRAYNOR, Area.VARROCK, Area.LUMBRIDGE, Area.EDGEVILLE,
					Area.CORSAIR_COVE);
			case MINING:
				return areas(Area.NEAREST, Area.VARROCK_EAST, Area.AL_KHARID, Area.LUMBRIDGE_SWAMP,
					Area.FALADOR_WEST_MINE, Area.RIMMINGTON, Area.BARBARIAN_MINE,
					Area.WILDERNESS_RUNITE);
			case SMITHING:
				return areas(Area.NEAREST, Area.VARROCK_FURNACE, Area.AL_KHARID_FURNACE,
					Area.FALADOR_FURNACE);
			case FIREMAKING:
				return areas(Area.NEAREST, Area.VARROCK, Area.DRAYNOR, Area.GRAND_EXCHANGE, Area.EDGEVILLE);
			case PRAYER:
				return areas(Area.NEAREST, Area.LUMBRIDGE_CHICKENS, Area.LUMBRIDGE_COWS, Area.VARROCK_GOBLINS);
			case COOKING:
				return areas(Area.NEAREST, Area.LUMBRIDGE_RANGE, Area.AL_KHARID_RANGE, Area.VARROCK_RANGE);
			case CRAFTING:
				return areas(Area.ANYWHERE);
			case RUNECRAFT:
				return areas(Area.AIR_ALTAR, Area.MIND_ALTAR, Area.WATER_ALTAR, Area.EARTH_ALTAR,
					Area.FIRE_ALTAR, Area.BODY_ALTAR);
			default:
				return Collections.singletonList(Area.NEAREST);
		}
	}

	static List<Area> areasFor(Skill skill, Method method)
	{
		if (method == Method.AUTOMATIC)
		{
			return areasFor(skill);
		}
		if (skill == Skill.WOODCUTTING)
		{
			switch (method)
			{
				case OAK:
					return areas(Area.VARROCK, Area.LUMBRIDGE);
				case WILLOW:
					return areas(Area.DRAYNOR, Area.LUMBRIDGE);
				case MAPLE:
					return Collections.singletonList(Area.CORSAIR_COVE);
				case YEW:
					return areas(Area.VARROCK, Area.EDGEVILLE);
				default:
					return areasFor(skill);
			}
		}
		if (skill == Skill.MINING)
		{
			switch (method)
			{
				case COPPER:
				case TIN:
					return areas(Area.VARROCK_EAST, Area.AL_KHARID, Area.LUMBRIDGE_SWAMP,
						Area.RIMMINGTON);
				case IRON:
					return areas(Area.VARROCK_EAST, Area.AL_KHARID, Area.FALADOR_WEST_MINE,
						Area.RIMMINGTON);
				case SILVER:
				case GOLD:
				case MITHRIL:
				case ADAMANTITE:
					return Collections.singletonList(Area.AL_KHARID);
				case COAL:
					return areas(Area.AL_KHARID, Area.FALADOR_WEST_MINE, Area.BARBARIAN_MINE);
				case RUNITE:
					return Collections.singletonList(Area.WILDERNESS_RUNITE);
				default:
					return areasFor(skill);
			}
		}
		if (skill != Skill.RUNECRAFT)
		{
			return areasFor(skill);
		}
		switch (method)
		{
			case AIR_RUNE:
				return Collections.singletonList(Area.AIR_ALTAR);
			case MIND_RUNE:
				return Collections.singletonList(Area.MIND_ALTAR);
			case WATER_RUNE:
				return Collections.singletonList(Area.WATER_ALTAR);
			case EARTH_RUNE:
				return Collections.singletonList(Area.EARTH_ALTAR);
			case FIRE_RUNE:
				return Collections.singletonList(Area.FIRE_ALTAR);
			case BODY_RUNE:
				return Collections.singletonList(Area.BODY_ALTAR);
			default:
				return areasFor(skill);
		}
	}

	static boolean isMethodForSkill(Skill skill, Method method)
	{
		return methodsFor(skill).contains(method);
	}

	static boolean isAreaForSkill(Skill skill, Area area)
	{
		return isAreaForSkill(skill, Method.AUTOMATIC, area);
	}

	static boolean isAreaForSkill(Skill skill, Method method, Area area)
	{
		return areasFor(skill, method).contains(area);
	}

	static String treeName(Method method, int skillLevel)
	{
		if (method != Method.AUTOMATIC && method.getRequiredLevel() > skillLevel)
		{
			method = Method.AUTOMATIC;
		}
		switch (method)
		{
			case TREE:
				return "Tree";
			case OAK:
				return "Oak";
			case WILLOW:
				return "Willow";
			case MAPLE:
				return "Maple";
			case YEW:
				return "Yew";
			default:
				return F2PTrainingPlan.highestWoodcuttingLog(skillLevel);
		}
	}

	static String miningOreName(Method method, int skillLevel)
	{
		if (method != Method.AUTOMATIC && method.getRequiredLevel() > skillLevel)
		{
			method = Method.AUTOMATIC;
		}
		switch (method)
		{
			case COPPER:
			case TIN:
			case IRON:
			case SILVER:
			case COAL:
			case GOLD:
			case MITHRIL:
			case ADAMANTITE:
			case RUNITE:
				return method.toString();
			default:
				return F2PTrainingPlan.highestMiningOre(skillLevel);
		}
	}

	static String firemakingLogName(Method method, int skillLevel)
	{
		if (method != Method.AUTOMATIC && method.getRequiredLevel() > skillLevel)
		{
			method = Method.AUTOMATIC;
		}
		switch (method)
		{
			case NORMAL_LOGS:
			case OAK_LOGS:
			case WILLOW_LOGS:
			case MAPLE_LOGS:
			case YEW_LOGS:
				return method.toString();
			default:
				return F2PTrainingPlan.highestFiremakingLog(skillLevel);
		}
	}

	static String rawFishName(Method method, int skillLevel)
	{
		if (method != Method.AUTOMATIC && method.getRequiredLevel() > skillLevel)
		{
			return null;
		}
		switch (method)
		{
			case SHRIMPS:
			case ANCHOVIES:
			case SARDINE:
			case HERRING:
			case TROUT:
			case PIKE:
			case SALMON:
			case TUNA:
			case LOBSTER:
			case SWORDFISH:
				return method.toString();
			default:
				return null;
		}
	}

	static String leatherProductName(Method method)
	{
		switch (method)
		{
			case LEATHER_GLOVES:
			case LEATHER_BOOTS:
			case LEATHER_COWL:
			case LEATHER_VAMBRACES:
			case LEATHER_BODY:
			case LEATHER_CHAPS:
			case HARD_LEATHER_BODY:
				return method.toString();
			default:
				return null;
		}
	}

	static String smithingBarName(Method method)
	{
		switch (method)
		{
			case BRONZE_BAR:
			case BRONZE_PLATEBODY:
				return "Bronze bar";
			case IRON_BAR:
			case IRON_PLATEBODY:
				return "Iron bar";
			case SILVER_BAR:
				return "Silver bar";
			case STEEL_BAR:
			case STEEL_PLATEBODY:
				return "Steel bar";
			case GOLD_BAR:
				return "Gold bar";
			case MITHRIL_BAR:
			case MITHRIL_PLATEBODY:
				return "Mithril bar";
			case ADAMANTITE_BAR:
			case ADAMANTITE_PLATEBODY:
				return "Adamantite bar";
			case RUNITE_BAR:
			case RUNITE_PLATEBODY:
				return "Runite bar";
			default:
				return null;
		}
	}

	static Method highestRuneForLevel(int level)
	{
		Method selected = Method.AIR_RUNE;
		for (Method method : methodsFor(Skill.RUNECRAFT))
		{
			if (method != Method.AUTOMATIC && method.getRequiredLevel() <= level
				&& method.getRequiredLevel() > selected.getRequiredLevel())
			{
				selected = method;
			}
		}
		return selected;
	}

	static Area runeAreaForMethod(Method method)
	{
		switch (method)
		{
			case MIND_RUNE:
				return Area.MIND_ALTAR;
			case WATER_RUNE:
				return Area.WATER_ALTAR;
			case EARTH_RUNE:
				return Area.EARTH_ALTAR;
			case FIRE_RUNE:
				return Area.FIRE_ALTAR;
			case BODY_RUNE:
				return Area.BODY_ALTAR;
			default:
				return Area.AIR_ALTAR;
		}
	}

	static Method runeMethodForArea(Area area)
	{
		switch (area)
		{
			case MIND_ALTAR:
				return Method.MIND_RUNE;
			case WATER_ALTAR:
				return Method.WATER_RUNE;
			case EARTH_ALTAR:
				return Method.EARTH_RUNE;
			case FIRE_ALTAR:
				return Method.FIRE_RUNE;
			case BODY_ALTAR:
				return Method.BODY_RUNE;
			default:
				return Method.AIR_RUNE;
		}
	}

	static int requiredLevelForGoal(Skill skill, Method method, Area area)
	{
		if (skill == Skill.RUNECRAFT && method == Method.AUTOMATIC)
		{
			return runeMethodForArea(area).getRequiredLevel();
		}
		return method.getRequiredLevel();
	}

	static boolean isPlatebodyMethod(Method method)
	{
		return method == Method.BRONZE_PLATEBODY || method == Method.IRON_PLATEBODY
			|| method == Method.STEEL_PLATEBODY || method == Method.MITHRIL_PLATEBODY
			|| method == Method.ADAMANTITE_PLATEBODY || method == Method.RUNITE_PLATEBODY;
	}

	static Area defaultArea(Skill skill)
	{
		if (skill == Skill.RUNECRAFT)
		{
			return Area.AIR_ALTAR;
		}
		return skill == Skill.CRAFTING ? Area.ANYWHERE : Area.NEAREST;
	}

	private static List<Method> methods(Method... methods)
	{
		return Collections.unmodifiableList(Arrays.asList(methods));
	}

	private static List<Area> areas(Area... areas)
	{
		return Collections.unmodifiableList(Arrays.asList(areas));
	}
}
