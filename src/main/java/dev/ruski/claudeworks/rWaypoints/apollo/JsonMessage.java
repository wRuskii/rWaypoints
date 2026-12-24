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
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonPrimitive;
import dev.ruski.claudeworks.rWaypoints.util.Colors;

/** A message as "lightweight" Apollo servers send it: JSON with the names of the protobuf fields. */
final class JsonMessage implements ApolloMessage {
	private final JsonObject json;

	JsonMessage(JsonObject json) {
		this.json = json;
	}

	/** null: not sent */
	private JsonElement get(String name) {
		JsonElement value = json.get(name);
		return value == null || value.isJsonNull() ? null : value;
	}

	@Override
	public boolean has(int field, String name) {
		return get(name) != null;
	}

	@Override
	public String string(int field, String name) {
		JsonElement value = get(name);
		return value == null ? "" : value.getAsString();
	}

	@Override
	public boolean bool(int field, String name) {
		JsonElement value = get(name);
		return value != null && value.getAsBoolean();
	}

	@Override
	public int int32(int field, String name) {
		JsonElement value = get(name);
		return value == null ? 0 : value.getAsInt();
	}

	@Override
	public int sint32(int field, String name) {
		return int32(field, name);
	}

	/** 64 bit numbers are sent as unsigned decimal texts */
	@Override
	public long fixed64(int field, String name) {
		JsonElement value = get(name);
		if (value == null) return 0;
		String number = value.getAsString();
		return number.startsWith("-") ? Long.parseLong(number) : Long.parseUnsignedLong(number);
	}

	@Override
	public float float32(int field, String name) {
		JsonElement value = get(name);
		return value == null ? 0 : value.getAsFloat();
	}

	@Override
	public double float64(int field, String name) {
		JsonElement value = get(name);
		return value == null ? 0 : value.getAsDouble();
	}

	@Override
	public ApolloMessage message(int field, String name) {
		JsonElement value = get(name);
		return new JsonMessage(value == null ? new JsonObject() : value.getAsJsonObject());
	}

	@Override
	public List<ApolloMessage> messages(int field, String name) {
		List<ApolloMessage> list = new ArrayList<>();
		JsonElement value = get(name);
		if (value != null) {
			for (JsonElement element : value.getAsJsonArray()) list.add(new JsonMessage(element.getAsJsonObject()));
		}
		return list;
	}

	@Override
	public Map<String, Object> values(int field, String name) {
		Map<String, Object> map = new LinkedHashMap<>();
		JsonElement object = get(name);
		if (object == null) return map;
		for (Map.Entry<String, JsonElement> entry : object.getAsJsonObject().entrySet()) {
			JsonElement value = entry.getValue();
			if (value.isJsonNull()) {
				map.put(entry.getKey(), null);
			} else if (value.isJsonPrimitive()) {
				JsonPrimitive primitive = value.getAsJsonPrimitive();
				map.put(entry.getKey(), primitive.isBoolean() ? (Object) primitive.getAsBoolean()
					: primitive.isNumber() ? (Object) primitive.getAsDouble() : primitive.getAsString());
			}
		}
		return map;
	}

	/** some servers send a colour as a plain number instead of an object */
	@Override
	public int color(int field, String name, int fallback) {
		JsonElement value = get(name);
		if (value != null && value.isJsonPrimitive()) return Colors.opaque(value.getAsInt());
		return ApolloMessage.super.color(field, name, fallback);
	}
}
