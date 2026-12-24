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

import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import net.minecraft.client.Minecraft
import org.polyfrost.oneconfig.api.ui.v1.OneConfigUI
import org.polyfrost.oneconfig.api.ui.v1.platform.OneConfigComposeScreen
import org.polyfrost.oneconfig.api.ui.v1.platform.OneConfigScreens

/**
 * The windows of the mod, made of OneConfig's own dialogs so they follow the player's theme: the list of waypoints and,
 * on top of it or alone, the editor.
 */
class WaypointScreen private constructor(private val list: Boolean, editing: Editing?) : OneConfigComposeScreen() {
	private var editing by mutableStateOf(editing)

	@Composable
	override fun Content() {
		if (list) WaypointList(onEdit = { editing = it }, onClose = ::dismiss)
		editing?.let { WaypointEditor(it, onClose = ::closeEditor) }
	}

	private fun closeEditor() {
		if (list) editing = null else dismiss()
	}

	companion object {
		/** opens the list (keybind, button) */
		@JvmStatic
		fun openList() = open(true) { null }

		/** opens the editor for a new waypoint where the player is (keybind, button) */
		@JvmStatic
		fun create() = open(false) { Editing.newHere() }

		/** only in a world, with nothing open but the OneConfig menu */
		private fun open(list: Boolean, editing: () -> Editing?) {
			val mc = Minecraft.getInstance()
			if (mc.world == null || mc.player == null) return
			if (mc.screen != null && !OneConfigUI.isOneConfigScreen(mc.screen)) return
			OneConfigScreens.display(WaypointScreen(list, editing()))
		}
	}
}
