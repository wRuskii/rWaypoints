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

import java.nio.charset.StandardCharsets;
import java.util.HashSet;
import java.util.Set;

import com.google.gson.Gson;
import com.google.gson.JsonObject;
import io.netty.buffer.Unpooled;
import lombok.extern.slf4j.Slf4j;
import net.minecraft.client.network.handler.ClientPlayNetworkHandler;
import net.minecraft.network.PacketByteBuf;
import net.minecraft.network.packet.c2s.play.CustomPayloadC2SPacket;

/**
 * Connection to Lunar Client's Apollo server API (<a href="https://lunarclient.dev/apollo">lunarclient.dev/apollo</a>).
 * <p>
 * A server treats a player as "running Apollo" once the client registers the {@value #CHANNEL} plugin channel;
 * it then sends {@code google.protobuf.Any} encoded messages on it ({@value #JSON_CHANNEL} carries the same
 * messages as JSON). Messages are passed to the module that understands them: {@link ApolloWaypoints},
 * {@link ApolloFactions} (team, beams) and {@link ApolloSettings} (what the server allows). Everything else is
 * ignored. The mod never sends Lunar's handshake, so it does not claim to be Lunar Client.
 */
@Slf4j
public final class Apollo {
	static final String CHANNEL = "lunar:apollo";
	static final String JSON_CHANNEL = "apollo:json";
	private static final Gson GSON = new Gson();
	private static final String UPDATE_WORLD = "lunarclient.apollo.player.v1.UpdatePlayerWorldMessage";

	/** world name the server says the player is in (Apollo positions are keyed by world name) */
	private static String currentWorld;
	private static final Set<String> loggedTypes = new HashSet<>();

	private Apollo() {
	}

	/** tells the server the client understands Apollo, through the "REGISTER" channel Apollo listens to */
	public static void register(ClientPlayNetworkHandler handler) {
		byte[] channels = (CHANNEL + "\0" + JSON_CHANNEL).getBytes(StandardCharsets.UTF_8);
		handler.sendPacket(new CustomPayloadC2SPacket("REGISTER", new PacketByteBuf(Unpooled.wrappedBuffer(channels))));
		log.info("Apollo: registered {}", CHANNEL);
	}

	public static boolean isChannel(String channel) {
		return CHANNEL.equals(channel) || JSON_CHANNEL.equals(channel);
	}

	/** the server's name of the world the player is in; empty if it did not tell */
	public static String currentWorld() {
		return currentWorld == null ? "" : currentWorld;
	}

	/** Apollo knows worlds by name; when either side is unknown the world is assumed to match */
	public static boolean isCurrentWorld(String world) {
		return currentWorld == null || world == null || world.isEmpty() || world.equals(currentWorld);
	}

	/** forgets everything the server sent (joining / leaving a server) */
	public static void reset() {
		currentWorld = null;
		loggedTypes.clear();
		ApolloWaypoints.clear();
		ApolloFactions.clear();
		ApolloSettings.clear();
	}

	public static void handle(String channel, byte[] data) {
		try {
			if (CHANNEL.equals(channel)) {
				handleAny(data);
			} else {
				handleJson(data);
			}
		} catch (RuntimeException e) {
			// a malformed or unknown packet must never kick or crash the player
			log.debug("Failed to read Apollo packet on {}", channel, e);
		}
	}

	// Any { string type_url = 1; bytes value = 2; }
	private static void handleAny(byte[] data) {
		ProtoMessage any = new ProtoMessage(data);
		String type = typeName(any.string(1, "type_url"));
		if (!type.isEmpty()) logType(type, dispatch(type, any.message(2, "value")));
	}

	private static void handleJson(byte[] data) {
		// not JsonParser.parseString: the Gson of Minecraft 1.8.9 does not have it
		JsonObject json = GSON.fromJson(new String(data, StandardCharsets.UTF_8), JsonObject.class);
		if (json == null || !json.has("@type")) return;
		String type = typeName(json.get("@type").getAsString());
		logType(type + " (json)", dispatch(type, new JsonMessage(json)));
	}

	/** @return false if no module understands the message */
	static boolean dispatch(String type, ApolloMessage message) {
		if (UPDATE_WORLD.equals(type)) {
			setWorld(message.string(1, "world"));
			return true;
		}
		return ApolloSettings.handle(type, message) || ApolloWaypoints.handle(type, message)
			|| ApolloFactions.handle(type, message);
	}

	private static String typeName(String typeUrl) {
		return typeUrl.substring(typeUrl.lastIndexOf('/') + 1);
	}

	private static void setWorld(String world) {
		currentWorld = world.isEmpty() ? null : world;
		ApolloWaypoints.markChanged();
	}

	/** logs every message type once per session, so it is visible what a server sends */
	private static void logType(String type, boolean used) {
		if (loggedTypes.add(type)) {
			log.info("Apollo: {} {}", used ? "using" : "ignoring", type);
		}
	}
}
