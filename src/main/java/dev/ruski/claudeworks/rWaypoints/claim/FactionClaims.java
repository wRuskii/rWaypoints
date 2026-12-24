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

import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import dev.ruski.claudeworks.rWaypoints.config.WaypointsConfig;
import dev.ruski.claudeworks.rWaypoints.util.JsonFiles;
import dev.ruski.claudeworks.rWaypoints.util.ModFiles;
import dev.ruski.claudeworks.rWaypoints.waypoint.WaypointManager;
import lombok.extern.slf4j.Slf4j;
import net.minecraft.block.Block;
import net.minecraft.block.state.BlockState;
import net.minecraft.client.Minecraft;
import net.minecraft.text.LiteralText;
import net.minecraft.util.math.BlockPos;

/**
 * The land of the player's faction on the current server, saved as {@code claims.json} next to the waypoints.
 * It is learnt from the claim message and from the pillars of "/f map", which every member can use.
 */
@Slf4j
public final class FactionClaims implements FactionChat.Listener {
	/** factions only claim land in the overworld */
	private static final String DIMENSION = "Overworld";
	/** ticks between the map message and reading the pillars, which may arrive after it */
	private static final int MAP_DELAY = 20;
	private static final int PRUNE_INTERVAL = 20;
	private static final Gson GSON = new GsonBuilder().setPrettyPrinting().create();

	/** contents of the file; claims are {minX, minZ, maxX, maxZ} because this Gson cannot read records */
	private static final class Saved {
		String faction;
		List<SavedClaim> claims = new ArrayList<>();
	}

	private static final class SavedClaim {
		String id;
		int[] area;
	}

	private record MapEntry(String faction, String material) {
	}

	private final ClaimPillars pillars = new ClaimPillars();
	private final Map<String, MapEntry> map = new LinkedHashMap<>();
	private final List<Claim> claims = new ArrayList<>();
	private final List<Claim> view = Collections.unmodifiableList(claims);
	private String faction;
	private Path file;
	private long ticks;
	private long mapTick = -1;
	/** last seen value of the option, to notice when it is switched on; null before the first tick */
	private Boolean borderWasOn;

	/** @return the claims to draw in the dimension the player is in */
	public List<Claim> visible() {
		return WaypointsConfig.claimBorder && !claims.isEmpty() && DIMENSION.equals(WaypointManager.currentDimension())
			? view : List.of();
	}

	// ------------------------------------------------------------------ input

	/** loads the claims of the server just joined */
	public void load() {
		pillars.clear();
		map.clear();
		mapTick = -1;
		claims.clear();
		faction = null;
		file = ModFiles.currentWorldDir().resolve("claims.json");
		Saved saved = JsonFiles.read(file, GSON, Saved.class);
		if (saved == null) return;
		faction = saved.faction;
		if (saved.claims == null) return;
		for (SavedClaim c : saved.claims) {
			if (c != null && c.area != null && c.area.length == 4) {
				claims.add(Claim.between(c.id == null ? "" : c.id, c.area[0], c.area[1], c.area[2], c.area[3]));
			}
		}
	}

	public void onChat(String message) {
		if (file == null || !WaypointsConfig.claimBorder) return;
		FactionChat.read(message, Minecraft.getInstance().getSession().getUsername(), faction, this);
	}

	public void onBlockChange(BlockPos pos, BlockState state) {
		if (!WaypointsConfig.claimBorder) return;
		var id = Block.REGISTRY.getKey(state.getBlock());
		if (id != null) pillars.blockChanged(pos.getX(), pos.getY(), pos.getZ(), id.getPath(), ticks);
	}

	public void tick() {
		ticks++;
		boolean borderOn = WaypointsConfig.claimBorder;
		if (borderOn && Boolean.FALSE.equals(borderWasOn)) explain();
		borderWasOn = borderOn;
		if (mapTick >= 0 && ticks >= mapTick) {
			mapTick = -1;
			readMap();
		}
		if (ticks % PRUNE_INTERVAL == 0) pillars.prune(ticks);
	}

	/** what to do after switching the border on */
	private void explain() {
		if (Minecraft.getInstance().world == null) return;
		if (!claims.isEmpty()) {
			tell("Claim border on. If your claim changed, run /f map near it.");
		} else if (faction == null) {
			tell("Claim border on. Run /f info and then /f map near your claim to show it.");
		} else {
			tell("Claim border on. Run /f map near your claim to show it.");
		}
	}

	/** "Forget this claim" button: the claim the player stands in, or the only one */
	public void removeHere() {
		var player = Minecraft.getInstance().player;
		if (player == null) return;
		boolean removed = claims.size() == 1 || claims.stream().anyMatch(c -> c.contains(player.x, player.z));
		if (claims.size() == 1) claims.clear();
		else claims.removeIf(c -> c.contains(player.x, player.z));
		if (removed) save();
		tell(removed ? "Claim border removed." : "Stand inside the claim you want to remove.");
	}

	// ------------------------------------------------------------------ chat

	@Override
	public void ownFaction(String name) {
		if (name.equalsIgnoreCase(faction)) return;
		// claims learnt before the name was known are kept, those of another faction are not
		if (faction != null) claims.clear();
		faction = name;
		save();
	}

	@Override
	public void factionLeft() {
		faction = null;
		claims.clear();
		save();
	}

	@Override
	public void claimed(int x1, int z1, int x2, int z2) {
		add(Claim.between("", x1, z1, x2, z2));
		save();
		tell("Claim saved, its border is now shown.");
	}

	@Override
	public void unclaimed(boolean all) {
		if (claims.isEmpty()) return;
		if (all) {
			claims.clear();
			save();
		} else {
			removeHere();
		}
	}

	@Override
	public void mapEntry(String faction, String id, String material) {
		map.put(id, new MapEntry(faction, material));
		mapTick = ticks + MAP_DELAY;
	}

	@Override
	public void mapHidden() {
		map.clear();
		mapTick = -1;
		pillars.clear();
	}

	// ------------------------------------------------------------------ claims

	private void readMap() {
		if (!WaypointsConfig.claimBorder) {
			map.clear();
			return;
		}
		if (faction == null) {
			tell("I don't know your faction yet: use /f info (or walk into your claim) and then /f map again.");
			map.clear();
			return;
		}
		boolean listed = false, found = false;
		for (var entry : map.entrySet()) {
			if (!entry.getValue().faction().equalsIgnoreCase(faction)) continue;
			listed = true;
			List<Claim> areas = pillars.find(entry.getKey(), entry.getValue().material());
			log.info("Claim map: {} ({}) -> {}", entry.getKey(), entry.getValue().material(), areas);
			if (areas.isEmpty()) continue;
			found = true;
			claims.removeIf(c -> c.id().equals(entry.getKey()));
			areas.forEach(this::add);
		}
		map.clear();
		if (found) {
			save();
			tell("Claim of " + faction + " saved, its border is now shown.");
		} else if (listed) {
			tell("Could not see the pillars of your claim: go closer and use /f map again.");
		}
	}

	/** adds a claim; the ones inside it are older versions of it */
	private void add(Claim claim) {
		claims.removeIf(claim::contains);
		claims.add(claim);
	}

	private void save() {
		if (file == null) return;
		Saved saved = new Saved();
		saved.faction = faction;
		for (Claim c : claims) {
			SavedClaim s = new SavedClaim();
			s.id = c.id();
			s.area = new int[]{c.minX(), c.minZ(), c.maxX(), c.maxZ()};
			saved.claims.add(s);
		}
		JsonFiles.write(file, GSON, saved, Saved.class);
	}

	/** a chat line only this player sees */
	private static void tell(String message) {
		var mc = Minecraft.getInstance();
		if (mc.gui != null) mc.gui.getChat().addMessage(new LiteralText("\u00a7b[rWaypoints] \u00a7f" + message));
	}
}
