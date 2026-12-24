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

package dev.ruski.claudeworks.rWaypoints.apollo;

import java.util.ArrayList;
import java.util.IdentityHashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

import dev.ruski.claudeworks.rWaypoints.util.Colors;
import dev.ruski.claudeworks.rWaypoints.util.Texts;
import dev.ruski.claudeworks.rWaypoints.waypoint.Waypoint;

/**
 * Waypoints sent by the server through Apollo's waypoint module (KoTH, objectives, ...), with the player's local
 * changes to them ({@link ServerWaypointOverrides}) applied on top.
 */
public final class ApolloWaypoints {
	private static final String PACKAGE = "lunarclient.apollo.waypoint.v1.";
	private static final String DISPLAY = PACKAGE + "DisplayWaypointMessage";
	private static final String REMOVE = PACKAGE + "RemoveWaypointMessage";
	private static final String RESET = PACKAGE + "ResetWaypointsMessage";
	private static final String SHOW = PACKAGE + "ShowWaypointMessage";
	private static final String HIDE = PACKAGE + "HideWaypointMessage";

	/**
	 * How the server wants a waypoint drawn.
	 *
	 * @param lineWidth of the block outline; 0: not chosen by the server
	 * @param label     null: not chosen by the server, the player's options decide
	 */
	public record Style(boolean beam, boolean highlightBlock, float lineWidth, LabelStyle label) {
	}

	/** a server waypoint as it was sent and as the player sees it (local changes applied) */
	public record Entry(String serverName, Waypoint sent, Waypoint shown, boolean hiddenLocally) {
	}

	private record ServerWaypoint(String name, String world, Waypoint waypoint, boolean hidden, Style style) {
		ServerWaypoint withHidden(boolean hidden) {
			return new ServerWaypoint(name, world, waypoint, hidden, style);
		}
	}

	private static final Map<String, ServerWaypoint> waypoints = new LinkedHashMap<>();
	/** waypoints as sent -> style (identity: two server waypoints may look the same) */
	private static final Map<Waypoint, Style> styles = new IdentityHashMap<>();
	/** waypoints shown with local changes -> server name; rebuilt with the entry cache */
	private static final Map<Waypoint, String> changedByPlayer = new IdentityHashMap<>();
	private static int version;

	private static List<Entry> entryCache = List.of();
	/** also invalidated by a world change: {@link Apollo} bumps the version then */
	private static int entryCacheVersion = Integer.MIN_VALUE;

	private ApolloWaypoints() {
	}

	/** changes whenever the server waypoints or the player's changes to them change */
	public static int version() {
		return version * 31 + ServerWaypointOverrides.version();
	}

	/** without the player's changes, which need a running game */
	static int rawVersion() {
		return version;
	}

	/** keeps the player's changes to a server waypoint; only what differs from what the server sent is stored */
	public static void change(Entry entry, String name, int color, String display, boolean hidden) {
		Waypoint sent = entry.sent();
		ServerWaypointOverrides.set(entry.serverName(), new ServerWaypointOverrides.Override(
			name.equals(sent.name()) ? null : name,
			color == sent.opaqueColor() ? null : color,
			display.equals(sent.display()) ? null : display,
			hidden));
	}

	static void markChanged() {
		version++;
	}

	static void clear() {
		waypoints.clear();
		styles.clear();
		version++;
	}

	/** @return the server provided style, or null for the player's own waypoints */
	public static Style styleOf(Waypoint waypoint) {
		Style style = styles.get(waypoint);
		if (style == null && !changedByPlayer.isEmpty()) {
			String name = changedByPlayer.get(waypoint);
			ServerWaypoint server = name == null ? null : waypoints.get(name);
			if (server != null) style = server.style();
		}
		return style;
	}

	/** @return every server waypoint of the current world, also the ones hidden by the player (not by the server) */
	public static List<Entry> entries() {
		if (entryCacheVersion == version()) return entryCache;
		changedByPlayer.clear();
		List<Entry> list = new ArrayList<>(waypoints.size());
		for (ServerWaypoint w : waypoints.values()) {
			if (w.hidden() || !Apollo.isCurrentWorld(w.world())) continue;
			ServerWaypointOverrides.Override o = ServerWaypointOverrides.get(w.name());
			Waypoint shown = w.waypoint();
			if (o != null && (o.name != null || o.color != null || o.display != null)) {
				shown = shown.withLook(o.color != null ? Colors.opaque(o.color) : shown.color(),
					o.name != null && !o.name.isBlank() ? o.name : shown.name(),
					o.display != null ? o.display : shown.display());
				changedByPlayer.put(shown, w.name());
			}
			list.add(new Entry(w.name(), w.waypoint(), shown, o != null && o.hidden));
		}
		entryCache = List.copyOf(list);
		entryCacheVersion = version();
		return entryCache;
	}

	/** @return the server waypoints shown in the current world */
	public static List<Waypoint> visibleWaypoints() {
		if (waypoints.isEmpty() || !ApolloSettings.waypointModuleEnabled()) return List.of();
		List<Waypoint> list = new ArrayList<>();
		for (Entry e : entries()) {
			if (!e.hiddenLocally()) list.add(e.shown());
		}
		return list;
	}

	// ---- messages ----

	static boolean handle(String type, ApolloMessage message) {
		switch (type) {
			case DISPLAY -> readDisplay(message);
			case REMOVE -> remove(message.string(1, "name"));
			case RESET -> clear();
			case SHOW -> setHidden(message.string(1, "name"), false);
			case HIDE -> setHidden(message.string(1, "name"), true);
			default -> {
				return false;
			}
		}
		return true;
	}

	// DisplayWaypointMessage { string name = 1; BlockLocation location = 2; Color color = 3; bool prevent_removal = 4;
	//                          bool hidden = 5; bool show_beam = 6; bool highlight_block = 7;
	//                          float highlight_block_line_width = 8; WaypointTextStyle style = 9; }
	// prevent_removal is not needed: server waypoints can only be hidden, which Lunar always allows
	private static void readDisplay(ApolloMessage m) {
		ApolloLocation at = m.blockLocation(2, "location");
		if (at == null) at = new ApolloLocation("", 0, 0, 0);
		LabelStyle label = m.has(9, "style") ? LabelStyle.read(m.message(9, "style")) : null;
		Style style = new Style(m.bool(6, "show_beam"), m.bool(7, "highlight_block"),
			m.float32(8, "highlight_block_line_width"), label);
		display(m.string(1, "name"), at.world(), (int) at.x(), (int) at.y(), (int) at.z(),
			m.color(3, "color", Colors.WHITE), m.bool(5, "hidden"), style);
	}

	private static void display(String name, String world, int x, int y, int z, int argb, boolean hidden, Style style) {
		if (name.isEmpty()) return;
		String plain = Texts.strip(name).trim();
		String display = plain.isEmpty() ? "?" : plain.substring(0, plain.offsetByCodePoints(0, 1)).toUpperCase(Locale.ROOT);
		// the dimension of server waypoints is not used: Apollo's world name decides where they are shown
		Waypoint waypoint = Waypoint.atBlock("apollo", world, x, y, z, argb, name, display);
		ServerWaypoint received = new ServerWaypoint(name, world, waypoint, hidden, style);
		// servers keep re-sending their waypoints: without a change there is nothing to update
		if (received.equals(waypoints.get(name))) return;
		forget(waypoints.put(name, received));
		styles.put(waypoint, style);
		version++;
	}

	private static void remove(String name) {
		ServerWaypoint old = waypoints.remove(name);
		if (old != null) {
			forget(old);
			version++;
		}
	}

	private static void forget(ServerWaypoint old) {
		if (old == null) return;
		styles.remove(old.waypoint());
	}

	private static void setHidden(String name, boolean hidden) {
		ServerWaypoint w = waypoints.get(name);
		if (w != null && w.hidden() != hidden) {
			waypoints.put(name, w.withHidden(hidden));
			version++;
		}
	}
}
