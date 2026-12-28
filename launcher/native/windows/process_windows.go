package main

import (
	"path/filepath"
	"strings"
	"syscall"
	"unsafe"
)

// x64 structures used by K32GetProcessMemoryInfo and GlobalMemoryStatusEx.
type memoryCounters struct {
	Size, Faults  uint32
	Peak, Working uint64
	Remaining     [7]uint64
}
type globalMemory struct {
	Size, Load       uint32
	Total, Available uint64
	Remaining        [5]uint64
}

var kernel = syscall.NewLazyDLL("kernel32.dll")
var memoryInfo = kernel.NewProc("K32GetProcessMemoryInfo")
var memoryStatus = kernel.NewProc("GlobalMemoryStatusEx")
var imageName = kernel.NewProc("QueryFullProcessImageNameW")

type gameHandle struct{ h syscall.Handle }

func openGame(pid uint32, started int64) process {
	// No process list, command line, debug access, or reads of Java's address space.
	h, err := syscall.OpenProcess(0x1000|syscall.SYNCHRONIZE, false, pid)
	if err == syscall.Errno(87) {
		return exitedProcess{}
	} // PID already gone
	if err != nil {
		return nil
	}
	var born, exit, kern, user syscall.Filetime
	var name [32768]uint16
	n := uint32(len(name))
	ok, _, _ := imageName.Call(uintptr(h), 0, uintptr(unsafe.Pointer(&name[0])), uintptr(unsafe.Pointer(&n)))
	base := strings.ToLower(filepath.Base(syscall.UTF16ToString(name[:])))
	if ok == 0 || (base != "javaw.exe" && base != "java.exe") ||
		syscall.GetProcessTimes(h, &born, &exit, &kern, &user) != nil || born.Nanoseconds()/1_000_000 < started-1000 {
		syscall.CloseHandle(h)
		return nil
	}
	return gameHandle{h}
}
func (g gameHandle) close() { syscall.CloseHandle(g.h) }
func freeMemory() int64 {
	var ram globalMemory
	ram.Size = uint32(unsafe.Sizeof(ram))
	if ok, _, _ := memoryStatus.Call(uintptr(unsafe.Pointer(&ram))); ok != 0 {
		return int64(ram.Available)
	}
	return -1
}
func (g gameHandle) measure(r *report) bool {
	if state, err := syscall.WaitForSingleObject(g.h, 0); err == nil && state == syscall.WAIT_OBJECT_0 {
		var code uint32
		if syscall.GetExitCodeProcess(g.h, &code) == nil {
			r.Exit = int64(code)
		}
		return false
	}
	var c memoryCounters
	c.Size = uint32(unsafe.Sizeof(c))
	if ok, _, _ := memoryInfo.Call(uintptr(g.h), uintptr(unsafe.Pointer(&c)), uintptr(c.Size)); ok != 0 {
		r.Working = int64(c.Working)
		r.Peak = max(r.Peak, int64(c.Peak), r.Working)
	}
	return true
}
