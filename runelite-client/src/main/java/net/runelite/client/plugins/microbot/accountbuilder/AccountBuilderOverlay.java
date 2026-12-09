package net.runelite.client.plugins.microbot.accountbuilder;

import net.runelite.api.Skill;
import net.runelite.client.game.ItemManager;
import net.runelite.client.util.QuantityFormatter;
import net.runelite.client.plugins.microbot.util.inventory.Rs2Inventory;
import net.runelite.client.ui.overlay.OverlayLayer;
import net.runelite.client.ui.overlay.OverlayPanel;
import net.runelite.client.ui.overlay.OverlayPosition;
import net.runelite.client.ui.overlay.components.LineComponent;
import net.runelite.client.ui.overlay.components.TitleComponent;

import javax.inject.Inject;
import java.awt.Color;
import java.awt.Dimension;
import java.awt.Graphics2D;
import java.util.Map;

public class AccountBuilderOverlay extends OverlayPanel
{
	private static final long MILLIS_PER_HOUR = 60L * 60L * 1000L;
	private static final int PANEL_WIDTH = 230;
	private static final int STATUS_LENGTH = 34;

	private final AccountBuilderTask task;
	private final ItemManager itemManager;

	@Inject
	AccountBuilderOverlay(AccountBuilderPlugin plugin, AccountBuilderTask task, ItemManager itemManager)
	{
		super(plugin);
		this.task = task;
		this.itemManager = itemManager;
		setPosition(OverlayPosition.TOP_LEFT);
		setLayer(OverlayLayer.ABOVE_WIDGETS);
		setPreferredSize(new Dimension(PANEL_WIDTH, 250));
		setDragTargetable(true);
	}

	@Override
	public Dimension render(Graphics2D graphics)
	{
		if (!task.isRunning())
		{
			return null;
		}

		panelComponent.getChildren().clear();
		panelComponent.setPreferredSize(new Dimension(PANEL_WIDTH, 250));
		panelComponent.getChildren().add(TitleComponent.builder()
			.text("Account Builder")
			.color(Color.CYAN)
			.build());
		panelComponent.getChildren().add(LineComponent.builder()
			.left("Run time")
			.right(formatRunTime(task.getRunTimeMillis()))
			.build());
		panelComponent.getChildren().add(LineComponent.builder()
			.left("Doing: " + shorten(task.getCurrentStatus()))
			.leftColor(Color.WHITE)
			.build());

		SkillGoal activeGoal = task.getCurrentGoal();
		if (activeGoal != null)
		{
			Skill skill = activeGoal.getSkill();
			panelComponent.getChildren().add(LineComponent.builder()
				.left(skill.getName())
				.right(task.getCurrentSkillLevel() + " / " + activeGoal.getTargetLevel())
				.leftColor(Color.WHITE)
				.rightColor(Color.WHITE)
				.build());
			panelComponent.getChildren().add(LineComponent.builder()
				.left("XP gained")
				.right(QuantityFormatter.formatNumber(task.getExperienceGained(skill)))
				.build());
			panelComponent.getChildren().add(LineComponent.builder()
				.left("XP / hour")
				.right(QuantityFormatter.formatNumber(perHour(
					task.getExperienceGained(skill),
					task.getActiveTrainingMillis(skill))))
				.build());
			if (skill == Skill.FISHING)
			{
				panelComponent.getChildren().add(LineComponent.builder()
					.left("Fish caught")
					.right(QuantityFormatter.formatNumber(task.getFishingCatchCount()))
					.build());
				panelComponent.getChildren().add(LineComponent.builder()
					.left("Fish in inventory")
					.right(QuantityFormatter.formatNumber(task.getFishingInventoryCount()))
					.build());
				panelComponent.getChildren().add(LineComponent.builder()
					.left("Method")
					.right(valueOrUnknown(task.getCurrentFishingAction()))
					.build());
				panelComponent.getChildren().add(LineComponent.builder()
					.left("Fishing area")
					.right(task.getCurrentFishingArea() == null
						? "Selecting"
						: task.getCurrentFishingArea().toString())
					.build());
				panelComponent.getChildren().add(LineComponent.builder()
					.left("Inventory")
					.right(task.getInventorySlotsUsed() + " / " + Rs2Inventory.capacity())
					.build());
			}
		}

		if (task.hasBankGoals())
		{
			long bankedValue = getBankedValue();
			panelComponent.getChildren().add(LineComponent.builder()
				.left("Banked value (GE)")
				.right(QuantityFormatter.formatNumber(bankedValue) + " gp")
				.build());
			panelComponent.getChildren().add(LineComponent.builder()
				.left("GP / hour")
				.right(QuantityFormatter.formatNumber(perHour(bankedValue, task.getBankGoalTrainingMillis())))
				.build());
		}

		return super.render(graphics);
	}

	private long getBankedValue()
	{
		long value = 0;
		for (Map.Entry<Integer, Long> entry : task.getBankedItemQuantities().entrySet())
		{
			long itemPrice = itemManager.getItemPriceWithSource(entry.getKey(), false);
			if (itemPrice > 0 && entry.getValue() > 0)
			{
				value += itemPrice * entry.getValue();
			}
		}
		return value;
	}

	static long perHour(long amount, long elapsedMillis)
	{
		if (amount <= 0 || elapsedMillis <= 0)
		{
			return 0;
		}
		double rate = (double) amount * MILLIS_PER_HOUR / elapsedMillis;
		return rate >= Long.MAX_VALUE ? Long.MAX_VALUE : Math.round(rate);
	}

	static String formatRunTime(long elapsedMillis)
	{
		long totalSeconds = Math.max(0, elapsedMillis) / 1000;
		long hours = totalSeconds / 3600;
		long minutes = totalSeconds / 60 % 60;
		long seconds = totalSeconds % 60;
		return String.format("%02d:%02d:%02d", hours, minutes, seconds);
	}

	private static String shorten(String text)
	{
		if (text == null || text.length() <= STATUS_LENGTH)
		{
			return text == null ? "" : text;
		}
		return text.substring(0, STATUS_LENGTH - 3) + "...";
	}

	private static String valueOrUnknown(String value)
	{
		return value == null ? "Selecting" : value;
	}
}
