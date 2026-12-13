//! The legends page: everything the record holds about one entity, as of a point. Its events, oldest first, each
//! with the roles the entity had in it, and the claims made about it. The index says which rows; the log reads
//! each segment they fall in once.

use crate::claims::{Claim, ClaimKind, ModelError};
use crate::index::Index;
use crate::schema::Schema;
use annal_store::dir::Dir;
use annal_store::{Log, Row};

#[derive(Clone, Debug, PartialEq)]
pub struct Legend {
    pub entity: u64,
    /// Each event the entity took part in, with every role it had there.
    pub events: Vec<(Row, Vec<u32>)>,
    /// The claims about the entity (it is their subject), by anyone.
    pub claims: Vec<Claim>,
}

/// The legend of `entity` from the rows before `as_of`. With no `claims` kind, claims are left as plain events.
pub fn legend<D: Dir>(log: &Log<D>, index: &Index, schema: &Schema, claims: Option<&ClaimKind>, entity: u64, as_of: u64) -> Result<Legend, ModelError> {
    legend_page(log, index, schema, claims, entity, as_of, 0, usize::MAX).map(|(page, _)| page)
}

/// One page of a legend: the entity's events `from..from + len`, oldest first, with the claims among them, and how
/// many events it has in all. An entity with thousands of events is read a page at a time, and a page reads only the
/// segments its own events are in.
#[allow(clippy::too_many_arguments)]
pub fn legend_page<D: Dir>(log: &Log<D>, index: &Index, schema: &Schema, claims: Option<&ClaimKind>, entity: u64, as_of: u64, from: usize, len: usize) -> Result<(Legend, usize), ModelError> {
    let mut seqs: Vec<u64> = Vec::new();
    let mut roles: Vec<Vec<u32>> = Vec::new();
    for (seq, role) in index.of_entity(log.dir(), entity, as_of)? {
        if seqs.last() == Some(&seq) {
            roles.last_mut().expect("one a seq").push(role);
        } else {
            seqs.push(seq);
            roles.push(vec![role]);
        }
    }
    let total = seqs.len();
    let (start, end) = (from.min(total), from.saturating_add(len).min(total));
    let (seqs, roles) = (&seqs[start..end], roles[start..end].to_vec());
    let rows = log.rows_at(seqs)?;
    let about = match claims {
        Some(kind) => {
            let subject: Vec<Row> = rows.iter().zip(&roles).filter(|(_, r)| r.contains(&kind.subject)).map(|(row, _)| row.clone()).collect();
            kind.among(schema, &subject)?
        }
        None => Vec::new(),
    };
    Ok((Legend { entity, events: rows.into_iter().zip(roles).collect(), claims: about }, total))
}

#[cfg(test)]
mod tests {
    use super::*;
    use crate::claims::Rank;
    use crate::schema::Kind;
    use annal_det::Value;
    use annal_store::dir::FsDir;
    use annal_store::fixture;
    use std::collections::BTreeMap;

    #[test]
    fn a_legend_from_disk_is_what_a_scan_finds() {
        check(9_000, 600);
    }

    /// The timing run, for a release build: `cargo test --release -p annal-model -- --ignored --nocapture`.
    #[test]
    #[ignore]
    fn a_legend_from_a_larger_world_on_disk() {
        check(60_000, 2_000);
    }

    /// A world on disk: `total` fixture rows sealed every `seal`, with a few claims at the end, indexed. The legend
    /// of its busiest entity is what a scan of every row finds, and is timed from the files.
    fn check(total: u64, seal: u64) {
        let folder = std::env::temp_dir().join(format!("annal-legend-{}-{total}", std::process::id()));
        let _ = std::fs::remove_dir_all(&folder);
        std::fs::create_dir_all(&folder).unwrap();
        let built = fixture::build(77, total, seal).unwrap();
        for name in built.dir().list().unwrap() {
            std::fs::write(folder.join(&name), built.dir().read(&name).unwrap().unwrap()).unwrap();
        }
        drop(built);
        let mut log = Log::open(FsDir::open(&folder).unwrap()).unwrap();
        let mut count: BTreeMap<u64, usize> = BTreeMap::new();
        log.rows().unwrap().iter().flat_map(|r| r.roles.iter().map(|(_, e)| *e)).for_each(|e| *count.entry(e).or_default() += 1);
        let (&busiest, _) = count.iter().max_by_key(|(_, n)| **n).unwrap();

        let ck = ClaimKind { kind: 4_000_000, subject: 1, holder: 2 };
        let schema = Schema::new(vec![Kind::new(ck.kind, "claim", &[(1, "subject"), (2, "holder")])]).unwrap();
        for (holder, value, rank) in [(None, 100, Rank::Normal), (Some(5), 90, Rank::Normal), (Some(5), 90, Rank::Deprecated)] {
            let payload = schema.write(ck.kind, ClaimKind::body(1, Value::Int(value), rank)).unwrap();
            log.append(ck.kind, 0, 0, ck.roles(busiest, holder), vec![], payload).unwrap();
        }
        let rows = log.rows().unwrap();
        let index = Index::EMPTY.extend_with(log.dir_mut(), &schema, &rows).unwrap();
        // Reopened, as a reader would find it.
        drop(log);
        let log = Log::open(FsDir::open(&folder).unwrap()).unwrap();

        let mut best = std::time::Duration::MAX;
        let mut page = None;
        for _ in 0..5 {
            let started = std::time::Instant::now();
            page = Some(legend(&log, &index, &schema, Some(&ck), busiest, u64::MAX).unwrap());
            best = best.min(started.elapsed());
        }
        let page = page.unwrap();
        let want: Vec<(Row, Vec<u32>)> = rows
            .iter()
            .filter(|r| r.roles.iter().any(|(_, e)| *e == busiest))
            .map(|r| (r.clone(), r.roles.iter().filter(|(_, e)| *e == busiest).map(|(role, _)| *role).collect()))
            .collect();
        assert_eq!(page.events, want);
        assert_eq!(page.claims.len(), 3);
        assert_eq!(crate::claims::believed(&page.claims, None, 1), Some(&Value::Int(100)));
        assert_eq!(crate::claims::believed(&page.claims, Some(5), 1), None, "the holder took it back");
        let segments = page.events.iter().map(|(r, _)| r.seq / seal).collect::<std::collections::BTreeSet<_>>().len();
        println!("legend from disk: {} events in {segments} segments of {seal} rows, {} rows in all: {best:?}", page.events.len(), rows.len());
        // As of an earlier point the page is shorter and holds nothing later.
        let early = legend(&log, &index, &schema, Some(&ck), busiest, total / 2).unwrap();
        assert!(early.events.len() < page.events.len() && early.events.iter().all(|(r, _)| r.seq < total / 2) && early.claims.is_empty());
        std::fs::remove_dir_all(&folder).unwrap();
    }
}
