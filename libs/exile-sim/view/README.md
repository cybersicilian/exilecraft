# The simulation's web view

Ian, 2026-12-02: "I would of course like a web view where I can see the simulation layer outside of the game"
([#1770](https://github.com/cybersicilian/exilecraft/issues/1770); [docs/spacetime.md](../../../docs/spacetime.md) § The web view).

    ./preview.sh        # then open http://localhost:8774/view/

A map of who holds what, a season slider (or Play), and tables: the chronicle, realms, houses, people, wars and pacts,
plots, towns, sites, heirlooms and beasts. Any name is a link: it filters the chronicle to the events it is in, and a
land on the map does the same. Headings sort; Search filters the open table. "Open a file" takes any recorded history.

It reads the golden histories in [`rules/tests/fixtures`](../rules/README.md), which are made-up worlds, not a played one.
Events are exact to the season; the map and the tables show the last snapshot, one every ten years, and say so. The page
has no build and nothing to install.

| Module | Does |
| --- | --- |
| `js/source.js` | Where a world comes from; the rest reads what it returns. A live world is one more function here (#1755) |
| `js/names.js` | What every id is called, and which realm each land answers to |
| `js/tell.js` | A line for each kind of event |
| `js/map.js` | The map: lands by their features' positions, else by their links |
| `js/tables.js` | A table for each kind of record |
| `js/app.js` | The page |

It has no copy of the rules: a state between snapshots is to come from the rules crate in Wasm, never from JavaScript.
Sites, beasts and heirlooms go by what they are and where, since the game spells their names.
