# Machine Instruments

The cabinet is a client view of an existing machine. A new combination of instruments, linkages,
materials and sounds belongs in resources. A new operation or reading needs a server contract too.
Start with [Machine Controls](../../../docs/multiblock-look-and-panels.md#part-2--machine-controls)
and the [fitting rules](../../../docs/multiblock-fittings.md#connecting-a-machine).

## Add an Assembly

The shipped book lives under `mods/exile-core/src/main/resources/assets/exile_core/exile_instruments`.
Resource packs can supply `assets/<namespace>/exile_instruments/assemblies/<name>.json`. Replace
an existing file using its resource ID. A new file must have distinct selectors. For a new machine
with an existing mechanism, add its definition ID to the matching `machines` list. A separate file
can use its own artwork, layer order, controls, time source and sound material.

```json
{
  "machines": ["example:winding_table"],
  "material": "brass",
  "face": "combined",
  "clock": "rpm",
  "source": "gauge.0",
  "period": 1800,
  "layers": [
    {"art": "frame", "box": [0, 0, 160, 112]},
    {"art": "wheel", "box": [34, 13, 86, 86], "motion": "turn", "angle": 360},
    {"art": "hub", "box": [70, 49, 14, 14]}
  ]
}
```

A formed machine resolves by definition ID, then a `signatures` part name, then
`exile_core:default`. For stations and rooms, lookup uses the controller block in `machines`,
then `hosts` selectors in this order.

| Selector | Example |
| --- | --- |
| Particular block | `block/tconstruct:tinkers_anvil` |
| Translatable station title key | `title/exile_core.belt_drive.beam_pulley` |
| Block entity family | `entity/exile_core:workshop_table` |

Station files still have a `machines` array. It can be empty. Prefer an exact selector over a
shared body signature for machines that behave differently. `InstrumentAssets` resolves the actual
host, reads resources at reload and checks sound IDs and external textures. `InstrumentBook`
validates the candidate as one unit. An invalid reload keeps the previous book. Check the client
log after F3+T. A startup failure uses the bundled fallback assembly.

## Choose a Drive

The motion source follows observations. The client never consumes material or finishes a job.

| Clock | Authoritative input | Behavior |
| --- | --- | --- |
| `auto` | Batch progress and duration, working state, or recorded events | Use the timed drive when a batch exists. Otherwise follow working state or a discrete event. |
| `batch` | Flow progress and batch ticks | Interpolate at most one ten-tick reporting interval. Stop on stale readings. |
| `reading` | `progress` or a `gauge.N` share | Move between measured samples. Respect the wrap between cycles. |
| `rpm` | Numeric `gauge.N` with an rpm unit | Use reported turns per minute. An optional `reverse` names a direction setting on the same layout. |
| `interval` | `gauge.N` with its period in ticks and its share within the stroke | Keep shaft phase separate from job progress. The trip hammer supplies its real period after pace and upgrades. |
| `running` | Working state | Run at the declared cadence while the reported state allows motion. |
| `pulse` | New recorded output | Perform a single finite movement on a permitted event. |

`period` is the free-running or pulse duration in milliseconds (100–60000). `speed` multiplies
the motion phase. Index gauges from zero in server order. Keep raw numbers in `figure` and the
translation key in `unit`. Hold, redstone denial and reported faults prevent new cycles.
For an event-only host, record output with the existing machine record. A change to an inventory
or the act of opening the panel does not count as production.

## Arrange Moving Parts

Use ordered layers on a 160 × 112 surface. `box` gives x, y, width and height. `art` is a lower-case
`InstrumentSprite` name or a complete texture location such as
`example:textures/instruments/head.png`. Custom PNGs need no atlas edit. `when` may be
`always`, `working`, `loaded`, `output` or `fault`. For example, the Gravel Riddle shows gravel
during a paid stroke or while there is material in the inlet.

- Set `motion` to `fixed`, `turn`, `swing`, `slide`, `lift`, `extend`, `stamp`, `strike`, `impact`,
  `shake`, `fall`, `heat` or `pulse`. The latter effects depend on active work.
- Give travel in surface units (`x`, `y`) and degrees (`angle`, initial `rotation`). `speed` and
  `offset` select a ratio and phase in turns. `bounce` lifts loose material on a shaking layer.
- Use local fractions `ox` and `oy` for the pivot, or one absolute `hinge` pair. The arm and head in
  `trip_hammer_forge.json` have the same hinge. The head rises on the cam and falls on the last
  fifth of the stroke. `impact` marks contact.
- A manual `linkage` of `rod` or `sieve` takes exactly one `pin` on a permanent moving layer.
  Use fractional coordinates in its sprite. Both ends and the suspension follow the transformed
  part. `reach` sets the crank throw. A hand control appears only with the server's stroke flag.
- `face` selects `meters`, `workshop` or `combined`. A meter face with two readings gives them
  full width. Workshop faces with hand operations reserve the crank. Other drives can share the
  bay with compact dials. `firebox` enables the thermal process strip.

## Controls and Feedback

`exile_core:exile_instruments/cabinet.json` declares the layouts and materials. The standard design
uses 528 × 330 coordinates. Each instrument has a `kind`, `bind` and `box`. The chassis reserves a
header, switch bank, mechanism, recorder, process strip and lower drawers. The loader checks bay
boundaries, target size, overlap, valid kinds and mandatory bindings. A layout can start from one
concrete `base` and `replace` individual named parts. See `pulley` for a selector that controls direction.

| Instrument | Binding |
| --- | --- |
| Lamp and engine | `state`, `drive` |
| Lever, selector and toggle | `setting.<id>` exposed by the host |
| Button and crank | `action.locate`, `action.stroke` |
| Needles and strip chart | `gauge.0`, `gauge.1`, `record` |
| Buffers, rail and formula | `flow.in`, `flow.out`, `progress`, `recipe` |
| Sockets, pack and model | `upgrades`, `inventory`, `ports` |

Set `ms`, `start`, `reach`, `ease` and optional ordered `detents` from 0 through 1. Easing can be
`linear`, `smooth`, `detent` or `spring`. Control travel and needle interpolation use the material's
weight, resistance and damping. A part may override the body material. Assemblies can inherit the
machine era or use timber, brass, iron, ceramic or a defined material.

Each material binds `press`, `snap`, `click`, `release`, `start`, `cycle`, `seat` and `warning`
to a registered sound event with `volume`, `pitch` and `rest_ms`. Pressure can play when the operator
takes a handle. Only a changed observation can confirm a setting, start work or seat stock. Changes
made externally use the same path. Use a short rest for detents and a longer one for repeated cycles.

## Compose an Instrument Bank

The root book defines ordered `instruments` and `controls`. Each assembly can inherit a bank by
omitting it, hide it with `[]`, or specify up to 48 entries. A string selects a template by ID.
An object with `ref` overrides that template for this assembly only. Change `id` to use the same
template twice. An inline object needs no template. One `"*"` fills in unused defaults in their
original order. Each fitting checks for compatible readings or actions before taking space.
The drawers stay within the cabinet and page in declaration order.

```json
{
  "instruments": [
    {"ref": "heat", "bind": "extra.exhaust", "title": "example.exhaust",
     "min": 0, "max": 800, "threshold": 700, "accent": "ff6521", "ms": 440},
    "history", "*"
  ],
  "controls": [
    {"ref": "run", "shape": "knife_switch", "material": "brass",
     "ms": 230, "return_ms": 170, "resistance": 0.68},
    "redstone", "feed", "eject", "valve", "restore"
  ]
}
```

A measurement definition selects a `shape`, numeric `bind` and `page` (`meters` or `checks`).
Use the exact signal name, `gauge.0` through `gauge.31`, or a numeric `extra.*` channel offered
by a host. A host returns `PanelSignals.Point` values from `instruments`. Give them stable IDs,
a real value, capacity (zero for an unknown maximum), recipe threshold, unit and label keys.
Use `gate.*` for independent interlocks. A change of source, a long interruption or a clock
reset starts a fresh rate sample. Collections have distinct bindings. For instance, `history`
reads `record`, `port_finder` reads `ports` and `fault_log` reads `log`.

A control selects `setting.<id>`, `lock.in.0`, `lock.out.0`, `action.stroke`, `action.reset` or
an `adjust.<id>` from `PortLimit`. The client checks the shape and axis count. The server checks
the current host and recomputes the allowed settings. Limits bind the low and high stock stops.
Mixture uses three independent numeric axes. Use `step` and `coarse` for detents, `target` on a
one-way button, `guard_ms` on the reset cover, and `return_ms` and `resistance` for the touch.
The upper step on a rate dial removes its cap. The highest percentage is always 100.

Both banks support `span` (one or two columns), `scale` (0.55 to 1), motion timing, travel,
material, `event` and an optional `sound` object using the material clip format above. `silent`
mutes that fitting. The `decimals`, `segments`, `speed`, `threshold`, `accent`, `min` and `max`
fields configure a meter. Thresholds in a skin move the visual markers only. The operating
limits remain on the server. See `InstrumentRack` and `ControlRack` for the validated ranges,
and `cabinet.json` for every shape. The [operating guide](../../../docs/multiblock-look-and-panels.md#tuning-a-connection)
lists the physical controls. Keep both sides on panel protocol v4.

## Fit the Same Device to Four Eras

A binding selects an existing reading or action. Pick a fitting with the required number and kind
of axes. An assembly with an existing drive, operation and dial family needs just data and art.
Use a new host signal or action for new machine behavior. Keep permission, limits, held item checks
and transport on the server. A resource pack has no command authority.

The root book and each assembly may set `workmanship`. The era supplies the default sheet, material
and response. A device override names a shape. It keeps all operating bounds and the binding.
A local override takes precedence inside its assembly. This fragment fits a brass station.

```json
{
  "workmanship": {
    "mill": {
      "material": "brass",
      "time": 1.08,
      "devices": {
        "valve": {"time": 1.2, "friction": 1.1, "travel": 0.95},
        "toggle": {"material": "ceramic", "scale": 0.95}
      }
    }
  },
  "studies": [
    {
      "devices": ["charge", "power_reserve"],
      "eras": ["mill", "foundry"],
      "read": ["engineering 22", "observation 40"],
      "detail": "reserve"
    }
  ]
}
```

`time` ranges from 0.35 to 2.5, `travel` from 0.5 to 1.35, `scale` from 0.65 to 1.15 and `friction`
from 0.35 to 1.75. An explicit material selects the matching sound bank. `sheet` belongs to an era
and names an atlas with the `RackSprite` cuts. The shipped sheets are carved wood, brass, steel and
ceramic. Keep holes, bearings and attachment points in register. `SwitchJoints` supplies common recess
coordinates. `MountedSwitches` draws anchored hardware. A hinged part has two depths at the same
vertical endpoints in both projections. Use the actual period, impulse or position as its clock.
Only observed state changes can latch a switch, seat stock or start a drive.

## Mount a World Face

Use the controller's `control` part, facing and mount or the station's `plateAt` placement. Its
local center, rise, inset and scale serve both drawing and picking. `InstrumentCanvas` is shared
by `CabinetInk` and `WorldInk`. Reuse `InstrumentDeck`, `SwitchGesture` and the fitted rack for both
interfaces. Keep item transfer and inventory slots in the full or native menu.

`world` on the root selects `detail` in blocks (2–8), `mechanisms` (at least `detail`, up to 16)
and `zoom` (0.3–1 times configured FOV). The shipped settings are 5.5, 10 and 0.44. Walking past and operating the cabinet use the same
Work dials. Beyond the mechanism range, the frame keeps its state lamp, progress strip and up to
three calibrated pointers. This view omits lettering, glass and moving machinery. A synced cabinet
replaces floating look and click gauges on its machine. Next-step marks, refusals, item requests
and crouch readings stay available. Each of `hearth`, `mill`, `foundry` and `star` can select
`relief` (0.35–1.7), `light` (six hex digits), `polish`, `glass`, `glow`, `heat` and `projection`
(0–1). The renderer uses Minecraft's textured and translucent passes. Relief, contact shadows and
the view-dependent glass highlight work without a shader pack. Heat displaces firebox strips only.
Keep the scale and numbers clear.

The block update carries the public glance. `PlateSight` asks for details only while the face
is targeted. The server checks reach, session, both block positions, line of sight, permissions
and command type. It reuses the open panel's authoritative operation. The shared v4 bands have an
independent baseline per sight session. Use matching Core versions. `MachineHost.Monitor` is read-only.

## Add an Interpretation

A study selects `devices` by shape or `work`. `eras` is optional. Root studies may also restrict
`plans` by assembly ID. An assembly study already has that scope. Each entry in `read` is an
alternative Look At requirement. Local rules precede general ones. `StudyBook.Detail` lists
supported interpretations. `InspectionNotes` reads server measurements and the recipe. Supply
a matching point for quality, stability, losses or treatment limits when the mechanism measures
it. Missing readings stay absent. Label estimates and guard against zero rates.

`PanelKnowledge` sends inspection levels to the observing player only. Opening a different view
or gaining knowledge must preserve the machine state and must not fire sounds. Test two viewers
at different levels and a reconnect. Check that the machine, warning and recovery actions agree
for both, with only the explanatory text changing.

## Checks and Artwork

From the repository root, run the definition audit with Python 3. The artwork check uses only
JDK 21, the shared palette, `InstrumentSprite` and the source files in this directory.

```sh
python3 -B tools/multiblocks/check_instruments.py
src=mods/exile-core/src/main
ui="$src/java/com/cybersicilian/exile_core/ui/client"
art="$src/resources/assets/exile_core/textures/instruments"
classes=$(mktemp -d)
javac -proc:none --release 21 -encoding UTF-8 -d "$classes" \
  "$ui/dusk/Dusk.java" "$ui/machine/InstrumentSprite.java" "$ui/machine/RackSprite.java" tools/gui/machine/*.java
java -Djava.awt.headless=true -cp "$classes" \
  com.cybersicilian.exile_core.ui.client.machine.InstrumentPress "$art" --check
```

The press has no runtime dependency. Omit `--check` deliberately to regenerate the six PNGs after
editing the dies. The cabinet uses three texture pixels per drawing unit. Sprite packing uses the
same enum in the press and the client. Keep a changed sheet and its enum together.

`InstrumentBookTest` and `InstrumentDriveTest` exercise the shipped book, negative cases, attachment
geometry, material response and work transitions. `SignalTraceTest` and `TransferWindowTest` check
rates, discontinuities, recorded events and shared transport limits. `SwitchJointsTest` checks travel,
joint constraints and projected clearances. `SurfaceTest`, `PlateSightTest`, `PanelKnowledgeTest`
and `EraKitTest` check picking, observation, materials, overrides and privacy. `PortContractGameTest` and `HandProcessGameTest`
cover live access, transport and manual operations. The [paired checklist](https://github.com/cybersicilian/exilecraft/issues/3821)
covers game rendering, audio, input, multiplayer and interoperability.
