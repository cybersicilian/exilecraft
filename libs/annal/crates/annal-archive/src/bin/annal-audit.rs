//! `annal-audit <folder>`: walks a real log or archive folder and reports its chain, references and limits. Checks
//! the fixity list when there is one, opens the log read-only, and runs [`annal_store::Log::audit`] over every
//! branch. Exits 0 when everything holds, 1 with the first break otherwise.

use annal_store::dir::FsDir;
use annal_store::limits::{MAX_BRANCHES, MAX_SEGMENTS, MAX_SEGMENT_ROWS, MAX_SNAPSHOTS};
use annal_store::Log;

fn main() {
    let Some(folder) = std::env::args().nth(1) else {
        eprintln!("usage: annal-audit <folder>");
        std::process::exit(2);
    };
    match audit(&folder) {
        Ok(report) => println!("{report}"),
        Err(why) => {
            eprintln!("annal-audit: {folder}: {why}");
            std::process::exit(1);
        }
    }
}

fn audit(folder: &str) -> Result<String, String> {
    let dir = FsDir::open(folder).map_err(|e| format!("{e:?}"))?;
    let mut lines = Vec::new();
    if annal_store::Dir::read(&dir, annal_archive::FIXITY).map_err(|e| format!("{e:?}"))?.is_some() {
        lines.push(format!("fixity: {} files ok", annal_archive::verify(&dir)?));
    }
    let log = Log::view(dir).map_err(|e| format!("the log does not open: {e:?}"))?;
    let a = log.audit().map_err(|e| format!("the chain breaks: {e:?}"))?;
    lines.push(format!("chain: {} branches, {} segments ({} cold), {} rows ({} culled), {} snapshots, {} chunks", a.branches, a.segments, a.cold, a.rows, a.culled, a.snapshots, a.chunks));
    if !a.cites_culled.is_empty() {
        return Err(format!("{} rows cite a culled row, first {:?}", a.cites_culled.len(), a.cites_culled[0]));
    }
    lines.push("references: no row cites a culled row".into());
    let widest = log.segments().iter().map(|s| s.count).max().unwrap_or(0);
    let within = a.branches as usize <= MAX_BRANCHES && log.segments().len() <= MAX_SEGMENTS && widest as usize <= MAX_SEGMENT_ROWS && log.snapshots().len() <= MAX_SNAPSHOTS;
    if !within {
        return Err("past a declared limit".into());
    }
    lines.push(format!("limits: widest segment {widest} of {MAX_SEGMENT_ROWS} rows, {} of {MAX_SEGMENTS} segments", log.segments().len()));
    if !a.loose_files.is_empty() {
        lines.push(format!("loose: {} files nothing refers to (the archive's own files, or garbage a sweep removes)", a.loose_files.len()));
    }
    Ok(lines.join("\n"))
}
