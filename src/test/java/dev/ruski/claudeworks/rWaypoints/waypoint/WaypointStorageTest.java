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

package dev.ruski.claudeworks.rWaypoints.waypoint;

import static org.junit.jupiter.api.Assertions.*;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class WaypointStorageTest {
	@TempDir
	Path dir;

	@Test
	void keepsEachServerAndWorldApart() {
		var hcf = Waypoint.atBlock("Overworld", "hcf", 1, 64, -2, 0xFF55FF55, "Base", "@home");
		var kits = Waypoint.atBlock("Overworld", "kits", 1, 64, -2, 0xFF55FF55, "Base", "@home").withHidden(true);
		var first = new WaypointStorage();
		first.load(dir.resolve("a"));
		first.add(hcf);
		first.add(kits);

		var again = new WaypointStorage();
		again.load(dir.resolve("a"));
		assertEquals(List.of(hcf, kits), again.all());
		again.load(dir.resolve("b"));
		assertTrue(again.all().isEmpty());
	}

	/** files of version 1.0 have no world */
	@Test
	void readsOldFiles() throws IOException {
		Files.writeString(dir.resolve("waypoints.json"), """
			[{"dimension": "Overworld", "x": 10.5, "y": 64.5, "z": -3.5, "color": "#FF55FF55", "name": "Farm", "display": "@star"}]""");
		var storage = new WaypointStorage();
		storage.load(dir);
		assertEquals(List.of(Waypoint.atBlock("Overworld", "", 10, 64, -4, 0xFF55FF55, "Farm", "@star")), storage.all());
	}
}
