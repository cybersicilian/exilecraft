# Progression canvas: how to sketch and carry out a sketch

The progression map as a board Ian can sketch on: columns Act 0 to Act 10 plus Ideas, rows Act, Boss, Opens with,
Materials and tiers, then a verb row and a parts row for each of the ten pillars (survive, settle, build, make, power,
store, move, magic, fight, explore): 24 rows x 13 columns, 312 cells. Status marks: ✓ built, ◐ wired, ○ designed,
✗ hole. Board: [Exilecraft: progression canvas](http://127.0.0.1:8765/open?route=office%2Fo-d20d36a4bfc6)
(Composite Office, folder Exilecraft/Design). The same grid as a page to read: [README.md](README.md). Part of the
[master list](../../master-list/README.md).

## Sketching

Draw on the board as you like:

- **Add** a sticky in a cell: a new piece at that act and pillar. In the Ideas column: an idea not placed yet.
- **Move** a sticky to another column: change its act.
- **Edit** a sticky's text: reword the verb or the parts.
- **Delete** a sticky: cut the piece.
- **Connect** two stickies with a line: one feeds the other.
- **Freehand** strokes and shapes: read as notes on the nearest cell.

Then ask an agent to carry out the sketch.

## Carrying out a sketch (agents)

```bash
EJ=/Applications/Exo.app/Contents/Resources/engine/bin/python3
$EJ tools/progression/canvas/composite_bridge.py pull          # board -> docs/progression/canvas/items.json
python3 tools/progression/canvas/progression_canvas.py diff docs/progression/canvas/items.json
```

`diff` writes `proposals.md` and `proposals.json` here: each change against the cell it touches. Carry out each one:

| Proposal | Do |
|---|---|
| add (act column) | a ladder cell's `also` entry, a matrix subsystem or ledger rows; a boss doc for the Boss row |
| add (Ideas) | a GitHub issue |
| move | a move in `pacing.json` (or the ladder cell's act) |
| edit | reword the ladder cell's verb or materials |
| remove | a cut with `replaced_by` (rule 9: never leave a hole) |
| link | a matrix `takes` link |
| sketch | look at the board and read the note in its cell |

Hold each to `docs/progression/README.md` § "Rules every family follows"; record real choices in
`docs/progression/DESIGN-CALLS.md` and ask Ian only the choices that are his. Then run the checks and redraw:

```bash
python3 tools/progression/build.py --check && python3 tools/progression/check_ladder.py --check
python3 tools/progression/canvas/progression_canvas.py layout   # layout.json and README.md
$EJ tools/progression/canvas/composite_bridge.py publish --replace
```

`--replace` keeps the board as it stood as a named version ("before redraw <time>") before setting the new layout, so a
note nobody carried out can be read back. `publish` without `--replace` makes a new board.

## Files

- `tools/progression/canvas/grid_board.py`: a general grid-on-a-board model (place, locate, bind, diff); knows neither
  Exilecraft nor Composite. Tests: `python3 -m unittest discover -s tools/progression/canvas -p 'test_*.py'`.
- `tools/progression/canvas/progression_canvas.py`: the grid from the ladder, matrix and map data (`layout
  [--check]`, `diff ITEMS.json`).
- `tools/progression/canvas/composite_bridge.py`: the only Composite-aware file (publish, pull). Runs under Exo.app's
  engine Python, which owns the journal database.
- Here: `README.md` (the grid as a page, generated with `layout`), `layout.json` (the grid), `board.json` (board id and the cell-to-item binding), `items.json` (the last pull),
  `proposals.md`/`.json` (the last diff).

Modlab support: #2249.
