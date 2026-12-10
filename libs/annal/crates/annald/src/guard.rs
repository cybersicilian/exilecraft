//! One daemon per world. Two processes appending to one log would each think the tail its own and write over the
//! other, so a daemon holds its world folder for as long as it lives: an operating-system lock on a file beside the
//! folder (`<folder>.lock`; beside it, not in it, because a sweep removes files the log does not know). The lock
//! goes when the process does, however it dies, so nothing stale is ever left to clear by hand.

use std::fs::{File, OpenOptions, TryLockError};
use std::io;
use std::path::{Path, PathBuf};

/// The hold on a world folder. Dropping it lets the folder go.
#[derive(Debug)]
pub struct Guard {
    _file: File,
    path: PathBuf,
}

impl Guard {
    /// Takes the folder, or says why not: [`io::ErrorKind::WouldBlock`] when another daemon has it.
    pub fn take(folder: &Path) -> io::Result<Guard> {
        let mut name = folder.file_name().ok_or_else(|| io::Error::new(io::ErrorKind::InvalidInput, "a world folder needs a name"))?.to_os_string();
        name.push(".lock");
        let path = folder.with_file_name(name);
        let file = OpenOptions::new().create(true).truncate(false).write(true).open(&path)?;
        match file.try_lock() {
            Ok(()) => Ok(Guard { _file: file, path }),
            Err(TryLockError::WouldBlock) => Err(io::Error::new(io::ErrorKind::WouldBlock, format!("another daemon is serving this world ({} is held)", path.display()))),
            Err(TryLockError::Error(e)) => Err(e),
        }
    }

    pub fn path(&self) -> &Path {
        &self.path
    }
}

#[cfg(test)]
mod tests {
    use super::*;

    #[test]
    fn a_world_has_one_daemon_at_a_time() {
        let base = std::env::temp_dir().join(format!("annald-guard-{}", std::process::id()));
        let _ = std::fs::remove_dir_all(&base);
        let world = base.join("log");
        std::fs::create_dir_all(&world).unwrap();

        let first = Guard::take(&world).unwrap();
        assert_eq!(first.path(), base.join("log.lock"), "beside the folder, where a sweep does not look");
        assert_eq!(std::fs::read_dir(&world).unwrap().count(), 0);
        assert_eq!(Guard::take(&world).unwrap_err().kind(), io::ErrorKind::WouldBlock, "a second is refused");
        // Another world beside it is its own.
        std::fs::create_dir_all(base.join("other")).unwrap();
        let other = Guard::take(&base.join("other")).unwrap();
        drop(first);
        // The daemon gone, the lock file still lying there holds nobody out.
        assert!(base.join("log.lock").exists());
        let again = Guard::take(&world).unwrap();
        drop((again, other));
        assert!(Guard::take(Path::new("/")).is_err());
        std::fs::remove_dir_all(&base).unwrap();
    }
}
