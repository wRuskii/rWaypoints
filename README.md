# rWaypoints

Waypoints for OneClient (Ornithe / Fabric, Minecraft 1.8.9), with support for servers that use
Lunar Client's Apollo.

> This mod was made with AI (Claude, by Anthropic).

## Features

- Lunar-style waypoints (name, distance, beam), drawn only when you look towards them.
- `N` marks where you are: type a name, press Enter. 16 icons, any colour, and the position can be changed.
- `K` opens your waypoints, separated by server and by world: search, show or hide, edit, delete.
- Last death waypoint.
- Apollo: server waypoints (editable locally, with the label style the server chooses), team arrow, beams, over both
  the protobuf and the JSON channel. See [Apollo support](#apollo-support).
- Your faction's claim border, learnt from the claim message and from `/f map` (Faction → Claim border).
- Labels (text, size, background, distance) and beams (style, width, brightness) can be adjusted.
- Team arrow: shape, size, colour (server / one for all / by armour class), name, distance, and which classes get one.
- Options and keybinds live in the OneConfig menu (Right Shift); the switch on the mod's card turns it on and off.

## Apollo support

The mod registers the `lunar:apollo` and `apollo:json` channels and understands these [Apollo](https://github.com/LunarClient/Apollo)
modules. Everything else is ignored, and it never sends Lunar's handshake. Turn it off in Settings → Lunar features.

| Module | Supported |
| --- | --- |
| `waypoint` | display, remove, reset, show, hide, beam, block highlight, text style |
| `team` | update, reset |
| `beam` | display, remove, reset |
| `mod_setting` | `waypoints.enabled`, `.waypoint-beams`, `.highlight-waypoint-block`, `.waypoint-show-distance`, `.death-waypoint` |

Servers can switch these modules and settings off. They cannot switch on something the player turned off.

Player names are never changed or looked up: names a server hides stay hidden.

## Servers and worlds

Each server and singleplayer world has its own folder in `.minecraft/.rwaypoints`. Within it, waypoints are kept apart by
dimension and, on servers with Apollo, by the world name the server tells. Other servers do not tell the client which world
it is in, so there two worlds of the same dimension share their waypoints.

## Project layout

```
src/main/java/dev/ruski/claudeworks/rWaypoints
  RWaypoints          entrypoint: wires the tick / disconnect events
  config/             OneConfig options and keybinds
  waypoint/           waypoint model, storage (waypoints.json) and the visible-waypoint list
  render/             world pass (beams, claim border), HUD labels, team markers, icons
  gui/                the waypoint list and the create / edit window (Kotlin, in src/main/kotlin), made of OneConfig's
                      own dialogs and controls, so they follow the player's OneClient theme
  apollo/             Lunar Apollo API: connection, message formats, waypoints, team / beams, server settings
  claim/              the faction's claims: chat messages, /f map pillars, claims.json
  util/               files, ids and text helpers
  mixin/              hooks into Minecraft; they only call into the packages above
src/main/resources    fabric.mod.json, mixins, textures
src/test              tests; Apollo messages are made with Lunar's official apollo-protos library
mappings              Feather names keyed onto Calamus gen2 intermediary (made by compose_mappings.py)
```

## Building

Java 21 or newer. OneConfig and its interface components come from Polyfrost's Maven repository (versions in `gradle.properties`) and are only used to
compile; OneClient provides them in the game. `build` also runs the tests:

```
./gradlew build
```

Install `build/libs/rWaypoints-<version>+1.8.9.jar` in OneClient (Mods → Add from file).

## Credits

[AxolotlClient-waypoints](https://github.com/AxolotlClient/AxolotlClient-waypoints) by moehreag & contributors was
used as the base for this mod. rWaypoints is a separate project and is not affiliated with it.

rWaypoints is not affiliated with or endorsed by Lunar Client (Moonsworth), Polyfrost or Mojang.

## License

LGPL-3.0-or-later (see `LICENSE`).
