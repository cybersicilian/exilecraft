"""Loopback integration check with a single-use certificate and isolated test truststore."""
import http.client
import json
from pathlib import Path
import runpy
import secrets
import sqlite3
import ssl
import subprocess
import sys
import tempfile
import threading


def test(classes):
    module = runpy.run_path(str(Path(__file__).resolve().parents[1] / "receiver/receiver.py"))
    with tempfile.TemporaryDirectory() as tmp:
        root = Path(tmp)
        cert, key, store = root / "test.pem", root / "key.pem", root / "test.p12"
        subprocess.run(["openssl","req","-x509","-newkey","rsa:2048","-nodes","-days","1","-subj","/CN=localhost",
                        "-addext","subjectAltName=IP:127.0.0.1","-out",cert,"-keyout",key],
                       stderr=subprocess.PIPE,check=True)
        subprocess.run(["keytool","-importcert","-noprompt","-alias","local","-keystore",store,"-file",cert,
                        "-storepass","changeit"],check=True)
        token = secrets.token_urlsafe(32)
        db = root / "reports.sqlite3"
        with module["create"]("127.0.0.1", 0, cert, key, token, db) as server:
            port = server.server_address[1]
            endpoint = f"https://127.0.0.1:{port}/v1/reports"
            (root / "diagnostics.json").write_text(json.dumps(dict(endpoint=endpoint,token=token)))
            thread = threading.Thread(target=server.serve_forever,daemon=True)
            thread.start()
            try:
                context = ssl.create_default_context(cafile=str(cert))
                def post(body):
                    from contextlib import closing
                    with closing(http.client.HTTPSConnection("127.0.0.1", port, context=context, timeout=5)) as conn:
                        conn.request("POST","/v1/reports",body,{"Authorization":"Bearer "+token,"Content-Type":"application/json"})
                        return conn.getresponse().status
                assert post('{"raw":"SECRET"}') == 400
                assert post("x"*16385) == 413
                subprocess.run(["java","-ea","-Djavax.net.ssl.trustStore="+str(store),
                                "-Djavax.net.ssl.trustStorePassword=changeit","-cp",classes,"exile.CheckReports",root],
                               check=True,timeout=90)
                conn = sqlite3.connect(db)
                rows = [v[0] for v in conn.execute("SELECT body FROM reports")]
                assert len(rows)==2
                assert {json.loads(v)["event"] for v in rows} == {"crash","game"}
                for row in rows:
                    assert json.loads(row)["entries"] == ["net.example.BrokenException","net.example.Broken.load:42"]
                    assert all(v not in row for v in ("PLAYER","SECRET","10.1.2.3","/Users","private chat",token))
                    assert post(row)==204
                assert conn.execute("SELECT count(*) FROM reports").fetchone()[0] == 2
                conn.close()
                print("PASS HTTPS inbox, schema, request limit, redaction, game and crash frames, duplicate delivery")
            finally:
                server.shutdown()
                thread.join()


if __name__=="__main__":
    test(sys.argv[1])
