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

import com.mojang.blaze3d.platform.GlStateManager;
import dev.ruski.claudeworks.rWaypoints.RWaypoints;
import dev.ruski.claudeworks.rWaypoints.apollo.ApolloFactions;
import dev.ruski.claudeworks.rWaypoints.apollo.ApolloSettings;
import dev.ruski.claudeworks.rWaypoints.apollo.ApolloWaypoints;
import dev.ruski.claudeworks.rWaypoints.claim.Claim;
import dev.ruski.claudeworks.rWaypoints.config.WaypointsConfig;
import dev.ruski.claudeworks.rWaypoints.util.Colors;
import dev.ruski.claudeworks.rWaypoints.waypoint.Waypoint;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screen.ChatScreen;
import net.minecraft.client.render.Window;

/**
 * Lunar Client style rendering:
 * <ul>
 *     <li>world pass: beacon-like beams for waypoints, Apollo beams, block highlights and the border of the faction's
 *     claim, drawn together ({@link WorldBatch})</li>
 *     <li>HUD pass: the labels of the waypoints ({@link LabelRenderer}) and the team markers
 *     ({@link TeamMarkerRenderer}), drawn in batches ({@link HudBatch})</li>
 * </ul>
 * Nothing is drawn while a menu is open (the chat does not count).
 */
public class WaypointRenderer {
	private static final String PROFILER_SECTION = "waypoints";
	private static final int WORLD_HEIGHT = 256, CHUNK_SIZE = 16;
	/** beams end a bit before the render distance, where the far plane would cut them */
	private static final double BEAM_RANGE = 0.85, MIN_BEAM_DISTANCE = 32;
	/** beams get wider with the distance, so they do not get thinner than a pixel */
	private static final double MIN_BEAM_RADIUS = 0.12, BEAM_RADIUS_PER_BLOCK = 0.0025;
	/** radius of the beam styles; the glow is the outer layer of the beacon style */
	private static final double SOLID_RADIUS = 1.4, LINE_RADIUS = 0.35, GLOW_RADIUS = 1.8;
	/** a bit more than the corners of the widest layer */
	private static final double BEAM_REACH = 2.6;
	private static final double MIN_BORDER_RANGE = 64;
	/** claim walls are drawn this far below and above the player */
	private static final double BORDER_BELOW = 48, BORDER_ABOVE = 64;
	private static final int BORDER_ALPHA = 0x50;
	private static final float DEFAULT_LINE_WIDTH = 2;
	private static final double HIGHLIGHT_MARGIN = 0.1;

	private final Minecraft minecraft = Minecraft.getInstance();
	private final Projection projection = new Projection();
	private final WorldBatch world = new WorldBatch();
	private final HudBatch hud = new HudBatch();
	private final LabelRenderer labels = new LabelRenderer();
	private final TeamMarkerRenderer teamMarkers = new TeamMarkerRenderer();

	/** the waypoints of the last frame and their markers */
	private List<Waypoint> markedWaypoints = List.of();
	private List<WaypointMarker> markers = List.of();

	private List<WaypointMarker> markers() {
		var waypoints = RWaypoints.WAYPOINTS.visible();
		if (waypoints != markedWaypoints) {
			List<WaypointMarker> list = new ArrayList<>(waypoints.size());
			for (Waypoint waypoint : waypoints) list.add(new WaypointMarker(waypoint, minecraft.textRenderer));
			markers = list;
			markedWaypoints = waypoints;
		}
		return markers;
	}

	/** forget the camera when leaving a world */
	public void reset() {
		projection.reset();
		markedWaypoints = List.of();
		markers = List.of();
	}

	private boolean hidden() {
		var screen = minecraft.screen;
		return minecraft.world == null || !WaypointsConfig.renderWaypoints || screen != null && !(screen instanceof ChatScreen);
	}

	// ------------------------------------------------------------------ world pass

	/** called while the world is rendered: camera transform active, origin at the camera entity's feet */
	public void renderWorld(float tickDelta) {
		if (hidden()) return;
		var camera = minecraft.getCamera();
		if (camera == null) return;
		var waypoints = markers();
		var beams = beamsShown() && WaypointsConfig.apolloWaypoints ? ApolloFactions.beams() : List.<ApolloFactions.Beam>of();
		var claims = RWaypoints.CLAIMS.visible();
		boolean hasShapes = !waypoints.isEmpty() || !beams.isEmpty() || !claims.isEmpty();
		// reading the camera matrices stalls the GPU a little, so only when something is drawn (here or on the HUD)
		if (!hasShapes && !teamMarkers.hasWork()) {
			projection.reset();
			return;
		}
		projection.capture(camera, tickDelta);
		if (!hasShapes) return;

		minecraft.profiler.swap(PROFILER_SECTION);
		for (WaypointMarker marker : waypoints) waypointBeam(marker);
		for (var beam : beams) {
			var at = beam.location();
			if (at.inCurrentWorld()) beam(at.x() + 0.5, at.z() + 0.5, beam.color());
		}
		for (Claim claim : claims) claimBorder(claim);
		// after everything translucent, so nothing covers them
		for (WaypointMarker marker : waypoints) waypointHighlight(marker);
		world.draw();
	}

	private static boolean beamsShown() {
		return WaypointsConfig.waypointBeams && ApolloSettings.beamsAllowed();
	}

	/** the player's own waypoints always have a beam, server waypoints when the server asks for it */
	private void waypointBeam(WaypointMarker marker) {
		if (!beamsShown() || marker.style != null && !marker.style.beam()) return;
		Waypoint waypoint = marker.waypoint;
		beam(waypoint.x(), waypoint.z(), waypoint.color());
	}

	private void waypointHighlight(WaypointMarker marker) {
		ApolloWaypoints.Style style = marker.style;
		if (style == null || !style.highlightBlock() || !ApolloSettings.highlightsAllowed()) return;
		highlightBlock(marker.waypoint, style.lineWidth() > 0 ? style.lineWidth() : DEFAULT_LINE_WIDTH);
	}

	/**
	 * A column in the style chosen in the options, by default two layers like a beacon beam. Beams further away than
	 * the render distance are moved closer (and scaled down accordingly) so they are not cut by the far plane, like on
	 * Lunar.
	 */
	private void beam(double worldX, double worldZ, int color) {
		double x = worldX - projection.originX(), z = worldZ - projection.originZ();
		double bottom = -projection.originY(), top = bottom + WORLD_HEIGHT;
		double distance = Math.sqrt(x * x + z * z);
		double radius = Math.max(MIN_BEAM_RADIUS, distance * BEAM_RADIUS_PER_BLOCK) * WaypointsConfig.beamWidth;
		double maxDistance = Math.max(MIN_BEAM_DISTANCE, renderDistance() * BEAM_RANGE);
		if (distance > maxDistance) {
			double factor = maxDistance / distance;
			x *= factor;
			z *= factor;
			radius *= factor;
		}
		double reach = radius * BEAM_REACH;
		if (!projection.isVisible(x - reach, bottom, z - reach, x + reach, top, z + reach)) return;
		int alpha = Math.round(WaypointsConfig.beamOpacity * 255);
		switch (WaypointsConfig.beamStyle) {
			case WaypointsConfig.BEAM_SOLID -> world.column(x, z, radius * SOLID_RADIUS, bottom, top, color, alpha);
			case WaypointsConfig.BEAM_LINE -> world.column(x, z, radius * LINE_RADIUS, bottom, top, color, alpha);
			default -> {
				world.column(x, z, radius, bottom, top, color, alpha);
				world.column(x, z, radius * GLOW_RADIUS, bottom, top, color, alpha / 3);
			}
		}
	}

	private int renderDistance() {
		return minecraft.options.viewDistance * CHUNK_SIZE;
	}

	/** translucent walls, only the part near the player is drawn (like the vanilla world border) */
	private void claimBorder(Claim claim) {
		// walls within this horizontal distance are drawn, so a claim is visible from inside it too
		double range = Math.max(MIN_BORDER_RANGE, renderDistance());
		// the part in range, relative to the player
		double x0 = claim.minX() - projection.originX(), x1 = claim.maxX() + 1 - projection.originX();
		double z0 = claim.minZ() - projection.originZ(), z1 = claim.maxZ() + 1 - projection.originZ();
		double fromX = Math.max(x0, -range), toX = Math.min(x1, range);
		double fromZ = Math.max(z0, -range), toZ = Math.min(z1, range);
		if (fromX < toX) {
			if (Math.abs(z0) <= range) wall(fromX, z0, toX, z0);
			if (Math.abs(z1) <= range) wall(fromX, z1, toX, z1);
		}
		if (fromZ < toZ) {
			if (Math.abs(x0) <= range) wall(x0, fromZ, x0, toZ);
			if (Math.abs(x1) <= range) wall(x1, fromZ, x1, toZ);
		}
	}

	private void wall(double fromX, double fromZ, double toX, double toZ) {
		double feet = projection.originY();
		double bottom = Math.max(0, feet - BORDER_BELOW) - feet, top = Math.min(WORLD_HEIGHT, feet + BORDER_ABOVE) - feet;
		if (!projection.isVisible(fromX, bottom, fromZ, toX, top, toZ)) return;
		world.wall(fromX, fromZ, toX, toZ, bottom, top, Colors.argb(WaypointsConfig.claimColor, Colors.GREEN), BORDER_ALPHA);
	}

	private void highlightBlock(Waypoint waypoint, float lineWidth) {
		double x = waypoint.blockX() - projection.originX(), y = waypoint.blockY() - projection.originY();
		double z = waypoint.blockZ() - projection.originZ();
		double far = 1 + HIGHLIGHT_MARGIN;
		if (projection.isVisible(x - HIGHLIGHT_MARGIN, y - HIGHLIGHT_MARGIN, z - HIGHLIGHT_MARGIN, x + far, y + far, z + far)) {
			world.blockOutline(x, y, z, waypoint.color(), lineWidth);
		}
	}

	// ------------------------------------------------------------------ HUD pass

	/** called while the HUD is rendered (GUI scaled coordinates) */
	public void renderHud() {
		if (hidden() || !projection.isCaptured()) return;
		var waypoints = markers();
		boolean hasLabels = WaypointsConfig.renderWaypointsInWorld && !waypoints.isEmpty();
		boolean hasTeam = teamMarkers.hasWork();
		if (!hasLabels && !hasTeam) return;

		minecraft.profiler.push(PROFILER_SECTION);
		var window = new Window(minecraft);
		int guiWidth = window.getWidth(), guiHeight = window.getHeight();
		GlStateManager.enableBlend();
		Gl.normalBlending();
		if (hasTeam) teamMarkers.render(hud, projection, guiWidth, guiHeight);
		if (hasLabels) {
			// furthest first, so the closest label ends up on top
			for (int i = waypoints.size() - 1; i >= 0; i--) {
				labels.render(hud, waypoints.get(i), projection, guiWidth, guiHeight);
			}
		}
		hud.flush();
		GlStateManager.color4f(1, 1, 1, 1);
		minecraft.profiler.pop();
	}
}
