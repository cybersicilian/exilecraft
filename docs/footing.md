# Footing: stair headroom and railings in generated structures

Ian, 2026-12-19: "we also need to make sure we're using railings, etc., and have clearance for staircases, etc. in
rooms and structures". Issue #3631.

## Rules (`exile_core/world/footing/Footing`)

The piece is read as a grid of what each cell is to someone walking: air, passable (torch, carpet, flower), solid,
bottom slab, top slab or upside-down stair, bottom stair (with its facing), ladder, door, guard (fence, wall, pane,
bars, balcony rail), trapdoor, fluid, kept (a block with contents, furniture) and ground (soil, sand, gravel, path).

1. **Headroom.** A *flight* is a run of bottom stairs climbing one way with a standing place at its foot and a floor
   at its head; a roof's courses have neither, so they are never flights. Every step of a flight needs two clear cells
   above it. A full block or slab cutting into the run is cleared (the stairwell opens); a stair, rail or block with
   contents in the way is reported, not moved.
2. **Railings.** People reach a place by walking in from the land or through a door, stepping up stairs and slabs
   (not full blocks, so a wall top or a stack of hay is not a walk), and climbing ladders. A reached place beside a
   drop of two blocks or more gets a rail on each side that drops, unless the drop is the head of a stair or ladder
   going down, or water. The cell over a step counts, so open stair sides are railed. A rail is thin, so a walkway or
   stair keeps its width. Only an empty cell takes one.
3. **Reported only:** a ladder whose top runs into a ceiling, and a door walled up on either face.

## In game (`FootingStage`, order 970)

After the rewrites and traps, before the decor motifs. The rail is Macaw's balcony rail of the piece's most used wood
(read after material locality, so it is the local wood; a piece with no wood takes its region's first), railed on every
side that drops; without one, an open trapdoor of that wood (the motifs' `Railings` turns it into a balcony where it
can), and nothing for a wood with no trapdoor. Data `data/<ns>/exile/footing/*.json`:

```json
{ "clear_headroom": true, "rail": true, "templates": ["exile_command:wayworks_town/", "exile_wilderness:wayworks_site/keep/"] }
```

Shipped: Wayworks towns, inns, live-planned towns, buildings and built sites (towers, keeps, camps, dungeons), the
market halls, the blueprint stamps. Structures built in code keep their own care (the cavern stair clears three cells,
sky bridges are railed; the Aviari build without stairs on purpose).

## Checking it

```
python3 -I tools/structures/structure_checks.py footing [--list N] [--strict] [PREFIX...]
```

compiles `Footing.java` with javac and runs it over every template in the pack's mods; "mended" is what the stage
would fix if the template is covered, "left" what it only reports. `--strict` exits 1 when anything is left.

Run of 2026-12-19 over 440 templates (exile_command, exile_wilderness):

| group | n | headroom mended/left | rails mended/left | ladder tops | walled doors |
|---|---|---|---|---|---|
| wayworks_town/hamlet | 52 | 2/0 | 169/0 | 0 | 0 |
| wayworks_town/hub | 52 | 3/0 | 658/0 | 0 | 0 |
| wayworks_town/steading | 52 | 0/0 | 6/0 | 0 | 0 |
| wayworks_inn | 13 | 0/0 | 26/0 | 0 | 0 |
| wayworks_site/tower | 72 | 0/0 | 227/0 | 0 | 0 |
| wayworks_site/keep | 72 | 0/0 | 651/0 | 0 | 0 |
| wayworks_site/dungeon | 12 | 0/0 | 146/0 | 0 | 0 |
| wayworks (markets, Fortress of Solitude) | 21 | 0/1 | 361/0 | 1 | 0 |
| grand_aester (not covered) | 1 | 18/0 | 0/0 | 0 | 0 |
