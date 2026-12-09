package net.runelite.client.plugins.microbot.accountbuilder;

import com.google.inject.Provides;
import lombok.extern.slf4j.Slf4j;
import net.runelite.client.config.ConfigManager;
import net.runelite.client.events.ConfigChanged;
import net.runelite.client.eventbus.Subscribe;
import net.runelite.client.plugins.Plugin;
import net.runelite.client.plugins.PluginDescriptor;
import net.runelite.client.plugins.microbot.Microbot;
import net.runelite.client.ui.overlay.OverlayManager;

import javax.inject.Inject;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

@Slf4j
@PluginDescriptor(
	name = "Account Builder",
	description = "F2P skill goal planner and trainer",
	tags = {"f2p", "training", "skills", "account"},
	version = "1.0.8",
	enabledByDefault = false
)
public class AccountBuilderPlugin extends Plugin
{
	@Inject
	private AccountBuilderTask task;
	@Inject
	private ConfigManager configManager;
	@Inject
	private AccountBuilderConfig config;
	@Inject
	private OverlayManager overlayManager;
	@Inject
	private AccountBuilderOverlay overlay;

	@Provides
	AccountBuilderConfig provideConfig(ConfigManager configManager)
	{
		return configManager.getConfig(AccountBuilderConfig.class);
	}

	@Override
	protected void startUp()
	{
		task.setStatusListener(status -> Microbot.status = status);
		overlayManager.add(overlay);
		log.info("Account Builder started");
	}

	@Override
	protected void shutDown()
	{
		task.shutdown();
		task.setStatusListener(null);
		overlayManager.remove(overlay);
	}

	@Subscribe
	public void onConfigChanged(ConfigChanged event)
	{
		if (!AccountBuilderConfig.GROUP.equals(event.getGroup()))
		{
			return;
		}

		switch (event.getKey())
		{
			case "editSkillGoals":
				AccountBuilderGoalEditor.open(configManager);
				break;
			case "startTraining":
				startTraining();
				break;
			case "pauseTraining":
				if (task.isRunning())
				{
					task.pause();
				}
				break;
			case "stopTraining":
				task.stop();
				break;
			default:
				break;
		}
	}

	private void startTraining()
	{
		String saved = configManager.getConfiguration(AccountBuilderConfig.GROUP, "goals");
		if (saved == null || saved.trim().isEmpty())
		{
			task.start(Collections.emptyList(), config.progressionMode());
			return;
		}

		List<SkillGoal> goals = new ArrayList<>();
		try
		{
			for (String value : saved.split(";"))
			{
				goals.add(SkillGoal.fromConfigValue(value));
			}
		}
		catch (IllegalArgumentException ex)
		{
			log.error("Unable to load saved Account Builder goals", ex);
			Microbot.status = "Account Builder: saved skill goals are invalid.";
			return;
		}

		task.start(goals, config.progressionMode());
	}
}