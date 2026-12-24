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

package dev.ruski.claudeworks.rWaypoints.waypoint;

import java.io.IOException;
import java.lang.reflect.Type;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Locale;
import java.util.function.Predicate;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import com.google.gson.TypeAdapter;
import com.google.gson.reflect.TypeToken;
import com.google.gson.stream.JsonReader;
import com.google.gson.stream.JsonToken;
import com.google.gson.stream.JsonWriter;
import dev.ruski.claudeworks.rWaypoints.util.Colors;
import dev.ruski.claudeworks.rWaypoints.util.JsonFiles;
import lombok.extern.slf4j.Slf4j;

/**
 * The player's own waypoints of one server / singleplayer world, saved as {@code waypoints.json} in its storage folder.
 * Every change is saved right away.
 */
@Slf4j
public class WaypointStorage {
	private static final Gson GSON = new GsonBuilder().setPrettyPrinting()
		.registerTypeAdapter(Waypoint.class, new WaypointAdapter()).create();
	private static final Type TYPE = new TypeToken<List<Waypoint>>() {
	}.getType();

	private final List<Waypoint> waypoints = new ArrayList<>();
	private final List<Waypoint> view = Collections.unmodifiableList(waypoints);
	private Path file;
	/** incremented on every change, so callers can cache derived data */
	private int version;

	public List<Waypoint> all() {
		return view;
	}

	public int version() {
		return version;
	}

	/** @param dir the folder of the server / world, see {@code ModFiles} */
	public void load(Path dir) {
		file = dir.resolve("waypoints.json");
		waypoints.clear();
		version++;
		List<Waypoint> loaded = JsonFiles.read(file, GSON, TYPE);
		if (loaded != null) waypoints.addAll(loaded);
		log.info("Loaded {} waypoints", waypoints.size());
	}

	public void add(Waypoint waypoint) {
		waypoints.add(waypoint);
		changed();
	}

	public void replace(Waypoint old, Waypoint replacement) {
		int index = waypoints.indexOf(old);
		if (index < 0) return;
		waypoints.set(index, replacement);
		changed();
	}

	public void remove(Waypoint waypoint) {
		if (waypoints.remove(waypoint)) changed();
	}

	public void removeIf(Predicate<Waypoint> filter) {
		if (waypoints.removeIf(filter)) changed();
	}

	private void changed() {
		version++;
		save();
	}

	private void save() {
		if (file != null) JsonFiles.write(file, GSON, waypoints, TYPE);
	}

	/** Colours are written as {@code #AARRGGBB} */
	private static final class WaypointAdapter extends TypeAdapter<Waypoint> {
		@Override
		public void write(JsonWriter out, Waypoint value) throws IOException {
			if (value == null) {
				out.nullValue();
				return;
			}
			out.beginObject();
			out.name("dimension").value(value.dimension());
			if (!value.world().isEmpty()) out.name("world").value(value.world());
			out.name("x").value(value.x());
			out.name("y").value(value.y());
			out.name("z").value(value.z());
			out.name("color").value(String.format(Locale.ROOT, "#%08X", value.color()));
			out.name("name").value(value.name());
			out.name("display").value(value.display());
			if (value.hidden()) out.name("hidden").value(true);
			out.endObject();
		}

		@Override
		public Waypoint read(JsonReader in) throws IOException {
			double x = 0, y = 0, z = 0;
			int color = Colors.WHITE;
			String dimension = "", world = "", name = "", display = "";
			boolean hidden = false;
			in.beginObject();
			while (in.peek() != JsonToken.END_OBJECT) {
				switch (in.nextName()) {
					case "dimension" -> dimension = in.nextString();
					case "world" -> world = in.nextString();
					case "x" -> x = in.nextDouble();
					case "y" -> y = in.nextDouble();
					case "z" -> z = in.nextDouble();
					case "color" -> color = parseColor(in.nextString());
					case "name" -> name = in.nextString();
					case "display" -> display = in.nextString();
					case "hidden" -> hidden = in.nextBoolean();
					default -> in.skipValue();
				}
			}
			in.endObject();
			return new Waypoint(dimension, world, x, y, z, color, name, display, hidden);
		}

		/** "#AARRGGBB", "#RRGGBB" (opaque) or a decimal int; older files append ";chroma;speed" */
		private static int parseColor(String value) {
			String s = value.trim();
			int semicolon = s.indexOf(';');
			if (semicolon >= 0) s = s.substring(0, semicolon);
			try {
				if (s.startsWith("#")) return parseHex(s.substring(1));
				if (s.startsWith("0x")) return parseHex(s.substring(2));
				return Integer.parseInt(s);
			} catch (NumberFormatException e) {
				log.warn("Unknown color {}, using white", value);
				return Colors.WHITE;
			}
		}

		private static int parseHex(String digits) {
			int color = Integer.parseUnsignedInt(digits, 16);
			return digits.length() == 6 ? Colors.opaque(color) : color;
		}
	}
}
