//! Where the store keeps its files: plain files and nothing else (decision 7), behind one small interface so the
//! same code runs on a disk and, as WebAssembly, in memory.

use annal_det::EncError;
use std::collections::BTreeMap;

#[derive(Debug, Clone, PartialEq, Eq)]
pub enum StoreError {
    Io(String),
    /// Stored bytes that are not what the store wrote.
    Corrupt(&'static str),
    Enc(EncError),
    /// A row that breaks the row's own rules.
    Row(&'static str),
    /// Segment `at` does not continue the chain.
    Chain { at: usize },
    /// A write past a declared limit (`limits`); nothing was changed. The text says what to do.
    Limit(&'static str),
}

impl From<EncError> for StoreError {
    fn from(e: EncError) -> StoreError {
        StoreError::Enc(e)
    }
}

pub type Res<T> = Result<T, StoreError>;

pub trait Dir {
    fn read(&self, name: &str) -> Res<Option<Vec<u8>>>;
    /// Replaces the whole file, or leaves the old one: never a half-written file.
    fn write_atomic(&mut self, name: &str, bytes: &[u8]) -> Res<()>;
    fn append(&mut self, name: &str, bytes: &[u8]) -> Res<()>;
    /// File names, sorted.
    fn list(&self) -> Res<Vec<String>>;
    /// Removes the file; not an error if it is not there.
    fn remove(&mut self, name: &str) -> Res<()>;
    fn exists(&self, name: &str) -> Res<bool> {
        Ok(self.read(name)?.is_some())
    }
}

/// Files in memory.
#[derive(Default, Clone, Debug, PartialEq, Eq)]
pub struct MemDir {
    pub files: BTreeMap<String, Vec<u8>>,
}

impl Dir for MemDir {
    fn read(&self, name: &str) -> Res<Option<Vec<u8>>> {
        Ok(self.files.get(name).cloned())
    }

    fn write_atomic(&mut self, name: &str, bytes: &[u8]) -> Res<()> {
        self.files.insert(name.to_owned(), bytes.to_vec());
        Ok(())
    }

    fn append(&mut self, name: &str, bytes: &[u8]) -> Res<()> {
        self.files.entry(name.to_owned()).or_default().extend_from_slice(bytes);
        Ok(())
    }

    fn list(&self) -> Res<Vec<String>> {
        Ok(self.files.keys().cloned().collect())
    }

    fn exists(&self, name: &str) -> Res<bool> {
        Ok(self.files.contains_key(name))
    }

    fn remove(&mut self, name: &str) -> Res<()> {
        self.files.remove(name);
        Ok(())
    }
}

#[cfg(not(target_arch = "wasm32"))]
pub use fs::FsDir;

#[cfg(not(target_arch = "wasm32"))]
mod fs {
    use super::{Dir, Res, StoreError};
    use std::fs::{self, File, OpenOptions};
    use std::io::Write;
    use std::path::PathBuf;

    fn io<T>(r: std::io::Result<T>) -> Res<T> {
        r.map_err(|e| StoreError::Io(e.to_string()))
    }

    /// Files in one folder on disk. A replace is a write to a temporary file, a sync and a rename.
    pub struct FsDir {
        root: PathBuf,
    }

    impl FsDir {
        pub fn open(root: impl Into<PathBuf>) -> Res<FsDir> {
            let root = root.into();
            io(fs::create_dir_all(&root))?;
            Ok(FsDir { root })
        }
    }

    impl Dir for FsDir {
        fn read(&self, name: &str) -> Res<Option<Vec<u8>>> {
            match fs::read(self.root.join(name)) {
                Ok(bytes) => Ok(Some(bytes)),
                Err(e) if e.kind() == std::io::ErrorKind::NotFound => Ok(None),
                Err(e) => Err(StoreError::Io(e.to_string())),
            }
        }

        fn write_atomic(&mut self, name: &str, bytes: &[u8]) -> Res<()> {
            let tmp = self.root.join(format!("{name}.tmp"));
            let mut f = io(File::create(&tmp))?;
            io(f.write_all(bytes))?;
            io(f.sync_all())?;
            io(fs::rename(&tmp, self.root.join(name)))?;
            io(io(File::open(&self.root))?.sync_all())
        }

        fn append(&mut self, name: &str, bytes: &[u8]) -> Res<()> {
            let mut f = io(OpenOptions::new().create(true).append(true).open(self.root.join(name)))?;
            io(f.write_all(bytes))?;
            io(f.sync_data())
        }

        fn remove(&mut self, name: &str) -> Res<()> {
            match fs::remove_file(self.root.join(name)) {
                Err(e) if e.kind() != std::io::ErrorKind::NotFound => Err(StoreError::Io(e.to_string())),
                _ => Ok(()),
            }
        }

        fn list(&self) -> Res<Vec<String>> {
            let mut names = Vec::new();
            for entry in io(fs::read_dir(&self.root))? {
                let name = io(entry)?.file_name().to_string_lossy().into_owned();
                if !name.ends_with(".tmp") {
                    names.push(name);
                }
            }
            names.sort();
            Ok(names)
        }
    }
}
