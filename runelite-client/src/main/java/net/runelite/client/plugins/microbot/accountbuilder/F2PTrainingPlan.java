package net.runelite.client.plugins.microbot.accountbuilder;

import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.Locale;
import java.util.Map;

final class F2PTrainingPlan
{
	private static final Map<Integer, String> FIREMAKING_LOGS = firemakingLogs();
	private static final Map<Integer, String> WOODCUTTING_LOGS = woodcuttingLogs();
	private static final Map<Integer, String> MINING_ORES = miningOres();
	private static final Map<Integer, String[]> COOKING_FISH = cookingFish();

	private F2PTrainingPlan()
	{
	}

	static String highestFiremakingLog(int level)
	{
		return highestAtOrBelow(FIREMAKING_LOGS, level);
	}

	static String highestWoodcuttingLog(int level)
	{
		return highestAtOrBelow(WOODCUTTING_LOGS, level);
	}

	static String highestMiningOre(int level)
	{
		return highestAtOrBelow(MINING_ORES, level);
	}

	static String miningRockName(String ore)
	{
		if (ore == null)
		{
			return null;
		}
		String normalized = ore.toLowerCase(Locale.ROOT);
		if (normalized.contains("runite"))
		{
			return "Runite rocks";
		}
		if (normalized.contains("adamant"))
		{
			return "Adamantite rocks";
		}
		if (normalized.contains("mithril"))
		{
			return "Mithril rocks";
		}
		if (normalized.contains("gold"))
		{
			return "Gold rocks";
		}
		if (normalized.contains("coal"))
		{
			return "Coal rocks";
		}
		if (normalized.contains("silver"))
		{
			return "Silver rocks";
		}
		if (normalized.contains("iron"))
		{
			return "Iron rocks";
		}
		if (normalized.contains("tin"))
		{
			return "Tin rocks";
		}
		if (normalized.contains("copper"))
		{
			return "Copper rocks";
		}
		return "Rocks";
	}

	static String highestCookableFish(int level)
	{
		String[] fishes = null;
		for (Map.Entry<Integer, String[]> entry : COOKING_FISH.entrySet())
		{
			if (entry.getKey() <= level)
			{
				fishes = entry.getValue();
			}
		}
		return fishes == null ? null : fishes[fishes.length - 1];
	}

	static boolean isCookableFishAtLevel(String itemName, int level)
	{
		if (itemName == null)
		{
			return false;
		}
		String normalized = itemName.toLowerCase(Locale.ROOT).replaceFirst("^raw\\s+", "");
		for (Map.Entry<Integer, String[]> entry : COOKING_FISH.entrySet())
		{
			if (level >= entry.getKey())
			{
				for (String fish : entry.getValue())
				{
					if (fish.toLowerCase(Locale.ROOT).equals(normalized))
					{
						return true;
					}
				}
			}
		}
		return false;
	}

	private static String highestAtOrBelow(Map<Integer, String> plan, int level)
	{
		String result = null;
		for (Map.Entry<Integer, String> entry : plan.entrySet())
		{
			if (entry.getKey() <= level)
			{
				result = entry.getValue();
			}
		}
		return result;
	}

	private static Map<Integer, String> firemakingLogs()
	{
		Map<Integer, String> plan = new LinkedHashMap<>();
		plan.put(1, "Logs");
		plan.put(15, "Oak logs");
		plan.put(30, "Willow logs");
		plan.put(45, "Maple logs");
		plan.put(60, "Yew logs");
		return Collections.unmodifiableMap(plan);
	}

	private static Map<Integer, String> woodcuttingLogs()
	{
		Map<Integer, String> plan = new LinkedHashMap<>();
		plan.put(1, "Tree");
		plan.put(15, "Oak");
		plan.put(30, "Willow");
		plan.put(45, "Maple");
		plan.put(60, "Yew");
		return Collections.unmodifiableMap(plan);
	}

	private static Map<Integer, String> miningOres()
	{
		Map<Integer, String> plan = new LinkedHashMap<>();
		plan.put(1, "Copper");
		plan.put(15, "Iron");
		plan.put(20, "Silver");
		plan.put(30, "Coal");
		plan.put(40, "Gold");
		plan.put(55, "Mithril");
		plan.put(70, "Adamantite");
		plan.put(85, "Runite");
		return Collections.unmodifiableMap(plan);
	}

	private static Map<Integer, String[]> cookingFish()
	{
		Map<Integer, String[]> plan = new LinkedHashMap<>();
		plan.put(1, new String[]{"Shrimps", "Anchovies", "Sardine"});
		plan.put(5, new String[]{"Herring"});
		plan.put(15, new String[]{"Trout"});
		plan.put(20, new String[]{"Pike"});
		plan.put(25, new String[]{"Salmon"});
		plan.put(30, new String[]{"Tuna"});
		plan.put(40, new String[]{"Lobster"});
		plan.put(45, new String[]{"Swordfish"});
		return Collections.unmodifiableMap(plan);
	}
}
