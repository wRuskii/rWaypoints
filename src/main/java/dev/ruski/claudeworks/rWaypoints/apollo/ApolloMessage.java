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

import java.util.List;
import java.util.Map;
import java.util.UUID;

import dev.ruski.claudeworks.rWaypoints.util.Colors;

/**
 * A message of the Apollo protocol. Servers send the same messages as protobuf ({@link ProtoMessage}) or as JSON
 * ({@link JsonMessage}), so every field is asked for with its protobuf number and its JSON name.
 * <p>
 * As in protobuf, a field that was not sent has its default value: 0, false, an empty text or an empty list.
 * Reading a field of another type than expected throws a {@link RuntimeException}.
 */
interface ApolloMessage {
	boolean has(int field, String name);

	String string(int field, String name);

	boolean bool(int field, String name);

	int int32(int field, String name);

	/** an integer that protobuf sends zigzag encoded */
	int sint32(int field, String name);

	long fixed64(int field, String name);

	float float32(int field, String name);

	double float64(int field, String name);

	/** an empty message if it was not sent */
	ApolloMessage message(int field, String name);

	List<ApolloMessage> messages(int field, String name);

	/** a {@code map<string, google.protobuf.Value>}; only texts, numbers (Double), booleans and nulls are kept */
	Map<String, Object> values(int field, String name);

	// ---- common types (lunarclient.apollo.common.v1) ----

	/** Color { int32 color = 1; } as opaque ARGB, or {@code fallback} if it was not sent */
	default int color(int field, String name, int fallback) {
		return has(field, name) ? Colors.opaque(message(field, name).int32(1, "color")) : fallback;
	}

	/** Uuid { fixed64 high64 = 1; fixed64 low64 = 2; } */
	default UUID uuid(int field, String name) {
		ApolloMessage uuid = message(field, name);
		return new UUID(uuid.fixed64(1, "high64"), uuid.fixed64(2, "low64"));
	}

	/** Location { string world = 1; double x = 2; double y = 3; double z = 4; }, or null if it was not sent */
	default ApolloLocation location(int field, String name) {
		if (!has(field, name)) return null;
		ApolloMessage at = message(field, name);
		return new ApolloLocation(at.string(1, "world"), at.float64(2, "x"), at.float64(3, "y"), at.float64(4, "z"));
	}

	/** BlockLocation { string world = 1; sint32 x = 2; sint32 y = 3; sint32 z = 4; }, or null if it was not sent */
	default ApolloLocation blockLocation(int field, String name) {
		if (!has(field, name)) return null;
		ApolloMessage at = message(field, name);
		return new ApolloLocation(at.string(1, "world"), at.sint32(2, "x"), at.sint32(3, "y"), at.sint32(4, "z"));
	}
}
