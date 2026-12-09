package net.runelite.client.plugins.microbot.accountbuilder;

import org.junit.Test;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

public class F2PTrainingPlanTest
{
	@Test
	public void levelGatesF2PWoodcuttingAndFiremakingLogs()
	{
		assertEquals("Tree", F2PTrainingPlan.highestWoodcuttingLog(14));
		assertEquals("Oak", F2PTrainingPlan.highestWoodcuttingLog(15));
		assertEquals("Maple", F2PTrainingPlan.highestWoodcuttingLog(45));
		assertEquals("Yew", F2PTrainingPlan.highestWoodcuttingLog(99));

		assertEquals("Logs", F2PTrainingPlan.highestFiremakingLog(14));
		assertEquals("Oak logs", F2PTrainingPlan.highestFiremakingLog(15));
		assertEquals("Maple logs", F2PTrainingPlan.highestFiremakingLog(45));
		assertEquals("Yew logs", F2PTrainingPlan.highestFiremakingLog(60));
	}

	@Test
	public void levelGatesF2PMiningOresAndRockNames()
	{
		assertEquals("Copper", F2PTrainingPlan.highestMiningOre(14));
		assertEquals("Iron", F2PTrainingPlan.highestMiningOre(15));
		assertEquals("Adamantite", F2PTrainingPlan.highestMiningOre(70));
		assertEquals("Runite", F2PTrainingPlan.highestMiningOre(85));
		assertEquals("Adamantite rocks", F2PTrainingPlan.miningRockName("Adamantite"));
		assertEquals("Copper rocks", F2PTrainingPlan.miningRockName("Copper"));
	}

	@Test
	public void levelGatesCookableFish()
	{
		assertTrue(F2PTrainingPlan.isCookableFishAtLevel("Raw shrimps", 1));
		assertTrue(F2PTrainingPlan.isCookableFishAtLevel("Raw trout", 15));
		assertFalse(F2PTrainingPlan.isCookableFishAtLevel("Raw trout", 14));
		assertTrue(F2PTrainingPlan.isCookableFishAtLevel("Raw swordfish", 45));
		assertEquals("Swordfish", F2PTrainingPlan.highestCookableFish(45));
	}

	@Test
	public void toolRequirementsRespectF2PLevelTiers()
	{
		assertTrue(AccountBuilderTask.isF2PToolForLevel("Bronze axe", 1));
		assertTrue(AccountBuilderTask.isF2PToolForLevel("Steel pickaxe", 6));
		assertFalse(AccountBuilderTask.isF2PToolForLevel("Rune axe", 40));
		assertTrue(AccountBuilderTask.isF2PToolForLevel("Rune pickaxe", 41));
	}
}
