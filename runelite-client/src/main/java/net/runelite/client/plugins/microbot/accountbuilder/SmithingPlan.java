package net.runelite.client.plugins.microbot.accountbuilder;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Set;

final class SmithingPlan
{
	enum Bar
	{
		RUNITE("Runite bar", "Runite ore", 85, 8),
		ADAMANTITE("Adamantite bar", "Adamantite ore", 70, 6),
		MITHRIL("Mithril bar", "Mithril ore", 50, 4),
		GOLD("Gold bar", "Gold ore", 40, 0),
		STEEL("Steel bar", "Iron ore", 30, 2),
		SILVER("Silver bar", "Silver ore", 20, 0),
		IRON("Iron bar", "Iron ore", 15, 0),
		BRONZE("Bronze bar", "Copper ore", 1, 0, "Tin ore");

		private final String name;
		private final String oreName;
		private final int requiredLevel;
		private final int requiredCoal;
		private final String secondaryOreName;

		Bar(String name, String oreName, int requiredLevel, int requiredCoal)
		{
			this(name, oreName, requiredLevel, requiredCoal, null);
		}

		Bar(String name, String oreName, int requiredLevel, int requiredCoal, String secondaryOreName)
		{
			this.name = name;
			this.oreName = oreName;
			this.requiredLevel = requiredLevel;
			this.requiredCoal = requiredCoal;
			this.secondaryOreName = secondaryOreName;
		}

		String getName()
		{
			return name;
		}

		String getOreName()
		{
			return oreName;
		}

		int getRequiredCoal()
		{
			return requiredCoal;
		}

		String getSecondaryOreName()
		{
			return secondaryOreName;
		}

		private boolean isAvailable(int smithingLevel, Set<String> inventoryItemNames, int coalQuantity)
		{
			return smithingLevel >= requiredLevel
				&& containsItem(inventoryItemNames, oreName)
				&& (secondaryOreName == null || containsItem(inventoryItemNames, secondaryOreName))
				&& coalQuantity >= requiredCoal;
		}
	}

	static List<Bar> availableBars(int smithingLevel, Set<String> inventoryItemNames, int coalQuantity)
	{
		List<Bar> available = new ArrayList<>();
		for (Bar bar : Bar.values())
		{
			if (bar.isAvailable(smithingLevel, inventoryItemNames, coalQuantity))
			{
				available.add(bar);
			}
		}
		return Collections.unmodifiableList(available);
	}

	private static boolean containsItem(Set<String> itemNames, String expectedName)
	{
		return itemNames.stream().anyMatch(name -> expectedName.equalsIgnoreCase(name));
	}

	private SmithingPlan()
	{
	}
}
