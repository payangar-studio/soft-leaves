# Storyboard

- Shows: one feature of the mod per clip, in the order of the project page.
- Published on: the Modrinth and CurseForge page, as GIFs. The MP4s are kept for a later trailer.
- Length: 4 to 6 seconds each, looping on a straight cut. No title, no text, no sound.

## Rules for every clip

- The camera does not move, unless the shot says so. Only the body and the leaves it moves differ between the first
  and the last image: the cut of the loop shows less, and the GIF is lighter.
- The clip starts before the body touches the leaves, and ends once they are back in place.
- A block of leaves is at least 30 pixels wide at 640 pixels: the frame is 20 blocks wide at most.
- Same time of day, weather and hidden interface in every recording.

## Where it is filmed

World `clips` of the game's directory of this video, seed 20270102: an alpine meadow at -708 112 934, the camera looking
south to the mountain. The scenes are built there by commands, one at a time, and the player is moved by a script. The
recordings are in `flashback/replays/`, 20 ticks a second. `fall`, `inside` and `inside-2`, dated 15:07 to 15:09, were
tests: none of them is used.

## Shots

Times of day are the ones the replay shows. Cameras: position (the eyes are 1.62 above), point aimed at, field of view.

| # | Composition | What is seen | Recording, ticks | Camera | Seconds | File in `public/` |
|---|---|---|---|---|---|---|
| 1 | `moving` | The player runs along a hedge of flowering azalea, waist-high then over the head: leaves open and swing back | `moving-3`, 58 to 140 | Still: -707.8 112.2 927.4, to -707.8 113.15 934.5, 45 | 4.1 | `moving.mp4` |
| 2 | `inside` | Through the eyes of the player: through a dense yellow poplar without stopping, looking left then right: it gets darker, leaves brush past, and the light comes back at the end | `inside-2b`, 34 to 148, time 8000 | The player's own, interface shown for the leaves of the mod, crosshair hidden by a resource pack | 5.7 | `inside.mp4` |
| 3 | `fall` | The player falls from the sky into a red poplar, leaves burst out of its top, they land below, unharmed | `fall-2`, 38 to 128 | Still: -705.3 114.2 920.5, to -705.3 117.9 933, 58 | 4.5 | `fall.mp4` |
| 4 | `leaves` | A sprint through a cherry tree, then an oak: pink leaves fly, then green ones | `leaves-2`, 42 to 142 | Still: -709 112.9 924.2, to -709 114.1 933, 52 | 5 | `leaves.mp4` |
| 5 | `mobs` | A still hedge. A zombie comes out of it and walks through the camera, which leaves the hedge as it was | `mobs-2`, 82 to 166, time 10500 | Still: -706.8 111.8 927, to -707.8 113 934, 52 | 4.2 | `mobs.mp4` |
| 6 | `shaders` | The run of clip 1, drawn by Complementary Reimagined, with its moving shadows | `moving-3`, 58 to 140, time 12000, under the profile `video-shaders` | Same as clip 1 | 4.1 | `shaders.mp4` |

The leaves of the mod move with the real clock, not with that of the export: without a correction they go too fast for
the image. And through the eyes of a player, Flashback hides their movement from it: the leaves on the screen stay
almost still, unless it is given the speed of the camera, as it was for `inside`. These shots were exported with the clock of the mod advanced by one image at a time, in the running game.

## Output

| File in `out/` | Made with |
|---|---|
| `page-<id>.mp4` | `mod video export page --composition <id>`: 1920x1080, 60 images a second |
| `<id>.gif` | `gif.py`, 640 wide but one: `moving 15 640 256 13`, `inside 12 480 64 14 0.7 5.5`, 480 wide: everything moves in it, `fall 15 640 256 14`, `leaves 15 640 256 14`, `mobs 15 640 256 8`, `shaders 15 640 256 12` |

## Sounds and images

None: nothing but footage of the game.
