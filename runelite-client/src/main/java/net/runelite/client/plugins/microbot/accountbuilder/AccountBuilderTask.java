package net.runelite.client.plugins.microbot.accountbuilder;

import lombok.extern.slf4j.Slf4j;
import net.runelite.api.Client;
import net.runelite.api.EquipmentInventorySlot;
import net.runelite.api.NPC;
import net.runelite.api.NPCComposition;
import net.runelite.api.Player;
import net.runelite.api.Quest;
import net.runelite.api.QuestState;
import net.runelite.api.Skill;
import net.runelite.api.coords.WorldPoint;
import net.runelite.api.gameval.ObjectID;
import net.runelite.api.gameval.ObjectID1;
import net.runelite.api.widgets.WidgetInfo;
import net.runelite.client.callback.ClientThread;
import net.runelite.client.game.FishingSpot;
import net.runelite.client.plugins.microbot.Microbot;
import net.runelite.client.plugins.microbot.Script;
import net.runelite.client.plugins.microbot.api.npc.models.Rs2NpcModel;
import net.runelite.client.plugins.microbot.api.tileobject.models.Rs2TileObjectModel;
import net.runelite.client.plugins.microbot.util.antiban.Rs2Antiban;
import net.runelite.client.plugins.microbot.util.antiban.enums.Activity;
import net.runelite.client.plugins.microbot.util.bank.Rs2Bank;
import net.runelite.client.plugins.microbot.util.combat.Rs2Combat;
import net.runelite.client.plugins.microbot.util.equipment.Rs2Equipment;
import net.runelite.client.plugins.microbot.util.inventory.Rs2Inventory;
import net.runelite.client.plugins.microbot.util.inventory.Rs2ItemModel;
import net.runelite.client.plugins.microbot.util.magic.Rs2CombatSpells;
import net.runelite.client.plugins.microbot.util.player.Rs2Player;
import net.runelite.client.plugins.microbot.util.walker.Rs2Walker;
import net.runelite.client.plugins.microbot.util.widget.Rs2Widget;

import javax.inject.Inject;
import javax.inject.Singleton;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.Comparator;
import java.util.EnumMap;
import java.util.EnumSet;
import java.util.HashMap;
import java.util.HashSet;
import java.util.Iterator;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Random;
import java.util.Set;
import java.util.concurrent.TimeUnit;
import java.util.function.Consumer;
import java.util.function.Predicate;

@Slf4j
@Singleton
public class AccountBuilderTask extends Script
{
	public enum ProgressionMode
	{
		QUEUE,
		RANDOM
	}

	private enum FishingPreparationStage
	{
		NONE,
		OPEN_BANK,
		DEPOSIT_OLD_ITEMS,
		WITHDRAW_TOOL,
		WITHDRAW_SUPPLY,
		VERIFY_LOADOUT,
		CLOSE_BANK
	}

	private static final Set<Skill> F2P_SKILLS = Collections.unmodifiableSet(EnumSet.of(
		Skill.ATTACK, Skill.STRENGTH, Skill.DEFENCE, Skill.HITPOINTS, Skill.RANGED, Skill.PRAYER, Skill.MAGIC,
		Skill.MINING, Skill.SMITHING, Skill.FISHING, Skill.COOKING, Skill.FIREMAKING, Skill.WOODCUTTING,
		Skill.CRAFTING, Skill.RUNECRAFT
	));
	private static final long LOOP_DELAY_MS = 600L;
	private static final long FISHING_RETRY_DELAY_NANOS = TimeUnit.MILLISECONDS.toNanos(2500);
	private static final long OBJECT_RETRY_DELAY_NANOS = TimeUnit.MILLISECONDS.toNanos(1000);
	private static final String[] F2P_AXES = {
		"Bronze axe", "Iron axe", "Steel axe", "Black axe", "Mithril axe", "Adamant axe", "Rune axe"
	};
	private static final String[] F2P_PICKAXES = {
		"Bronze pickaxe", "Iron pickaxe", "Steel pickaxe", "Black pickaxe",
		"Mithril pickaxe", "Adamant pickaxe", "Rune pickaxe"
	};
	private static final String[] F2P_FISHING_GEAR = {
		"Small fishing net", "Fishing rod", "Fishing bait", "Fly fishing rod", "Feather",
		"Harpoon", "Lobster pot"
	};

	@Inject
	private Client client;
	@Inject
	private ClientThread clientThread;

	private final Random random = new Random();
	private volatile Consumer<String> statusListener = ignored -> { };
	private volatile List<SkillGoal> goals = Collections.emptyList();
	private volatile ProgressionMode progressionMode = ProgressionMode.QUEUE;
	private volatile boolean paused;
	private volatile SkillGoal currentGoal;
	private volatile int lastReportedLevel = -1;
	private volatile boolean autoCastConfigured;
	private volatile boolean combatStyleConfigured;
	private volatile boolean completionStarted;
	private volatile String currentStatus = "Idle.";
	private volatile int currentSkillLevel;
	private volatile Map<Skill, Integer> startingExperience = Collections.emptyMap();
	private volatile Map<Skill, Long> experienceGained = Collections.emptyMap();
	private final EnumMap<Skill, Long> activeTrainingNanos = new EnumMap<>(Skill.class);
	private volatile Map<Skill, Long> activeTrainingSnapshot = Collections.emptyMap();
	private volatile Skill timedSkill;
	private volatile long lastMetricUpdateNanos;
	private volatile long runStartedAtNanos;
	private volatile Map<Integer, Long> bankedItemQuantities = Collections.emptyMap();
	private volatile Map<Integer, Integer> inventoryBaselineCounts = Collections.emptyMap();
	private volatile long fishingCatchCount;
	private volatile int fishingInventoryCount;
	private volatile int inventorySlotsUsed;
	private Map<Integer, Integer> lastFishingItemCounts = Collections.emptyMap();
	private volatile FishingPlan.TargetFish currentFishingFish;
	private volatile FishingPlan.Area currentFishingArea;
	private volatile String currentFishingAction;
	private volatile long nextFishingAttemptNanos;
	private volatile long nextNpcActionAttemptNanos;
	private volatile long nextObjectAttemptNanos;
	private volatile long nextBankAttemptNanos;
	private SkillGoal previousGoal;
	private SkillGoal preparedFishingGoal;
	private SkillGoal fishingPreparationGoal;
	private FishingPreparationStage fishingPreparationStage = FishingPreparationStage.NONE;
	private PendingDeposit pendingDeposit;

	public static boolean isFreeToPlaySkill(Skill skill)
	{
		return F2P_SKILLS.contains(skill);
	}

	public void setStatusListener(Consumer<String> listener)
	{
		statusListener = listener == null ? ignored -> { } : listener;
	}

	public synchronized boolean start(List<SkillGoal> requestedGoals, ProgressionMode mode)
	{
		if (!Microbot.isLoggedIn())
		{
			publishStatus("Log in before starting Account Builder.");
			return false;
		}
		if (requestedGoals == null || requestedGoals.isEmpty())
		{
			publishStatus("Select at least one skill and target level.");
			return false;
		}
		if (requestedGoals.stream().anyMatch(goal -> !isFreeToPlaySkill(goal.getSkill())))
		{
			publishStatus("Only free-to-play skills can be selected.");
			return false;
		}
		if (requestedGoals.stream().anyMatch(goal -> goal.getSkill() == Skill.RUNECRAFT)
			&& !clientThread.runOnClientThreadOptional(
				() -> Rs2Player.getQuestState(Quest.RUNE_MYSTERIES) == QuestState.FINISHED
			).orElse(false))
		{
			if (isRunning())
			{
				shutdown();
			}
			publishStatus("Stopped: complete Rune Mysteries before selecting Runecrafting.");
			return false;
		}

		if (isRunning())
		{
			shutdown();
		}
		goals = Collections.unmodifiableList(new ArrayList<>(requestedGoals));
		progressionMode = mode == null ? ProgressionMode.QUEUE : mode;
		paused = false;
		completionStarted = false;
		autoCastConfigured = false;
		combatStyleConfigured = false;
		lastReportedLevel = -1;
		currentGoal = null;
		currentSkillLevel = 0;
		startingExperience = readExperience(goals);
		experienceGained = Collections.emptyMap();
		activeTrainingNanos.clear();
		activeTrainingSnapshot = Collections.emptyMap();
		timedSkill = null;
		lastMetricUpdateNanos = System.nanoTime();
		bankedItemQuantities = Collections.emptyMap();
		pendingDeposit = null;
		inventoryBaselineCounts = inventoryCountsForResources(bankResourcesFor(goals));
		fishingCatchCount = 0;
		lastFishingItemCounts = inventoryCountsForResources(resourcesFor(Skill.FISHING));
		fishingInventoryCount = sumItemCounts(lastFishingItemCounts);
		inventorySlotsUsed = Rs2Inventory.count();
		currentFishingFish = null;
		currentFishingArea = null;
		currentFishingAction = null;
		previousGoal = null;
		preparedFishingGoal = null;
		fishingPreparationGoal = null;
		fishingPreparationStage = FishingPreparationStage.NONE;
		nextFishingAttemptNanos = 0;
		nextNpcActionAttemptNanos = 0;
		nextObjectAttemptNanos = 0;
		nextBankAttemptNanos = 0;
		runStartedAtNanos = System.nanoTime();
		publishStatus("Starting Account Builder...");
		mainScheduledFuture = scheduledExecutorService.scheduleWithFixedDelay(() ->
		{
			try
			{
				tick();
			}
			catch (RuntimeException ex)
			{
				log.error("Account Builder stopped after an error", ex);
				publishStatus("Stopped after an error: " + ex.getMessage());
				shutdown();
			}
		}, 0, LOOP_DELAY_MS, TimeUnit.MILLISECONDS);
		return true;
	}

	public synchronized void pause()
	{
		recordActiveTrainingTime();
		paused = !paused;
		lastMetricUpdateNanos = System.nanoTime();
		lastReportedLevel = -1;
		publishStatus(paused ? "Paused." : "Resuming.");
	}

	public synchronized void stop()
	{
		shutdown();
		publishStatus("Stopped.");
	}

	@Override
	public synchronized void shutdown()
	{
		recordActiveTrainingTime();
		paused = false;
		currentGoal = null;
		timedSkill = null;
		runStartedAtNanos = 0;
		previousGoal = null;
		preparedFishingGoal = null;
		fishingPreparationGoal = null;
		fishingPreparationStage = FishingPreparationStage.NONE;
		goals = Collections.emptyList();
		super.shutdown();
	}

	public SkillGoal getCurrentGoal()
	{
		return currentGoal;
	}

	public String getCurrentStatus()
	{
		return currentStatus;
	}

	public int getCurrentSkillLevel()
	{
		return currentSkillLevel;
	}

	public long getRunTimeMillis()
	{
		long startedAt = runStartedAtNanos;
		return startedAt == 0 ? 0 : TimeUnit.NANOSECONDS.toMillis(
			Math.max(0, System.nanoTime() - startedAt));
	}

	public boolean isPaused()
	{
		return paused;
	}

	public long getExperienceGained(Skill skill)
	{
		return experienceGained.getOrDefault(skill, 0L);
	}

	public long getActiveTrainingMillis(Skill skill)
	{
		long elapsedNanos = activeTrainingSnapshot.getOrDefault(skill, 0L);
		if (!paused && !completionStarted && timedSkill == skill && lastMetricUpdateNanos > 0)
		{
			elapsedNanos += Math.max(0, System.nanoTime() - lastMetricUpdateNanos);
		}
		return TimeUnit.NANOSECONDS.toMillis(elapsedNanos);
	}

	public long getBankGoalTrainingMillis()
	{
		Set<Skill> bankSkills = new HashSet<>();
		for (SkillGoal goal : goals)
		{
			if (goal.getInventoryPolicy() == SkillGoal.InventoryPolicy.BANK)
			{
				bankSkills.add(goal.getSkill());
			}
		}
		long elapsedMillis = 0;
		for (Skill skill : bankSkills)
		{
			elapsedMillis += getActiveTrainingMillis(skill);
		}
		return elapsedMillis;
	}

	public boolean hasBankGoals()
	{
		return goals.stream().anyMatch(goal -> goal.getInventoryPolicy() == SkillGoal.InventoryPolicy.BANK);
	}

	public Map<Integer, Long> getBankedItemQuantities()
	{
		return bankedItemQuantities;
	}

	public long getFishingCatchCount()
	{
		return fishingCatchCount;
	}

	public int getFishingInventoryCount()
	{
		return fishingInventoryCount;
	}

	public int getInventorySlotsUsed()
	{
		return inventorySlotsUsed;
	}

	public FishingPlan.TargetFish getCurrentFishingFish()
	{
		return currentFishingFish;
	}

	public FishingPlan.Area getCurrentFishingArea()
	{
		return currentFishingArea;
	}

	public String getCurrentFishingAction()
	{
		return currentFishingAction;
	}

	private void tick()
	{
		if (!super.run())
		{
			return;
		}
		recordActiveTrainingTime();
		updateExperienceGained();
		resolvePendingDeposit();
		updateFishingInventoryMetrics();
		if (paused || completionStarted)
		{
			return;
		}

		if (currentGoal == null || reached(currentGoal))
		{
			if (currentGoal != null)
			{
				previousGoal = currentGoal;
				publishStatus(currentGoal.getSkill().getName() + " reached level "
					+ currentGoal.getTargetLevel() + ".");
				currentGoal = null;
			}
			currentGoal = chooseNextGoal();
			if (currentGoal == null)
			{
				completeGoals();
				return;
			}
			preparedFishingGoal = null;
			fishingPreparationGoal = null;
			fishingPreparationStage = FishingPreparationStage.NONE;
			lastReportedLevel = -1;
			autoCastConfigured = false;
			combatStyleConfigured = false;
			currentFishingFish = null;
			currentFishingArea = null;
			currentFishingAction = null;
			nextFishingAttemptNanos = 0;
			nextNpcActionAttemptNanos = 0;
			nextObjectAttemptNanos = 0;
			setAntibanActivity(currentGoal.getSkill());
			timedSkill = currentGoal.getSkill();
			lastMetricUpdateNanos = System.nanoTime();
		}

		int currentLevel = getLevel(currentGoal.getSkill());
		currentSkillLevel = currentLevel;
		if (currentLevel != lastReportedLevel)
		{
			lastReportedLevel = currentLevel;
			publishStatus("Training " + currentGoal.getSkill().getName() + " - level "
				+ currentLevel + " / " + currentGoal.getTargetLevel() + ".");
		}
		if (isPlayerAnimating())
		{
			return;
		}
		performOneAction(currentGoal);
	}

	private SkillGoal chooseNextGoal()
	{
		List<SkillGoal> unfinished = firstUnfinishedGoalForEachSkill(goals, this::reached);
		if (unfinished.isEmpty())
		{
			return null;
		}
		return progressionMode == ProgressionMode.RANDOM
			? unfinished.get(random.nextInt(unfinished.size()))
			: unfinished.get(0);
	}

	static List<SkillGoal> firstUnfinishedGoalForEachSkill(
		List<SkillGoal> queuedGoals,
		Predicate<SkillGoal> reached
	)
	{
		List<SkillGoal> eligible = new ArrayList<>();
		Set<Skill> includedSkills = EnumSet.noneOf(Skill.class);
		for (SkillGoal goal : queuedGoals)
		{
			if (!reached.test(goal) && includedSkills.add(goal.getSkill()))
			{
				eligible.add(goal);
			}
		}
		return eligible;
	}

	private boolean reached(SkillGoal goal)
	{
		return getLevel(goal.getSkill()) >= goal.getTargetLevel();
	}

	private int getLevel(Skill skill)
	{
		return clientThread.runOnClientThreadOptional(() -> client.getRealSkillLevel(skill)).orElse(0);
	}

	private void setAntibanActivity(Skill skill)
	{
		Activity activity = Activity.fromSkill(skill);
		if (activity != null)
		{
			Rs2Antiban.setActivity(activity);
		}
	}

	private void performOneAction(SkillGoal goal)
	{
		if (goal.getSkill() != Skill.FISHING
			&& isGatheringSkill(goal.getSkill())
			&& Rs2Inventory.isFull()
			&& handleFullInventory(goal))
		{
			return;
		}

		switch (goal.getSkill())
		{
			case WOODCUTTING:
				if (!hasF2PToolAtLevel(F2P_AXES, EquipmentInventorySlot.WEAPON, getLevel(Skill.WOODCUTTING)))
				{
					publishStatus("Bring or wield a free-to-play axe before training Woodcutting.");
					break;
				}
				String woodcuttingTree = SkillPlan.treeName(
					goal.getTrainingMethod(), getLevel(Skill.WOODCUTTING));
				interactWithGoalObject(goal, new String[]{woodcuttingTree, woodcuttingTree + " tree"}, "Chop down",
					"Find a nearby free-to-play tree.");
				break;
			case MINING:
				if (!hasF2PToolAtLevel(F2P_PICKAXES, EquipmentInventorySlot.WEAPON, getLevel(Skill.MINING)))
				{
					publishStatus("Bring or wield a free-to-play pickaxe before training Mining.");
					break;
				}
				String miningOre = SkillPlan.miningOreName(
					goal.getTrainingMethod(), getLevel(Skill.MINING));
				interactWithGoalObject(goal,
					new String[]{F2PTrainingPlan.miningRockName(miningOre)},
					"Mine", "Find a nearby free-to-play ore rock and bring a pickaxe.");
				break;
			case FISHING:
				if (prepareFishingGoal(goal))
				{
					fish(goal);
				}
				break;
			case FIREMAKING:
				lightLogs();
				break;
			case PRAYER:
				pray();
				break;
			case COOKING:
				cook();
				break;
			case SMITHING:
				smelt();
				break;
			case CRAFTING:
				craft();
				break;
			case RUNECRAFT:
				craftRunes();
				break;
			case ATTACK:
			case STRENGTH:
			case DEFENCE:
			case HITPOINTS:
			case RANGED:
			case MAGIC:
				trainCombat(goal.getSkill());
				break;
			default:
				publishStatus("No free-to-play training strategy is available for "
					+ goal.getSkill().getName() + ".");
		}
	}

	private boolean isGatheringSkill(Skill skill)
	{
		return skill == Skill.WOODCUTTING || skill == Skill.MINING || skill == Skill.FISHING;
	}

	private boolean handleFullInventory(SkillGoal goal)
	{
		if (pendingDeposit != null)
		{
			return true;
		}
		String[] resources = resourcesFor(goal.getSkill());
		if (resources.length == 0)
		{
			publishStatus("Inventory is full. Clear space before continuing "
				+ goal.getSkill().getName() + ".");
			return true;
		}
		if (goal.getInventoryPolicy() == SkillGoal.InventoryPolicy.DROP)
		{
			if (!Rs2Inventory.dropAll(resources))
			{
				publishStatus("Could not drop gathered items; clear inventory space to continue.");
			}
			return true;
		}
		if (!Rs2Bank.isOpen())
		{
			long now = System.nanoTime();
			if (now < nextBankAttemptNanos)
			{
				return true;
			}
			nextBankAttemptNanos = now + FISHING_RETRY_DELAY_NANOS;
			publishStatus("Walking to the nearest bank to store gathered items.");
			if (!Rs2Bank.walkToBankAndUseBank())
			{
				publishStatus("Could not reach or open a bank. Move closer or choose Drop for this skill.");
			}
			return true;
		}
		Map<Integer, Integer> countsBeforeDeposit = inventoryCountsForResources(resources);
		boolean deposited = false;
		for (String resource : resources)
		{
			deposited |= Rs2Bank.depositAll(resource);
		}
		if (!deposited)
		{
			publishStatus("Bank is open but no gathered items were deposited.");
		}
		else
		{
			pendingDeposit = createPendingDeposit(resources, countsBeforeDeposit);
			Rs2Bank.closeBank();
			publishStatus(pendingDeposit == null
				? "Bank deposit requested; resuming training."
				: "Waiting for the bank deposit to be confirmed.");
		}
		return true;
	}

	private PendingDeposit createPendingDeposit(String[] resources, Map<Integer, Integer> countsBeforeDeposit)
	{
		Map<Integer, PendingDepositItem> items = new HashMap<>();
		for (Map.Entry<Integer, Integer> entry : countsBeforeDeposit.entrySet())
		{
			int baseline = inventoryBaselineCounts.getOrDefault(entry.getKey(), 0);
			long newlyGathered = newlyGatheredQuantity(entry.getValue(), baseline);
			items.put(entry.getKey(), new PendingDepositItem(entry.getValue(), newlyGathered));
		}
		return items.isEmpty() ? null : new PendingDeposit(resources.clone(), items, System.nanoTime());
	}

	private void resolvePendingDeposit()
	{
		PendingDeposit pending = pendingDeposit;
		if (pending == null)
		{
			return;
		}

		Map<Integer, Integer> currentCounts = inventoryCountsForResources(pending.resources);
		Iterator<Map.Entry<Integer, PendingDepositItem>> iterator = pending.items.entrySet().iterator();
		while (iterator.hasNext())
		{
			Map.Entry<Integer, PendingDepositItem> entry = iterator.next();
			PendingDepositItem item = entry.getValue();
			int currentQuantity = currentCounts.getOrDefault(entry.getKey(), 0);
			int removedQuantity = Math.max(0, item.lastObservedQuantity - currentQuantity);
			if (removedQuantity > 0)
			{
				long confirmedQuantity = confirmedBankedQuantity(removedQuantity, item.newlyGatheredQuantity);
				if (confirmedQuantity > 0)
				{
					addBankedItemQuantity(entry.getKey(), confirmedQuantity);
					item.newlyGatheredQuantity -= confirmedQuantity;
				}
				item.lastObservedQuantity = currentQuantity;
				if (item.newlyGatheredQuantity == 0 || currentQuantity == 0)
				{
					iterator.remove();
				}
			}
		}

		if (pending.items.isEmpty())
		{
			updateInventoryBaseline(currentCounts, pending.itemIds);
			pendingDeposit = null;
			publishStatus("Bank deposit confirmed; resuming training.");
		}
		else if (System.nanoTime() - pending.startedAtNanos >= TimeUnit.SECONDS.toNanos(10))
		{
			Map<Integer, Integer> adjustedBaseline = new HashMap<>(inventoryBaselineCounts);
			for (Integer itemId : pending.itemIds)
			{
				PendingDepositItem item = pending.items.get(itemId);
				int currentQuantity = currentCounts.getOrDefault(itemId, 0);
				long unconfirmedQuantity = item == null ? 0 : item.newlyGatheredQuantity;
				adjustedBaseline.put(itemId, (int) Math.max(0, currentQuantity - unconfirmedQuantity));
			}
			inventoryBaselineCounts = Collections.unmodifiableMap(adjustedBaseline);
			pendingDeposit = null;
			publishStatus("Could not confirm all deposited items; unconfirmed value was excluded.");
		}
	}

	private void addBankedItemQuantity(int itemId, long quantity)
	{
		Map<Integer, Long> updated = new HashMap<>(bankedItemQuantities);
		updated.merge(itemId, quantity, Long::sum);
		bankedItemQuantities = Collections.unmodifiableMap(updated);
	}

	private void updateInventoryBaseline(Map<Integer, Integer> currentCounts, Set<Integer> itemIds)
	{
		Map<Integer, Integer> updated = new HashMap<>(inventoryBaselineCounts);
		for (Integer itemId : itemIds)
		{
			updated.put(itemId, currentCounts.getOrDefault(itemId, 0));
		}
		inventoryBaselineCounts = Collections.unmodifiableMap(updated);
	}

	private Map<Integer, Integer> inventoryCountsForResources(String[] resources)
	{
		if (resources.length == 0)
		{
			return Collections.emptyMap();
		}
		Map<Integer, Integer> counts = new HashMap<>();
		for (Rs2ItemModel item : Rs2Inventory.all())
		{
			if (matchesAnyResource(item.getName(), resources))
			{
				counts.merge(item.getId(), item.getQuantity(), Integer::sum);
			}
		}
		return Collections.unmodifiableMap(counts);
	}

	private boolean matchesAnyResource(String itemName, String[] resources)
	{
		String normalizedItemName = itemName.toLowerCase(Locale.ROOT);
		for (String resource : resources)
		{
			String normalizedResource = resource.toLowerCase(Locale.ROOT);
			if (normalizedItemName.equals(normalizedResource) || normalizedItemName.contains(normalizedResource))
			{
				return true;
			}
		}
		return false;
	}

	private String[] bankResourcesFor(List<SkillGoal> selectedGoals)
	{
		Set<String> resources = new HashSet<>();
		for (SkillGoal goal : selectedGoals)
		{
			if (goal.getInventoryPolicy() == SkillGoal.InventoryPolicy.BANK)
			{
				resources.addAll(Arrays.asList(resourcesFor(goal.getSkill())));
			}
		}
		return resources.toArray(new String[0]);
	}

	private Map<Skill, Integer> readExperience(List<SkillGoal> selectedGoals)
	{
		Set<Skill> selectedSkills = EnumSet.noneOf(Skill.class);
		for (SkillGoal goal : selectedGoals)
		{
			selectedSkills.add(goal.getSkill());
		}
		return clientThread.runOnClientThreadOptional(() ->
		{
			Map<Skill, Integer> experience = new EnumMap<>(Skill.class);
			for (Skill skill : selectedSkills)
			{
				experience.put(skill, client.getSkillExperience(skill));
			}
			return experience;
		}).map(Collections::unmodifiableMap).orElse(Collections.emptyMap());
	}

	private void updateExperienceGained()
	{
		Map<Skill, Integer> currentExperience = readExperience(goals);
		Map<Skill, Long> gained = new EnumMap<>(Skill.class);
		for (Map.Entry<Skill, Integer> entry : startingExperience.entrySet())
		{
			long delta = currentExperience.getOrDefault(entry.getKey(), entry.getValue()) - (long) entry.getValue();
			gained.put(entry.getKey(), Math.max(0, delta));
		}
		experienceGained = Collections.unmodifiableMap(gained);
	}

	private synchronized void recordActiveTrainingTime()
	{
		long now = System.nanoTime();
		if (lastMetricUpdateNanos > 0 && !paused && !completionStarted && timedSkill != null)
		{
			long elapsed = Math.max(0, now - lastMetricUpdateNanos);
			activeTrainingNanos.merge(timedSkill, elapsed, Long::sum);
			activeTrainingSnapshot = Collections.unmodifiableMap(new EnumMap<>(activeTrainingNanos));
		}
		lastMetricUpdateNanos = now;
	}

	private void updateFishingInventoryMetrics()
	{
		Map<Integer, Integer> currentCounts = inventoryCountsForResources(resourcesFor(Skill.FISHING));
		if (!paused && currentGoal != null && currentGoal.getSkill() == Skill.FISHING)
		{
			fishingCatchCount += newlyCaughtFishCount(lastFishingItemCounts, currentCounts);
		}
		lastFishingItemCounts = currentCounts;
		fishingInventoryCount = sumItemCounts(currentCounts);
		inventorySlotsUsed = Rs2Inventory.count();
	}

	private static int sumItemCounts(Map<Integer, Integer> itemCounts)
	{
		int total = 0;
		for (Integer count : itemCounts.values())
		{
			total += count;
		}
		return total;
	}

	static long newlyCaughtFishCount(Map<Integer, Integer> previousCounts, Map<Integer, Integer> currentCounts)
	{
		long caught = 0;
		for (Map.Entry<Integer, Integer> entry : currentCounts.entrySet())
		{
			caught += Math.max(0, entry.getValue() - previousCounts.getOrDefault(entry.getKey(), 0));
		}
		return caught;
	}

	static long newlyGatheredQuantity(int inventoryQuantity, int baselineQuantity)
	{
		return Math.max(0, inventoryQuantity - baselineQuantity);
	}

	static long confirmedBankedQuantity(int removedQuantity, long newlyGatheredQuantity)
	{
		return Math.min(Math.max(0, removedQuantity), newlyGatheredQuantity);
	}

	private String[] resourcesFor(Skill skill)
	{
		switch (skill)
		{
			case WOODCUTTING:
			case FIREMAKING:
				return new String[]{"Logs", "Oak logs", "Willow logs", "Maple logs", "Yew logs", "Ashes"};
			case MINING:
				return new String[]{"Copper ore", "Tin ore", "Iron ore", "Coal", "Silver ore",
					"Gold ore", "Mithril ore", "Adamantite ore", "Runite ore"};
			case FISHING:
				return new String[]{"Raw shrimps", "Raw anchovies", "Raw sardine", "Raw herring",
					"Raw trout", "Raw salmon", "Raw pike", "Raw tuna", "Raw lobster", "Raw swordfish"};
			case COOKING:
				return new String[]{"Raw shrimps", "Raw anchovies", "Raw sardine", "Raw herring",
					"Raw trout", "Raw salmon", "Raw pike", "Shrimps", "Anchovies", "Sardine",
					"Herring", "Trout", "Salmon", "Pike", "Raw tuna", "Raw lobster", "Raw swordfish",
					"Tuna", "Lobster", "Swordfish"};
			case PRAYER:
				return new String[]{"Bones", "Big bones", "Vile ashes"};
			case SMITHING:
				return new String[]{"Bronze bar", "Iron bar", "Steel bar", "Silver bar", "Gold bar",
					"Mithril bar", "Adamantite bar", "Runite bar"};
			case CRAFTING:
				return new String[]{"Leather", "Soft clay", "Pot", "Bowl", "Unstrung symbol",
					"Hard leather", "Leather gloves", "Leather boots", "Leather cowl",
					"Leather vambraces", "Leather body", "Leather chaps", "Hard leather body"};
			case RUNECRAFT:
				return new String[]{"Rune essence", "Air rune", "Mind rune", "Water rune",
					"Earth rune", "Fire rune", "Body rune"};
			default:
				return new String[0];
		}
	}

	private void interactWithObject(String[] names, String action, String unavailableMessage)
	{
		long now = System.nanoTime();
		if (now < nextObjectAttemptNanos)
		{
			return;
		}

		boolean acted = Microbot.getRs2TileObjectCache().query()
			.withNames(names)
			.withAction(action)
			.interact(action, 12);
		nextObjectAttemptNanos = now + (acted ? OBJECT_RETRY_DELAY_NANOS : FISHING_RETRY_DELAY_NANOS);
		if (!acted)
		{
			publishStatus(unavailableMessage);
		}
	}

	private void interactWithGoalObject(
		SkillGoal goal,
		String[] names,
		String action,
		String unavailableMessage
	)
	{
		SkillPlan.Area area = goal.getTrainingArea();
		SkillPlan.Method method = goal.getTrainingMethod();
		int skillLevel = getLevel(goal.getSkill());
		if (goal.getSkill() == Skill.MINING && method != SkillPlan.Method.AUTOMATIC
			&& skillLevel < method.getRequiredLevel())
		{
			area = SkillPlan.Area.NEAREST;
			publishStatus("Training with lower-level ore until " + method + " unlocks.");
		}
		WorldPoint destination = area.getDestination();
		if (!walkToArea(destination, area.toString()))
		{
			return;
		}
		if (destination == null)
		{
			interactWithObject(names, action, unavailableMessage);
			return;
		}

		long now = System.nanoTime();
		if (now < nextObjectAttemptNanos)
		{
			return;
		}
		boolean acted = Microbot.getRs2TileObjectCache().query()
			.withNames(names)
			.within(destination, 15)
			.withAction(action)
			.interact(action, 12);
		nextObjectAttemptNanos = now + (acted ? OBJECT_RETRY_DELAY_NANOS : FISHING_RETRY_DELAY_NANOS);
		if (!acted)
		{
			publishStatus(unavailableMessage + " No matching object was found near "
				+ area + ".");
		}
	}

	private boolean walkToArea(WorldPoint destination, String areaName)
	{
		if (destination == null)
		{
			return true;
		}
		WorldPoint playerLocation = Rs2Player.getWorldLocation();
		if (playerLocation != null && playerLocation.distanceTo(destination) <= 8)
		{
			return true;
		}
		long now = System.nanoTime();
		if (now < nextObjectAttemptNanos)
		{
			return false;
		}
		nextObjectAttemptNanos = now + FISHING_RETRY_DELAY_NANOS;
		publishStatus("Walking to " + areaName + " for training.");
		if (!Rs2Walker.walkTo(destination, 6))
		{
			publishStatus("Could not route to " + areaName + ". Choose another area or move closer.");
		}
		return false;
	}

	private boolean prepareFishingGoal(SkillGoal goal)
	{
		FishingPlan.TargetFish fish = goal.getTargetFish();
		if (fish == FishingPlan.TargetFish.AUTOMATIC)
		{
			preparedFishingGoal = goal;
			previousGoal = null;
			return true;
		}
		if (goal.getTargetLevel() < fish.getRequiredLevel())
		{
			publishStatus(fish + " requires Fishing level " + fish.getRequiredLevel()
				+ "; set this goal's target to at least that level.");
			return false;
		}
		if (!supportsArea(goal.getFishingArea(), fish))
		{
			publishStatus("Choose an area with a " + fish.getSpotType() + " fishing spot for " + fish + ".");
			return false;
		}

		int fishingLevel = getLevel(Skill.FISHING);
		boolean switchingFromFishing = previousGoal != null && previousGoal.getSkill() == Skill.FISHING;
		if (preparedFishingGoal == goal)
		{
			if (fishingLevel < fish.getRequiredLevel()
				|| (hasFishingTool(fish) && !switchingFromFishing))
			{
				return true;
			}
			if (previousGoal == null)
			{
				previousGoal = goal;
			}
			preparedFishingGoal = null;
			fishingPreparationGoal = null;
			fishingPreparationStage = FishingPreparationStage.NONE;
		}
		if (fishingLevel < fish.getRequiredLevel())
		{
			preparedFishingGoal = goal;
			if (!hasFishingTool(fish) && previousGoal == null)
			{
				previousGoal = goal;
			}
			return true;
		}

		if (fishingPreparationGoal != goal)
		{
			if (!switchingFromFishing && hasFishingTool(fish))
			{
				preparedFishingGoal = goal;
				previousGoal = null;
				return true;
			}
			fishingPreparationGoal = goal;
			fishingPreparationStage = FishingPreparationStage.OPEN_BANK;
		}

		switch (fishingPreparationStage)
		{
			case OPEN_BANK:
				if (Rs2Bank.isOpen())
				{
					fishingPreparationStage = FishingPreparationStage.DEPOSIT_OLD_ITEMS;
					return false;
				}
				long now = System.nanoTime();
				if (now < nextBankAttemptNanos)
				{
					return false;
				}
				nextBankAttemptNanos = now + FISHING_RETRY_DELAY_NANOS;
				publishStatus("Finding a bank to prepare " + fish + " fishing gear.");
				if (!Rs2Bank.walkToBankAndUseBank())
				{
					publishStatus("Could not reach or open a bank to prepare " + fish
						+ ". Check your route and bank access.");
				}
				return false;
			case DEPOSIT_OLD_ITEMS:
				if (!Rs2Bank.isOpen())
				{
					fishingPreparationStage = FishingPreparationStage.OPEN_BANK;
					return false;
				}
				if (pendingDeposit != null)
				{
					publishStatus("Waiting for the previous bank deposit to be confirmed.");
					return false;
				}

				String[] resources = resourcesFor(Skill.FISHING);
				Map<Integer, Integer> countsBeforeDeposit = inventoryCountsForResources(resources);
				SkillGoal catchGoal = previousGoal != null && previousGoal.getSkill() == Skill.FISHING
					? previousGoal
					: goal;
				if (!countsBeforeDeposit.isEmpty())
				{
					if (catchGoal.getInventoryPolicy() == SkillGoal.InventoryPolicy.DROP)
					{
						if (!Rs2Inventory.dropAll(resources))
						{
							publishStatus("Could not clear the previous fishing catches from your inventory.");
							return false;
						}
					}
					else
					{
						boolean deposited = false;
						for (String resource : resources)
						{
							deposited |= Rs2Bank.depositAll(resource, true);
						}
						if (!deposited)
						{
							publishStatus("Could not deposit the previous fishing catches at the bank.");
							return false;
						}
						pendingDeposit = createPendingDeposit(resources, countsBeforeDeposit);
					}
				}

				for (String item : F2P_FISHING_GEAR)
				{
					if (!isRequiredFishingItem(item, fish) && Rs2Inventory.hasItem(item, true)
						&& !Rs2Bank.depositAll(item, true))
					{
						publishStatus("Could not bank the previous fishing gear (" + item + ").");
						return false;
					}
				}
				fishingPreparationStage = FishingPreparationStage.WITHDRAW_TOOL;
				return false;
			case WITHDRAW_TOOL:
				if (!Rs2Bank.isOpen())
				{
					fishingPreparationStage = FishingPreparationStage.OPEN_BANK;
					return false;
				}
				String tool = fish.getRequiredTool();
				if (!Rs2Inventory.hasItem(tool, true))
				{
					if (!Rs2Bank.hasItem(tool, true))
					{
						publishStatus("Bank is missing " + tool + ", required to fish for " + fish + ".");
						return false;
					}
					if (Rs2Inventory.isFull())
					{
						publishStatus("Free an inventory slot to withdraw " + tool + " from the bank.");
						return false;
					}
					if (!Rs2Bank.withdrawX(true, tool, 1, true))
					{
						publishStatus("Could not withdraw " + tool + " from the bank.");
						return false;
					}
				}
				fishingPreparationStage = FishingPreparationStage.WITHDRAW_SUPPLY;
				return false;
			case WITHDRAW_SUPPLY:
				if (!Rs2Bank.isOpen())
				{
					fishingPreparationStage = FishingPreparationStage.OPEN_BANK;
					return false;
				}
				String supply = fish.getRequiredSupply();
				if (supply != null)
				{
					boolean hasSupply = Rs2Inventory.hasItem(supply, true);
					if (Rs2Bank.hasItem(supply, true))
					{
						if (Rs2Inventory.isFull() && !hasSupply)
						{
							publishStatus("Free an inventory slot to withdraw " + supply + " from the bank.");
							return false;
						}
						if (!Rs2Inventory.isFull() && !Rs2Bank.withdrawAll(false, supply, true))
						{
							publishStatus("Could not withdraw " + supply + " from the bank.");
							return false;
						}
					}
					else if (!hasSupply)
					{
						publishStatus("Bank and inventory are missing " + supply
							+ ", required to fish for " + fish + ".");
						return false;
					}
				}
				fishingPreparationStage = FishingPreparationStage.VERIFY_LOADOUT;
				return false;
			case VERIFY_LOADOUT:
				if (!Rs2Bank.isOpen())
				{
					fishingPreparationStage = FishingPreparationStage.OPEN_BANK;
					return false;
				}
				if (!Rs2Inventory.hasItem(fish.getRequiredTool(), true))
				{
					publishStatus("Waiting for " + fish.getRequiredTool() + " to appear in your inventory.");
					fishingPreparationStage = FishingPreparationStage.WITHDRAW_TOOL;
					return false;
				}
				if (fish.getRequiredSupply() != null
					&& !Rs2Inventory.hasItem(fish.getRequiredSupply(), true))
				{
					publishStatus("Waiting for " + fish.getRequiredSupply() + " to appear in your inventory.");
					fishingPreparationStage = FishingPreparationStage.WITHDRAW_SUPPLY;
					return false;
				}
				fishingPreparationStage = FishingPreparationStage.CLOSE_BANK;
				return false;
			case CLOSE_BANK:
				if (Rs2Bank.isOpen() && !Rs2Bank.closeBank())
				{
					publishStatus("Could not close the bank after preparing " + fish + " fishing gear.");
					return false;
				}
				preparedFishingGoal = goal;
				fishingPreparationGoal = null;
				fishingPreparationStage = FishingPreparationStage.NONE;
				previousGoal = null;
				publishStatus("Fishing gear ready for " + fish + ".");
				return true;
			default:
				fishingPreparationStage = FishingPreparationStage.OPEN_BANK;
				return false;
		}
	}

	private boolean isRequiredFishingItem(String item, FishingPlan.TargetFish fish)
	{
		return item.equalsIgnoreCase(fish.getRequiredTool())
			|| item.equalsIgnoreCase(fish.getRequiredSupply());
	}

	private void fish(SkillGoal goal)
	{
		if (Rs2Inventory.isFull() && handleFullInventory(goal))
		{
			return;
		}
		if (System.nanoTime() < nextFishingAttemptNanos)
		{
			return;
		}

		int fishingLevel = getLevel(Skill.FISHING);
		FishingPlan.TargetFish requestedFish = goal.getTargetFish();
		FishingPlan.Area requestedArea = goal.getFishingArea();
		WorldPoint playerLocation = Rs2Player.getWorldLocation();
		if (requestedFish != FishingPlan.TargetFish.AUTOMATIC
			&& goal.getTargetLevel() < requestedFish.getRequiredLevel())
		{
			deferFishingAttempt();
			publishStatus("Raise the Fishing goal to level " + requestedFish.getRequiredLevel()
				+ " or choose a fish available by level " + goal.getTargetLevel() + ".");
			return;
		}

		FishingPlan.TargetFish fish = resolveFish(requestedFish, requestedArea, fishingLevel);
		if (fish == null)
		{
			deferFishingAttempt();
			publishStatus(getFishingPreflightMessage(requestedFish, requestedArea, fishingLevel));
			return;
		}

		currentFishingFish = fish;
		if (requestedFish != FishingPlan.TargetFish.AUTOMATIC && fish != requestedFish)
		{
			publishStatus("Training toward " + requestedFish + " with " + fish + " until its level or tool requirement is met.");
		}

		FishingPlan.Area area = requestedArea == FishingPlan.Area.NEAREST
			? FishingPlan.Area.nearestFor(fish.getSpotType(), playerLocation)
			: requestedArea;
		if (area == null || !area.supports(fish.getSpotType()))
		{
			deferFishingAttempt();
			publishStatus("The selected area has no suitable spot for " + fish + ". Choose the nearest suitable area.");
			return;
		}
		currentFishingArea = area;

		WorldPoint destination = area.getDestination(playerLocation);
		if (destination == null)
		{
			deferFishingAttempt();
			publishStatus("No route destination is available for " + area + ".");
			return;
		}

		if (playerLocation == null || playerLocation.distanceTo(destination) > 8)
		{
			publishStatus("Finding the shortest route to " + area + " to fish for " + fish + ".");
			if (!Rs2Walker.walkTo(destination, 6))
			{
				deferFishingAttempt();
				publishStatus("Could not reach " + area + " by the shortest route. Check required travel items and transport access.");
			}
			return;
		}

		Rs2NpcModel spot = Microbot.getRs2NpcCache().query()
			.withName("Fishing spot")
			.where(npc -> FishingSpot.findSpot(npc.getId()) == fish.getSpotType())
			.within(destination, 15)
			.nearestOnClientThread();
		if (spot == null)
		{
			deferFishingAttempt();
			publishStatus("No compatible fishing spot at " + area + "; checking again shortly.");
			return;
		}

		String[] availableActions = getNpcActions(spot);
		String action = fish.getAvailableAction(availableActions);
		if (action == null)
		{
			deferFishingAttempt();
			publishStatus("Spot actions do not include " + fish.getAction()
				+ "; available: " + formatActions(availableActions) + ".");
			return;
		}

		currentFishingAction = action;
		boolean acted = spot.click(action);
		deferFishingAttempt();
		publishStatus(acted
			? "Fishing for " + fish + " at " + area + " using " + action + "."
			: "Could not start fishing at " + area + "; retrying shortly.");
	}

	private String[] getNpcActions(Rs2NpcModel spot)
	{
		return clientThread.runOnClientThreadOptional(() ->
		{
			NPC npc = spot.getNpc();
			if (npc == null)
			{
				return null;
			}
			NPCComposition composition = client.getNpcDefinition(npc.getId());
			return composition == null ? null : composition.getActions();
		}).orElse(null);
	}

	private String getFishingPreflightMessage(
		FishingPlan.TargetFish fish,
		FishingPlan.Area area,
		int fishingLevel
	)
	{
		if (fish != FishingPlan.TargetFish.AUTOMATIC)
		{
			if (fishingLevel < fish.getRequiredLevel())
			{
				return fish + " requires Fishing level " + fish.getRequiredLevel()
					+ "; choose a lower-level fish or train Fishing first.";
			}
			if (!Rs2Inventory.hasItem(fish.getRequiredTool(), true))
			{
				return "Bring a " + fish.getRequiredTool() + " to fish for " + fish + ".";
			}
			if (fish.getRequiredSupply() != null
				&& !Rs2Inventory.hasItem(fish.getRequiredSupply(), true))
			{
				return "Bring " + fish.getRequiredSupply() + " to fish for " + fish + ".";
			}
			if (!supportsArea(area, fish))
			{
				return "Choose an area with a " + fish.getSpotType() + " fishing spot.";
			}
		}
		return "Bring an F2P fishing tool and any required bait, feathers, or lobster pot.";
	}

	private String formatActions(String[] actions)
	{
		if (actions == null)
		{
			return "unavailable";
		}
		StringBuilder formatted = new StringBuilder();
		for (String action : actions)
		{
			if (action != null)
			{
				if (formatted.length() > 0)
				{
					formatted.append(", ");
				}
				formatted.append(action);
			}
		}
		return formatted.length() == 0 ? "none" : formatted.toString();
	}

	static String findAvailableAction(String expectedAction, String[] availableActions)
	{
		if (expectedAction == null || availableActions == null)
		{
			return null;
		}
		for (String availableAction : availableActions)
		{
			if (availableAction != null && expectedAction.equalsIgnoreCase(availableAction))
			{
				return availableAction;
			}
		}
		return null;
	}

	private void deferFishingAttempt()
	{
		nextFishingAttemptNanos = System.nanoTime() + FISHING_RETRY_DELAY_NANOS;
	}

	private FishingPlan.TargetFish resolveFish(
		FishingPlan.TargetFish requestedFish,
		FishingPlan.Area requestedArea,
		int fishingLevel
	)
	{
		if (requestedFish != FishingPlan.TargetFish.AUTOMATIC
			&& fishingLevel >= requestedFish.getRequiredLevel()
			&& hasFishingTool(requestedFish)
			&& supportsArea(requestedArea, requestedFish))
		{
			return requestedFish;
		}

		return Arrays.stream(FishingPlan.TargetFish.values())
			.filter(fish -> fish != FishingPlan.TargetFish.AUTOMATIC)
			.filter(fish -> fishingLevel >= fish.getRequiredLevel())
			.filter(this::hasFishingTool)
			.filter(fish -> supportsArea(requestedArea, fish))
			.max(Comparator.comparingInt(FishingPlan.TargetFish::getRequiredLevel))
			.orElse(null);
	}

	private boolean supportsArea(FishingPlan.Area area, FishingPlan.TargetFish fish)
	{
		return area == FishingPlan.Area.NEAREST || area.supports(fish.getSpotType());
	}

	private boolean hasFishingTool(FishingPlan.TargetFish fish)
	{
		return fish.getRequiredTool() != null
			&& Rs2Inventory.hasItem(fish.getRequiredTool(), true)
			&& (fish.getRequiredSupply() == null || Rs2Inventory.hasItem(fish.getRequiredSupply(), true));
	}

	private void pray()
	{
		SkillPlan.Method method = currentGoal.getTrainingMethod();
		String prayerResource = method == SkillPlan.Method.AUTOMATIC ? "Bones" : method.toString();
		String action = method == SkillPlan.Method.VILE_ASHES ? "Scatter" : "Bury";
		if (Rs2Inventory.interact(item -> item.getName().equalsIgnoreCase(prayerResource), action))
		{
			return;
		}
		WorldPoint destination = currentGoal.getTrainingArea().getDestination();
		if (!walkToArea(destination, currentGoal.getTrainingArea().toString()))
		{
			return;
		}
		if (Rs2Inventory.isFull())
		{
			handleFullInventory(currentGoal);
			return;
		}
		boolean pickedUp = destination == null
			? Microbot.getRs2TileItemCache().query().withName(prayerResource).interact("Take")
			: Microbot.getRs2TileItemCache().query().withName(prayerResource)
				.within(destination, 15).interact("Take");
		if (!pickedUp)
		{
			if (method == SkillPlan.Method.AUTOMATIC || method == SkillPlan.Method.BONES)
			{
				attackNpcAtArea(destination, currentGoal.getTrainingArea().toString(),
					"Find a free-to-play chicken, cow, or goblin to get bones for Prayer.");
			}
			else
			{
				publishStatus("Bring " + prayerResource + " or find it on the ground near "
					+ currentGoal.getTrainingArea() + ".");
			}
		}
	}

	private void lightLogs()
	{
		if (!Rs2Inventory.hasItem("Tinderbox"))
		{
			publishStatus("Bring a tinderbox and free-to-play logs.");
			return;
		}
		int firemakingLevel = getLevel(Skill.FIREMAKING);
		String preferredLog = SkillPlan.firemakingLogName(
			currentGoal.getTrainingMethod(), firemakingLevel);
		Rs2ItemModel log = Rs2Inventory.get(item -> isF2PLog(item.getName())
			&& item.getName().equalsIgnoreCase(preferredLog));
		if (log == null)
		{
			if (Rs2Inventory.isFull())
			{
				handleFullInventory(currentGoal);
				return;
			}
			publishStatus("No logs in inventory. Bring logs from your bank.");
			return;
		}
		if (!walkToArea(currentGoal.getTrainingArea().getDestination(),
			currentGoal.getTrainingArea().toString()))
		{
			return;
		}
		combineItems("Tinderbox", log.getName(), "Could not light the logs. Make sure the area has room for a fire.");
	}

	private void cook()
	{
		int cookingLevel = getLevel(Skill.COOKING);
		String selectedRawFood = SkillPlan.rawFishName(
			currentGoal.getTrainingMethod(), cookingLevel);
		Rs2ItemModel rawFood = selectedRawFood == null
			? Rs2Inventory.get(item -> isF2PRawFish(item.getName())
				&& F2PTrainingPlan.isCookableFishAtLevel(item.getName(), cookingLevel))
			: Rs2Inventory.get(item -> item.getName().equalsIgnoreCase(selectedRawFood));
		if (rawFood == null)
		{
			if (Rs2Inventory.isFull())
			{
				handleFullInventory(currentGoal);
				return;
			}
			publishStatus("No raw food in inventory. Fish or withdraw F2P food from your bank.");
			return;
		}
		String cookedFoodName = rawFood.getName().replaceFirst("(?i)^raw\\s+", "");
		if (handleProductionInterface("cooking " + cookedFoodName, cookedFoodName, rawFood.getName()))
		{
			return;
		}
		WorldPoint destination = currentGoal.getTrainingArea().getDestination();
		if (!walkToArea(destination, currentGoal.getTrainingArea().toString()))
		{
			return;
		}
		Rs2TileObjectModel range = (destination == null
			? Microbot.getRs2TileObjectCache().query().withNameContains("range")
			: Microbot.getRs2TileObjectCache().query().withNameContains("range").within(destination, 18))
			.nearestOnClientThread();
		if (range == null)
		{
			publishStatus("Find a nearby range to cook your food.");
			return;
		}
		useItemOnObject(rawFood.getName(), range, "Could not use the raw food on the nearby range.");
	}

	private void smelt()
	{
		SkillPlan.Method selectedMethod = currentGoal.getTrainingMethod();
		if (SkillPlan.isPlatebodyMethod(selectedMethod))
		{
			if (getLevel(Skill.SMITHING) >= selectedMethod.getRequiredLevel())
			{
				forgePlatebody(selectedMethod);
				return;
			}
			publishStatus("Training with available bars until " + selectedMethod + " unlocks.");
			selectedMethod = SkillPlan.Method.AUTOMATIC;
		}
		List<SmithingPlan.Bar> availableBars = getAvailableSmithingBars();
		if (selectedMethod != SkillPlan.Method.AUTOMATIC
			&& getLevel(Skill.SMITHING) < selectedMethod.getRequiredLevel())
		{
			publishStatus("Training with available bars until " + selectedMethod + " unlocks.");
			selectedMethod = SkillPlan.Method.AUTOMATIC;
		}
		if (selectedMethod != SkillPlan.Method.AUTOMATIC)
		{
			String requiredBar = SkillPlan.smithingBarName(selectedMethod);
			SmithingPlan.Bar selectedBar = availableBars.stream()
				.filter(bar -> bar.getName().equalsIgnoreCase(requiredBar))
				.findFirst()
				.orElse(null);
			if (selectedBar == null)
			{
				publishStatus("Bring the ores and coal required to smelt " + requiredBar + ".");
				return;
			}
			availableBars = Collections.singletonList(selectedBar);
		}
		if (availableBars.isEmpty())
		{
			if (Rs2Inventory.isFull())
			{
				handleFullInventory(currentGoal);
				return;
			}
			publishStatus("Bring the required F2P ores and coal for a bar you can smelt.");
			return;
		}
		String[] barOptions = availableBars.stream()
			.map(SmithingPlan.Bar::getName)
			.toArray(String[]::new);
		if (handleProductionInterface("Smithing", barOptions))
		{
			return;
		}
		SmithingPlan.Bar bar = availableBars.get(0);
		if (!walkToArea(currentGoal.getTrainingArea().getDestination(),
			currentGoal.getTrainingArea().toString()))
		{
			return;
		}
		Rs2ItemModel ore = Rs2Inventory.get(item -> item.getName().equalsIgnoreCase(bar.getOreName()));
		if (ore == null)
		{
			publishStatus("Required ore for " + bar.getName() + " is no longer in inventory.");
			return;
		}
		WorldPoint destination = currentGoal.getTrainingArea().getDestination();
		Rs2TileObjectModel furnace = (destination == null
			? Microbot.getRs2TileObjectCache().query().withName("Furnace")
			: Microbot.getRs2TileObjectCache().query().withName("Furnace").within(destination, 18))
			.nearestOnClientThread();
		if (furnace == null)
		{
			publishStatus("Find a nearby furnace to smelt your ores.");
			return;
		}
		useItemOnObject(ore.getName(), furnace, "Could not use the ore on the nearby furnace.");
	}

	private void forgePlatebody(SkillPlan.Method method)
	{
		String barName = SkillPlan.smithingBarName(method);
		String platebody = method.toString().replace("Forge ", "");
		if (Rs2Player.getRealSkillLevel(Skill.SMITHING) < method.getRequiredLevel())
		{
			publishStatus(platebody + " requires Smithing level " + method.getRequiredLevel() + ".");
			return;
		}
		if (Rs2Inventory.count(barName, true) < 5)
		{
			publishStatus("Bring five " + barName + " and a hammer to forge a " + platebody + ".");
			return;
		}
		if (!Rs2Inventory.hasItem("Hammer"))
		{
			publishStatus("Bring a hammer to forge " + platebody + ".");
			return;
		}
		if (handleProductionInterface("Smithing", platebody))
		{
			return;
		}
		WorldPoint destination = currentGoal.getTrainingArea().getDestination();
		if (!walkToArea(destination, currentGoal.getTrainingArea().toString()))
		{
			return;
		}
		Rs2TileObjectModel anvil = (destination == null
			? Microbot.getRs2TileObjectCache().query().withName("Anvil")
			: Microbot.getRs2TileObjectCache().query().withName("Anvil").within(destination, 18))
			.nearestOnClientThread();
		if (anvil == null)
		{
			publishStatus("Find an anvil near " + currentGoal.getTrainingArea() + ".");
			return;
		}
		useItemOnObject(barName, anvil,
			"Could not use " + barName + " on the anvil to forge " + platebody + ".");
	}

	private void craft()
	{
		SkillPlan.Method selectedMethod = currentGoal.getTrainingMethod();
		String selectedProduct = SkillPlan.leatherProductName(selectedMethod);
		if (selectedMethod == SkillPlan.Method.AUTOMATIC)
		{
			selectedProduct = null;
		}
		if (selectedProduct != null && getLevel(Skill.CRAFTING) < selectedMethod.getRequiredLevel())
		{
			publishStatus("Using available leather items until " + selectedProduct + " unlocks.");
			selectedProduct = null;
		}
		if ((selectedProduct == null || selectedMethod != SkillPlan.Method.HARD_LEATHER_BODY)
			&& Rs2Inventory.hasItem("Leather") && Rs2Inventory.hasItem("Needle") && Rs2Inventory.hasItem("Thread"))
		{
			List<String> availableProducts = selectedProduct == null
				? getAvailableLeatherProducts(getLevel(Skill.CRAFTING))
				: Collections.singletonList(selectedProduct);
			if (handleProductionInterface("leather crafting",
				availableProducts.toArray(new String[0])))
			{
				return;
			}
			combineItems("Needle", "Leather", "Could not start leather crafting. Check the materials in your inventory.");
			return;
		}
		if ((selectedProduct == null || selectedMethod == SkillPlan.Method.HARD_LEATHER_BODY)
			&& Rs2Inventory.hasItem("Hard leather") && Rs2Inventory.hasItem("Needle")
			&& Rs2Inventory.hasItem("Thread") && getLevel(Skill.CRAFTING) >= 28)
		{
			if (handleProductionInterface("hard leather crafting",
				selectedProduct == null ? "Hard leather body" : selectedProduct))
			{
				return;
			}
			combineItems("Needle", "Hard leather",
				"Could not start hard leather crafting. Check the materials in your inventory.");
			return;
		}
		if (Rs2Inventory.isFull())
		{
			handleFullInventory(currentGoal);
			return;
		}
		publishStatus("Bring leather, a needle, and thread to train F2P Crafting.");
	}

	static List<String> getAvailableLeatherProducts(int craftingLevel)
	{
		List<String> products = new ArrayList<>();
		if (craftingLevel >= 1)
		{
			products.add("Leather gloves");
		}
		if (craftingLevel >= 7)
		{
			products.add("Leather boots");
		}
		if (craftingLevel >= 9)
		{
			products.add("Leather cowl");
		}
		if (craftingLevel >= 11)
		{
			products.add("Leather vambraces");
		}
		if (craftingLevel >= 14)
		{
			products.add("Leather body");
		}
		if (craftingLevel >= 18)
		{
			products.add("Leather chaps");
		}
		return products;
	}

	private List<SmithingPlan.Bar> getAvailableSmithingBars()
	{
		Set<String> inventoryItemNames = new HashSet<>();
		int coalQuantity = 0;
		for (Rs2ItemModel item : Rs2Inventory.all())
		{
			inventoryItemNames.add(item.getName());
			if (item.getName().equalsIgnoreCase("Coal"))
			{
				coalQuantity += item.getQuantity();
			}
		}
		return SmithingPlan.availableBars(
			Rs2Player.getRealSkillLevel(Skill.SMITHING),
			inventoryItemNames,
			coalQuantity
		);
	}

	private boolean handleProductionInterface(String activity, String... optionNames)
	{
		if (!Rs2Widget.isProductionWidgetOpen())
		{
			return false;
		}
		long now = System.nanoTime();
		if (now < nextObjectAttemptNanos)
		{
			return true;
		}

		Rs2Widget.enableQuantityOption("All");
		String selectedOption = null;
		for (String optionName : optionNames)
		{
			if (Rs2Widget.handleProcessingInterface(optionName))
			{
				selectedOption = optionName;
				break;
			}
		}
		nextObjectAttemptNanos = now + FISHING_RETRY_DELAY_NANOS;
		publishStatus(selectedOption == null
			? "Could not select a valid option in the " + activity + " interface."
			: "Starting " + activity + " with " + selectedOption + ".");
		return true;
	}

	private void craftRunes()
	{
		SkillPlan.Method requestedRuneMethod = currentGoal.getTrainingMethod() == SkillPlan.Method.AUTOMATIC
			? runecraftingMethodForArea(currentGoal.getTrainingArea())
			: currentGoal.getTrainingMethod();
		int runecraftingLevel = getLevel(Skill.RUNECRAFT);
		SkillPlan.Method runeMethod = requestedRuneMethod.getRequiredLevel() > runecraftingLevel
			? SkillPlan.highestRuneForLevel(runecraftingLevel) : requestedRuneMethod;
		SkillPlan.Area runeArea = requestedRuneMethod == runeMethod
			? currentGoal.getTrainingArea() : SkillPlan.runeAreaForMethod(runeMethod);
		if (runeMethod != requestedRuneMethod)
		{
			publishStatus("Using " + runeMethod + " until " + requestedRuneMethod + " unlocks.");
		}
		String runeName = runeMethod.toString().replace(" runes", "");
		String talismanName = runeName + " talisman";
		String tiaraName = runeName + " tiara";
		Rs2ItemModel essence = Rs2Inventory.get(item ->
			item.getName().equalsIgnoreCase("Rune essence"));
		if (essence == null)
		{
			if (Rs2Inventory.isFull())
			{
				handleFullInventory(currentGoal);
				return;
			}
			publishStatus("Bring rune essence from your bank to train Runecrafting.");
			return;
		}
		if (!hasAltarAccess(talismanName, tiaraName))
		{
			publishStatus("Bring a " + talismanName + " or " + tiaraName + " to access the F2P altar.");
			return;
		}
		Rs2TileObjectModel altar = Microbot.getRs2TileObjectCache().query()
			.withId(altarObjectId(runeMethod))
			.nearestOnClientThread();
		if (altar != null)
		{
			useItemOnObject(essence.getName(), altar, "Could not use essence on the Air Altar.");
			return;
		}

		WorldPoint altarEntrance = runeArea.getDestination();
		if (altarEntrance == null)
		{
			publishStatus("Choose a supported F2P Runecrafting altar.");
			return;
		}
		WorldPoint playerLocation = Rs2Player.getWorldLocation();
		if (playerLocation == null || playerLocation.getPlane() != altarEntrance.getPlane()
			|| playerLocation.distanceTo(altarEntrance) > 8)
		{
			long now = System.nanoTime();
			if (now < nextObjectAttemptNanos)
			{
				return;
			}
			nextObjectAttemptNanos = now + FISHING_RETRY_DELAY_NANOS;
			publishStatus("Walking to the " + runeName + " Altar at " + runeArea + ".");
			if (!Rs2Walker.walkTo(altarEntrance, 6))
			{
				publishStatus("Could not find a route to " + runeArea + ".");
			}
			return;
		}

		Rs2TileObjectModel ruins = Microbot.getRs2TileObjectCache().query()
			.withId(altarEntranceObjectId(runeMethod))
			.within(altarEntrance, 8)
			.nearestOnClientThread();
		if (ruins == null)
		{
			publishStatus("Could not find the " + runeName + " Altar entrance.");
			return;
		}

		if (Rs2Inventory.hasItem(talismanName))
		{
			useItemOnObject(talismanName, ruins, "Could not use the talisman on the altar entrance.");
			return;
		}

		Rs2ItemModel head = Rs2Equipment.get(EquipmentInventorySlot.HEAD);
		if (head == null || !head.getName().equalsIgnoreCase(tiaraName))
		{
			if (Rs2Inventory.hasItem(tiaraName))
			{
				if (Rs2Inventory.wear(tiaraName))
				{
					nextObjectAttemptNanos = System.nanoTime() + OBJECT_RETRY_DELAY_NANOS;
					publishStatus("Equipping the " + tiaraName + " to enter the altar.");
				}
				else
				{
					publishStatus("Could not equip the " + tiaraName + "; equip it to continue.");
				}
				return;
			}
			publishStatus("Equip a " + tiaraName + " or bring a " + talismanName + " to enter the altar.");
			return;
		}

		long now = System.nanoTime();
		if (now < nextObjectAttemptNanos)
		{
			return;
		}
		boolean entered = ruins.click();
		nextObjectAttemptNanos = now + FISHING_RETRY_DELAY_NANOS;
		publishStatus(entered
			? "Entering the " + runeName + " Altar."
			: "Could not enter the altar; retrying shortly.");
	}

	private void useItemOnObject(String itemName, Rs2TileObjectModel object, String failureMessage)
	{
		long now = System.nanoTime();
		if (now < nextObjectAttemptNanos)
		{
			return;
		}
		boolean used = Rs2Inventory.useUnNotedItemOnObject(itemName, object.getTileObject());
		nextObjectAttemptNanos = now + (used ? OBJECT_RETRY_DELAY_NANOS : FISHING_RETRY_DELAY_NANOS);
		if (!used)
		{
			publishStatus(failureMessage);
		}
	}

	private void combineItems(String firstItem, String secondItem, String failureMessage)
	{
		long now = System.nanoTime();
		if (now < nextObjectAttemptNanos)
		{
			return;
		}
		boolean combined = Rs2Inventory.combine(firstItem, secondItem);
		nextObjectAttemptNanos = now + (combined ? OBJECT_RETRY_DELAY_NANOS : FISHING_RETRY_DELAY_NANOS);
		if (!combined)
		{
			publishStatus(failureMessage);
		}
	}

	private boolean hasAltarAccess(String talisman, String tiara)
	{
		if (Rs2Inventory.hasItem(talisman) || Rs2Inventory.hasItem(tiara))
		{
			return true;
		}
		Rs2ItemModel head = Rs2Equipment.get(EquipmentInventorySlot.HEAD);
		return head != null && head.getName().equalsIgnoreCase(tiara);
	}

	private SkillPlan.Method runecraftingMethodForArea(SkillPlan.Area area)
	{
		return SkillPlan.runeMethodForArea(area);
	}

	private int altarObjectId(SkillPlan.Method method)
	{
		switch (method)
		{
			case MIND_RUNE:
				return ObjectID1.MIND_ALTAR;
			case WATER_RUNE:
				return ObjectID1.WATER_ALTAR;
			case EARTH_RUNE:
				return ObjectID1.EARTH_ALTAR;
			case FIRE_RUNE:
				return ObjectID1.FIRE_ALTAR;
			case BODY_RUNE:
				return ObjectID1.BODY_ALTAR;
			default:
				return ObjectID1.AIR_ALTAR;
		}
	}

	private int altarEntranceObjectId(SkillPlan.Method method)
	{
		switch (method)
		{
			case MIND_RUNE:
				return ObjectID.MINDTEMPLE_RUINED_NEW;
			case WATER_RUNE:
				return ObjectID.WATERTEMPLE_RUINED_NEW;
			case EARTH_RUNE:
				return ObjectID.EARTHTEMPLE_RUINED_NEW;
			case FIRE_RUNE:
				return ObjectID.FIRETEMPLE_RUINED_NEW;
			case BODY_RUNE:
				return ObjectID.BODYTEMPLE_RUINED_NEW;
			default:
				return ObjectID.AIRTEMPLE_RUINED_NEW;
		}
	}

	private void trainCombat(Skill skill)
	{
		if (skill == Skill.RANGED && !hasRangedEquipment())
		{
			if (equipRangedItem())
			{
				return;
			}
			publishStatus("Equip a free-to-play bow and arrows before training Ranged.");
			return;
		}
		if (skill == Skill.MAGIC)
		{
			if (!autoCastConfigured)
			{
				if (!Rs2Combat.setAutoCastSpell(Rs2CombatSpells.WIND_STRIKE, false))
				{
					publishStatus("Equip an air staff or bring the runes required for Wind Strike.");
					return;
				}
				autoCastConfigured = true;
			}
		}
		else if (!combatStyleConfigured)
		{
			WidgetInfo style = skill == Skill.STRENGTH ? WidgetInfo.COMBAT_STYLE_TWO
				: skill == Skill.DEFENCE ? WidgetInfo.COMBAT_STYLE_THREE : WidgetInfo.COMBAT_STYLE_ONE;
			combatStyleConfigured = Rs2Combat.setAttackStyle(style);
		}
		attackNpc("No free-to-play training target nearby. Find a low-level chicken, cow, or goblin.");
	}

	private boolean hasRangedEquipment()
	{
		Rs2ItemModel weapon = Rs2Equipment.get(EquipmentInventorySlot.WEAPON);
		Rs2ItemModel ammunition = Rs2Equipment.get(EquipmentInventorySlot.AMMO);
		return weapon != null && isF2PBow(weapon.getName())
			&& ammunition != null && isF2PArrow(ammunition.getName());
	}

	private boolean equipRangedItem()
	{
		Rs2ItemModel bow = Rs2Inventory.get(item ->
			isF2PBow(item.getName()) && hasInventoryAction(item, "Wield"));
		if (bow != null)
		{
			return Rs2Inventory.interact(bow, "Wield");
		}
		Rs2ItemModel arrows = Rs2Inventory.get(item ->
			isF2PArrow(item.getName()) && hasInventoryAction(item, "Wield"));
		return arrows != null && Rs2Inventory.interact(arrows, "Wield");
	}

	static boolean isF2PBow(String itemName)
	{
		if (itemName == null)
		{
			return false;
		}
		String name = itemName.toLowerCase(Locale.ROOT);
		return name.equals("shortbow") || name.equals("longbow")
			|| name.equals("oak shortbow") || name.equals("oak longbow")
			|| name.equals("willow shortbow") || name.equals("willow longbow")
			|| name.equals("iron shortbow") || name.equals("iron longbow")
			|| name.equals("steel shortbow") || name.equals("steel longbow")
			|| name.equals("mithril shortbow") || name.equals("mithril longbow")
			|| name.equals("adamant shortbow") || name.equals("adamant longbow")
			|| name.equals("maple shortbow") || name.equals("maple longbow")
			|| name.equals("yew shortbow") || name.equals("yew longbow");
	}

	static boolean isF2PArrow(String itemName)
	{
		if (itemName == null)
		{
			return false;
		}
		String name = itemName.toLowerCase(Locale.ROOT);
		return name.equals("bronze arrows") || name.equals("iron arrows")
			|| name.equals("steel arrows") || name.equals("mithril arrows")
			|| name.equals("adamant arrows") || name.equals("rune arrows");
	}

	private boolean hasInventoryAction(Rs2ItemModel item, String action)
	{
		String[] actions = item.getInventoryActions();
		return actions != null && Arrays.stream(actions).anyMatch(value -> action.equalsIgnoreCase(value));
	}

	static boolean isF2PToolForLevel(String itemName, int skillLevel)
	{
		if (itemName == null)
		{
			return false;
		}
		String name = itemName.toLowerCase(Locale.ROOT);
		if (name.contains("bronze") || name.contains("iron"))
		{
			return skillLevel >= 1;
		}
		if (name.contains("steel"))
		{
			return skillLevel >= 6;
		}
		if (name.contains("black"))
		{
			return skillLevel >= 11;
		}
		if (name.contains("mithril"))
		{
			return skillLevel >= 21;
		}
		if (name.contains("adamant"))
		{
			return skillLevel >= 31;
		}
		if (name.contains("rune"))
		{
			return skillLevel >= 41;
		}
		return false;
	}

	private boolean hasF2PToolAtLevel(
		String[] toolNames,
		EquipmentInventorySlot slot,
		int skillLevel
	)
	{
		for (String toolName : toolNames)
		{
			if (Rs2Inventory.hasItem(toolName)
				&& isF2PToolForLevel(toolName, skillLevel))
			{
				return true;
			}
		}
		Rs2ItemModel equipped = Rs2Equipment.get(slot);
		return equipped != null
			&& isF2PToolForLevel(equipped.getName(), skillLevel)
			&& Arrays.stream(toolNames).anyMatch(toolName ->
				toolName.equalsIgnoreCase(equipped.getName()));
	}

	static boolean isF2PLog(String itemName)
	{
		if (itemName == null)
		{
			return false;
		}
		return itemName.equalsIgnoreCase("Logs")
			|| itemName.equalsIgnoreCase("Oak logs")
			|| itemName.equalsIgnoreCase("Willow logs")
			|| itemName.equalsIgnoreCase("Maple logs")
			|| itemName.equalsIgnoreCase("Yew logs");
	}

	private boolean isF2PRawFish(String itemName)
	{
		for (String rawFish : resourcesFor(Skill.FISHING))
		{
			if (rawFish.equalsIgnoreCase(itemName))
			{
				return true;
			}
		}
		return false;
	}

	private void attackNpc(String unavailableMessage)
	{
		long now = System.nanoTime();
		if (Rs2Combat.inCombat() || now < nextNpcActionAttemptNanos)
		{
			return;
		}
		Rs2NpcModel target = Microbot.getRs2NpcCache().query()
			.withNames("Chicken", "Cow", "Goblin", "Giant rat")
			.nearestOnClientThread();
		if (target == null)
		{
			nextNpcActionAttemptNanos = now + FISHING_RETRY_DELAY_NANOS;
			publishStatus(unavailableMessage);
			return;
		}

		String action = findAvailableAction("Attack", getNpcActions(target));
		if (action == null)
		{
			nextNpcActionAttemptNanos = now + FISHING_RETRY_DELAY_NANOS;
			publishStatus("No Attack option on the nearby training target; checking again shortly.");
			return;
		}

		boolean attacked = target.click(action);
		nextNpcActionAttemptNanos = now + FISHING_RETRY_DELAY_NANOS;
		if (!attacked)
		{
			publishStatus("Could not start attacking the nearby target; retrying shortly.");
		}
		else
		{
			publishStatus("Attacking a nearby free-to-play target.");
		}
	}

	private void attackNpcAtArea(WorldPoint destination, String areaName, String unavailableMessage)
	{
		if (destination == null)
		{
			attackNpc(unavailableMessage);
			return;
		}
		long now = System.nanoTime();
		if (Rs2Combat.inCombat() || now < nextNpcActionAttemptNanos)
		{
			return;
		}
		Rs2NpcModel target = Microbot.getRs2NpcCache().query()
			.withNames("Chicken", "Cow", "Goblin", "Giant rat")
			.within(destination, 15)
			.nearestOnClientThread();
		if (target == null)
		{
			nextNpcActionAttemptNanos = now + FISHING_RETRY_DELAY_NANOS;
			publishStatus(unavailableMessage + " No training target was found near " + areaName + ".");
			return;
		}
		String action = findAvailableAction("Attack", getNpcActions(target));
		if (action == null)
		{
			nextNpcActionAttemptNanos = now + FISHING_RETRY_DELAY_NANOS;
			publishStatus("No Attack option on the nearby training target; checking again shortly.");
			return;
		}
		boolean attacked = target.click(action);
		nextNpcActionAttemptNanos = now + FISHING_RETRY_DELAY_NANOS;
		publishStatus(attacked ? "Attacking a nearby free-to-play target."
			: "Could not start attacking the nearby target; retrying shortly.");
	}

	private void completeGoals()
	{
		if (completionStarted)
		{
			return;
		}
		completionStarted = true;
		publishStatus("All selected goals reached. Logging out.");
		Rs2Player.logoutWithoutAutoLogin();
		shutdown();
	}

	private void publishStatus(String status)
	{
		if (status.equals(currentStatus))
		{
			return;
		}
		currentStatus = status;
		statusListener.accept(status);
	}

	private boolean isPlayerAnimating()
	{
		return clientThread.runOnClientThreadOptional(() ->
		{
			Player player = client.getLocalPlayer();
			return player != null && player.getAnimation() != -1;
		}).orElse(false);
	}

	private static final class PendingDeposit
	{
		private final String[] resources;
		private final Map<Integer, PendingDepositItem> items;
		private final Set<Integer> itemIds;
		private final long startedAtNanos;

		private PendingDeposit(String[] resources, Map<Integer, PendingDepositItem> items, long startedAtNanos)
		{
			this.resources = resources;
			this.items = items;
			this.itemIds = new HashSet<>(items.keySet());
			this.startedAtNanos = startedAtNanos;
		}
	}

	private static final class PendingDepositItem
	{
		private int lastObservedQuantity;
		private long newlyGatheredQuantity;

		private PendingDepositItem(int lastObservedQuantity, long newlyGatheredQuantity)
		{
			this.lastObservedQuantity = lastObservedQuantity;
			this.newlyGatheredQuantity = newlyGatheredQuantity;
		}
	}
}
