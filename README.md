# Giant Rubik's Cube

A server-side Fabric mod for Minecraft 26.4 and 26.4.1. It only uses vanilla blocks, so players can join without installing it.

## Build

You need Java 25 (JDK).

1. Open a terminal in this folder.
2. Run `./gradlew build` (on Windows, `gradlew.bat build`).
3. The mod is `build/libs/rubikcube-1.1.0.jar`. Ignore the `-sources` jar.

## Install on a server

1. Use a Fabric server for 26.4 or 26.4.1 with Fabric Loader 0.20.1 or newer.
2. Put `rubikcube-1.1.0.jar` and the matching Fabric API jar in the server's `mods` folder.
3. In `server.properties`, set `spawn-protection=0`. Otherwise players who are not operators cannot press a button near world spawn.
4. Restart the server and run `/rubikcube spawn`.

Make a backup first. The cube, button and arena overwrite whatever is in their place.

## Commands (operator, except status)

| Command | What it does |
| --- | --- |
| `/rubikcube spawn` | Builds a scrambled cube. The button goes where the One Block is, 0 100 0 by default |
| `/rubikcube spawn here` | The same, but the block under your feet becomes the button's pedestal |
| `/rubikcube spin` | Spins without the cooldown |
| `/rubikcube solve` | Solves the cube and starts the deathmatch |
| `/rubikcube deathmatch` | Starts the deathmatch now, without waiting for the timer |
| `/rubikcube reset` | Starts over with a fresh scramble. Ends a running match and sends everyone home |
| `/rubikcube remove` | Removes the cube and the arena |
| `/rubikcube reload` | Reads the config again |
| `/rubikcube status` | Shows the phase, spins and steps left |

## Settings

`config/rubikcube.json` is created on the first start. After an update, delete it to get the new defaults. The most useful settings:

| Setting | Default | Meaning |
| --- | --- | --- |
| `originX`, `originY`, `originZ` | 0, 100, 0 | Where the One Block is |
| `autoSpawn` | false | Build the cube when the server starts |
| `stickerSize` | 3 | Size of each colored square. 3 gives a 13-block cube with 9x9 colored blocks per face |
| `guaranteedSolve`, `spinsToSolve` | true, 12 | Solved after exactly this many spins |
| `progressChance`, `chanceSteps` | 0.2, 3 | Used when `guaranteedSolve` is false: the chance that a spin completes a step, and how many steps there are |
| `luckyChance` | 0.5 | Lucky or unlucky |
| `chaosBreaksBlocks` | false | Whether event TNT, creepers and Wither explosions destroy the island |
| `deathmatchMinutes` | 30 | Playing time until the deathmatch. Only counts while somebody is online. 0 turns it off |
| `borderDelaySeconds` | 15 | Time from the start of the fight until the border moves |
| `borderClosingSeconds` | 180 | Time the border takes to close |
| `borderEndRadius` | 1.5 | How far from the middle the border stops |
| `borderDamage` | 4 | Damage per second outside the border. 2 is one heart |
| `arenaRadius` | 30 | Half the arena's width |
| `starterKit` | false | Give fighters iron gear as well as their loot |
| `arenaX`, `arenaY`, `arenaZ` | 1000, 200, 1000 | Middle of the arena. Run `/rubikcube remove` before changing it |

## Good to know

- The deathmatch starts when the cube is solved or when the time is up, whichever comes first. `/rubikcube reset` starts the time again.
- With one player online, the match ends by itself 60 seconds after the border starts to move, so you can test it alone.
- A fighter who disconnects has 60 seconds to come back.
- Anyone on the death screen when the match starts watches as a spectator.
- After the match, everyone returns to where they were, in the game mode they had before.
