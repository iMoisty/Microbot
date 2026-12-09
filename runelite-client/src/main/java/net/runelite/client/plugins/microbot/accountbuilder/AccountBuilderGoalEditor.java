package net.runelite.client.plugins.microbot.accountbuilder;

import net.runelite.api.Skill;
import net.runelite.client.config.ConfigManager;
import net.runelite.client.plugins.microbot.accountbuilder.SkillGoal.InventoryPolicy;
import net.runelite.client.ui.ColorScheme;

import javax.swing.BorderFactory;
import javax.swing.Box;
import javax.swing.BoxLayout;
import javax.swing.DefaultComboBoxModel;
import javax.swing.DefaultListModel;
import javax.swing.JButton;
import javax.swing.JCheckBox;
import javax.swing.JComboBox;
import javax.swing.JDialog;
import javax.swing.JLabel;
import javax.swing.JList;
import javax.swing.JOptionPane;
import javax.swing.JPanel;
import javax.swing.JScrollPane;
import javax.swing.JSpinner;
import javax.swing.JTabbedPane;
import javax.swing.ListSelectionModel;
import javax.swing.SpinnerNumberModel;
import javax.swing.SwingUtilities;
import javax.swing.border.LineBorder;
import java.awt.BorderLayout;
import java.awt.Color;
import java.awt.Dialog;
import java.awt.Dimension;
import java.awt.FlowLayout;
import java.awt.Font;
import java.awt.GridLayout;
import java.awt.Window;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.EnumMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

final class AccountBuilderGoalEditor
{
	private static final Color PANEL_COLOR = ColorScheme.DARK_GRAY_COLOR;
	private static final Color CARD_COLOR = ColorScheme.DARKER_GRAY_COLOR;
	private static final Color TEXT_COLOR = ColorScheme.TEXT_COLOR;
	private static final Color MUTED_TEXT_COLOR = ColorScheme.LIGHT_GRAY_COLOR;
	private static final Color BORDER_COLOR = ColorScheme.MEDIUM_GRAY_COLOR;

	private static final Map<String, List<Skill>> SKILL_GROUPS = new java.util.LinkedHashMap<>();

	static
	{
		SKILL_GROUPS.put("Combat", Arrays.asList(
			Skill.ATTACK, Skill.STRENGTH, Skill.DEFENCE, Skill.HITPOINTS, Skill.RANGED, Skill.PRAYER, Skill.MAGIC
		));
		SKILL_GROUPS.put("Gathering", Arrays.asList(Skill.MINING, Skill.WOODCUTTING));
		SKILL_GROUPS.put("Production", Arrays.asList(
			Skill.SMITHING, Skill.COOKING, Skill.FIREMAKING, Skill.CRAFTING, Skill.RUNECRAFT
		));
	}

	private static JDialog openDialog;

	private final ConfigManager configManager;
	private final JDialog dialog;
	private final Map<Skill, GoalRow> goalRows = new EnumMap<>(Skill.class);
	private final List<QueuedGoal> queueOrder = new ArrayList<>();
	private final DefaultListModel<QueuedGoal> queueModel = new DefaultListModel<>();
	private final JList<QueuedGoal> queueList = new JList<>(queueModel);
	private final JComboBox<FishingPlan.TargetFish> targetFish =
		new JComboBox<>(FishingPlan.TargetFish.values());
	private final JComboBox<FishingPlan.Area> fishingArea = new JComboBox<>();
	private final JSpinner fishingTargetLevel = new JSpinner(new SpinnerNumberModel(50, 1, 99, 1));
	private final JComboBox<InventoryPolicy> fishingInventoryPolicy = new JComboBox<>(InventoryPolicy.values());
	private final JLabel queueCount = new JLabel("0 goals queued");
	private boolean loading;

	private AccountBuilderGoalEditor(ConfigManager configManager, List<SkillGoal> savedGoals)
	{
		this.configManager = configManager;
		Window owner = java.awt.KeyboardFocusManager.getCurrentKeyboardFocusManager().getActiveWindow();
		dialog = new JDialog(owner, "Account Builder - Skill goals", Dialog.ModalityType.MODELESS);
		buildDialog();
		loadGoals(savedGoals);
	}

	static void open(ConfigManager configManager)
	{
		SwingUtilities.invokeLater(() ->
		{
			if (openDialog != null && openDialog.isDisplayable())
			{
				openDialog.setVisible(true);
				openDialog.toFront();
				return;
			}

			List<SkillGoal> savedGoals;
			try
			{
				savedGoals = readSavedGoals(configManager);
			}
			catch (IllegalArgumentException ex)
			{
				JOptionPane.showMessageDialog(
					null,
					"Saved skill goals could not be read: " + ex.getMessage(),
					"Account Builder",
					JOptionPane.ERROR_MESSAGE
				);
				return;
			}

			AccountBuilderGoalEditor editor = new AccountBuilderGoalEditor(configManager, savedGoals);
			openDialog = editor.dialog;
			editor.dialog.setVisible(true);
		});
	}

	private static List<SkillGoal> readSavedGoals(ConfigManager configManager)
	{
		String saved = configManager.getConfiguration(AccountBuilderConfig.GROUP, "goals");
		List<SkillGoal> goals = new ArrayList<>();
		if (saved == null || saved.trim().isEmpty())
		{
			return goals;
		}
		for (String value : saved.split(";"))
		{
			goals.add(SkillGoal.fromConfigValue(value));
		}
		return goals;
	}

	private void buildDialog()
	{
		dialog.setDefaultCloseOperation(JDialog.DISPOSE_ON_CLOSE);
		dialog.setMinimumSize(new Dimension(520, 610));
		dialog.setPreferredSize(new Dimension(560, 660));

		JPanel content = new JPanel(new BorderLayout(0, 10));
		content.setBackground(PANEL_COLOR);
		content.setBorder(BorderFactory.createEmptyBorder(14, 14, 12, 14));
		content.add(buildHeader(), BorderLayout.NORTH);
		content.add(buildSkillTabs(), BorderLayout.CENTER);
		content.add(buildQueueAndActions(), BorderLayout.SOUTH);
		dialog.setContentPane(content);
		dialog.pack();
		dialog.setLocationRelativeTo(dialog.getOwner());
		dialog.addWindowListener(new java.awt.event.WindowAdapter()
		{
			@Override
			public void windowClosed(java.awt.event.WindowEvent event)
			{
				if (openDialog == dialog)
				{
					openDialog = null;
				}
			}
		});
	}

	private JPanel buildHeader()
	{
		JPanel header = new JPanel();
		header.setOpaque(false);
		header.setLayout(new BoxLayout(header, BoxLayout.Y_AXIS));
		JLabel title = new JLabel("Choose your F2P goals");
		title.setForeground(TEXT_COLOR);
		title.setFont(title.getFont().deriveFont(Font.BOLD, 16f));
		JLabel description = new JLabel(
			"Set each F2P skill's target, method, and area. Some methods require you to bring tools or supplies."
		);
		description.setForeground(MUTED_TEXT_COLOR);
		description.setFont(description.getFont().deriveFont(11f));
		header.add(title);
		header.add(Box.createVerticalStrut(5));
		header.add(description);
		return header;
	}

	private JTabbedPane buildSkillTabs()
	{
		JTabbedPane tabs = new JTabbedPane();
		tabs.setBackground(PANEL_COLOR);
		tabs.setForeground(TEXT_COLOR);
		for (Map.Entry<String, List<Skill>> group : SKILL_GROUPS.entrySet())
		{
			JPanel rows = new JPanel();
			rows.setLayout(new BoxLayout(rows, BoxLayout.Y_AXIS));
			rows.setBackground(CARD_COLOR);
			rows.setBorder(BorderFactory.createEmptyBorder(8, 8, 8, 8));
			for (Skill skill : group.getValue())
			{
				GoalRow row = new GoalRow(skill);
				goalRows.put(skill, row);
				rows.add(row.panel);
				rows.add(Box.createVerticalStrut(5));
			}
			JScrollPane scroll = new JScrollPane(rows);
			scroll.setBorder(new LineBorder(BORDER_COLOR, 1, true));
			scroll.getViewport().setBackground(CARD_COLOR);
			tabs.addTab(group.getKey(), scroll);
		}
		tabs.addTab("Fishing", buildFishingTab());
		return tabs;
	}

	private JPanel buildFishingTab()
	{
		JPanel options = new JPanel(new GridLayout(4, 2, 8, 8));
		options.setOpaque(false);
		JLabel fishLabel = new JLabel("Fish to catch");
		fishLabel.setForeground(TEXT_COLOR);
		JLabel areaLabel = new JLabel("Fishing area");
		areaLabel.setForeground(TEXT_COLOR);
		JLabel targetLevelLabel = new JLabel("Target Fishing level");
		targetLevelLabel.setForeground(TEXT_COLOR);
		JLabel inventoryPolicyLabel = new JLabel("Full inventory");
		inventoryPolicyLabel.setForeground(TEXT_COLOR);
		targetFish.setToolTipText("Fish types are limited by Fishing level and the matching tool.");
		fishingArea.setToolTipText("The nearest option selects a matching F2P area and routes there.");
		fishingTargetLevel.setToolTipText("Target level for this fishing goal (1-99)");
		fishingInventoryPolicy.setToolTipText("What to do with catches when the inventory is full");
		configureInventoryPolicyRenderer(fishingInventoryPolicy);
		options.add(fishLabel);
		options.add(targetFish);
		options.add(areaLabel);
		options.add(fishingArea);
		options.add(targetLevelLabel);
		options.add(fishingTargetLevel);
		options.add(inventoryPolicyLabel);
		options.add(fishingInventoryPolicy);

		targetFish.addActionListener(event -> refreshFishingAreas());
		refreshFishingAreas();

		JPanel addGoalPanel = new JPanel(new FlowLayout(FlowLayout.RIGHT, 0, 0));
		addGoalPanel.setOpaque(false);
		JButton addFishingGoalButton = createButton("Add fishing goal");
		addFishingGoalButton.addActionListener(event -> addFishingGoal());
		addGoalPanel.add(addFishingGoalButton);

		JPanel content = new JPanel();
		content.setLayout(new BoxLayout(content, BoxLayout.Y_AXIS));
		content.setOpaque(false);
		content.add(options);
		content.add(Box.createVerticalStrut(8));
		content.add(addGoalPanel);
		content.add(Box.createVerticalStrut(8));
		JLabel help = new JLabel(
			"<html>Add each fish and target level as a separate queue entry. The next goal will use its own area "
				+ "and prepare its fishing tool and supplies from the bank when level-eligible and available. "
				+ "Musa Point requires 30 coins for the Port Sarim ferry.</html>"
		);
		help.setForeground(MUTED_TEXT_COLOR);
		help.setFont(help.getFont().deriveFont(11f));
		content.add(help);

		JPanel wrapper = new JPanel(new BorderLayout());
		wrapper.setBackground(CARD_COLOR);
		wrapper.setBorder(BorderFactory.createEmptyBorder(12, 12, 12, 12));
		wrapper.add(content, BorderLayout.NORTH);
		return wrapper;
	}

	private void addFishingGoal()
	{
		FishingPlan.TargetFish fish = (FishingPlan.TargetFish) targetFish.getSelectedItem();
		FishingPlan.Area area = (FishingPlan.Area) fishingArea.getSelectedItem();
		int targetLevel = (Integer) fishingTargetLevel.getValue();
		if (fish == null || area == null)
		{
			return;
		}
		if (fish != FishingPlan.TargetFish.AUTOMATIC && targetLevel < fish.getRequiredLevel())
		{
			JOptionPane.showMessageDialog(
				dialog,
				fish + " requires Fishing level " + fish.getRequiredLevel()
					+ ". Set the target to at least that level.",
				"Invalid fishing target",
				JOptionPane.WARNING_MESSAGE
			);
			return;
		}

		SkillGoal goal = new SkillGoal(
			Skill.FISHING,
			targetLevel,
			(InventoryPolicy) fishingInventoryPolicy.getSelectedItem(),
			fish,
			area
		);
		queueOrder.add(QueuedGoal.fishing(goal));
		refreshQueue();
		queueList.setSelectedIndex(queueOrder.size() - 1);
	}

	private void refreshFishingAreas()
	{
		FishingPlan.TargetFish selectedFish = (FishingPlan.TargetFish) targetFish.getSelectedItem();
		FishingPlan.Area previousArea = (FishingPlan.Area) fishingArea.getSelectedItem();
		DefaultComboBoxModel<FishingPlan.Area> model = new DefaultComboBoxModel<>();
		for (FishingPlan.Area area : FishingPlan.Area.values())
		{
			if (area == FishingPlan.Area.NEAREST
				|| selectedFish == FishingPlan.TargetFish.AUTOMATIC
				|| area.supports(selectedFish.getSpotType()))
			{
				model.addElement(area);
			}
		}
		fishingArea.setModel(model);
		if (previousArea != null && containsArea(model, previousArea))
		{
			fishingArea.setSelectedItem(previousArea);
		}
		else
		{
			fishingArea.setSelectedItem(FishingPlan.Area.NEAREST);
		}
	}

	private boolean containsArea(DefaultComboBoxModel<FishingPlan.Area> model, FishingPlan.Area area)
	{
		for (int i = 0; i < model.getSize(); i++)
		{
			if (model.getElementAt(i) == area)
			{
				return true;
			}
		}
		return false;
	}

	private JPanel buildQueueAndActions()
	{
		JPanel section = new JPanel(new BorderLayout(0, 7));
		section.setOpaque(false);

		JPanel queueHeading = new JPanel(new BorderLayout());
		queueHeading.setOpaque(false);
		JLabel title = new JLabel("Goal order");
		title.setForeground(TEXT_COLOR);
		title.setFont(title.getFont().deriveFont(Font.BOLD, 12f));
		queueCount.setForeground(ColorScheme.BRAND_ORANGE);
		queueCount.setFont(queueCount.getFont().deriveFont(Font.BOLD, 11f));
		queueHeading.add(title, BorderLayout.WEST);
		queueHeading.add(queueCount, BorderLayout.EAST);

		queueList.setSelectionMode(ListSelectionModel.SINGLE_SELECTION);
		queueList.setVisibleRowCount(3);
		queueList.setFixedCellHeight(25);
		queueList.setBackground(CARD_COLOR);
		queueList.setForeground(TEXT_COLOR);
		queueList.setSelectionBackground(ColorScheme.DARK_GRAY_HOVER_COLOR);
		queueList.setSelectionForeground(ColorScheme.BRAND_ORANGE);
		queueList.setCellRenderer((list, goal, index, selected, focused) ->
		{
			JLabel renderer = new JLabel(String.format("%02d   %s", index + 1, queueLabel(goal)));
			renderer.setOpaque(true);
			renderer.setBackground(selected ? ColorScheme.DARK_GRAY_HOVER_COLOR : CARD_COLOR);
			renderer.setForeground(selected ? ColorScheme.BRAND_ORANGE : TEXT_COLOR);
			renderer.setBorder(BorderFactory.createEmptyBorder(3, 7, 3, 7));
			return renderer;
		});
		JScrollPane queueScroll = new JScrollPane(queueList);
		queueScroll.setBorder(new LineBorder(BORDER_COLOR, 1, true));
		queueScroll.setPreferredSize(new Dimension(500, 78));
		queueScroll.getViewport().setBackground(CARD_COLOR);
		section.add(queueHeading, BorderLayout.NORTH);
		section.add(queueScroll, BorderLayout.CENTER);

		JPanel footer = new JPanel(new BorderLayout(0, 8));
		footer.setOpaque(false);
		JPanel orderButtons = new JPanel(new FlowLayout(FlowLayout.LEFT, 5, 0));
		orderButtons.setOpaque(false);
		JButton upButton = createButton("Move up");
		JButton downButton = createButton("Move down");
		JButton removeButton = createButton("Remove");
		upButton.addActionListener(event -> moveSelected(-1));
		downButton.addActionListener(event -> moveSelected(1));
		removeButton.addActionListener(event -> removeSelected());
		orderButtons.add(upButton);
		orderButtons.add(downButton);
		orderButtons.add(removeButton);

		JPanel saveButtons = new JPanel(new FlowLayout(FlowLayout.RIGHT, 5, 0));
		saveButtons.setOpaque(false);
		JButton cancelButton = createButton("Cancel");
		JButton saveButton = createButton("Save goals");
		cancelButton.addActionListener(event -> dialog.dispose());
		saveButton.addActionListener(event -> saveGoals());
		saveButtons.add(cancelButton);
		saveButtons.add(saveButton);
		footer.add(orderButtons, BorderLayout.WEST);
		footer.add(saveButtons, BorderLayout.EAST);
		section.add(footer, BorderLayout.SOUTH);
		return section;
	}

	private JButton createButton(String text)
	{
		JButton button = new JButton(text);
		button.setFocusPainted(false);
		button.setForeground(TEXT_COLOR);
		button.setBackground(ColorScheme.DARK_GRAY_HOVER_COLOR);
		button.setBorder(BorderFactory.createCompoundBorder(
			new LineBorder(BORDER_COLOR, 1, true),
			BorderFactory.createEmptyBorder(5, 9, 5, 9)
		));
		return button;
	}

	private void configureInventoryPolicyRenderer(JComboBox<InventoryPolicy> comboBox)
	{
		comboBox.setRenderer((list, value, index, isSelected, cellHasFocus) ->
		{
			JLabel renderer = new JLabel(value == InventoryPolicy.BANK ? "Bank" : "Drop");
			renderer.setOpaque(true);
			renderer.setBackground(isSelected ? ColorScheme.DARK_GRAY_HOVER_COLOR : CARD_COLOR);
			renderer.setForeground(TEXT_COLOR);
			renderer.setBorder(BorderFactory.createEmptyBorder(3, 5, 3, 5));
			return renderer;
		});
	}

	private void loadGoals(List<SkillGoal> savedGoals)
	{
		loading = true;
		for (SkillGoal goal : savedGoals)
		{
			if (goal.getSkill() == Skill.FISHING)
			{
				queueOrder.add(QueuedGoal.fishing(goal));
				targetFish.setSelectedItem(goal.getTargetFish());
				refreshFishingAreas();
				fishingArea.setSelectedItem(goal.getFishingArea());
				fishingTargetLevel.setValue(goal.getTargetLevel());
				fishingInventoryPolicy.setSelectedItem(goal.getInventoryPolicy());
				continue;
			}

			GoalRow row = goalRows.get(goal.getSkill());
			if (row == null)
			{
				continue;
			}
			row.selected.setSelected(true);
			row.targetLevel.setValue(goal.getTargetLevel());
			row.inventoryPolicy.setSelectedItem(goal.getInventoryPolicy());
			row.trainingMethod.setSelectedItem(goal.getTrainingMethod());
			row.refreshAreas(goal.getTrainingArea());
			if (!containsSkill(goal.getSkill()))
			{
				queueOrder.add(QueuedGoal.skill(goal.getSkill()));
			}
		}
		loading = false;
		refreshQueue();
	}

	private boolean containsSkill(Skill skill)
	{
		return queueOrder.stream().anyMatch(goal -> goal.skill == skill);
	}

	private String queueLabel(QueuedGoal queuedGoal)
	{
		if (queuedGoal.fishingGoal != null)
		{
			SkillGoal goal = queuedGoal.fishingGoal;
			String fishName = goal.getTargetFish().name().replace('_', ' ').toLowerCase(Locale.ROOT);
			fishName = Character.toUpperCase(fishName.charAt(0)) + fishName.substring(1);
			String areaName = goal.getFishingArea() == FishingPlan.Area.NEAREST
				? "Nearest"
				: goal.getFishingArea().toString();
			return "Fishing - " + fishName + " -> " + goal.getTargetLevel() + " (" + areaName + ")";
		}
		GoalRow row = goalRows.get(queuedGoal.skill);
		return queuedGoal.skill.getName() + " to level " + row.targetLevel.getValue()
			+ " (" + row.trainingMethod.getSelectedItem() + ", " + row.trainingArea.getSelectedItem() + ")";
	}

	private void refreshQueue()
	{
		queueModel.clear();
		for (QueuedGoal goal : queueOrder)
		{
			queueModel.addElement(goal);
		}
		queueCount.setText(queueOrder.size() + (queueOrder.size() == 1 ? " goal queued" : " goals queued"));
	}

	private void moveSelected(int offset)
	{
		int index = queueList.getSelectedIndex();
		int destination = index + offset;
		if (index < 0 || destination < 0 || destination >= queueOrder.size())
		{
			return;
		}
		QueuedGoal goal = queueOrder.remove(index);
		queueOrder.add(destination, goal);
		refreshQueue();
		queueList.setSelectedIndex(destination);
	}

	private void removeSelected()
	{
		int index = queueList.getSelectedIndex();
		QueuedGoal goal = queueList.getSelectedValue();
		if (goal == null)
		{
			return;
		}
		queueOrder.remove(index);
		if (goal.skill != Skill.FISHING)
		{
			loading = true;
			goalRows.get(goal.skill).selected.setSelected(false);
			loading = false;
		}
		refreshQueue();
	}

	private void saveGoals()
	{
		List<String> values = new ArrayList<>();
		try
		{
			for (QueuedGoal queuedGoal : queueOrder)
			{
				if (queuedGoal.fishingGoal != null)
				{
					values.add(queuedGoal.fishingGoal.toConfigValue());
					continue;
				}
				GoalRow row = goalRows.get(queuedGoal.skill);
				InventoryPolicy policy = (InventoryPolicy) row.inventoryPolicy.getSelectedItem();
				SkillGoal goal = new SkillGoal(
					queuedGoal.skill,
					(Integer) row.targetLevel.getValue(),
					policy,
					(SkillPlan.Method) row.trainingMethod.getSelectedItem(),
					(SkillPlan.Area) row.trainingArea.getSelectedItem()
				);
				values.add(goal.toConfigValue());
			}
		}
		catch (IllegalArgumentException ex)
		{
			JOptionPane.showMessageDialog(
				dialog,
				ex.getMessage(),
				"Invalid training plan",
				JOptionPane.WARNING_MESSAGE
			);
			return;
		}
		configManager.setConfiguration(AccountBuilderConfig.GROUP, "goals", String.join(";", values));
		dialog.dispose();
	}

	private final class GoalRow
	{
		private final Skill skill;
		private final JPanel panel = new JPanel(new BorderLayout(8, 0));
		private final JCheckBox selected;
		private final JSpinner targetLevel = new JSpinner(new SpinnerNumberModel(50, 1, 99, 1));
		private final JComboBox<InventoryPolicy> inventoryPolicy = new JComboBox<>(InventoryPolicy.values());
		private final JComboBox<SkillPlan.Method> trainingMethod;
		private final JComboBox<SkillPlan.Area> trainingArea;

		private GoalRow(Skill skill)
		{
			this.skill = skill;
			panel.setOpaque(false);
			panel.setBorder(BorderFactory.createEmptyBorder(3, 3, 3, 3));
			panel.setMaximumSize(new Dimension(Integer.MAX_VALUE, 34));
			selected = new JCheckBox(skill.getName());
			selected.setOpaque(false);
			selected.setForeground(TEXT_COLOR);
			trainingMethod = new JComboBox<>(SkillPlan.methodsFor(skill).toArray(new SkillPlan.Method[0]));
			trainingArea = new JComboBox<>(SkillPlan.areasFor(skill).toArray(new SkillPlan.Area[0]));
			trainingMethod.setPreferredSize(new Dimension(156, 24));
			trainingArea.setPreferredSize(new Dimension(156, 24));
			trainingMethod.setToolTipText("Choose the F2P training method for " + skill.getName());
			trainingArea.setToolTipText("Choose where " + skill.getName() + " training takes place");
			trainingMethod.setRenderer((list, value, index, selectedValue, focused) ->
			{
				JLabel renderer = new JLabel(value == null || value == SkillPlan.Method.AUTOMATIC
					? String.valueOf(value)
					: value + " (level " + value.getRequiredLevel() + ")");
				renderer.setOpaque(true);
				renderer.setBackground(selectedValue ? ColorScheme.DARK_GRAY_HOVER_COLOR : CARD_COLOR);
				renderer.setForeground(TEXT_COLOR);
				renderer.setBorder(BorderFactory.createEmptyBorder(3, 5, 3, 5));
				return renderer;
			});
			trainingMethod.addActionListener(event ->
			{
				refreshAreas(null);
				queueList.repaint();
			});
			trainingArea.addActionListener(event -> queueList.repaint());
			selected.addActionListener(event ->
			{
				if (loading)
				{
					return;
				}
				if (selected.isSelected())
				{
					if (!containsSkill(skill))
					{
						queueOrder.add(QueuedGoal.skill(skill));
					}
				}
				else
				{
					queueOrder.removeIf(goal -> goal.skill == skill);
				}
				refreshQueue();
			});

			targetLevel.setPreferredSize(new Dimension(62, 25));
			targetLevel.setToolTipText("Target level (1-99)");
			targetLevel.addChangeListener(event -> queueList.repaint());
			inventoryPolicy.setPreferredSize(new Dimension(86, 25));
			inventoryPolicy.setToolTipText("What to do when the inventory is full");
			configureInventoryPolicyRenderer(inventoryPolicy);
			JPanel controls = new JPanel();
			controls.setLayout(new BoxLayout(controls, BoxLayout.Y_AXIS));
			controls.setOpaque(false);
			JPanel targetControls = new JPanel(new FlowLayout(FlowLayout.RIGHT, 5, 0));
			targetControls.setOpaque(false);
			JLabel targetLabel = new JLabel("Target");
			targetLabel.setForeground(MUTED_TEXT_COLOR);
			targetControls.add(targetLabel);
			targetControls.add(targetLevel);
			boolean inventoryPolicyApplies = skill == Skill.WOODCUTTING || skill == Skill.MINING
				|| skill == Skill.PRAYER || skill == Skill.FIREMAKING || skill == Skill.COOKING
				|| skill == Skill.SMITHING || skill == Skill.CRAFTING || skill == Skill.RUNECRAFT;
			if (inventoryPolicyApplies)
			{
				targetControls.add(inventoryPolicy);
			}
			JPanel planControls = new JPanel(new FlowLayout(FlowLayout.RIGHT, 5, 0));
			planControls.setOpaque(false);
			JLabel methodLabel = new JLabel("Method");
			methodLabel.setForeground(MUTED_TEXT_COLOR);
			JLabel areaLabel = new JLabel("Area");
			areaLabel.setForeground(MUTED_TEXT_COLOR);
			boolean methodSelectionApplies = skill == Skill.WOODCUTTING || skill == Skill.MINING
				|| skill == Skill.SMITHING || skill == Skill.FIREMAKING || skill == Skill.PRAYER
				|| skill == Skill.COOKING || skill == Skill.CRAFTING || skill == Skill.RUNECRAFT;
			if (methodSelectionApplies)
			{
				planControls.add(methodLabel);
				planControls.add(trainingMethod);
				planControls.add(areaLabel);
				planControls.add(trainingArea);
			}
			controls.add(targetControls);
			controls.add(planControls);
			panel.setMaximumSize(new Dimension(Integer.MAX_VALUE, 62));
			panel.add(selected, BorderLayout.WEST);
			panel.add(controls, BorderLayout.EAST);
		}

		private void refreshAreas(SkillPlan.Area preferred)
		{
			SkillPlan.Method method = (SkillPlan.Method) trainingMethod.getSelectedItem();
			List<SkillPlan.Area> available = SkillPlan.areasFor(skill, method);
			trainingArea.setModel(new DefaultComboBoxModel<>(available.toArray(new SkillPlan.Area[0])));
			if (preferred != null && available.contains(preferred))
			{
				trainingArea.setSelectedItem(preferred);
			}
			else if (available.contains(SkillPlan.defaultArea(skill)))
			{
				trainingArea.setSelectedItem(SkillPlan.defaultArea(skill));
			}
			else
			{
				trainingArea.setSelectedIndex(0);
			}
		}
	}

	private static final class QueuedGoal
	{
		private final Skill skill;
		private final SkillGoal fishingGoal;

		private QueuedGoal(Skill skill, SkillGoal fishingGoal)
		{
			this.skill = skill;
			this.fishingGoal = fishingGoal;
		}

		private static QueuedGoal skill(Skill skill)
		{
			return new QueuedGoal(skill, null);
		}

		private static QueuedGoal fishing(SkillGoal goal)
		{
			return new QueuedGoal(Skill.FISHING, goal);
		}
	}
}
