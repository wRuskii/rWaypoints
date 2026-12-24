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

import java.nio.ByteBuffer;
import java.nio.ByteOrder;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * A message in the protobuf wire format. Reads just what the few Apollo messages the mod understands need, which
 * avoids bundling the protobuf runtime.
 */
final class ProtoMessage implements ApolloMessage {
	private static final int VARINT = 0, FIXED64 = 1, LENGTH_DELIMITED = 2, FIXED32 = 5;

	/** field number -> values in the order they were sent: Long (varint, fixed64), Integer (fixed32) or ByteBuffer */
	private final Map<Integer, List<Object>> fields = new HashMap<>();

	ProtoMessage(byte[] data) {
		this(ByteBuffer.wrap(data));
	}

	private ProtoMessage(ByteBuffer source) {
		ByteBuffer in = source.slice().order(ByteOrder.LITTLE_ENDIAN);
		while (in.hasRemaining()) {
			int tag = (int) varint(in);
			Object value = switch (tag & 7) {
				case VARINT -> varint(in);
				case FIXED64 -> in.getLong();
				case LENGTH_DELIMITED -> bytes(in);
				case FIXED32 -> in.getInt();
				default -> throw new IllegalArgumentException("unsupported wire type " + (tag & 7));
			};
			fields.computeIfAbsent(tag >>> 3, k -> new ArrayList<>(1)).add(value);
		}
	}

	private static long varint(ByteBuffer in) {
		long result = 0;
		for (int shift = 0; shift < 64; shift += 7) {
			byte b = in.get();
			result |= (long) (b & 0x7F) << shift;
			if (b >= 0) return result;
		}
		throw new IllegalArgumentException("malformed varint");
	}

	private static ByteBuffer bytes(ByteBuffer in) {
		int length = (int) varint(in);
		if (length < 0 || length > in.remaining()) throw new IllegalArgumentException("bad length " + length);
		ByteBuffer value = in.slice();
		value.limit(length);
		in.position(in.position() + length);
		return value;
	}

	/** the last value wins, as protobuf asks for */
	private Object last(int field) {
		List<Object> values = fields.get(field);
		return values == null ? null : values.get(values.size() - 1);
	}

	private long number(int field) {
		Object value = last(field);
		return value == null ? 0 : (Long) value;
	}

	@Override
	public boolean has(int field, String name) {
		return fields.containsKey(field);
	}

	@Override
	public String string(int field, String name) {
		Object value = last(field);
		return value == null ? "" : StandardCharsets.UTF_8.decode(((ByteBuffer) value).duplicate()).toString();
	}

	@Override
	public boolean bool(int field, String name) {
		return number(field) != 0;
	}

	@Override
	public int int32(int field, String name) {
		return (int) number(field);
	}

	@Override
	public int sint32(int field, String name) {
		int n = (int) number(field);
		return (n >>> 1) ^ -(n & 1);
	}

	@Override
	public long fixed64(int field, String name) {
		return number(field);
	}

	@Override
	public float float32(int field, String name) {
		Object value = last(field);
		return value == null ? 0 : Float.intBitsToFloat((Integer) value);
	}

	@Override
	public double float64(int field, String name) {
		return Double.longBitsToDouble(number(field));
	}

	@Override
	public ProtoMessage message(int field, String name) {
		Object value = last(field);
		return value == null ? new ProtoMessage(new byte[0]) : new ProtoMessage((ByteBuffer) value);
	}

	@Override
	public List<ApolloMessage> messages(int field, String name) {
		List<ApolloMessage> list = new ArrayList<>();
		for (Object value : fields.getOrDefault(field, List.of())) list.add(new ProtoMessage((ByteBuffer) value));
		return list;
	}

	// a map is sent as repeated Entry { string key = 1; Value value = 2; }
	// Value { oneof { NullValue null = 1; double number = 2; string text = 3; bool bool = 4; Struct = 5; ListValue = 6; } }
	@Override
	public Map<String, Object> values(int field, String name) {
		Map<String, Object> map = new LinkedHashMap<>();
		for (ApolloMessage entry : messages(field, name)) {
			ApolloMessage value = entry.message(2, "value");
			String key = entry.string(1, "key");
			if (value.has(1, "")) map.put(key, null);
			else if (value.has(2, "")) map.put(key, value.float64(2, ""));
			else if (value.has(3, "")) map.put(key, value.string(3, ""));
			else if (value.has(4, "")) map.put(key, value.bool(4, ""));
		}
		return map;
	}
}
