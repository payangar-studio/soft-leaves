# Moving foliage

Foliage opens around whatever goes through it, leans the way it goes, and
swings back behind it.

## In game

- **Leaves part around a body**: a player, a mob, up to the 8 nearest within
  16 blocks. They open a little around a body that stands still, and more as it
  goes faster, up to nearly five times as much.
- **They are dragged along** the way the body goes, a fall and a jump included,
  then let go: they swing back past their rest and settle in about a second.
- **The entry is felt**: foliage brakes a body within a few ticks, but opens at
  the speed it came in with, for a third of a second more.
- **Projectiles shake foliage too**, all along their way, up to 32 blocks from
  the camera: an arrow opens a tunnel that closes behind it.
- **Only what is touched moves**: leaves farther than 0.65 block from the body
  stay still, and the rest of the bush with them.
- Moving leaves keep their texture, their colour, their light and their shading.
  Nothing tells them apart from still ones but their movement.

What must never happen:

- a hole, a leaf drawn twice or a flicker as a block starts or stops moving;
- foliage left open with nothing in it;
- a change of colour or of light as a block starts to move.

With `moving_foliage` off, nothing pushes the springs: foliage stays still around
bodies. The view from inside keeps working, and takes its blocks out of the mesh in
the same way.

## How it is built

A chunk's mesh cannot move. The leaves blocks that may move leave it, and are
drawn apart, each frame, until they are still again.

1. Each tick, `MovingLeaves` lists the leaves blocks that a body, a projectile
   or a spring can reach, now or within a few ticks.
2. Those blocks leave the mesh of their chunk section, which is built again:
   see [Out of the mesh](01-out-of-the-mesh.md).
3. Each frame, the bodies push the springs of `FoliageField`: see
   [Springs](02-springs.md).
4. Each frame, the blocks are drawn from quads kept in memory. A vertex shader
   displaces them by the springs: see [Drawing](03-drawing.md).

Everything happens on the client, and nothing crosses the network: a client
already knows where the bodies around are.

### Sub-pages

| Page | What it holds |
|---|---|
| [Out of the mesh](01-out-of-the-mesh.md) | Which blocks leave the mesh, when, and how no hole shows |
| [Springs](02-springs.md) | How bodies push foliage, and how it comes back |
| [Drawing](03-drawing.md) | The quads, the shader, and what changes with a shader pack |
