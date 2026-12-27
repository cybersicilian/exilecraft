#!/usr/bin/env python3
"""Private write-only Exilecraft diagnostic inbox. Keep behind a private network boundary."""
import argparse
from contextlib import closing
import hashlib
import hmac
import json
import os
from pathlib import Path
import re
import sqlite3
import ssl
import time
from http.server import BaseHTTPRequestHandler, ThreadingHTTPServer

EVENTS = {"launcher", "launch", "check", "install", "opened", "installed", "game", "crash"}
FIELDS = {"schema", "event", "release", "time", "os", "java", "errors", "entries"}
KEY = re.compile(r"[A-Za-z0-9_-]{32,128}")
FRAME = re.compile(r"[a-zA-Z_$][a-zA-Z0-9_$.]{1,179}(?::[0-9]{1,6})?")


def validate(body):
    data = json.loads(body)
    if type(data) is not dict or set(data) != FIELDS:
        raise ValueError("fields")
    for key, low, high in (("schema", 1, 1), ("time", 1, 10**13), ("java", 21, 100), ("errors", 0, 262144)):
        if type(data[key]) is not int or not low <= data[key] <= high:
            raise ValueError(key)
    if data["os"] not in ("macOS", "Windows", "Linux") or data["event"] not in EVENTS:
        raise ValueError("source")
    if not re.fullmatch(r"(?:[a-f0-9]{64})?", data["release"]):
        raise ValueError("release")
    if type(data["entries"]) is not list or len(data["entries"]) > 32:
        raise ValueError("entries")
    if any(not FRAME.fullmatch(line) or "." not in line for line in data["entries"]):
        raise ValueError("trace")
    return json.dumps(data, sort_keys=True, separators=(",", ":"))


def store(db, payload):
    now = int(time.time())
    with closing(sqlite3.connect(db)) as conn, conn:
        conn.execute("CREATE TABLE IF NOT EXISTS reports(id TEXT PRIMARY KEY, received INTEGER, body TEXT)")
        conn.execute("DELETE FROM reports WHERE received < ?", (now - 30 * 86400,))
        conn.execute("INSERT OR IGNORE INTO reports VALUES(?,?,?)",
                     (hashlib.sha256(payload.encode()).hexdigest(), now, payload))
        conn.execute("DELETE FROM reports WHERE rowid IN (SELECT rowid FROM reports ORDER BY rowid DESC LIMIT -1 OFFSET 10000)")


class Inbox(BaseHTTPRequestHandler):
    def log_message(self, *args):
        pass  # Never write client addresses, request targets or authorization material.

    def reply(self, status):
        self.send_response(status)
        self.send_header("Content-Length", "0")
        self.send_header("Cache-Control", "no-store")
        self.end_headers()

    def do_POST(self):
        if self.path != "/v1/reports":
            return self.reply(404)
        supplied = self.headers.get("Authorization", "").encode()
        if not hmac.compare_digest(supplied, self.server.auth):
            return self.reply(401)
        if self.headers.get_content_type() != "application/json" or "Transfer-Encoding" in self.headers:
            return self.reply(415)
        try:
            size = int(self.headers.get("Content-Length", "0"))
            if not 0 < size <= 16384:
                return self.reply(413)
            raw = self.rfile.read(size)
            if len(raw) != size:
                return self.reply(400)
            payload = validate(raw)
        except (ValueError, TypeError, RecursionError):
            return self.reply(400)
        try:
            store(self.server.db, payload)
        except sqlite3.Error:
            return self.reply(503)
        return self.reply(204)


class Server(ThreadingHTTPServer):
    def get_request(self):
        sock, addr = super().get_request()
        sock.settimeout(10)
        try:
            return self.tls.wrap_socket(sock, server_side=True, do_handshake_on_connect=False), addr
        except OSError:
            sock.close()
            raise


def create(host, port, certificate, key, token, database):
    if not KEY.fullmatch(token):
        raise ValueError("Supply a random 32–128 character URL-safe write token.")
    context = ssl.SSLContext(ssl.PROTOCOL_TLS_SERVER)
    context.minimum_version = ssl.TLSVersion.TLSv1_2
    context.load_cert_chain(certificate, key)
    server = Server((host, port), Inbox)
    server.auth = ("Bearer " + token).encode()
    server.db = database
    server.tls = context
    return server


if __name__ == "__main__":
    os.umask(0o077)
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("--bind", default="127.0.0.1")
    parser.add_argument("--port", type=int, default=8443)
    parser.add_argument("--certificate", required=True)
    parser.add_argument("--key", required=True)
    parser.add_argument("--token-file", type=Path, required=True)
    parser.add_argument("--database", default="reports.sqlite3")
    args = parser.parse_args()
    with create(args.bind, args.port, args.certificate, args.key, args.token_file.read_text().strip(),
                args.database) as server:
        server.serve_forever()
