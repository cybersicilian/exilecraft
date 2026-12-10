//! annal-gm (U12, #3177): the tabletop adapter. A campaign is a small text file: the world's seed and size, how many
//! years have passed, and every deed recorded. The world is not stored: it is rebuilt by replaying the years with the
//! deeds in them, which gives the same world every time (the engine's determinism is the save format).
//!
//! ```text
//! annal-campaign 1
//! seed 7
//! regions 24
//! year 60
//! deed 1 900 3 2 40      % id actor place act year
//! ```
//!
//! Everything shown is built from the record's numbers under fixed labels: there is no generated free text.
#![forbid(unsafe_code)]

use annal_slice::{Config, World};
use annal_std_deeds::Deed;
use std::collections::BTreeMap;
use std::fmt::Write as _;
use std::path::Path;

pub const HEADER: &str = "annal-campaign 1";

#[derive(Clone, Debug, PartialEq, Eq)]
pub struct Campaign {
    pub seed: u64,
    pub regions: u32,
    pub year: u32,
    pub deeds: Vec<Deed>,
}

impl Campaign {
    pub fn new(seed: u64, regions: u32) -> Campaign {
        Campaign { seed, regions: regions.clamp(4, 400), year: 0, deeds: Vec::new() }
    }

    pub fn render(&self) -> String {
        let mut out = format!("{HEADER}\nseed {}\nregions {}\nyear {}\n", self.seed, self.regions, self.year);
        for d in &self.deeds {
            let _ = writeln!(out, "deed {} {} {} {} {}", d.id, d.actor, d.place, d.act, d.year);
        }
        out
    }

    pub fn parse(text: &str) -> Result<Campaign, String> {
        let mut lines = text.lines().map(|l| l.split('%').next().unwrap_or("").trim()).filter(|l| !l.is_empty());
        if lines.next() != Some(HEADER) {
            return Err(format!("not a campaign: the first line must be `{HEADER}`"));
        }
        let mut c = Campaign::new(0, 4);
        for line in lines {
            let w: Vec<&str> = line.split_whitespace().collect();
            let n = |i: usize| w.get(i).and_then(|x| x.parse::<u64>().ok()).ok_or_else(|| format!("a bad line: {line}"));
            match w[0] {
                "seed" => c.seed = n(1)?,
                "regions" => c.regions = n(1)? as u32,
                "year" => c.year = n(1)? as u32,
                "deed" => c.deeds.push(Deed { id: n(1)?, actor: n(2)?, place: n(3)? as u32, act: n(4)? as u32, year: n(5)? as u32 }),
                _ => return Err(format!("a bad line: {line}")),
            }
        }
        Ok(c)
    }

    /// Records a deed done now (in the current year, so the next advance tells it). Returns its id.
    pub fn deed(&mut self, actor: u64, place: u32, act: u32) -> Result<u64, String> {
        if place >= self.regions {
            return Err(format!("no place {place}: places are 0 to {}", self.regions - 1));
        }
        let id = self.deeds.iter().map(|d| d.id).max().unwrap_or(0) + 1;
        self.deeds.push(Deed { id, actor, place, act, year: self.year });
        Ok(id)
    }

    /// The world as it stands: the years replayed with their deeds.
    pub fn world(&self, threads: usize) -> Result<World, String> {
        let cfg = Config { seal_every: 25, ..Config::new(self.seed, self.regions, self.year, threads) };
        let mut w = World::new(cfg).map_err(|e| format!("{e:?}"))?;
        for d in &self.deeds {
            w.take_deed(*d);
        }
        for y in 0..self.year {
            w.year(y).map_err(|e| format!("{e:?}"))?;
        }
        Ok(w)
    }
}

/// What a place's people believe, one line a tale.
pub fn ask(w: &World, place: u32) -> String {
    let Some(r) = w.regions.get(place as usize) else { return format!("no place {place}\n") };
    let mut out = format!("place {place}: {}\n", if r.living() { format!("{} people", r.people.as_ref().map_or(0, |p| p.pool.total())) } else if r.people.is_some() { "in ruin".into() } else { "never settled".into() });
    for (named, property, value, actor) in w.beliefs(place) {
        match actor {
            Some(a) => {
                let _ = writeln!(out, "  believes actor {a} did deed {} in year {value}", named & ((1 << 40) - 1));
            }
            None => {
                let _ = writeln!(out, "  believes {} {named} happened in year {value}", if property == annal_slice::BURNED_IN { "burning" } else { "event" });
            }
        }
    }
    out
}

/// Fame, most famous first: `actor A heard of in N places`.
pub fn fame(w: &World) -> String {
    let mut f: Vec<(u64, usize)> = w.fame().into_iter().collect();
    f.sort_by(|a, b| b.1.cmp(&a.1).then(a.0.cmp(&b.0)));
    f.iter().map(|(a, n)| format!("actor {a} heard of in {n} places\n")).collect()
}

/// A vault of linked notes: an index, a note a place, an actor and a deed, linked with `[[...]]`.
pub fn export(w: &World, c: &Campaign, vault: &Path) -> std::io::Result<usize> {
    std::fs::create_dir_all(vault)?;
    let mut notes: BTreeMap<String, String> = BTreeMap::new();
    let fame = w.fame();
    let mut index = format!("# Campaign\n\nSeed {}, {} places, year {}.\n\n## Places\n\n", c.seed, c.regions, c.year);
    for i in 0..w.regions.len() {
        let name = format!("Place {i}");
        let _ = writeln!(index, "- [[{name}]]");
        let holder = w.realm.holder.get(&(i as u32)).map(|p| format!("Held by polity {p}.\n\n")).unwrap_or_default();
        let mut note = format!("# {name}\n\n{}{holder}## Neighbours\n\n", ask(w, i as u32).lines().next().unwrap_or("").to_owned() + "\n\n");
        for n in &w.graph.next[i] {
            let _ = writeln!(note, "- [[Place {n}]]");
        }
        note.push_str("\n## Believes\n\n");
        for (named, _, value, actor) in w.beliefs(i as u32) {
            match actor {
                Some(a) => {
                    let _ = writeln!(note, "- [[Deed {}]] by [[Actor {a}]], year {value}", named & ((1 << 40) - 1));
                }
                None => {
                    let _ = writeln!(note, "- burning {named}, year {value}");
                }
            }
        }
        notes.insert(name, note);
    }
    index.push_str("\n## Actors\n\n");
    let actors: std::collections::BTreeSet<u64> = c.deeds.iter().map(|d| d.actor).collect();
    for a in actors {
        let _ = writeln!(index, "- [[Actor {a}]]");
        let mut note = format!("# Actor {a}\n\nHeard of in {} places.\n\n## Deeds\n\n", fame.get(&a).copied().unwrap_or(0));
        for d in c.deeds.iter().filter(|d| d.actor == a) {
            let _ = writeln!(note, "- [[Deed {}]]", d.id);
        }
        notes.insert(format!("Actor {a}"), note);
    }
    for d in &c.deeds {
        let heard: Vec<u32> = w.tales.iter().find(|t| t.named == annal_slice::ent(annal_slice::DEEDS, d.id)).map(|t| t.places.clone()).unwrap_or_default();
        let mut note = format!("# Deed {}\n\nBy [[Actor {}]] at [[Place {}]] in year {}, act {}.\n\n## Heard in\n\n", d.id, d.actor, d.place, d.year, d.act);
        for p in heard {
            let _ = writeln!(note, "- [[Place {p}]]");
        }
        notes.insert(format!("Deed {}", d.id), note);
    }
    notes.insert("Index".into(), index);
    notes.insert("Campaign".into(), format!("```\n{}```\n", c.render()));
    for (name, text) in &notes {
        std::fs::write(vault.join(format!("{name}.md")), text)?;
    }
    Ok(notes.len())
}

/// Reads a campaign back from a vault (its `Campaign.md`), plus any `- deed ACTOR PLACE ACT` lines in a
/// `Session*.md` note, recorded as done now. Returns the campaign and how many session deeds were added.
pub fn import(vault: &Path) -> Result<(Campaign, usize), String> {
    let text = std::fs::read_to_string(vault.join("Campaign.md")).map_err(|e| e.to_string())?;
    let inner: String = text.lines().filter(|l| !l.starts_with("```")).map(|l| format!("{l}\n")).collect();
    let mut c = Campaign::parse(&inner)?;
    let mut added = 0;
    let mut sessions: Vec<_> = std::fs::read_dir(vault).map_err(|e| e.to_string())?.filter_map(Result::ok).map(|e| e.path()).filter(|p| p.file_name().and_then(|n| n.to_str()).is_some_and(|n| n.starts_with("Session") && n.ends_with(".md"))).collect();
    sessions.sort();
    for s in sessions {
        for line in std::fs::read_to_string(&s).map_err(|e| e.to_string())?.lines() {
            let w: Vec<&str> = line.trim().split_whitespace().collect();
            if let ["-", "deed", a, p, act] = w.as_slice() {
                let n = |x: &str| x.parse::<u64>().map_err(|_| format!("a bad deed line: {line}"));
                c.deed(n(a)?, n(p)? as u32, n(act)? as u32)?;
                added += 1;
            }
        }
    }
    Ok((c, added))
}
