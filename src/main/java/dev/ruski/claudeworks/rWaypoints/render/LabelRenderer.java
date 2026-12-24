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

import dev.ruski.claudeworks.rWaypoints.apollo.ApolloSettings;
import dev.ruski.claudeworks.rWaypoints.apollo.LabelStyle;
import dev.ruski.claudeworks.rWaypoints.config.WaypointsConfig;
import dev.ruski.claudeworks.rWaypoints.util.Colors;
import dev.ruski.claudeworks.rWaypoints.waypoint.Waypoint;
import net.minecraft.client.Minecraft;

/** The compact "icon name 123m" label of a waypoint, which keeps the same size on screen. */
final class LabelRenderer {
	private static final int DEFAULT_BACKGROUND = 0x90000000, DISTANCE_COLOR = 0xFFAAAAAA;
	/** a label this close to the crosshair (GUI units) is being looked at */
	private static final float FOCUS_RADIUS = 45;
	/** labels float this many blocks above the waypoint */
	private static final double HEIGHT_ABOVE_WAYPOINT = 1.2;
	/** around the content; Lunar's default padding is this mod's normal look */
	private static final int MARGIN_X = 3, MARGIN_Y = 2;
	private static final int GAP = 4;
	/** size of the diamond that stands for a missing icon */
	private static final int DIAMOND_SIZE = 5;
	private static final int MIN_ICON_SIZE = 2;

	private final Minecraft minecraft = Minecraft.getInstance();

	/** how a label is drawn: what the player chose, or what the server asks for with its own waypoints */
	private record Look(boolean name, boolean distance, boolean onlyWhenLooking, boolean iconWanted, boolean shadow, boolean border,
						float scale, int marginX, int marginY, int iconSize) {
		Look withoutText() {
			return new Look(false, false, onlyWhenLooking, iconWanted, shadow, border, scale, marginX, marginY, iconSize);
		}

		/** a waypoint never disappears completely */
		boolean icon() {
			return iconWanted || !name && !distance;
		}
	}

	void render(HudBatch hud, WaypointMarker marker, Projection projection, int guiWidth, int guiHeight) {
		Waypoint waypoint = marker.waypoint;
		var font = minecraft.textRenderer;
		var camera = projection.cameraPos();
		double distance = waypoint.distTo(camera.x, camera.y, camera.z);
		if (WaypointsConfig.labelMaxDistance > 0 && distance > WaypointsConfig.labelMaxDistance) return;
		marker.updateDistance(distance, font);

		Look look = lookOf(marker);
		double labelY = waypoint.y() + HEIGHT_ABOVE_WAYPOINT;
		if (look.onlyWhenLooking()) {
			float[] position = projection.toScreen(waypoint.x(), labelY, waypoint.z(), 0, 0, guiWidth, guiHeight);
			if (position == null) return;
			if (Math.hypot(position[0] - guiWidth / 2f, position[1] - guiHeight / 2f) > FOCUS_RADIUS) look = look.withoutText();
		}
		int width = contentWidth(marker, look) + 2 * look.marginX();
		int height = Math.max(font.fontHeight, look.icon() ? look.iconSize() - 1 : 0) + 2 * look.marginY();
		float[] position = projection.toScreen(waypoint.x(), labelY, waypoint.z(), width * look.scale(), height * look.scale(), guiWidth, guiHeight);
		if (position == null) return;

		int left = -width / 2, top = -height / 2;
		hud.element(position[0], position[1], look.scale(), left, top, left + width, top + height);
		drawBox(hud, look, waypoint.opaqueColor(), left, top, left + width, top + height);
		drawContent(hud, marker, look, left + look.marginX(), top, height);
	}

	private Look lookOf(WaypointMarker marker) {
		int iconSize = marker.icon >= 0 ? minecraft.textRenderer.fontHeight + 1 : DIAMOND_SIZE;
		LabelStyle style = WaypointsConfig.serverLabelStyle && marker.style != null ? marker.style.label() : null;
		return style == null ? playerLook(iconSize) : serverLook(style, marker, iconSize);
	}

	private static Look playerLook(int iconSize) {
		int text = WaypointsConfig.labelText;
		boolean noText = text == WaypointsConfig.TEXT_NONE;
		return new Look(!noText && text != WaypointsConfig.TEXT_DISTANCE,
			!noText && text != WaypointsConfig.TEXT_NAME && ApolloSettings.distanceAllowed(),
			text == WaypointsConfig.TEXT_LOOKING, true, true, false,
			WaypointsConfig.waypointTitleScale, MARGIN_X, MARGIN_Y, iconSize);
	}

	private static Look serverLook(LabelStyle style, WaypointMarker marker, int iconSize) {
		float padding = style.boxPadding() / LabelStyle.DEFAULT_PADDING;
		return new Look(style.showText(), style.showDistance() && ApolloSettings.distanceAllowed(), style.onlyWhenLookingNear(),
			// an icon other than the default one was chosen by the player
			style.showIcon() || marker.icon >= 0, style.shadow(), style.border(),
			WaypointsConfig.waypointTitleScale * style.labelScale(),
			Math.round(MARGIN_X * padding), Math.round(MARGIN_Y * padding),
			Math.max(MIN_ICON_SIZE, Math.round(iconSize * style.iconScale() / LabelStyle.DEFAULT_ICON_SCALE)));
	}

	/** every part is followed by a gap, except the last one */
	private static int contentWidth(WaypointMarker marker, Look look) {
		int width = -GAP;
		if (look.icon()) width += look.iconSize() + GAP;
		if (look.name()) width += marker.nameWidth + GAP;
		if (look.distance()) width += marker.distanceWidth() + GAP;
		return width;
	}

	private static void drawBox(HudBatch hud, Look look, int color, int x0, int y0, int x1, int y1) {
		int background = Colors.argb(WaypointsConfig.labelBackground, DEFAULT_BACKGROUND);
		if (background >>> 24 != 0) hud.rect(x0, y0, x1, y1, background);
		if (!look.border()) return;
		hud.rect(x0, y0, x1, y0 + 1, color);
		hud.rect(x0, y1 - 1, x1, y1, color);
		hud.rect(x0, y0 + 1, x0 + 1, y1 - 1, color);
		hud.rect(x1 - 1, y0 + 1, x1, y1 - 1, color);
	}

	private void drawContent(HudBatch hud, WaypointMarker marker, Look look, int left, int top, int height) {
		int x = left;
		if (look.icon()) {
			drawIcon(hud, marker, x, top, height, look.iconSize());
			x += look.iconSize() + GAP;
		}
		float textY = top + (height - minecraft.textRenderer.fontHeight) / 2f + 0.5f;
		if (look.name()) {
			hud.text(marker.waypoint.name(), x, textY, Colors.WHITE, look.shadow());
			x += marker.nameWidth + GAP;
		}
		if (look.distance()) hud.text(marker.distanceText(), x, textY, DISTANCE_COLOR, look.shadow());
	}

	private static void drawIcon(HudBatch hud, WaypointMarker marker, int x, int top, int height, int size) {
		int color = marker.waypoint.opaqueColor();
		if (marker.icon >= 0) {
			hud.icon(marker.icon, x - 1, top + (height - size) / 2f, size, color);
			return;
		}
		int y = top + (height - size) / 2;
		hud.rect(x + 1, y, x + size - 1, y + size, color);
		hud.rect(x, y + 1, x + size, y + size - 1, color);
	}
}
