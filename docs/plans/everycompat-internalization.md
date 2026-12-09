# Every Compat internalization

The qualification limit is `-Xmx8G` allocated to Minecraft. Preserve every currently registered furniture variant, its block and item IDs, and legacy save behavior. Use copies of played saves for migration checks.

## Generated resources

[#2866](https://github.com/cybersicilian/exilecraft/issues/2866) tracks the offline cache. The pack assembly uses the pinned Every Compat generator in an isolated, clean run prepared from release inputs. Keep `CACHED` on the client and server. Moonlight reads the captured files at the original provider's priority and regenerates if its normal input fingerprint has changed. The snapshot carries only that provider's files and the native cache fingerprint. Other Moonlight providers retain their own cache validation and missing-cache behavior.

Use a clean instance without Exile Lens or extra mods, copying the exact release jars, configs and global data packs. Run `prepare` before launching each instance. It verifies the shipped files while their bytes still match the release. NeoForge fills in config defaults during the run. Wait for generation to finish and shut down cleanly before calling `capture` with the corresponding receipt. For a client that also hosts worlds, start or join a disposable integrated world to produce data as well.

```sh
python3 pack/tools/everycompat-cache.py prepare /path/to/clean-client /path/to/client-receipt.json \
  --side integrated --inputs pack --overrides /path/to/staged-overrides
python3 pack/tools/everycompat-cache.py prepare /path/to/clean-server /path/to/server-receipt.json \
  --side server --inputs pack --overrides /path/to/staged-overrides

# Launch each instance and shut it down after generation finishes.
python3 pack/tools/everycompat-cache.py capture /path/to/clean-client /path/to/client.zip \
  --side integrated --inputs pack --overrides /path/to/staged-overrides --receipt /path/to/client-receipt.json
python3 pack/tools/everycompat-cache.py capture /path/to/clean-server /path/to/server.zip \
  --side server --inputs pack --overrides /path/to/staged-overrides --receipt /path/to/server-receipt.json
EVERYCOMP_CLIENT_SNAPSHOT=/path/to/client.zip EVERYCOMP_SERVER_SNAPSHOT=/path/to/server.zip \
  pack/tools/export.sh
```

The capture reads `logs/latest.log` and rejects missing, failed or stale generation. The export hashes the pinned jars against the Modrinth index and the built overrides, checks release config and data packs, and puts snapshots in side-specific overrides. Local testing can use `EVERYCOMP_CLIENT_SNAPSHOT` with `install-instance.sh`. The snapshot is generated release data for this private pack. Keep it out of the source tree.

Verify with two launches of the same pinned release at `-Xmx8G`: first from empty caches, then from the staged snapshot. Compare Every Compat's generated file inventory, PNG and JSON content, cache log, recipe and tag visibility, and cold boot and reload times. Repeat with one changed resource pack and check that Moonlight falls back on a cache miss. The Dec 8 playtest fixture had texture palette failures and crashed later in startup. It cannot qualify a snapshot.

## Compact benches

[#2867](https://github.com/cybersicilian/exilecraft/issues/2867) tracks the compact bench pilot. Exile Compat keeps Every Compat’s Handcrafted bench block and item IDs and changes their registered class at construction. `facing`, `shape` and `waterlogged` stay in the state. A `cushioned` bit enables sparse block-entity data for all 16 dyes. The stock cutout geometry and rotated models stay in Handcrafted. The model wrapper uses the original cushion sprites and changes UVs on the cushion faces.

The migration runs before vanilla chunk decode, structure palette decode, and the separate Sable plot, Create contraption and Carry On readers. Structure output preserves alternate-palette dyes at each position. The dedicated tests cover all colors in a packed chunk section and a structure with distinct alternate-palette dyes. Existing pack launches use the original states. Enable `-Dexile.compactBenches=true` on both client and server only in disposable copies while the new storage format qualifies. Saved compact chunks require the pilot until a backwards writer exists.

At qualification, compare the 1,088-to-128 state count with a fresh census and measure post-GC heap and dense-settlement performance at `-Xmx8G`. Check existing saves with all dyes, seating, collisions, adjacency, waterlogging, drops, cushion swaps and removal. Confirm old chunks, multi-palette structures, Create contraptions, Sable plots and held Carry On blocks survive reopen. Check modded renderers and resource overrides. Piston movement must preserve cushion data before promotion. Vanilla rejects movable block states that report block entities, whereas the old Every Compat benches inherit the wood’s piston reaction. Check release and downgrade handling before allowing the pilot on the shared save.
