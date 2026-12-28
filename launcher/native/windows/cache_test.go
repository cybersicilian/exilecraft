package main

import (
	"archive/zip"
	"bytes"
	"crypto/sha256"
	"encoding/json"
	"fmt"
	"os"
	"path/filepath"
	"testing"
)

func sum(b []byte) string { return fmt.Sprintf("%x", sha256.Sum256(b)) }

func TestOverlayAndRepair(t *testing.T) {
	base := t.TempDir()
	var buf bytes.Buffer
	z := zip.NewWriter(&buf)
	hashes := map[string]string{}
	for _, name := range []string{"Exilecraft.jar", "runtime/bin/javaw.exe"} {
		w, err := z.Create(name)
		if err != nil {
			t.Fatal(err)
		}
		w.Write([]byte(name))
		hashes[name] = sum([]byte(name))
	}
	w, _ := z.Create("hashes.json")
	json.NewEncoder(w).Encode(hashes)
	if err := z.Close(); err != nil {
		t.Fatal(err)
	}
	f, err := os.CreateTemp(base, "launcher")
	if err != nil {
		t.Fatal(err)
	}
	defer f.Close()
	f.WriteString("MZ bootstrap")
	f.Write(buf.Bytes())
	size := int64(buf.Len())
	if _, err := payload(f, size, "bad"); err == nil {
		t.Fatal("accepted damaged overlay")
	}
	r, err := payload(f, size, sum(buf.Bytes()))
	if err != nil {
		t.Fatal(err)
	}
	dir, err := install(r, base, "verified")
	if err != nil {
		t.Fatal(err)
	}
	jar := filepath.Join(dir, "Exilecraft.jar")
	old, err := os.Stat(jar)
	if err != nil {
		t.Fatal(err)
	}
	if _, err = install(r, base, "verified"); err != nil {
		t.Fatal(err)
	}
	current, err := os.Stat(jar)
	if err != nil || !os.SameFile(old, current) {
		t.Fatal("replaced good cache")
	}
	if err = os.WriteFile(jar, []byte("bad"), 0600); err != nil {
		t.Fatal(err)
	}
	if _, err = install(r, base, "verified"); err != nil || !valid(dir, hashes) {
		t.Fatal("cache repair failed")
	}
	if err = extract(base, &zip.File{FileHeader: zip.FileHeader{Name: "../outside"}}); err == nil {
		t.Fatal("accepted traversal")
	}
}

func TestPlaytestMode(t *testing.T) {
	for comment, want := range map[string]string{"": "off", "unknown": "off", "Exilecraft Windows playtest v1": "windows-v1"} {
		if playtestMode(&zip.Reader{Comment: comment}) != want {
			t.Fatal(comment)
		}
	}
}
