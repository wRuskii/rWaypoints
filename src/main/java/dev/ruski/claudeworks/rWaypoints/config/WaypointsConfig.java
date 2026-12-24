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

package dev.ruski.claudeworks.rWaypoints.config;

import java.util.List;
import java.util.function.BooleanSupplier;

import dev.ruski.claudeworks.rWaypoints.RWaypoints;
import dev.ruski.claudeworks.rWaypoints.gui.WaypointScreen;
import dev.ruski.claudeworks.rWaypoints.util.Colors;
import org.polyfrost.oneconfig.api.config.v1.Config;
import org.polyfrost.compose.render.PolyColor;
import org.polyfrost.oneconfig.api.config.v1.Tree;
import org.polyfrost.oneconfig.api.config.v1.annotations.Button;
import org.polyfrost.oneconfig.api.config.v1.annotations.Color;
import org.polyfrost.oneconfig.api.config.v1.annotations.Dropdown;
import org.polyfrost.oneconfig.api.config.v1.annotations.Keybind;
import org.polyfrost.oneconfig.api.config.v1.annotations.MasterToggle;
import org.polyfrost.oneconfig.api.config.v1.annotations.Slider;
import org.polyfrost.oneconfig.api.config.v1.annotations.Switch;
import org.polyfrost.oneconfig.api.ui.v1.keybind.KeybindHelper;
import org.polyfrost.oneconfig.api.ui.v1.keybind.OneConfigKeybind;
import org.polyfrost.oneconfig.api.ui.v1.OneConfigUI;
import org.polyfrost.oneconfig.api.ui.v1.page.ModConfigTarget;
import org.polyfrost.oneconfig.api.ui.v1.page.OneConfigDestination;

/**
 * All options of the mod, shown in OneClient's OneConfig menu (Right Shift / mod menu).
 * Values are plain static fields so reading them while rendering costs nothing.
 */
public class WaypointsConfig extends Config {
	// GLFW key codes (OneConfig keybinds)
	private static final int KEY_K = 75;
	private static final int KEY_N = 78;

	private static final String CONFIG_ID = "rwaypoints.json";

	/** set by keybinds / buttons, handled on the next client tick (main thread, outside the menu) */
	private static volatile Runnable pendingAction;

	// ---------------------------------------------------------------- waypoints (their screens are in the gui package)

	private static final String WAYPOINTS_CATEGORY = "Waypoints";

	@Button(title = "My waypoints", text = "Open", description = "The waypoints of all your servers and worlds: show, edit or delete them. Also with a key, see Settings.", category = WAYPOINTS_CATEGORY)
	public static void openList() {
		pendingAction = WaypointScreen::openList;
	}

	@Button(title = "New waypoint", text = "Add", description = "Marks the place where you are. Also with a key, see Settings.", category = WAYPOINTS_CATEGORY)
	public static void newWaypoint() {
		pendingAction = WaypointScreen::create;
	}

	// ---------------------------------------------------------------- appearance

	private static final String APPEARANCE = "Appearance", LABEL = "Label (icon and text)", BEAM = "Beam (column of light)";
	public static final int TEXT_ALL = 0, TEXT_NAME = 1, TEXT_DISTANCE = 2, TEXT_NONE = 3, TEXT_LOOKING = 4;
	public static final int BEAM_BEACON = 0, BEAM_SOLID = 1, BEAM_LINE = 2;

	@Switch(title = "Show labels", description = "The icon and text that float at each waypoint. You can see them through walls.", category = APPEARANCE, subcategory = LABEL)
	public static boolean renderWaypointsInWorld = true;

	@Dropdown(title = "Text", options = {"Name and distance", "Only the name", "Only the distance", "No text, just the icon", "Only when I look at it"},
		description = "What is written next to the icon. The last option shows just the icon until you point your crosshair near it.", category = APPEARANCE, subcategory = LABEL)
	public static int labelText = TEXT_ALL;

	@Slider(title = "Size", min = 0.5f, max = 3f, step = 0.05f, description = "1 is normal, 2 is twice as big.", category = APPEARANCE, subcategory = LABEL)
	public static float waypointTitleScale = 1f;

	@Color(title = "Background", description = "Box behind the text. Set its opacity to 0 to remove it.", category = APPEARANCE, subcategory = LABEL)
	public static PolyColor labelBackground = new PolyColor(0x90000000, false, 0f);

	@Slider(title = "Hide when further than", min = 0f, max = 10000f, step = 100f, description = "In blocks. Labels of waypoints further away are not shown. 0 always shows them.", category = APPEARANCE, subcategory = LABEL)
	public static float labelMaxDistance = 0f;

	@Switch(title = "Show beams", description = "A column of light at each waypoint, in its color. Waypoints sent by the server only have one when the server asks for it.", category = APPEARANCE, subcategory = BEAM)
	public static boolean waypointBeams = true;

	@Dropdown(title = "Style", options = {"Beacon", "Solid", "Thin line"}, description = "Beacon: soft glow around a bright center. Solid: a single column. Thin line: barely covers the view.", category = APPEARANCE, subcategory = BEAM)
	public static int beamStyle = BEAM_BEACON;

	@Slider(title = "Width", min = 0.25f, max = 4f, step = 0.05f, description = "1 is normal, 2 is twice as wide.", category = APPEARANCE, subcategory = BEAM)
	public static float beamWidth = 1f;

	@Slider(title = "Brightness", min = 0.05f, max = 1f, step = 0.05f, description = "Low: almost invisible. 1: as bright as possible.", category = APPEARANCE, subcategory = BEAM)
	public static float beamOpacity = 0.6f;

	// ---------------------------------------------------------------- faction

	private static final String FACTION = "Faction", ARROW = "Arrow over teammates", CLASSES = "Which teammates get an arrow", CLAIM = "Claim border";
	public static final int ARROW_TEAM_COLOR = 0, ARROW_ONE_COLOR = 1, ARROW_CLASS_COLOR = 2;

	@Switch(title = "Show arrows", description = "Marks your faction members, even behind walls. Only works on servers that share your team with Lunar Client (Settings > Lunar features must be on).", category = FACTION, subcategory = ARROW)
	public static boolean teamMarkers = true;

	@Dropdown(title = "Shape", options = {"Arrow", "Diamond", "Circle", "Square", "Triangle", "Star", "Heart", "Home", "Flag",
		"Shield", "Sword", "Crown", "Cross", "Arrow (icon)", "Skull", "Pickaxe", "Bolt"}, description = "The picture shown above their heads.", category = FACTION, subcategory = ARROW)
	public static int arrowShape = 0;

	@Slider(title = "Size", min = 0.5f, max = 3f, step = 0.1f, description = "1 is normal, 2 is twice as big.", category = FACTION, subcategory = ARROW)
	public static float arrowSize = 1f;

	@Dropdown(title = "Color", options = {"Color sent by the server", "One color for everyone", "By armor (class)"},
		description = "By armor: diamond is light blue, bard gold, archer brown, rogue gray and miner white.", category = FACTION, subcategory = ARROW)
	public static int arrowColorMode = ARROW_TEAM_COLOR;

	@Color(title = "Color for everyone", alpha = false, description = "Used for every arrow.", category = FACTION, subcategory = ARROW)
	public static PolyColor arrowColor = new PolyColor(Colors.GREEN, false, 0f);

	@Switch(title = "Show name", description = "Writes the player's name above the arrow.", category = FACTION, subcategory = ARROW)
	public static boolean arrowShowName = false;

	@Switch(title = "Show distance", description = "Writes how many blocks away they are.", category = FACTION, subcategory = ARROW)
	public static boolean arrowShowDistance = false;

	@Switch(title = "Diamond", description = "Players in full diamond armor.", category = FACTION, subcategory = CLASSES)
	public static boolean showDiamond = true;

	@Switch(title = "Bard", description = "Players in full gold armor.", category = FACTION, subcategory = CLASSES)
	public static boolean showBard = true;

	@Switch(title = "Archer", description = "Players in full leather armor.", category = FACTION, subcategory = CLASSES)
	public static boolean showArcher = true;

	@Switch(title = "Rogue", description = "Players in full chainmail armor.", category = FACTION, subcategory = CLASSES)
	public static boolean showRogue = true;

	@Switch(title = "Miner", description = "Players in full iron armor.", category = FACTION, subcategory = CLASSES)
	public static boolean showMiner = true;

	@Switch(title = "No class", description = "Players with mixed armor or without armor.", category = FACTION, subcategory = CLASSES)
	public static boolean showNoClass = true;

	@Switch(title = "Far away", description = "Players too far away for the game to know their armor.", category = FACTION, subcategory = CLASSES)
	public static boolean showOutOfRange = true;

	@Switch(title = "Show claim border", description = "Draws walls around your faction's land. The first time, stand near your claim and type /f map. Do it again if the claim changes.", category = FACTION, subcategory = CLAIM)
	public static boolean claimBorder = false;

	@Color(title = "Border color", alpha = false, description = "Color of the walls.", category = FACTION, subcategory = CLAIM)
	public static PolyColor claimColor = new PolyColor(Colors.GREEN, false, 0f);

	@Button(title = "Forget this claim", text = "Forget", description = "Stand inside the claim and press it to delete its saved border. To show it again, type /f map.", category = FACTION, subcategory = CLAIM)
	public static void removeClaim() {
		pendingAction = RWaypoints.CLAIMS::removeHere;
	}

	// ---------------------------------------------------------------- settings

	private static final String SETTINGS = "Settings", GENERAL = "General", SERVER = "Server", KEYS = "Keys";

	/** the switch on the mod's card in the OneConfig menu; off: nothing is drawn, nothing is deleted */
	@MasterToggle
	public static boolean renderWaypoints = true;

	@Switch(title = "Mark where I die", description = "Creates a Last death waypoint each time you die, replacing the previous one.", category = SETTINGS, subcategory = GENERAL)
	public static boolean deathWaypoint = true;

	@Switch(title = "Lunar features", description = "Tells the server you support Lunar's Apollo, so it sends you its waypoints and your team. Off: you look like a normal player. Rejoin the server after changing it.", category = SETTINGS, subcategory = SERVER)
	public static boolean apolloWaypoints = true;

	@Switch(title = "Server label style", description = "Some servers choose how the labels of their waypoints look (icon, size, border). Off: they look like yours.", category = SETTINGS, subcategory = SERVER)
	public static boolean serverLabelStyle = true;

	@Keybind(title = "Open my waypoints", description = "Opens the list of your waypoints.", category = SETTINGS, subcategory = KEYS)
	public static OneConfigKeybind waypointsMenuKey = KeybindHelper.builder().key(KEY_K)
		.action(() -> pendingAction = WaypointScreen::openList).register();

	@Keybind(title = "Add a waypoint here", description = "Marks the place where you are: type a name and press Enter.", category = SETTINGS, subcategory = KEYS)
	public static OneConfigKeybind createWaypointKey = KeybindHelper.builder().key(KEY_N)
		.action(() -> pendingAction = WaypointScreen::create).register();

	@Keybind(title = "Turn the mod on or off", description = "Same as the switch on the mod's card. No key by default.", category = SETTINGS, subcategory = KEYS)
	public static OneConfigKeybind toggleWaypointsKey = KeybindHelper.builder()
		.action(() -> pendingAction = () -> {
			renderWaypoints = !renderWaypoints;
			WaypointsConfig.INSTANCE.save();
		}).register();

	// declared last: the static option values above are initialised first
	public static final WaypointsConfig INSTANCE = new WaypointsConfig();

	private WaypointsConfig() {
		super(CONFIG_ID, "/assets/rwaypoints/icon.png", "rWaypoints", Category.UTILITY);
		// options that do nothing with the current choices are not shown
		hideUnless(() -> renderWaypointsInWorld, "labelText", "waypointTitleScale", "labelBackground", "labelMaxDistance");
		hideUnless(() -> waypointBeams, "beamStyle", "beamWidth", "beamOpacity");
		hideUnless(() -> teamMarkers, "arrowShape", "arrowSize", "arrowColorMode", "arrowShowName", "arrowShowDistance",
			"showDiamond", "showBard", "showArcher", "showRogue", "showMiner", "showNoClass", "showOutOfRange");
		hideUnless(() -> teamMarkers && arrowColorMode == ARROW_ONE_COLOR, "arrowColor");
		hideUnless(() -> claimBorder, "claimColor", "removeClaim");
		hideUnless(() -> apolloWaypoints, "serverLabelStyle");
	}

	/** earlier versions kept the waypoint list in this config and may have left it in the file */
	@Override
	protected void onInitialized(Tree tree) {
		for (String id : List.copyOf(tree.map.keySet())) if (id.startsWith("waypoint_")) tree.remove(id);
	}

	private void hideUnless(BooleanSupplier condition, String... options) {
		for (String option : options) hideIf(option, () -> !condition.getAsBoolean());
	}

	/** opens the options in the OneConfig menu */
	public static void openOptions() {
		pendingAction = () -> OneConfigUI.open(new OneConfigDestination.ModConfig(new ModConfigTarget(CONFIG_ID, APPEARANCE)));
	}

	/** runs what a keybind / button asked for; called every client tick (main thread, outside the menu) */
	public static void runPendingAction() {
		Runnable action = pendingAction;
		if (action != null) {
			pendingAction = null;
			action.run();
		}
	}
}
