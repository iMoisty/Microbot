package net.runelite.client.plugins.microbot.accountbuilder;

import org.junit.Test;

import java.util.Map;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

public class AccountBuilderMetricsTest
{
	@Test
	public void countsOnlyItemsGatheredDuringTheSession()
	{
		assertEquals(4, AccountBuilderTask.newlyGatheredQuantity(9, 5));
		assertEquals(0, AccountBuilderTask.newlyGatheredQuantity(3, 5));
	}

	@Test
	public void confirmsOnlyNewItemsThatWereRemoved()
	{
		assertEquals(3, AccountBuilderTask.confirmedBankedQuantity(3, 5));
		assertEquals(5, AccountBuilderTask.confirmedBankedQuantity(8, 5));
		assertEquals(0, AccountBuilderTask.confirmedBankedQuantity(0, 5));
	}

	@Test
	public void countsInventoryIncreasesAsFishingCatches()
	{
		assertEquals(4, AccountBuilderTask.newlyCaughtFishCount(
			Map.of(1, 2, 2, 4),
			Map.of(1, 5, 2, 3, 3, 1)
		));
	}

	@Test
	public void resolvesNpcActionWithoutCaseSensitivity()
	{
		assertEquals("attack", AccountBuilderTask.findAvailableAction(
			"Attack",
			new String[]{"Talk-to", "attack"}
		));
		assertNull(AccountBuilderTask.findAvailableAction("Attack", new String[]{"Talk-to", "Trade"}));
	}

	@Test
	public void computesHourlyRatesAndHandlesNoElapsedTime()
	{
		assertEquals(5000, AccountBuilderOverlay.perHour(2500, 30 * 60 * 1000L));
		assertEquals(2500, AccountBuilderOverlay.perHour(2500, 60 * 60 * 1000L));
		assertEquals(0, AccountBuilderOverlay.perHour(2500, 0));
	}

	@Test
	public void formatsRunTimerAsHoursMinutesAndSeconds()
	{
		assertEquals("00:00:00", AccountBuilderOverlay.formatRunTime(0));
		assertEquals("01:01:01", AccountBuilderOverlay.formatRunTime(3_661_000));
		assertEquals("100:00:00", AccountBuilderOverlay.formatRunTime(360_000_000));
		assertEquals("00:00:00", AccountBuilderOverlay.formatRunTime(-1));
	}

	@Test
	public void recognizesFreeToPlayBowArrowAndLogNames()
	{
		assertTrue(AccountBuilderTask.isF2PBow("Maple shortbow"));
		assertTrue(AccountBuilderTask.isF2PBow("Yew longbow"));
		assertTrue(AccountBuilderTask.isF2PArrow("Rune arrows"));
		assertTrue(AccountBuilderTask.isF2PLog("Maple logs"));
		assertFalse(AccountBuilderTask.isF2PLog("Magic logs"));
	}

	@Test
	public void leatherProductsRespectCraftingLevels()
	{
		assertEquals(
			java.util.Collections.singletonList("Leather gloves"),
			AccountBuilderTask.getAvailableLeatherProducts(1)
		);
		assertEquals(
			java.util.Arrays.asList("Leather gloves", "Leather boots", "Leather cowl",
				"Leather vambraces", "Leather body", "Leather chaps"),
			AccountBuilderTask.getAvailableLeatherProducts(18)
		);
		assertTrue(AccountBuilderTask.getAvailableLeatherProducts(0).isEmpty());
	}
}
