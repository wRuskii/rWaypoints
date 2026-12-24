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

/** A claimed area in blocks, both corners included. {@code id} is the name the server gives the claim, if any. */
public record Claim(String id, int minX, int minZ, int maxX, int maxZ) {

	/** a claim between any two opposite corners */
	public static Claim between(String id, int x1, int z1, int x2, int z2) {
		return new Claim(id, Math.min(x1, x2), Math.min(z1, z2), Math.max(x1, x2), Math.max(z1, z2));
	}

	public boolean contains(double x, double z) {
		return x >= minX && x < maxX + 1 && z >= minZ && z < maxZ + 1;
	}

	public boolean contains(Claim other) {
		return other.minX >= minX && other.maxX <= maxX && other.minZ >= minZ && other.maxZ <= maxZ;
	}
}
