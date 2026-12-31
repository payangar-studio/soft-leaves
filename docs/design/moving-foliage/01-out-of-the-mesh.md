# Out of the mesh

This page is technical: which leaves blocks leave the mesh of their chunk
section, when, and how no hole and no double shows meanwhile.

## A block's way out and back

| State | The mesh holds it | The mod draws it | Leaves the state when |
|---|---|---|---|
| **Still** | yes | no | Something will reach it within 3 ticks |
| **Leaving** | the one displayed, still | no | A mesh started after the request is displayed |
| **Out** | no | yes, displaced by the springs | Nothing can reach it any more |
| **Coming back** | not the one displayed yet | yes, not displaced | A mesh started after the request is displayed |

A block may be asked for the other way before the mesh is displayed: reached again
while **Coming back**, or no longer reached while **Leaving**. One rule covers every
order: a displayed mesh is only sure when its work started after the last request. An
older one may hold the block or not, because the workers read the set of hidden blocks
as they go: the mod then draws the block over it, not displaced.

- **Decision.** In doubt, drawn twice rather than not at all: a still double coincides
  with the original and cannot be seen, a hole can.

1. Each tick, the mod collects the leaves that the springs, the bodies, the
   projectiles and the eyes can reach within 3 ticks, and in third person those of
   the foliage that [opens before the camera](../inside-foliage/00-overview.md).
   When one of them is still in the mesh, it takes out at once what they can reach
   within 12 ticks: a walk through a wood asks for few rebuilds.
2. Once a second, the blocks that nothing reaches by 0.6 block more go back.
3. The set of hidden blocks is replaced, never changed: the workers that build
   the meshes read it. Then the time is taken, and the sections are marked dirty.
4. A worker builds the section, and asks the model of each block for its quads.
   The model of a hidden block gives none.
5. The renderer says that a section shows a new mesh, and when the work on that
   mesh started. Later than the request: the blocks change state.

- **Decision.** The mod never guesses when a mesh is displayed. A delay is too
  short on a slow computer, where it shows a hole, and too long on a fast one.
- **Decision.** A block out of view is not rebuilt, so it stays where it is until
  the player looks back, or until its chunk is unloaded.
- **Decision.** The model hides a block only from the mesh: the cracks of a block
  being broken, a block in a hand or pushed by a piston ask the same model, and
  get their quads.

## What keeps a drawn block true

A block that is out keeps its quads in memory, with their colour and their
light. The same signal, that a section shows a new mesh, says that one of its
blocks, its light or its biome changed: the quads of its blocks are made again,
and a block that is no longer leaves is dropped at once.

- **Fact.** Vanilla marks the section, and its neighbours when the change is at
  their border, for a block, for light and for biomes; an option of the
  graphics or a resource reload marks them all.
- **Fact.** Vanilla starts the work on a mesh on the render thread, and may drop
  it halfway: the model being asked for its quads proves nothing.

## What each loader does

| Part | Fabric | NeoForge |
|---|---|---|
| Wrap the model of the leaves blocks | `ModelLoadingPlugin`, `emitQuads` | `ModelEvent.ModifyBakingResult`, `collectParts` with the position |
| Say that a mesh is displayed | `LevelRenderer.removeTransientBlocksInSection`, a mixin shared by both | the same |

- **Fact.** Sodium 0.9.4 asks the same models with the same positions, and calls
  the same method of `LevelRenderer`: nothing is specific to it.
- **Decision.** The signal is a mixin. `LevelRenderer` receives the section and
  the time its work started, which is the exact question, from vanilla and from
  Sodium alike. Asking each section every frame needs none, but Sodium does not
  build vanilla's sections. No loader has an event for it.

| Ruled out | Why |
|---|---|
| Hiding the blocks with another block state on the client | The world would lie to collisions, to sounds and to the other mods |
| Moving the vertices of the mesh in the shader of the terrain | It replaces a shader that Sodium and Iris have their own version of |
| Building the whole section apart from the mesh | Thousands of blocks redrawn for the few that move |

## Traps

- An empty section answers that its work started at 0: it holds nothing, so a
  hidden block is out, and one that comes back is not there yet. Asked
  for twice, it is the one asked for: every face of the block is culled.
- The renderer dates the meshes with the clock of the game, `Util.getNanos`, not
  with the one of Java: a request is dated with the same.
- The signal may come from a worker: it is only queued there, and read once per
  frame, before drawing.
- A request made while Sodium builds a section for the first time may be lost: a
  signal older than the request asks again.

## Tests

Client gametests, on Fabric: a screenshot of a tree with its blocks out and
nothing moving is the same as with its blocks in the mesh; a block broken while
it is out disappears; a light placed next to a block that is out lights it. The
same with Sodium.
