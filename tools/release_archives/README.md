# Exo source archive retention

Exo produces versioned source bundles for the same repository under
`fg27-build` and `friendsgiving-mc-27`. The daily Exo routine runs at
03:40 America/Denver once an operator approves it. It checks the script's
SHA-256 before invoking it. If this file's companion script changes, review
the new behavior and update the approved routine's checksum before relying
on it. Keep one active routine.

## What stays

- Every deployment record protects its version and archive digest across both
  pipelines. Every local publication directory, rollback receipt and current
  release is protected. All files under `local-releases` stay in place.
- Builds stay for at least seven full days after completion and the last file
  change. The newest three successful archive records per pipeline stay
  indefinitely while they are in that group.
- Tests, reviews, delivery requests and the pipeline's current build protect
  their associated archives. Active release work defers the pass.
- To pin an extra rollback, create an empty file next to the archive named
  `VERSION.tar.gz.keep` or `VERSION.keep`. A `.keep` inside the pipeline's
  archive directory protects that entire directory. The same conventions
  apply to `.pin`, `.lock`, `.hold` and `.rollback`.

## What expires

Only a successful, unreferenced build at its exact recorded path under
`~/.eng-journal/releases/PROJECT/` can expire. The tool checks the source
pipeline contract, published Git tag and local commit, single-owner file
identity, SHA-256, embedded source manifest and open files. It takes the
publisher locks for both projects and rechecks references under a short
SQLite reservation before unlinking. It removes at most 16 bundles in one
pass, oldest first. It defers expensive checks under unusually high load.

Exo's historical build records and Git tags remain. An expired archive is no
longer directly deployable. Rebuild from the recorded source tag if needed.
The tool never edits journal rows, player data, server files or instance
backups. Protected releases can still grow without a fixed size limit.

## Verify locally

Run from the repository root on the Mac that owns the Exo journal.
The first command previews. The second runs isolated fixture tests.

```sh
/usr/bin/python3 -IB tools/release_archives/retention.py
/usr/bin/python3 -B tools/release_archives/test_retention.py
```

The scheduled command adds `--apply` to the preview command. It records
intent and completed removals in `~/.eng-journal/exilecraft-archive-retention.jsonl`.
An intent alone does not prove removal. Recheck the path and run the preview
again after an interruption. Reported bytes are file lengths. APFS sharing
and concurrent writes affect the actual free-space change.

Check the routine's status and next run in Exo under Schedule → Routines.
Use pause there to suspend automatic cleanup. A missing field, unsafe path,
busy publisher or incompatible pipeline definition warrants inspection.
Keep the archives until the cause is understood.
