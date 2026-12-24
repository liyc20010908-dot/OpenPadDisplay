"""Isolated Mac host and real Java client. Never prints pairing material."""
from pathlib import Path
import tempfile,os,subprocess as sp,ssl,socket,struct,sys,time,hashlib
root=Path(__file__).resolve().parents[1]
os.chdir(root)
bin=Path(Path('.build/current-app').read_text().strip())/'Contents/MacOS'
jar='.build/zxing-core-3.5.3.jar'
with tempfile.TemporaryDirectory() as home:
 env=dict(os.environ,HOME=home)
 sp.run(['javac','-cp',jar,'-d',home,'android/Pairing.java','android/Route5.java','android/Route5Test.java','tests/PairTest.java'],check=True)
 sp.run(['java','-ea','-cp',home,'org.openpaddisplay.client.Route5Test'],check=True)
 def host():
  p=sp.Popen([bin/'Host'],env=env,stdin=sp.PIPE,stdout=sp.PIPE)
  assert p.stdout.readline()==b'READY\n'
  return p
 def send(cmd):
  p.stdin.write(cmd+b'\n');p.stdin.flush()
 def read(s,n):
  b=bytearray()
  while len(b)<n:
   x=s.recv(n-len(b))
   if not x:raise EOFError()
   b.extend(x)
  return b
 p=host()
 try:
  send(b'pair')
  _,pin,nonce=p.stdout.readline().strip().split()
  img=sp.check_output([bin/'OpenPadDisplay','--qr-test'],input=b'OPD6|127.0.0.1|'+pin+b'|'+nonce+b'\n',timeout=15)
  res=sp.check_output(['java','-Djava.awt.headless=true','-cp',home+':'+jar,'org.openpaddisplay.client.PairTest'],input=img,timeout=20)
  ip,token,fingerprint=res.strip().split()
  assert pin==fingerprint and p.stdout.readline()==b'PAIRED\n'
  print('QR decode, pin check, nonce check, pairing, replay denial, throughput probe passed',flush=True)
  p.stdin.close();p.wait(timeout=8)
  p=host()
  ctx=ssl.SSLContext(ssl.PROTOCOL_TLS_CLIENT)
  ctx.load_verify_locations(cadata=(Path(home)/'Library/Application Support/OpenPadDisplay/host.crt').read_bytes())
  def connect():
   return ctx.wrap_socket(socket.create_connection(('127.0.0.1',18661),timeout=8),server_hostname='openpad.local')
  with connect() as s:
   s.sendall(token+b' test5\n');assert read(s,4)==b'V5OK';s.sendall(b'?');read(s,131072)
  if '--video' in sys.argv:
   with connect() as s:
    s.sendall(token+b' 2 avc3\n')
    assert read(s,4)==struct.pack('>i',-4)
    for i in range(8):
     n=int.from_bytes(read(s,4),'big')
     if n==0:s.sendall(b'ping\n');continue
     data=read(s,n);s.sendall(b'ack\n')
     assert data[0]==2 and data[5:9]==b'\0\0\0\1'
     wh=sp.check_output(['ffprobe','-v','error','-f','h264','-show_entries','stream=width,height','-of','csv=p=0','-'],input=data[5:])
     assert wh.strip()==b'2560,1600'
     print('Video',wh.strip());break
    else:raise AssertionError('No frame')
  send(b'revoke')
  for line in p.stdout:
   if line==b'REVOKED\n':break
  with connect() as s:
   s.sendall(token+b' test5\n');assert s.recv(4)==b''
  print('Restart persistence and revocation passed')
 finally:
  p.stdin.close();p.wait(timeout=8)
