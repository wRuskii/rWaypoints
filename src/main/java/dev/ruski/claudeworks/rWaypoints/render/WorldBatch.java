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
import com.mojang.blaze3d.vertex.BufferBuilder;
import com.mojang.blaze3d.vertex.DefaultVertexFormat;
import com.mojang.blaze3d.vertex.Tessellator;
import dev.ruski.claudeworks.rWaypoints.util.Colors;

/**
 * Collects the shapes of the world pass and draws them with one draw call. The GL state is only changed when there is
 * something to draw. Coordinates are relative to the camera entity's feet.
 */
final class WorldBatch {
	private static final int OPAQUE = 0xFF;
	/** keeps the outline of a block from flickering with its faces */
	private static final double OUTLINE_OFFSET = 0.002;
	/** thickness in blocks of an outline of line width 1 */
	private static final double LINE_WIDTH = 0.008;
	private static final double MIN_LINE_THICKNESS = 0.01;

	/** untextured quads with premultiplied colours; null until the first shape of the frame */
	private BufferBuilder buffer;

	private BufferBuilder buffer() {
		if (buffer == null) {
			GlStateManager.disableTexture();
			GlStateManager.disableLighting();
			GlStateManager.disableCull();
			GlStateManager.enableBlend();
			GlStateManager.depthMask(false);
			GlStateManager.disableAlphaTest();
			Gl.premultipliedBlending();
			buffer = Tessellator.getInstance().getBuilder();
			buffer.begin(Gl.QUADS, DefaultVertexFormat.POSITION_COLOR);
		}
		return buffer;
	}

	void draw() {
		if (buffer == null) return;
		buffer = null;
		Tessellator.getInstance().end();
		Gl.normalBlending();
		GlStateManager.enableAlphaTest();
		GlStateManager.depthMask(true);
		GlStateManager.enableCull();
		GlStateManager.enableTexture();
		GlStateManager.disableBlend();
		// fog is left alone: vanilla already disabled it before the "hand" section, enabling it here would fog the HUD
		GlStateManager.color4f(1, 1, 1, 1);
	}

	/** a glowing square column */
	void column(double centerX, double centerZ, double radius, double bottom, double top, int color, int alpha) {
		int glow = premultiply(color, alpha);
		double x = radius, z = radius;
		// each corner is the previous one turned by 90 degrees
		for (int side = 0; side < 4; side++) {
			double nextX = -z, nextZ = x;
			verticalQuad(centerX + x, centerZ + z, centerX + nextX, centerZ + nextZ, bottom, top, glow, 0);
			x = nextX;
			z = nextZ;
		}
	}

	/** a translucent wall between two points */
	void wall(double fromX, double fromZ, double toX, double toZ, double bottom, double top, int color, int alpha) {
		verticalQuad(fromX, fromZ, toX, toZ, bottom, top, premultiply(color, alpha), alpha);
	}

	private void verticalQuad(double fromX, double fromZ, double toX, double toZ, double bottom, double top, int color, int alpha) {
		vertex(fromX, bottom, fromZ, color, alpha);
		vertex(toX, bottom, toZ, color, alpha);
		vertex(toX, top, toZ, color, alpha);
		vertex(fromX, top, fromZ, color, alpha);
	}

	/** the outline of the block whose lowest corner is x, y, z */
	void blockOutline(double x, double y, double z, int color, float lineWidth) {
		double x0 = x - OUTLINE_OFFSET, y0 = y - OUTLINE_OFFSET, z0 = z - OUTLINE_OFFSET;
		double x1 = x + 1 + OUTLINE_OFFSET, y1 = y + 1 + OUTLINE_OFFSET, z1 = z + 1 + OUTLINE_OFFSET;
		double thickness = Math.max(MIN_LINE_THICKNESS, lineWidth * LINE_WIDTH);
		edge(x0, y0, z0, x1, y0, z0, color, thickness);
		edge(x0, y0, z1, x1, y0, z1, color, thickness);
		edge(x0, y1, z0, x1, y1, z0, color, thickness);
		edge(x0, y1, z1, x1, y1, z1, color, thickness);
		edge(x0, y0, z0, x0, y1, z0, color, thickness);
		edge(x1, y0, z0, x1, y1, z0, color, thickness);
		edge(x0, y0, z1, x0, y1, z1, color, thickness);
		edge(x1, y0, z1, x1, y1, z1, color, thickness);
		edge(x0, y0, z0, x0, y0, z1, color, thickness);
		edge(x1, y0, z0, x1, y0, z1, color, thickness);
		edge(x0, y1, z0, x0, y1, z1, color, thickness);
		edge(x1, y1, z0, x1, y1, z1, color, thickness);
	}

	/** GL line width is not exposed here, so an edge is a thin bar: two quads crossed along it */
	private void edge(double x0, double y0, double z0, double x1, double y1, double z1, int color, double thickness) {
		if (x0 == x1) bar(x0, y0, z0, x1, y1, z1, thickness, 0, 0, color);
		if (y0 == y1) bar(x0, y0, z0, x1, y1, z1, 0, thickness, 0, color);
		if (z0 == z1) bar(x0, y0, z0, x1, y1, z1, 0, 0, thickness, color);
	}

	/** a quad along the edge, reaching the offset to both sides of it */
	private void bar(double x0, double y0, double z0, double x1, double y1, double z1,
					 double offsetX, double offsetY, double offsetZ, int color) {
		vertex(x0 - offsetX, y0 - offsetY, z0 - offsetZ, color, OPAQUE);
		vertex(x1 - offsetX, y1 - offsetY, z1 - offsetZ, color, OPAQUE);
		vertex(x1 + offsetX, y1 + offsetY, z1 + offsetZ, color, OPAQUE);
		vertex(x0 + offsetX, y0 + offsetY, z0 + offsetZ, color, OPAQUE);
	}

	private void vertex(double x, double y, double z, int color, int alpha) {
		buffer().vertex(x, y, z).color(color >> 16 & 0xFF, color >> 8 & 0xFF, color & 0xFF, alpha).nextVertex();
	}

	private static int premultiply(int color, int alpha) {
		int red = premultiplyChannel(color >> 16, alpha);
		int green = premultiplyChannel(color >> 8, alpha);
		int blue = premultiplyChannel(color, alpha);
		return Colors.opaque(red << 16 | green << 8 | blue);
	}

	private static int premultiplyChannel(int channel, int alpha) {
		return ((channel & 0xFF) * alpha + 127) / 255;
	}
}
