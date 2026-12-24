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

package dev.ruski.claudeworks.rWaypoints.claim;

import java.util.Locale;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

import dev.ruski.claudeworks.rWaypoints.util.Texts;

/**
 * Recognises the messages HCF servers (Arcane, SoloLegends, ...) send about the player's faction.
 * Patterns match the whole line and never accept "name: text", so players cannot trigger them by chatting.
 */
final class FactionChat {

	interface Listener {
		/** the name of the player's own faction became known */
		void ownFaction(String name);

		/** the player is not in their faction any more */
		void factionLeft();

		void claimed(int x1, int z1, int x2, int z2);

		void unclaimed(boolean all);

		/** "/f map": the pillars of claim {@code id} are made of {@code material} */
		void mapEntry(String faction, String id, String material);

		void mapHidden();
	}

	private static final String NAME = "(\\w{1,16})", INT = "(-?\\d+)";

	private static final Pattern CLAIMED = Pattern.compile(
		NAME + " has claimed land between: " + INT + ", " + INT + " and " + INT + ", " + INT + "\\.?");
	private static final Pattern UNCLAIMED = Pattern.compile(
		"(?:You have|\\w{1,16} has) unclaimed ([^:]*)", Pattern.CASE_INSENSITIVE);
	/** Arcane: "Land Name_374(Redstone Block) is claimed by Name" */
	private static final Pattern MAP_ID = Pattern.compile("Land (\\S+)\\(([\\w ]+)\\) is claimed by (\\S+)");
	/** SoloLegends: "Name owns land marked with IronOre." */
	private static final Pattern MAP_NAME = Pattern.compile("(\\S+) owns land marked with ([\\w ]+?)\\.?");
	private static final Pattern MAP_HIDDEN = Pattern.compile("(?:All )?claim pillars .*hidden.*", Pattern.CASE_INSENSITIVE);
	/** only the own faction's info ends with [Manage], others have [Focus] */
	private static final Pattern INFO = Pattern.compile(
		"([^\\s:]+) \\[\\d+/\\d+] - HQ: [^\\[]+ - \\[Manage]");
	/** the own land is dark green on Arcane and green on SoloLegends, where the spawn has no colour */
	private static final Pattern OWN_LAND = Pattern.compile(
		"(?:Now (?:entering|leaving): \u00a72|\u00a7eNow (?:entering|leaving) \u00a7a)(\\w+) .*");
	private static final Pattern CREATED = Pattern.compile("Faction (\\S+) has been created by " + NAME + "\\.?");
	private static final Pattern DISBANDED = Pattern.compile("(?:\\[\\*] )?Faction (\\S+) was disbanded by .*");
	private static final Pattern LEFT = Pattern.compile(
		"You (?:have )?(?:left|been kicked from|were kicked from) (?:your|the) (?:team|faction)[.!]?", Pattern.CASE_INSENSITIVE);

	private FactionChat() {
	}

	/**
	 * @param message the line, with or without formatting codes
	 * @param self    the player's name
	 * @param own     the name of the player's faction if known, else null
	 */
	static void read(String message, String self, String own, Listener to) {
		String line = Texts.strip(message).trim();
		Matcher m;
		if ((m = CLAIMED.matcher(line)).matches()) {
			to.claimed(number(m, 2), number(m, 3), number(m, 4), number(m, 5));
		} else if ((m = MAP_ID.matcher(line)).matches()) {
			to.mapEntry(m.group(3), m.group(1), m.group(2));
		} else if ((m = MAP_NAME.matcher(line)).matches()) {
			to.mapEntry(m.group(1), m.group(1), m.group(2));
		} else if (MAP_HIDDEN.matcher(line).matches()) {
			to.mapHidden();
		} else if ((m = INFO.matcher(line)).matches()) {
			to.ownFaction(m.group(1));
		} else if ((m = OWN_LAND.matcher(message.trim())).matches()) {
			to.ownFaction(m.group(1));
		} else if ((m = CREATED.matcher(line)).matches()) {
			if (m.group(2).equalsIgnoreCase(self)) to.ownFaction(m.group(1));
		} else if ((m = DISBANDED.matcher(line)).matches()) {
			if (m.group(1).equalsIgnoreCase(own)) to.factionLeft();
		} else if (LEFT.matcher(line).matches()) {
			to.factionLeft();
		} else if ((m = UNCLAIMED.matcher(line)).matches()) {
			to.unclaimed(m.group(1).toLowerCase(Locale.ROOT).contains("all"));
		}
	}

	private static int number(Matcher m, int group) {
		return Integer.parseInt(m.group(group));
	}
}
