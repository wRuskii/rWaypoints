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

package dev.ruski.claudeworks.rWaypoints.util;

import static org.junit.jupiter.api.Assertions.*;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;

import com.google.gson.Gson;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class JsonFilesTest {
	@TempDir
	Path dir;

	@Test
	void savesAndReads() throws IOException {
		Path file = dir.resolve("server/data.json");
		assertNull(JsonFiles.read(file, new Gson(), int[].class));
		JsonFiles.write(file, new Gson(), new int[]{1, 2}, int[].class);
		JsonFiles.write(file, new Gson(), new int[]{3}, int[].class);
		assertArrayEquals(new int[]{3}, JsonFiles.<int[]>read(file, new Gson(), int[].class));
		try (var files = Files.list(file.getParent())) {
			assertEquals(1, files.count());
		}
	}

	@Test
	void keepsDamagedFiles() throws IOException {
		Path file = dir.resolve("data.json");
		Files.writeString(file, "[1, 2");
		assertNull(JsonFiles.read(file, new Gson(), int[].class));
		assertEquals("[1, 2", Files.readString(dir.resolve("data.json.broken")));
	}
}
