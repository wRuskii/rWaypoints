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

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.text.TextRange
import androidx.compose.ui.text.input.TextFieldValue
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import dev.ruski.claudeworks.rWaypoints.RWaypoints
import dev.ruski.claudeworks.rWaypoints.apollo.Apollo
import dev.ruski.claudeworks.rWaypoints.apollo.ApolloWaypoints
import dev.ruski.claudeworks.rWaypoints.apollo.ServerWaypointOverrides
import dev.ruski.claudeworks.rWaypoints.render.WaypointIcons
import dev.ruski.claudeworks.rWaypoints.util.Colors
import dev.ruski.claudeworks.rWaypoints.util.ModFiles
import dev.ruski.claudeworks.rWaypoints.waypoint.Waypoint
import dev.ruski.claudeworks.rWaypoints.waypoint.WaypointManager
import dev.ruski.claudeworks.rWaypoints.waypoint.WaypointStorage
import net.minecraft.client.Minecraft
import org.polyfrost.design.ui.components.ArmedConfirmButton
import org.polyfrost.design.ui.components.ColorSwatchButton
import org.polyfrost.design.ui.components.ControlSize
import org.polyfrost.design.ui.components.ControlStyle
import org.polyfrost.design.ui.components.DialogDefaults
import org.polyfrost.design.ui.components.DialogTitle
import org.polyfrost.design.ui.components.IconButton
import org.polyfrost.design.ui.components.ModalDialog
import org.polyfrost.design.ui.components.Text
import org.polyfrost.design.ui.components.TextButton
import org.polyfrost.design.ui.components.TextField
import org.polyfrost.design.ui.theme.PolyTheme
import kotlin.math.floor

/** What the editor works on. */
sealed interface Editing {
	/** the waypoint as it is; for a new one, where it will be */
	val waypoint: Waypoint

	/** server and world, shown next to the title */
	val place: String

	class New(override val waypoint: Waypoint, override val place: String, val storage: WaypointStorage) : Editing

	class Own(override val waypoint: Waypoint, override val place: String, val storage: WaypointStorage) : Editing

	class FromServer(val entry: ApolloWaypoints.Entry) : Editing {
		override val waypoint: Waypoint = entry.shown()
		override val place get() = "Sent by the server"
	}

	companion object {
		/** the look of the last created waypoint is offered for the next one */
		internal var lastColor = Colors.GREEN
		internal var lastIcon = 0

		fun newHere(): Editing {
			val (x, y, z) = playerBlock()
			val here = Waypoint.atBlock(WaypointManager.currentDimension(), Apollo.currentWorld(), x, y, z, lastColor,
				"Waypoint", WaypointIcons.display(lastIcon))
			return New(here, "${ModFiles.currentPlace().name()} · ${WorldGroup.of(here).title()}", RWaypoints.WAYPOINTS.storage())
		}
	}
}

private val COLORS = intArrayOf(
	0xFFFF5555.toInt(), 0xFFFFAA00.toInt(), 0xFFFFFF55.toInt(), Colors.GREEN, 0xFF00AA00.toInt(), 0xFF55FFFF.toInt(),
	0xFF2C6BED.toInt(), 0xFF5555FF.toInt(), 0xFFAA00AA.toInt(), 0xFFFF55FF.toInt(), Colors.WHITE, 0xFFAAAAAA.toInt(),
)

/** the key that opened the editor must not be typed into the name */
private const val IGNORE_TYPING_MILLIS = 120
private const val MAX_NAME_LENGTH = 64

/** always fits in an Int */
private const val MAX_COORDINATE_LENGTH = 9

private fun playerBlock(): Triple<Int, Int, Int> {
	val p = Minecraft.getInstance().player
	return Triple(floor(p.x).toInt(), floor(p.y).toInt(), floor(p.z).toInt())
}

/** what is typed and chosen in the editor, and what saving it does */
private class EditorState(val editing: Editing) {
	private val original = editing.waypoint
	private val opened = System.currentTimeMillis()

	var name by mutableStateOf(TextFieldValue(original.name(), TextRange(0, original.name().length)))
		private set
	var color by mutableIntStateOf(original.opaqueColor())
	var icon by mutableIntStateOf(WaypointIcons.indexOf(original.display()))
	var x by mutableStateOf(original.blockX().toString())
	var y by mutableStateOf(original.blockY().toString())
	var z by mutableStateOf(original.blockZ().toString())

	val valid get() = name.text.isNotBlank() && listOf(x, y, z).all { it.toIntOrNull() != null }

	/** the position of a server waypoint is the server's */
	val canMove get() = editing !is Editing.FromServer

	/** only in the world of the waypoint; another server may have a world with the same name */
	val canMoveHere
		get() = editing is Editing.Own && editing.storage === RWaypoints.WAYPOINTS.storage() && WaypointManager.isHere(original)

	fun type(value: TextFieldValue) {
		if (value.text == name.text || System.currentTimeMillis() - opened > IGNORE_TYPING_MILLIS) name = value
	}

	fun moveHere() {
		val (blockX, blockY, blockZ) = playerBlock()
		x = blockX.toString()
		y = blockY.toString()
		z = blockZ.toString()
	}

	fun save() {
		// a waypoint of an old version may have a text instead of an icon; it keeps it until an icon is chosen
		val display = if (icon < 0) original.display() else WaypointIcons.display(icon)
		val newName = name.text.trim()
		when (editing) {
			is Editing.New -> {
				editing.storage.add(edited(newName, display))
				Editing.lastColor = color
				Editing.lastIcon = icon.coerceAtLeast(0)
			}
			is Editing.Own -> editing.storage.replace(original, edited(newName, display))
			is Editing.FromServer -> ApolloWaypoints.change(editing.entry, newName, color, display, editing.entry.hiddenLocally())
		}
	}

	private fun edited(name: String, display: String): Waypoint {
		val (newX, newY, newZ) = listOf(x, y, z).map(String::toInt)
		val moved = newX != original.blockX() || newY != original.blockY() || newZ != original.blockZ()
		if (!moved) return original.withLook(color, name, display)
		return Waypoint.atBlock(original.dimension(), original.world(), newX, newY, newZ, color, name, display).withHidden(original.hidden())
	}
}

/** Creates or edits a waypoint: a name, a color, an icon and a position. */
@Composable
fun WaypointEditor(editing: Editing, onClose: () -> Unit) {
	val state = remember(editing) { EditorState(editing) }
	val save = {
		if (state.valid) {
			state.save()
			onClose()
		}
	}
	ModalDialog(
		onDismiss = onClose,
		width = 500.dp,
		dismissOnScrim = false,
		spacing = 14.dp,
		title = { EditorTitle(editing) },
		buttons = {
			UndoButton(editing, onClose)
			Spacer(Modifier.weight(1f))
			TextButton(DialogDefaults.cancelLabel, onClose)
			TextButton(if (editing is Editing.New) "Create" else DialogDefaults.saveLabel, save, style = ControlStyle.Primary, enabled = state.valid)
		},
	) {
		NameField(state, save)
		ColorPicker(state)
		IconPicker(state)
		PositionFields(state, save)
	}
}

@Composable
private fun EditorTitle(editing: Editing) {
	val theme = PolyTheme.current
	Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
		DialogTitle(if (editing is Editing.New) "New waypoint" else "Edit waypoint")
		Text(editing.place, color = theme.textColorSecondary, style = theme.typography.small, maxLines = 1, overflow = TextOverflow.Ellipsis)
	}
}

/** deletes the player's own waypoint, or takes back their changes to one of the server */
@Composable
private fun UndoButton(editing: Editing, onClose: () -> Unit) {
	when (editing) {
		is Editing.New -> Unit
		is Editing.Own -> ArmedConfirmButton("Delete", "trash", onConfirm = {
			editing.storage.remove(editing.waypoint)
			onClose()
		})
		is Editing.FromServer -> TextButton("Undo my changes", "undo", onClick = {
			ServerWaypointOverrides.set(editing.entry.serverName(), null)
			onClose()
		})
	}
}

@Composable
private fun NameField(state: EditorState, onSubmit: () -> Unit) {
	val focus = remember { FocusRequester() }
	LaunchedEffect(state) {
		withFrameNanos { }
		focus.requestFocus()
	}
	Labeled("Name") {
		TextField(
			state.name, state::type, Modifier.fillMaxWidth(),
			placeholder = "Name",
			invalid = state.name.text.isBlank(),
			label = "Name",
			maxLength = MAX_NAME_LENGTH,
			focusRequester = focus,
			onSubmit = onSubmit,
		)
	}
}

@Composable
private fun ColorPicker(state: EditorState) {
	Labeled("Color") {
		Row(Modifier.fillMaxWidth(), Arrangement.SpaceBetween, Alignment.CenterVertically) {
			Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
				for (color in COLORS) Swatch(Color(color), color == state.color) { state.color = color }
			}
			// any other color, with OneConfig's color picker
			ColorSwatchButton(Color(state.color), { state.color = it.copy(alpha = 1f).toArgb() }, label = "Custom", hasAlpha = false)
		}
	}
}

@Composable
private fun IconPicker(state: EditorState) {
	Labeled("Icon") {
		Row(Modifier.fillMaxWidth(), Arrangement.SpaceBetween) {
			WaypointIcons.IDS.forEachIndexed { index, id ->
				val selected = index == state.icon
				IconButton(
					iconPainter(index), id.replaceFirstChar(Char::uppercase), { state.icon = index },
					size = ControlSize.Compact, selected = selected,
					tint = if (selected) Color(state.color) else PolyTheme.current.textColorSecondary,
				)
			}
		}
	}
}

@Composable
private fun PositionFields(state: EditorState, onSubmit: () -> Unit) {
	Labeled("Position", trailing = {
		if (state.canMoveHere) TextButton("Move it here", state::moveHere, style = ControlStyle.Ghost, size = ControlSize.Compact)
	}) {
		Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
			Coordinate("X", state.x, state.canMove, Modifier.weight(1f), onSubmit) { state.x = it }
			Coordinate("Y", state.y, state.canMove, Modifier.weight(1f), onSubmit) { state.y = it }
			Coordinate("Z", state.z, state.canMove, Modifier.weight(1f), onSubmit) { state.z = it }
		}
	}
}

@Composable
private fun Labeled(label: String, trailing: @Composable () -> Unit = {}, content: @Composable () -> Unit) {
	Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
		Row(Modifier.fillMaxWidth(), Arrangement.SpaceBetween, Alignment.CenterVertically) {
			Text(label, color = PolyTheme.current.textColorSecondary, style = PolyTheme.typography.small)
			trailing()
		}
		content()
	}
}

@Composable
private fun Coordinate(axis: String, value: String, enabled: Boolean, modifier: Modifier, onSubmit: () -> Unit, onChange: (String) -> Unit) {
	TextField(
		value, onChange, modifier,
		enabled = enabled,
		invalid = value.toIntOrNull() == null,
		label = axis,
		leading = { Text(axis, color = PolyTheme.current.mutedText) },
		maxLength = MAX_COORDINATE_LENGTH,
		onSubmit = onSubmit,
	)
}

@Composable
private fun Swatch(color: Color, selected: Boolean, onClick: () -> Unit) {
	val theme = PolyTheme.current
	Box(
		Modifier.size(22.dp).clip(theme.shapes.small).background(color)
			.border(if (selected) 2.dp else 1.dp, if (selected) theme.textColor else theme.borderColor, theme.shapes.small)
			.clickable(onClick = onClick),
	)
}
