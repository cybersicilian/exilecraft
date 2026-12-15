//! The viewer (tier 6, U5 #3169): a web page on a world's record, beside the one writer. It opens the folder as a
//! read-only view (`annal_store::Log::view`), so it writes nothing there: its indexes live in memory. It serves
//!
//! - `/` the page;
//! - `/status` the record's head: rows, sealed segments, the branch;
//! - `/files` and `/file/NAME` the folder's own files, whole or by `Range: bytes=...`, so a reader that decodes
//!   segments itself (the bundled decoder) takes only the bytes it wants;
//! - `/rows?from=SEQ&limit=N` rows from the record;
//! - `/tail?from=SEQ` the rows written since `SEQ`, after looking at the folder again: the live tail;
//! - `/legend?entity=E[&as_of=SEQ]` everything the record holds about one entity;
//! - `/why?seq=SEQ` the events an event rests on, back to those with no cause.
//!
//! Kinds and roles are named when the folder carries a schema as text (`ARCHIVE-schema.txt`, as `annal-archive`
//! writes it); otherwise by number. The viewer knows no setting: it shows handles, never prose.
//!
//! [`View::respond`] answers a request without a socket; [`serve`] puts it behind one. The listener is the caller's:
//! `annal-view FOLDER` binds loopback only.
#![forbid(unsafe_code)]

use annal_det::Value;
use annal_model::{why, Index};
use annal_store::dir::FsDir;
use annal_store::{Dir, Followed, Log, MemDir, Row, StoreError, CULLED};
use std::collections::BTreeMap;
use std::io::{BufRead, BufReader, Read, Seek, SeekFrom, Write};
use std::net::{TcpListener, TcpStream};
use std::path::{Path, PathBuf};
use std::sync::{Arc, Mutex};

/// The schema text an archive carries.
pub const SCHEMA_FILE: &str = "ARCHIVE-schema.txt";
/// The most rows one answer holds.
pub const PAGE: u64 = 500;
const PAGE_HTML: &str = include_str!("page.html");

/// The names of kinds and their roles, read from an archive's schema text.
#[derive(Clone, Debug, Default, PartialEq, Eq)]
pub struct Names {
    kinds: BTreeMap<u32, (String, BTreeMap<u32, String>)>,
}

impl Names {
    /// Reads `kind ID NAME version V` and `role ID NAME` lines; anything else is passed over.
    pub fn parse(text: &str) -> Names {
        let mut names = Names::default();
        let mut current = None;
        for line in text.lines() {
            let words: Vec<&str> = line.split_whitespace().collect();
            match words.as_slice() {
                ["kind", id, name, ..] => {
                    current = id.parse::<u32>().ok();
                    if let Some(id) = current {
                        names.kinds.insert(id, ((*name).to_owned(), BTreeMap::new()));
                    }
                }
                ["role", id, name] => {
                    if let (Some(kind), Ok(role)) = (current, id.parse::<u32>()) {
                        names.kinds.get_mut(&kind).expect("just named").1.insert(role, (*name).to_owned());
                    }
                }
                _ => {}
            }
        }
        names
    }

    pub fn kind(&self, id: u32) -> Option<&str> {
        self.kinds.get(&id).map(|(name, _)| name.as_str())
    }

    pub fn role(&self, kind: u32, role: u32) -> Option<&str> {
        self.kinds.get(&kind).and_then(|(_, roles)| roles.get(&role)).map(String::as_str)
    }
}

/// An answer to one request.
#[derive(Clone, Debug, PartialEq, Eq)]
pub struct Response {
    pub status: u16,
    pub content_type: &'static str,
    /// `Content-Range`, on a partial answer or one out of range.
    pub range: Option<String>,
    pub body: Vec<u8>,
}

impl Response {
    fn json(body: String) -> Response {
        Response { status: 200, content_type: "application/json", range: None, body: body.into_bytes() }
    }

    fn fail(status: u16, what: &str) -> Response {
        Response { status, content_type: "application/json", range: None, body: format!("{{\"error\":{}}}", quote(what)).into_bytes() }
    }
}

fn quote(s: &str) -> String {
    let mut out = String::with_capacity(s.len() + 2);
    out.push('"');
    for c in s.chars() {
        match c {
            '"' => out.push_str("\\\""),
            '\\' => out.push_str("\\\\"),
            '\n' => out.push_str("\\n"),
            '\r' => out.push_str("\\r"),
            '\t' => out.push_str("\\t"),
            c if (c as u32) < 0x20 => out.push_str(&format!("\\u{:04x}", c as u32)),
            c => out.push(c),
        }
    }
    out.push('"');
    out
}

fn hex(bytes: &[u8]) -> String {
    bytes.iter().map(|b| format!("{b:02x}")).collect()
}

/// A canonical value as JSON. A whole number a browser cannot hold exactly is a string; a fixed-point number is
/// `{"fix": RAW}` (its 64 raw bits as a string); bytes are `{"hex": ...}`; a map is `{"map": [[key, value], ...]}`.
pub fn value_json(v: &Value) -> String {
    match v {
        Value::Nil => "null".into(),
        Value::Bool(b) => b.to_string(),
        Value::Int(n) if n.unsigned_abs() < (1 << 53) => n.to_string(),
        Value::Int(n) => format!("\"{n}\""),
        Value::Fix(f) => format!("{{\"fix\":\"{}\"}}", f.raw()),
        Value::Bytes(b) => format!("{{\"hex\":\"{}\"}}", hex(b)),
        Value::Text(t) => quote(t),
        Value::List(items) => format!("[{}]", items.iter().map(value_json).collect::<Vec<_>>().join(",")),
        Value::Map(m) => format!("{{\"map\":[{}]}}", m.entries().map(|(k, v)| format!("[{},{}]", value_json(k), value_json(v))).collect::<Vec<_>>().join(",")),
    }
}

/// A byte range of a file of `len` bytes, from a `Range` header: `bytes=A-B`, `bytes=A-` or `bytes=-N`. `None` for
/// a header that is not one range of bytes or lies outside the file.
pub fn byte_range(header: &str, len: u64) -> Option<(u64, u64)> {
    let spec = header.trim().strip_prefix("bytes=")?;
    let (a, b) = spec.split_once('-')?;
    let (first, last) = match (a.trim(), b.trim()) {
        ("", n) => {
            let n: u64 = n.parse().ok()?;
            (len.checked_sub(n.min(len))?, len.checked_sub(1)?)
        }
        (a, "") => (a.parse().ok()?, len.checked_sub(1)?),
        (a, b) => (a.parse().ok()?, b.parse::<u64>().ok()?.min(len.checked_sub(1)?)),
    };
    (first <= last && last < len && (a.is_empty() || first < len)).then_some((first, last))
}

/// The record's folder, viewed.
pub struct View {
    folder: PathBuf,
    log: Log<FsDir>,
    /// The viewer's own indexes, in memory: nothing is written beside the record.
    chunks: MemDir,
    index: Index,
    names: Names,
}

impl View {
    /// Opens the folder to read. It must be there already: a viewer makes nothing.
    pub fn open(folder: impl Into<PathBuf>) -> Result<View, StoreError> {
        let folder = folder.into();
        if !folder.is_dir() {
            return Err(StoreError::Io(format!("no folder {}", folder.display())));
        }
        let log = Log::view(FsDir::open(&folder)?)?;
        let names = log.dir().read(SCHEMA_FILE)?.map(|b| Names::parse(&String::from_utf8_lossy(&b))).unwrap_or_default();
        let mut view = View { folder, log, chunks: MemDir::default(), index: Index::EMPTY, names };
        view.reindex()?;
        Ok(view)
    }

    fn reindex(&mut self) -> Result<(), StoreError> {
        self.chunks = MemDir::default();
        self.index = Index::EMPTY;
        let (mut index, chunks) = (Index::EMPTY, &mut self.chunks);
        let mut failed = None;
        self.log.rows_in(0, self.log.next_seq(), |rows| {
            if failed.is_none() {
                match index.extend(chunks, rows) {
                    Ok(next) => index = next,
                    Err(e) => failed = Some(e),
                }
            }
        })?;
        match failed {
            Some(e) => Err(e),
            None => {
                self.index = index;
                Ok(())
            }
        }
    }

    /// Looks at the folder again. Returns the rows written since the last look, or `None` when the history changed
    /// under the view (another branch, a re-roll): the indexes are rebuilt and the reader should start again.
    pub fn look(&mut self) -> Result<Option<Vec<Row>>, StoreError> {
        match self.log.follow()? {
            Followed::More(rows) => {
                self.index = self.index.extend(&mut self.chunks, &rows)?;
                Ok(Some(rows))
            }
            Followed::Changed => {
                self.reindex()?;
                Ok(None)
            }
        }
    }

    pub fn next_seq(&self) -> u64 {
        self.log.next_seq()
    }

    fn row_json(&self, row: &Row, mine: Option<&[u32]>) -> String {
        let kind = match self.names.kind(row.kind) {
            Some(name) => quote(name),
            None if row.kind == CULLED => "\"(culled)\"".into(),
            None => "null".into(),
        };
        let roles: Vec<String> = row.roles.iter().map(|(role, entity)| format!("[{role},{},\"{entity}\"]", self.names.role(row.kind, *role).map_or("null".into(), quote))).collect();
        // The model's convention: a payload is `[version, body]`. Bytes that are not a value are shown as they are.
        let body = match Value::decode(&row.payload) {
            Ok(Value::List(parts)) if parts.len() == 2 => value_json(&parts[1]),
            Ok(other) => value_json(&other),
            Err(_) if row.payload.is_empty() => "null".into(),
            Err(_) => format!("{{\"hex\":\"{}\"}}", hex(&row.payload)),
        };
        let causes: Vec<String> = row.causes.iter().map(u64::to_string).collect();
        let mine = mine.map_or(String::new(), |m| format!(",\"as\":[{}]", m.iter().map(u32::to_string).collect::<Vec<_>>().join(",")));
        format!("{{\"seq\":{},\"kind\":{},\"kind_name\":{kind},\"time\":{},\"precision\":{},\"roles\":[{}],\"causes\":[{}],\"body\":{body}{mine}}}", row.seq, row.kind, row.time, row.precision, roles.join(","), causes.join(","))
    }

    fn rows_json(&self, rows: &[Row]) -> String {
        format!("[{}]", rows.iter().map(|r| self.row_json(r, None)).collect::<Vec<_>>().join(","))
    }

    fn status(&self) -> String {
        let segments: Vec<String> = self.log.segments().iter().map(|s| format!("{{\"file\":{},\"first\":{},\"rows\":{}}}", quote(&s.file()), s.first_seq, s.count)).collect();
        let sealed: u64 = self.log.segments().iter().map(|s| s.count).sum();
        format!("{{\"rows\":{},\"sealed\":{sealed},\"branch\":{},\"head\":\"{}\",\"named\":{},\"segments\":[{}]}}", self.log.next_seq(), quote(self.log.current()), self.log.head().hex(), !self.names.kinds.is_empty(), segments.join(","))
    }

    fn rows(&self, from: u64, limit: u64) -> Result<String, StoreError> {
        let to = from.saturating_add(limit.min(PAGE)).min(self.log.next_seq());
        let mut out = Vec::new();
        self.log.rows_in(from.min(to), to, |rows| out.extend_from_slice(rows))?;
        Ok(format!("{{\"from\":{from},\"next\":{to},\"end\":{},\"rows\":{}}}", self.log.next_seq(), self.rows_json(&out)))
    }

    /// The rows since `from`, after a look at the folder. `changed` says the history is no longer the one the
    /// reader was following.
    fn tail(&mut self, from: u64) -> Result<String, StoreError> {
        let changed = self.look()?.is_none();
        let end = self.log.next_seq();
        if changed || from > end {
            return Ok(format!("{{\"changed\":true,\"next\":{end},\"end\":{end},\"rows\":[]}}"));
        }
        let to = from.saturating_add(PAGE).min(end);
        let mut out = Vec::new();
        self.log.rows_in(from, to, |rows| out.extend_from_slice(rows))?;
        Ok(format!("{{\"changed\":false,\"next\":{to},\"end\":{end},\"rows\":{}}}", self.rows_json(&out)))
    }

    /// The legends page of `entity` as of `as_of`: its events, oldest first, each with the roles it had there.
    pub fn legend(&self, entity: u64, as_of: u64) -> Result<Vec<(Row, Vec<u32>)>, StoreError> {
        let mut seqs: Vec<u64> = Vec::new();
        let mut roles: Vec<Vec<u32>> = Vec::new();
        for (seq, role) in self.index.of_entity(&self.chunks, entity, as_of)? {
            if seqs.last() == Some(&seq) {
                roles.last_mut().expect("one a seq").push(role);
            } else {
                seqs.push(seq);
                roles.push(vec![role]);
            }
        }
        Ok(self.log.rows_at(&seqs)?.into_iter().zip(roles).collect())
    }

    fn legend_json(&self, entity: u64, as_of: u64) -> Result<String, StoreError> {
        let events: Vec<String> = self.legend(entity, as_of)?.iter().map(|(row, roles)| self.row_json(row, Some(roles))).collect();
        Ok(format!("{{\"entity\":\"{entity}\",\"events\":[{}]}}", events.join(",")))
    }

    fn files(&self) -> Result<String, StoreError> {
        let mut out = Vec::new();
        for name in self.log.dir().list()? {
            let len = std::fs::metadata(self.folder.join(&name)).map(|m| m.len()).map_err(|e| StoreError::Io(e.to_string()))?;
            out.push(format!("{{\"name\":{},\"bytes\":{len}}}", quote(&name)));
        }
        Ok(format!("[{}]", out.join(",")))
    }

    /// One of the folder's own files, whole or the range asked for. A name that is not a plain file of the folder
    /// (a path, a hidden file) is not found.
    fn file(&self, name: &str, range: Option<&str>) -> Response {
        let plain = !name.is_empty() && !name.starts_with('.') && name.chars().all(|c| c.is_ascii_alphanumeric() || matches!(c, '-' | '_' | '.'));
        if !plain || !matches!(self.log.dir().list(), Ok(names) if names.iter().any(|n| n == name)) {
            return Response::fail(404, "no such file");
        }
        let read = |first: u64, last: u64| -> std::io::Result<Vec<u8>> {
            let mut f = std::fs::File::open(self.folder.join(name))?;
            f.seek(SeekFrom::Start(first))?;
            let mut body = vec![0; (last + 1 - first) as usize];
            f.read_exact(&mut body)?;
            Ok(body)
        };
        let Ok(len) = std::fs::metadata(self.folder.join(name)).map(|m| m.len()) else { return Response::fail(404, "no such file") };
        let (status, first, last, said) = match range {
            None if len == 0 => return Response { status: 200, content_type: "application/octet-stream", range: None, body: Vec::new() },
            None => (200, 0, len - 1, None),
            Some(header) => match byte_range(header, len) {
                Some((first, last)) => (206, first, last, Some(format!("bytes {first}-{last}/{len}"))),
                None => return Response { status: 416, content_type: "application/json", range: Some(format!("bytes */{len}")), body: b"{\"error\":\"range not satisfiable\"}".to_vec() },
            },
        };
        match read(first, last) {
            Ok(body) => Response { status, content_type: "application/octet-stream", range: said, body },
            // A writer may have swept the file between the listing and the read.
            Err(_) => Response::fail(404, "no such file"),
        }
    }

    /// Answers one request: `target` is the path and query as the request line has them, `range` a `Range` header.
    pub fn respond(&mut self, method: &str, target: &str, range: Option<&str>) -> Response {
        if method != "GET" && method != "HEAD" {
            return Response::fail(405, "the viewer only reads");
        }
        let (path, query) = target.split_once('?').unwrap_or((target, ""));
        let arg = |name: &str| query.split('&').filter_map(|p| p.split_once('=')).find(|(k, _)| *k == name).map(|(_, v)| v);
        let num = |name: &str| arg(name).map(|v| v.parse::<u64>());
        let asked = |name: &str, or: Option<u64>| -> Result<u64, Response> {
            match (num(name), or) {
                (Some(Ok(n)), _) => Ok(n),
                (None, Some(d)) => Ok(d),
                _ => Err(Response::fail(400, &format!("`{name}` is a whole number"))),
            }
        };
        let done = |r: Result<String, StoreError>| match r {
            Ok(body) => Response::json(body),
            Err(StoreError::Row(what)) => Response::fail(404, what),
            Err(e) => Response::fail(500, &format!("{e:?}")),
        };
        let answer = (|| -> Result<Response, Response> {
            Ok(match path {
                "/" | "/index.html" => Response { status: 200, content_type: "text/html; charset=utf-8", range: None, body: PAGE_HTML.as_bytes().to_vec() },
                "/status" => Response::json(self.status()),
                "/files" => done(self.files()),
                "/rows" => done(self.rows(asked("from", Some(0))?, asked("limit", Some(PAGE))?)),
                "/tail" => {
                    let from = asked("from", None)?;
                    done(self.tail(from))
                }
                "/legend" => done(self.legend_json(asked("entity", None)?, asked("as_of", Some(u64::MAX))?)),
                "/why" => {
                    let seq = asked("seq", None)?;
                    if seq >= self.log.next_seq() {
                        Response::fail(404, "no such event")
                    } else {
                        done(why(&self.log, seq).map(|rows| self.rows_json(&rows)))
                    }
                }
                _ => match path.strip_prefix("/file/") {
                    Some(name) => self.file(name, range),
                    None => Response::fail(404, "no such page"),
                },
            })
        })();
        answer.unwrap_or_else(|refused| refused)
    }
}

fn reason(status: u16) -> &'static str {
    match status {
        200 => "OK",
        206 => "Partial Content",
        400 => "Bad Request",
        404 => "Not Found",
        405 => "Method Not Allowed",
        416 => "Range Not Satisfiable",
        _ => "Internal Server Error",
    }
}

/// The most bytes of request head (request line and headers) a connection may send.
const HEAD_LIMIT: u64 = 16 * 1024;

fn answer(view: &Mutex<View>, stream: TcpStream) -> std::io::Result<()> {
    stream.set_read_timeout(Some(std::time::Duration::from_secs(10)))?;
    let mut reader = BufReader::new((&stream).take(HEAD_LIMIT));
    let mut line = String::new();
    reader.read_line(&mut line)?;
    let mut words = line.split_whitespace();
    let (Some(method), Some(target)) = (words.next().map(str::to_owned), words.next().map(str::to_owned)) else { return Ok(()) };
    let mut range = None;
    loop {
        let mut header = String::new();
        if reader.read_line(&mut header)? == 0 || header.trim().is_empty() {
            break;
        }
        if let Some((name, value)) = header.split_once(':') {
            if name.trim().eq_ignore_ascii_case("range") {
                range = Some(value.trim().to_owned());
            }
        }
    }
    let got = view.lock().unwrap_or_else(|poisoned| poisoned.into_inner()).respond(&method, &target, range.as_deref());
    let mut out = &stream;
    let mut head = format!("HTTP/1.1 {} {}\r\nContent-Type: {}\r\nContent-Length: {}\r\nAccept-Ranges: bytes\r\nCache-Control: no-store\r\nConnection: close\r\n", got.status, reason(got.status), got.content_type, got.body.len());
    if let Some(r) = &got.range {
        head.push_str(&format!("Content-Range: {r}\r\n"));
    }
    head.push_str("\r\n");
    out.write_all(head.as_bytes())?;
    if method != "HEAD" {
        out.write_all(&got.body)?;
    }
    out.flush()
}

/// Serves the view on `listener` until the process ends, a thread a connection. A connection that fails is dropped;
/// the view goes on.
pub fn serve(view: View, listener: TcpListener) {
    let view = Arc::new(Mutex::new(view));
    for stream in listener.incoming().flatten() {
        let view = Arc::clone(&view);
        std::thread::spawn(move || {
            let _ = answer(&view, stream);
        });
    }
}

/// The folder a view was opened on.
impl AsRef<Path> for View {
    fn as_ref(&self) -> &Path {
        &self.folder
    }
}
