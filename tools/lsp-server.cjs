// Opt-in stdio LSP 3.x adapter for the existing virtual TypeScript workspace.
// No filesystem workspace scanning, arbitrary subprocesses or package imports.
const {spawnSync}=require('node:child_process');
const path=require('node:path');
const files=new Map(); let pending=Buffer.alloc(0), initialized=false, shutting=false;
const max=8*1024*1024;
function send(message){const b=Buffer.from(JSON.stringify({jsonrpc:'2.0',...message}));process.stdout.write(`Content-Length: ${b.length}\r\n\r\n`);process.stdout.write(b);}
function fail(id,code,message){send({id,error:{code,message}})}
function name(uri){const u=new URL(uri);if(u.protocol!=='file:'||u.host||u.search||u.hash)throw Error('Only explicit file URIs');const n=decodeURIComponent(u.pathname.split('/').pop());if(!/^[A-Za-z0-9][A-Za-z0-9._-]{0,99}\.(ts|js|tsx|jsx|json)$/i.test(n)||n.includes('..'))throw Error('Invalid virtual name');return n;}
function offset(text,p){if(!Number.isInteger(p?.line)||!Number.isInteger(p?.character)||p.line<0||p.character<0)throw Error('Invalid position');let s=0;for(let i=0;i<p.line;i++){s=text.indexOf('\n',s)+1;if(!s)throw Error('Line out of range');}let end=text.indexOf('\n',s);if(end<0)end=text.length;if(p.character>end-s)throw Error('Character out of range');return s+p.character;}
function pos(text,n){n=Math.max(0,Math.min(n,text.length));const before=text.slice(0,n), line=before.split('\n').length-1;return {line,character:n-(before.lastIndexOf('\n')+1)};}
function range(text,start,end){return {start:pos(text,start),end:pos(text,end)}}
function set(uri,text,version){const n=name(uri);if(typeof text!=='string'||text.length>200000)throw Error('Invalid file size');if([...files.entries()].some(([u,f])=>u!==uri&&f.name===n))throw Error('Duplicate virtual filename');const total=[...files.entries()].filter(([u])=>u!==uri).reduce((a,[,f])=>a+f.text.length,0)+text.length;if(total>1000000||(!files.has(uri)&&files.size>=32))throw Error('Workspace limit');files.set(uri,{name:n,text,version});}
function analyze(uri,cursor){const f=files.get(uri);if(!f)throw Error('Document is not open');if(!/\.(ts|js|tsx|jsx)$/i.test(f.name))throw Error('JS/TS only');const workspace=Object.fromEntries([...files.values()].map(x=>[x.name,x.text]));const r=spawnSync(process.execPath,[path.join(__dirname,'ts-language.cjs')],{input:JSON.stringify({source:f.text,cursor,language:/\.tsx?$/i.test(f.name)?'TS':'JS',active:f.name,files:workspace}),encoding:'utf8',timeout:15000,maxBuffer:4*1024*1024});if(r.status!==0)throw Error('TypeScript analysis failed');return JSON.parse(r.stdout);}
function diagnostics(uri){const f=files.get(uri);if(!f||!/\.(ts|js|tsx|jsx)$/i.test(f.name))return;const r=analyze(uri,0);send({method:'textDocument/publishDiagnostics',params:{uri,diagnostics:r.diagnostics.map(d=>({range:range(f.text,d.start,d.end),severity:1,code:d.code,source:'typescript',message:d.message}))}});}
function location(x){const pair=[...files.entries()].find(([,f])=>f.name===x.file);return pair?{uri:pair[0],range:range(pair[1].text,x.start,x.end)}:null;}
function receive(m){const id=m.id,p=m.params??{};try{switch(m.method){
case 'initialize':initialized=true;send({id,result:{capabilities:{positionEncoding:'utf-16',textDocumentSync:{openClose:true,change:2},completionProvider:{triggerCharacters:['.']},hoverProvider:true,definitionProvider:true,referencesProvider:true},serverInfo:{name:'WebInspector virtual TypeScript LSP',version:'0.21.0'}}});return;
case 'initialized':return;
case 'shutdown':shutting=true;send({id,result:null});return;
case 'exit':process.exit(shutting?0:1);return;
}
if(!initialized||shutting){if(id!==undefined)fail(id,-32002,'Server not initialized or shutting down');return;}
const uri=p.textDocument?.uri;
switch(m.method){
case 'textDocument/didOpen':set(uri,p.textDocument.text,p.textDocument.version);diagnostics(uri);return;
case 'textDocument/didChange':{const f=files.get(uri), version=p.textDocument.version, changes=p.contentChanges;if(!f||!Array.isArray(changes)||!changes.length||changes.length>1000)throw Error('Invalid document change');if(version!==undefined&&(!Number.isInteger(version)||(Number.isInteger(f.version)&&version<=f.version)))throw Error('Stale document version');let updated=f.text;for(const c of changes){if(typeof c.text!=='string')throw Error('Invalid change text');if(c.range){const a=offset(updated,c.range.start),b=offset(updated,c.range.end);if(a>b||(c.rangeLength!==undefined&&c.rangeLength!==b-a))throw Error('Invalid change range');updated=updated.slice(0,a)+c.text+updated.slice(b);}else updated=c.text;if(updated.length>200000)throw Error('Invalid file size');}set(uri,updated,version);diagnostics(uri);return;}
case 'textDocument/didClose':files.delete(uri);send({method:'textDocument/publishDiagnostics',params:{uri,diagnostics:[]}});return;
case 'textDocument/completion':case 'textDocument/hover':case 'textDocument/definition':case 'textDocument/references':{const f=files.get(uri);if(!f)throw Error('Document is not open');const r=analyze(uri,offset(f.text,p.position));let result;
if(m.method.endsWith('/completion'))result={isIncomplete:true,items:r.entries.map(e=>({label:e.name,detail:e.kind,textEdit:{range:range(f.text,e.start,e.end),newText:e.name}}))};else if(m.method.endsWith('/hover'))result=r.hover?{contents:{kind:'plaintext',value:r.hover.display+'\n'+r.hover.documentation}}:null;else result=(m.method.endsWith('/definition')?r.definitions:r.references).map(location).filter(Boolean);send({id,result});return;}
default:if(id!==undefined)fail(id,-32601,'Method not supported');}}
catch(e){if(id!==undefined)fail(id,-32602,String(e.message).slice(0,500));else if(m.method!=='exit')send({method:'window/logMessage',params:{type:2,message:String(e.message).slice(0,500)}});}}
process.stdin.on('data',chunk=>{pending=Buffer.concat([pending,chunk]);if(pending.length>max+4096)process.exit(2);while(true){const sep=pending.indexOf('\r\n\r\n');if(sep<0){if(pending.length>4096)process.exit(2);return;}const header=pending.subarray(0,sep).toString('ascii');const match=/^Content-Length: (\d+)$/im.exec(header);if(!match||Number(match[1])>max)process.exit(2);const len=Number(match[1]);if(pending.length<sep+4+len)return;const bytes=pending.subarray(sep+4,sep+4+len);pending=pending.subarray(sep+4+len);try{receive(JSON.parse(bytes.toString('utf8')))}catch{fail(null,-32700,'Invalid JSON');}}});
