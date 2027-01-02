# Leaves that vanish

This page is technical: how leaves disappear around the eyes and before the
camera, without a face ever popping.

## Pixel by pixel

Each pixel of the leaves' texture has a fixed place in an order that looks
random. The fragment shader works out what is left of the leaves at a point,
from 0 to 1, and drops the pixels whose place is beyond it. Whole pixels of the
texture vanish one after the other: there is no transparency, so nothing to
sort, and leaves stay leaves.

## Around the eyes

| The eyes | Leaves vanish closer than | Are whole from |
|---|---|---|
| Out, or just going in | 0.1 block | 0.35 block |
| Half a block deep or more | 0.3 block | 0.9 block |
| The same, for the camera in third person | 0.4 block | 2.4 blocks |

- The distances go from the first line to the others as the eyes go in, over half a
  block of depth and 0.12 s. Before, they are shorter than the way to the leaves over
  a player who walks under them: those never change.
- A block opens by how much open air lies between its middle and the eyes: fully with
  none, not at all with a block of it. A trunk is not open air, a fence is. It closes
  over 0.15 s, for the leaves in between may be broken all of a sudden.
- The leaves within 2 blocks of the eyes light up, less and less with distance, as
  the eyes come closer than 0.35 block to leaves. Dark leaves light up, bright ones
  do not change: the edge of foliage stays as it was.
- Leaves come out of the mesh 1 block before the eyes are in: nothing starts at the
  border of a block.

- **Decision.** What the shader does is told by the vertex: its alpha says whether
  the block is still, and otherwise how far its foliage opens, out of 100. Leaves have
  no other use for it.

| Ruled out | Why |
|---|---|
| A heap of leaf planes instead of the faces, and crumpled faces | It could not appear unseen: everything seemed to turn into something else as the eyes went in |
| Lighting up the whole heart | From inside, foliage looked lit by nothing |

## Where foliage ends

- **Fact.** The game draws a face from its outer side only. Between two leaves blocks,
  each shows its face to the other. Where foliage meets the air, nothing faces the
  inside: the last block looked missing.

`OuterFaces` finds, each tick, the leaves around the eyes with a side where there are
no leaves. The faces on those sides are drawn a second time, turned to the inside, over
the mesh: no block leaves it for that. They are 0.004 block inside, for snow, a slab or
glass may have a face in the same plane. Against a full block, the game makes no face.

| They appear | How |
|---|---|
| As the eyes go in | With the leaves of the edges of the screen, over 0.15 block. None from outside |
| As they come closer | From 4.5 blocks, whole within 3 |
| Right before the eyes | They vanish as the other leaves do |
| Across open air | Never: the leaves there belong to another foliage, by the rule above |

- **Decision.** First person only: in third person, foliage opens before the camera.
- **Decision.** They keep their holes when the graphics options fill those of leaves:
  the eyes would be in a closed box.

| Ruled out | Why |
|---|---|
| The inner side of every face | Two faces in the same place between two blocks, and some popped up as the eyes came closer |

## Before the camera

`FoliageSight` finds, each tick, the leaves in a box around the line from the
camera to the player, 5 blocks wider on each side, and groups those that touch:
each group is one foliage.

1. The distance of a foliage is that of its closest block to the camera.
2. The one the camera is in opens, over 0.4 s, for the camera itself may jump. It
   closes once the camera is 0.25 block out: right at the edge, it would blink.
3. The others stay closed. Their leaves leave the mesh from 3.7 blocks, soon
   enough for a camera that turns fast, with nothing to see.
4. The shader opens a cone, from 0.8 block wide at the camera to 2.6 around the
   middle of the body, thinner and thinner towards the axis.

| Ruled out | Why |
|---|---|
| Opening foliage as the camera comes close, from 3 blocks | The player asked for whole leaves until the camera is really in them |
| Opening every foliage on the line of sight | A bush far behind the first one opened for no visible reason |
| Making leaves transparent | They must be sorted, and shader packs treat them as glass |
| Moving the camera closer | Vanilla's way, which the mod removed on purpose: leaves stop nothing |

## The outline of the block aimed at

With the eyes half in foliage or more, the outline of a leaves block is not
drawn: it would be a cube around the eyes. `BEFORE_BLOCK_OUTLINE` on Fabric,
`ExtractBlockOutlineRenderStateEvent` on NeoForge.

## Tests

- Unit tests on the groups: two trees whose leaves touch open together; another on the line stays
  closed; closed however close the camera is, steady at its edge; no opening goes faster than its 0.4 s.
- Unit tests on the eyes and on the open air between two points: nothing jumps.
- Unit tests on the outer faces: none from outside nor across open air, and they appear little by little.
- Client gametests, on Fabric, with a shader pack too: from the last block, ahead and below, the world
  behind shows in the holes of the outer face only.
- Client gametests, on Fabric: leaves across a gap of air and leaves walked under do
  not change; the player is seen through the foliage before the camera.
