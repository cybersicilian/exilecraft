# Location Screenshots

Hover a name on the Atlas, the Ledger map or the Atlas landmark list to see a view from your travels. In the World Almanac, select a pin or a row in Discoveries. A thumbnail beside a name means a screenshot is available. Select the preview to enlarge it. Escape returns to the same map.

## Personal Album

The client takes a 512 × 288 picture of the game world before the hand, chat and HUD are drawn. It waits for a level view in a named place, on a riverbank or in a region. Up to 256 pictures per player and server address or singleplayer save path stay under `screenshots/atlas`. The closest match must agree on dimension, name and category. Private pins and party pings are excluded. After a world reset at the same address or save path, move the old album aside while the game is closed.

The first view needs no service. On a return visit with Jev configured, the host confirms the place, image support and remaining budget before the client offers both game images. A local or encrypted connection is required. The host sends the location name, kind, dimension and two pictures to Jev. Signs and other players may be visible in the scene. Only a clear win for the new view changes the album. A tie, missing key, exhausted budget, rejection or failure keeps the existing picture.

- Add `-Dexile.atlas.localOnly=true` to the client JVM arguments to keep these pictures on the device.
- Add `-Dexile.atlas.noCapture=true` to browse existing pictures without taking or sending new ones.
- Hosts use the existing Jev settings in API Keys and `[jev]` in `exile_core-server.toml`. Setting `send_images = false` disables comparisons. The normal daily budget and confidence threshold apply.

## World Almanac

Personal albums never publish to the web. The Worker serves reviewed, metadata-free 800 × 450 WebP game captures. The two initial views show the Wake Hall inside the Grove of Einhar and the Brindle River bank near its crossing. The latter was matched from the session’s loaded chunk range, river course and nearby well. Its camera position is approximate. Public coordinates are the discovery pins.

To add another photo, verify the server, dimension and location against a real capture. Exclude chat, HUD, private builds and player identifiers. Add the WebP bytes as a base64 export in `launcher/delivery/map_assets.mjs`, then declare its pin, description and path in `map_photos.mjs`. Keep the asset list small. The Worker checks the generated Highshaw Honey Oak landmark to identify this survey and matches each public pin by name, kind, layer and coordinates. If a pin or the survey landmark leaves the 250-place window, its associated imagery disappears. Recheck the survey anchor when changing worlds.

## Verification

Run `node launcher/delivery/test_map_photos.mjs` and `python3 -B launcher/delivery/test_world.py` with the delivery dependencies. The Java tests are PlaceAlbumTest, PlaceViewTest and JevJudgeTest. In the next paired build for [#3737](https://github.com/cybersicilian/exilecraft/issues/3737) and [#3798](https://github.com/cybersicilian/exilecraft/issues/3798), visit a named landmark, hover it on both maps, leave and return with a different angle. Check a successful Jev comparison, images disabled, reconnect, dimension travel and continued fog over unknown places. Verify the public screenshots on the paired Worker. Capture the remaining named views on that world during exploration.
