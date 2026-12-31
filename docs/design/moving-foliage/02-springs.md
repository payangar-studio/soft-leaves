# Springs

This page is technical: how a body pushes foliage, and how it comes back. In
game, it is what [Moving foliage](00-overview.md) describes.

## The model

`FoliageField` holds at most 32 damped springs, left every 0.4 block along the
way of the bodies. A spring stands at a place, as high as the body that left
it, and holds two things: how far foliage is **open** there, and how far it
**leans**, a vector.

At any point, the displacement is the sum over the springs of a push away from
the spring and of its lean, both fading to 0 at the radius of the spring: half
the width of the body, plus 0.65 block. The sum is then limited, so that a leaf
never goes farther than half a block.

- **Decision.** Springs stand in the world, not on the blocks. Their number
  depends on the bodies, not on the size of the tree, and the leaves of two
  neighbouring blocks move together at the edge they share.
- **Decision.** The springs are simulated on the CPU, once a frame, in steps of
  10 ms at most, and the shader computes the displacement of each vertex. 32
  springs cost less to send than thousands of vertices.

## What pushes

| Who | How |
|---|---|
| A living body | The springs around it share its push. Held, a spring is stiff (320, damping 26): it follows. The push grows over the first quarter of a block, so that touching a bush does not open it at once |
| A projectile | It is gone by the next frame: it strikes the springs along its way since the last one, 1.7 times as hard, for 0.1 s |
| Nothing any more | The spring is loose (90, damping 9): it swings back past its rest, and is dropped once still |

## Values

| Value | Is | What it does |
|---|---|---|
| Opening | 0.5 | How far foliage opens around a walk |
| Force | 0.35 when still, 1.7 at most, half of the way at 3.2 blocks per second | How much of it, by speed |
| Lean | 0.3 at most, half at 7 blocks per second | How far foliage is dragged along |
| Memory of the entry | 0.3 s | How long the speed of the entry is felt |

They come from the prototype, judged in game: a change to them is judged there
too.

## Tests

Unit tests, without the game: a spring let go settles within its time and
passes its rest once; a body that stands still pushes less than one that runs;
no displacement goes past the limit; the displacement is the same on both sides
of the edge of two blocks; a full field leaves no spring for a further strike.
