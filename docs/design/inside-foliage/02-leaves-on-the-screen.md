# Leaves on the screen

This page is technical: what is drawn over the view with the head in foliage.

## The vignette

One texture per tree, of 8 images, each 160 pixels wide. They are shown one after
the other, 0.8 image per second when still, up to 21 with speed. The view under it
darkens with depth.

It is all there 0.15 block deep, in about 0.1 s, and goes more slowly than it
comes: the other way around, it would trail behind on the way through a tree. It
darkens twice as fast as the view does.

## The leaves that brush past

They stand in the world, not on the screen: 140 at most, in a box of 0.65 block
around the eyes. Turning the head or walking sweeps them the right way with no
rule for it.

```mermaid
stateDiagram-v2
    [*] --> Passing: the eyes move into new space
    Passing --> [*]: out of the box
    Passing --> Falling: the eyes stop, and it can brake on the screen
    Passing --> Fading: the eyes stop, and it cannot
    Falling --> [*]: out of the screen
    Fading --> [*]: 0.25 s
```

- They enter at the far side of the box, as many for each stretch of the way: one
  after the other, never in waves.
- They pass 1.5 times as fast as the eyes. When the eyes slow down, that speed
  follows in 0.12 s and never goes up.
- They show only near the edges: nothing within the middle half of the screen.
- When the eyes stop (under 0.5 block per second), up to 8 fall, by the speed kept
  over the last half second against a run (3.3 blocks per second). Each is given
  the longest braking that keeps it in sight, from 0.2 to 0.03 s. The others
  shrink as they go on.

## Their textures

The mod holds, for each of the 12 trees of the game, a sheet of 4 leaves and a
sheet of the vignette. They hold no colour: each pixel is a place in the
palette of the block, from its darkest colour to its brightest, or a pixel of
its texture for a flower. The colour of the biome is laid over, as on the block.

- **Decision.** The palette is read from the texture in use: a resource pack that
  changes the leaves changes those on the screen.
- **Decision.** The leaves of another mod take the sheets of the oak, with their own
  palette.
- **Decision.** Each painted texture is a `ReloadableTexture` of vanilla, which paints
  itself when it loads. Vanilla loads it again with the resources and frees it:
  no listener, and nothing to forget.
- **Fact.** They were drawn by an AI, and are declared so on Modrinth.

## Where it is drawn

Under vanilla's own overlays, as frost and the pumpkin are: before
`MISC_OVERLAYS` on Fabric, below `CAMERA_OVERLAYS` on NeoForge. NeoForge draws its
layers even when the interface is hidden, so the mod checks it.

## Tests

- Unit tests: at a constant speed, as many leaves per block travelled whatever the
  frame rate; no leaf goes faster once the eyes slow down; none is left 3 s after
  they stop; none in the middle of the screen while passing.
- Unit tests of the painting: a palette of two colours gives the darkest and the
  brightest; a mostly pink block keeps its pink.
- A screenshot test, on Fabric, in an oak and in a cherry tree.
