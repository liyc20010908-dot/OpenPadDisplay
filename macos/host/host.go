// OpenPadDisplay host. All user state is relative to a private Application Support directory.
package main

import (
	"bufio"
	"context"
	"crypto/ecdsa"
	"crypto/elliptic"
	"crypto/rand"
	"crypto/sha256"
	"crypto/subtle"
	"crypto/tls"
	"crypto/x509"
	"crypto/x509/pkix"
	"encoding/binary"
	"encoding/hex"
	"fmt"
	"io"
	"math/big"
	"net"
	"net/netip"
	"os"
	"os/exec"
	"path/filepath"
	"strconv"
	"strings"
	"sync"
	"time"
)

var dir string
var mu sync.Mutex
var nonce, pin, bt string
var expires time.Time
var active net.Conn
var touch bool
var cert tls.Certificate
var radio *exec.Cmd
var limit = make(chan struct{}, 20)

func fail(err error) {
	if err != nil {
		panic(err)
	}
}
func save(name string, b []byte) error {
	if err := os.WriteFile(name+".tmp", b, 0600); err != nil {
		return err
	}
	return os.Rename(name+".tmp", name)
}
func identity() {
	key, e := os.ReadFile("host.der")
	if os.IsNotExist(e) {
		k, err := ecdsa.GenerateKey(elliptic.P256(), rand.Reader)
		fail(err)
		key, err = x509.MarshalECPrivateKey(k)
		fail(err)
		fail(save("host.der", key))
	} else {
		fail(e)
	}
	k, e := x509.ParseECPrivateKey(key)
	fail(e)
	der, e := os.ReadFile("host.crt")
	if os.IsNotExist(e) {
		t := &x509.Certificate{Subject: pkix.Name{CommonName: "OpenPadDisplay"}, SerialNumber: big.NewInt(1), NotBefore: time.Now().Add(-time.Hour), NotAfter: time.Now().AddDate(10, 0, 0), KeyUsage: x509.KeyUsageDigitalSignature, ExtKeyUsage: []x509.ExtKeyUsage{x509.ExtKeyUsageServerAuth}, DNSNames: []string{"openpad.local"}}
		der, e = x509.CreateCertificate(rand.Reader, t, t, &k.PublicKey, k)
		fail(e)
		fail(save("host.crt", der))
	} else {
		fail(e)
	}
	leaf, err := x509.ParseCertificate(der)
	fail(err)
	if !k.PublicKey.Equal(leaf.PublicKey) {
		panic("Unmatched identity")
	}
	cert = tls.Certificate{Certificate: [][]byte{der}, PrivateKey: k}
	pin = fmt.Sprintf("%x", sha256.Sum256(der))
}
func secret() string {
	var b [32]byte
	_, err := rand.Read(b[:])
	fail(err)
	return hex.EncodeToString(b[:])
}
func digest(v string) string { return fmt.Sprintf("%x", sha256.Sum256([]byte(v))) }
func authorized(token string) bool {
	if len(token) != 64 {
		return false
	}
	db, _ := os.ReadFile("peers")
	for _, s := range strings.Fields(string(db)) {
		if subtle.ConstantTimeCompare([]byte(digest(token)), []byte(s)) == 1 {
			return true
		}
	}
	return false
}
func exchange(code string) string {
	mu.Lock()
	defer mu.Unlock()
	if nonce == "" || !time.Now().Before(expires) || subtle.ConstantTimeCompare([]byte(nonce), []byte(code)) != 1 {
		return ""
	}
	db, err := os.ReadFile("peers")
	if err != nil && !os.IsNotExist(err) {
		return ""
	}
	token := secret()
	if save("peers", append(db, []byte(digest(token)+"\n")...)) != nil {
		return ""
	}
	nonce = ""
	fmt.Println("PAIRED")
	return "OK " + token + " " + bt + "\n"
}
func allowed(a netip.Addr) bool {
	a = a.Unmap()
	return a.Is4() && (a.IsPrivate() || a.IsLoopback() || netip.MustParsePrefix("100.64.0.0/10").Contains(a))
}
func discover() {
	d, e := net.ListenUDP("udp4", &net.UDPAddr{Port: 18662})
	if e != nil {
		fmt.Println("DISCOVERY_ERROR")
		return
	}
	defer d.Close()
	var b [64]byte
	for {
		n, addr, e := d.ReadFromUDPAddrPort(b[:])
		if e != nil {
			return
		}
		if allowed(addr.Addr()) && string(b[:n]) == "OpenPad-v6?" {
			d.WriteToUDPAddrPort([]byte("OpenPad-v6!"), addr)
		}
	}
}
func tool(ctx context.Context, name string, args ...string) *exec.Cmd {
	c := exec.CommandContext(ctx, filepath.Join(dir, name), args...)
	c.Stderr = os.Stderr
	return c
}
func serve(raw net.Conn, kind string) {
	defer raw.Close()
	if !allowed(raw.RemoteAddr().(*net.TCPAddr).AddrPort().Addr()) {
		return
	}
	select {
	case limit <- struct{}{}:
		defer func() { <-limit }()
	default:
		return
	}
	c := tls.Server(raw, &tls.Config{Certificates: []tls.Certificate{cert}, MinVersion: tls.VersionTLS12})
	defer c.Close()
	c.SetDeadline(time.Now().Add(10 * time.Second))
	r := bufio.NewReaderSize(c, 512)
	line, e := r.ReadSlice('\n')
	if e != nil {
		return
	}
	parts := strings.Fields(string(line))
	if len(parts) < 2 {
		return
	}
	if parts[0] == "PAIR6" && kind == "LAN" {
		if ans := exchange(parts[1]); ans != "" {
			io.WriteString(c, ans)
		}
		return
	}
	mu.Lock()
	if !authorized(parts[0]) {
		mu.Unlock()
		return
	}
	if parts[1] == "test5" {
		mu.Unlock()
		io.WriteString(c, "V5OK")
		if b, e := r.ReadByte(); e == nil && b == '?' {
			c.Write(make([]byte, 131072))
		}
		return
	}
	if active != nil || len(parts) != 3 || parts[2] != "avc3" || !mode(parts[1]) {
		mu.Unlock()
		return
	}
	active = c
	mu.Unlock()
	defer func() { mu.Lock(); active = nil; mu.Unlock(); fmt.Println("IDLE") }()
	fmt.Println("CONNECTED", kind)
	c.SetDeadline(time.Time{})
	stream(c, r, kind, parts[1])
}
func mode(s string) bool { return s == "0" || s == "1" || s == "2" }
func stream(c net.Conn, r *bufio.Reader, kind, quality string) {
	ctx, cancel := context.WithCancel(context.Background())
	defer cancel()
	display := tool(ctx, "Display")
	out, _ := display.StdoutPipe()
	if display.Start() != nil {
		return
	}
	defer func() { cancel(); display.Wait() }()
	id, err := bufio.NewReader(out).ReadString('\n')
	id = strings.TrimSpace(id)
	if _, e := strconv.Atoi(id); err != nil || e != nil {
		return
	}
	ctl := tool(ctx, "Control", id)
	input, _ := ctl.StdinPipe()
	if ctl.Start() != nil {
		return
	}
	defer func() { input.Close(); ctl.Wait() }()
	args := []string{id, quality}
	if kind == "BT" {
		args = append(args, "--radio")
	}
	enc := tool(ctx, "AVC", args...)
	video, _ := enc.StdoutPipe()
	cmd, _ := enc.StdinPipe()
	if enc.Start() != nil {
		return
	}
	defer func() { cancel(); cmd.Close(); enc.Wait() }()
	if _, err = c.Write([]byte{255, 255, 255, 252}); err != nil {
		return
	}
	packets := make(chan []byte, 1)
	go func() {
		defer close(packets)
		for {
			var n uint32
			if binary.Read(video, binary.BigEndian, &n) != nil || n < 6 || n > 8000000 {
				return
			}
			b := make([]byte, n+4)
			binary.BigEndian.PutUint32(b, n)
			if _, e := io.ReadFull(video, b[4:]); e != nil {
				return
			}
			select {
			case packets <- b:
			case <-ctx.Done():
				return
			}
		}
	}()
	done := make(chan struct{})
	go func() {
		defer close(done)
		defer cancel()
		for {
			c.SetReadDeadline(time.Now().Add(12 * time.Second))
			data, e := r.ReadSlice('\n')
			if e != nil {
				return
			}
			line := strings.TrimSpace(string(data))
			switch {
			case line == "ack" && kind == "BT":
				fmt.Fprintln(cmd, "ack")
			case strings.HasPrefix(line, "mode ") && mode(line[5:]):
				fmt.Fprintln(cmd, line[5:])
			case strings.HasPrefix(line, "down "), strings.HasPrefix(line, "up "), strings.HasPrefix(line, "move "), strings.HasPrefix(line, "scroll "), line == "release":
				mu.Lock()
				enabled := touch
				mu.Unlock()
				if enabled || line == "release" {
					fmt.Fprintln(input, line)
				}
			}
		}
	}()
	defer func() { c.Close(); cancel(); <-done }()
	tick := time.NewTicker(time.Second)
	defer tick.Stop()
	last := time.Now()
	for {
		var frame []byte
		select {
		case <-ctx.Done():
			return
		case b, ok := <-packets:
			if !ok {
				fmt.Println("CAPTURE_ERROR")
				return
			}
			frame = b
			last = time.Now()
		case <-tick.C:
			if time.Since(last) < 800*time.Millisecond {
				continue
			}
			frame = make([]byte, 4)
		}
		c.SetWriteDeadline(time.Now().Add(5 * time.Second))
		if _, e := c.Write(frame); e != nil {
			return
		}
	}
}
func listen(addr, kind string) {
	l, err := net.Listen("tcp4", addr)
	fail(err)
	go func() {
		for {
			c, e := l.Accept()
			if e != nil {
				return
			}
			go serve(c, kind)
		}
	}()
}
func main() {
	exe, e := os.Executable()
	fail(e)
	dir = filepath.Dir(exe)
	home, e := os.UserHomeDir()
	fail(e)
	state := filepath.Join(home, "Library", "Application Support", "OpenPadDisplay")
	fail(os.MkdirAll(state, 0700))
	fail(os.Chdir(state))
	fail(os.Chmod(".", 0700))
	identity()
	listen(":18661", "LAN")
	listen("127.0.0.1:18665", "USB")
	listen("127.0.0.1:18664", "BT")
	go discover()
	fmt.Println("READY")
	sc := bufio.NewScanner(os.Stdin)
	for sc.Scan() {
		mu.Lock()
		switch s := sc.Text(); s {
		case "pair":
			nonce = secret()
			expires = time.Now().Add(120 * time.Second)
			fmt.Println("QR", pin, nonce)
		case "hide":
			nonce = ""
		case "touch":
			touch = true
		case "view":
			touch = false
		case "disconnect":
			if active != nil {
				active.Close()
			}
		case "revoke":
			nonce = ""
			if save("peers", nil) == nil {
				if active != nil {
					active.Close()
				}
				fmt.Println("REVOKED")
			} else {
				fmt.Println("ERROR")
			}
		default:
			if strings.HasPrefix(s, "radio ") && len(s) == 23 && radio == nil {
				radio = tool(context.Background(), "Radio")
				if radio.Start() == nil {
					bt = s[6:]
				} else {
					radio = nil
				}
			}
		}
		mu.Unlock()
	}
	mu.Lock()
	if active != nil {
		active.Close()
	}
	mu.Unlock()
	if radio != nil {
		radio.Process.Signal(os.Interrupt)
		radio.Wait()
	}
	for i := 0; i < 40; i++ {
		mu.Lock()
		idle := active == nil
		mu.Unlock()
		if idle {
			return
		}
		time.Sleep(50 * time.Millisecond)
	}
}
