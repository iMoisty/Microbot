package net.runelite.client.plugins.microbot.accountbuilder;

import net.runelite.api.Skill;
import net.runelite.api.coords.WorldPoint;
import net.runelite.client.game.FishingSpot;
import org.junit.Test;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;

public class FishingPlanTest
{
	@Test
	public void persistsFishingChoicesAndReadsLegacyGoals()
	{
		SkillGoal fishing = new SkillGoal(
			Skill.FISHING,
			55,
			SkillGoal.InventoryPolicy.DROP,
			FishingPlan.TargetFish.SWORDFISH,
			FishingPlan.Area.MUSA_POINT
		);

		SkillGoal restored = SkillGoal.fromConfigValue(fishing.toConfigValue());
		assertEquals(FishingPlan.TargetFish.SWORDFISH, restored.getTargetFish());
		assertEquals(FishingPlan.Area.MUSA_POINT, restored.getFishingArea());

		SkillGoal legacy = SkillGoal.fromConfigValue("FISHING:30:BANK");
		assertEquals(FishingPlan.TargetFish.AUTOMATIC, legacy.getTargetFish());
		assertEquals(FishingPlan.Area.NEAREST, legacy.getFishingArea());
	}

	@Test
	public void persistsMultipleFishingGoalsInQueueOrder()
	{
		List<SkillGoal> goals = Arrays.asList(
			new SkillGoal(
				Skill.FISHING,
				20,
				SkillGoal.InventoryPolicy.BANK,
				FishingPlan.TargetFish.SHRIMPS,
				FishingPlan.Area.DRAYNOR_VILLAGE
			),
			new SkillGoal(
				Skill.FISHING,
				30,
				SkillGoal.InventoryPolicy.DROP,
				FishingPlan.TargetFish.TROUT,
				FishingPlan.Area.BARBARIAN_VILLAGE
			)
		);

		String saved = goals.get(0).toConfigValue() + ";" + goals.get(1).toConfigValue();
		List<SkillGoal> restored = new ArrayList<>();
		for (String value : saved.split(";"))
		{
			restored.add(SkillGoal.fromConfigValue(value));
		}

		assertEquals(2, restored.size());
		assertEquals(20, restored.get(0).getTargetLevel());
		assertEquals(FishingPlan.TargetFish.SHRIMPS, restored.get(0).getTargetFish());
		assertEquals(FishingPlan.Area.DRAYNOR_VILLAGE, restored.get(0).getFishingArea());
		assertEquals(30, restored.get(1).getTargetLevel());
		assertEquals(SkillGoal.InventoryPolicy.DROP, restored.get(1).getInventoryPolicy());
		assertEquals(FishingPlan.TargetFish.TROUT, restored.get(1).getTargetFish());
		assertEquals(FishingPlan.Area.BARBARIAN_VILLAGE, restored.get(1).getFishingArea());
	}

	@Test
	public void randomProgressionKeepsRepeatedSkillGoalsInOrder()
	{
		SkillGoal shrimpGoal = new SkillGoal(
			Skill.FISHING, 20, SkillGoal.InventoryPolicy.BANK,
			FishingPlan.TargetFish.SHRIMPS, FishingPlan.Area.DRAYNOR_VILLAGE
		);
		SkillGoal cookingGoal = new SkillGoal(Skill.COOKING, 30, SkillGoal.InventoryPolicy.BANK);
		SkillGoal troutGoal = new SkillGoal(
			Skill.FISHING, 30, SkillGoal.InventoryPolicy.BANK,
			FishingPlan.TargetFish.TROUT, FishingPlan.Area.BARBARIAN_VILLAGE
		);
		List<SkillGoal> queuedGoals = Arrays.asList(shrimpGoal, cookingGoal, troutGoal);

		List<SkillGoal> eligible = AccountBuilderTask.firstUnfinishedGoalForEachSkill(
			queuedGoals,
			goal -> goal == shrimpGoal
		);

		assertEquals(Arrays.asList(cookingGoal, troutGoal), eligible);
	}

	@Test
	public void everyFreeToPlayFishHasAMappedArea()
	{
		for (FishingPlan.TargetFish fish : FishingPlan.TargetFish.values())
		{
			if (fish == FishingPlan.TargetFish.AUTOMATIC)
			{
				continue;
			}
			assertNotNull(fish.name(), FishingPlan.Area.nearestFor(
				fish.getSpotType(),
				new WorldPoint(3084, 3228, 0)
			));
		}
	}

	@Test
	public void netFishUsesTheFishingSpotActionName()
	{
		assertEquals("Small Net", FishingPlan.TargetFish.SHRIMPS.getAction());
		assertEquals("Small Net", FishingPlan.TargetFish.ANCHOVIES.getAction());
		assertEquals("Small Net", FishingPlan.TargetFish.SHRIMPS.getAvailableAction(
			new String[]{"Small Net", null, "Bait"}));
		assertEquals("Net", FishingPlan.TargetFish.ANCHOVIES.getAvailableAction(
			new String[]{"Net", null, "Bait"}));
		assertNull(FishingPlan.TargetFish.SHRIMPS.getAvailableAction(new String[]{"Bait"}));
	}

	@Test
	public void nearestSpotUsesCompatibleFreeToPlayArea()
	{
		assertEquals(
			FishingPlan.Area.DRAYNOR_VILLAGE,
			FishingPlan.Area.nearestFor(FishingSpot.SHRIMP, new WorldPoint(3084, 3228, 0))
		);
		assertTrue(FishingPlan.Area.MUSA_POINT.supports(FishingSpot.LOBSTER));
		assertTrue(FishingPlan.Area.BARBARIAN_VILLAGE.supports(FishingSpot.SALMON));
	}
}
