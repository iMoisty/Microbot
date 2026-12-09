package net.runelite.client.plugins.microbot.accountbuilder;

import org.junit.Test;

import java.util.Arrays;
import java.util.Collections;
import java.util.List;
import java.util.Set;

import static org.junit.Assert.assertEquals;

public class SmithingPlanTest
{
	@Test
	public void onlyOffersBarsAllowedByLevelAndMaterials()
	{
		Set<String> ores = Set.of(
			"Runite ore", "Adamantite ore", "Mithril ore", "Gold ore", "Iron ore",
			"Silver ore", "Copper ore", "Tin ore"
		);

		List<SmithingPlan.Bar> bars = SmithingPlan.availableBars(85, ores, 20);

		assertEquals(Arrays.asList(
			SmithingPlan.Bar.RUNITE,
			SmithingPlan.Bar.ADAMANTITE,
			SmithingPlan.Bar.MITHRIL,
			SmithingPlan.Bar.GOLD,
			SmithingPlan.Bar.STEEL,
			SmithingPlan.Bar.SILVER,
			SmithingPlan.Bar.IRON,
			SmithingPlan.Bar.BRONZE
		), bars);
	}

	@Test
	public void steelRequiresTwoCoalAndBronzeRequiresBothOres()
	{
		Set<String> ironOre = Collections.singleton("Iron ore");
		assertEquals(Collections.singletonList(SmithingPlan.Bar.IRON),
			SmithingPlan.availableBars(30, ironOre, 1));
		assertEquals(Arrays.asList(SmithingPlan.Bar.STEEL, SmithingPlan.Bar.IRON),
			SmithingPlan.availableBars(30, ironOre, 2));
		assertEquals(Collections.emptyList(),
			SmithingPlan.availableBars(1, Collections.singleton("Copper ore"), 0));
		assertEquals(Collections.singletonList(SmithingPlan.Bar.BRONZE),
			SmithingPlan.availableBars(1, Set.of("Copper ore", "Tin ore"), 0));
	}

	@Test
	public void runiteRequiresSmithingLevelAndEightCoal()
	{
		Set<String> runiteOre = Collections.singleton("Runite ore");
		assertEquals(Collections.emptyList(), SmithingPlan.availableBars(84, runiteOre, 8));
		assertEquals(Collections.emptyList(), SmithingPlan.availableBars(85, runiteOre, 7));
		assertEquals(Collections.singletonList(SmithingPlan.Bar.RUNITE),
			SmithingPlan.availableBars(85, runiteOre, 8));
	}
}
