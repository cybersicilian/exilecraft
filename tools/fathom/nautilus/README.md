# Great nautilus #3683

Done means a tamed, owned creature moves under its rider's control; passengers can safely enter and exit and ownership and hull state survive reload; its chamber supplies air and honors pressure and leaks at and across the rated depth. Acquisition, visual and sensory cues, unloaded boundaries and seam travel must be verified in game.

1. Implement and test controlled motion, collision-safe egress and persistent owner/hull state in a separate entity. Do not register an unsafe partial vehicle.
2. Integrate acquisition, appearance, steering and cues; wire the actual pressure owner's rated and leak-aware contract through data, not AreaExposure edits.
3. Run offline adversarial checks and add runtime tests for mounting, leaks, rating boundaries, ownership, unload and reload; the future build must run these and both seam crossings.

The pressure commit e9511b5e6 is not on main as of 2026-12-27. It rates direct vehicle types through 800 blocks but hard-codes leak=false. Current main has the older unconditional sealed-vehicle exemption. Neither can correctly protect a leaking nautilus through a tag alone. Do not add the entity to a sealed tag until a real leak-aware contract is available. Motion's offline Python suite checks its model and source expressions, not the execution of Java or an entity. The GameTest exercises Java but has not run.

2026-12-27 continuation: `NautilusEgress` enumerates bounded offsets and returns empty when all are rejected; its offline model/source checks pass. `NautilusEgressGameTest` exercises that Java search in a future build and has not run. This is only a candidate search: the entity must check all chunks intersecting the passenger's full bounding box, collisions and hazards, and decide what happens if no exit exists, including forced removal, death and dimension transfer. It is not a rideable entity and does not itself keep a rider safe. The pressure contract remains under #3689; no sealed tag was added.
