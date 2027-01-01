# Soft Leaves

A Minecraft mod for Fabric and NeoForge: leaves no longer block movement.

- **Pass through foliage**, slowed by a drag that grows with your speed. Sneak while falling to dive through it.
- **Softer landings**: the momentum lost in a canopy reduces the fall damage.
- **Living foliage**: leaves rustle, crack when you crash into them, and fly off in the colour of their tree.
- **Inside the canopy**: the view narrows slightly, and the leaves around you stay visible.
- **Mobs** walk through leaves instead of going around them.

The mod is required on the server and on its clients. On Fabric, it needs [Fabric API](https://modrinth.com/mod/fabric-api).

## Settings

The config screen opens from the mod list (with [Mod Menu](https://modrinth.com/mod/modmenu) on Fabric).

| Setting | Default | Range | What it does |
|---|---|---|---|
| Resistance | `1.0` | `0.0` to `3.0` | How hard foliage slows down whatever moves through it. `0` keeps leaves passable without any drag. |

It belongs to the world: the owner of a single-player world changes it in game, a server in `serverconfig/soft_leaves.json` of its world folder. The server sends it to its players.

## Versions

Each Minecraft version has its own branch, named after it.

## Building

With a JDK 25:

```sh
./gradlew build
```

The jars are written to `fabric/build/libs/` and `neoforge/build/libs/`.

## License

[MIT](LICENSE)
