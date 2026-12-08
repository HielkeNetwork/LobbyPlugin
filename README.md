# LobbyPlugin

A small Paper plugin that powers the lobby on the **Hielke Maps** network. It keeps players in a clean adventure-mode hub, adds some movement fun (double jump, launch pads), and wires up a few quality-of-life commands.

## Features

### Lobby environment
- Players are teleported to the lobby spawn (spawn of the main world, also from other dimensions) and put into **Adventure mode** on join. `/lobby` and respawning without a spawnpoint use the same spawn.
- Hunger is disabled; food level is always kept at 20.
- Default join/quit messages are hidden.
- A custom welcome message is shown on join, with clickable links to the [website](https://hielkemaps.com) and [Discord](https://discord.gg/6RzKxbH).
- Players never take damage; any fire on a player is extinguished immediately.
- Farmland cannot be trampled.
- Players are dismounted from any vehicle when they disconnect.
- Adventure-mode players cannot interact with decorative blocks: flower pots, wooden doors, wooden trapdoors and sweet berry bushes.

### Double jump
Every player can double jump. Pressing the jump key twice in the air launches the player forward and upward, with a cloud particle burst and a bat-takeoff sound. Double jump recharges as soon as the player touches the ground.

### Lobby parkour (`ingame` tag)
Players with the scoreboard tag `ingame` play like on a normal map: they take damage (including fall damage), have no double jump, can't fly (`/fly` is refused and active flight is turned off) and launch pads don't trigger. Hunger stays off. Dying while tagged respawns the player at their own spawnpoint (set with `/spawnpoint`) and keeps the tag. The tag is removed when the player respawns without a spawnpoint, joins, or uses `/lobby`, so lobby rules apply again.

### Launch pads
Stepping on a pressure plate that sits on top of a specific base block launches the player in the direction they are facing, complete with a Breeze sound and gust particles. The plate, base block and launch strength are all configurable (see [Configuration](#configuration)).

### Shop chests
Any chest can be marked as a shop chest. Right-clicking a marked chest runs `/shop` for the player instead of opening the chest. Marks are stored in the chest's persistent data, so they survive restarts.

### Flight for ranked players
`/fly` toggles creative-style flight for players who have the permission. Players without flight enabled keep the double jump instead.

## Commands

| Command | Description | Permission |
|---|---|---|
| `/lobby` (alias `/hub`) | Teleport to the world spawn | – |
| `/fly` | Toggle flight on/off | `hielkemaps.command.fly` |
| `/lobbyplugin reload` | Reload `config.yml` | `lobbyplugin.command.reload` |
| `/lobbyplugin setshop` | Mark/unmark the chest you are looking at as a shop chest | `lobbyplugin.command.setshop` |

## Configuration

`config.yml`:

```yaml
launchpad:
  plate: OAK_PRESSURE_PLATE   # pressure plate material that triggers the launch
  base: GOLD_BLOCK            # block that must be directly below the plate
  strength:
    forward: 3.0              # horizontal launch velocity
    upward: 1.2               # vertical launch velocity
```

Material names must match the Bukkit [`Material`](https://jd.papermc.io/paper/1.21/org/bukkit/Material.html) enum. Apply changes without restarting using `/lobbyplugin reload`.

## Requirements

- Paper **1.21+**
- [CommandAPI](https://commandapi.jorel.dev/) (hard dependency)
- A `/shop` command provided by another plugin, if you use shop chests

## Building

```
mvn package
```

The shaded jar is written to `target/LobbyPlugin.jar`. Drop it into your server's `plugins/` folder alongside CommandAPI.
