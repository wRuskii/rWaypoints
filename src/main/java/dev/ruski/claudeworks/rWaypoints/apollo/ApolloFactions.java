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

import java.util.Collection;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

import dev.ruski.claudeworks.rWaypoints.util.Colors;
import dev.ruski.claudeworks.rWaypoints.util.Texts;

/**
 * State of the Apollo modules factions / HCF servers use besides waypoints:
 * <ul>
 *     <li><b>team</b> – teammates with a marker colour and position (marked above their heads)</li>
 *     <li><b>beam</b> – beacon beams (rally, focus, ...)</li>
 * </ul>
 * Everything is reset when leaving the server.
 */
public final class ApolloFactions {

	public record TeamMember(UUID uuid, String name, ApolloLocation location, int color) {
	}

	public record Beam(String id, ApolloLocation location, int color) {
	}

	private static List<TeamMember> team = List.of();
	private static final Map<String, Beam> beams = new LinkedHashMap<>();

	private ApolloFactions() {
	}

	/** the teammates to mark; empty if the server switched the module off */
	public static List<TeamMember> team() {
		return ApolloSettings.teamModuleEnabled() ? team : List.of();
	}

	public static Collection<Beam> beams() {
		return ApolloSettings.beamModuleEnabled() ? Collections.unmodifiableCollection(beams.values()) : List.of();
	}

	/** compares a (possibly formatted / prefixed) team member name with a player name */
	public static boolean sameName(String memberName, String playerName) {
		return memberName != null && playerName != null && Texts.lastWord(memberName).equalsIgnoreCase(playerName);
	}

	static void clear() {
		team = List.of();
		beams.clear();
	}

	/**
	 * @return true if the message type belonged to one of these modules
	 */
	static boolean handle(String type, ApolloMessage message) {
		switch (type) {
			case "lunarclient.apollo.team.v1.UpdateTeamMembersMessage" ->
				team = message.messages(1, "members").stream().map(ApolloFactions::readMember).toList();
			case "lunarclient.apollo.team.v1.ResetTeamMembersMessage" -> team = List.of();
			case "lunarclient.apollo.beam.v1.DisplayBeaconBeamMessage" -> readBeam(message);
			case "lunarclient.apollo.beam.v1.RemoveBeaconBeamMessage" -> beams.remove(message.string(1, "id"));
			case "lunarclient.apollo.beam.v1.ResetBeaconBeamsMessage" -> beams.clear();
			default -> {
				return false;
			}
		}
		return true;
	}

	// UpdateTeamMembersMessage { repeated TeamMember members = 1; } – always the complete team
	// TeamMember { Uuid player_uuid = 1; Component player_display_name = 2; Location location = 3;
	//              Color marker_color = 4; string adventure_json_player_name = 5; }
	private static TeamMember readMember(ApolloMessage m) {
		String name = ApolloText.fromJson(m.string(5, "adventure_json_player_name"));
		if (name.isEmpty()) name = ApolloText.component(m.message(2, "player_display_name"));
		return new TeamMember(m.uuid(1, "player_uuid"), name, m.location(3, "location"), m.color(4, "marker_color", Colors.GREEN));
	}

	// DisplayBeaconBeamMessage { string id = 1; Color color = 2; BlockLocation location = 3; }
	private static void readBeam(ApolloMessage m) {
		String id = m.string(1, "id");
		ApolloLocation location = m.blockLocation(3, "location");
		if (id.isEmpty() || location == null) return;
		beams.put(id, new Beam(id, location, m.color(2, "color", Colors.WHITE)));
	}
}
