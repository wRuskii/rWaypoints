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

import java.util.List;

import com.mojang.blaze3d.vertex.BufferBuilder;
import dev.ruski.claudeworks.rWaypoints.util.ModFiles;
import net.minecraft.client.Minecraft;
import net.minecraft.client.render.texture.AbstractTexture;
import net.minecraft.resource.Identifier;

/**
 * Waypoint icons: one 128x128 atlas of white shapes (4x4 cells of 32px) tinted with the waypoint colour.
 * A waypoint uses an icon when its {@code display} text is {@code "@<id>"}.
 */
public final class WaypointIcons {
	public static final List<String> IDS = List.of(
		"diamond", "circle", "square", "triangle", "star", "heart", "home", "flag",
		"shield", "sword", "crown", "cross", "arrow", "skull", "pickaxe", "bolt");
	public static final String PREFIX = "@";
	/** cells of the atlas per row and per column */
	public static final int ATLAS_CELLS = 4;
	private static final Identifier ATLAS = ModFiles.id("textures/gui/waypoint_icons.png");
	private static boolean filterSet;

	private WaypointIcons() {
	}

	public static String display(int index) {
		return PREFIX + IDS.get(Math.floorMod(index, IDS.size()));
	}

	/** @return icon index of a waypoint display string, or -1 when it is plain text */
	public static int indexOf(String display) {
		if (display == null || !display.startsWith(PREFIX)) return -1;
		return IDS.indexOf(display.substring(PREFIX.length()));
	}

	/** binds the atlas (smooth filtering, the icons are drawn smaller than they are stored) */
	static void bind() {
		var textures = Minecraft.getInstance().getTextureManager();
		textures.bind(ATLAS);
		if (!filterSet && textures.get(ATLAS) instanceof AbstractTexture texture) {
			texture.setFilter(true, false);
			filterSet = true;
		}
	}

	/**
	 * Adds icon {@code index} at x,y (top left) with the given size, tinted with argb, to a quad buffer of the
	 * format POSITION_TEX_COLOR. The atlas must be bound ({@link #bind()}) when it is drawn.
	 */
	static void add(BufferBuilder buf, int index, float x, float y, float size, int argb) {
		int i = Math.floorMod(index, IDS.size());
		float cell = 1f / ATLAS_CELLS;
		float u0 = i % ATLAS_CELLS * cell, v0 = i / ATLAS_CELLS * cell, u1 = u0 + cell, v1 = v0 + cell;
		int r = argb >> 16 & 0xFF, g = argb >> 8 & 0xFF, b = argb & 0xFF, a = argb >>> 24 == 0 ? 0xFF : argb >>> 24;
		buf.vertex(x, y + size, 0).texture(u0, v1).color(r, g, b, a).nextVertex();
		buf.vertex(x + size, y + size, 0).texture(u1, v1).color(r, g, b, a).nextVertex();
		buf.vertex(x + size, y, 0).texture(u1, v0).color(r, g, b, a).nextVertex();
		buf.vertex(x, y, 0).texture(u0, v0).color(r, g, b, a).nextVertex();
	}
}
