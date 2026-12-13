---
version: 2
name: "Midnight Categorical SmartHub"
platform: "Android, Jetpack Compose"
scope: "SmartHub Android phone app only"
colors:
  background: "#0F0F11"
  surface: "#1A1A1C"
  surface-alt: "#27272A"
  on-surface: "#FAFAFA"
  on-surface-variant: "#A1A1AA"
  border: "#3F3F46"
  primary: "#F7A5A5"
  on-primary: "#1A1A1A"
  secondary: "#8E99F3"
  on-secondary: "#1A1A1A"
  accent: "#FCE570"
  on-accent: "#1A1A1A"
  success: "#4ADE80"
  error: "#EF4444"
  chart-violet: "#C084FC"
  chart-coral: "#FF8577"
typography:
  display: "Space Grotesk, 30sp, weight 900"
  headline: "Space Grotesk, 20-24sp, weight 700-900"
  body: "Plus Jakarta Sans, 14-16sp, weight 500"
  label: "Plus Jakarta Sans, 12sp, weight 700, uppercase, tracking 0.12em"
  metadata: "Plus Jakarta Sans, minimum 12sp, weight 500"
  numeric: "Space Grotesk, 24-36sp, weight 900"
  mono: "JetBrains Mono, 12sp, weight 500, only for tabular values"
shape:
  small: 4dp
  medium: 12dp
  large: 16dp
  card: 24dp
  pill: 999dp
spacing:
  xs: 4dp
  sm: 8dp
  md: 12dp
  lg: 16dp
  xl: 20dp
  2xl: 24dp
  3xl: 32dp
  screen-gutter: 16dp
  card-padding: 20dp
  section-gap: 16dp
---

# Midnight Categorical SmartHub

## Design Read

Reading this as: an Android vehicle-companion app for checking navigation,
media, weather, and device connectivity while stationary, with a bold
categorical dark visual language. Dial: ENERGY 3 / RHYTHM 2 / MOTION 1.

## Product direction

Use the near-black surface stack and categorical palette as the requested
SmartHub identity. The interface serves real app information and actions, not
an analytics or fitness dashboard. Design for comfortable phone use while
parked; do not imply that interacting with the phone while riding is safe.

Dark mode is the selected visual direction for this design. Validate text and
controls on a phone in daylight and low light. Do not make claims about glare,
night vision, or riding safety without testing.

The Android app and the TFT are separate interfaces. This file defines Android
phone UI only; it is not a TFT layout or a firmware specification.

## Color roles

The palette is owner-selected and intentionally categorical. A color is used
only when its role is real and consistent, never as decoration or as the sole
way to identify a state.

- `primary` coral marks SmartHub's main action and selected destination.
- `secondary` periwinkle identifies a secondary feature category such as media
  when that distinction helps scanning.
- `accent` yellow marks a real warning or an action needing attention.
- `success` mint marks a verified healthy or completed state.
- `error` red marks a real failure or blocked action.
- `chart-violet` and `chart-coral` are reserved for distinct, real chart
  series. The current app has no chart that requires them, so do not display
  them until such a feature exists.
- Weather, location, BLE, Wi-Fi, and internet states must retain their real
  source and freshness. A color must not imply a connection or live reading
  that has not been verified.

The charcoal layers create the reading surface; categorical colors separate
meaningful states and features. Do not fill whole screens or ordinary cards
with saturated colors. Keep text and icon labels alongside status colors.

### Contrast

The initial palette pairs were checked against the dark surfaces. Examples:

- `on-surface` on `background`: 18.34:1.
- `on-surface-variant` on `surface`: 6.78:1.
- `error` on `surface`: 4.62:1.
- `on-primary` on `primary`: 9.02:1.

These are palette calculations, not a claim that every rendered component
passes. Recheck actual text size, alpha, disabled states, and component
combinations against WCAG AA when implementing UI.

## Typography

Space Grotesk carries screen headings and important real values. Plus Jakarta
Sans carries body copy, controls, and metadata. JetBrains Mono is limited to
values where tabular alignment improves comparison.

Short section and category labels use uppercase with tracking as an
owner-selected editorial motif. Keep error explanations, navigation
instructions, dynamic status sentences, and other longer content in sentence
case with normal tracking. Essential information must not rely on 10sp text;
use at least 12sp for supporting metadata and 14sp or larger for body copy.

Bundle selected fonts as local Android resources and verify their licenses.
Do not load fonts from a web service at runtime. If a font is not packaged,
use the platform sans-serif fallback rather than silently depending on it.

## Layout and hierarchy

Every screen has one clear focal point. The Home screen may use a compact
two-column status-tile arrangement for real SmartHub information, such as
current connectivity or weather. This is an owner-approved exception to the
usual R-05 warning against default bento layouts: it supports scanning
independent, verified status categories on Home. Do not carry the tile mosaic
into Navigation or repeat it on every screen.

- **Home:** prioritize current, sourced information and connection freshness.
  Show only values the app actually has. Unknown, stale, or unavailable data
  must be labelled honestly.
- **Parking sensors:** show only the latest received RFID, vibration, or
  vehicle-GPS event with its receive age. A vibration event is not proof of
  theft; never present an unreceived sensor state as quiet, armed, or healthy.
  Keep the event beside connection status so its BLE context is clear, and
  keep RFID UIDs and exact vehicle coordinates out of the summary.
- **Navigation:** prioritize destination, route instructions, distance/time,
  route source, and the action to send a route snapshot to ESP32. Keep this
  screen focused; it is not continuous navigation or a vehicle GPS view.
- **Media:** show actual media-session information and available controls.
  Do not imply that lyrics or playback metadata are available when they are
  not.
- **Diagnostics:** group real BLE, local Wi-Fi, and permission states around
  the action that can resolve them. Keep technical detail secondary.

Use tonal surfaces and hairline borders to separate cards. Cards are flat.
The only allowed colored aura is a restrained focus treatment on one primary
action when it improves hierarchy. Do not add a chart, achievement, avatar,
profile photo, or activity feed unless the product has that real feature and
data.

## Components and interaction

- Cards use `surface`, a 1dp `border`, and 24dp corners. No routine shadow.
- Primary and secondary buttons have a minimum interactive area of 48dp in
  both dimensions. The 36px secondary-button size from the source draft is
  intentionally not retained because it falls below the touch-target
  requirement.
- Inputs use a visible label, a clear focus treatment, and a minimum 48dp
  interactive height.
- Navigation items have a visible selected state using shape or weight as
  well as color. Every item leads to a real screen.
- Pressed, focused, disabled, loading, and error states must be distinguishable.
- Use Compose semantics and content descriptions for controls and icons.
- Use the repository's existing native icon assets where they fit. Solar bold
  glyphs are a visual reference only; HTML `iconify-icon` tags are not Android
  components and do not authorize a new dependency.

## Data and states

Every data-driven screen accounts for loading, empty/unavailable, stale, and
error states. Explain what happened and the next useful action. Do not invent
statistics, route details, location, user profiles, or device state.

BLE connected, ESP32 Wi-Fi connected, local HTTPS verified, and internet
available are different states. Keep them distinct and show source and age
when freshness matters. A recent report is not proof of a current connection.

Navigation coordinates from the phone are not vehicle GPS. A route accepted
over BLE is not proof of continuous guidance. Label the actual source and
scope of each piece of data.

## Motion

MOTION 1 means short, functional transitions only. Motion may confirm a
selection or state change; it must not decorate every card or draw attention
away from navigation and status. No endless pulsing, floating, or bouncing.
Respect Android's reduced-motion preference.

## Native implementation notes

This design system targets Kotlin and Jetpack Compose. Express dimensions in
`dp`, text in `sp`, and colors through the app theme. The HTML, Tailwind,
CSS, and Iconify examples in the supplied draft are not implementation
instructions for this project.

Keep the visual design separate from the BLE message contract and firmware
behavior. UI work must not imply a feature is supported unless its existing
implementation and data source confirm it.

## Owner decisions

- **R-05 layout override, 2026-12-13:** retain two-column status tiles on Home
  to compare real, independent SmartHub statuses at a glance; do not use a
  generic mosaic on other screens.
- **R-06 typography choice, 2026-12-13:** retain uppercase, tracked short
  labels as the editorial identity motif; keep dynamic and explanatory text
  in sentence case for readability.
- **R-29 palette choice, 2026-12-13:** retain categorical hues because each
  has an assigned feature, warning, success, error, or chart role. Reserved
  chart colors stay unused until real chart data exists.
