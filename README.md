# Animated Maps

**English** | [Русский](README_RU.md)

## About

**Animated Maps** turns your map arts into animations. Save each frame on its own map, combine the maps one by one at the cartography table, hang the result in an item frame and it plays like a GIF.

The mod is only needed on the server or in singleplayer.

https://github.com/user-attachments/assets/ddbb4c59-ba29-4903-abf1-ed51c54671c8

## Features

### Cartography Table

- Top slot - the first frame, bottom slot - the next frame. The result is an Animated Map
- Put the Animated Map back in the top slot and add the next frame, as many times as you like (up to 64 frames)
- Shift+click puts a map into the bottom slot when the top one is taken
- Animated map + empty map makes a copy of the animation
- The frame map is used up, like a crafting ingredient

### Item Frames

- Works in normal and glow item frames
- All animated maps play in sync, so several frames on a wall make one large GIF
- The pictures of all frames are sent to nearby players in advance, so the animation does not flicker

### Commands

Hold an animated map in your main hand:

- **/animatedmap info** - frames, speed and map ids
- **/animatedmap speed &lt;ticks&gt;** — this map's speed (20 ticks = 1 second)
- **/animatedmap speed default** — back to the speed from the config
- **/animatedmap pop** - take off the last frame and get it back as a normal map

### Config

`config/animated-maps.properties`:

- **ticks-per-frame** — default speed, `4` (5 frames per second)
- **max-frames** — most frames in one map, `64`
- **send-distance** — distance in blocks for sending pictures in advance, `128`
- **language** — `en`, `ru` or `auto`, `en` by default
