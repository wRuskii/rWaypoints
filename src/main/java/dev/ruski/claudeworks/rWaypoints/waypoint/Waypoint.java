/*
 * Copyright © 2025 moehreag <moehreag@gmail.com> & Contributors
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

import dev.ruski.claudeworks.rWaypoints.util.Colors;

/**
 * A waypoint. {@code color} is ARGB; {@code display} is either an icon reference ({@code "@id"}, see
 * {@code WaypointIcons}) or a short text.
 *
 * @param world the server's name of the world, for servers with several worlds of the same dimension; empty when the
 *              server does not tell it (only Apollo servers do)
 */
public record Waypoint(String dimension, String world, double x, double y, double z, int color, String name, String display, boolean hidden) {

	/** a waypoint in the centre of the block x, y, z */
	public static Waypoint atBlock(String dimension, String world, int x, int y, int z, int color, String name, String display) {
		return new Waypoint(dimension, world, x + 0.5, y + 0.5, z + 0.5, color, name, display, false);
	}

	/** same position, other look */
	public Waypoint withLook(int color, String name, String display) {
		return new Waypoint(dimension, world, x, y, z, color, name, display, hidden);
	}

	public Waypoint withHidden(boolean hidden) {
		return new Waypoint(dimension, world, x, y, z, color, name, display, hidden);
	}

	public int opaqueColor() {
		return Colors.opaque(color);
	}

	public int blockX() {
		return (int) Math.floor(x);
	}

	public int blockY() {
		return (int) Math.floor(y);
	}

	public int blockZ() {
		return (int) Math.floor(z);
	}

	public double distTo(double x, double y, double z) {
		return Math.sqrt(squaredDistTo(x, y, z));
	}

	public double squaredDistTo(double x, double y, double z) {
		double dx = this.x - x, dy = this.y - y, dz = this.z - z;
		return dx * dx + dy * dy + dz * dz;
	}
}
