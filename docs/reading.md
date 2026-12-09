# Reading: making out writing in the world

Ian, 2026-12-03: "a Reading skill [...] that affects just how well you can read written text in books, signs, etc. (not
in the UI, blessedly, just actually in the world)".

Reading decides how much of a sign or a book you make out. It never touches menus, tooltips, item names, the Ledger, the
look-at panel, process cards or spoken lines. Creative and spectator read everything. Linguistics stays the skill for
*which tongue* a line is in (docs/languages.md); Reading is whether you can make out the letters at all.

## How writing reads

Each piece of writing has a **clarity**, the share of its words you make out, hardest last:

| What | Untrained | Goes away at |
|---|---|---|
| A near, well-lit original | 60% of words | 20 **Plain Print** (all of it) |
| Distance (signs) | whole within 6 blocks, nothing at 12 | reach grows to 24 blocks by 98; 99 **Well Read**: any distance |
| Dim light (under 7) | up to −60% in pitch black | 70 **Lamplight** |
| A copy, a copy of a copy, a book and quill draft | −20% a step | 45 **Fair Copy** |
| A tattered book | −60% | 99 **Well Read** |

- A sign's light is the light at the sign. Glow ink (a glow ink sac on the sign) is always lit. A book's light is the
  light where you stand, so read by a lamp.
- A book you wrote and signed yourself always reads whole.
- Words of up to three letters, digits and punctuation always read, so a sign's numbers never lie.
- A word you don't make out is **misread**, not hidden: its first letter stays and some of the rest show as look-alikes
  ("bridge" as "bnidqe"). The same word always misreads the same way, so you can guess at it, and it reads true once
  you're close enough, it's lit, or you've trained.

## Training

- Opening a book you've never read: 6 XP (`exile_core:read`, unchanged).
- Looking at a sign whose words you've never read, from within 8 blocks: 2 XP (`exile_core:read_sign`). Up to 1,024
  signs a character.

## Where it lives

- Rules: `libs/exile-rules` `sense/Legibility` (clarity, reach, misreading), tested by `LegibilityTest`.
- Core: `reading/Reading` (tells the client its level, pays for signs), `reading/client/LegibleText` (writes sign lines
  and book pages as read, cached per sign side), `mixin/reading/SignLegibleMixin` (signs and hanging signs),
  `mixin/reading/BookLegibleMixin` (a book opened from an item or a lectern).
- Design rows: docs/progression/skills-niche-3.md § Reading. The Bookworm branch acts (`reading/ReadingPerks`): Photographic Memory keeps a written book you read in the Ledger's
  library, which opens it again without the book (#2140).
- Other modded writing in the world (notice boards, display boards) can join by calling `LegibleText` the same way.
