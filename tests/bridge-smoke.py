#!/usr/bin/env python3
"""Local transport tests, with optional real installed tools checks."""
import importlib.util, json, threading, urllib.request, urllib.error, pathlib, shutil, http.server
p=pathlib.Path(__file__).resolve().parents[1]/'tools'/'studio-bridge.py'
spec=importlib.util.spec_from_file_location('bridge',p);b=importlib.util.module_from_spec(spec);spec.loader.exec_module(b)
server=http.server.ThreadingHTTPServer(('127.0.0.1',0),b.Handler);server.token='x'*43;threading.Thread(target=server.serve_forever,daemon=True).start()
count=0
def check(label,cond):
    global count
    assert cond,label;count+=1;print('PASS',label)
def request(path,body,token='',extra=None):
    headers={'Authorization':'Bearer '+token,'Content-Type':'application/json'};headers.update(extra or {})
    r=urllib.request.Request(f'http://127.0.0.1:{server.server_port}/{path}',json.dumps(body).encode(),headers)
    try:
        with urllib.request.urlopen(r,timeout=5) as s:return s.status,json.load(s)
    except urllib.error.HTTPError as e:return e.code,json.load(e)
try:
    check('unauthorized blocked',request('analyze',{})[0]==403)
    check('browser origin blocked',request('analyze',{},server.token,{'Origin':'http://example.com'})[0]==403)
    check('unknown action blocked',request('shell',{},server.token)[0]==400)
    check('invalid audit scheme blocked',request('lighthouse',{'url':'file:///etc/passwd'},server.token)[0]==400)
    check('invalid language blocked',request('analyze',{'language':'python'},server.token)[0]==400)
    try:
        import tree_sitter,tree_sitter_html,tree_sitter_css,tree_sitter_javascript,tree_sitter_json
    except ImportError:print('SKIP real Tree-sitter grammars not installed')
    else:
        for lang,src in [('HTML','<main>😀</main>'),('CSS','body { color: red; }'),('JS','const x = "😀";'),('JSON','{"x":true}')]:
            r=b.analyze(src,lang);check('Tree-sitter '+lang,r['engine']=='Tree-sitter' and not r['errors'] and all(t['end']<=len(src.encode('utf-16-le'))//2 for t in r['tokens']))
        check('Tree-sitter syntax error',bool(b.analyze('{','JSON')['errors']))
    if shutil.which('prettier'):check('real Prettier',b.dispatch('format',{'source':'const x=1','language':'JS'})['text'].strip()=='const x = 1;')
    else:print('SKIP Prettier not installed')
    if (p.parent/'node_modules'/'emmet').exists():check('real Emmet','<li' in b.dispatch('emmet',{'source':'ul>li*2'})['text'])
    else:print('SKIP Emmet not installed')
    print(f'{count}/{count} bridge checks passed')
finally:server.shutdown();server.server_close()
