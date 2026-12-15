//! The viewer on a folder a writer is writing: its answers are what a scan of the record finds, it follows the
//! tail, it serves the folder's own bytes by range, and it leaves the folder as it found it.

use annal_det::Value;
use annal_store::dir::{Dir, FsDir};
use annal_store::{Log, Row};
use annal_view::{byte_range, serve, value_json, Names, Response, View, SCHEMA_FILE};
use std::collections::BTreeMap;
use std::io::{Read, Write};
use std::path::{Path, PathBuf};

fn folder(name: &str) -> PathBuf {
    let at = std::env::temp_dir().join(format!("annal-viewer-{name}-{}", std::process::id()));
    let _ = std::fs::remove_dir_all(&at);
    at
}

/// Rows of three kinds; row `n` names entities `n % 7` and `100 + n % 3` and rests on the row before it.
fn put(log: &mut Log<FsDir>, n: u64) {
    for _ in 0..n {
        let seq = log.next_seq();
        let body = Value::List(vec![Value::Int(1), Value::Text(format!("row \"{seq}\""))]).encode();
        let causes = if seq == 0 { vec![] } else { vec![seq - 1] };
        log.append(1 + (seq % 3) as u32, seq as u32, 0, vec![(1, seq % 7), (2, 100 + seq % 3)], causes, body).unwrap();
    }
}

fn files(at: &Path) -> BTreeMap<String, Vec<u8>> {
    let dir = FsDir::open(at).unwrap();
    dir.list().unwrap().into_iter().map(|name| (name.clone(), dir.read(&name).unwrap().unwrap())).collect()
}

fn text(r: &Response) -> &str {
    std::str::from_utf8(&r.body).unwrap()
}

/// The row numbers an answer lists, in order.
fn seqs(json: &str) -> Vec<u64> {
    json.split("{\"seq\":").skip(1).map(|rest| rest[..rest.find(',').unwrap()].parse().unwrap()).collect()
}

fn written(at: &Path) -> (Log<FsDir>, Vec<Row>) {
    let mut log = Log::open(FsDir::open(at).unwrap()).unwrap();
    put(&mut log, 40);
    log.seal().unwrap();
    put(&mut log, 35);
    log.seal().unwrap();
    put(&mut log, 9);
    let rows = log.rows().unwrap();
    (log, rows)
}

#[test]
fn every_answer_is_what_a_scan_finds_and_the_folder_is_left_alone() {
    let at = folder("answers");
    let (mut log, rows) = written(&at);
    log.dir_mut().write_atomic(SCHEMA_FILE, b"kind 1 thing.made version 1\nrole 1 maker\nrole 2 place\n\nkind 2 thing.moved version 1\nrole 1 mover\n").unwrap();
    let before = files(&at);
    let mut view = View::open(&at).unwrap();

    let status = view.respond("GET", "/status", None);
    assert_eq!(status.status, 200);
    assert!(text(&status).starts_with("{\"rows\":84,\"sealed\":75,\"branch\":\"canon\","), "{}", text(&status));
    assert!(text(&status).contains("\"named\":true"));

    // Rows by range, across the segments and into the tail.
    let got = view.respond("GET", "/rows?from=30&limit=50", None);
    assert_eq!(seqs(text(&got)), (30..80).collect::<Vec<_>>());
    assert!(text(&got).starts_with("{\"from\":30,\"next\":80,\"end\":84,"));
    assert!(text(&got).contains("\"kind_name\":\"thing.made\"") && text(&got).contains("[1,\"maker\",\"3\"]"));
    // Kind 3 is not in the schema text: it is a number and its roles have no names.
    assert!(text(&got).contains("\"kind\":3,\"kind_name\":null") && text(&got).contains("[2,null,\"10"));
    assert!(text(&got).contains("\"body\":\"row \\\"30\\\"\""), "the body without its version: {}", text(&got));
    assert_eq!(seqs(text(&view.respond("GET", "/rows?from=80", None))), vec![80, 81, 82, 83]);
    assert_eq!(seqs(text(&view.respond("GET", "/rows?from=900", None))), Vec::<u64>::new());

    // A legends page, now and as of an earlier row.
    for (entity, as_of) in [(3u64, u64::MAX), (101, u64::MAX), (3, 41), (101, 0), (999, u64::MAX)] {
        let scan: Vec<u64> = rows.iter().filter(|r| r.seq < as_of && r.roles.iter().any(|(_, e)| *e == entity)).map(|r| r.seq).collect();
        let target = if as_of == u64::MAX { format!("/legend?entity={entity}") } else { format!("/legend?entity={entity}&as_of={as_of}") };
        let got = view.respond("GET", &target, None);
        assert_eq!((got.status, seqs(text(&got))), (200, scan), "{target}");
        let page = view.legend(entity, as_of).unwrap();
        assert!(page.iter().all(|(row, roles)| roles.iter().all(|role| row.roles.contains(&(*role, entity)))));
    }
    assert!(text(&view.respond("GET", "/legend?entity=3", None)).contains("\"as\":[1]"));

    // Why: a row and everything it rests on, back to the first.
    let why = view.respond("GET", "/why?seq=12", None);
    let mut found = seqs(text(&why));
    found.sort_unstable();
    assert_eq!(found, (0..=12).collect::<Vec<_>>());
    assert_eq!(view.respond("GET", "/why?seq=84", None).status, 404);

    // What it refuses.
    assert_eq!(view.respond("POST", "/rows", None).status, 405);
    assert_eq!(view.respond("GET", "/legend", None).status, 400);
    assert_eq!(view.respond("GET", "/legend?entity=three", None).status, 400);
    assert_eq!(view.respond("GET", "/nothing", None).status, 404);
    assert!(text(&view.respond("GET", "/", None)).contains("<title>Annal record</title>"));

    assert_eq!(files(&at), before, "viewing writes nothing");
    std::fs::remove_dir_all(&at).unwrap();
}

#[test]
fn the_tail_follows_the_writer_and_says_when_the_history_changed() {
    let at = folder("tail");
    let (mut log, _) = written(&at);
    let mut view = View::open(&at).unwrap();
    assert_eq!(text(&view.respond("GET", "/tail?from=84", None)), "{\"changed\":false,\"next\":84,\"end\":84,\"rows\":[]}");
    put(&mut log, 3);
    assert_eq!(seqs(text(&view.respond("GET", "/tail?from=84", None))), vec![84, 85, 86]);
    log.seal().unwrap();
    put(&mut log, 2);
    let got = view.respond("GET", "/tail?from=87", None);
    assert_eq!(seqs(text(&got)), vec![87, 88]);
    // The new rows are in the legends pages too.
    let rows = log.rows().unwrap();
    let scan: Vec<u64> = rows.iter().filter(|r| r.roles.iter().any(|(_, e)| *e == 4)).map(|r| r.seq).collect();
    assert_eq!(seqs(text(&view.respond("GET", "/legend?entity=4", None))), scan);
    assert!(scan.contains(&88));

    // Another branch from row 50: the view says so, and then answers from the history as it now is.
    log.branch("other", 50).unwrap();
    let mut log = log.checkout("other").unwrap();
    put(&mut log, 1);
    let got = view.respond("GET", "/tail?from=89", None);
    assert!(text(&got).starts_with("{\"changed\":true,\"next\":51,\"end\":51,"), "{}", text(&got));
    let rows = log.rows().unwrap();
    let scan: Vec<u64> = rows.iter().filter(|r| r.roles.iter().any(|(_, e)| *e == 4)).map(|r| r.seq).collect();
    assert_eq!(seqs(text(&view.respond("GET", "/legend?entity=4", None))), scan);
    assert_eq!(seqs(text(&view.respond("GET", "/tail?from=50", None))), vec![50]);
    std::fs::remove_dir_all(&at).unwrap();
}

#[test]
fn a_file_is_served_whole_or_by_range_and_only_from_the_folder() {
    let at = folder("files");
    let (log, _) = written(&at);
    std::fs::write(at.parent().unwrap().join(format!("annal-viewer-outside-{}", std::process::id())), b"not yours").unwrap();
    let mut view = View::open(&at).unwrap();
    let name = log.segments()[0].file();
    let bytes = std::fs::read(at.join(&name)).unwrap();
    let listed = view.respond("GET", "/files", None);
    assert!(text(&listed).contains(&format!("{{\"name\":\"{name}\",\"bytes\":{}}}", bytes.len())), "{}", text(&listed));

    let whole = view.respond("GET", &format!("/file/{name}"), None);
    assert_eq!((whole.status, &whole.body, &whole.range), (200, &bytes, &None));
    let len = bytes.len();
    for (header, first, last) in [("bytes=0-7", 0, 7), ("bytes=8-39", 8, 39), (&*format!("bytes={}-", len - 5), len - 5, len - 1), ("bytes=-12", len - 12, len - 1), (&*format!("bytes=40-{}", len + 900), 40, len - 1)] {
        let part = view.respond("GET", &format!("/file/{name}"), Some(header));
        assert_eq!((part.status, &part.body[..]), (206, &bytes[first..=last]), "{header}");
        assert_eq!(part.range, Some(format!("bytes {first}-{last}/{len}")));
    }
    assert_eq!(&view.respond("GET", &format!("/file/{name}"), Some("bytes=0-7")).body, b"ANNALSG1");
    for header in [format!("bytes={len}-"), "bytes=9-3".into(), "rows=0-7".into(), "bytes=0-1,4-5".into()] {
        let refused = view.respond("GET", &format!("/file/{name}"), Some(&header));
        assert_eq!((refused.status, refused.range), (416, Some(format!("bytes */{len}"))), "{header}");
    }
    let outside = format!("annal-viewer-outside-{}", std::process::id());
    for name in [format!("../{outside}"), format!("..%2F{outside}"), format!("%2e%2e/{outside}"), "/etc/passwd".into(), ".".into(), "..".into(), String::new(), "no-such-file".into(), format!("{name}/..")] {
        assert_eq!(view.respond("GET", &format!("/file/{name}"), None).status, 404, "{name}");
    }
    std::fs::remove_file(at.parent().unwrap().join(outside)).unwrap();
    std::fs::remove_dir_all(&at).unwrap();
}

#[test]
fn ranges_values_and_names_read_as_written() {
    assert_eq!(byte_range("bytes=0-0", 1), Some((0, 0)));
    assert_eq!(byte_range("bytes=-0", 10), None);
    assert_eq!(byte_range("bytes=-99", 10), Some((0, 9)));
    assert_eq!(byte_range("bytes=0-", 0), None);
    assert_eq!(byte_range("bytes=a-b", 10), None);
    let v = Value::List(vec![Value::Nil, Value::Bool(true), Value::Int(-7), Value::Int(1 << 60), Value::Bytes(vec![0, 255]), Value::Text("a\"b\\c\n\u{1}".into())]);
    assert_eq!(value_json(&v), "[null,true,-7,\"1152921504606846976\",{\"hex\":\"00ff\"},\"a\\\"b\\\\c\\n\\u0001\"]");
    let names = Names::parse("kind 7 a.b version 2\nrole 1 who\nrole x bad\n\nnoise\nkind 9 c.d version 1\n");
    assert_eq!((names.kind(7), names.role(7, 1), names.role(7, 2), names.kind(9), names.role(9, 1), names.kind(8)), (Some("a.b"), Some("who"), None, Some("c.d"), None, None));
}

#[test]
fn it_answers_over_a_socket() {
    let at = folder("socket");
    let (log, _) = written(&at);
    let name = log.segments()[1].file();
    let bytes = std::fs::read(at.join(&name)).unwrap();
    let listener = std::net::TcpListener::bind("127.0.0.1:0").unwrap();
    let address = listener.local_addr().unwrap();
    let view = View::open(&at).unwrap();
    std::thread::spawn(move || serve(view, listener));
    let ask = |request: String| -> (String, Vec<u8>) {
        let mut stream = std::net::TcpStream::connect(address).unwrap();
        stream.write_all(request.as_bytes()).unwrap();
        let mut got = Vec::new();
        stream.read_to_end(&mut got).unwrap();
        let cut = got.windows(4).position(|w| w == b"\r\n\r\n").unwrap();
        (String::from_utf8(got[..cut].to_vec()).unwrap(), got[cut + 4..].to_vec())
    };
    let (head, body) = ask("GET /rows?from=82 HTTP/1.1\r\nHost: x\r\n\r\n".into());
    assert!(head.starts_with("HTTP/1.1 200 OK\r\n") && head.contains("Content-Type: application/json"), "{head}");
    assert_eq!(seqs(std::str::from_utf8(&body).unwrap()), vec![82, 83]);
    let (head, body) = ask(format!("GET /file/{name} HTTP/1.1\r\nHost: x\r\nrange: bytes=8-39\r\n\r\n"));
    assert!(head.starts_with("HTTP/1.1 206 Partial Content\r\n") && head.contains(&format!("Content-Range: bytes 8-39/{}", bytes.len())), "{head}");
    assert_eq!(body, &bytes[8..40]);
    let (head, body) = ask("HEAD /status HTTP/1.1\r\n\r\n".into());
    assert!(head.starts_with("HTTP/1.1 200 OK\r\n") && body.is_empty());
    let (head, _) = ask("DELETE /rows HTTP/1.1\r\n\r\n".into());
    assert!(head.starts_with("HTTP/1.1 405 "), "{head}");
    std::fs::remove_dir_all(&at).unwrap();
}
