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

import com.google.gson.Gson;
import com.google.gson.JsonObject;
import com.lunarclient.apollo.common.v1.BlockLocation;
import com.lunarclient.apollo.common.v1.Color;
import com.lunarclient.apollo.waypoint.v1.DisplayWaypointMessage;
import com.lunarclient.apollo.waypoint.v1.WaypointTextStyle;
import org.junit.jupiter.api.Test;

class ApolloWaypointsTest {
	/** the same waypoint in both formats is the same waypoint: the second one changes nothing */
	@Test
	void protobufAndJsonAgree() {
		Apollo.reset();
		String type = "lunarclient.apollo.waypoint.v1.DisplayWaypointMessage";
		var message = DisplayWaypointMessage.newBuilder().setName("POI")
			.setLocation(BlockLocation.newBuilder().setWorld("world").setX(-500).setY(100).setZ(-500))
			.setColor(Color.newBuilder().setColor(0xFF00FF00)).setShowBeam(true).setHighlightBlock(true)
			.setHighlightBlockLineWidth(5)
			.setStyle(WaypointTextStyle.newBuilder().setShowIcons(true).setLabelScale(0.5f)).build();
		int before = ApolloWaypoints.rawVersion();
		assertTrue(ApolloWaypoints.handle(type, new ProtoMessage(message.toByteArray())));
		assertEquals(before + 1, ApolloWaypoints.rawVersion());
		var json = new Gson().fromJson("""
			{"name": "POI", "location": {"world": "world", "x": -500, "y": 100, "z": -500}, "color": {"color": -16711936},
			"prevent_removal": false, "hidden": false, "show_beam": true, "highlight_block": true,
			"highlight_block_line_width": 5.0, "style": {"show_icons": true, "label_scale": 0.5}}""", JsonObject.class);
		assertTrue(ApolloWaypoints.handle(type, new JsonMessage(json)));
		assertEquals(before + 1, ApolloWaypoints.rawVersion());
	}
}
