package main

import (
	"archive/zip"
	"bytes"
	"encoding/json"
	"fmt"
	"io"
	"net/http"
	"os"
	"path/filepath"
	"regexp"
	"sort"
	"strconv"
	"strings"
	"time"
)

// Paths and credentials only exist in the observer. Only measurements cross the network.
type attempt struct {
	Game, Build, Session string
	Started              int64
}
type receiver struct{ Endpoint, Token string }
type report struct {
	Session string `json:"session"`
	Build   string `json:"build"`
	State   string `json:"state"`
	Seq     int    `json:"seq"`
	Seconds int64  `json:"seconds"`
	Working int64  `json:"working"`
	Peak    int64  `json:"peak"`
	Free    int64  `json:"free"`
	MinFree int64  `json:"minFree"`
	Heap    int64  `json:"heap"`
	HeapMax int64  `json:"heapMax"`
	Exit    int64  `json:"exit"`
}

var sessionID = regexp.MustCompile("^[0-9a-f]{16}$")
var buildID = regexp.MustCompile("^[0-9a-f]{64}$")
var allowedState = regexp.MustCompile("^(opening|loading|core|exit|oom|failed|timeout|joined)$")

func (a attempt) root() string {
	return filepath.Join(a.Game, "Exilecraft Reports", ".startup-"+a.Session)
}
func regular(path string, limit int64) []byte {
	info, err := os.Lstat(path)
	if err != nil || !info.Mode().IsRegular() || info.Size() > limit {
		return nil
	}
	f, err := os.Open(path)
	if err != nil {
		return nil
	}
	defer f.Close()
	data, _ := io.ReadAll(io.LimitReader(f, limit))
	return data
}
func (a attempt) marker(name string) string {
	return string(regular(filepath.Join(a.root(), name), 128))
}
func (a attempt) clear() {
	for _, name := range []string{"early", "core", "heap", "joined", "failed", "stopped"} {
		os.Remove(filepath.Join(a.root(), name))
	}
	os.Remove(a.root()) // Never remove unrelated or nonempty directories.
}

type process interface {
	measure(*report) bool // false when the process exits
	close()
}
type exitedProcess struct{}

func (exitedProcess) measure(*report) bool { return false }
func (exitedProcess) close()               {}

type monitor struct {
	attempt
	report
	child     process
	attach    func(uint32, int64) process
	logOffset int64
	logTail   string
	seenLog   os.FileInfo
	last      time.Time
	deadline  time.Time
	lost      time.Time
}

func begin(a attempt, attach func(uint32, int64) process) *monitor {
	m := &monitor{attempt: a, attach: attach, deadline: time.UnixMilli(a.Started).Add(15 * time.Minute),
		report: report{Session: a.Session, Build: a.Build, State: "opening", Working: -1, Peak: -1, Free: -1, MinFree: -1, Heap: -1, HeapMax: -1, Exit: -1}}
	return m
}

// Read only newly written startup lines, never forward any log text or arbitrary strings.
func (m *monitor) logFailure() string {
	path := filepath.Join(m.Game, "logs", "latest.log")
	info, err := os.Lstat(path)
	if err != nil || !info.Mode().IsRegular() {
		return ""
	}
	if info.ModTime().UnixMilli() < m.Started {
		m.seenLog = info
		m.logOffset = info.Size()
		m.logTail = ""
		return ""
	}
	if m.seenLog == nil || !os.SameFile(info, m.seenLog) || info.Size() < m.logOffset {
		m.seenLog = info
		m.logOffset = 0
		m.logTail = ""
	}
	if info.Size() == m.logOffset {
		return ""
	}
	f, err := os.Open(path)
	if err != nil {
		return ""
	}
	defer f.Close()
	if info.Size()-m.logOffset > 256*1024 {
		m.logOffset = info.Size() - 256*1024
		m.logTail = ""
	}
	buf := make([]byte, info.Size()-m.logOffset)
	n, _ := f.ReadAt(buf, m.logOffset)
	m.logOffset += int64(n)
	text := m.logTail + string(buf[:n])
	lines := strings.Split(text, "\n")
	m.logTail = lines[len(lines)-1]
	if len(m.logTail) > 1024 {
		m.logTail = m.logTail[len(m.logTail)-1024:]
	}
	failure := ""
	for _, line := range lines {
		if strings.Contains(line, "[CHAT]") {
			continue
		}
		if strings.Contains(line, "java.lang.OutOfMemoryError") || strings.Contains(line, "There is insufficient memory for the Java Runtime Environment to continue") {
			return "oom"
		}
		if strings.Contains(line, "This crash report has been saved to") {
			failure = "failed"
		}
	}
	return failure
}

// Poll locally once per second. Send on milestones and at most once per 15 s between milestones.
func (m *monitor) step(now time.Time) (send, done bool) {
	was := m.State
	if m.marker("stopped") != "" {
		return false, true
	}
	switch {
	case m.marker("failed") != "":
		m.State = "failed"
		done = true
	case m.marker("joined") != "":
		m.State = "joined"
		done = true
	case now.After(m.deadline):
		m.State = "timeout"
		done = true
	default:
		core := m.marker("core")
		pid := core
		if pid == "" {
			pid = m.marker("early")
		}
		if pid != "" && m.State == "opening" {
			id, err := strconv.ParseUint(pid, 10, 32)
			if err != nil || id == 0 {
				return false, false
			}
			m.State = "loading"
			m.deadline = now.Add(30 * time.Minute)
			m.child = m.attach(uint32(id), m.Started)
		}
		if core != "" {
			m.State = "core"
		}
		if m.State == "opening" {
			flag := string(regular(filepath.Join(m.Game, "Exilecraft Reports", ".record-next-game"), 128))
			if flag != m.report.Build+":windows-v2:"+m.report.Session {
				if m.lost.IsZero() {
					m.lost = now
				}
				if now.Sub(m.lost) > 5*time.Second {
					return false, true
				}
			}
		}
		if m.child != nil && !m.child.measure(&m.report) {
			m.State = "exit"
			done = true
		}
		var used, limit int64
		if n, _ := fmt.Sscan(m.marker("heap"), &used, &limit); n == 2 && used >= 0 && limit >= used && limit <= 1<<48 {
			m.Heap = used
			m.HeapMax = limit
		}
		if failure := m.logFailure(); failure != "" {
			m.State = failure
			done = true
		}
	}
	if m.Free >= 0 && (m.MinFree < 0 || m.Free < m.MinFree) {
		m.MinFree = m.Free
	}
	if !done && m.State == was && now.Sub(m.last) < 15*time.Second {
		return false, false
	}
	m.Seconds = max(0, (now.UnixMilli()-m.Started)/1000)
	m.Seq++
	m.last = now
	return true, done
}

type inbox struct {
	root string
	send func([]byte) bool
}

func (q inbox) deliver(r report) {
	raw, _ := json.Marshal(r)
	path := filepath.Join(q.root, r.Session+".json")
	if tmp, err := os.CreateTemp(q.root, ".pending-"); err == nil {
		name := tmp.Name()
		_, writeErr := tmp.Write(raw)
		closeErr := tmp.Close()
		if writeErr == nil && closeErr == nil {
			os.Rename(name, path)
		}
		os.Remove(name)
	}
	if q.send(raw) {
		os.Remove(path)
	}
}

// Retry only the last undelivered checkpoint per attempt. Skip active observers and discard old reports.
func (q inbox) retry(now time.Time) {
	files, _ := os.ReadDir(q.root)
	type entry struct {
		path string
		when time.Time
	}
	var list []entry
	for _, file := range files {
		if !strings.HasSuffix(file.Name(), ".json") || !sessionID.MatchString(strings.TrimSuffix(file.Name(), ".json")) {
			continue
		}
		info, err := file.Info()
		if err != nil || !info.Mode().IsRegular() {
			continue
		}
		list = append(list, entry{filepath.Join(q.root, file.Name()), info.ModTime()})
	}
	sort.Slice(list, func(i, j int) bool { return list[i].when.After(list[j].when) })
	for i, e := range list {
		if now.Sub(e.when) < time.Minute {
			continue
		}
		if i >= 8 || now.Sub(e.when) > 24*time.Hour {
			os.Remove(e.path)
			continue
		}
		var r report
		if json.Unmarshal(regular(e.path, 768), &r) != nil || !sessionID.MatchString(r.Session) || !buildID.MatchString(r.Build) ||
			!allowedState.MatchString(r.State) || filepath.Base(e.path) != r.Session+".json" {
			continue
		}
		raw, _ := json.Marshal(r)
		if q.send(raw) {
			os.Remove(e.path)
		}
	}
}
func (s receiver) post(raw []byte) bool {
	client := http.Client{Timeout: 4 * time.Second, CheckRedirect: func(*http.Request, []*http.Request) error { return http.ErrUseLastResponse }}
	req, err := http.NewRequest("POST", s.Endpoint+"/v1/trials", bytes.NewReader(raw))
	if err != nil {
		return false
	}
	req.Header.Set("Authorization", "Bearer "+s.Token)
	req.Header.Set("Content-Type", "application/json")
	res, err := client.Do(req)
	if err != nil {
		return false
	}
	res.Body.Close()
	return res.StatusCode == 204
}

func observe(z *zip.Reader, cache string, openGame func(uint32, int64) process, freeMemory func() int64) {
	var s receiver
	file, err := z.Open("trial.json")
	if err != nil {
		return
	}
	defer file.Close()
	if json.NewDecoder(io.LimitReader(file, 1024)).Decode(&s) != nil ||
		!regexp.MustCompile("^https://exilecraft-friends[.][a-z0-9-]+[.]workers[.]dev$").MatchString(s.Endpoint) ||
		!regexp.MustCompile("^[a-zA-Z0-9_-]{64}$").MatchString(s.Token) {
		return
	}
	var a attempt
	if json.NewDecoder(io.LimitReader(os.Stdin, 16384)).Decode(&a) != nil || !filepath.IsAbs(a.Game) ||
		!buildID.MatchString(a.Build) || !sessionID.MatchString(a.Session) ||
		a.Started > time.Now().UnixMilli()+2000 || a.Started < time.Now().UnixMilli()-60000 {
		return
	}
	info, err := os.Lstat(a.root())
	if err != nil || !info.IsDir() {
		return
	}
	defer a.clear()
	q := inbox{filepath.Join(cache, "Exilecraft", "Startup"), s.post}
	os.MkdirAll(q.root, 0700)
	go q.retry(time.Now())
	m := begin(a, openGame)
	defer func() {
		if m.child != nil {
			m.child.close()
		}
	}()
	queue := make(chan report, 4)
	finished := make(chan struct{})
	go func() {
		defer close(finished)
		for r := range queue {
			if a.marker("stopped") != "" {
				continue
			}
			q.deliver(r)
		}
	}()
	for {
		m.Free = freeMemory()
		send, done := m.step(time.Now())
		if send {
			queue <- m.report
		}
		if done {
			break
		}
		time.Sleep(time.Second)
	}
	close(queue)
	<-finished
	if a.marker("stopped") != "" {
		os.Remove(filepath.Join(q.root, a.Session+".json"))
	}
}
