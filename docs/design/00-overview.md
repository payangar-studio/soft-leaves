# Soft Leaves: design

What the mod does and why, decided before the code. The code follows these
documents; this branch does not follow the code.

These Markdown files are the design for agents. The HTML pages next to them
are the same design as a wiki for developers, built by the `mod-wiki-design` skill:
this document becomes its home page (`index.html`), each feature a folder
whose `00-overview.md` becomes its page, and each other document a sub-page.
Edit the documents, never the pages by hand.

## In game

Leaves no longer stop you. You go through a bush, which slows you down, parts
around you and closes behind; you see its heart with your head in it; and you
tear leaves off as you come out.

## Features

| Feature | In game | Runs on |
|---|---|---|
| [Passing through foliage](passing-through/00-overview.md) | Leaves stop nothing: they slow down, are heard, and come off | Both sides |
| [Moving foliage](moving-foliage/00-overview.md) | Foliage opens around bodies and projectiles, and swings back | Client |
| [From inside](inside-foliage/00-overview.md) | A heap of leaves around the eyes, leaves on the screen, foliage that opens before the camera | Client |

## The bricks

Each one is an issue and a pull request, and can be released alone. The behaviour
is that of the prototype judged in game (`spike/moving-foliage`), which is thrown
away once the last one is done.

1. **What passes tears leaves off**: arrows go through, drag equal at every speed,
   leaves by size and speed, in the colour of their block.
2. **Foliage moves**: out of the mesh, springs, shader, on both loaders.
3. **From inside**: the heap, the opening in third person, the leaves on the screen,
   the shade.
4. **Shader packs**: the same with Iris.

## Mods to keep working

| Mod | What it does to the mod |
|---|---|
| Sodium | Builds and draws the chunks its own way. It asks the same models and gives the same signals: no code for it |
| Iris | With a shader pack, replaces the shaders of the game, and draws no pipeline it does not know: brick 4 |
| Lithium | Replaces vanilla's collision loop: leaves are passable on the block, which it still asks |

## Principles

- **The event of a loader before a mixin.** A mixin stays only when at least one of
  the two loaders has no event for the same thing, and vanilla no way: one mixin in
  `common` then serves both. Each one is listed in the page of its feature, with its
  reason.
- **Common before the loaders.** An entrypoint registers events and calls `common`.
- **Nothing invented for one tree.** What a leaves block looks like is read from its
  texture and its colour: the leaves of other mods work.

## Config

| Key | Default | Range | Side | Effect |
|---|---|---|---|---|
| `resistance` | 1.0 | 0 to 3 | server | How hard foliage brakes |
| `moving_foliage` | on | | client | Whether foliage moves around bodies. The view from inside does not depend on it |
| `leaves_on_screen` | on | | client | Whether leaves are drawn over the view from inside |

- **Decision.** No setting for the strength, nor for the look from inside: they were
  there to choose between proposals, and the choice is made.

## Sides

`mod.toml` sets the side to `both-required`: a client that would still collide with
leaves would be pulled back by the server at each step. The server tells the
clients its `resistance`, and sends the leaves that come off as particles.
Everything about moving foliage and the view from inside is the client's alone.

## Glossary

| Word | Means |
|---|---|
| Foliage | Leaves blocks that touch |
| Mesh | The geometry of a chunk section, built once and drawn until it changes |
| Out | Of a leaves block: left out of the mesh, drawn by the mod each frame |
| Spring | What holds how far foliage is pushed at a place |
| Heap | The leaf planes that replace the faces around the eyes |

## Open questions

- What opens the foliage pixel by pixel with a shader pack? See
  [Drawing](moving-foliage/03-drawing.md#with-a-shader-pack).
