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

package dev.ruski.claudeworks.rWaypoints.util;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Base64;
import java.util.Comparator;
import java.util.List;
import java.util.Locale;
import java.util.stream.Stream;

import lombok.extern.slf4j.Slf4j;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.client.Minecraft;
import net.minecraft.resource.Identifier;

/** Mod id, resource ids and where the mod keeps its files. */
@Slf4j
public final class ModFiles {
	public static final String MOD_ID = "rwaypoints";
	/** {@code .minecraft/.rwaypoints}: one folder per server / singleplayer world */
	public static final Path STORAGE_DIR = FabricLoader.getInstance().getGameDir().resolve("." + MOD_ID);

	private static final String DEFAULT_PORT = ":25565";

	private ModFiles() {
	}

	public static Identifier id(String path) {
		return new Identifier(MOD_ID, path);
	}

	/** a server (by address) or singleplayer world (by save name) with its storage folder */
	public record Place(String name, boolean singleplayer, Path dir) {
	}

	/** the server or singleplayer world currently played */
	public static Place currentPlace() {
		var mc = Minecraft.getInstance();
		if (mc.getServer() != null) {
			String save = mc.getServer().getWorldSaveName();
			return new Place(save, true, STORAGE_DIR.resolve(base64(save)));
		}
		var entry = mc.getCurrentServerEntry();
		String address = entry == null || entry.address == null ? "unknown" : entry.address;
		String name = normalize(address);
		Path dir = STORAGE_DIR.resolve(base64(name)), old = STORAGE_DIR.resolve(base64(address));
		// earlier versions used the address exactly as it was typed
		return new Place(name, false, !Files.isDirectory(dir) && Files.isDirectory(old) ? old : dir);
	}

	/** storage folder of the server or singleplayer world currently played */
	public static Path currentWorldDir() {
		return currentPlace().dir();
	}

	/** every server and singleplayer world the mod has a folder for, by name */
	public static List<Place> places() {
		List<Place> places = new ArrayList<>();
		if (!Files.isDirectory(STORAGE_DIR)) return places;
		Path saves = FabricLoader.getInstance().getGameDir().resolve("saves");
		try (Stream<Path> dirs = Files.list(STORAGE_DIR)) {
			for (Path dir : dirs.filter(Files::isDirectory).toList()) {
				try {
					String name = new String(Base64.getUrlDecoder().decode(dir.getFileName().toString()), StandardCharsets.UTF_8);
					places.add(new Place(name, Files.isDirectory(saves.resolve(name)), dir));
				} catch (IllegalArgumentException e) {
					log.debug("Not a folder of this mod: {}", dir);
				}
			}
		} catch (IOException e) {
			log.warn("Could not list {}", STORAGE_DIR, e);
		}
		places.sort(Comparator.comparing(Place::name, String.CASE_INSENSITIVE_ORDER));
		return places;
	}

	/** the same server typed in another way ("Example.com:25565") is the same place */
	public static String normalize(String address) {
		String s = address.trim().toLowerCase(Locale.ROOT);
		if (s.endsWith(DEFAULT_PORT)) s = s.substring(0, s.length() - DEFAULT_PORT.length());
		return s.endsWith(".") ? s.substring(0, s.length() - 1) : s;
	}

	private static String base64(String s) {
		return Base64.getUrlEncoder().encodeToString(s.getBytes(StandardCharsets.UTF_8));
	}
}
