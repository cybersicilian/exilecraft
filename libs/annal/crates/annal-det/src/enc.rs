//! The canonical encoding: every value has exactly one byte form, and every accepted byte string decodes to exactly
//! one value. Integers are minimal LEB128 varints, lengths come first, and a map's keys ascend by their own
//! encoded bytes. The decoder refuses anything the encoder would not have written.

use crate::fixed::Fix;

/// The deepest nesting the decoder follows.
pub const MAX_DEPTH: usize = 64;

#[derive(Debug, Clone, Copy, PartialEq, Eq)]
pub enum EncError {
    Truncated,
    NonMinimalVarint,
    VarintOverflow,
    BadTag(u8),
    BadUtf8,
    /// Map keys out of order, or one key twice.
    MapOrder,
    Depth,
    /// Bytes left over after the value.
    Trailing,
    /// A length or number outside what the form allows.
    Range,
}

pub fn put_varint(out: &mut Vec<u8>, mut v: u64) {
    while v >= 0x80 {
        out.push((v as u8) | 0x80);
        v >>= 7;
    }
    out.push(v as u8);
}

pub const fn zigzag(i: i64) -> u64 {
    ((i << 1) ^ (i >> 63)) as u64
}

pub const fn unzigzag(u: u64) -> i64 {
    ((u >> 1) as i64) ^ -((u & 1) as i64)
}

/// Reads canonical forms off a byte slice.
pub struct Reader<'a> {
    buf: &'a [u8],
    pos: usize,
}

impl<'a> Reader<'a> {
    pub fn new(buf: &'a [u8]) -> Reader<'a> {
        Reader { buf, pos: 0 }
    }

    pub fn pos(&self) -> usize {
        self.pos
    }

    pub fn remaining(&self) -> usize {
        self.buf.len() - self.pos
    }

    pub fn u8(&mut self) -> Result<u8, EncError> {
        let b = *self.buf.get(self.pos).ok_or(EncError::Truncated)?;
        self.pos += 1;
        Ok(b)
    }

    pub fn bytes(&mut self, n: usize) -> Result<&'a [u8], EncError> {
        if n > self.remaining() {
            return Err(EncError::Truncated);
        }
        let out = &self.buf[self.pos..self.pos + n];
        self.pos += n;
        Ok(out)
    }

    /// A minimal varint; a longer form of the same number is refused.
    pub fn varint(&mut self) -> Result<u64, EncError> {
        let mut v: u64 = 0;
        let mut shift = 0u32;
        loop {
            let b = self.u8()?;
            if shift == 63 && b > 1 {
                return Err(EncError::VarintOverflow);
            }
            v |= u64::from(b & 0x7F) << shift;
            if b & 0x80 == 0 {
                if b == 0 && shift != 0 {
                    return Err(EncError::NonMinimalVarint);
                }
                return Ok(v);
            }
            shift += 7;
        }
    }

    pub fn varint_u32(&mut self) -> Result<u32, EncError> {
        u32::try_from(self.varint()?).map_err(|_| EncError::Range)
    }

    /// A count of things that each take at least `min_each` bytes: refused when the bytes left cannot hold them,
    /// so a forged count cannot ask for memory.
    pub fn count(&mut self, min_each: usize) -> Result<usize, EncError> {
        let n = usize::try_from(self.varint()?).map_err(|_| EncError::Range)?;
        if min_each > 0 && n.checked_mul(min_each).is_none_or(|need| need > self.remaining()) {
            return Err(EncError::Truncated);
        }
        Ok(n)
    }

    /// A length-prefixed byte string.
    pub fn blob(&mut self) -> Result<&'a [u8], EncError> {
        let n = self.count(1)?;
        self.bytes(n)
    }

    /// The slice read since `start`.
    pub fn since(&self, start: usize) -> &'a [u8] {
        &self.buf[start..self.pos]
    }

    pub fn finish(self) -> Result<(), EncError> {
        if self.remaining() == 0 { Ok(()) } else { Err(EncError::Trailing) }
    }
}

/// A map whose keys ascend by their encoded bytes, each key once. It can only be built in that form.
#[derive(Debug, Clone, PartialEq, Eq, Default)]
pub struct Map(Vec<(Vec<u8>, Value, Value)>);

impl Map {
    /// Sorts the pairs into canonical order. A key given twice is `MapOrder`.
    pub fn new(pairs: Vec<(Value, Value)>) -> Result<Map, EncError> {
        let mut rows: Vec<_> = pairs.into_iter().map(|(k, v)| (k.encode(), k, v)).collect();
        rows.sort_by(|a, b| a.0.cmp(&b.0));
        if rows.windows(2).any(|w| w[0].0 == w[1].0) {
            return Err(EncError::MapOrder);
        }
        Ok(Map(rows))
    }

    pub fn len(&self) -> usize {
        self.0.len()
    }

    pub fn is_empty(&self) -> bool {
        self.0.is_empty()
    }

    pub fn entries(&self) -> impl Iterator<Item = (&Value, &Value)> {
        self.0.iter().map(|(_, k, v)| (k, v))
    }

    pub fn get(&self, key: &Value) -> Option<&Value> {
        let want = key.encode();
        self.0.binary_search_by(|row| row.0.cmp(&want)).ok().map(|i| &self.0[i].2)
    }
}

#[derive(Debug, Clone, PartialEq, Eq)]
pub enum Value {
    Nil,
    Bool(bool),
    Int(i64),
    Fix(Fix),
    Bytes(Vec<u8>),
    Text(String),
    List(Vec<Value>),
    Map(Map),
}

const NIL: u8 = 0;
const FALSE: u8 = 1;
const TRUE: u8 = 2;
const UINT: u8 = 3;
const NEGINT: u8 = 4;
const FIX: u8 = 5;
const BYTES: u8 = 6;
const TEXT: u8 = 7;
const LIST: u8 = 8;
const MAP: u8 = 9;

impl Value {
    pub fn encode(&self) -> Vec<u8> {
        let mut out = Vec::new();
        self.write(&mut out);
        out
    }

    pub fn write(&self, o: &mut Vec<u8>) {
        match self {
            Value::Nil => o.push(NIL),
            Value::Bool(false) => o.push(FALSE),
            Value::Bool(true) => o.push(TRUE),
            Value::Int(i) if *i >= 0 => {
                o.push(UINT);
                put_varint(o, *i as u64);
            }
            Value::Int(i) => {
                // A negative n is stored as -(n + 1), which is `!n`: zero has one form and so has every other number.
                o.push(NEGINT);
                put_varint(o, !*i as u64);
            }
            Value::Fix(f) => {
                o.push(FIX);
                o.extend_from_slice(&f.raw().to_le_bytes());
            }
            Value::Bytes(b) => {
                o.push(BYTES);
                put_varint(o, b.len() as u64);
                o.extend_from_slice(b);
            }
            Value::Text(s) => {
                o.push(TEXT);
                put_varint(o, s.len() as u64);
                o.extend_from_slice(s.as_bytes());
            }
            Value::List(items) => {
                o.push(LIST);
                put_varint(o, items.len() as u64);
                for item in items {
                    item.write(o);
                }
            }
            Value::Map(m) => {
                o.push(MAP);
                put_varint(o, m.0.len() as u64);
                for (key, _, value) in &m.0 {
                    o.extend_from_slice(key);
                    value.write(o);
                }
            }
        }
    }

    /// Decodes one value that fills the whole slice.
    pub fn decode(buf: &[u8]) -> Result<Value, EncError> {
        let mut r = Reader::new(buf);
        let v = Value::read(&mut r, 0)?;
        r.finish()?;
        Ok(v)
    }

    pub fn read(r: &mut Reader<'_>, depth: usize) -> Result<Value, EncError> {
        if depth > MAX_DEPTH {
            return Err(EncError::Depth);
        }
        Ok(match r.u8()? {
            NIL => Value::Nil,
            FALSE => Value::Bool(false),
            TRUE => Value::Bool(true),
            UINT => Value::Int(i64::try_from(r.varint()?).map_err(|_| EncError::Range)?),
            NEGINT => Value::Int(!i64::try_from(r.varint()?).map_err(|_| EncError::Range)?),
            FIX => {
                let raw: [u8; 8] = r.bytes(8)?.try_into().map_err(|_| EncError::Truncated)?;
                Value::Fix(Fix::from_raw(i64::from_le_bytes(raw)))
            }
            BYTES => Value::Bytes(r.blob()?.to_vec()),
            TEXT => Value::Text(std::str::from_utf8(r.blob()?).map_err(|_| EncError::BadUtf8)?.to_owned()),
            LIST => {
                let n = r.count(1)?;
                let mut items = Vec::with_capacity(n);
                for _ in 0..n {
                    items.push(Value::read(r, depth + 1)?);
                }
                Value::List(items)
            }
            MAP => {
                let n = r.count(2)?;
                let mut rows: Vec<(Vec<u8>, Value, Value)> = Vec::with_capacity(n);
                for _ in 0..n {
                    let start = r.pos();
                    let key = Value::read(r, depth + 1)?;
                    let encoded = r.since(start).to_vec();
                    if rows.last().is_some_and(|last| last.0 >= encoded) {
                        return Err(EncError::MapOrder);
                    }
                    let value = Value::read(r, depth + 1)?;
                    rows.push((encoded, key, value));
                }
                Value::Map(Map(rows))
            }
            tag => return Err(EncError::BadTag(tag)),
        })
    }
}

#[cfg(test)]
mod tests {
    use super::*;
    use crate::rng::Stream;

    fn draw(s: &Stream, c: &mut u64, n: u64) -> u64 {
        *c += 1;
        s.below(*c, n)
    }

    /// A random value, drawn from stream `s` starting at counter `*c`.
    fn random(s: &Stream, c: &mut u64, depth: u32) -> Value {
        match draw(s, c, if depth > 3 { 6 } else { 8 }) {
            0 => Value::Nil,
            1 => Value::Bool(draw(s, c, 2) == 1),
            2 => {
                let magnitude = (s.at(*c + 1_000_000) >> draw(s, c, 64)) as i64;
                Value::Int(if draw(s, c, 2) == 0 { magnitude } else { magnitude.wrapping_neg() })
            }
            3 => Value::Fix(Fix::from_raw(s.at(*c + 2_000_000) as i64)),
            4 => {
                let n = draw(s, c, 9);
                Value::Bytes((0..n).map(|i| s.at(*c * 31 + i) as u8).collect())
            }
            5 => {
                let n = draw(s, c, 7);
                Value::Text((0..n).map(|_| ['a', 'é', 'ß', 'z', '0', '界'][draw(s, c, 6) as usize]).collect())
            }
            6 => {
                let n = draw(s, c, 4);
                Value::List((0..n).map(|_| random(s, c, depth + 1)).collect())
            }
            _ => {
                let n = draw(s, c, 4);
                let mut seen = std::collections::BTreeSet::new();
                let mut pairs = Vec::new();
                for _ in 0..n {
                    let (k, v) = (random(s, c, depth + 1), random(s, c, depth + 1));
                    if seen.insert(k.encode()) {
                        pairs.push((k, v));
                    }
                }
                Value::Map(Map::new(pairs).unwrap())
            }
        }
    }

    #[test]
    fn varints_are_minimal_and_whole() {
        for v in [0u64, 1, 127, 128, 16_383, 16_384, u64::from(u32::MAX), u64::MAX - 1, u64::MAX] {
            let mut b = Vec::new();
            put_varint(&mut b, v);
            let mut r = Reader::new(&b);
            assert_eq!(r.varint(), Ok(v));
            assert!(r.finish().is_ok());
        }
        assert_eq!(Reader::new(&[0x80, 0x00]).varint(), Err(EncError::NonMinimalVarint));
        assert_eq!(Reader::new(&[0xFF; 9].iter().copied().chain([0x02]).collect::<Vec<_>>()).varint(), Err(EncError::VarintOverflow));
        assert_eq!(Reader::new(&[0x80]).varint(), Err(EncError::Truncated));
        for i in [0i64, 1, -1, 2, -2, i64::MAX, i64::MIN] {
            assert_eq!(unzigzag(zigzag(i)), i);
        }
    }

    #[test]
    fn encoding_is_injective_both_ways() {
        let s = Stream::new(2026, 12);
        let mut c = 0u64;
        let mut seen = std::collections::BTreeMap::new();
        for _ in 0..4000 {
            let v = random(&s, &mut c, 0);
            let bytes = v.encode();
            assert_eq!(Value::decode(&bytes).as_ref(), Ok(&v));
            if let Some(other) = seen.insert(bytes, v.clone()) {
                assert_eq!(other, v, "two values share a byte form");
            }
        }
        // Any byte string the decoder accepts is the one the encoder writes for that value.
        let mut accepted = 0;
        for case in 0..60_000u64 {
            let len = 1 + s.below(case * 40, 12) as usize;
            let bytes: Vec<u8> = (0..len).map(|i| (s.at(case * 40 + 1 + i as u64) % 11) as u8).collect();
            if let Ok(v) = Value::decode(&bytes) {
                assert_eq!(v.encode(), bytes);
                accepted += 1;
            }
        }
        assert!(accepted > 100, "{accepted}");
    }

    #[test]
    fn refuses_what_it_would_not_write() {
        assert_eq!(Value::decode(&[]), Err(EncError::Truncated));
        assert_eq!(Value::decode(&[NIL, NIL]), Err(EncError::Trailing));
        assert_eq!(Value::decode(&[42]), Err(EncError::BadTag(42)));
        assert_eq!(Value::decode(&[TEXT, 1, 0xFF]), Err(EncError::BadUtf8));
        assert_eq!(Value::decode(&[LIST, 0xFF, 0xFF, 0x03]), Err(EncError::Truncated));
        assert_eq!(Value::decode(&[MAP, 2, UINT, 2, NIL, UINT, 1, NIL]), Err(EncError::MapOrder));
        assert_eq!(Value::decode(&[MAP, 2, UINT, 1, NIL, UINT, 1, NIL]), Err(EncError::MapOrder));
        assert_eq!(Value::decode(&[UINT, 0xFF, 0xFF, 0xFF, 0xFF, 0xFF, 0xFF, 0xFF, 0xFF, 0xFF, 0x01]), Err(EncError::Range));
        assert_eq!(Map::new(vec![(Value::Int(1), Value::Nil), (Value::Int(1), Value::Nil)]), Err(EncError::MapOrder));
        let mut deep = vec![LIST, 1].repeat(MAX_DEPTH + 2);
        deep.push(NIL);
        assert_eq!(Value::decode(&deep), Err(EncError::Depth));
        assert_eq!(Value::Int(-1).encode(), [NEGINT, 0]);
        assert_eq!(Value::Int(i64::MIN).encode().len(), 10);
        assert_eq!(Value::decode(&Value::Int(i64::MIN).encode()), Ok(Value::Int(i64::MIN)));
        let m = Map::new(vec![(Value::Text("b".into()), Value::Int(2)), (Value::Text("a".into()), Value::Int(1))]).unwrap();
        assert_eq!(m.get(&Value::Text("a".into())), Some(&Value::Int(1)));
        assert_eq!(m.entries().next().unwrap().0, &Value::Text("a".into()));
    }
}
