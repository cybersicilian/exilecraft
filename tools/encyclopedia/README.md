# The Artificer's Compendium

The Friendsgiving 2027 design document, bound as a skeuomorphic leather encyclopaedia: cover, marbled endpapers, frontispiece, contents, chapters with thumb tabs, page turns, a ribbon bookmark, find, and an index.

- Published: https://claude.ai/artifact/FesyNqMGPSZNGhyqssWj8m
- Source: the design document https://claude.ai/artifact/JQE1ytuzYsVpaN5YUYSwCm (Claude Docs id `8ce97c63-1e47-4f6c-80a4-9b5d229949ba`)

## Files

- `book.json`: title, imprint, chapters (each with a doc tab id and a `src/` file), and plates (art from the Art Gallery).
- `src/*.md`: Markdown exports of each doc tab. A `.md` file that `book.json` does not list is still bound, as an extra chapter.
  Except `src/skills-and-perks.md`, which is written for players, not exported (#741): skills are discovery-first, so the book explains practice and the level-up draft without naming a skill, perk or feat. The design tab with the full lists stays in `docs/handoff/design-doc/04-skills-and-perks.md`; don't re-export it over this file.
- `book.json` → `player`: the player pass (#839). Skills are discovery-first, so the default build names no skill, perk or branch: `player.py` drops the listed sections and table columns and makes literal rewrites per file (`…` in a rewrite's old text matches anything up to the rest), all at build time, so re-exporting `src/` never undoes it. `--check` lists any edit that no longer matches (the text moved in the document) and any skill or perk still named, from Exile Core's skill data; keep both at 0. `--reference` builds the unedited design text. The wiki reads the same tabs through the same pass.
- `plates/`: approved concept art, embedded as data URIs.
- `build.py`: Markdown to HTML, builds the index (headings, table first cells, perk names), and injects everything into `template.html`. Python 3, with no dependencies.
- `template.html`: the book. It paginates in the browser: two-page spreads on wide screens and single pages on phones, repaginating when the window is resized. Its `/*@include FILE*/` lines are filled from the partials beside it, inlined whole by `build.py`: `book.css` (the styles), `book-binding.js` (measuring, splitting and binding the pages) and `book-reading.js` (turning pages, layout, keys and find), which share one script scope. Keep each under 600 lines.
- `dist/encyclopedia.html`: the build output (gitignored).

## Regenerate

1. Export each tab as Markdown with the Claude Docs `export` tool, using the doc id and the `tab_id` values from `book.json`. Save each one over its `src/` file. For a new tab, add a chapter entry.
2. Run `python3 tools/encyclopedia/build.py --check` and fix what the player pass reports (a rewrite that no longer matches, or a new skill or perk mention: add a rewrite to `book.json` → `player`). Then build without `--check`.
3. Republish `dist/encyclopedia.html` with the Artifact tool, passing `url: https://claude.ai/artifact/FesyNqMGPSZNGhyqssWj8m` so the link stays the same.

## Gotchas

- Embedded diagrams export as `[embedded content: …]`. `book.json` → `diagrams` maps a placeholder's title (the text before `·`) to a drawn SVG plate in `plates/diagrams/`, which the build inlines in its place (#69); `draw_diagrams.py` draws them. A placeholder with no plate still shows as a figure note.
- Phrases like "the Materials tab" become cross-references to that chapter.
- Measuring and display share the same page classes. If you change page padding in the CSS, change it for both verso and recto, or the text will clip.
