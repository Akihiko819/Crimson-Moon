# The Drenched (Minecraft Java 1.20.1, Forge)

**Status: compiles successfully, not yet playtested.**

## Download
Open the `download` folder, click the `.jar`, then click the download button.
GitHub rebuilds it after every push.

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
`/drenched watch` `/drenched window` `/drenched scare` `/drenched hunt` `/drenched skip` `/drenched reset` `/drenched status` `/drenched clear`

## Spawn egg
In the creative menu under Spawn Eggs. An egg-spawned one stands and stares; hit it in survival and it hunts.

## Block breaking
`/drenched breakblocks` flips it; add `on` or `off` to set it.

## Settings
`config/vigil-common.toml`: days of watching, time between appearances, turn hunts off.
`config/vigil-client.toml`: turn off the full-screen jumpscare face.

## Art
`art/vigil.blend` holds the model and animations (one timeline marker per animation).
Re-export everything with `python3 tools/make_model.py` and `python3 tools/make_sounds.py`.
