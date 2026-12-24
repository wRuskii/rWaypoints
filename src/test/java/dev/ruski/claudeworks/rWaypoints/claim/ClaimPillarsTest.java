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

import static org.junit.jupiter.api.Assertions.*;

import java.util.List;
import java.util.Set;

import org.junit.jupiter.api.Test;

class ClaimPillarsTest {
	private final ClaimPillars pillars = new ClaimPillars();

	private void pillar(int x, int z) {
		for (int y = 60; y < 70; y++) pillars.blockChanged(x, y, z, "redstone_block", 0);
	}

	@Test
	void findsAClaimEvenWithoutOneCorner() {
		pillar(0, 0);
		pillar(20, 0);
		pillar(20, 30);
		assertEquals(List.of(new Claim("home", 0, 0, 20, 30)), pillars.find("home", "Redstone Block"));
		pillar(0, 30);
		assertEquals(List.of(new Claim("home", 0, 0, 20, 30)), pillars.find("home", "RedstoneBlock"));
	}

	@Test
	void separatesClaimsOfTheSameMaterial() {
		for (int start : new int[]{0, 100}) {
			pillar(start, start);
			pillar(start + 10, start);
			pillar(start, start + 10);
			pillar(start + 10, start + 10);
		}
		assertEquals(Set.of(new Claim("a", 0, 0, 10, 10), new Claim("a", 100, 100, 110, 110)),
			Set.copyOf(pillars.find("a", "Redstone Block")));
	}

	@Test
	void ignoresOtherBlocks() {
		pillar(0, 0);
		pillar(10, 10);
		assertEquals(List.of(), pillars.find("a", "Iron Ore"));
		pillars.clear();
		assertEquals(List.of(), pillars.find("a", "Redstone Block"));
	}
}
