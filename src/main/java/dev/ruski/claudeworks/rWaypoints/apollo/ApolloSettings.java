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

import java.util.HashMap;
import java.util.HashSet;
import java.util.Map;
import java.util.Set;

/**
 * What the server allows: the Apollo modules it switched off, and its overrides of Lunar's Waypoints mod
 * ({@code mod_setting}, see <a href="https://lunarclient.dev/apollo/developers/mods/waypoints">the options</a>).
 * <p>
 * Only restrictions are followed: a server can switch something off, but never switch on what the player switched off.
 * Everything a server does not mention is allowed.
 */
public final class ApolloSettings {
	private static final String PACKAGE = "lunarclient.apollo.configurable.v1.";
	private static final String SETTINGS = PACKAGE + "ConfigurableSettings";
	private static final String OVERRIDE = PACKAGE + "OverrideConfigurableSettingsMessage";
	private static final String MOD_SETTINGS = "mod_setting";

	private static final Set<String> disabledModules = new HashSet<>();
	private static final Map<String, Object> modSettings = new HashMap<>();

	// read every frame, so they are worked out when the settings change
	private static boolean waypointModule, teamModule, beamModule;
	private static boolean waypoints, beams, highlights, distance, deathWaypoint;

	static {
		update();
	}

	private ApolloSettings() {
	}

	/** waypoints may be shown at all, also the player's own */
	public static boolean waypointsAllowed() {
		return waypoints;
	}

	public static boolean beamsAllowed() {
		return beams;
	}

	public static boolean highlightsAllowed() {
		return highlights;
	}

	public static boolean distanceAllowed() {
		return distance;
	}

	public static boolean deathWaypointAllowed() {
		return deathWaypoint;
	}

	static boolean waypointModuleEnabled() {
		return waypointModule;
	}

	static boolean teamModuleEnabled() {
		return teamModule;
	}

	static boolean beamModuleEnabled() {
		return beamModule;
	}

	static void clear() {
		disabledModules.clear();
		modSettings.clear();
		update();
	}

	// OverrideConfigurableSettingsMessage { repeated ConfigurableSettings configurable_settings = 1; }
	static boolean handle(String type, ApolloMessage message) {
		switch (type) {
			case OVERRIDE -> message.messages(1, "configurable_settings").forEach(ApolloSettings::read);
			case SETTINGS -> read(message);
			default -> {
				return false;
			}
		}
		update();
		return true;
	}

	// ConfigurableSettings { oneof { string lunar_client_mod = 1; string apollo_module = 2; } bool enable = 3;
	//                        map<string, Value> properties = 4; }
	private static void read(ApolloMessage settings) {
		String module = settings.string(2, "apollo_module");
		if (module.isEmpty()) return;
		if (settings.bool(3, "enable")) disabledModules.remove(module);
		else disabledModules.add(module);
		if (!MOD_SETTINGS.equals(module)) return;
		settings.values(4, "properties").forEach((key, value) -> {
			// null takes the override back
			if (value == null) modSettings.remove(key);
			else modSettings.put(key, value);
		});
	}

	private static void update() {
		waypointModule = !disabledModules.contains("waypoint");
		teamModule = !disabledModules.contains("team");
		beamModule = !disabledModules.contains("beam");
		waypoints = allowed("waypoints.enabled");
		beams = allowed("waypoints.waypoint-beams");
		highlights = allowed("waypoints.highlight-waypoint-block");
		distance = allowed("waypoints.waypoint-show-distance");
		deathWaypoint = waypoints && allowed("waypoints.death-waypoint");
		ApolloWaypoints.markChanged();
	}

	private static boolean allowed(String option) {
		return disabledModules.contains(MOD_SETTINGS) || !Boolean.FALSE.equals(modSettings.get(option));
	}
}
