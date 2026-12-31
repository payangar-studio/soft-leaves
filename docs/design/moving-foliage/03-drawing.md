# Drawing

This page is technical: how the blocks out of the mesh are drawn each frame.

## A frame

1. The loader's event for custom geometry calls `MovingLeaves`: `COLLECT_SUBMITS`
   on Fabric, `SubmitCustomGeometryEvent` on NeoForge. Both come at the same
   point of the frame, in the solid pass.
2. The queued signals of displayed meshes are read, and the states of the blocks
   follow ([Out of the mesh](01-out-of-the-mesh.md)).
3. The springs move on ([Springs](02-springs.md)), and are written to a texture of
   4 × 33 pixels, four floats each: a line for the view, then one per spring.
4. The quads of each block out are given to a render type of the mod, relative
   to the camera. Two render types: with holes, and full when the graphics
   options make leaves opaque.
5. The vertex shader adds the displacement of each vertex.

- **Fact.** Vanilla's render types carry textures and nothing else. Proved in
  game on the Vulkan backend: with the springs in a texture, the image is the
  same, pixel for pixel, as with the displacement computed on the CPU.
- **Decision.** The springs go through a texture for that reason: the drawing
  injects nothing, and nothing in vanilla's render loop knows about the mod.
- **Decision.** The fragment shader samples the atlas as the terrain's does, with
  a copy of the sampler of the terrain, read through an accessor. Sodium lets the
  player choose its filter: any other sampler changes the edges of the pixels of a
  leaf as it leaves the mesh.

| Ruled out | Why |
|---|---|
| A uniform buffer | It needs an injection into the draw of every render type |
| Displacing the vertices on the CPU | It costs more with each block, and cannot make leaves vanish pixel by pixel |
| A mesh kept on the GPU | The blocks change all the time, and are a hundred at most: 0.15 ms of CPU a frame |

## The quads of a block

They are made by the renderer that builds the meshes, from the model the mod
wrapped: same faces, same tint, same light, same ambient occlusion as in the
mesh. Each face is kept twice: whole, for a block that nothing pushes, and cut
in four, for it to bend. The cut follows the diagonal the game splits the face
along, so that it changes no shade.

A record holds each vertex: position, texture, colour, light. Colours and light
are integers, kept apart from the floats.

## What the loaders give

| What | Fabric | NeoForge |
|---|---|---|
| The pipelines, registered so that a reload builds them | `RenderPipelines.register` | `RegisterRenderPipelinesEvent` |
| The frame | `LevelRenderEvents.COLLECT_SUBMITS` | `SubmitCustomGeometryEvent` |
| The tick | `ClientTickEvents.END_CLIENT_TICK` | `ClientTickEvent.Post` |
| The quads of a block | Its `Renderer`, which Sodium replaces | Vanilla's `ModelBlockRenderer` |

- **Fact.** Fabric's renderer does not shade quite like vanilla's: some corners
  come out lighter or darker.
- **Fact.** Where biomes meet, Sodium blends the colour of some leaves from corner
  to corner in its meshes, and nowhere else: the mod does the same when Sodium is
  there.
- **Decision.** Leaves that a resource pack or a mod makes translucent stay in the
  mesh, still: the pipelines of the mod do not blend.

- **Decision.** Everything else is in `common`. The loaders' entrypoints register
  these events and call it: events rather than one shared mixin each.
- **Fact.** Vanilla keeps `RenderPipelines.BLOCK_SNIPPET` and `RenderType.create`
  private, and both loaders open them: the entrypoints hand them over.

## With a shader pack

- **Fact.** Iris does not draw a pipeline it does not know, and replaces both
  shaders of one that is given a program of the pack.
- **Decision.** Until the last brick, foliage stays still, in the mesh, while a
  pack is in use: never a hole.
- **Decision.** Then the vertices are displaced on the CPU, and given to vanilla's
  render types for moving blocks, which Iris draws with the program of the
  terrain. The block's id is given too, or the leaves would lose the material
  and the wind of the pack; and the blocks out are drawn in the shadow pass, or
  they would lose their shadow.

**Question**, for that last brick: what opens the foliage pixel by pixel with a
pack, as [From inside](../inside-foliage/00-overview.md) needs?

| Answer | What it changes |
|---|---|
| Copies of the leaves textures with fewer and fewer pixels, in the block atlas | Uses little of Iris. The opening goes by steps, a quarter of a face at a time |
| The mod's code added to the program of the pack | The same look as without a pack. Four mixins into the insides of Iris, which any of its versions can break |

## Tests

- On Fabric, a hedge drawn by the mod is compared, pixel by pixel, with the same in
  the mesh, by day, by night, with opaque leaves; then a body moves it, and an
  arrow. The same with Sodium. No reference image: both are taken in the same run.
- On NeoForge, no client gametest exists. The boot self-test builds the
  pipelines, so a shader that does not compile fails it. The look is checked by
  a person, in game.
