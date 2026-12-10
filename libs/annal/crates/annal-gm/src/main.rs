//! The game master's tool. Every command reads and writes `DIR/campaign.txt`.
//!
//!   annal-gm new DIR SEED REGIONS       a new campaign
//!   annal-gm advance DIR [YEARS]        advance the world (one year, four seasons, by default)
//!   annal-gm deed DIR ACTOR PLACE ACT   record a session's event as a deed, done now
//!   annal-gm ask DIR PLACE              what a place believes
//!   annal-gm fame DIR                   who is heard of, and where
//!   annal-gm export DIR VAULT           a vault of linked notes
//!   annal-gm import VAULT DIR           a campaign from a vault, with its Session notes' deeds

use annal_gm::{ask, export, fame, import, Campaign};
use std::path::Path;

fn main() {
    if let Err(e) = run(&std::env::args().skip(1).collect::<Vec<_>>()) {
        eprintln!("annal-gm: {e}");
        std::process::exit(1);
    }
}

fn load(dir: &str) -> Result<Campaign, String> {
    Campaign::parse(&std::fs::read_to_string(Path::new(dir).join("campaign.txt")).map_err(|e| format!("{dir}: {e}"))?)
}

fn save(dir: &str, c: &Campaign) -> Result<(), String> {
    std::fs::create_dir_all(dir).map_err(|e| e.to_string())?;
    std::fs::write(Path::new(dir).join("campaign.txt"), c.render()).map_err(|e| e.to_string())
}

fn run(args: &[String]) -> Result<(), String> {
    let threads = std::thread::available_parallelism().map_or(4, |n| n.get());
    let arg = |i: usize| args.get(i).map(String::as_str).ok_or_else(|| "missing an argument (see the usage in the source)".to_owned());
    let num = |i: usize| arg(i)?.parse::<u64>().map_err(|_| format!("not a number: {}", args[i]));
    match arg(0)? {
        "new" => save(arg(1)?, &Campaign::new(num(2)?, num(3)? as u32)),
        "advance" => {
            let mut c = load(arg(1)?)?;
            c.year += args.get(2).and_then(|y| y.parse().ok()).unwrap_or(1);
            c.world(threads)?;
            save(arg(1)?, &c)?;
            println!("year {}", c.year);
            Ok(())
        }
        "deed" => {
            let mut c = load(arg(1)?)?;
            let id = c.deed(num(2)?, num(3)? as u32, num(4)? as u32)?;
            save(arg(1)?, &c)?;
            println!("deed {id}");
            Ok(())
        }
        "ask" => {
            print!("{}", ask(&load(arg(1)?)?.world(threads)?, num(2)? as u32));
            Ok(())
        }
        "fame" => {
            print!("{}", fame(&load(arg(1)?)?.world(threads)?));
            Ok(())
        }
        "export" => {
            let c = load(arg(1)?)?;
            let n = export(&c.world(threads)?, &c, Path::new(arg(2)?)).map_err(|e| e.to_string())?;
            println!("{n} notes");
            Ok(())
        }
        "import" => {
            let (c, added) = import(Path::new(arg(1)?))?;
            save(arg(2)?, &c)?;
            println!("{added} deeds from sessions");
            Ok(())
        }
        other => Err(format!("no command {other}")),
    }
}
