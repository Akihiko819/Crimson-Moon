# Crimson Moon (Minecraft 1.21.1: Fabric, Forge, NeoForge)

All three loaders build. Every push also launches the Fabric game on the build server: armour is equipped, the bosses fight and every ability is cast.

## Get the jar files (no programming tools needed)
1. Make a free account on github.com and create a new repository.
2. Unzip this project. Choose "uploading an existing file" and drag in everything inside the `CrimsonMoon` folder.
3. Check that `.github/workflows/build.yml` was uploaded. It is a hidden folder and can get skipped. If it is missing, use Add file > Create new file, type that path as the name, and paste the file's contents.
4. Open the **Actions** tab, wait for "Build mod jars" to finish, and download **crimson-moon-jars**.

Or build on your own computer with JDK 21 installed: run `gradlew build` (Windows) or `./gradlew build` (Mac/Linux).

## Install
Put ONE jar in your `mods` folder, the one matching your loader. Fabric also needs **Fabric API**.

## Controls
- Right-click: use the selected ability
- Sneak + right-click: switch ability
- Hover over the weapon to see all five

## Weapons and abilities (number = cooldown in seconds)
| Weapon | Signature (cooldown s) | Other abilities |
|---|---|---|
| Amatsu-Hizuki | Crimson Moon Severance 35 | Mirage Counter 10, Phantom Blades 12, Echo Draw 8, Horizon Cleave 14 |
| Tsukikage Twin Fangs | Phantom Waltz 18 | Ricochet Fang 7, Lotus of Knives 10, Shadow Anchor (cast twice), Night Execution 16 |
| Gekko Yari | Spear Rain 18 | Moon Javelin 7, Dragoon Dive 10, Spear Cyclone 14, Impaling Path 9 |
| Shingetsu Scythe | Crimson Requiem 25 | Reaping Orbit 8, Soul Chains 12, Wraith Walk 18, Guillotine 14 |
| Kaiki War Maul | Total Eclipse 40 | Titan Swing 8, Orbiting Moons 16, Gravity Reversal 14, Lunar Bastion 30 |

No ability breaks blocks.

## Crafting
Find them in the **Crimson Moon** creative tab, or craft them.
N = netherite ingot, R = redstone block, S = blaze rod, . = empty. Rows are top to bottom.

| Weapon | Top | Middle | Bottom |
|---|---|---|---|
| Katana | . . N | . R . | S . . |
| Twin Fangs | . . . | . N . | . S R |
| Spear | . . N | . S R | S . . |
| Scythe | N N R | . S . | S . . |
| Maul | N R N | N S N | . S . |

## Armour sets
One per weapon, all stronger than netherite (28 armour and toughness 5 against 20 and 3). Wear all four pieces for the bonus; with the matching weapon, abilities also recharge 30% faster.

| Set | Weapon | Full-set bonus | Craft with netherite ingots and |
|---|---|---|---|
| Heavenly Moon | Amatsu-Hizuki | Strength I, Speed I | redstone blocks |
| Moonshadow | Tsukikage Twin Fangs | Speed II, Night Vision | ender pearls |
| Moonlit Dragoon | Gekko Yari | Jump Boost II, no fall damage | amethyst shards |
| New Moon Reaper | Shingetsu Scythe | Regeneration I, Night Vision | bone blocks |
| Eclipse Juggernaut | Kaiki War Maul | Resistance II | obsidian |

## Bosses
Use a sigil on the ground (not on Peaceful). Sigil recipe: a diamond in the middle, one material above, below, left and right.

| Boss | Sigil material | Health |
|---|---|---|
| Akatsuki, the Blood Ronin | redstone block | 300 |
| Shinigami of the New Moon | bone block | 350 |
| The Eclipse Colossus | obsidian | 500 |

## Better Combat
Optional. With the Better Combat mod installed (Fabric or NeoForge), the weapons use its katana, dagger, spear, scythe and hammer attacks.
Right-click still casts abilities.
