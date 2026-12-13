/* Small CDP transport implementing the Page/Session interface consumed by Lighthouse. */
'use strict';
const wiLh={next:0,pending:new Map(),sessions:new Map(),out:[],state:'idle',status:'',report:null,html:'',error:null};
class WiSession{
 constructor(id){this.sid=id;this.events=new Map();wiLh.sessions.set(id,this);}
 id(){return this.sid||'root';}
 on(name,fn){if(!this.events.has(name))this.events.set(name,new Set());this.events.get(name).add(fn);return this;}
 off(name,fn){this.events.get(name)?.delete(fn);return this;}
 emit(name,...args){for(const fn of [...(this.events.get(name)||[])])fn(...args);}
 send(method,params={}){const id=++wiLh.next;return new Promise((resolve,reject)=>{wiLh.pending.set(id,{resolve,reject,method});const msg={id,method,params};if(this.sid)msg.sessionId=this.sid;wiLh.out.push(msg);});}
 async detach(){if(this.sid)await wiLh.sessions.get('').send('Target.detachFromTarget',{sessionId:this.sid});}
}
const wiRoot=new WiSession('');
function wiLhReceive(raw){const m=JSON.parse(raw);if(m.id!==undefined){const p=wiLh.pending.get(m.id);if(!p)return;wiLh.pending.delete(m.id);if(m.error)p.reject(new Error(m.error.message||JSON.stringify(m.error)));else if(p.method==='Page.navigate'&&m.result?.errorText)p.reject(new Error('Chromium navigation failed: '+m.result.errorText));else p.resolve(m.result||{});return;}
 const s=wiLh.sessions.get(m.sessionId||'');if(!s)return;
 if(m.method==='Target.attachedToTarget'){const child=wiLh.sessions.get(m.params.sessionId)||new WiSession(m.params.sessionId);s.emit('sessionattached',child);}
 s.emit(m.method,m.params||{});s.emit('*',m.method,m.params||{});
 if(m.method==='Target.detachedFromTarget')wiLh.sessions.delete(m.params.sessionId);
}
function wiLhDrain(){return JSON.stringify(wiLh.out.splice(0));}
function wiLhState(){return JSON.stringify({state:wiLh.state,status:wiLh.status,error:wiLh.error});}
function wiLhReport(){return JSON.stringify(wiLh.report);}
function wiLhHtml(){return wiLh.html||'';}
function wiLhTakeResult(result){
 if(!result?.lhr?.lighthouseVersion)throw Error('No official report returned');
 wiLh.report=result.lhr;
 const r=result.report;
 wiLh.html=typeof r==='string'&&r.trimStart().startsWith('<!')?r:Array.isArray(r)?(r.find(x=>typeof x==='string'&&x.trimStart().startsWith('<!'))||''):'';
}
async function wiLhStart(options){if(wiLh.state!=='idle')throw Error('Already started');wiLh.state='running';try{
 if(typeof navigation!=='function'||typeof createConfig!=='function')throw Error('Official Lighthouse engine missing');
 listenForStatus((...args)=>{wiLh.status=args.flat().map(String).join(' ').slice(0,1000);});
 const page={target:()=>({createCDPSession:async()=>wiRoot}),url:async()=>{const r=await wiRoot.send('Page.getFrameTree');return r.frameTree.frame.url;}};
 const categories=options.categories||['performance','accessibility','best-practices','seo'];
 const config=createConfig(categories,options.formFactor||'mobile');
 // Do not wipe the selected user's site storage. The browser tab is navigated for the audit.
 config.settings.disableStorageReset=true;config.settings.locale='en-US';
 if(options.mode==='snapshot')config.settings.onlyCategories=categories.filter(x=>x!=='performance');
 if(options.mode==='timespan'){config.settings.onlyCategories=['performance','best-practices'];const span=await startTimespan(page,{config,flags:{formFactor:options.formFactor||'mobile',logLevel:'error'}});wiLh.state='recording';await new Promise(resolve=>{wiLh.stopSpan=resolve;});wiLh.state='running';const result=await span.endTimespan();wiLhTakeResult(result);wiLh.state='done';return;}
 const result=options.mode==='snapshot'?await snapshot(page,{config}):await navigation(page,options.url,{config,flags:{formFactor:options.formFactor||'mobile',logLevel:'error'}});
 wiLhTakeResult(result);wiLh.state='done';
 }catch(e){wiLh.error=String(e?.stack||e);wiLh.state='error';}}

function wiLhStop(){if(wiLh.state==='recording')wiLh.stopSpan?.();}
