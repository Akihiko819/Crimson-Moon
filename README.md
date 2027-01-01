# The Vigil (Minecraft Java 1.20.1, Forge)

**Status: not yet compiled or playtested.** The build step below is the first real test.

## Get the .jar (free, no programming)
1. Make a GitHub account, then create a new repository.
2. Unzip this project and upload its contents ("Add file > Upload files").
   The `.github` folder is hidden on some computers. If it doesn't upload, use
   "Add file > Create new file", name it `.github/workflows/build.yml`, and paste the file's contents.
3. Open the **Actions** tab, wait for "Build mod" to finish, and download **vigil-jar**.
4. If it fails (red X), copy the error lines from the log so they can be fixed.

(Alternative: install JDK 17 and Gradle 8.8, then run `gradle build`. The jar lands in `build/libs`.)

## Install
1. Install Forge for Minecraft 1.20.1 (47.3.0 or newer).
2. Put the built jar **and GeckoLib 4.4.9 or newer for Forge 1.20.1** in your `mods` folder.

## How it plays
- **Days 1-3:** it only watches, from a distance or through your windows. Stare at it and it leaves.
- **After that:** jumpscares, and hunts when it's dark. Run, break line of sight, last until dawn,
  or hit it hard enough to drive it off. It cannot be killed.
- **You can't just wall it out:** it climbs, smashes doors, glass, bars and fences, breaks boats and minecarts,
  and if boxed in it breaks ordinary walls too. Chests, other containers, obsidian and bedrock are left alone.
  Turn this off with `breakBlocks = false` (or `/gamerule mobGriefing false`).

## Testing (enable cheats)
`/vigil watch` `/vigil window` `/vigil scare` `/vigil hunt` `/vigil skip` `/vigil reset` `/vigil status` `/vigil clear`

## Settings
`config/vigil-common.toml`: days of watching, time between appearances, turn hunts off.
`config/vigil-client.toml`: turn off the full-screen jumpscare face.

## Art
`art/vigil.blend` holds the model and animations (one timeline marker per animation).
Re-export everything with `python3 tools/make_model.py` and `python3 tools/make_sounds.py`.
