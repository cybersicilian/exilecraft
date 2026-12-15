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
    /// Stretches of a file, each `(offset, length)` read exactly, or `None` if the file is not there. A stretch past
    /// the end is an error. The default reads the whole file; a disk reads only the stretches.
    fn read_ranges(&self, name: &str, ranges: &[(u64, usize)]) -> Res<Option<Vec<Vec<u8>>>> {
        let Some(bytes) = self.read(name)? else { return Ok(None) };
        ranges.iter().map(|&(at, len)| slice(&bytes, at, len).map(<[u8]>::to_vec)).collect::<Res<_>>().map(Some)
    }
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

const PAST_END: StoreError = StoreError::Corrupt("a stretch past the end of the file");

fn slice(bytes: &[u8], at: u64, len: usize) -> Res<&[u8]> {
    let at = usize::try_from(at).map_err(|_| PAST_END)?;
    bytes.get(at..at.checked_add(len).ok_or(PAST_END)?).ok_or(PAST_END)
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

    fn read_ranges(&self, name: &str, ranges: &[(u64, usize)]) -> Res<Option<Vec<Vec<u8>>>> {
        let Some(bytes) = self.files.get(name) else { return Ok(None) };
        ranges.iter().map(|&(at, len)| slice(bytes, at, len).map(<[u8]>::to_vec)).collect::<Res<_>>().map(Some)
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
    use super::{Dir, Res, StoreError, PAST_END};
    use std::fs::{self, File, OpenOptions};
    use std::io::Write;
    use std::path::PathBuf;

    fn io<T>(r: std::io::Result<T>) -> Res<T> {
        r.map_err(|e| StoreError::Io(e.to_string()))
    }

    /// An exact read at a place in the file: one positioned read where the system has it, else a seek and a read.
    #[cfg(unix)]
    fn read_at(f: &mut File, buf: &mut [u8], at: u64) -> Res<()> {
        io(std::os::unix::fs::FileExt::read_exact_at(f, buf, at))
    }

    #[cfg(not(unix))]
    fn read_at(f: &mut File, buf: &mut [u8], at: u64) -> Res<()> {
        use std::io::{Read, Seek, SeekFrom};
        io(f.seek(SeekFrom::Start(at)))?;
        io(f.read_exact(buf))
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

        /// One open, then a seek and an exact read a stretch.
        fn read_ranges(&self, name: &str, ranges: &[(u64, usize)]) -> Res<Option<Vec<Vec<u8>>>> {
            let mut f = match File::open(self.root.join(name)) {
                Ok(f) => f,
                Err(e) if e.kind() == std::io::ErrorKind::NotFound => return Ok(None),
                Err(e) => return Err(StoreError::Io(e.to_string())),
            };
            let size = io(f.metadata())?.len();
            let mut out = Vec::with_capacity(ranges.len());
            for &(at, len) in ranges {
                if at.checked_add(len as u64).is_none_or(|end| end > size) {
                    return Err(PAST_END);
                }
                let mut buf = vec![0; len];
                read_at(&mut f, &mut buf, at)?;
                out.push(buf);
            }
            Ok(Some(out))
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
