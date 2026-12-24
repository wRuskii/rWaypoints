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

package dev.ruski.claudeworks.rWaypoints.apollo;

/**
 * How the server wants the label of one of its waypoints to look (Apollo's {@code WaypointTextStyle}).
 * The sizes are within the ranges Apollo documents, whatever the server sent.
 */
public record LabelStyle(boolean showText, boolean onlyWhenLookingNear, boolean showIcon, float iconScale,
						 float labelScale, float boxPadding, boolean border, boolean shadow, boolean showDistance) {
	public static final float DEFAULT_ICON_SCALE = 1.5f, DEFAULT_PADDING = 4;

	// WaypointTextStyle { bool show_text = 1; bool only_show_text_when_looking_near = 2; bool show_icons = 3;
	//                     float text_icon_scale = 4; float label_scale = 5; float box_padding = 6;
	//                     bool box_borders = 7; bool text_shadow = 8; bool show_distance = 9; }
	static LabelStyle read(ApolloMessage m) {
		return new LabelStyle(
			m.bool(1, "show_text"),
			m.bool(2, "only_show_text_when_looking_near"),
			m.bool(3, "show_icons"),
			size(m.float32(4, "text_icon_scale"), 0.1f, 3, DEFAULT_ICON_SCALE),
			size(m.float32(5, "label_scale"), 0.1f, 2, 1),
			size(m.float32(6, "box_padding"), 1, 8, DEFAULT_PADDING),
			m.bool(7, "box_borders"),
			m.bool(8, "text_shadow"),
			m.bool(9, "show_distance"));
	}

	/** 0 means that the server did not choose a size; NaN is treated the same */
	private static float size(float value, float min, float max, float fallback) {
		return value > 0 ? Math.min(Math.max(value, min), max) : fallback;
	}
}
