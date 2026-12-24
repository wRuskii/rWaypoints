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

package dev.ruski.claudeworks.rWaypoints.render;

import dev.ruski.claudeworks.rWaypoints.apollo.ApolloWaypoints;
import dev.ruski.claudeworks.rWaypoints.waypoint.Waypoint;
import net.minecraft.client.render.TextRenderer;

/** A waypoint with what does not have to be looked up again every frame. */
final class WaypointMarker {
	final Waypoint waypoint;
	/** null: one of the player's own waypoints */
	final ApolloWaypoints.Style style;
	/** index of the icon, -1: none */
	final int icon;
	final int nameWidth;

	private long distance = -1;
	private String distanceText = "";
	private int distanceWidth;

	WaypointMarker(Waypoint waypoint, TextRenderer font) {
		this.waypoint = waypoint;
		style = ApolloWaypoints.styleOf(waypoint);
		icon = WaypointIcons.indexOf(waypoint.display());
		nameWidth = font.getWidth(waypoint.name());
	}

	/** the text is only made again when the rounded distance changes */
	void updateDistance(double blocks, TextRenderer font) {
		long rounded = Math.round(blocks);
		if (rounded == distance) return;
		distance = rounded;
		distanceText = rounded + "m";
		distanceWidth = font.getWidth(distanceText);
	}

	String distanceText() {
		return distanceText;
	}

	int distanceWidth() {
		return distanceWidth;
	}
}
