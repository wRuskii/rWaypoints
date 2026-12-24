/*
 * Copyright © 2026 ruski
 *
 * This file is part of rWaypoints.
 *
 * This program is free software; you can redistribute it and/or
 * modify it under the terms of the GNU Lesser General Public
 * License as published by the Free Software Foundation; either
 * version 3 of the License, or (at your option) any later version.
 *
 * This program is distributed in the hope that it will be useful,
 * but WITHOUT ANY WARRANTY; without even the implied warranty of
 * MERCHANTABILITY or FITNESS FOR A PARTICULAR PURPOSE.  See the GNU
 * Lesser General Public License for more details.
 *
 * You should have received a copy of the GNU Lesser General Public License
 * along with this program; if not, write to the Free Software Foundation,
 * Inc., 51 Franklin Street, Fifth Floor, Boston, MA  02110-1301, USA.
 *
 * For more information, see the LICENSE file.
 */

package dev.ruski.claudeworks.rWaypoints.claim;

import java.util.ArrayList;
import java.util.BitSet;
import java.util.Comparator;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;

/**
 * Finds the pillars "/f map" shows at the corners of the claims. They are fake blocks only this client gets, so
 * recent block changes are collected per column; a column with several blocks of one material is a pillar of it.
 */
final class ClaimPillars {
	/** ticks a column is remembered */
	private static final int MAX_AGE = 100;
	private static final int WORLD_HEIGHT = 256;
	private static final int MIN_BLOCKS = 4;
	/** Bukkit material names that differ from the block ids */
	private static final Map<String, String> ALIASES = Map.of(
		"wood", "planks",
		"brick", "brickblock",
		"netherquartzore", "quartzore",
		"smoothbrick", "stonebrick",
		"enderstone", "endstone",
		"workbench", "craftingtable",
		"glowingredstoneore", "litredstoneore");

	private record Corner(int x, int z) {
	}

	private static final class Column {
		final Map<String, BitSet> heights = new HashMap<>();
		long changed;
	}

	private final Map<Corner, Column> columns = new HashMap<>();

	/** @param block path of the block id, e.g. "redstone_block" */
	void blockChanged(int x, int y, int z, String block, long tick) {
		if (y < 0 || y >= WORLD_HEIGHT || block.equals("air")) return;
		Column column = columns.computeIfAbsent(new Corner(x, z), c -> new Column());
		column.heights.computeIfAbsent(normalize(block), b -> new BitSet()).set(y);
		column.changed = tick;
	}

	void prune(long tick) {
		columns.values().removeIf(c -> tick - c.changed > MAX_AGE);
	}

	void clear() {
		columns.clear();
	}

	/** @return the areas whose corners are marked with the material, named {@code id} */
	List<Claim> find(String id, String material) {
		String block = normalize(material);
		block = ALIASES.getOrDefault(block, block);
		Set<Corner> corners = new HashSet<>();
		for (var entry : columns.entrySet()) {
			BitSet heights = entry.getValue().heights.get(block);
			if (heights != null && heights.cardinality() >= MIN_BLOCKS) corners.add(entry.getKey());
		}
		return rectangles(id, corners);
	}

	private static List<Claim> rectangles(String id, Set<Corner> corners) {
		if (corners.size() < 2) return List.of();
		Claim bounds = boundsOf(id, corners);
		if (bounds.minX() == bounds.maxX() || bounds.minZ() == bounds.maxZ()) return List.of();
		return isSingleClaim(bounds, corners) ? List.of(bounds) : separateClaims(id, corners);
	}

	private static Claim boundsOf(String id, Set<Corner> corners) {
		int minX = Integer.MAX_VALUE, minZ = Integer.MAX_VALUE, maxX = Integer.MIN_VALUE, maxZ = Integer.MIN_VALUE;
		for (Corner c : corners) {
			minX = Math.min(minX, c.x);
			maxX = Math.max(maxX, c.x);
			minZ = Math.min(minZ, c.z);
			maxZ = Math.max(maxZ, c.z);
		}
		return new Claim(id, minX, minZ, maxX, maxZ);
	}

	/** every pillar is on its outline; a corner can be missing, three or two opposite ones are enough */
	private static boolean isSingleClaim(Claim bounds, Set<Corner> corners) {
		if (corners.size() < 4) return corners.stream().allMatch(c -> isCorner(bounds, c));
		return complete(bounds, corners) && corners.stream().allMatch(c ->
			c.x == bounds.minX() || c.x == bounds.maxX() || c.z == bounds.minZ() || c.z == bounds.maxZ());
	}

	/** several claims share the material: smallest rectangles first, every pillar belongs to one claim */
	private static List<Claim> separateClaims(String id, Set<Corner> corners) {
		List<Claim> candidates = new ArrayList<>();
		for (Corner a : corners) {
			for (Corner b : corners) {
				if (a.x >= b.x || a.z >= b.z) continue;
				Claim claim = new Claim(id, a.x, a.z, b.x, b.z);
				if (complete(claim, corners)) candidates.add(claim);
			}
		}
		candidates.sort(Comparator.comparingLong(c -> (long) (c.maxX() - c.minX()) * (c.maxZ() - c.minZ())));
		Set<Corner> free = new HashSet<>(corners);
		List<Claim> found = new ArrayList<>();
		for (Claim claim : candidates) {
			if (!complete(claim, free)) continue;
			free.removeIf(c -> isCorner(claim, c));
			found.add(claim);
		}
		return found;
	}

	private static boolean isCorner(Claim claim, Corner c) {
		return (c.x == claim.minX() || c.x == claim.maxX()) && (c.z == claim.minZ() || c.z == claim.maxZ());
	}

	private static boolean complete(Claim claim, Set<Corner> corners) {
		return corners.contains(new Corner(claim.minX(), claim.minZ())) && corners.contains(new Corner(claim.minX(), claim.maxZ()))
			&& corners.contains(new Corner(claim.maxX(), claim.minZ())) && corners.contains(new Corner(claim.maxX(), claim.maxZ()));
	}

	/** "Redstone Block", "RedstoneBlock" and "redstone_block" are the same */
	private static String normalize(String name) {
		return name.toLowerCase(Locale.ROOT).replace(" ", "").replace("_", "");
	}
}
