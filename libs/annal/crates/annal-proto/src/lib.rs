//! The wire between a host (a game, a tool) and the daemon. It carries bytes over whatever joins the two: a
//! Unix-domain socket, loopback TCP, a pipe. This crate knows none of them: bytes go in, messages come out.
//!
//! A **frame** is a varint length, that many bytes, and the 4-byte tag of those bytes: the same shape as a row in
//! the log's tail. The bytes are one canonical value, a list whose first item says which message it is:
//!
//! ```text
//! [0, id, method, args]     Call     host to daemon: do this
//! [1, id, seq, part]        Part     a piece of a long answer; seq counts from 0
//! [2, id, result]           Reply    the answer; ends the call
//! [3, id, code, text]       Reply    the call failed; ends the call
//! [4, id]                   Cancel   host to daemon: stop sending parts for this call
//! ```
//!
//! A frame over [`MAX_FRAME`] is refused before its body is read, so a peer cannot make the other side buffer
//! without bound. A frame with a wrong tag or a body that is not exactly one canonical message is an error, and the
//! connection is finished: nothing after it can be trusted to line up.
#![forbid(unsafe_code)]

use annal_det::enc::put_varint;
use annal_det::{EncError, Hash, Reader, Value};
use std::collections::BTreeMap;

/// The longest body a frame may have: 16 MiB.
pub const MAX_FRAME: usize = 1 << 24;

#[derive(Debug, Clone, PartialEq, Eq)]
pub struct Fault {
    pub code: u32,
    pub text: String,
}

#[derive(Debug, Clone, PartialEq, Eq)]
pub enum Message {
    Call { id: u64, method: String, args: Value },
    Part { id: u64, seq: u64, part: Value },
    Reply { id: u64, result: Result<Value, Fault> },
    Cancel { id: u64 },
}

#[derive(Debug, Clone, PartialEq, Eq)]
pub enum ProtoError {
    /// A frame longer than [`MAX_FRAME`].
    TooLong,
    /// The tag does not match the body.
    Tag,
    /// The body is not one canonical message.
    Body,
    /// A part or reply for a call that is not open, or a part out of order.
    Order,
}

impl From<EncError> for ProtoError {
    fn from(_: EncError) -> ProtoError {
        ProtoError::Body
    }
}

fn int(n: u64) -> Value {
    Value::Int(n as i64)
}

fn num(v: &Value) -> Result<u64, ProtoError> {
    match v {
        Value::Int(i) => u64::try_from(*i).map_err(|_| ProtoError::Body),
        _ => Err(ProtoError::Body),
    }
}

impl Message {
    pub fn id(&self) -> u64 {
        match self {
            Message::Call { id, .. } | Message::Part { id, .. } | Message::Reply { id, .. } | Message::Cancel { id } => *id,
        }
    }

    fn value(&self) -> Value {
        Value::List(match self {
            Message::Call { id, method, args } => vec![int(0), int(*id), Value::Text(method.clone()), args.clone()],
            Message::Part { id, seq, part } => vec![int(1), int(*id), int(*seq), part.clone()],
            Message::Reply { id, result: Ok(result) } => vec![int(2), int(*id), result.clone()],
            Message::Reply { id, result: Err(fault) } => vec![int(3), int(*id), int(u64::from(fault.code)), Value::Text(fault.text.clone())],
            Message::Cancel { id } => vec![int(4), int(*id)],
        })
    }

    fn from_value(value: Value) -> Result<Message, ProtoError> {
        let Value::List(items) = value else { return Err(ProtoError::Body) };
        let which = num(items.first().ok_or(ProtoError::Body)?)?;
        let id = num(items.get(1).ok_or(ProtoError::Body)?)?;
        match (which, &items[2..]) {
            (0, [Value::Text(method), args]) => Ok(Message::Call { id, method: method.clone(), args: args.clone() }),
            (1, [seq, part]) => Ok(Message::Part { id, seq: num(seq)?, part: part.clone() }),
            (2, [result]) => Ok(Message::Reply { id, result: Ok(result.clone()) }),
            (3, [code, Value::Text(text)]) => {
                let code = u32::try_from(num(code)?).map_err(|_| ProtoError::Body)?;
                Ok(Message::Reply { id, result: Err(Fault { code, text: text.clone() }) })
            }
            (4, []) => Ok(Message::Cancel { id }),
            _ => Err(ProtoError::Body),
        }
    }

    /// The message as one frame. `Err` if it would be longer than a frame may be.
    pub fn frame(&self) -> Result<Vec<u8>, ProtoError> {
        let body = self.value().encode();
        if body.len() > MAX_FRAME {
            return Err(ProtoError::TooLong);
        }
        let mut out = Vec::with_capacity(body.len() + 8);
        put_varint(&mut out, body.len() as u64);
        out.extend_from_slice(&body);
        out.extend_from_slice(&Hash::of(&body).tag4());
        Ok(out)
    }
}

/// Turns the bytes of a connection, however they are cut up on arrival, back into messages.
#[derive(Debug, Default)]
pub struct Decoder {
    buf: Vec<u8>,
    broken: bool,
}

impl Decoder {
    pub fn push(&mut self, bytes: &[u8]) {
        self.buf.extend_from_slice(bytes);
    }

    /// The next whole message, `None` if more bytes are needed. After an error every call is that error's kin:
    /// the connection is finished.
    pub fn next(&mut self) -> Result<Option<Message>, ProtoError> {
        if self.broken {
            return Err(ProtoError::Body);
        }
        let step = self.step();
        self.broken = step.is_err();
        step
    }

    fn step(&mut self) -> Result<Option<Message>, ProtoError> {
        let mut r = Reader::new(&self.buf);
        let len = match r.varint() {
            Ok(len) => len,
            // A length is at most ten bytes: fewer than that and not yet ended means wait.
            Err(EncError::Truncated) if self.buf.len() < 10 => return Ok(None),
            Err(_) => return Err(ProtoError::Body),
        };
        if len > MAX_FRAME as u64 {
            return Err(ProtoError::TooLong);
        }
        let (start, end) = (r.pos(), r.pos() + len as usize);
        if self.buf.len() < end + 4 {
            return Ok(None);
        }
        let body = &self.buf[start..end];
        if self.buf[end..end + 4] != Hash::of(body).tag4() {
            return Err(ProtoError::Tag);
        }
        let message = Message::from_value(Value::decode(body)?)?;
        self.buf.drain(..end + 4);
        Ok(Some(message))
    }
}

/// The calls one side has open, to hold the other side to the order: parts count up from 0, a reply ends the call,
/// and nothing arrives for a call that is not open.
#[derive(Debug, Default)]
pub struct Calls {
    open: BTreeMap<u64, u64>,
    next_id: u64,
}

impl Calls {
    /// Opens a call and returns the message to send.
    pub fn call(&mut self, method: &str, args: Value) -> Message {
        let id = self.next_id;
        self.next_id += 1;
        self.open.insert(id, 0);
        Message::Call { id, method: method.to_owned(), args }
    }

    /// Checks a message from the daemon against the calls open.
    pub fn accept(&mut self, message: &Message) -> Result<(), ProtoError> {
        match message {
            Message::Part { id, seq, .. } => {
                let want = self.open.get_mut(id).ok_or(ProtoError::Order)?;
                if seq != want {
                    return Err(ProtoError::Order);
                }
                *want += 1;
                Ok(())
            }
            Message::Reply { id, .. } => self.open.remove(id).map(|_| ()).ok_or(ProtoError::Order),
            Message::Call { .. } | Message::Cancel { .. } => Err(ProtoError::Order),
        }
    }

    pub fn open(&self) -> usize {
        self.open.len()
    }
}

#[cfg(test)]
mod tests {
    use super::*;

    fn samples() -> Vec<Message> {
        let big = Value::List((0..300).map(|i| Value::Bytes(vec![i as u8; 40])).collect());
        vec![
            Message::Call { id: 0, method: "ledger.append".into(), args: Value::List(vec![Value::Int(-7), Value::Text("né".into())]) },
            Message::Part { id: 0, seq: 0, part: big.clone() },
            Message::Part { id: 0, seq: 1, part: Value::Nil },
            Message::Reply { id: 0, result: Ok(Value::Bool(true)) },
            Message::Reply { id: 9, result: Err(Fault { code: 404, text: "no such world".into() }) },
            Message::Cancel { id: u64::from(u32::MAX) + 5 },
        ]
    }

    fn drain(decoder: &mut Decoder) -> Vec<Message> {
        std::iter::from_fn(|| decoder.next().unwrap()).collect()
    }

    #[test]
    fn messages_survive_any_cutting_of_the_stream() {
        let wire: Vec<u8> = samples().iter().flat_map(|m| m.frame().unwrap()).collect();
        for cut in [1usize, 2, 3, 7, 64, 1000, wire.len()] {
            let mut decoder = Decoder::default();
            let mut got = Vec::new();
            for piece in wire.chunks(cut) {
                decoder.push(piece);
                got.extend(drain(&mut decoder));
            }
            assert_eq!(got, samples(), "cut every {cut} bytes");
        }
    }

    #[test]
    fn a_damaged_frame_is_never_read_as_a_message() {
        let frame = samples()[0].frame().unwrap();
        for bit in 0..frame.len() * 8 {
            let mut bad = frame.clone();
            bad[bit / 8] ^= 1 << (bit % 8);
            let mut decoder = Decoder::default();
            decoder.push(&bad);
            assert!(!matches!(decoder.next(), Ok(Some(_))), "bit {bit}");
        }
        let mut decoder = Decoder::default();
        decoder.push(&frame[..frame.len() - 1]);
        assert_eq!(decoder.next(), Ok(None));
    }

    #[test]
    fn a_frame_too_long_is_refused_before_its_body() {
        let mut head = Vec::new();
        put_varint(&mut head, MAX_FRAME as u64 + 1);
        let mut decoder = Decoder::default();
        decoder.push(&head);
        assert_eq!(decoder.next(), Err(ProtoError::TooLong));
        assert!(decoder.next().is_err(), "and the connection stays finished");
        let huge = Message::Reply { id: 1, result: Ok(Value::Bytes(vec![0; MAX_FRAME])) };
        assert_eq!(huge.frame(), Err(ProtoError::TooLong));
    }

    #[test]
    fn parts_come_in_order_for_open_calls_only() {
        let mut calls = Calls::default();
        let id = calls.call("history.read", Value::Nil).id();
        let part = |seq| Message::Part { id, seq, part: Value::Nil };
        assert_eq!(calls.accept(&part(0)), Ok(()));
        assert_eq!(calls.accept(&part(2)), Err(ProtoError::Order));
        assert_eq!(calls.accept(&part(1)), Ok(()));
        assert_eq!(calls.accept(&Message::Reply { id: id + 1, result: Ok(Value::Nil) }), Err(ProtoError::Order));
        assert_eq!(calls.accept(&Message::Reply { id, result: Ok(Value::Nil) }), Ok(()));
        assert_eq!(calls.accept(&part(2)), Err(ProtoError::Order));
        assert_eq!(calls.open(), 0);
    }
}
