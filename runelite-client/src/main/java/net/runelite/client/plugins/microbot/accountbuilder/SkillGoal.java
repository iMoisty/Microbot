package net.runelite.client.plugins.microbot.accountbuilder;

import net.runelite.api.Skill;

import java.util.Objects;

public final class SkillGoal
{
	public enum InventoryPolicy
	{
		BANK,
		DROP
	}

	private final Skill skill;
	private final int targetLevel;
	private final InventoryPolicy inventoryPolicy;
	private final FishingPlan.TargetFish targetFish;
	private final FishingPlan.Area fishingArea;
	private final SkillPlan.Method trainingMethod;
	private final SkillPlan.Area trainingArea;

	public SkillGoal(Skill skill, int targetLevel, InventoryPolicy inventoryPolicy)
	{
		this(skill, targetLevel, inventoryPolicy, FishingPlan.TargetFish.AUTOMATIC,
			FishingPlan.Area.NEAREST, SkillPlan.Method.AUTOMATIC, SkillPlan.defaultArea(skill));
	}

	public SkillGoal(
		Skill skill,
		int targetLevel,
		InventoryPolicy inventoryPolicy,
		SkillPlan.Method trainingMethod,
		SkillPlan.Area trainingArea
	)
	{
		this(skill, targetLevel, inventoryPolicy, FishingPlan.TargetFish.AUTOMATIC,
			FishingPlan.Area.NEAREST, trainingMethod, trainingArea);
	}

	public SkillGoal(
		Skill skill,
		int targetLevel,
		InventoryPolicy inventoryPolicy,
		FishingPlan.TargetFish targetFish,
		FishingPlan.Area fishingArea
	)
	{
		this(skill, targetLevel, inventoryPolicy, targetFish, fishingArea,
			SkillPlan.Method.AUTOMATIC, SkillPlan.Area.NEAREST);
	}

	public SkillGoal(
		Skill skill,
		int targetLevel,
		InventoryPolicy inventoryPolicy,
		FishingPlan.TargetFish targetFish,
		FishingPlan.Area fishingArea,
		SkillPlan.Method trainingMethod,
		SkillPlan.Area trainingArea
	)
	{
		this.skill = Objects.requireNonNull(skill);
		this.inventoryPolicy = Objects.requireNonNull(inventoryPolicy);
		this.targetFish = Objects.requireNonNull(targetFish);
		this.fishingArea = Objects.requireNonNull(fishingArea);
		this.trainingMethod = Objects.requireNonNull(trainingMethod);
		this.trainingArea = Objects.requireNonNull(trainingArea);
		if (!AccountBuilderTask.isFreeToPlaySkill(skill))
		{
			throw new IllegalArgumentException("Only free-to-play skills can be selected");
		}
		if (skill != Skill.FISHING
			&& (targetFish != FishingPlan.TargetFish.AUTOMATIC || fishingArea != FishingPlan.Area.NEAREST))
		{
			throw new IllegalArgumentException("Fishing options can only be set for the Fishing skill");
		}
		if (skill == Skill.FISHING
			&& (trainingMethod != SkillPlan.Method.AUTOMATIC || trainingArea != SkillPlan.Area.NEAREST))
		{
			throw new IllegalArgumentException("Training options are not valid for the Fishing skill");
		}
		if (skill != Skill.FISHING && (!SkillPlan.isMethodForSkill(skill, trainingMethod)
			|| !SkillPlan.isAreaForSkill(skill, trainingMethod, trainingArea)))
		{
			throw new IllegalArgumentException("Training options do not match the selected skill");
		}
		if (targetLevel < 1 || targetLevel > 99)
		{
			throw new IllegalArgumentException("Target level must be between 1 and 99");
		}
		if (skill != Skill.FISHING
			&& SkillPlan.requiredLevelForGoal(skill, trainingMethod, trainingArea) > targetLevel)
		{
			throw new IllegalArgumentException("Selected training method requires a higher target level");
		}
		this.targetLevel = targetLevel;
	}

	public Skill getSkill()
	{
		return skill;
	}

	public int getTargetLevel()
	{
		return targetLevel;
	}

	public InventoryPolicy getInventoryPolicy()
	{
		return inventoryPolicy;
	}

	public FishingPlan.TargetFish getTargetFish()
	{
		return targetFish;
	}

	public FishingPlan.Area getFishingArea()
	{
		return fishingArea;
	}

	public SkillPlan.Method getTrainingMethod()
	{
		return trainingMethod;
	}

	public SkillPlan.Area getTrainingArea()
	{
		return trainingArea;
	}

	String toConfigValue()
	{
		String value = skill.name() + ":" + targetLevel + ":" + inventoryPolicy.name();
		return skill == Skill.FISHING
			? value + ":" + targetFish.name() + ":" + fishingArea.name()
			: value + ":" + trainingMethod.name() + ":" + trainingArea.name();
	}

	static SkillGoal fromConfigValue(String value)
	{
		String[] parts = value.split(":", -1);
		if (parts.length != 3 && parts.length != 5)
		{
			throw new IllegalArgumentException("Invalid saved skill goal");
		}
		Skill skill = Skill.valueOf(parts[0]);
		int targetLevel = Integer.parseInt(parts[1]);
		InventoryPolicy inventoryPolicy = InventoryPolicy.valueOf(parts[2]);
		if (parts.length == 3)
		{
			return new SkillGoal(skill, targetLevel, inventoryPolicy);
		}
		if (parts.length == 5 && skill != Skill.FISHING)
		{
			return new SkillGoal(
				skill,
				targetLevel,
				inventoryPolicy,
				SkillPlan.Method.valueOf(parts[3]),
				SkillPlan.Area.valueOf(parts[4])
			);
		}
		if (skill != Skill.FISHING)
		{
			throw new IllegalArgumentException("Fishing options can only be set for the Fishing skill");
		}
		return new SkillGoal(
			skill,
			targetLevel,
			inventoryPolicy,
			FishingPlan.TargetFish.valueOf(parts[3]),
			FishingPlan.Area.valueOf(parts[4]),
			SkillPlan.Method.AUTOMATIC,
			SkillPlan.Area.NEAREST
		);
	}
}
