# Giant Rubik's Cube

A Minecraft mod that puts a giant Rubik's Cube on your One Block island. Press the button to spin it. Lucky spins give everyone OP loot, and unlucky spins send mobs and traps. When the cube is solved or 30 minutes are up, everyone is teleported to an arena for a deathmatch with a closing border.

This file is for version 1.2.0.

## What you need

| | Needed? | Which version |
| --- | --- | --- |
| Minecraft Java Edition | Yes | 26.4 or 26.4.1. Tested on 26.4.1 |
| Fabric Loader | Yes | 0.20.1 or newer |
| [Fabric API](https://modrinth.com/mod/fabric-api/versions) | **Yes, the only other mod you need** | The one for your Minecraft version, for example `0.170.1+26.4.1` |
| Java | Yes | 25. Most launchers install it for you |
| A One Block mod or map | No | The mod works without one. It hasn't been tested alongside one yet |

**On a server,** only the server needs the mod and Fabric API. Players can join without installing either, because the mod only uses normal Minecraft blocks. Joining from MJLauncher hasn't been tested yet.

**In single player,** put both in your own `mods` folder.

## Install

### Single player (Legacy Launcher)

1. Choose **Fabric 26.4.1** in the version list. Start the game once, then close it.
2. Click the folder icon and open `mods`. Create the folder if it isn't there.
3. Put `rubikcube-1.2.0.jar` and the Fabric API `.jar` in it. If you downloaded a `.zip`, unzip it first.
4. Delete any older `rubikcube` jar.
5. Start Fabric 26.4.1 again.

### Server

1. Back up your world. The cube, button and arena replace whatever is in their place.
2. Put both `.jar` files in the server's `mods` folder.
3. Set `spawn-protection=0` in `server.properties`. Otherwise players who aren't operators can't press a button near spawn.
4. Restart the server.
5. Make yourself an operator by typing `op YourName` in the server console.

## Quick test (about 5 minutes, works alone)

Create a new world: **Creative**, **Superflat**, cheats **on**, difficulty **Normal**. On Peaceful, the unlucky mobs don't appear.

| Step | Type or do this | What should happen |
| --- | --- | --- |
| 1 | `/rubikcube spawn` | A scrambled cube, a small platform and a button appear at 0 100 0 |
| 2 | `/tp @s 0 100 2` | You stand on the platform, next to the button |
| 3 | `/gamemode survival` | Mobs and traps can now hurt you |
| 4 | Try to break the button and the cube | Neither breaks |
| 5 | Press the button | The cube turns for about 4 seconds, slows down and stops. Then you see LUCKY! or UNLUCKY! |
| 6 | Press the button while the cube is turning | Nothing happens, except a message that it is still turning |
| 7 | Press it a few more times | You get both lucky loot and unlucky mobs or traps. Steps left goes down by 1 each time |
| 8 | `/rubikcube status` | Shows spins, steps left and minutes until the deathmatch |
| 9 | `/rubikcube deathmatch` | TIME IS UP! appears. After 10 seconds you are teleported to the arena |
| 10 | Wait 20 seconds in the arena | THE BORDER IS CLOSING! appears and the border starts to move |
| 11 | Stand outside the border | You lose 2 hearts a second. Walk to the center to stop it |
| 12 | Stay alive for 60 seconds after the border starts to move | You win, see fireworks and are sent back |
| 13 | `/rubikcube reset` | The cube is scrambled again and the 30 minutes start over |

If you die during the deathmatch, click Respawn. You watch as a spectator until the match ends, and are then sent back.

## Test with friends

1. Have at least two players online, then run `/rubikcube deathmatch`.
2. Check that everyone is teleported and can fight after 5 seconds.
3. Check that players who die become spectators.
4. Check that the last player alive is announced as the winner and that everyone goes back to where they were.

## Test the timer without waiting 30 minutes

1. Open `config/rubikcube.json` and set `deathmatchMinutes` to `2`.
2. Run `/rubikcube reload`, then `/rubikcube reset`.
3. A warning appears with 1 minute to go. The deathmatch countdown starts when the time is up.
4. Set it back to `30` and run `/rubikcube reload` again.

## The arena: the Cube Colosseum

The arena builds itself during the countdown, high in the sky around 1000 200 1000. By default it is 95 blocks wide and 57 blocks tall, and it replaces anything in that space.

- **Walls:** two rows of giant stickers that look like a scrambled Rubik's Cube
- **Overhead:** a solved Rubik's Cube, 13 blocks wide, with chains and soul lanterns
- **Cover:** four shattered cubes, four archways and low walls around the middle. You can climb the amethyst side of each shattered cube for high ground
- **Floor:** 16 gold starting pads, glowing lines, a ring in the six cube colors and a Rubik's mosaic
- **Middle:** a gold podium, where the border ends
- **Around it:** stands, a colonnade with banners, and eight towers with glowing crowns, all on a floating island

Nobody can break the arena, but players can place blocks inside it and break those again. It is repaired before every match. An invisible wall and ceiling keep fighters in.

## Commands

Everyone can use `status`. The others need cheats or operator rights.

| Command | What it does |
| --- | --- |
| `/rubikcube spawn` | Builds a scrambled cube, with the button at 0 100 0 |
| `/rubikcube spawn here` | Builds it where you are. The block under your feet becomes the button's stand |
| `/rubikcube spin` | Spins the cube without waiting for the cooldown |
| `/rubikcube solve` | Solves the cube and starts the deathmatch |
| `/rubikcube deathmatch` | Starts the deathmatch without solving the cube |
| `/rubikcube reset` | Scrambles the cube and restarts the timer. Also ends a running match and sends everyone back |
| `/rubikcube remove` | Removes the cube and the arena |
| `/rubikcube reload` | Loads your changes to the settings file |
| `/rubikcube status` | Shows how the round is going |

**On a One Block world,** stand on the One Block and run `/rubikcube spawn here`. The button's stand replaces the One Block, so you can't mine it any more.

## Settings

The game creates `config/rubikcube.json` the first time it starts with the mod. After you change it, run `/rubikcube reload`.

| Setting | Default | Meaning |
| --- | --- | --- |
| `originX`, `originY`, `originZ` | 0, 100, 0 | Where `/rubikcube spawn` puts the button's stand |
| `autoSpawn` | false | Build the cube by itself when a world starts without one |
| `stickerSize` | 3 | Size of the colored squares, 1 to 5. Used the next time you build the cube |
| `spinsToSolve` | 12 | Spins needed to solve the cube. Can't be higher than `scrambleMoves` |
| `scrambleMoves` | 24 | Turns used to scramble the cube, 10 to 60 |
| `guaranteedSolve` | true | Set to false to make solving depend on luck, using `progressChance` and `chanceSteps` |
| `luckyChance` | 0.5 | Chance of a lucky spin. 1 is always lucky and 0 is always unlucky, which is handy for testing |
| `chaosBreaksBlocks` | false | Set to true to let unlucky TNT, creepers and Wither explosions destroy your island |
| `deathmatchMinutes` | 30 | Minutes of play until the deathmatch. 0 turns the timer off |
| `borderDelaySeconds` | 15 | Time from the start of the fight until the border moves |
| `borderClosingSeconds` | 180 | Time the border takes to close |
| `borderDamage` | 4 | Damage per second outside the border. 2 is one heart |
| `arenaRadius` | 30 | Half the width of the fighting floor, 24 to 40. The walls, stands and towers add 17 blocks on each side |
| `arenaX`, `arenaY`, `arenaZ` | 1000, 200, 1000 | The middle of the arena. Run `/rubikcube remove` before you change it |
| `starterKit` | false | Set to true to give every fighter iron gear as well as their loot |

## If something goes wrong

| Problem | Try this |
| --- | --- |
| The game says a mod is missing or won't start | Check that Fabric API is in `mods` and matches your Minecraft version, and that there is only one `rubikcube` jar |
| `/rubikcube` is unknown | Check that you started the Fabric version and that the `.jar` is in the right `mods` folder |
| Only `/rubikcube status` works | Turn cheats on, or make yourself an operator |
| Friends can't press the button | Set `spawn-protection=0` in `server.properties` and restart |
| No mobs after an unlucky spin | Set the difficulty to Easy or higher |
| The timer doesn't run | It only counts while somebody is online and a cube is waiting to be spun. After a match, run `/rubikcube reset` |
| Anything else | Look at `logs/latest.log`, or the newest file in `crash-reports` |

## Build it yourself

You need Java 25 (JDK). Run `./gradlew build` in this folder, or `gradlew.bat build` on Windows. The mod is `build/libs/rubikcube-1.2.0.jar`. Ignore the one ending in `-sources`.
