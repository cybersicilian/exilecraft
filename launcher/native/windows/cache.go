package main

import (
	"archive/zip"
	"crypto/sha256"
	"encoding/hex"
	"encoding/json"
	"errors"
	"fmt"
	"io"
	"os"
	"path/filepath"
)

func playtestMode(z *zip.Reader) string {
	if z.Comment == "Exilecraft Windows playtest v1" {
		return "windows-v1"
	}
	return "off"
}

// The Windows image carries a ZIP overlay. Verify it before extracting any entry.
func payload(file *os.File, size int64, expected string) (*zip.Reader, error) {
	info, err := file.Stat()
	if err != nil {
		return nil, err
	}
	if size <= 0 || size > info.Size() {
		return nil, errors.New("truncated download")
	}
	part := io.NewSectionReader(file, info.Size()-size, size)
	if !matches(part, expected) {
		return nil, errors.New("damaged download")
	}
	return zip.NewReader(part, size)
}

func matches(r io.Reader, expected string) bool {
	h := sha256.New()
	_, err := io.Copy(h, r)
	return err == nil && hex.EncodeToString(h.Sum(nil)) == expected
}

func valid(dir string, hashes map[string]string) bool {
	count := 0
	err := filepath.WalkDir(dir, func(name string, entry os.DirEntry, err error) error {
		if err != nil {
			return err
		}
		if entry.IsDir() {
			return nil
		}
		rel, err := filepath.Rel(dir, name)
		if err != nil {
			return err
		}
		want, ok := hashes[filepath.ToSlash(rel)]
		if !ok || !entry.Type().IsRegular() {
			return errors.New("unexpected cache file")
		}
		f, err := os.Open(name)
		if err != nil {
			return err
		}
		defer f.Close()
		if !matches(f, want) {
			return errors.New("cache checksum mismatch")
		}
		count++
		return nil
	})
	return err == nil && count == len(hashes)
}

func extract(dir string, item *zip.File) error {
	if !filepath.IsLocal(item.Name) || !item.Mode().IsRegular() {
		return errors.New("invalid package path")
	}
	path := filepath.Join(dir, item.Name)
	if err := os.MkdirAll(filepath.Dir(path), 0700); err != nil {
		return err
	}
	r, err := item.Open()
	if err != nil {
		return err
	}
	defer r.Close()
	out, err := os.OpenFile(path, os.O_CREATE|os.O_EXCL|os.O_WRONLY, 0600)
	if err != nil {
		return err
	}
	_, err = io.Copy(out, r)
	return errors.Join(err, out.Close())
}

// A failed extraction never replaces the working directory or touches a player's instances.
func install(z *zip.Reader, base, id string) (string, error) {
	var hashes map[string]string
	f, err := z.Open("hashes.json")
	if err != nil {
		return "", err
	}
	defer f.Close()
	if err = json.NewDecoder(f).Decode(&hashes); err != nil {
		return "", err
	}
	if hashes["runtime/bin/javaw.exe"] == "" || hashes["Exilecraft.jar"] == "" {
		return "", errors.New("incomplete package")
	}
	dir := filepath.Join(base, id)
	if valid(dir, hashes) {
		return dir, nil
	}
	if err = os.MkdirAll(base, 0700); err != nil {
		return "", err
	}
	stage, err := os.MkdirTemp(base, "stage-")
	if err != nil {
		return "", err
	}
	defer os.RemoveAll(stage)
	for _, item := range z.File {
		if item.Name == "hashes.json" {
			continue
		}
		if err = extract(stage, item); err != nil {
			return "", err
		}
	}
	if !valid(stage, hashes) {
		return "", errors.New("incomplete extraction")
	}
	if _, err = os.Lstat(dir); err == nil {
		if valid(dir, hashes) {
			return dir, nil
		}
		if err = os.Rename(dir, stage+"-damaged"); err != nil {
			return "", fmt.Errorf("close Exilecraft before repair: %w", err)
		}
	}
	if err = os.Rename(stage, dir); err != nil && !valid(dir, hashes) {
		return "", err
	}
	return dir, nil
}
