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

package dev.ruski.claudeworks.rWaypoints.util;

import org.polyfrost.compose.render.PolyColor;

/** Helpers for ARGB colours. */
public final class Colors {
	public static final int WHITE = 0xFFFFFFFF, BLACK = 0xFF000000, GREEN = 0xFF55FF55;
	private static final int ALPHA_MASK = 0xFF000000;

	private Colors() {
	}

	public static int opaque(int color) {
		return color | ALPHA_MASK;
	}

	/** @return the colour of an option, or {@code fallback} when the config file has none */
	public static int argb(PolyColor option, int fallback) {
		return option == null ? fallback : option.getArgb();
	}
}
