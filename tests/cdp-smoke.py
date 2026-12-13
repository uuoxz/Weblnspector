#!/usr/bin/env python3
"""Opt-in local Chromium protocol smoke; no external website or real profile."""
import base64, http.server, json, os, pathlib, shutil, subprocess, tempfile, threading, time, urllib.request, sys
import websocket

class Handler(http.server.BaseHTTPRequestHandler):
    def do_GET(self):
        body = b"<!doctype html><title>WebInspector fixture</title><script>function fixture(){return 42;}</script>"
        content_type = "text/html"
        if self.path == '/sw.js':
            body = b"self.addEventListener('install',()=>self.skipWaiting());"; content_type='application/javascript'
        elif self.path.startswith('/api'):
            body=b'original';content_type='text/plain'
        self.send_response(200);self.send_header('Content-Type',content_type);self.end_headers();self.wfile.write(body)
    def log_message(self,*args): pass

class CDP:
    def __init__(self,url): self.ws=websocket.create_connection(url,timeout=20,suppress_origin=True);self.n=0;self.events=[]
    def read(self): return json.loads(self.ws.recv())
    def send(self,method,params=None):
        self.n+=1;self.ws.send(json.dumps({'id':self.n,'method':method,'params':params or {}}));return self.n
    def result(self,n):
        while True:
            m=self.read()
            if m.get('id')==n:
                if 'error' in m: raise RuntimeError(m['error'])
                return m.get('result',{})
            if 'method' in m:self.events.append(m)
    def call(self,m,p=None):return self.result(self.send(m,p))
    def event(self,name):
        while True:
            for i,e in enumerate(self.events):
                if e['method']==name:return self.events.pop(i)['params']
            m=self.read()
            if 'method' in m:self.events.append(m)
    def evaluate(self,js):
        r=self.call('Runtime.evaluate',{'expression':js,'awaitPromise':True,'returnByValue':True})
        if 'exceptionDetails' in r:raise RuntimeError(r['exceptionDetails'])
        return r['result'].get('value')

def main():
    runtime_only="--runtime-only" in sys.argv
    chrome=os.getenv('CHROME_BIN') or shutil.which('chromium') or shutil.which('google-chrome');assert chrome,'Chromium missing'
    httpd=http.server.ThreadingHTTPServer(('127.0.0.1',0),Handler);threading.Thread(target=httpd.serve_forever,daemon=True).start();origin=f'http://127.0.0.1:{httpd.server_port}'
    count=0
    def ok(label):
        nonlocal count;count+=1;print('PASS',label,flush=True)
    with tempfile.TemporaryDirectory() as profile:
        args=[chrome,'--headless','--no-proxy-server','--disable-gpu','--disable-dev-shm-usage','--no-first-run','--no-default-browser-check','--remote-debugging-port=0','--user-data-dir='+profile,'about:blank' if runtime_only else origin]
        # This disposable local fixture runs inside a root container. Do not apply to a regular browsing profile.
        if os.geteuid()==0:args.insert(1,'--no-sandbox')
        p=subprocess.Popen(args,stdout=subprocess.DEVNULL,stderr=subprocess.DEVNULL)
        try:
            for _ in range(100):
                try:
                    port=int(pathlib.Path(profile,'DevToolsActivePort').read_text().splitlines()[0]);targets=json.load(urllib.request.urlopen(f'http://127.0.0.1:{port}/json/list',timeout=1));target=next(t for t in targets if t['type']=='page' and t['url'].startswith('about:blank' if runtime_only else origin));break
                except (OSError,ValueError,StopIteration):time.sleep(.1)
            else:raise RuntimeError('No target')
            c=CDP(target['webSocketDebuggerUrl']);ok('CDP page discovery')
            if not runtime_only:
                for _ in range(50):
                    if c.evaluate('document.readyState+":"+location.origin')=='complete:'+origin:break
                    time.sleep(.1)
                else:raise RuntimeError('Fixture did not load: '+str(c.evaluate('JSON.stringify({url:location.href,origin:location.origin,title:document.title,text:document.body?.innerText})')))
                assert c.evaluate("new Promise((resolve,reject)=>{const r=indexedDB.open('fixture',1);r.onupgradeneeded=()=>r.result.createObjectStore('records');r.onsuccess=()=>{const d=r.result,t=d.transaction('records','readwrite');t.objectStore('records').put({name:'test'},'key');t.oncomplete=()=>{d.close();resolve(true)}};r.onerror=reject})")
                c.call('IndexedDB.enable');assert 'fixture' in c.call('IndexedDB.requestDatabaseNames',{'securityOrigin':origin})['databaseNames'];ok('IndexedDB names')
                db={'securityOrigin':origin,'databaseName':'fixture'};store=dict(db,objectStoreName='records');assert c.call('IndexedDB.requestDatabase',db)['databaseWithObjectStores']['objectStores'][0]['name']=='records';ok('IndexedDB schema')
                assert len(c.call('IndexedDB.requestData',dict(store,indexName='',skipCount=0,pageSize=50))['objectStoreDataEntries'])==1;ok('IndexedDB records')
                key={'type':'string','string':'key'};c.call('IndexedDB.deleteObjectStoreEntries',dict(store,keyRange={'lower':key,'upper':key,'lowerOpen':False,'upperOpen':False}));assert c.call('IndexedDB.getMetadata',store)['entriesCount']==0;ok('IndexedDB exact deletion')
                c.call('IndexedDB.clearObjectStore',store);c.call('IndexedDB.deleteDatabase',db);ok('IndexedDB clear and delete')
                c.call('ServiceWorker.enable');assert c.evaluate("navigator.serviceWorker.register('/sw.js').then(r=>r.scope)")==origin+'/';c.call('ServiceWorker.updateRegistration',{'scopeURL':origin+'/'});c.call('ServiceWorker.unregister',{'scopeURL':origin+'/'});ok('ServiceWorker registration/update/unregister')
            else:
                c.evaluate("window.fixture=()=>42")
                print("SKIP IndexedDB and ServiceWorker (requires HTTP fixture)")
            c.call('Performance.enable');assert c.call('Performance.getMetrics')['metrics'];ok('Performance metrics')
            c.call('Profiler.enable');c.call('Profiler.setSamplingInterval',{'interval':1000});c.call('Profiler.start');c.evaluate('fixture()');assert c.call('Profiler.stop')['profile']['nodes'];ok('CPU profile')
            c.call('Tracing.start',{'transferMode':'ReturnAsStream','traceConfig':{'recordMode':'recordUntilFull','includedCategories':['devtools.timeline','blink.user_timing','loading','v8']}});c.evaluate("performance.mark('fixture')");c.call('Tracing.end');h=c.event('Tracing.tracingComplete')['stream'];chunks=[]
            while True:
                r=c.call('IO.read',{'handle':h,'size':65536});chunks.append(base64.b64decode(r['data']) if r.get('base64Encoded') else r['data'].encode());
                if r.get('eof'):break
            c.call('IO.close',{'handle':h});assert 'traceEvents' in json.loads(b''.join(chunks));ok('Trace stream')
            if not runtime_only:
                c.call('Fetch.enable',{'patterns':[{'urlPattern':origin+'/api*','requestStage':'Request'}]});n=c.send('Runtime.evaluate',{'expression':"fetch('/api').then(r=>r.text())",'awaitPromise':True,'returnByValue':True});r=c.event('Fetch.requestPaused');c.call('Fetch.fulfillRequest',{'requestId':r['requestId'],'responseCode':200,'responseHeaders':[{'name':'Content-Type','value':'text/plain'}],'body':base64.b64encode(b'edited').decode()});assert c.result(n)['result']['value']=='edited';c.call('Fetch.disable');ok('Fetch pause/fulfill')
            else:print("SKIP Fetch interception (requires HTTP fixture)")
            c.call('Debugger.enable');bp=c.call('Debugger.setBreakpointByUrl',{'url': 'about:blank' if runtime_only else origin+'/','lineNumber':0,'columnNumber':0});assert bp['breakpointId'];c.call('Debugger.removeBreakpoint',{'breakpointId':bp['breakpointId']});c.call('Debugger.pause');c.send('Runtime.evaluate',{'expression':'fixture()'});event=c.event('Debugger.paused');assert event['callFrames'];c.call('Debugger.resume');c.call('Debugger.disable');ok('Debugger breakpoint/pause/resume')
            assert c.call('Runtime.getHeapUsage')['usedSize']>0;assert c.call('Memory.getDOMCounters')['nodes']>0;ok('Heap usage / DOM counters')
            c.call('HeapProfiler.enable');c.call('HeapProfiler.startSampling',{'samplingInterval':32768});c.evaluate('window.fixtureObjects=Array.from({length:10000},(_,i)=>({i}))');assert 'profile' in c.call('HeapProfiler.stopSampling');ok('Allocation profile')
            c.events.clear();c.call('HeapProfiler.takeHeapSnapshot',{'reportProgress':True});heap=''.join(e['params']['chunk'] for e in c.events if e['method']=='HeapProfiler.addHeapSnapshotChunk');assert 'snapshot' in json.loads(heap);ok('Heap snapshot chunk stream')
            print(f'{count}/{count} local Chromium protocol checks passed')
            c.ws.close()
        finally:
            p.terminate()
            try:p.wait(10)
            except subprocess.TimeoutExpired:p.kill();p.wait()
            httpd.shutdown()
if __name__=='__main__':main()
