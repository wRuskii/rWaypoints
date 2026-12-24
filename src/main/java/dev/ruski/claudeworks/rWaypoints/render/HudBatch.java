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

import java.util.Arrays;

import com.mojang.blaze3d.platform.GlStateManager;
import com.mojang.blaze3d.vertex.BufferBuilder;
import com.mojang.blaze3d.vertex.DefaultVertexFormat;
import com.mojang.blaze3d.vertex.Tessellator;
import net.minecraft.client.Minecraft;

/**
 * Collects the HUD elements of a frame (labels, team markers) and draws them together: one draw call for all
 * rectangles, one for all icons, then the texts. An element overlapping one that is still waiting is drawn after
 * it, so the result looks exactly as if everything was drawn one by one.
 */
final class HudBatch {
	/** values per rectangle: left, top, right, bottom */
	private static final int BOX_VALUES = 4;
	/** values per icon or text: x, y, size or scale */
	private static final int PLACE_VALUES = 3;
	/** the arrays grow when they are full */
	private static final int INITIAL_CAPACITY = 32;

	private float[] bounds = new float[INITIAL_CAPACITY * BOX_VALUES];
	private float[] rects = new float[INITIAL_CAPACITY * BOX_VALUES];
	private int[] rectColors = new int[INITIAL_CAPACITY];
	private float[] icons = new float[INITIAL_CAPACITY * PLACE_VALUES];
	private int[] iconIndexes = new int[INITIAL_CAPACITY];
	private int[] iconColors = new int[INITIAL_CAPACITY];
	private String[] texts = new String[INITIAL_CAPACITY];
	private float[] textPositions = new float[INITIAL_CAPACITY * PLACE_VALUES];
	private int[] textColors = new int[INITIAL_CAPACITY];
	private boolean[] textShadows = new boolean[INITIAL_CAPACITY];
	private int boundCount, rectCount, iconCount, textCount;

	/** origin and scale of the current element */
	private float originX, originY, scale;

	/** starts an element at x,y covering left..right, top..bottom (relative to x,y, before scaling) */
	void element(float x, float y, float scale, float left, float top, float right, float bottom) {
		originX = x;
		originY = y;
		this.scale = scale;
		float x0 = x + left * scale, y0 = y + top * scale, x1 = x + right * scale, y1 = y + bottom * scale;
		for (int i = 0; i < boundCount; i++) {
			int o = i * BOX_VALUES;
			if (x0 < bounds[o + 2] && x1 > bounds[o] && y0 < bounds[o + 3] && y1 > bounds[o + 1]) {
				flush();
				break;
			}
		}
		int o = boundCount++ * BOX_VALUES;
		if (o + BOX_VALUES > bounds.length) bounds = Arrays.copyOf(bounds, bounds.length * 2);
		bounds[o] = x0;
		bounds[o + 1] = y0;
		bounds[o + 2] = x1;
		bounds[o + 3] = y1;
	}

	void rect(float x0, float y0, float x1, float y1, int color) {
		int o = rectCount * BOX_VALUES;
		if (o + BOX_VALUES > rects.length) {
			rects = Arrays.copyOf(rects, rects.length * 2);
			rectColors = Arrays.copyOf(rectColors, rectColors.length * 2);
		}
		rects[o] = originX + x0 * scale;
		rects[o + 1] = originY + y0 * scale;
		rects[o + 2] = originX + x1 * scale;
		rects[o + 3] = originY + y1 * scale;
		rectColors[rectCount++] = color;
	}

	void icon(int index, float x, float y, float size, int color) {
		int o = iconCount * PLACE_VALUES;
		if (o + PLACE_VALUES > icons.length) {
			icons = Arrays.copyOf(icons, icons.length * 2);
			iconIndexes = Arrays.copyOf(iconIndexes, iconIndexes.length * 2);
			iconColors = Arrays.copyOf(iconColors, iconColors.length * 2);
		}
		icons[o] = originX + x * scale;
		icons[o + 1] = originY + y * scale;
		icons[o + 2] = size * scale;
		iconIndexes[iconCount] = index;
		iconColors[iconCount++] = color;
	}

	void text(String text, float x, float y, int color, boolean shadow) {
		if (textCount == texts.length) {
			int size = textCount * 2;
			texts = Arrays.copyOf(texts, size);
			textPositions = Arrays.copyOf(textPositions, size * PLACE_VALUES);
			textColors = Arrays.copyOf(textColors, size);
			textShadows = Arrays.copyOf(textShadows, size);
		}
		int o = textCount * PLACE_VALUES;
		textPositions[o] = originX + x * scale;
		textPositions[o + 1] = originY + y * scale;
		textPositions[o + 2] = scale;
		texts[textCount] = text;
		textShadows[textCount] = shadow;
		textColors[textCount++] = color;
	}

	/** draws everything collected; blending must be enabled */
	void flush() {
		drawRects();
		drawIcons();
		drawTexts();
		boundCount = rectCount = iconCount = textCount = 0;
	}

	private void drawRects() {
		if (rectCount == 0) return;
		Tessellator tessellator = Tessellator.getInstance();
		BufferBuilder buf = tessellator.getBuilder();
		GlStateManager.disableTexture();
		buf.begin(Gl.QUADS, DefaultVertexFormat.POSITION_COLOR);
		for (int i = 0; i < rectCount; i++) {
			int o = i * BOX_VALUES, c = rectColors[i];
			int r = c >> 16 & 0xFF, g = c >> 8 & 0xFF, b = c & 0xFF, a = c >>> 24;
			float x0 = rects[o], y0 = rects[o + 1], x1 = rects[o + 2], y1 = rects[o + 3];
			buf.vertex(x0, y1, 0).color(r, g, b, a).nextVertex();
			buf.vertex(x1, y1, 0).color(r, g, b, a).nextVertex();
			buf.vertex(x1, y0, 0).color(r, g, b, a).nextVertex();
			buf.vertex(x0, y0, 0).color(r, g, b, a).nextVertex();
		}
		tessellator.end();
		GlStateManager.enableTexture();
	}

	private void drawIcons() {
		if (iconCount == 0) return;
		Tessellator tessellator = Tessellator.getInstance();
		BufferBuilder buf = tessellator.getBuilder();
		WaypointIcons.bind();
		buf.begin(Gl.QUADS, DefaultVertexFormat.POSITION_TEX_COLOR);
		for (int i = 0; i < iconCount; i++) {
			int o = i * PLACE_VALUES;
			WaypointIcons.add(buf, iconIndexes[i], icons[o], icons[o + 1], icons[o + 2], iconColors[i]);
		}
		tessellator.end();
	}

	private void drawTexts() {
		var font = Minecraft.getInstance().textRenderer;
		for (int i = 0; i < textCount; i++) {
			int o = i * PLACE_VALUES;
			float x = textPositions[o], y = textPositions[o + 1], textScale = textPositions[o + 2];
			if (textScale == 1) {
				font.draw(texts[i], x, y, textColors[i], textShadows[i]);
			} else {
				GlStateManager.pushMatrix();
				GlStateManager.translatef(x, y, 0);
				GlStateManager.scalef(textScale, textScale, 1);
				font.draw(texts[i], 0, 0, textColors[i], textShadows[i]);
				GlStateManager.popMatrix();
			}
			texts[i] = null;
		}
	}
}
