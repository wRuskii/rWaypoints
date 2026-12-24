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

import java.lang.reflect.Type;
import java.nio.file.Path;
import java.util.HashMap;
import java.util.Map;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import com.google.gson.reflect.TypeToken;
import dev.ruski.claudeworks.rWaypoints.util.JsonFiles;
import dev.ruski.claudeworks.rWaypoints.util.ModFiles;
import net.minecraft.client.Minecraft;

/**
 * Local changes to waypoints sent by the server (Apollo). The server keeps re-sending its waypoints, so the
 * changes are stored apart, per server address and waypoint name, and applied on top of what the server sends.
 */
public final class ServerWaypointOverrides {

	/** null fields keep the server value (a plain class: the Gson of 1.8.9 cannot read records) */
	public static final class Override {
		public String name;
		public Integer color;
		public String display;
		public boolean hidden;

		public Override() {
		}

		public Override(String name, Integer color, String display, boolean hidden) {
			this.name = name;
			this.color = color;
			this.display = display;
			this.hidden = hidden;
		}

		public boolean isEmpty() {
			return name == null && color == null && display == null && !hidden;
		}
	}

	private static final Path FILE = ModFiles.STORAGE_DIR.resolve("server_waypoints.json");
	private static final Gson GSON = new GsonBuilder().setPrettyPrinting().create();
	private static final Type TYPE = new TypeToken<Map<String, Override>>() {
	}.getType();
	/** between the address of the server and the name of the waypoint in the keys */
	private static final char SEPARATOR = '|';
	private static Map<String, Override> overrides;
	private static int version;

	private ServerWaypointOverrides() {
	}

	private static Map<String, Override> map() {
		if (overrides == null) {
			overrides = new HashMap<>();
			Map<String, Override> loaded = JsonFiles.read(FILE, GSON, TYPE);
			// earlier versions used the address exactly as it was typed
			if (loaded != null) loaded.forEach((key, override) -> overrides.putIfAbsent(normalizeKey(key), override));
		}
		return overrides;
	}

	private static String key(String waypointName) {
		var server = Minecraft.getInstance().getCurrentServerEntry();
		String address = server == null || server.address == null ? "singleplayer" : ModFiles.normalize(server.address);
		return address + SEPARATOR + waypointName;
	}

	private static String normalizeKey(String key) {
		int separator = key.indexOf(SEPARATOR);
		return separator < 0 ? key : ModFiles.normalize(key.substring(0, separator)) + key.substring(separator);
	}

	public static Override get(String waypointName) {
		return map().get(key(waypointName));
	}

	public static void set(String waypointName, Override override) {
		if (override == null || override.isEmpty()) {
			map().remove(key(waypointName));
		} else {
			map().put(key(waypointName), override);
		}
		version++;
		save();
	}

	public static int version() {
		return version;
	}

	private static void save() {
		JsonFiles.write(FILE, GSON, map(), TYPE);
	}
}
