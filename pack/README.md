# The pack manifest (packwiz)

This folder is the modpack itself as a [packwiz](https://packwiz.infra.link/) manifest: one `.pw.toml` per third-party
mod (pinned version and hash), config overrides, and the pack's own jars and data packs.

- Add a mod: `cd pack && packwiz modrinth add <slug>` (or `packwiz curseforge add <slug>`). Check the roster in the
  plan first: every mod has to fit the pack's rules (no vanilla gear, magic rooted in tech, and so on).
- Refresh the index after a hand edit: `packwiz refresh`.
- Export for the launcher: `packwiz modrinth export` (a .mrpack for Prism Launcher or the Modrinth app).

Nothing is added yet. The first wave is the core of the roster: Create, Neo Tinkers' and Neo Mantle, Apotheosis and
Apothic Enchanting, AE2, Curios, and a unifier (AlmostUnified).
