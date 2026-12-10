//! Who may call the daemon. Each world has a key: 32 random bytes in a file beside its log (`<folder>.key`, made
//! on the first start, readable by its owner alone). The **owner's token** is derived from the key, so whoever can
//! read the world's save can make it, and nobody else can. A connection that has not shown the token is a
//! stranger and is answered nothing: every call but `hello` is refused. What players may see without the owner's
//! token is for the tiers above to grant; by default it is nothing.
//!
//! The key never crosses the socket, only the token, and the socket is local to the machine.

use annal_det::Hash;
use std::io::{self, Read, Write};
use std::path::{Path, PathBuf};

const OWNER: &[u8] = b"annal owner token 1";

/// A world's key.
#[derive(Clone, PartialEq, Eq)]
pub struct Key([u8; 32]);

impl Key {
    /// The key file of the world whose log is in `folder`: beside the folder, where a sweep does not look.
    pub fn file(folder: &Path) -> io::Result<PathBuf> {
        let mut name = folder.file_name().ok_or_else(|| io::Error::new(io::ErrorKind::InvalidInput, "a world folder needs a name"))?.to_os_string();
        name.push(".key");
        Ok(folder.with_file_name(name))
    }

    /// Reads the key at `path`, or makes one there from the system's randomness if there is none.
    pub fn load_or_create(path: &Path) -> io::Result<Key> {
        match std::fs::read(path) {
            Ok(bytes) => Key::from_bytes(&bytes),
            Err(e) if e.kind() == io::ErrorKind::NotFound => {
                let mut key = [0u8; 32];
                std::fs::File::open("/dev/urandom")?.read_exact(&mut key)?;
                let mut options = std::fs::OpenOptions::new();
                options.write(true).create_new(true);
                #[cfg(unix)]
                std::os::unix::fs::OpenOptionsExt::mode(&mut options, 0o600);
                let mut file = options.open(path)?;
                file.write_all(&key)?;
                file.sync_all()?;
                Ok(Key(key))
            }
            Err(e) => Err(e),
        }
    }

    pub fn from_bytes(bytes: &[u8]) -> io::Result<Key> {
        let key: [u8; 32] = bytes.try_into().map_err(|_| io::Error::new(io::ErrorKind::InvalidData, "a world key is 32 bytes"))?;
        Ok(Key(key))
    }

    /// The token that opens everything: the hash of a fixed label and the key.
    pub fn owner_token(&self) -> [u8; 32] {
        Hash::of(&[OWNER, &self.0].concat()).0
    }
}

impl std::fmt::Debug for Key {
    /// A key is never printed.
    fn fmt(&self, f: &mut std::fmt::Formatter<'_>) -> std::fmt::Result {
        f.write_str("Key(..)")
    }
}

/// Whether two tokens are the same, in time that does not depend on where they differ.
pub fn same(a: &[u8], b: &[u8]) -> bool {
    a.len() == b.len() && a.iter().zip(b).fold(0u8, |acc, (x, y)| acc | (x ^ y)) == 0
}

#[cfg(test)]
mod tests {
    use super::*;

    #[test]
    fn a_world_keeps_one_key_and_its_token_follows_from_it() {
        let base = std::env::temp_dir().join(format!("annald-key-{}", std::process::id()));
        let _ = std::fs::remove_dir_all(&base);
        std::fs::create_dir_all(base.join("log")).unwrap();
        let path = Key::file(&base.join("log")).unwrap();
        assert_eq!(path, base.join("log.key"));
        let made = Key::load_or_create(&path).unwrap();
        assert_eq!(Key::load_or_create(&path).unwrap(), made, "the second start reads the first start's key");
        #[cfg(unix)]
        assert_eq!(std::os::unix::fs::PermissionsExt::mode(&std::fs::metadata(&path).unwrap().permissions()) & 0o777, 0o600);
        let other = Key::load_or_create(&base.join("other.key")).unwrap();
        assert!(other != made && other.owner_token() != made.owner_token(), "another world, another key");
        assert!(made.owner_token() != made.0, "the token is not the key");
        assert_eq!(format!("{made:?}"), "Key(..)");
        std::fs::write(base.join("short.key"), [1, 2, 3]).unwrap();
        assert!(Key::load_or_create(&base.join("short.key")).is_err());
        assert!(same(&[1, 2, 3], &[1, 2, 3]) && !same(&[1, 2, 3], &[1, 2, 4]) && !same(&[1, 2], &[1, 2, 3]));
        std::fs::remove_dir_all(&base).unwrap();
    }
}
