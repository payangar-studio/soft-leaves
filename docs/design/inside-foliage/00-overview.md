# From inside

What a player sees with the head in foliage, and how foliage opens before the
camera in third person.

## In game

### In first person

- **Foliage looks as from outside**: its leaves stay whole, and only those right
  before the eyes vanish, closer than about half a block. Entering changes nothing
  that was in sight before.
- **Only the foliage the eyes enter changes**: not the leaves a player walks under,
  nor those across a gap of air.
- **Foliage ends where its last leaves are**: from inside, the faces that touch the air
  show too, ahead as below, with the world behind in their holes.
- **The heart of foliage is dark**: only the leaves within 2 blocks of the eyes
  light up, and the view darkens with depth, up to 2.2 blocks from open air.
- **Leaves hold to the edges of the screen**, as frost does in powder snow, as
  soon as the head goes in, and darker in the heart. They never move as a whole, and
  rustle faster with speed.
- **Leaves brush past** as the eyes move: they sweep over the edges of the
  screen the right way, whether the player walks, falls or turns, as many and as
  fast as the eyes go. The middle stays clear.
- **When the eyes stop, they fall**: the leaves that were passing go on with their
  momentum, brake, and swing down, up to 8 after a run, one or so after a step.
  The others shrink away in a quarter of a second.
- The field of view narrows a little, within the "FOV Effects" option, and the
  block the head is in has no outline.

### In third person

- **Foliage opens before the player only while the camera is in it**: its leaves
  vanish pixel by pixel, fewer and fewer towards the body.
- However close the camera is, foliage it is not in stays whole, even when it
  hides the player. Leaves that touch are one foliage.

### Around

- What stands in foliage is in its shade, at the edge a little, in the heart
  half as bright: a player, a mob, an item.
- Each tree has its own leaves on the screen, in the colours of its block and
  of its biome. The leaves of another mod have the shapes of the oak, and
  their own colours.

The view from inside and the opening before the camera do not depend on
`moving_foliage`, which only stills foliage around bodies.

What must never happen:

- the screen full of a colour, or a face against the eyes;
- leaves on the screen that speed up as the eyes stop, or stay there once
  still;
- a leaf that hangs in the air;
- leaves that change look at once as the eyes go in.

## How it is built

| Part | What it does |
|---|---|
| `EyesInFoliage` | Follows the eyes each frame: how far in, how deep, how fast. Never jumps |
| `FoliageSearch` | How deep a point is in foliage, and how much open air lies between two |
| `OuterFaces` | The faces where the foliage around the eyes ends, seen from within |
| `FoliageSight` | In third person, which foliage opens, and how far |
| `LeafScreen` | The leaves on the screen |
| `LeafTextures` | The sheets of the screen, painted in the colours of a block |
| `FoliageShade` | The light of what stands in foliage |

The leaves around the eyes leave the mesh as those that move do, and the same
shader draws them: see [Out of the mesh](../moving-foliage/01-out-of-the-mesh.md).

### Sub-pages

| Page | What it holds |
|---|---|
| [Leaves that vanish](01-leaves-that-vanish.md) | The clearing around the eyes, its light, the opening in third person |
| [Leaves on the screen](02-leaves-on-the-screen.md) | The vignette, the leaves that brush past and fall, their textures |

### Shade

`EntityRenderer` gives each entity its light; the mod dims it by how much of the
body is in leaves, and how deep: 68 % left at the edge, 45 % in the heart.

- **Decision.** It is a mixin on `getPackedLightCoords`, the one place every
  renderer reads. No loader has an event for it.

### Field of view

93 % of it with the eyes in foliage, within the "FOV Effects" option.

- **Decision.** One mixin on `AbstractClientPlayer.getFieldOfViewModifier`, which
  the published versions already have. NeoForge has an event for it, Fabric has
  none: one way for both rather than two.
