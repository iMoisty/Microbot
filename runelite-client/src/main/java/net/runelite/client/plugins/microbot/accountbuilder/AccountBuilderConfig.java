package net.runelite.client.plugins.microbot.accountbuilder;

import net.runelite.client.config.Config;
import net.runelite.client.config.ConfigButton;
import net.runelite.client.config.ConfigGroup;
import net.runelite.client.config.ConfigInformation;
import net.runelite.client.config.ConfigItem;
import net.runelite.client.config.ConfigSection;

@ConfigGroup(AccountBuilderConfig.GROUP)
@ConfigInformation(
		"Set F2P skill goals, choose their progression order, and start or control training. "
			+ "Some skills require tools and supplies brought by the player. Runecrafting requires Rune Mysteries."
)
public interface AccountBuilderConfig extends Config
{
	String GROUP = "accountbuilder";
	String SETUP_SECTION = "setup";
	String CONTROLS_SECTION = "controls";

	@ConfigSection(
		name = "Setup",
		description = "Choose skill goals and progression.",
		position = 0,
		closedByDefault = false
	)
	String setupSection = SETUP_SECTION;

	@ConfigItem(
		keyName = "editSkillGoals",
		name = "Edit skill goals",
		description = "Select F2P skills, target levels, inventory handling, and queue order.",
		position = 0,
		section = SETUP_SECTION
	)
	default ConfigButton editSkillGoals()
	{
		return new ConfigButton();
	}

	@ConfigItem(
		keyName = "progressionMode",
		name = "Progression mode",
		description = "Queue follows your chosen order; Random chooses among unfinished goals.",
		position = 1,
		section = SETUP_SECTION
	)
	default AccountBuilderTask.ProgressionMode progressionMode()
	{
		return AccountBuilderTask.ProgressionMode.QUEUE;
	}

	@ConfigSection(
		name = "Controls",
		description = "Start, pause, or stop the training task.",
		position = 1,
		closedByDefault = false
	)
	String controlsSection = CONTROLS_SECTION;

	@ConfigItem(
		keyName = "startTraining",
		name = "Start training",
		description = "Start training the saved skill goals.",
		position = 0,
		section = CONTROLS_SECTION
	)
	default ConfigButton startTraining()
	{
		return new ConfigButton();
	}

	@ConfigItem(
		keyName = "pauseTraining",
		name = "Pause / resume",
		description = "Pause the current goal or resume training.",
		position = 1,
		section = CONTROLS_SECTION
	)
	default ConfigButton pauseTraining()
	{
		return new ConfigButton();
	}

	@ConfigItem(
		keyName = "stopTraining",
		name = "Stop training",
		description = "Stop the current training task.",
		position = 2,
		section = CONTROLS_SECTION
	)
	default ConfigButton stopTraining()
	{
		return new ConfigButton();
	}

	@ConfigItem(
		keyName = "goals",
		name = "Saved skill goals",
		description = "Persisted Account Builder goals",
		hidden = true
	)
	default String goals()
	{
		return "";
	}
}
