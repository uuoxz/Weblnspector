// Workspace semantic completion; only explicitly supplied virtual files and TypeScript standard libraries.
const ts = require('typescript');
const fs = require('node:fs');
const path = require('node:path');
const p = JSON.parse(fs.readFileSync(0, 'utf8'));
if (typeof p.source !== 'string' || p.source.length > 200000 || !Number.isInteger(p.cursor) || p.cursor < 0 || p.cursor > p.source.length || !['JS','TS'].includes(p.language)) throw Error('Invalid language-service input');
const valid = n => typeof n === 'string' && /^[A-Za-z0-9][A-Za-z0-9._-]{0,99}\.(?:ts|js|json|tsx|jsx)$/i.test(n) && !n.includes('..');
const active = p.active ?? ('main.' + (p.language === 'TS' ? 'ts' : 'js'));
if (!valid(active)) throw Error('Invalid active filename');
const supplied = p.files ?? {};
if (!supplied || typeof supplied !== 'object' || Array.isArray(supplied) || Object.keys(supplied).length > 32) throw Error('Invalid workspace');
const virtual = new Map(); let total=0;
for (const [n,src] of Object.entries(supplied)) {
 if (!valid(n) || typeof src !== 'string' || src.length>200000) throw Error('Invalid workspace file');
 total+=src.length; if(total>1000000) throw Error('Workspace exceeds 1 million characters');
 virtual.set('/virtual/'+n,src);
}
const name = '/virtual/'+active; virtual.set(name,p.source);
const libDir = path.dirname(ts.getDefaultLibFilePath({target:ts.ScriptTarget.ES2022}));
function library(f) { return path.dirname(f) === libDir && /^lib(?:\.[a-z0-9.-]+)?\.d\.ts$/i.test(path.basename(f)); }
const options = {target:ts.ScriptTarget.ES2022, module:ts.ModuleKind.ESNext, allowJs:true, checkJs:true, noEmit:true, moduleResolution:ts.ModuleResolutionKind.Bundler, resolveJsonModule:true, types:[]};
const read = f => virtual.has(f) ? virtual.get(f) : library(f) ? ts.sys.readFile(f) : undefined;
const host = {getScriptFileNames:()=>[...virtual.keys()], getScriptVersion:()=> '0', getScriptSnapshot:f=>{const s=read(f);return s===undefined?undefined:ts.ScriptSnapshot.fromString(s)}, getCurrentDirectory:()=>'/virtual', getCompilationSettings:()=>options, getDefaultLibFileName:o=>ts.getDefaultLibFilePath(o), fileExists:f=>read(f)!==undefined, readFile:read, readDirectory:()=>[], directoryExists:f=>f==='/virtual'||f===libDir, getDirectories:()=>[], useCaseSensitiveFileNames:()=>true};
const service=ts.createLanguageService(host);
try {
 const result=service.getCompletionsAtPosition(name,p.cursor,{includeCompletionsForModuleExports:false,includeCompletionsWithInsertText:false});
 const diagnostics=[...service.getSyntacticDiagnostics(name),...service.getSemanticDiagnostics(name)].slice(0,150).map(d=>({start:d.start??0,end:(d.start??0)+(d.length??0),code:d.code,message:ts.flattenDiagnosticMessageText(d.messageText,'\n').slice(0,500),line:d.file&&d.start!==undefined?d.file.getLineAndCharacterOfPosition(d.start).line+1:1}));
 const fallback = result?.optionalReplacementSpan;
 const prefix = p.source.slice(0,p.cursor).match(/[\w$]*$/u)?.[0] ?? '';
 const entries=(result?.entries??[]).filter(e=>!e.source&&e.name.startsWith(prefix)).slice(0,80).map(e=>{const s=e.replacementSpan??fallback??{start:p.cursor-prefix.length,length:prefix.length};return {name:e.name,kind:e.kind,start:s.start,end:s.start+s.length};});
 const quick=service.getQuickInfoAtPosition(name,p.cursor);
 const hover=quick?{display:ts.displayPartsToString(quick.displayParts).slice(0,2000),documentation:ts.displayPartsToString(quick.documentation).slice(0,2000)}:null;
 const locations=items=>(items??[]).filter(x=>virtual.has(x.fileName)).slice(0,100).map(x=>{const text=virtual.get(x.fileName);const before=text.slice(0,x.textSpan.start);return {file:x.fileName.slice('/virtual/'.length),start:x.textSpan.start,end:x.textSpan.start+x.textSpan.length,line:before.split('\n').length};});
 const definitions=locations(service.getDefinitionAtPosition(name,p.cursor));
 const references=locations(service.getReferencesAtPosition(name,p.cursor));
 process.stdout.write(JSON.stringify({engine:'TypeScript Language Service',files:virtual.size,entries,diagnostics,hover,definitions,references}));
} finally {service.dispose();}
