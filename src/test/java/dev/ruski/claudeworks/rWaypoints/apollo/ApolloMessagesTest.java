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

import static org.junit.jupiter.api.Assertions.*;

import java.nio.charset.StandardCharsets;
import java.util.UUID;

import com.google.protobuf.Any;
import com.google.protobuf.Message;
import com.google.protobuf.NullValue;
import com.google.protobuf.Value;
import com.lunarclient.apollo.beam.v1.DisplayBeaconBeamMessage;
import com.lunarclient.apollo.common.v1.BlockLocation;
import com.lunarclient.apollo.common.v1.Color;
import com.lunarclient.apollo.common.v1.Component;
import com.lunarclient.apollo.common.v1.Location;
import com.lunarclient.apollo.common.v1.Uuid;
import com.lunarclient.apollo.configurable.v1.ConfigurableSettings;
import com.lunarclient.apollo.configurable.v1.OverrideConfigurableSettingsMessage;
import com.lunarclient.apollo.player.v1.UpdatePlayerWorldMessage;
import com.lunarclient.apollo.team.v1.TeamMember;
import com.lunarclient.apollo.team.v1.UpdateTeamMembersMessage;
import com.lunarclient.apollo.waypoint.v1.DisplayWaypointMessage;
import com.lunarclient.apollo.waypoint.v1.WaypointTextStyle;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

/** Sends messages made with Lunar's official library, and the JSON of Apollo's documentation, through the mod. */
class ApolloMessagesTest {
	private static final String TYPE = "type.googleapis.com/lunarclient.apollo.";

	@BeforeEach
	void reset() {
		Apollo.reset();
	}

	private static void send(Message message) {
		Apollo.handle(Apollo.CHANNEL, Any.pack(message).toByteArray());
	}

	private static void json(String message) {
		Apollo.handle(Apollo.JSON_CHANNEL, message.replace('\'', '"').getBytes(StandardCharsets.UTF_8));
	}

	private static ApolloMessage read(Message message) {
		return new ProtoMessage(message.toByteArray());
	}

	@Test
	void commonTypes() {
		var at = read(DisplayWaypointMessage.newBuilder().setName("Ko\u00f1TH")
			.setLocation(BlockLocation.newBuilder().setWorld("world").setX(-500).setY(100).setZ(70000))
			.setColor(Color.newBuilder().setColor(0xFFFFC800)).build());
		assertEquals("Ko\u00f1TH", at.string(1, "name"));
		assertEquals(new ApolloLocation("world", -500, 100, 70000), at.blockLocation(2, "location"));
		assertEquals(0xFFFFC800, at.color(3, "color", 0));
		assertEquals(7, read(DisplayWaypointMessage.getDefaultInstance()).color(3, "color", 7));
	}

	@Test
	void labelStyle() {
		var sent = WaypointTextStyle.newBuilder().setShowText(true).setShowIcons(true).setLabelScale(0.5f)
			.setTextIconScale(99).setBoxBorders(true).setShowDistance(true).build();
		assertEquals(new LabelStyle(true, false, true, 3, 0.5f, 4, true, false, true), LabelStyle.read(read(sent)));
		var empty = LabelStyle.read(read(WaypointTextStyle.getDefaultInstance()));
		assertEquals(1, empty.labelScale());
		assertEquals(LabelStyle.DEFAULT_ICON_SCALE, empty.iconScale());
	}

	/** servers with an older Apollo only send the deprecated name component */
	@Test
	@SuppressWarnings("deprecation")
	void teamWithOldNames() {
		UUID id = UUID.fromString("f47ac10b-58cc-4372-a567-0e02b2c3d479");
		send(UpdateTeamMembersMessage.newBuilder().addMembers(TeamMember.newBuilder()
			.setPlayerUuid(Uuid.newBuilder().setHigh64(id.getMostSignificantBits()).setLow64(id.getLeastSignificantBits()))
			.setPlayerDisplayName(Component.newBuilder().setContent("Al").addChildren(Component.newBuilder().setContent("ex")))
			.setLocation(Location.newBuilder().setWorld("w").setX(1.5).setY(64).setZ(-2.25))
			.setMarkerColor(Color.newBuilder().setColor(0xFF00FF00))).build());
		var expected = new ApolloFactions.TeamMember(id, "Alex", new ApolloLocation("w", 1.5, 64, -2.25), 0xFF00FF00);
		assertEquals(java.util.List.of(expected), ApolloFactions.team());

		Apollo.reset();
		assertTrue(ApolloFactions.team().isEmpty());
		json("{'@type':'" + TYPE + "team.v1.UpdateTeamMembersMessage','members':[{'player_uuid':{'high64':'"
			+ Long.toUnsignedString(id.getMostSignificantBits()) + "','low64':'" + Long.toUnsignedString(id.getLeastSignificantBits())
			+ "'},'adventure_json_player_name':'Alex','marker_color':{'color':-16711936},"
			+ "'location':{'world':'w','x':1.5,'y':64.0,'z':-2.25}}]}");
		assertEquals(java.util.List.of(expected), ApolloFactions.team());
	}

	@Test
	void teamWithAdventureNames() {
		UUID id = UUID.fromString("f47ac10b-58cc-4372-a567-0e02b2c3d479");
		send(UpdateTeamMembersMessage.newBuilder().addMembers(TeamMember.newBuilder()
			.setPlayerUuid(Uuid.newBuilder().setHigh64(id.getMostSignificantBits()).setLow64(id.getLeastSignificantBits()))
			.setAdventureJsonPlayerName("{\"text\":\"Al\",\"extra\":[{\"text\":\"ex\"}]}")
			.setLocation(Location.newBuilder().setWorld("w").setX(1.5).setY(64).setZ(-2.25))
			.setMarkerColor(Color.newBuilder().setColor(0xFF00FF00))).build());
		var expected = new ApolloFactions.TeamMember(id, "Alex", new ApolloLocation("w", 1.5, 64, -2.25), 0xFF00FF00);
		assertEquals(java.util.List.of(expected), ApolloFactions.team());
	}

	@Test
	void beamsInBothFormats() {
		send(DisplayBeaconBeamMessage.newBuilder().setId("a").setColor(Color.newBuilder().setColor(0xFF112233))
			.setLocation(BlockLocation.newBuilder().setWorld("w").setX(-1).setY(2).setZ(3)).build());
		json("{'@type':'" + TYPE + "beam.v1.DisplayBeaconBeamMessage','id':'b','color':{'color':-1},"
			+ "'location':{'world':'w','x':-1,'y':2,'z':3}}");
		assertEquals(2, ApolloFactions.beams().size());
		assertTrue(ApolloFactions.beams().contains(new ApolloFactions.Beam("a", new ApolloLocation("w", -1, 2, 3), 0xFF112233)));
		json("{'@type':'" + TYPE + "beam.v1.RemoveBeaconBeamMessage','id':'a'}");
		assertEquals(1, ApolloFactions.beams().size());
	}

	@Test
	void serverSwitchesModulesOff() {
		send(DisplayBeaconBeamMessage.newBuilder().setId("a").setLocation(BlockLocation.newBuilder().setWorld("w")).build());
		send(OverrideConfigurableSettingsMessage.newBuilder()
			.addConfigurableSettings(ConfigurableSettings.newBuilder().setApolloModule("beam").setEnable(false))
			.addConfigurableSettings(ConfigurableSettings.newBuilder().setApolloModule("team").setEnable(true)).build());
		assertTrue(ApolloFactions.beams().isEmpty());
		assertTrue(ApolloSettings.teamModuleEnabled());
		assertTrue(ApolloSettings.waypointModuleEnabled());
		send(ConfigurableSettings.newBuilder().setApolloModule("beam").setEnable(true).build());
		assertEquals(1, ApolloFactions.beams().size());
	}

	private static Message modSetting(String key, Value.Builder value) {
		return ConfigurableSettings.newBuilder().setApolloModule("mod_setting").setEnable(true)
			.putProperties(key, value.build()).build();
	}

	@Test
	void serverOverridesTheWaypointsMod() {
		assertTrue(ApolloSettings.waypointsAllowed());
		send(modSetting("waypoints.enabled", Value.newBuilder().setBoolValue(false)));
		assertFalse(ApolloSettings.waypointsAllowed());
		assertFalse(ApolloSettings.deathWaypointAllowed());
		assertTrue(ApolloSettings.beamsAllowed());
		// a null takes the override back
		send(modSetting("waypoints.enabled", Value.newBuilder().setNullValue(NullValue.NULL_VALUE)));
		assertTrue(ApolloSettings.waypointsAllowed());

		json("{'@type':'" + TYPE + "configurable.v1.ConfigurableSettings','apollo_module':'mod_setting','enable':true,"
			+ "'properties':{'waypoints.waypoint-beams':false,'waypoints.enabled':null,'zoom.zoom-divisor':4,'x':[1]}}");
		assertFalse(ApolloSettings.beamsAllowed());
		Apollo.reset();
		assertTrue(ApolloSettings.beamsAllowed());
	}

	@Test
	void worldDecidesWhereThingsAreShown() {
		send(UpdatePlayerWorldMessage.newBuilder().setWorld("world_nether").build());
		assertTrue(Apollo.isCurrentWorld("world_nether"));
		assertFalse(Apollo.isCurrentWorld("world"));
	}

	@Test
	void damagedMessagesAreIgnored() {
		Apollo.handle(Apollo.CHANNEL, new byte[]{0x0A, 0x7F, 1});
		Apollo.handle(Apollo.CHANNEL, new byte[0]);
		Apollo.handle(Apollo.JSON_CHANNEL, "[]".getBytes(StandardCharsets.UTF_8));
		json("{'@type':'" + TYPE + "beam.v1.DisplayBeaconBeamMessage','id':{}}");
		assertTrue(ApolloFactions.beams().isEmpty());
	}

	/** names of other players are never read or changed */
	@Test
	void nametagsAreNotUsed() {
		assertFalse(Apollo.dispatch("lunarclient.apollo.nametag.v1.OverrideNametagMessage", new ProtoMessage(new byte[0])));
	}
}
