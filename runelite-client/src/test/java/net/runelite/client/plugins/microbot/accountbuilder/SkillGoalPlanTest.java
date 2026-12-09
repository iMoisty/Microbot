package net.runelite.client.plugins.microbot.accountbuilder;

import net.runelite.api.Skill;
import org.junit.Test;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;

public class SkillGoalPlanTest
{
	@Test
	public void persistsSelectedNonFishingMethodAndArea()
	{
		SkillGoal mining = new SkillGoal(
			Skill.MINING,
			85,
			SkillGoal.InventoryPolicy.BANK,
			SkillPlan.Method.RUNITE,
			SkillPlan.Area.WILDERNESS_RUNITE
		);

		SkillGoal restored = SkillGoal.fromConfigValue(mining.toConfigValue());
		assertEquals(SkillPlan.Method.RUNITE, restored.getTrainingMethod());
		assertEquals(SkillPlan.Area.WILDERNESS_RUNITE, restored.getTrainingArea());
	}

	@Test
	public void legacyGoalsKeepAutomaticDefaults()
	{
		SkillGoal woodcutting = SkillGoal.fromConfigValue("WOODCUTTING:60:DROP");
		SkillGoal fishing = SkillGoal.fromConfigValue("FISHING:30:BANK");

		assertEquals(SkillPlan.Method.AUTOMATIC, woodcutting.getTrainingMethod());
		assertEquals(SkillPlan.Area.NEAREST, woodcutting.getTrainingArea());
		assertEquals(FishingPlan.TargetFish.AUTOMATIC, fishing.getTargetFish());
		assertEquals(FishingPlan.Area.NEAREST, fishing.getFishingArea());
	}

	@Test
	public void exposesF2PMethodsAndMatchingRuneAltars()
	{
		assertTrue(SkillPlan.methodsFor(Skill.WOODCUTTING).contains(SkillPlan.Method.MAPLE));
		assertTrue(SkillPlan.methodsFor(Skill.MINING).contains(SkillPlan.Method.RUNITE));
		assertTrue(SkillPlan.methodsFor(Skill.SMITHING).contains(SkillPlan.Method.BRONZE_PLATEBODY));
		assertTrue(SkillPlan.methodsFor(Skill.RUNECRAFT).contains(SkillPlan.Method.BODY_RUNE));
		assertEquals(
			java.util.Collections.singletonList(SkillPlan.Area.EARTH_ALTAR),
			SkillPlan.areasFor(Skill.RUNECRAFT, SkillPlan.Method.EARTH_RUNE)
		);
	}

	@Test(expected = IllegalArgumentException.class)
	public void rejectsRuneTargetBelowSelectedAltarRequirement()
	{
		new SkillGoal(
			Skill.RUNECRAFT,
			19,
			SkillGoal.InventoryPolicy.BANK,
			SkillPlan.Method.AUTOMATIC,
			SkillPlan.Area.BODY_ALTAR
		);
	}

	@Test(expected = IllegalArgumentException.class)
	public void rejectsMineLocationThatCannotProvideSelectedOre()
	{
		new SkillGoal(
			Skill.MINING,
			85,
			SkillGoal.InventoryPolicy.BANK,
			SkillPlan.Method.RUNITE,
			SkillPlan.Area.VARROCK_EAST
		);
	}
}
