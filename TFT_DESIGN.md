# SmartHub TFT design

## Design read

Reading this as: a compact vehicle companion display for navigation, device
status, and media metadata, with a high-contrast instrument-panel style.
Dial: ENERGY 2 / RHYTHM 2 / MOTION 1.

This direction applies only to the 480 x 320 ILI9488 TFT. The Android
direction in [DESIGN.md](./DESIGN.md) remains separate.

## Visual decisions

- Graphite background and solid panels keep the screen visually quiet while
  separating information groups.
- Amber marks the next navigation instruction and the orientation control.
  It draws attention to the immediate interaction without coloring every
  panel.
- Teal identifies route geometry. Green and red identify real success and
  error states, not decorative highlights.
- Built-in TFT_eSPI fonts avoid extra font assets and keep the labels legible
  within the display's fixed resolution. Larger type is reserved for the
  current instruction and key values.
- Rounded panels group related data. Their borders stay subtle so the screen
  hierarchy comes from content, not elevation.
- The three pages keep their existing purpose: navigation, status, and media.
  Each orientation rearranges those same data rather than removing features.
- Demonstration values are marked as examples on every page, separate from
  live BLE status.
- Status groups phone and network together, then location and weather together.
  The compact grouped-row structure takes inspiration from mobile system
  status screens without copying an iPhone skin; it makes related readings
  easier to scan on the small panel.
- TFT interface labels and controls use English. Incoming notification,
  media, network, and weather content keeps the language supplied by its
  source.
- Navigation currently draws route vectors only. The large map canvas is kept
  separate from its compact instruction and route-summary overlays so a tile
  layer can be added behind the route later. Map tiles are not implemented.
- Rotation stays still. A user can change it with the footer control, and the
  setting is stored for the next boot. Its touch target matches the visible
  button in both orientations.

## Layout and interaction

The vector route canvas is the dominant area in both orientations. A compact
next-turn panel sits over its upper edge and a smaller remaining-route panel
overlays the lower edge. Portrait preserves the map as the focal point rather
than stacking full-width navigation cards above it.

Status uses two grouped sections. Landscape places device and live-context
groups side by side; portrait stacks them. Media metadata stays on one page in
both orientations.

Swipe left or right changes pages in landscape. Swipe up or down changes
pages in portrait. Tapping the footer orientation control changes orientation;
its hitbox matches the visible button in both orientations. The swipe cooldown
applies to page gestures, not the orientation control. The current touch
calibration was measured in landscape and transformed for the ILI9488 portrait
rotation. The user confirmed that tapping the portrait orientation button
returns the display to landscape and verified that portrait swipe-up/down
navigation follows the intended direction.

BLE protocol, incoming data fields, page purposes, and display/touch wiring
remain unchanged by this visual redesign.
