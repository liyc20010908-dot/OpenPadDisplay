package main

import (
	"net/netip"
	"os"
	"strings"
	"sync"
	"sync/atomic"
	"testing"
	"time"
)

func TestScope(t *testing.T) {
	for addr, want := range map[string]bool{"127.0.0.1": true, "10.1.1.1": true, "100.64.0.1": true, "192.0.2.1": false, "::1": false, "100.128.0.1": false} {
		if allowed(netip.MustParseAddr(addr)) != want {
			t.Fatal(addr)
		}
	}
}
func TestEnrollment(t *testing.T) {
	cwd, err := os.Getwd()
	if err != nil {
		t.Fatal(err)
	}
	if err = os.Chdir(t.TempDir()); err != nil {
		t.Fatal(err)
	}
	defer os.Chdir(cwd)
	identity()
	first := pin
	identity()
	if first != pin {
		t.Fatal("unstable identity")
	}
	ticket := secret()
	nonce = ticket
	expires = time.Now().Add(-time.Minute)
	if exchange(ticket) != "" {
		t.Fatal("expired ticket accepted")
	}
	expires = time.Now().Add(time.Minute)
	if exchange(secret()) != "" {
		t.Fatal("wrong ticket accepted")
	}
	var winners atomic.Int32
	var wg sync.WaitGroup
	var token string
	for i := 0; i < 12; i++ {
		wg.Add(1)
		go func() {
			defer wg.Done()
			response := exchange(ticket)
			if response != "" {
				winners.Add(1)
				token = strings.Fields(response)[1]
			}
		}()
	}
	wg.Wait()
	if winners.Load() != 1 || !authorized(token) || authorized(secret()) {
		t.Fatal("enrollment mismatch")
	}
	data, err := os.ReadFile("peers")
	if err != nil || strings.Contains(string(data), token) {
		t.Fatal("unexpected storage")
	}
	if save("peers", nil) != nil || authorized(token) {
		t.Fatal("revocation failed")
	}
}
