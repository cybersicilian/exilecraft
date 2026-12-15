//! Commit a contract document as canonical byte fragments followed by one commit row.
//! A partial tail can never be selected by a save. Sequence numbers address exact
//! generations, including a save made while the next round was still in flight.
use super::{Res, err};
use annal_det::Value;
use annal_sim::proposal::{Lane, commit};
use annal_store::{Draft, Log, dir::FsDir, row::UNCLOCKED};
use flate2::{Compression, read::ZlibDecoder, write::ZlibEncoder};
use serde::{Serialize, de::DeserializeOwned};
use std::io::{Read, Write};
use std::path::Path;

const PART: u32 = 1;
pub const SEASON: u32 = 2;
pub const LEDGER: u32 = 3;
pub const ECONOMY: u32 = 4;
pub const BUILDING: u32 = 5;
pub struct Book(Log<FsDir>, #[allow(dead_code)] annald::guard::Guard);

impl Book {
    pub fn open(path: &Path) -> Res<Self> {
        std::fs::create_dir_all(path).map_err(err)?;
        let lock = annald::guard::Guard::take(path).map_err(err)?;
        let log = Log::open(FsDir::open(path).map_err(err)?).map_err(err)?;
        Ok(Self(log, lock))
    }

    pub fn latest(&self, kind: u32) -> Res<Option<u64>> {
        let mut last = None;
        self.0
            .rows_in(0, self.0.next_seq(), |rows| {
                if let Some(r) = rows.iter().rev().find(|r| r.kind == kind) {
                    last = Some(r.seq);
                }
            })
            .map_err(err)?;
        Ok(last)
    }

    pub fn put(&mut self, kind: u32, tick: u64, doc: &impl Serialize) -> Res<u64> {
        let mut zip = ZlibEncoder::new(Vec::new(), Compression::fast());
        serde_json::to_writer(&mut zip, doc).map_err(err)?;
        zip.flush().map_err(err)?;
        let bytes = zip.finish().map_err(err)?;
        let first = self.0.next_seq();
        let row = |kind, payload: Value| Draft {
            kind,
            time: (tick / 20) as u32,
            precision: if kind == ECONOMY || kind == BUILDING { 0 } else { UNCLOCKED },
            roles: vec![],
            causes: vec![],
            payload: payload.encode(),
        };
        let mut batch: Vec<_> = bytes
            .chunks(1000000)
            .map(|x| row(PART, Value::Bytes(x.to_vec())))
            .collect();
        let seq = first + batch.len() as u64;
        batch.push(row(kind, Value::Int(first as i64)));
        if let Err(e) = self.0.append_batch(batch.clone()) {
            if !matches!(e, annal_store::StoreError::Limit(_)) {
                return Err(err(e));
            }
            self.seal()?;
            self.0.append_batch(batch).map_err(err)?;
        }
        Ok(seq)
    }

    pub fn get<T: DeserializeOwned>(&self, seq: u64, kind: u32) -> Res<T> {
        let end = self.0.rows_at(&[seq]).map_err(err)?;
        let Some(row) = end.first().filter(|r| r.kind == kind) else {
            return Err("wrong checkpoint".into());
        };
        let Value::Int(start) = Value::decode(&row.payload).map_err(err)? else {
            return Err("invalid checkpoint".into());
        };
        if start < 0 || !(1..=68).contains(&seq.saturating_sub(start as u64)) {
            return Err("invalid extent".into());
        }
        let mut bytes = Vec::new();
        for r in self.0.rows_at(&(start as u64..seq).collect::<Vec<_>>()).map_err(err)? {
            if r.kind != PART {
                return Err("incomplete checkpoint".into());
            }
            let Value::Bytes(b) = Value::decode(&r.payload).map_err(err)? else {
                return Err("invalid part".into());
            };
            bytes.extend(b);
        }
        let mut out = Vec::new();
        ZlibDecoder::new(&bytes[..])
            .take(256 << 20)
            .read_to_end(&mut out)
            .map_err(err)?;
        serde_json::from_slice(&out).map_err(err)
    }

    /// Writes a round's pack events, lane by lane (each lane one place), and returns the numbers they were given.
    pub fn commit(&mut self, lanes: Vec<Lane>) -> Res<Vec<(u64, Vec<u64>)>> {
        if lanes.iter().all(|l| l.proposals.is_empty()) {
            return Ok(lanes.into_iter().map(|l| (l.target, vec![])).collect());
        }
        match commit(&mut self.0, lanes.clone()) {
            Err(annal_store::StoreError::Limit(_)) => {
                self.seal()?;
                commit(&mut self.0, lanes).map_err(err)
            }
            r => r.map_err(err),
        }
    }

    pub fn seal(&mut self) -> Res<()> {
        self.0.seal().map(drop).map_err(err)
    }
}
