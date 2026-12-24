/*
 * Copyright © 2025 moehreag <moehreag@gmail.com> & Contributors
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

import java.nio.ByteBuffer;
import java.nio.ByteOrder;
import java.nio.FloatBuffer;

import com.mojang.blaze3d.platform.GlStateManager;
import net.minecraft.client.render.Camera;
import net.minecraft.entity.Entity;
import net.minecraft.util.math.Vec3d;
import org.joml.FrustumIntersection;
import org.joml.Matrix4f;
import org.joml.Vector4f;

/**
 * The camera of the last rendered world frame. HUD elements are projected with exactly the matrices the world was
 * drawn with (view bobbing, hurt cam, FOV changes, third person, ...), so they stay glued to the world while moving.
 * Screens that draw the HUD themselves (OneClient's HUD editor, ...) pass another partial tick to the HUD; reusing
 * the world's camera keeps labels from shaking there too.
 */
final class Projection {
	private static final int MATRIX_BYTES = 16 * Float.BYTES;
	/** points this far off the screen (in half screens) are still drawn, what is there may reach into it */
	private static final float SCREEN_EDGE = 1.1f;

	private final Matrix4f viewProjection = new Matrix4f();
	private final Matrix4f modelView = new Matrix4f();
	private final FloatBuffer buffer = ByteBuffer.allocateDirect(MATRIX_BYTES).order(ByteOrder.nativeOrder()).asFloatBuffer();
	private final FrustumIntersection frustum = new FrustumIntersection();
	private final Vector4f tmp = new Vector4f();
	private final float[] screen = new float[2];

	private boolean captured;
	private float tickDelta;
	private Vec3d cameraPos;
	/** world origin of the captured matrices: interpolated feet position of the camera entity */
	private double originX, originY, originZ;

	/** called during the world pass, while the camera transform is active */
	void capture(Entity camera, float tickDelta) {
		this.tickDelta = tickDelta;
		cameraPos = Camera.getPos(camera, tickDelta);
		originX = interpolate(camera.prevTickX, camera.x, tickDelta);
		originY = interpolate(camera.prevTickY, camera.y, tickDelta);
		originZ = interpolate(camera.prevTickZ, camera.z, tickDelta);
		buffer.clear();
		GlStateManager.getFloat(Gl.MODELVIEW_MATRIX, buffer);
		modelView.set(buffer);
		buffer.clear();
		GlStateManager.getFloat(Gl.PROJECTION_MATRIX, buffer);
		viewProjection.set(buffer).mul(modelView);
		frustum.set(viewProjection, false);
		captured = true;
	}

	/** where something is between two ticks */
	static double interpolate(double previous, double current, float tickDelta) {
		return previous + (current - previous) * tickDelta;
	}

	void reset() {
		captured = false;
	}

	boolean isCaptured() {
		return captured;
	}

	float tickDelta() {
		return tickDelta;
	}

	Vec3d cameraPos() {
		return cameraPos;
	}

	double originX() {
		return originX;
	}

	double originY() {
		return originY;
	}

	double originZ() {
		return originZ;
	}

	/** @return whether a box may be on screen; coordinates relative to the origin */
	boolean isVisible(double minX, double minY, double minZ, double maxX, double maxY, double maxZ) {
		return frustum.testAab((float) minX, (float) minY, (float) minZ, (float) maxX, (float) maxY, (float) maxZ);
	}

	/**
	 * @param width  width of what is drawn there (keeps it fully on screen near the edges), GUI units
	 * @param height its height
	 * @return the GUI position of the world point (an array reused by the next call), or null when it is not on screen
	 */
	float[] toScreen(double x, double y, double z, float width, float height, int guiWidth, int guiHeight) {
		tmp.set((float) (x - originX), (float) (y - originY), (float) (z - originZ), 1).mul(viewProjection);
		if (tmp.w <= 0) return null;
		float px = tmp.x / tmp.w, py = tmp.y / tmp.w;
		if (Math.abs(px) > SCREEN_EDGE || Math.abs(py) > SCREEN_EDGE) return null;
		screen[0] = 0.5f * (guiWidth * (px + 1) - width * px);
		screen[1] = guiHeight * (0.5f - py / 2) + (height * py) / 2f;
		return screen;
	}
}
