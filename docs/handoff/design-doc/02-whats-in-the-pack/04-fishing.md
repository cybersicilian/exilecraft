[← 02-whats-in-the-pack (index)](../02-whats-in-the-pack.md)

## Fishing

Fishing becomes a real activity with its own catches, crates and quests (Ian, 28 Nov 2026), tied to the Fishing skill in Exile Core.

- **What bites depends on where and when:** biome, depth (surface, caves, the deep), weather, time of day and moon phase. Every Frontier biome and the Nether have their own fish, and the Nether is fished in lava with a heat-proof line.
- **Fishing power** comes from the rod (a Tinkers rod built in Exile Tinkers, its material sets power and its modifiers add traits), the bait (made in Create mixers from bugs, worms and fish scraps), and the Fishing skill level.
- **Crates.** Each biome and tier has a crate with that place's materials, accessories, bait and currency. Higher fishing power means more crates and better ones.
- **Quest fish.** A tenth resident, the Netmender, asks for one strange fish a day and pays in accessories, bait and rod parts. Any player in the group can turn it in.
- **Tech side.** Fish feed the cooking and meals system. A Create-driven trawler net catches common fish on its own; better parts mean more catch and higher quality, but quest fish and crates still need a player with a rod.

What I still need to check: whether an existing 1.21.1 fishing mod, such as Aquaculture 2, can supply catch tables without adding non-Tinkers rods. If not, fishing is built in Exile Frontier as data-driven catch tables.

## Frontier build plan

We write the track as one NeoForge 1.21.1 mod, Exile Frontier, because no existing mod gives Terraria-style arrivals without bringing its own game along. What I checked on 28 Nov 2026:

| Mod | 1.21.1 NeoForge | Verdict |
| --- | --- | --- |
| [Confluence: Otherworld](https://www.curseforge.com/minecraft/mc-mods/confluence) | Yes, LGPL-3 | Out. It's a straight Terraria port (its NPCs, bosses and names), and it brings its own weapons, guns and armor, which the gear rule forbids |
| [Easy NPC](https://modrinth.com/mod/easy-npc) | Yes, MIT, 7.17 | Not for town folk: dialogs and trades, but no housing or arrival logic. Fine later for one-off quest NPCs |
| MineColonies, [Sim-U-Kraft](https://modrinth.com/mod/70LWU0bA), [Folkways](https://github.com/IzakyL/folkways), [Kithkyn](https://github.com/Quzzar/kithkyn) | Yes | Out. Colony and city sims with workers and builders, a different game from residents who arrive and sell |
| [TerraBlender](https://modrinth.com/mod/terrablender) | Yes, LGPL-3 | In. Places our biomes inside Tectonic and Terralith |
| GeckoLib 4 | Yes (CelesTech needs it already) | In. Boss models and animations |

What's in Exile Frontier: residents (one entity type driven by JSON definitions, the dawn arrival check, trades through the vanilla merchant screen), bosses (a shared boss base with phases, arena rule and boss bar, plus summon items), and biomes (TerraBlender region, Dissonance spread, the crater event). It reads rooms from Exile Core's scanner. Until Exile Core ships, Frontier carries a small stand-in scanner behind the same interface, so we can test residents now.

First slice, in order:

1. Mod skeleton at mods/exile-frontier in the pack repo, NeoForge 21.1.267, ModDevGradle.
2. Residents: Wayfinder, Peddler and Mender, with arrival conditions, trades and lines as data, plus game tests for room checks and arrivals.
3. The Tolling Ring: summon item, two-phase fight, drops and Tuned Core (placeholder model until art).
4. Verdigris Wilds as the first biome (it doesn't spread, so it's the simplest).
5. Playtest in the dev instance, then the Dissonance and the Matriarch.

