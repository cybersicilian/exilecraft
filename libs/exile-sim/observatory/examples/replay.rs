//! Read exactly one browser request from stdin. No game, database or file access.
use std::io::{self, Read};

fn main() -> Result<(), Box<dyn std::error::Error>> {
    let mut bytes = Vec::new();
    io::stdin()
        .take(32 * 1024 * 1024 + 1)
        .read_to_end(&mut bytes)?;
    if bytes.len() > 32 * 1024 * 1024 {
        return Err("Snapshot exceeds 32 MiB".into());
    }
    let report = observatory::compare(&bytes)?;
    serde_json::to_writer(io::stdout().lock(), &report)?;
    Ok(())
}
