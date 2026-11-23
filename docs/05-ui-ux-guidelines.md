# UI/UX Guidelines

The project owner's explicit instruction: *"Built the UI looks like a SaaS
Startup AI Glorious anti-slop."* This is a real evaluation criterion, not
decoration. Default JavaFX Modena styling (gray buttons, default system
font, boxy `Alert` dialogs) is **not acceptable** as a final state —
treat it the way you'd treat failing unit tests.

> **Revision (design reference `image.png` at repo root, supersedes the dark-first direction below):**
> the shipped UI is a *light full-window console* — near-black ink,
> soft grays, fully-round pills, 14–28 px radii, one blue accent, Inter + JetBrains Mono (bundled, OFL).
> Layout: breadcrumb top bar of pills → translucent sidebar (section labels, outlined icons, gray active item)
> → white main panel (large title, gray subtitle, white cards holding a gray inset of white rows with icon
> tiles, wide gray pill buttons, segmented control, blue bar chart). Tokens live in
> `weshare-common/src/main/resources/com/weshare/ui/weshare.css`. Everything else in this file (screen
> inventory, interaction rules, "avoid" list) still applies.

## Reference aesthetic

Think **Linear, Vercel, Raycast, Stripe Dashboard** — modern dev-tool SaaS
products circa 2024–2026. Characteristics to emulate:

- **Dark-first** theme (a light theme is optional/secondary if time
  allows, but dark is the primary target — it photographs/demos well and
  is the dominant convention for this aesthetic).
- Generous whitespace, clear visual hierarchy, restrained color palette
  with **one accent color** used sparingly and intentionally (primary
  buttons, active nav item, progress bars, focus rings).
- Flat or near-flat surfaces with subtle elevation via soft borders
  (`1px solid` low-contrast color) rather than heavy drop shadows —
  shadows, if used, should be soft and low-opacity.
- Rounded corners (consistent radius, e.g. 8–12px) on cards, buttons,
  input fields.
- A real type scale: distinct, consistent sizes/weights for page titles,
  section headers, body text, captions/metadata — not everything at
  default 13px.
- Monospace font for anything code/ID/access-code-like (the group access
  code, file checksums if shown) — reinforces the "technical SaaS tool"
  feel and makes codes easy to read/copy accurately, which matters since
  students will be typing them.

## Design tokens (put in a shared stylesheet both apps include)

Suggested starting palette (dark theme) — adjust tastefully but keep this
structure:

```css
/* design-tokens.css — included by both admin-app and client-app */
.root {
    -color-bg:            #0B0D12;   /* app background */
    -color-surface:       #12151C;   /* card/panel background */
    -color-surface-alt:   #171B24;   /* hover/alt surface */
    -color-border:        #232838;   /* subtle borders */
    -color-text:          #E6E8EC;   /* primary text */
    -color-text-muted:    #8B93A7;   /* secondary/caption text */
    -color-accent:        #6E5BFF;   /* primary accent — buttons, active states */
    -color-accent-hover:  #8273FF;
    -color-success:       #34D399;   /* completed downloads, connected status */
    -color-warning:       #FBBF24;
    -color-danger:        #F87171;   /* errors, invalid code */

    -radius-sm: 6px;
    -radius-md: 10px;
    -radius-lg: 16px;

    -font-family: "Inter", "Segoe UI", -apple-system, sans-serif;
    -font-family-mono: "JetBrains Mono", "Consolas", monospace;
}
```

(JavaFX CSS doesn't support real custom properties the way web CSS does
pre-4.x syntax issues — use `-fx-` prefixed looked-up colors via
`-fx-base`/root-level custom `-my-color-x` properties referenced with
`-fx-text-fill: -my-color-x;` or simply define concrete values directly
in each rule and keep them consistent by convention/shared constants
file. If using a bundled font like Inter/JetBrains Mono, embed the font
file as a resource via `Font.loadFont(...)` since the target machine may
not have it installed; otherwise fall back to a safe system sans-serif.)

## Screen inventory

### Admin app (Asisten)

1. **Server control bar** (persistent, top or sidebar-top): start/stop
   server toggle, live status pill ("● Running on 192.168.1.42:5050" in
   success-green / "● Stopped" in muted gray), copy-address button.
2. **Groups view**: card or table list of groups — name, access code
   (monospace, with a copy-to-clipboard icon button — this gets typed by
   hand by students otherwise, so copy support matters), assigned
   package name (or "Not assigned" muted state), connection status dot
   (online now / offline), "Regenerate code" and "Delete" actions. "+ New
   Group" primary-accent button.
3. **Packages view**: list of packages, each expandable to show its
   files (name, size, remove button), "+ Add File" (opens file picker),
   "+ New Package" button, "Assign to group(s)" action per package.
4. **Live dashboard / activity view** (satisfies FR8): a feed or
   per-group row showing current transfers — file name, a slim animated
   progress bar, percentage, speed, and a muted "connected N minutes
   ago" caption. Empty state when nobody's connected: friendly, not
   just a blank gray rectangle (e.g. a centered icon + "Waiting for
   students to connect…").
5. **Navigation**: left sidebar with icon+label nav items (Groups,
   Packages, Activity), matching the Linear/Raycast sidebar pattern —
   not a top `MenuBar`.

### Client app (Mahasiswa)

1. **Connect screen**: centered card, fields for Server Address
   (host:port) and Access Code (styled as a prominent, monospace,
   letter-spaced input — this is the hero input on this screen), a
   primary "Connect" button, inline validation error state (red border +
   message below the field) for wrong code / unreachable server — never
   a modal `Alert` popup for this, keep errors inline and calm.
2. **Package view** (post-auth): header showing group name + package
   name, then a list of files — name, size, a status chip per file
   ("Not started" / "In progress 42%" / "Complete ✓" / "Paused"), and a
   per-file action button that changes label by state ("Download" →
   "Pause" → "Resume" → re-download icon once complete). This list must
   clearly support partial-download recovery: if a `.part` file is
   detected for a listed file on load, show it as "Paused at 23%" with a
   Resume button immediately available, not buried in a menu.
3. **Download progress detail**: whether inline in the list row or a
   slide-over panel — show transferred/total (e.g. "14.2 MB / 48.0 MB"),
   percentage, live speed, and estimated time remaining. The
   progress bar fill, when resuming, should visibly start already-filled
   to the resume point, not animate from 0% — this is the single most
   important visual proof-point for the resume feature in a live demo,
   so get it right.
4. **Settings/first-run**: a one-time download-folder picker (persisted
   in a small local prefs file), accessible later via a small settings
   affordance (gear icon), not a required step blocking first use if a
   sensible default (e.g. `~/WeShareDownloads/`) is used.

## Interaction details worth getting right

- Buttons: clear primary/secondary/destructive visual distinction
  (primary = filled accent, secondary = outlined/ghost, destructive =
  red text or red outline, confirmed via a small inline confirm state
  rather than a native OS-styled `Alert` box where possible — if using
  `Alert`, re-skin it with the same stylesheet so it doesn't look like a
  Java 1990s dialog dropped into an otherwise modern app).
- Focus states: visible accent-colored focus ring on inputs/buttons —
  JavaFX defaults to a thin blue dotted outline that looks dated; replace
  via `:focused` CSS pseudo-class styling.
- Status/connection dots: small circular indicators, green = connected,
  gray = offline, red = error — consistent everywhere they appear.
- Empty states everywhere a list can be empty (no groups yet, no files
  in a package yet, no active transfers) — one-line friendly message +
  the relevant call-to-action button, never just whitespace.
- Loading states: when connecting, show a subtle in-button spinner or
  "Connecting…" label swap rather than freezing the UI — all network
  calls must happen off the JavaFX Application Thread (background
  thread/`Task`), with results marshaled back via `Platform.runLater`.

## Explicitly avoid

- Default `Alert`/`TextInputDialog` with no stylesheet applied.
- Default `Button`/`TextField` Modena gray styling anywhere in a
  user-facing screen.
- System default font at default JavaFX sizing with no type hierarchy.
- A top `MenuBar` (File/Edit/Help) as primary navigation for the admin
  app — this instantly reads as "desktop utility from 2005," not SaaS.
- Blocking the UI thread on network I/O (freezes read as broken, not
  "loading," in a demo).
