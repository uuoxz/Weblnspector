function wiSemantic(p, libs) {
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
const name = '/virtual/'+active; total+=p.source.length-(virtual.get(name)?.length??0);if(total>1000000||(!virtual.has(name)&&virtual.size>=32))throw Error('Workspace limit');virtual.set(name,p.source);
const libDir = '/lib';
function library(f) { return /^\/lib\/lib(?:\.[a-z0-9.-]+)?\.d\.ts$/i.test(f); }
const options = {target:ts.ScriptTarget.ES2022, module:ts.ModuleKind.ESNext, allowJs:true, checkJs:true, noEmit:true, moduleResolution:ts.ModuleResolutionKind.Bundler, resolveJsonModule:true, types:[]};
const read = f => virtual.has(f) ? virtual.get(f) : library(f) ? libs[f.slice(5)] : undefined;
const host = {getScriptFileNames:()=>[...virtual.keys()], getScriptVersion:()=> '0', getScriptSnapshot:f=>{const s=read(f);return s===undefined?undefined:ts.ScriptSnapshot.fromString(s)}, getCurrentDirectory:()=>'/virtual', getCompilationSettings:()=>options, getDefaultLibFileName:o=>'/lib/'+ts.getDefaultLibFileName(o), fileExists:f=>read(f)!==undefined, readFile:read, readDirectory:()=>[], directoryExists:f=>f==='/virtual'||f===libDir, getDirectories:()=>[], useCaseSensitiveFileNames:()=>true};
const service=ts.createLanguageService(host);
try {
 if(p.operation==='format') return service.getFormattingEditsForDocument(name,{indentSize:4,tabSize:4,convertTabsToSpaces:true,newLineCharacter:'\n',insertSpaceAfterCommaDelimiter:true,insertSpaceBeforeAndAfterBinaryOperators:true});
 if(p.operation==='tokens') return service.getEncodedSemanticClassifications(name,{start:0,length:p.source.length},ts.SemanticClassificationFormat.TwentyTwenty).spans;
 if(p.operation==='fixes') return service.getCodeFixesAtPosition(name,p.cursor,p.end,p.codes,{indentSize:4,tabSize:4,newLineCharacter:'\n'},{}).filter(f=>f.changes.every(c=>virtual.has(c.fileName)&&!c.isNewFile));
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
 const renameInfo=service.getRenameInfo(name,p.cursor,{allowRenameOfImportPath:false});
 let rename=null;
 if(renameInfo.canRename){
   const raw=service.findRenameLocations(name,p.cursor,false,false,true)??[];
   // Never silently drop changes outside the virtual project or truncate a rename.
   if(raw.length&&raw.length<=1000&&raw.every(x=>virtual.has(x.fileName))){
     rename={name:renameInfo.displayName,start:renameInfo.triggerSpan.start,end:renameInfo.triggerSpan.start+renameInfo.triggerSpan.length,locations:raw.map(x=>({file:x.fileName.slice('/virtual/'.length),start:x.textSpan.start,end:x.textSpan.start+x.textSpan.length,prefix:x.prefixText??'',suffix:x.suffixText??''}))};
   }
 }
 const help=service.getSignatureHelpItems(name,p.cursor,undefined);
 const signature=help?{signatures:help.items.slice(0,20).map(x=>({label:ts.displayPartsToString(x.prefixDisplayParts)+x.parameters.map(y=>ts.displayPartsToString(y.displayParts)).join(ts.displayPartsToString(x.separatorDisplayParts))+ts.displayPartsToString(x.suffixDisplayParts),documentation:ts.displayPartsToString(x.documentation),parameters:x.parameters.map(y=>({label:ts.displayPartsToString(y.displayParts),documentation:ts.displayPartsToString(y.documentation)}))})),activeSignature:help.selectedItemIndex,activeParameter:help.argumentIndex}:null;
 const kinds={class:5,method:6,property:7,field:8,constructor:9,enum:10,interface:11,function:12,var:13,let:13,const:14,module:2,type:26};let count=0;
 function symbol(x){if(++count>500)return null;const a=x.spans[0];if(!a)return null;const b=x.nameSpan??a;return {name:x.text,kind:kinds[x.kind]??13,start:a.start,end:a.start+a.length,selectionStart:b.start,selectionEnd:b.start+b.length,children:(x.childItems??[]).map(symbol).filter(Boolean)};}
 const symbols=(service.getNavigationTree(name).childItems??[]).map(symbol).filter(Boolean);
 return {engine:'Embedded TypeScript Language Service',files:virtual.size,entries,diagnostics,hover,definitions,references,signature,symbols,rename};
} finally {service.dispose();}

}
function wiTranspile(p){if(typeof p.source!=="string"||p.source.length>32000)throw Error("Source limit");const r=ts.transpileModule(p.source,{compilerOptions:{target:ts.ScriptTarget.ES2015,module:ts.ModuleKind.None},reportDiagnostics:true});const errors=(r.diagnostics||[]).filter(d=>d.category===ts.DiagnosticCategory.Error);if(errors.length)throw Error(errors.map(d=>ts.flattenDiagnosticMessageText(d.messageText,"\n")).join("\n"));return {text:r.outputText};}
