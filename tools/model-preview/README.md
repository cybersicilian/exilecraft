# Model preview

Checks an entity model's shape, UVs and animation poses without starting a game client: `ModelPreview.java`
bakes the model from its `createBodyLayer()`, poses it with keyframe animations and writes its quads;
`raster.py` draws them textured as a contact sheet. Made for the Frontier bosses (#14); works for any
`HierarchicalModel` with a `(ModelPart)` constructor. It does not show glow layers, renderer code or lighting:
look in a client for those.

```
./gradlew :exile-frontier:compileJava --offline       # from the repo root
# the compile classpath, once (an init script that prints sourceSets.main.compileClasspath + output works)
javac -proc:none -cp "$CP" -d /tmp/mp tools/model-preview/ModelPreview.java
M=com.cybersicilian.exile_frontier.client.model
java -cp "$CP:/tmp/mp" ModelPreview /tmp/mp/quads.txt \
  "ring_idle=$M.TollingRingModel@$M.TollingRingAnimations#IDLE@0.5" \
  "keeper_pour=$M.FoundryKeeperModel@$M.FoundryKeeperAnimations#POUR@1.2*1.25"   # quote: * and # are shell syntax
T=mods/exile-frontier/src/main/resources/assets/exile_frontier/textures/entity
uv run --with pillow --with numpy python tools/model-preview/raster.py /tmp/mp/quads.txt /tmp/mp/sheet.png \
  ring=$T/tolling_ring.png keeper=$T/foundry_keeper.png --px 50
```

Animation classes must not touch game registries in their static initialisers (a model's constants that the
entity also needs go in a plain class, as `boss/TollingRingBells` does).
