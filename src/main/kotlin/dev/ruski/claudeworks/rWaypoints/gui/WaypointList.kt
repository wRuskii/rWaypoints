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
import androidx.compose.foundation.gestures.Orientation
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import dev.ruski.claudeworks.rWaypoints.RWaypoints
import dev.ruski.claudeworks.rWaypoints.apollo.Apollo
import dev.ruski.claudeworks.rWaypoints.apollo.ApolloWaypoints
import dev.ruski.claudeworks.rWaypoints.config.WaypointsConfig
import dev.ruski.claudeworks.rWaypoints.render.WaypointIcons
import dev.ruski.claudeworks.rWaypoints.util.ModFiles
import dev.ruski.claudeworks.rWaypoints.util.Texts
import dev.ruski.claudeworks.rWaypoints.waypoint.Waypoint
import dev.ruski.claudeworks.rWaypoints.waypoint.WaypointManager
import dev.ruski.claudeworks.rWaypoints.waypoint.WaypointStorage
import kotlinx.coroutines.delay
import net.minecraft.client.Minecraft
import org.polyfrost.design.ui.components.ConfirmDialog
import org.polyfrost.design.ui.components.ControlSize
import org.polyfrost.design.ui.components.ControlStyle
import org.polyfrost.design.ui.components.DialogTitle
import org.polyfrost.design.ui.components.EmptyState
import org.polyfrost.design.ui.components.Icon
import org.polyfrost.design.ui.components.IconButton
import org.polyfrost.design.ui.components.ModalDialog
import org.polyfrost.design.ui.components.NavItem
import org.polyfrost.design.ui.components.ScrollContainer
import org.polyfrost.design.ui.components.SearchField
import org.polyfrost.design.ui.components.Switch
import org.polyfrost.design.ui.components.TabItem
import org.polyfrost.design.ui.components.TabRow
import org.polyfrost.design.ui.components.TabStyle
import org.polyfrost.design.ui.components.Text
import org.polyfrost.design.ui.components.TextButton
import org.polyfrost.design.ui.theme.PolyTheme
import kotlin.math.roundToInt

private const val REFRESH_MILLIS = 250L

/** a server or singleplayer world with its waypoints */
private class Server(val place: ModFiles.Place, val storage: WaypointStorage, val current: Boolean)

/** @property world null: the world the player is in, or what the server sent */
private data class Tab(val title: String, val world: WorldGroup?, val fromServer: Boolean = false)

/** @property entry null: one of the player's own waypoints */
private class ListedWaypoint(val waypoint: Waypoint, val entry: ApolloWaypoints.Entry?) {
	val visible get() = if (entry == null) !waypoint.hidden() else !entry.hiddenLocally()
}

/** the server the player is in, then the others that have waypoints */
private fun loadServers(): List<Server> {
	val here = ModFiles.currentPlace()
	val others = ModFiles.places().filter { it.dir() != here.dir() }.map { place ->
		Server(place, WaypointStorage().apply { load(place.dir()) }, false)
	}
	return listOf(Server(here, RWaypoints.WAYPOINTS.storage(), true)) + others.filter { it.storage.all().isNotEmpty() }
}

/** the world the player is in, the other worlds of the server that have waypoints, and what the server sent */
private fun tabsOf(server: Server): List<Tab> = buildList {
	if (server.current) add(Tab(Apollo.currentWorld().ifEmpty { WaypointManager.currentDimension() }, null))
	val elsewhere = server.storage.all().filter { !server.current || !WaypointManager.isHere(it) }
	for (world in WorldGroup.of(elsewhere)) {
		// two worlds may only differ in the dimension
		val taken = any { it.title == world.title() }
		add(Tab(if (taken) "${world.title()} (${world.dimension()})" else world.title(), world))
	}
	if (server.current && WaypointsConfig.apolloWaypoints && ApolloWaypoints.entries().isNotEmpty()) {
		add(Tab("From the server", null, fromServer = true))
	}
}

private fun rowsOf(server: Server, tab: Tab, query: String): List<ListedWaypoint> {
	val rows = when {
		tab.fromServer -> ApolloWaypoints.entries().map { ListedWaypoint(it.shown(), it) }
		tab.world == null -> server.storage.all().filter(WaypointManager::isHere).map { ListedWaypoint(it, null) }
		else -> server.storage.all().filter { WorldGroup.of(it) == tab.world && !(server.current && WaypointManager.isHere(it)) }.map { ListedWaypoint(it, null) }
	}.filter { Texts.strip(it.waypoint.name()).contains(query.trim(), ignoreCase = true) }
	return if (tab.world == null) rows.sortedBy { distance(it.waypoint) } else rows
}

private fun distance(waypoint: Waypoint): Double {
	val p = Minecraft.getInstance().player ?: return 0.0
	return waypoint.distTo(p.x, p.y, p.z)
}

/** Every waypoint, separated by server (left) and by world (tabs). The first server and tab are where the player is. */
@Composable
fun WaypointList(onEdit: (Editing) -> Unit, onClose: () -> Unit) {
	val servers = remember { loadServers() }
	var server by remember { mutableStateOf(servers[0]) }
	var tabTitle by remember { mutableStateOf<String?>(null) }
	var query by remember { mutableStateOf("") }
	var deleting by remember { mutableStateOf<Waypoint?>(null) }
	// the waypoints are not Compose state: look at them again after a change, and now and then for what the server sends
	var refresh by remember { mutableIntStateOf(0) }
	LaunchedEffect(Unit) {
		while (true) {
			delay(REFRESH_MILLIS)
			refresh++
		}
	}

	ModalDialog(
		onDismiss = onClose,
		modifier = Modifier.height(500.dp),
		width = 800.dp,
		scrollBody = false,
		title = { ListTitle(query, { query = it }, onNew = { onEdit(Editing.newHere()) }, onClose) },
	) {
		refresh // read, so everything below is made again when it changes
		val tabs = tabsOf(server)
		val tab = tabs.find { it.title == tabTitle } ?: tabs.firstOrNull()
		Row(Modifier.weight(1f).fillMaxWidth(), Arrangement.spacedBy(16.dp)) {
			ServerColumn(servers, servers.map { it.storage.all().size }, server) {
				server = it
				tabTitle = null
			}
			Column(Modifier.weight(1f), Arrangement.spacedBy(10.dp)) {
				if (tab == null) {
					Centered { EmptyState("No waypoints left here") }
					return@Column
				}
				ScrollContainer(rememberScrollState(), orientation = Orientation.Horizontal, scrollbar = false) {
					TabRow(tabs.map { TabItem(it.title, it.title) }, tab.title, { tabTitle = it }, style = TabStyle.Underline, fill = false)
				}
				val rows = rowsOf(server, tab, query)
				if (rows.isEmpty()) {
					NoRows(searching = query.isNotBlank())
					return@Column
				}
				val scroll = remember(server, tab.title) { LazyListState() }
				ScrollContainer(scroll, Modifier.weight(1f).fillMaxWidth(), reserveGutter = true) {
					LazyColumn(Modifier.fillMaxSize(), scroll, verticalArrangement = Arrangement.spacedBy(6.dp)) {
						items(rows) { row ->
							WaypointRow(
								row,
								showDistance = tab.world == null,
								onClick = { onEdit(editingOf(row, server)) },
								onVisible = {
									setVisible(row, server.storage, it)
									refresh++
								},
								onDelete = { deleting = row.waypoint },
							)
						}
					}
				}
			}
		}
	}

	deleting?.let { waypoint ->
		DeleteDialog(waypoint, onDismiss = { deleting = null }) {
			server.storage.remove(waypoint)
			deleting = null
			refresh++
		}
	}
}

private fun editingOf(row: ListedWaypoint, server: Server): Editing {
	if (row.entry != null) return Editing.FromServer(row.entry)
	return Editing.Own(row.waypoint, "${server.place.name()} · ${WorldGroup.of(row.waypoint).title()}", server.storage)
}

private fun setVisible(row: ListedWaypoint, storage: WaypointStorage, visible: Boolean) {
	val w = row.waypoint
	if (row.entry != null) ApolloWaypoints.change(row.entry, w.name(), w.opaqueColor(), w.display(), !visible)
	else storage.replace(w, w.withHidden(!visible))
}

@Composable
private fun ListTitle(query: String, onQuery: (String) -> Unit, onNew: () -> Unit, onClose: () -> Unit) {
	Row(Modifier.fillMaxWidth(), Arrangement.spacedBy(8.dp), Alignment.CenterVertically) {
		DialogTitle("Waypoints", Modifier.weight(1f))
		SearchField(query, onQuery, Modifier.width(220.dp), placeholder = "Search", size = ControlSize.Regular)
		TextButton("New", "plus", onNew, style = ControlStyle.Primary)
		IconButton("settings", "Options", WaypointsConfig::openOptions)
		IconButton("close", "Close", onClose)
	}
}

@Composable
private fun NoRows(searching: Boolean) = Centered {
	if (searching) EmptyState("Nothing found", icon = "search")
	else EmptyState("No waypoints in this world yet", text = "Use New to mark where you are.")
}

@Composable
private fun DeleteDialog(waypoint: Waypoint, onDismiss: () -> Unit, onConfirm: () -> Unit) = ConfirmDialog(
	title = "Delete waypoint",
	text = "${Texts.strip(waypoint.name())} will be deleted. This cannot be undone.",
	confirmLabel = "Delete",
	onConfirm = onConfirm,
	onDismiss = onDismiss,
	danger = true,
	icon = "trash",
)

@Composable
private fun Centered(content: @Composable () -> Unit) = Box(Modifier.fillMaxSize(), Alignment.Center) { content() }

/** @param counts how many waypoints each server has */
@Composable
private fun ServerColumn(servers: List<Server>, counts: List<Int>, selected: Server, onSelect: (Server) -> Unit) {
	val theme = PolyTheme.current
	ScrollContainer(rememberScrollState(), Modifier.width(190.dp)) {
		Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
			servers.forEachIndexed { index, server ->
				NavItem(server === selected, server.place.name(), { onSelect(server) }, Modifier.fillMaxWidth(), trailing = {
					Spacer(Modifier.weight(1f))
					// a dot: the player is here
					if (server.current) Box(Modifier.padding(end = 6.dp).size(6.dp).background(theme.success, theme.circleShape))
					Text(counts[index].toString(), color = theme.mutedText, style = theme.typography.small)
				})
			}
		}
	}
}

@Composable
private fun WaypointRow(row: ListedWaypoint, showDistance: Boolean, onClick: () -> Unit, onVisible: (Boolean) -> Unit, onDelete: () -> Unit) {
	val theme = PolyTheme.current
	val waypoint = row.waypoint
	Row(
		Modifier.fillMaxWidth().clip(theme.shapes.medium).background(theme.componentBackground)
			.border(1.dp, theme.borderColor, theme.shapes.medium).clickable(onClick = onClick)
			.padding(PaddingValues(horizontal = 12.dp, vertical = 8.dp)),
		Arrangement.spacedBy(12.dp),
		Alignment.CenterVertically,
	) {
		Icon(iconPainter(WaypointIcons.indexOf(waypoint.display())), null, Modifier.size(20.dp), if (row.visible) Color(waypoint.opaqueColor()) else theme.mutedText)
		Column(Modifier.weight(1f)) {
			Text(Texts.strip(waypoint.name()), color = if (row.visible) theme.textColor else theme.mutedText, maxLines = 1, overflow = TextOverflow.Ellipsis)
			val position = "${waypoint.blockX()}, ${waypoint.blockY()}, ${waypoint.blockZ()}"
			Text(
				if (showDistance) "${distance(waypoint).roundToInt()} m · $position" else position,
				color = theme.textColorSecondary, style = theme.typography.small, maxLines = 1,
			)
		}
		Switch(row.visible, onVisible, label = "Show", stateLabel = false)
		if (row.entry == null) IconButton("trash", "Delete", onDelete, danger = true, size = ControlSize.Compact)
	}
}
