import json, subprocess, pathlib, os
root=pathlib.Path(__file__).resolve().parents[1]
p=subprocess.Popen(['node',str(root/'tools/lsp-server.cjs')],stdin=subprocess.PIPE,stdout=subprocess.PIPE,stderr=subprocess.PIPE)
count=0
def send(method,params=None,id=None):
 m={'jsonrpc':'2.0','method':method,'params':params or {}}
 if id is not None:m['id']=id
 b=json.dumps(m).encode();p.stdin.write(f'Content-Length: {len(b)}\r\n\r\n'.encode()+b);p.stdin.flush()
def receive():
 h=p.stdout.readline();assert h.startswith(b'Content-Length:'),h
 n=int(h.split(b':')[1]);assert p.stdout.readline()==b'\r\n';return json.loads(p.stdout.read(n))
def check(label,ok):
 global count
 assert ok,label;count+=1;print('PASS',label)
try:
 send('initialize',{},1);check('initialize',receive()['result']['capabilities']['definitionProvider']);send('initialized')
 helper='file:///virtual/helper.ts';main='file:///virtual/main.ts';src="import { obj } from './helper'; const n = obj.alpha;"
 send('textDocument/didOpen',{'textDocument':{'uri':helper,'text':'export const obj={alpha: 1, beta: "x"};'}});check('diagnostic notification',receive()['method']=='textDocument/publishDiagnostics')
 send('textDocument/didOpen',{'textDocument':{'uri':main,'text':src}});check('second document',receive()['params']['uri']==main)
 loc={'textDocument':{'uri':main},'position':{'line':0,'character':src.index('alpha')+2}}
 send('textDocument/definition',loc,2);check('cross-file definition',receive()['result'][0]['uri']==helper)
 send('textDocument/hover',loc,3);check('hover', 'alpha' in receive()['result']['contents']['value'])
 send('textDocument/references',loc,4);check('references',any(x['uri']==helper for x in receive()['result']))
 src="import { obj } from './helper'; obj."
 send('textDocument/didChange',{'textDocument':{'uri':main},'contentChanges':[{'text':src}]});check('full sync',receive()['method']=='textDocument/publishDiagnostics')
 send('textDocument/completion',{'textDocument':{'uri':main},'position':{'line':0,'character':len(src)}},5);check('completion',{'alpha','beta'}<={i['label'] for i in receive()['result']['items']})
 # Incremental edits use UTF-16 positions and are applied in order.
 send('textDocument/didChange',{'textDocument':{'uri':main,'version':2},'contentChanges':[{'range':{'start':{'line':0,'character':len(src)},'end':{'line':0,'character':len(src)}},'text':'al'}]});check('incremental sync',receive()['method']=='textDocument/publishDiagnostics')
 send('textDocument/completion',{'textDocument':{'uri':main},'position':{'line':0,'character':len(src)+2}},7);check('incremental completion', 'alpha' in [i['label'] for i in receive()['result']['items']])
 send('textDocument/didChange',{'textDocument':{'uri':main,'version':1},'contentChanges':[{'text':'broken'}]});check('stale version rejected',receive()['method']=='window/logMessage')
 send('textDocument/didChange',{'textDocument':{'uri':main,'version':3},'contentChanges':[{'range':{'start':{'line':0,'character':999},'end':{'line':0,'character':999}},'text':'x'}]});check('invalid range rejected',receive()['method']=='window/logMessage')
 send('textDocument/didClose',{'textDocument':{'uri':main}});check('close clears diagnostics',receive()['params']['diagnostics']==[])
 send('shutdown',{},6);check('shutdown',receive()['result'] is None);send('exit');check('exit',p.wait(timeout=5)==0)
finally:
 if p.poll() is None:p.kill()
print(f'{count}/{count} LSP checks passed')
