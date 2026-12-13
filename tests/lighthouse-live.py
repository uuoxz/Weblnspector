#!/usr/bin/env python3
"""Real audit using a disposable Chromium page. Navigation optional on a local HTTP fixture."""
import subprocess,tempfile,pathlib,time,json,urllib.request,sys,shutil,os,http.server,threading
root=pathlib.Path(__file__).resolve().parents[1]
mode=sys.argv[1] if len(sys.argv)>1 else 'snapshot'
assert mode in ('navigation','snapshot','timespan')
class Handler(http.server.BaseHTTPRequestHandler):
 def do_GET(self):
  body=b'<!doctype html><html lang="en"><meta charset="utf-8"><meta name="viewport" content="width=device-width"><title>Local audit fixture</title><h1>WebInspector test</h1><p>Local fixture.</p></html>'
  self.send_response(200);self.send_header('Content-Type','text/html');self.end_headers();self.wfile.write(body)
 def log_message(self,*args):pass
server=http.server.ThreadingHTTPServer(('127.0.0.1',0),Handler);threading.Thread(target=server.serve_forever,daemon=True).start()
url=f'http://127.0.0.1:{server.server_port}/'
with tempfile.TemporaryDirectory() as profile:
 chrome=os.environ.get('CHROME_BIN') or shutil.which('chromium') or shutil.which('google-chrome');assert chrome
 args=[chrome,'--headless','--disable-gpu','--no-proxy-server','--no-first-run','--remote-debugging-port=0','--user-data-dir='+profile,'about:blank']
 if os.geteuid()==0:args.insert(1,'--no-sandbox')
 p=subprocess.Popen(args,stdout=subprocess.DEVNULL,stderr=subprocess.DEVNULL)
 try:
  for i in range(100):
   try:
    port=int(pathlib.Path(profile,'DevToolsActivePort').read_text().splitlines()[0]);t=next(t for t in json.load(urllib.request.urlopen(f'http://127.0.0.1:{port}/json/list',timeout=1)) if t['type']=='page');break
   except Exception:time.sleep(.1)
  else:raise RuntimeError('No Chrome page')
  subprocess.run(['node',str(root/'tests/lighthouse-embedded.cjs'),t['webSocketDebuggerUrl'],url,mode],check=True,timeout=180)
 finally:
  p.terminate()
  try:p.wait(10)
  except subprocess.TimeoutExpired:p.kill();p.wait()
  server.shutdown()
