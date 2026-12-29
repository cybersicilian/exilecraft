# Location Screenshots

Hover a name on the Atlas, the Ledger map or the Atlas landmark list to see the shared view for that location. In the World Almanac, select a pin or a row in Discoveries. A thumbnail beside a name means a screenshot is available. Select the preview to enlarge it. Escape returns to the same map.

## Server Album

Everyone on the same world sees the same picture for a named location once it appears on their map. The server keeps one 512 × 288 PNG per map location in the world save’s `exile_atlas` folder. The discovery ID, name, category and dimension distinguish locations. A river can cross many maps and still have one picture. Your own pins, home markers and party pings do not create entries.

On a local or encrypted connection, the client waits for a level view at a landmark, village, landform, named water, summit, landmass label or region. After the server confirms the visit, the client captures the game world before the hand, chat and HUD are drawn. Signs and other players can be visible. The server checks and re-encodes the image. The first valid view needs no service. Your client holds the current map preview in memory.

When Jev can compare images, another visit by any player can supply a new view. The host asks Jev which of the current and new pictures best represents that location by name, kind and dimension. Concurrent visits to the same place are compared in order against the latest winner. A tie, missing key, exhausted budget, rejection or failure leaves the current picture in place.

- Add `-Dexile.atlas.noCapture=true` to the client JVM arguments to browse without taking or sending pictures. The older `-Dexile.atlas.localOnly=true` setting also disables contributions.
- Hosts use the existing Jev settings in API Keys and `[jev]` in `exile_core-server.toml`. Setting `send_images = false` disables Jev comparisons. The first picture can still be shared on the server. The normal daily budget and confidence threshold apply.

## World Almanac

The server album stays separate from the public map. The Worker serves reviewed, metadata-free 800 × 450 WebP game captures. The two initial views show the Wake Hall inside the Grove of Einhar and the Brindle River bank near its crossing. The latter was matched from the session’s loaded chunk range, river course and nearby well. Its camera position is approximate. Public coordinates are the discovery pins.

To add another photo, verify the server, dimension and location against a real capture. Exclude chat, HUD, private builds and player identifiers. Add the WebP bytes as a base64 export in `launcher/delivery/map_assets.mjs`, then declare its pin, description and path in `map_photos.mjs`. Keep the asset list small. The Worker checks the generated Highshaw Honey Oak landmark to identify this survey and matches each public pin by name, kind, layer and coordinates. If a pin or the survey landmark leaves the 250-place window, its associated imagery disappears. Recheck the survey anchor when changing worlds.

## Verification

Run `node launcher/delivery/test_map_photos.mjs` and `python3 -B launcher/delivery/test_world.py` with the delivery dependencies. The Java tests are PlaceAlbumTest, PlaceViewTest and JevJudgeTest. In the next paired build for [#3737](https://github.com/cybersicilian/exilecraft/issues/3737) and [#3798](https://github.com/cybersicilian/exilecraft/issues/3798), visit a named landmark, hover it on both maps and have a second player inspect the shared sheet. Have them return with another angle and verify both clients see the same winning picture after a server restart. Check a successful Jev comparison, images disabled, reconnect, dimension travel and continued fog over unknown places. Verify the public screenshots on the paired Worker. Capture the remaining named views on that world during exploration.
