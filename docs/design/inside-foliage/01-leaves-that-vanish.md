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

| Leaves | Vanish closer than | Are whole from |
|---|---|---|
| The faces of the blocks | 0.8 block | 1.7 to 2.3 blocks, by speed |
| The heap | 0.5 block | 1.1 blocks, then vanish from 1.6 to 2.4 |

- The faces around the eyes are crumpled as well: each corner of a quarter of a
  face is moved by up to a quarter of a block, by its place in the world.
  Corners that several faces share move together.
- The heap is 4 planes a block, each with the whole texture, turned and placed by
  the position of the block: always the same for a block, so nothing moves when
  it is made again.
- Leaves come out of the mesh 1 block before the eyes are in, and the heap
  grows from 0.7 block: nothing starts at the border of a block.

- **Decision.** What the shader does is told by the vertex: its alpha says whether
  it belongs to a face or to the heap, and how open its foliage is. Leaves have
  no other use for it.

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
- A screenshot test, on Fabric: the player seen through the foliage before the
  camera, and the heap with the head in a bush.
