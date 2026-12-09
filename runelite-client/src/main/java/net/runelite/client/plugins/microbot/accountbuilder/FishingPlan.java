package net.runelite.client.plugins.microbot.accountbuilder;

import net.runelite.api.coords.WorldPoint;
import net.runelite.client.game.FishingSpot;
import net.runelite.client.plugins.worldmap.FishingSpotLocation;

import java.util.Arrays;
import java.util.Collections;
import java.util.Comparator;
import java.util.EnumSet;
import java.util.Set;

public final class FishingPlan
{
	public enum TargetFish
	{
		AUTOMATIC("Automatic (tool and level based)", null, null, null, 1),
		SHRIMPS("Shrimps (level 1, small net)", "Small Net", "Small fishing net", null, FishingSpot.SHRIMP, 1),
		ANCHOVIES("Anchovies (level 15, small net)", "Small Net", "Small fishing net", null, FishingSpot.SHRIMP, 15),
		SARDINE("Sardine (level 5, bait)", "Bait", "Fishing rod", "Fishing bait", FishingSpot.SHRIMP, 5),
		HERRING("Herring (level 10, bait)", "Bait", "Fishing rod", "Fishing bait", FishingSpot.SHRIMP, 10),
		TROUT("Trout (level 20, lure)", "Lure", "Fly fishing rod", "Feather", FishingSpot.SALMON, 20),
		SALMON("Salmon (level 30, lure)", "Lure", "Fly fishing rod", "Feather", FishingSpot.SALMON, 30),
		PIKE("Pike (level 25, bait)", "Bait", "Fishing rod", "Fishing bait", FishingSpot.SALMON, 25),
		TUNA("Tuna (level 35, harpoon)", "Harpoon", "Harpoon", null, FishingSpot.LOBSTER, 35),
		LOBSTER("Lobster (level 40, cage)", "Cage", "Lobster pot", null, FishingSpot.LOBSTER, 40),
		SWORDFISH("Swordfish (level 50, harpoon)", "Harpoon", "Harpoon", null, FishingSpot.LOBSTER, 50);

		private final String label;
		private final String action;
		private final String requiredTool;
		private final String requiredSupply;
		private final FishingSpot spotType;
		private final int requiredLevel;

		TargetFish(String label, String action, String requiredTool, String requiredSupply, int requiredLevel)
		{
			this(label, action, requiredTool, requiredSupply, null, requiredLevel);
		}

		TargetFish(
			String label,
			String action,
			String requiredTool,
			String requiredSupply,
			FishingSpot spotType,
			int requiredLevel
		)
		{
			this.label = label;
			this.action = action;
			this.requiredTool = requiredTool;
			this.requiredSupply = requiredSupply;
			this.spotType = spotType;
			this.requiredLevel = requiredLevel;
		}

		public String getAction()
		{
			return action;
		}

		public String getAvailableAction(String[] availableActions)
		{
			if (action == null || availableActions == null)
			{
				return null;
			}
			for (String availableAction : availableActions)
			{
				if (availableAction != null && action.equalsIgnoreCase(availableAction))
				{
					return availableAction;
				}
				if ("Small Net".equalsIgnoreCase(action)
					&& "Net".equalsIgnoreCase(availableAction))
				{
					return availableAction;
				}
			}
			return null;
		}

		public String getRequiredTool()
		{
			return requiredTool;
		}

		public String getRequiredSupply()
		{
			return requiredSupply;
		}

		public FishingSpot getSpotType()
		{
			return spotType;
		}

		public int getRequiredLevel()
		{
			return requiredLevel;
		}

		@Override
		public String toString()
		{
			return label;
		}
	}

	public enum Area
	{
		NEAREST("Nearest suitable F2P spot", null),
		DRAYNOR_VILLAGE("Draynor Village", FishingSpotLocation.DRAYNOR_VILLAGE, FishingSpot.SHRIMP),
		AL_KHARID("Al Kharid", FishingSpotLocation.AL_KHARID, FishingSpot.SHRIMP),
		LUMBRIDGE_SWAMP("Lumbridge Swamp", FishingSpotLocation.LUMBRIDGE_SWAMP_SOUTH_EAST, FishingSpot.SHRIMP),
		BAY_OF_SARIM("Bay of Sarim", FishingSpotLocation.BAY_OF_SARIM, FishingSpot.SHRIMP),
		BARBARIAN_VILLAGE("Barbarian Village", FishingSpotLocation.BARBARIAN_VILLAGE, FishingSpot.SALMON),
		LUMBRIDGE_RIVER("Lumbridge River", FishingSpotLocation.LUMBRIDGE_RIVER, FishingSpot.SALMON),
		MUSA_POINT("Musa Point (Karamja)", FishingSpotLocation.MUSA_POINT, FishingSpot.SHRIMP, FishingSpot.LOBSTER);

		private final String label;
		private final FishingSpotLocation location;
		private final Set<FishingSpot> supportedSpotTypes;

		Area(String label, FishingSpotLocation location, FishingSpot... supportedSpotTypes)
		{
			this.label = label;
			this.location = location;
			this.supportedSpotTypes = supportedSpotTypes.length == 0
				? Collections.emptySet()
				: Collections.unmodifiableSet(EnumSet.copyOf(Arrays.asList(supportedSpotTypes)));
		}

		public boolean supports(FishingSpot spotType)
		{
			return this == NEAREST || supportedSpotTypes.contains(spotType);
		}

		public WorldPoint getDestination(WorldPoint from)
		{
			if (location == null)
			{
				return null;
			}
			return Arrays.stream(location.getLocations())
				.min(Comparator.comparingInt(point -> from == null ? 0 : from.distanceTo(point)))
				.orElse(null);
		}

		public static Area nearestFor(FishingSpot spotType, WorldPoint from)
		{
			return Arrays.stream(values())
				.filter(area -> area != NEAREST && area.supports(spotType))
				.min(Comparator.comparingInt(area ->
				{
					WorldPoint destination = area.getDestination(from);
					return destination == null || from == null ? Integer.MAX_VALUE : from.distanceTo(destination);
				}))
				.orElse(null);
		}

		@Override
		public String toString()
		{
			return label;
		}
	}

	private FishingPlan()
	{
	}
}
