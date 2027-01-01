# Passing through foliage

Leaves blocks stop nothing any more. Whatever goes through them is slowed
down, is heard, and tears leaves off.

## In game

- **Everything goes through**: players, mobs, items, projectiles, and the
  third-person camera. Mobs choose their way through foliage as if it were
  air. The block can still be aimed at, broken and stood next to: only its
  collision is gone.
- **Foliage brakes**. Each tick in foliage takes away the same share of the
  speed, whatever the speed: what goes twice as fast goes through twice as much
  foliage. An arrow crosses a bush; a fall is caught by a canopy.
- **Buried is slower**: with foliage at both the feet and the eyes, a living
  body is braked 1.8 times as hard.
- **A fall is braked less than a walk**: deep foliage lets a body down at 2.8
  blocks per second. A canopy still takes the harm out of a fall.
- **A jump stays a jump**: the upward speed of a plain jump is not braked, or
  foliage one block deep could not be climbed out of. What is thrown is braked along
  its way instead, and keeps its direction.
- **Diving**: sneaking while falling cuts through, with 30 % of the drag, and
  keeps the whole fall damage. Otherwise the canopy absorbs the fall distance
  as it brakes.
- **It is heard**: rustling, more often and louder with speed; the sound of a
  broken leaves block when something crashes in at 0.5 block per tick or more. Leaves that have
  the sounds of grass, such as oak, get those of cherry leaves: they would pass
  for footsteps. The others keep theirs.
- **Leaves come off** where the body crosses or brushes a face open to the
  air, as many as its size and its speed call for. They keep to the way of
  the body, however slanted: back along it where it enters, on with it where it comes
  out, the faster the farther. A body that comes out from below lets some fall, even
  slowed down, and one that sneaks tears off far fewer. They
  have the colour of their block, are stopped by the air within a second, then
  swing down.

What must never happen:

- a leaf born in the heart of a bush, where nothing opens to the air;
- an arrow stuck in leaves;
- a leaf against the eyes, filling the screen.

| Example | What is seen |
|---|---|
| A player walks into a bush | One or two leaves, a rustle, a walk about a quarter slower |
| A player falls into a canopy from 20 blocks | A burst of dozens of leaves, a crash, a soft landing |
| An arrow goes through a bush | About 9 leaves, and the arrow comes out on the other side |

## How it is built

| Part | Side | What it does |
|---|---|---|
| `LeavesBlockMixin` | both | Gives movers an empty collision shape; `entityInside` calls the passage |
| `BlockCollisionsMixin` | both | The same for the movers that do not name themselves, such as particles |
| `AbstractArrowMixin` | both | An arrow asks its block for a shape outside of any collision: empty for leaves |
| `WalkNodeEvaluatorMixin` | server | Leaves are open to mob paths |
| `FoliagePassage` | both | Once per tick and per entity: measures the movement, brakes, triggers the effects |
| `FoliageDrag` | both | The share of the speed taken away |
| `FoliageEffects` | server | Sounds and particles, sent to the players around |
| `FoliageShedding` | server | Which leaves come off, where, and how they are thrown |
| `soft_leaves:torn_leaf` | both | The mod's particle type, carrying the state of the leaves block |
| `TornLeafParticle` | client | Vanilla's falling leaf, with a flight of its own, in the look of its block |

### Braking

- **Fact.** The client simulates its own player, and the server everything
  else: both must brake alike, hence the `resistance` setting in the server
  scope, sent to the clients.
- **Decision.** The movement is measured from the positions, not read from the
  delta movement: an entity on the ground keeps a residual gravity there.
- **Decision.** The drag of a tick is weighted by the share of its movement
  that was in foliage, sampled every half block: a fast arrow may have reached
  the bush only at the end of the tick.

| What is braked | Share taken each tick |
|---|---|
| A living body on its way | 0.25 |
| A living body falling | 0.195 |
| What is thrown | 0.33 |
| The fall distance, which makes the damage | 0.33 |

Each is then multiplied: buried × 1.8, diving × 0.30, by `resistance`, and never
takes more than 0.95 a tick.

- **Decision.** The way and the fall have a drag each, chosen in game: with one for
  both, a fall nearly stopped in deep foliage, or a walk was hardly slowed down.
- **Decision.** The fall distance keeps the drag of what is thrown: a faster fall
  would otherwise have cost the canopy its soft landing.

### Shedding

The movement of the tick is cut in steps of 0.3 block. At each step, each face
of a leaves block that is open to the air and within 0.25 block of the body
expects a number of leaves: the area in contact, times
`impact × (28 + 70 × impact)` when the body crosses the face, plus 3.5 per
block travelled along it. The impact is the speed across the face, 1.2 at most.
The wider the body, the fewer leaves per block of surface: times the square root of
`0.25 / width`, 1 for an arrow. A body that sneaks counts as half as wide. Coming out
from below counts as an impact of 0.4 at least. At most 84 leaves a tick: past that, every contact gives fewer, in the same proportion.

A leaf leaves at `0.03 + 0.4 × speed^1.5` blocks per tick, 0.45 at most, give or take
40 %.

- **Decision.** These values were judged in game: a change to them is judged there too.
- **Decision.** Only the server decides: everyone around sees the same leaves.
- **Decision.** The leaves are a particle type of the mod, which carries the
  block state, as vanilla's block particles do. The client reads the look from
  it: the sprites of the falling leaf of that block, and its colour at that
  place, which only the client knows. Leaves of another mod with no tint and no
  falling leaf of their own fly in their colour on a map.

| Ruled out | Why |
|---|---|
| Sending vanilla's falling leaves, and changing them on arrival | Two injections into vanilla's particles, and a colour of 0 to mean "ask the block" |
| One particle type per tree | The leaves of other mods would lose their own falling leaf |

### The flight of a leaf

`TornLeafParticle` extends vanilla's `FallingLeavesParticle`. It starts with the
speed given by the server, loses 12 % of it each tick, falls at about a block
per second, and swings from side to side once slow: the swing grows over the
first 12 ticks. Thrown against a ceiling, it falls back. It is not drawn within 0.6
block of the eyes.

### Mixins

| Mixin | Why nothing else does it |
|---|---|
| `LeavesBlockMixin` | The collision of a block is asked to its class; an event per collision exists on no loader |
| `BlockCollisionsMixin` | A particle asks for collisions without naming itself, as does a question about the shape of the block |
| `AbstractArrowMixin` | The arrow asks for the shape with no mover, and gets the full cube |
| `WalkNodeEvaluatorMixin` | Vanilla tests the class of leaves before asking the block |
| `EntityMixin` | The state of a passage lives and dies with its entity; nothing is saved |
| Three accessors, from a block to its falling leaf, and from the particle engine to its sprites | Read only; the three fields are private |

### Tests

Server gametests, on Fabric: a jump in foliage, leaves that come off the
faces, never inside, by size and by speed, arrows that go through, distances
crossed at several speeds. On NeoForge: a fall, a jump and an arrow, for what depends
on the loader. Client gametest, on Fabric: the colour of the leaves.
