//! `decode SEGMENT_FILE` prints a sealed segment as text (`segment::text`). `decode --make FOLDER` writes the
//! fixture log (seed 2026, 2,000 events, sealed every 512) into FOLDER, for trying readers on.

use annal_store::dir::Dir;
use annal_store::{fixture, segment};

fn main() -> Result<(), String> {
    let args: Vec<String> = std::env::args().skip(1).collect();
    match args.iter().map(String::as_str).collect::<Vec<_>>().as_slice() {
        ["--make", folder] => {
            let log = fixture::build(2026, 2_000, 512).map_err(|e| format!("{e:?}"))?;
            std::fs::create_dir_all(folder).map_err(|e| e.to_string())?;
            for name in log.dir().list().map_err(|e| format!("{e:?}"))? {
                let bytes = log.dir().read(&name).map_err(|e| format!("{e:?}"))?.unwrap_or_default();
                std::fs::write(std::path::Path::new(folder).join(&name), bytes).map_err(|e| e.to_string())?;
            }
            Ok(())
        }
        [file] => {
            let bytes = std::fs::read(file).map_err(|e| e.to_string())?;
            print!("{}", segment::text(&bytes).map_err(|e| format!("{e:?}"))?);
            Ok(())
        }
        _ => Err("usage: decode SEGMENT_FILE | decode --make FOLDER".into()),
    }
}
