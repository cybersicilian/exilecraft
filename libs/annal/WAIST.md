# The waist: Annal's byte format

This is the written description of what an Annal archive holds, kept with the archive so it can be read without
this project (paper § 4, OAIS). Three things make the waist: the **event row**, the **sealed segment** and the
**canonical encoding**. They are provisional until the freeze at the end of U1 and frozen after it.
`tools/annal_decode.py` is a reference reader written from this page alone.

## Numbers

- **varint**: an unsigned 64-bit number in LEB128: seven bits per byte, low bits first, the top bit set on every
  byte but the last. Only the shortest form is valid (no trailing zero groups); at most ten bytes.
- **zigzag**: a signed number `i` stored as the varint of `(i << 1) ^ (i >> 63)`.
- **hash**: BLAKE3, 32 bytes. A **tag** is a hash's first four bytes.

## Canonical encoding (payloads, the manifest)

One tag byte, then the body. Every value has exactly one byte form; a reader refuses any other.

| Tag | Value | Body |
| --- | --- | --- |
| 0 | nil | none |
| 1, 2 | false, true | none |
| 3 | integer ≥ 0 | varint (at most 2^63 − 1) |
| 4 | integer < 0 | varint of `−(n + 1)` |
| 5 | fixed point | 8 bytes little-endian, a signed 64-bit number with 32 fractional bits |
| 6 | bytes | varint length, bytes |
| 7 | text | varint length, UTF-8 |
| 8 | list | varint count, each item |
| 9 | map | varint count, then key and value pairs; keys strictly ascend by their encoded bytes |

Nesting is at most 64 deep.

## Event row

| Field | Form | Rule |
| --- | --- | --- |
| seq | varint | The row's place in the log, from 0, no gaps |
| kind | varint (32 bits) | Named by a schema above the kernel |
| time | varint (32 bits) | A count of beats |
| precision | 1 byte | 0 exact; 255 not on the clock; others named by the schema |
| roles | varint count, then (role varint 32 bits, entity varint) | Strictly ascending by (role, entity); at most 255 |
| causes | varint count, then each as the varint distance back, `seq − cause` | Causes strictly ascend, so distances descend; each ≥ 1; at most 255 |
| payload | varint length, bytes | A value in the canonical encoding; at most 2^20 bytes |

## Files of a log

- **`MANIFEST`**: the canonical encoding of `["annal-manifest-1", current, branches]`. `current` is the name of the
  branch in use. `branches` is a map from a branch's name (1 to 32 of `a-z`, `0-9`, `-`) to
  `[segments, snapshots]`: `segments` lists `[id bytes, first_seq, count]` for each sealed segment of that branch,
  oldest first, and a compacted segment adds a fourth field, `closes`: the chain id of the last segment it stands
  for. A segment's chain id is `closes` if it has one, else its id, and each segment's `prev` is the chain id of
  the one before. `snapshots` lists `[seq, root bytes]`, the root of the state after every row below `seq`, ascending.
  The first branch is `canon`. Branches share the segments they have in common. The file is replaced whole, never
  edited.
- **`seg-<first_seq as 16 hex digits>-<first 16 hex digits of id>`**: one sealed segment. Its id is the hash of its
  bytes.
- **`tail-<branch>.wal`**: that branch's rows not yet sealed. Each frame is: varint length, the row's bytes, the tag
  of the row's bytes. A zero length instead marks a batch: it is followed by a varint length, a body containing
  complete ordinary row frames, and the tag of that entire body. Batches are nonempty and cannot nest. Recovery
  accepts all of a batch or none. Reading stops at the first frame that is cut short or does not match its tag;
  rows already in a segment are ignored. Older readers cannot read batch frames and must be upgraded before use.
- **`c-<id as 64 hex digits>`**: one chunk of a snapshot (below). Its id is the hash of its bytes.

A row of kind 4294967295 is a culled row: compaction kept its place and time and dropped its roles, causes and
payload. No event is appended with that kind.

## Limits

Every buffer has a declared limit. A writer refuses to pass one; a reader treats stored bytes that claim more as
corrupt. They are part of the format: a reader may size its buffers by them.

| What | Limit |
|---|---|
| roles of a row, causes of a row | 255 each |
| payload of a row | 2^20 bytes |
| rows in a sealed segment, and in a tail | 65,536 |
| payload bytes in a sealed segment, and in a tail | 64 MiB |
| segments of a branch | 1,048,576 |
| snapshots of a branch | 65,536 |
| branches of a log | 1,024 |
| a branch's name | 1 to 32 bytes of `a-z`, `0-9`, `-` |
| a snapshot key, a snapshot value | 1,024 bytes, 65,536 bytes |
| entries in a snapshot chunk | 128 |
| nesting of a canonical value | 64 |

## Snapshot

A snapshot is a sorted map from key bytes to value bytes, stored as a tree of chunks and named by its root chunk's
id (32 zero bytes for the empty map). A chunk is:

```
"P"                   1 byte
level                 1 byte: 0 for a leaf
count                 varint, at least 1
entries:              varint key length, key, varint value length, value; keys strictly ascending
```

A leaf's entries are the map's own. Above the leaves, an entry's key is the last key under a child and its value is
that child's 32-byte id. Chunks are cut by content, so the same map always makes the same chunks: walking a level's
entries in order, an entry ends its chunk when the chunk holds at least two entries and the hash of
(level byte, key) has a tag that, read as a little-endian 32-bit number, divides by 32; or when the chunk reaches
128 entries. Levels are added until one chunk is left: the root.

## Sealed segment

```
"ANNALSG1"            8 bytes
prev                  32 bytes: the id of the segment before, or zeros for the first
first_seq             varint
count                 varint, at least 1
nine columns, each:   varint byte length, then the bytes
```

The columns, in order, each holding one entry per row unless said otherwise:

1. kinds: varint
2. times: zigzag varint of the difference from the row before (from 0 for the first)
3. precisions: one byte
4. role counts: varint
5. roles: for every role of every row in order, role varint then entity varint
6. cause counts: varint
7. causes: for every cause of every row in order, the varint distance back
8. payload lengths: varint
9. payloads: the payload bytes, end to end

Row `i` of a segment has `seq = first_seq + i`. A log is valid when each segment's bytes hash to the id the
manifest gives, each `prev` equals the id before it, and the sequence numbers run on without a gap.
