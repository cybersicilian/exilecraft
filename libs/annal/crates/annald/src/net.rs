//! The socket: a Unix-domain socket the daemon listens on, a thread per connection, and the client's half. A world
//! answers one call at a time, whoever asks. Hosts without Unix sockets use loopback TCP instead ([`Listener`]
//! covers both). A Unix socket path is at most about 100 bytes: [`socket_for`] gives one that fits for any folder.

use crate::World;
use annal_det::Value;
use annal_proto::{Calls, Decoder, Fault, Message};
use annal_store::dir::Dir;
use std::io::{self, ErrorKind, Read, Write};
use std::net::{Ipv4Addr, SocketAddr, TcpListener, TcpStream};
use std::os::unix::net::{UnixListener, UnixStream};
use std::path::{Path, PathBuf};
use std::sync::Mutex;
use std::sync::atomic::{AtomicBool, Ordering};
use std::time::Duration;

/// The longest Unix socket path every host takes (macOS allows 104 bytes with the terminator).
pub const MAX_SOCKET_PATH: usize = 100;

/// A socket path for the world in `folder`: `<folder>.sock` beside it when that fits, otherwise a name in the
/// temporary folder made from the folder's path, so each world still has its own.
pub fn socket_for(folder: &Path) -> PathBuf {
    let beside = folder.with_extension("sock");
    if beside.as_os_str().len() <= MAX_SOCKET_PATH {
        return beside;
    }
    let tag = annal_det::Hash::of(folder.as_os_str().as_encoded_bytes()).hex();
    std::env::temp_dir().join(format!("annald-{}.sock", &tag[..16]))
}

/// One end of a connection, over a Unix socket or loopback TCP.
pub trait Stream: Read + Write + Send {
    fn set_blocking_with_timeout(&self, timeout: Duration) -> io::Result<()>;
}

impl Stream for UnixStream {
    fn set_blocking_with_timeout(&self, timeout: Duration) -> io::Result<()> {
        self.set_nonblocking(false)?;
        self.set_read_timeout(Some(timeout))
    }
}

impl Stream for TcpStream {
    fn set_blocking_with_timeout(&self, timeout: Duration) -> io::Result<()> {
        self.set_nonblocking(false)?;
        self.set_nodelay(true)?;
        self.set_read_timeout(Some(timeout))
    }
}

/// Where the daemon takes connections.
pub trait Listener {
    type Conn: Stream;
    fn set_nonblocking(&self, on: bool) -> io::Result<()>;
    fn take(&self) -> io::Result<Self::Conn>;
}

impl Listener for UnixListener {
    type Conn = UnixStream;
    fn set_nonblocking(&self, on: bool) -> io::Result<()> {
        UnixListener::set_nonblocking(self, on)
    }
    fn take(&self) -> io::Result<UnixStream> {
        self.accept().map(|(s, _)| s)
    }
}

impl Listener for TcpListener {
    type Conn = TcpStream;
    fn set_nonblocking(&self, on: bool) -> io::Result<()> {
        TcpListener::set_nonblocking(self, on)
    }
    fn take(&self) -> io::Result<TcpStream> {
        self.accept().map(|(s, _)| s)
    }
}

/// A loopback TCP listener on `port` (0 for any free one). Only 127.0.0.1: the daemon never listens beyond the
/// machine.
pub fn loopback(port: u16) -> io::Result<TcpListener> {
    TcpListener::bind(SocketAddr::from((Ipv4Addr::LOCALHOST, port)))
}

/// Serves `world` on `listener` until a client calls `daemon.stop`, then hands the world back. With an `owner`
/// token, a connection is answered nothing until it has shown that token with `hello`; with none, every caller is
/// the owner (a test, or a host that keeps the socket to itself).
pub fn serve<D: Dir + Send, L: Listener>(world: World<D>, listener: L, owner: Option<[u8; 32]>) -> io::Result<World<D>> {
    listener.set_nonblocking(true)?;
    let world = Mutex::new(world);
    let stop = AtomicBool::new(false);
    std::thread::scope(|scope| -> io::Result<()> {
        let (world, stop) = (&world, &stop);
        while !stop.load(Ordering::SeqCst) {
            match listener.take() {
                Ok(stream) => {
                    scope.spawn(move || {
                        // A connection that breaks is that client's loss; the daemon goes on.
                        let _ = connection(stream, world, stop, owner);
                    });
                }
                Err(e) if e.kind() == ErrorKind::WouldBlock => std::thread::sleep(Duration::from_millis(5)),
                Err(e) => {
                    stop.store(true, Ordering::SeqCst);
                    return Err(e);
                }
            }
        }
        Ok(())
    })?;
    Ok(world.into_inner().unwrap_or_else(|poisoned| poisoned.into_inner()))
}

fn connection<D: Dir, S: Stream>(mut stream: S, world: &Mutex<World<D>>, stop: &AtomicBool, owner: Option<[u8; 32]>) -> io::Result<()> {
    let mut known = owner.is_none();
    stream.set_blocking_with_timeout(Duration::from_millis(50))?;
    let mut decoder = Decoder::default();
    let mut buf = vec![0u8; 64 * 1024];
    while !stop.load(Ordering::SeqCst) {
        match stream.read(&mut buf) {
            Ok(0) => return Ok(()),
            Ok(n) => decoder.push(&buf[..n]),
            Err(e) if matches!(e.kind(), ErrorKind::WouldBlock | ErrorKind::TimedOut | ErrorKind::Interrupted) => continue,
            Err(e) => return Err(e),
        }
        // A frame that does not read ends the connection: nothing after it can be trusted.
        while let Some(message) = decoder.next().map_err(|e| io::Error::other(format!("{e:?}")))? {
            let Message::Call { id, method, args } = message else { continue };
            let mut out: Vec<u8> = Vec::new();
            let result = if method == "hello" {
                let shown = match &args {
                    Value::List(items) => match items.as_slice() {
                        [Value::Bytes(shown)] => Some(shown.as_slice()),
                        _ => None,
                    },
                    _ => None,
                };
                match (owner, shown) {
                    (Some(token), Some(shown)) if crate::identity::same(&token, shown) => {
                        known = true;
                        Ok(Value::Nil)
                    }
                    (None, _) => Ok(Value::Nil),
                    _ => Err(Fault { code: crate::DENIED, text: "not the owner's token".into() }),
                }
            } else if !known {
                Err(Fault { code: crate::DENIED, text: "say hello with the owner's token first".into() })
            } else if method == "daemon.stop" {
                stop.store(true, Ordering::SeqCst);
                Ok(Value::Nil)
            } else {
                // Each part goes out as it is made, so a long answer is never held whole in memory.
                let (mut seq, mut too_long, mut broken) = (0u64, false, None);
                let mut part = |part: Value| match (Message::Part { id, seq, part }).frame() {
                    Ok(frame) if broken.is_none() && !too_long => match stream.write_all(&frame) {
                        Ok(()) => seq += 1,
                        Err(e) => broken = Some(e),
                    },
                    Ok(_) => {}
                    Err(_) => too_long = true,
                };
                let result = world.lock().unwrap_or_else(|poisoned| poisoned.into_inner()).handle(&method, &args, &mut part);
                if let Some(e) = broken {
                    return Err(e);
                }
                if too_long { Err(Fault { code: crate::STORE, text: "a part too long for a frame".into() }) } else { result }
            };
            let reply = Message::Reply { id, result }.frame().or_else(|_| {
                Message::Reply { id, result: Err(Fault { code: crate::STORE, text: "an answer too long for a frame".into() }) }.frame()
            });
            out.extend(reply.map_err(|e| io::Error::other(format!("{e:?}")))?);
            stream.write_all(&out)?;
        }
    }
    Ok(())
}

/// A host's end of the socket.
pub struct Client {
    stream: Box<dyn Stream>,
    decoder: Decoder,
    calls: Calls,
}

impl Client {
    pub fn connect(path: impl AsRef<Path>) -> io::Result<Client> {
        Ok(Client { stream: Box::new(UnixStream::connect(path)?), decoder: Decoder::default(), calls: Calls::default() })
    }

    /// Connects over loopback TCP to the daemon on `port`.
    pub fn connect_tcp(port: u16) -> io::Result<Client> {
        let stream = TcpStream::connect(SocketAddr::from((Ipv4Addr::LOCALHOST, port)))?;
        stream.set_nodelay(true)?;
        Ok(Client { stream: Box::new(stream), decoder: Decoder::default(), calls: Calls::default() })
    }

    /// Shows the owner's token, after which the daemon answers this connection's calls.
    pub fn hello(&mut self, token: &[u8; 32]) -> io::Result<Result<Value, Fault>> {
        Ok(self.call("hello", vec![Value::Bytes(token.to_vec())])?.1)
    }

    /// Makes one call and waits for its answer: the streamed parts in order, then the result.
    pub fn call(&mut self, method: &str, args: Vec<Value>) -> io::Result<(Vec<Value>, Result<Value, Fault>)> {
        let wire = |e| io::Error::other(format!("{e:?}"));
        let call = self.calls.call(method, Value::List(args));
        self.stream.write_all(&call.frame().map_err(wire)?)?;
        let mut parts = Vec::new();
        let mut buf = vec![0u8; 64 * 1024];
        loop {
            while let Some(message) = self.decoder.next().map_err(wire)? {
                self.calls.accept(&message).map_err(wire)?;
                match message {
                    Message::Part { part, .. } => parts.push(part),
                    Message::Reply { result, .. } => return Ok((parts, result)),
                    Message::Call { .. } | Message::Cancel { .. } => {}
                }
            }
            match self.stream.read(&mut buf)? {
                0 => return Err(io::Error::new(ErrorKind::UnexpectedEof, "the daemon closed the connection")),
                n => self.decoder.push(&buf[..n]),
            }
        }
    }
}

#[cfg(test)]
mod tests {
    use super::{serve, Client};
    use crate::{World, BAD_ARGS, NO_METHOD};
    use annal_det::{Reader, Value};
    use annal_store::dir::FsDir;
    use annal_store::{fixture, Log, Row, CANON};
    use std::os::unix::net::UnixListener;
    use std::path::PathBuf;

    fn int(n: u64) -> Value {
        Value::Int(n as i64)
    }

    fn start(folder: &PathBuf) -> (std::thread::JoinHandle<()>, PathBuf) {
        let socket = folder.join("s");
        let _ = std::fs::remove_file(&socket);
        let world = World::open(FsDir::open(folder.join("log")).unwrap()).unwrap();
        let listener = UnixListener::bind(&socket).unwrap();
        (std::thread::spawn(move || drop(serve(world, listener, None).unwrap())), socket)
    }

    #[test]
    fn a_world_is_written_read_and_rerolled_over_the_socket() {
        let folder = std::env::temp_dir().join(format!("annald-test-{}", std::process::id()));
        let _ = std::fs::remove_dir_all(&folder);
        std::fs::create_dir_all(&folder).unwrap();
        let rows = fixture::build(31, 1000, 0).unwrap().rows().unwrap();

        let (daemon, socket) = start(&folder);
        let mut game = Client::connect(&socket).unwrap();
        for row in &rows {
            let roles = row.roles.iter().map(|&(role, entity)| Value::List(vec![int(u64::from(role)), int(entity)])).collect();
            let causes = row.causes.iter().copied().map(int).collect();
            let args = vec![int(u64::from(row.kind)), int(u64::from(row.time)), int(u64::from(row.precision)), Value::List(roles), Value::List(causes), Value::Bytes(row.payload.clone())];
            assert_eq!(game.call("log.append", args).unwrap().1, Ok(int(row.seq)));
            if row.seq == 399 {
                assert!(matches!(game.call("log.seal", vec![]).unwrap().1, Ok(Value::Bytes(_))));
            }
        }
        // A second client, a tool, reads the whole log back while the game is still connected.
        let mut tool = Client::connect(&socket).unwrap();
        let (parts, count) = tool.call("log.rows", vec![int(0), int(5000)]).unwrap();
        // Parts follow the log's own runs: the sealed 400 rows (256 + 144), then the 600 in the tail (256 + 256 + 88).
        assert_eq!((parts.len(), count), (5, Ok(int(1000))));
        let read: Vec<Row> = parts
            .iter()
            .flat_map(|part| match part {
                Value::List(items) => items.clone(),
                _ => panic!("a part is a list of rows"),
            })
            .map(|item| match item {
                Value::Bytes(bytes) => Row::read(&mut Reader::new(&bytes)).unwrap(),
                _ => panic!("a row is bytes"),
            })
            .collect();
        assert_eq!(read, rows);
        assert_eq!(tool.call("log.nonsense", vec![]).unwrap().1.unwrap_err().code, NO_METHOD);
        assert_eq!(tool.call("log.branch", vec![int(3)]).unwrap().1.unwrap_err().code, BAD_ARGS);

        // The re-roll, over the wire: branch at 500, check it out, and the head says so to both clients.
        assert_eq!(game.call("log.branch", vec![Value::Text("reroll".into()), int(500)]).unwrap().1, Ok(Value::Nil));
        assert_eq!(game.call("log.checkout", vec![Value::Text("reroll".into())]).unwrap().1, Ok(int(500)));
        let Ok(Value::List(head)) = tool.call("log.head", vec![]).unwrap().1 else { panic!("a head") };
        assert_eq!((&head[0], &head[2]), (&int(500), &Value::Text("reroll".into())));
        let Ok(Value::List(audit)) = tool.call("log.audit", vec![]).unwrap().1 else { panic!("an audit") };
        assert_eq!((&audit[0], &audit[8]), (&int(2), &int(0)));
        assert_eq!(tool.call("daemon.stop", vec![]).unwrap().1, Ok(Value::Nil));
        daemon.join().unwrap();

        // What the daemon wrote is an ordinary log: it opens without the daemon, and a new daemon carries on.
        let log = Log::open(FsDir::open(folder.join("log")).unwrap()).unwrap();
        assert_eq!((log.current(), log.rows().unwrap()), ("reroll", rows[..500].to_vec()));
        drop(log);
        let (daemon, socket) = start(&folder);
        let mut game = Client::connect(&socket).unwrap();
        assert_eq!(game.call("log.checkout", vec![Value::Text(CANON.into())]).unwrap().1, Ok(int(1000)));
        // A turn's worth of rows as one batch: one wait for the disk, not one a row.
        let batch: Vec<Value> = (0..1000u64).map(|i| Value::List(vec![int(7), int(i), int(0), Value::List(vec![]), Value::List(vec![int(999 + i)]), Value::Bytes(vec![1, 2, 3])])).collect();
        let started = std::time::Instant::now();
        assert_eq!(game.call("log.append_batch", batch).unwrap().1, Ok(int(1000)));
        println!("a batch of 1000 rows over the socket: {:?}", started.elapsed());
        let Ok(Value::List(head)) = game.call("log.head", vec![]).unwrap().1 else { panic!("a head") };
        assert_eq!(head[0], int(2000));
        assert_eq!(game.call("daemon.stop", vec![]).unwrap().1, Ok(Value::Nil));
        daemon.join().unwrap();
        std::fs::remove_dir_all(&folder).unwrap();
    }

    #[test]
    fn loopback_tcp_serves_the_same_calls_and_deep_folders_get_a_short_socket() {
        let folder = std::env::temp_dir().join(format!("annald-tcp-{}", std::process::id()));
        let _ = std::fs::remove_dir_all(&folder);
        std::fs::create_dir_all(&folder).unwrap();
        let world = World::open(FsDir::open(folder.join("log")).unwrap()).unwrap();
        let listener = super::loopback(0).unwrap();
        let port = listener.local_addr().unwrap().port();
        let daemon = std::thread::spawn(move || drop(serve(world, listener, None).unwrap()));
        let mut game = Client::connect_tcp(port).unwrap();
        let turn: Vec<Value> = (0..200u64).map(|i| Value::List(vec![int(7), int(i), int(0), Value::List(vec![]), Value::List(vec![]), Value::Bytes(vec![9])])).collect();
        assert_eq!(game.call("log.append_batch", turn).unwrap().1, Ok(int(0)), "the batch's first row");
        let (parts, count) = game.call("log.rows", vec![int(0), int(200)]).unwrap();
        assert_eq!(count, Ok(int(200)));
        assert!(!parts.is_empty());
        assert_eq!(game.call("daemon.stop", vec![]).unwrap().1, Ok(Value::Nil));
        daemon.join().unwrap();
        std::fs::remove_dir_all(&folder).unwrap();

        let short = PathBuf::from("/w/log");
        assert_eq!(super::socket_for(&short), PathBuf::from("/w/log.sock"));
        let deep: PathBuf = std::iter::repeat_n("a-rather-long-save-folder-name", 8).collect();
        let socket = super::socket_for(&deep);
        assert!(socket.as_os_str().len() <= super::MAX_SOCKET_PATH, "{socket:?}");
        assert_eq!(socket, super::socket_for(&deep), "the same folder, the same socket");
        assert_ne!(socket, super::socket_for(&deep.join("other")));
    }

    #[test]
    fn a_stranger_is_answered_nothing_until_it_shows_the_owners_token() {
        use crate::identity::Key;
        let folder = std::env::temp_dir().join(format!("annald-owner-{}", std::process::id()));
        let _ = std::fs::remove_dir_all(&folder);
        std::fs::create_dir_all(folder.join("log")).unwrap();
        let key = Key::load_or_create(&Key::file(&folder.join("log")).unwrap()).unwrap();
        let socket = folder.join("s");
        let world = World::open(FsDir::open(folder.join("log")).unwrap()).unwrap();
        let listener = UnixListener::bind(&socket).unwrap();
        let token = key.owner_token();
        let daemon = std::thread::spawn(move || drop(serve(world, listener, Some(token)).unwrap()));

        let mut stranger = Client::connect(&socket).unwrap();
        for method in ["log.head", "log.rows", "log.append", "log.audit", "daemon.stop", "log.nonsense"] {
            assert_eq!(stranger.call(method, vec![]).unwrap().1.unwrap_err().code, crate::DENIED, "{method}");
        }
        assert_eq!(stranger.hello(&[7; 32]).unwrap().unwrap_err().code, crate::DENIED, "a wrong token");
        assert_eq!(stranger.call("hello", vec![]).unwrap().1.unwrap_err().code, crate::DENIED, "no token");
        assert_eq!(stranger.call("log.head", vec![]).unwrap().1.unwrap_err().code, crate::DENIED, "still a stranger");

        let mut game = Client::connect(&socket).unwrap();
        assert_eq!(game.hello(&token).unwrap(), Ok(Value::Nil));
        assert!(game.call("log.head", vec![]).unwrap().1.is_ok());
        // One connection's hello opens nothing for another.
        assert_eq!(stranger.call("log.head", vec![]).unwrap().1.unwrap_err().code, crate::DENIED);
        assert_eq!(game.call("daemon.stop", vec![]).unwrap().1, Ok(Value::Nil));
        daemon.join().unwrap();
        std::fs::remove_dir_all(&folder).unwrap();
    }
}
