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

package dev.ruski.claudeworks.rWaypoints.gui

import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.painter.BitmapPainter
import androidx.compose.ui.graphics.painter.Painter
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import dev.ruski.claudeworks.rWaypoints.render.WaypointIcons
import org.polyfrost.compose.render.PolyBitmap
import org.polyfrost.compose.backend.asComposeImageBitmap

/** size of an icon in the atlas, in pixels */
private const val CELL = 32

private const val ATLAS = "/assets/rwaypoints/textures/gui/waypoint_icons.png"

private val atlas: ImageBitmap by lazy {
	val png = checkNotNull(WaypointIcons::class.java.getResourceAsStream(ATLAS)) { "$ATLAS is missing" }.use { it.readBytes() }
	checkNotNull(PolyBitmap.decode(png)) { "$ATLAS is not an image" }.asComposeImageBitmap()
}

private val painters: List<Painter> by lazy {
	WaypointIcons.IDS.indices.map { BitmapPainter(atlas, IntOffset(it % WaypointIcons.ATLAS_CELLS * CELL, it / WaypointIcons.ATLAS_CELLS * CELL), IntSize(CELL, CELL)) }
}

/** a waypoint icon for OneConfig's components; the first one if there is no such icon */
internal fun iconPainter(index: Int): Painter = painters.getOrElse(index) { painters[0] }
