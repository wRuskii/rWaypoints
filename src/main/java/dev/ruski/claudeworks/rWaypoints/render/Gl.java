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

import com.mojang.blaze3d.platform.GlStateManager;

/** OpenGL constants; the game passes plain numbers and LWJGL is not available to compile against. */
final class Gl {
	static final int QUADS = 7;
	static final int MODELVIEW_MATRIX = 2982, PROJECTION_MATRIX = 2983;
	private static final int ZERO = 0, ONE = 1, SRC_ALPHA = 770, ONE_MINUS_SRC_ALPHA = 771;

	private Gl() {
	}

	static void normalBlending() {
		GlStateManager.blendFuncSeparate(SRC_ALPHA, ONE_MINUS_SRC_ALPHA, ONE, ZERO);
	}

	/** alpha 0 adds the colour (beams, like vanilla beacons), otherwise it is normal blending */
	static void premultipliedBlending() {
		GlStateManager.blendFuncSeparate(ONE, ONE_MINUS_SRC_ALPHA, ONE, ONE_MINUS_SRC_ALPHA);
	}
}
