//! Retention and packaging for a finished world (U11, #3176). Three steps, in order:
//!
//! 1. [`digest_eras`]: before detail is culled, one `archive.era` row an era says how many rows of each bulk kind the
//!    era held, so the counts survive the cull (the "digests that replace culled detail" of the retention levels).
//! 2. [`compact_all`]: the sealed segments are merged into cold segments as large as the store allows, culling the
//!    rows a policy picks. A row any later row names as a cause is kept whole (the store's own rule).
//! 3. [`package`]: the log's files, with fixity (a hash of every file), the schema as text, the written encoding
//!    (`WAIST.md`) and the reference decoders (the Python script, and the WebAssembly module when given), so the
//!    archive can be read without this project. [`verify`] checks the fixity.
//!
//! Laws (draft, T2): compaction preserves every row's sequence number, kind or cull, time and causes; the era digests'
//! counts equal the rows they stand for; a packaged archive verifies, and fails to when any byte changes.
#![forbid(unsafe_code)]

use annal_det::{Hash, Value};
use annal_lorelog::standing::Standing;
use annal_model::{Kind, ModelError, Schema};
use annal_store::dir::{Dir, Res, StoreError};
use annal_store::limits::MAX_SEGMENT_ROWS;
use annal_store::retain::Compaction;
use annal_store::Log;
use std::collections::BTreeMap;

pub const ERA: u32 = 2400;
pub const R_ERA: u32 = 1;

pub fn kinds() -> Vec<Kind> {
    vec![Kind::new(ERA, "archive.era", &[(R_ERA, "era")])]
}

/// The written encoding and the Python decoder, carried in every archive.
pub const ENCODING: &str = include_str!("../../../WAIST.md");
pub const DECODE_PY: &str = include_str!("../../../tools/annal_decode.py");

/// The names of an archive's own files, beside the log's.
pub const FIXITY: &str = "ARCHIVE-fixity.txt";
pub const SCHEMA: &str = "ARCHIVE-schema.txt";
pub const ENCODING_FILE: &str = "ARCHIVE-encoding.md";
pub const DECODE_PY_FILE: &str = "ARCHIVE-decode.py";
pub const DECODE_WASM_FILE: &str = "ARCHIVE-decode.wasm";

/// Appends one `archive.era` row for each era (of `era` time units) that ends at or before `before`, counting the
/// rows of `bulk` kinds it held: its body is `[[kind, count], ...]`, kinds in order. Returns the rows written.
pub fn digest_eras<D: Dir>(log: &mut Log<D>, schema: &Schema, era: u32, before: u32, bulk: &[u32]) -> Result<u64, ModelError> {
    let mut standing = Standing::new(era);
    let mut rows = Vec::new();
    log.rows_in(0, log.next_seq(), |chunk| rows.extend(chunk.iter().filter(|r| r.time < before && bulk.contains(&r.kind)).cloned()))?;
    standing.apply(&rows);
    let mut by_era: BTreeMap<u32, Vec<Value>> = BTreeMap::new();
    for (&(e, kind), &n) in &standing.by_era {
        if (e + 1).saturating_mul(era) <= before {
            by_era.entry(e).or_default().push(Value::List(vec![Value::Int(i64::from(kind)), Value::Int(n as i64)]));
        }
    }
    let mut written = 0;
    for (e, counts) in by_era {
        let payload = schema.write(ERA, Value::List(counts))?;
        log.append(ERA, (e + 1) * era - 1, 0, vec![(R_ERA, u64::from(e))], vec![], payload)?;
        written += 1;
    }
    log.seal()?;
    Ok(written)
}

/// What [`compact_all`] did.
#[derive(Clone, Copy, Debug, Default, PartialEq, Eq)]
pub struct Compacted {
    pub before: usize,
    pub after: usize,
    pub rows: u64,
    pub culled: u64,
    pub kept_for_a_reference: u64,
}

/// Merges runs of sealed segments into cold segments of at most the store's limit of rows, culling the rows `cull`
/// picks. Removes the files nothing refers to any more.
pub fn compact_all<D: Dir>(log: &mut Log<D>, cull: impl Fn(&annal_store::Row) -> bool) -> Res<Compacted> {
    let mut out = Compacted { before: log.segments().len(), ..Compacted::default() };
    let mut i = 0;
    while i < log.segments().len() {
        let segs = log.segments();
        let (mut j, mut total) = (i, 0u64);
        while j < segs.len() && total + segs[j].count <= MAX_SEGMENT_ROWS as u64 {
            total += segs[j].count;
            j += 1;
        }
        let j = j.max(i + 1);
        let c: Compaction = log.compact(i, j, &cull)?;
        out.rows += c.rows;
        out.culled += c.culled;
        out.kept_for_a_reference += c.kept_for_a_reference;
        i += 1;
    }
    log.sweep()?;
    out.after = log.segments().len();
    Ok(out)
}

/// The schema as text: `kind ID NAME version V` then `role ID NAME` lines, one block a kind.
pub fn schema_text(schema: &Schema) -> String {
    let mut out = String::from("annal-schema 1\n");
    for k in schema.kinds() {
        out.push_str(&format!("kind {} {} version {}\n", k.id, k.name, k.version()));
        for (id, name) in &k.roles {
            out.push_str(&format!("role {id} {name}\n"));
        }
    }
    out
}

/// What [`package`] wrote.
#[derive(Clone, Copy, Debug, Default, PartialEq, Eq)]
pub struct Package {
    pub files: usize,
    pub bytes: u64,
    /// Bytes of the log's own files.
    pub log_bytes: u64,
}

/// Writes an archive of `log` into `out`: every file the log refers to, the schema, the encoding, the decoders, and
/// last the fixity list (`HASH NAME` a line, names in order).
pub fn package<D: Dir, O: Dir>(log: &Log<D>, schema: &Schema, out: &mut O, wasm: Option<&[u8]>) -> Res<Package> {
    let loose = log.audit()?.loose_files;
    let mut pkg = Package::default();
    let mut fixity: BTreeMap<String, Hash> = BTreeMap::new();
    let mut put = |out: &mut O, name: &str, bytes: &[u8], pkg: &mut Package| -> Res<()> {
        out.write_atomic(name, bytes)?;
        fixity.insert(name.to_owned(), Hash::of(bytes));
        pkg.files += 1;
        pkg.bytes += bytes.len() as u64;
        Ok(())
    };
    for name in log.dir().list()? {
        if loose.contains(&name) {
            continue;
        }
        let bytes = log.dir().read(&name)?.ok_or(StoreError::Row("a listed file is gone"))?;
        pkg.log_bytes += bytes.len() as u64;
        put(out, &name, &bytes, &mut pkg)?;
    }
    put(out, SCHEMA, schema_text(schema).as_bytes(), &mut pkg)?;
    put(out, ENCODING_FILE, ENCODING.as_bytes(), &mut pkg)?;
    put(out, DECODE_PY_FILE, DECODE_PY.as_bytes(), &mut pkg)?;
    if let Some(w) = wasm {
        put(out, DECODE_WASM_FILE, w, &mut pkg)?;
    }
    let list: String = fixity.iter().map(|(n, h)| format!("{} {n}\n", h.hex())).collect();
    out.write_atomic(FIXITY, list.as_bytes())?;
    pkg.files += 1;
    pkg.bytes += list.len() as u64;
    Ok(pkg)
}

/// Checks an archive's fixity: every listed file is there with its hash. Returns the files checked, or the first
/// that fails.
pub fn verify<O: Dir>(dir: &O) -> Result<usize, String> {
    let list = dir.read(FIXITY).map_err(|e| format!("{e:?}"))?.ok_or("no fixity list")?;
    let text = String::from_utf8(list).map_err(|_| "the fixity list is not text")?;
    let mut n = 0;
    for line in text.lines() {
        let (hash, name) = line.split_once(' ').ok_or_else(|| format!("a bad line: {line}"))?;
        let bytes = dir.read(name).map_err(|e| format!("{e:?}"))?.ok_or_else(|| format!("{name} is missing"))?;
        if Hash::of(&bytes).hex() != hash {
            return Err(format!("{name} does not match its hash"));
        }
        n += 1;
    }
    Ok(n)
}

/// The bytes a folder holds.
pub fn size<O: Dir>(dir: &O) -> Res<u64> {
    let mut total = 0;
    for name in dir.list()? {
        total += dir.read(&name)?.map_or(0, |b| b.len() as u64);
    }
    Ok(total)
}
