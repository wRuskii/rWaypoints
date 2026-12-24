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

package dev.ruski.claudeworks.rWaypoints.gui;

import java.util.List;

import dev.ruski.claudeworks.rWaypoints.waypoint.Waypoint;

/** The world of a waypoint, as the list separates them: the server's name for it, or the dimension if it has none. */
record WorldGroup(String dimension, String world) {
	static WorldGroup of(Waypoint waypoint) {
		return new WorldGroup(waypoint.dimension(), waypoint.world());
	}

	/** @return the worlds of the waypoints, in the order they are first used */
	static List<WorldGroup> of(List<Waypoint> waypoints) {
		return waypoints.stream().map(WorldGroup::of).distinct().toList();
	}

	String title() {
		return world.isEmpty() ? dimension : world;
	}
}
