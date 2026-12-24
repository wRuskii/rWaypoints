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

import java.util.ArrayList;
import java.util.List;

import dev.ruski.claudeworks.rWaypoints.RWaypoints;
import dev.ruski.claudeworks.rWaypoints.apollo.ApolloFactions;
import dev.ruski.claudeworks.rWaypoints.apollo.ApolloLocation;
import dev.ruski.claudeworks.rWaypoints.config.WaypointsConfig;
import dev.ruski.claudeworks.rWaypoints.util.Colors;
import net.minecraft.client.Minecraft;
import net.minecraft.entity.living.player.PlayerEntity;

/**
 * Team markers: an arrow (or icon) above each teammate the server sends through Apollo, customisable in the
 * "Faction" options. Teammates out of render distance are marked at the position the server sends.
 */
final class TeamMarkerRenderer {
	/** height of the marker above the head, in blocks */
	private static final float ARROW_HEIGHT = 0.75f;
	/** height of a player, for teammates only known by their feet position */
	private static final double PLAYER_HEIGHT = 1.85;

	/** a teammate this close to the player is the player: squared horizontal distance and height */
	private static final double SAME_PLACE_SQUARED = 1, SAME_PLACE_HEIGHT = 2;
	/** option value of the arrow; the others are the waypoint icons */
	private static final int SHAPE_ARROW = 0;
	/** GUI units */
	private static final int MARKER_SIZE = 10, ARROW_ROWS = 5;

	private final Minecraft minecraft = Minecraft.getInstance();

	boolean hasWork() {
		return WaypointsConfig.apolloWaypoints && WaypointsConfig.teamMarkers && !ApolloFactions.team().isEmpty();
	}

	/** a teammate to mark; looked up once per tick, only positions are read every frame */
	private static final class Target {
		final ApolloFactions.TeamMember member;
		/** null when the player is not loaded */
		final PlayerEntity entity;
		final int color;
		double x, y, z;
		long distance;
		/** null until it is drawn for the first time */
		String label;
		int labelWidth;

		Target(ApolloFactions.TeamMember member, PlayerEntity entity, int color) {
			this.member = member;
			this.entity = entity;
			this.color = color;
		}
	}

	private final List<Target> targets = new ArrayList<>();
	private long targetsTick = -1;
	private Object targetsTeam, targetsWorld;

	private void updateTargets(PlayerEntity self) {
		long tick = RWaypoints.WAYPOINTS.ticks();
		var team = ApolloFactions.team();
		if (targetsTick == tick && targetsTeam == team && targetsWorld == minecraft.world) return;
		targetsTick = tick;
		targetsTeam = team;
		targetsWorld = minecraft.world;
		targets.clear();
		for (ApolloFactions.TeamMember member : team) {
			if (member.uuid().equals(self.getUuid()) || ApolloFactions.sameName(member.name(), self.getName())) continue;
			var entity = findPlayer(member);
			if (entity == self) continue;
			ArmorClass armorClass = ArmorClass.of(entity);
			if (armorClass.isShown()) targets.add(new Target(member, entity, Colors.opaque(color(member, armorClass))));
		}
	}

	void render(HudBatch hud, Projection projection, int guiWidth, int guiHeight) {
		var self = minecraft.player;
		if (self == null) return;
		updateTargets(self);
		for (Target target : targets) {
			if (!updatePosition(target, self, projection.tickDelta())) continue;
			float[] position = projection.toScreen(target.x, target.y, target.z, 0, 0, guiWidth, guiHeight);
			if (position == null) continue;
			updateLabel(target, self);
			draw(hud, target, position[0], position[1]);
		}
	}

	/** @return false if the teammate is not marked */
	private static boolean updatePosition(Target target, PlayerEntity self, float tickDelta) {
		var entity = target.entity;
		if (entity != null) {
			target.x = Projection.interpolate(entity.prevTickX, entity.x, tickDelta);
			target.y = Projection.interpolate(entity.prevTickY, entity.y, tickDelta) + entity.height + ARROW_HEIGHT;
			target.z = Projection.interpolate(entity.prevTickZ, entity.z, tickDelta);
			return true;
		}
		ApolloLocation location = target.member.location();
		if (location == null || !location.inCurrentWorld()) return false;
		// never mark our own position (the server may know us under another UUID)
		if (square(location.x() - self.x) + square(location.z() - self.z) < SAME_PLACE_SQUARED && Math.abs(location.y() - self.y) < SAME_PLACE_HEIGHT) return false;
		target.x = location.x();
		target.y = location.y() + PLAYER_HEIGHT + ARROW_HEIGHT;
		target.z = location.z();
		return true;
	}

	/** the text is only made again when the rounded distance changes */
	private void updateLabel(Target target, PlayerEntity self) {
		long distance = Math.round(Math.sqrt(square(target.x - self.x) + square(target.y - self.y) + square(target.z - self.z)));
		if (target.label != null && target.distance == distance) return;
		target.distance = distance;
		target.label = label(target.member, distance);
		target.labelWidth = minecraft.textRenderer.getWidth(target.label);
	}

	/** the tip of the marker is at x, y */
	private void draw(HudBatch hud, Target target, float x, float y) {
		boolean hasLabel = !target.label.isEmpty();
		float half = hasLabel ? Math.max(MARKER_SIZE / 2f, target.labelWidth / 2f + 1) : MARKER_SIZE / 2f;
		int labelTop = -MARKER_SIZE - minecraft.textRenderer.fontHeight;
		hud.element(x, y, WaypointsConfig.arrowSize, -half, hasLabel ? labelTop : -MARKER_SIZE, half, 0);
		if (WaypointsConfig.arrowShape <= SHAPE_ARROW) {
			drawArrow(hud, target.color);
		} else {
			hud.icon(WaypointsConfig.arrowShape - 1, -MARKER_SIZE / 2f, -MARKER_SIZE, MARKER_SIZE, target.color);
		}
		if (hasLabel) hud.text(target.label, -target.labelWidth / 2f, labelTop, Colors.WHITE, true);
	}

	/** a triangle pointing down, one row at a time, with a black outline */
	private static void drawArrow(HudBatch hud, int color) {
		for (int row = 0; row < ARROW_ROWS; row++) {
			int half = ARROW_ROWS - row, top = row - ARROW_ROWS - 2;
			hud.rect(-half, top, half, top + 1, Colors.BLACK);
			// the last row is only the tip of the outline
			if (half > 1) hud.rect(1 - half, top, half - 1, top + 1, color);
		}
	}

	private static String label(ApolloFactions.TeamMember member, long distance) {
		String text = WaypointsConfig.arrowShowName ? member.name() : "";
		if (WaypointsConfig.arrowShowDistance) {
			text = text.isEmpty() ? distance + "m" : text + " \u00a77" + distance + "m";
		}
		return text;
	}

	private static int color(ApolloFactions.TeamMember member, ArmorClass armorClass) {
		return switch (WaypointsConfig.arrowColorMode) {
			case WaypointsConfig.ARROW_ONE_COLOR -> Colors.argb(WaypointsConfig.arrowColor, Colors.GREEN);
			case WaypointsConfig.ARROW_CLASS_COLOR -> armorClass.color(member.color());
			default -> member.color();
		};
	}

	private PlayerEntity findPlayer(ApolloFactions.TeamMember member) {
		var entity = minecraft.world.getPlayer(member.uuid());
		if (entity != null || member.name().isEmpty()) return entity;
		for (var player : minecraft.world.players) {
			if (ApolloFactions.sameName(member.name(), player.getName())) return player;
		}
		return null;
	}

	private static double square(double value) {
		return value * value;
	}
}
