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

/** Helpers for Minecraft's legacy formatted text ("§aName"). */
public final class Texts {
	private Texts() {
	}

	/** @return the text without formatting codes; never null */
	public static String strip(String text) {
		if (text == null) return "";
		int i = text.indexOf('\u00a7');
		if (i < 0) return text;
		StringBuilder sb = new StringBuilder(text.length());
		int start = 0;
		for (; i >= 0 && i + 1 < text.length(); i = text.indexOf('\u00a7', start)) {
			sb.append(text, start, i);
			start = i + 2; // the sign and the code after it; a sign at the very end stays
		}
		return sb.append(text, start, text.length()).toString();
	}

	/** @return the last word of the plain text, i.e. the player name of a label like "[Rank] Name" */
	public static String lastWord(String text) {
		String plain = strip(text).trim();
		return plain.substring(plain.lastIndexOf(' ') + 1);
	}
}
