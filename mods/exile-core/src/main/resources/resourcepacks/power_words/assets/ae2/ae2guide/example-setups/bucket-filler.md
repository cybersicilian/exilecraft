---
navigation:
  parent: example-setups/example-setups-index.md
  title: Bucket Filler
  icon: minecraft:water_bucket
---

# Bucket Filler

Use a <ItemLink id="create:spout" /> to fill empty buckets. For the reverse route, see [Bucket Emptier](bucket-emptier.md).

1. Pipe the fluid into the Spout. Leave one open block between the Spout and the belt below it.
2. Send an empty bucket down the belt. Wait for the Spout to fill it, then collect the filled bucket at the far end.
3. For [autocrafting](../ae2-mechanics/autocrafting.md), encode a processing pattern for one bucket of the supplied fluid. Feed the empty bucket from the <ItemLink id="pattern_provider" /> into the line and return the filled bucket through an <ItemLink id="import_bus" />.

Use one fluid per line. Check that the first filled bucket returns before queuing a batch.
