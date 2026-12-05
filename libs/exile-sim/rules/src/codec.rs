//! The wire form of the Java's `Tree`: records are objects, ids are `{"v": n}`, an absent value is null, a map is a
//! list of `[key, value]` pairs, and a table of records is a list in key order.

use serde::de::{DeserializeOwned, Error as _};
use serde::{Deserialize, Deserializer, Serialize, Serializer};
use std::collections::BTreeMap;

/// A record kept in a sorted table.
pub trait Keyed {
    type Key: Ord;
    fn key(&self) -> Self::Key;
}

/// `#[serde(with = "sorted")]`: a table as a list in key order. Decoding rejects one out of order.
pub mod sorted {
    use super::*;

    pub fn serialize<T, S>(m: &BTreeMap<T::Key, T>, s: S) -> Result<S::Ok, S::Error>
    where
        T: Keyed + Serialize,
        S: Serializer,
    {
        s.collect_seq(m.values())
    }

    pub fn deserialize<'de, T, D>(d: D) -> Result<BTreeMap<T::Key, T>, D::Error>
    where
        T: Keyed + Deserialize<'de>,
        D: Deserializer<'de>,
    {
        let mut out = BTreeMap::new();
        for (i, x) in Vec::<T>::deserialize(d)?.into_iter().enumerate() {
            let key = x.key();
            if out.last_key_value().is_some_and(|(k, _)| *k >= key) {
                return Err(D::Error::custom(format!("not sorted at {i}")));
            }
            out.insert(key, x);
        }
        Ok(out)
    }
}

/// `#[serde(with = "pairs")]`: a map as a list of `[key, value]` pairs.
pub mod pairs {
    use super::*;

    pub fn serialize<K, V, S>(m: &BTreeMap<K, V>, s: S) -> Result<S::Ok, S::Error>
    where
        K: Serialize,
        V: Serialize,
        S: Serializer,
    {
        s.collect_seq(m)
    }

    pub fn deserialize<'de, K, V, D>(d: D) -> Result<BTreeMap<K, V>, D::Error>
    where
        K: Ord + DeserializeOwned,
        V: DeserializeOwned,
        D: Deserializer<'de>,
    {
        Ok(Vec::<(K, V)>::deserialize(d)?.into_iter().collect())
    }
}
