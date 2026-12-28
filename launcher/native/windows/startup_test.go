package main

import (
	"encoding/json"
	"net/http"
	"net/http/httptest"
	"os"
	"os/exec"
	"path/filepath"
	"strings"
	"testing"
	"time"
)

type testProcess struct{ dead bool }

func (*testProcess) close() {}
func (p *testProcess) measure(r *report) bool {
	if p.dead {
		r.Exit = 9
		return false
	}
	r.Working = 1024
	r.Peak = 2048
	return true
}

func startupFixture(t *testing.T, now time.Time, p process) (*monitor, func(string, string)) {
	t.Helper()
	a := attempt{Game: t.TempDir(), Session: "0123456789abcdef", Build: strings.Repeat("a", 64), Started: now.UnixMilli()}
	if err := os.MkdirAll(a.root(), 0700); err != nil {
		t.Fatal(err)
	}
	signal := func(name, txt string) {
		if err := os.WriteFile(filepath.Join(a.root(), name), []byte(txt), 0600); err != nil {
			t.Fatal(err)
		}
	}
	signal("../.record-next-game", a.Build+":windows-v2:"+a.Session)
	return begin(a, func(pid uint32, started int64) process {
		if pid != 51 || started != a.Started {
			t.Fatal(pid, started)
		}
		return p
	}), signal
}

func TestStartupExitAndReplay(t *testing.T) {
	now := time.Now()
	p := &testProcess{}
	m, signal := startupFixture(t, now, p)
	m.Free = 500
	if send, done := m.step(now); !send || done || m.State != "opening" {
		t.Fatal(m.report)
	}
	signal("early", "51")
	if send, done := m.step(now.Add(time.Second)); !send || done || m.State != "loading" {
		t.Fatal(m.report)
	}
	signal("core", "51")
	signal("heap", "77 99")
	m.Free = 200
	if send, done := m.step(now.Add(2 * time.Second)); !send || done || m.Heap != 77 || m.State != "core" {
		t.Fatal(m.report)
	}
	m.Free = 400
	if send, _ := m.step(now.Add(3 * time.Second)); send {
		t.Fatal("extra heartbeat")
	}
	if send, _ := m.step(now.Add(17 * time.Second)); !send || m.MinFree != 200 || m.Peak != 2048 {
		t.Fatal(m.report)
	}
	var received []report
	online := true
	q := inbox{t.TempDir(), func(data []byte) bool {
		if !online {
			return false
		}
		var r report
		if json.Unmarshal(data, &r) != nil || strings.Contains(string(data), m.Game) || strings.Contains(string(data), "token") {
			t.Fatal("invalid report")
		}
		received = append(received, r)
		return true
	}}
	q.deliver(m.report)
	online = false
	p.dead = true
	if send, done := m.step(now.Add(18 * time.Second)); !send || !done || m.State != "exit" || m.Exit != 9 {
		t.Fatal(m.report)
	}
	q.deliver(m.report)
	if len(received) != 1 || received[0].State != "core" {
		t.Fatal(received)
	}
	online = true
	q.retry(now.Add(2 * time.Minute))
	q.retry(now.Add(3 * time.Minute))
	if len(received) != 2 || received[1] != m.report {
		t.Fatal(received)
	}
	online = false
	q.deliver(m.report)
	online = true
	q.retry(now.Add(25 * time.Hour))
	if len(received) != 2 {
		t.Fatal("expired sample replayed")
	}
}

func TestStartupLogSignals(t *testing.T) {
	for _, c := range []struct{ line, state string }{
		{"[CHAT] java.lang.OutOfMemoryError\n", "loading"},
		{"java.lang.OutOfMemoryError: Java heap space", "oom"},
		{"There is insufficient memory for the Java Runtime Environment to continue.", "oom"},
		{"This crash report has been saved to secret/path", "failed"},
	} {
		now := time.Now().Add(-time.Second)
		m, signal := startupFixture(t, now, &testProcess{})
		log := filepath.Join(m.Game, "logs", "latest.log")
		if err := os.Mkdir(filepath.Dir(log), 0700); err != nil {
			t.Fatal(err)
		}
		stale := now.Add(-time.Hour)
		if err := os.WriteFile(log, []byte("java.lang.OutOfMemoryError\n"), 0600); err != nil {
			t.Fatal(err)
		}
		if err := os.Chtimes(log, stale, stale); err != nil {
			t.Fatal(err)
		}
		m.step(now)
		signal("early", "51")
		f, err := os.OpenFile(log, os.O_APPEND|os.O_WRONLY, 0600)
		if err != nil {
			t.Fatal(err)
		}
		if _, err = f.WriteString(c.line); err != nil {
			t.Fatal(err)
		}
		f.Close()
		if send, done := m.step(time.Now()); !send || done != (c.state != "loading") || m.State != c.state {
			t.Fatal(m.report)
		}
	}
}

func TestMilestones(t *testing.T) {
	now := time.Now()
	for _, marker := range []string{"stopped", "failed", "joined", "timeout", "exit"} {
		m, signal := startupFixture(t, now, exitedProcess{})
		at := now
		switch marker {
		case "timeout":
			at = now.Add(16 * time.Minute)
		case "exit":
			signal("early", "51")
		default:
			signal(marker, "51")
		}
		if send, done := m.step(at); !done || send != (marker != "stopped") || send && m.State != marker {
			t.Fatal(marker, m.report)
		}
	}
}

func TestStartupTransport(t *testing.T) {
	server := httptest.NewServer(http.HandlerFunc(func(w http.ResponseWriter, r *http.Request) {
		if r.URL.Path != "/v1/trials" || r.Method != "POST" {
			t.Error("unexpected request")
		}
		if r.Header.Get("Authorization") == "Bearer demo" {
			w.WriteHeader(204)
			return
		}
		http.Redirect(w, r, "/elsewhere", 307)
	}))
	defer server.Close()
	if !(receiver{server.URL, "demo"}).post([]byte("{}")) || (receiver{server.URL, "wrong"}).post([]byte("{}")) {
		t.Fatal("upload")
	}
}

// The observer runs outside Java. A game exiting without any shutdown callback still leaves an exit code.
func TestAbnormalChild(t *testing.T) {
	if os.Getenv("EXILE_TEST_CHILD") == "1" {
		os.Exit(9)
	}
	cmd := exec.Command(os.Args[0], "-test.run=^TestAbnormalChild$")
	cmd.Env = append(os.Environ(), "EXILE_TEST_CHILD=1")
	now := time.Now()
	m, signal := startupFixture(t, now, childStatus{cmd})
	signal("early", "51")
	if err := cmd.Start(); err != nil {
		t.Fatal(err)
	}
	m.step(now)
	if err := cmd.Wait(); err == nil {
		t.Fatal("expected nonzero exit")
	}
	if send, done := m.step(time.Now()); !send || !done || m.Exit != 9 || m.State != "exit" {
		t.Fatal(m.report)
	}
}

type childStatus struct{ cmd *exec.Cmd }

func (c childStatus) close() {}
func (c childStatus) measure(r *report) bool {
	if c.cmd.ProcessState == nil {
		return true
	}
	r.Exit = int64(c.cmd.ProcessState.ExitCode())
	return false
}
