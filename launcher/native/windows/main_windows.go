package main

import (
	"os"
	"os/exec"
	"path/filepath"
	"strconv"
	"syscall"
	"unsafe"
)

var bundleSHA, bundleSize string

func start() error {
	path, err := os.Executable()
	if err != nil {
		return err
	}
	f, err := os.Open(path)
	if err != nil {
		return err
	}
	defer f.Close()
	size, err := strconv.ParseInt(bundleSize, 10, 64)
	if err != nil {
		return err
	}
	z, err := payload(f, size, bundleSHA)
	if err != nil {
		return err
	}
	cache, err := os.UserCacheDir()
	if err != nil {
		return err
	}
	if len(os.Args) == 2 && os.Args[1] == "--watch-startup" {
		if playtestMode(z) == "windows-v2" {
			observe(z, cache, openGame, freeMemory)
		}
		return nil
	}
	dir, err := install(z, filepath.Join(cache, "Exilecraft", "Launcher"), bundleSHA[:20])
	if err != nil {
		return err
	}
	args := append([]string{"-jar", filepath.Join(dir, "Exilecraft.jar")}, os.Args[1:]...)
	cmd := exec.Command(filepath.Join(dir, "runtime", "bin", "javaw.exe"), args...)
	// Only the verified ZIP overlay can opt this bootstrap into the playtest.
	cmd.Env = append(os.Environ(), "EXILECRAFT_PLAYTEST="+playtestMode(z))
	if playtestMode(z) == "windows-v2" {
		cmd.Env = append(cmd.Env, "EXILECRAFT_OBSERVER="+path)
	}
	cmd.Dir = dir
	return cmd.Start()
}

func main() {
	if err := start(); err != nil {
		title, _ := syscall.UTF16PtrFromString("Exilecraft")
		msg, _ := syscall.UTF16PtrFromString("Exilecraft couldn’t start.\n\n" + err.Error() + "\n\nCheck free space or download a fresh copy.")
		syscall.NewLazyDLL("user32.dll").NewProc("MessageBoxW").Call(0, uintptr(unsafe.Pointer(msg)), uintptr(unsafe.Pointer(title)), 0x10)
		os.Exit(1)
	}
}
