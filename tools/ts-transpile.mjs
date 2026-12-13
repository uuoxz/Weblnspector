import ts from 'typescript';
let source='';for await(const chunk of process.stdin){source+=chunk;if(source.length>32000)throw new Error('Source too large');}
const result=ts.transpileModule(source,{compilerOptions:{target:ts.ScriptTarget.ES2015,module:ts.ModuleKind.None},reportDiagnostics:true});
const errors=(result.diagnostics||[]).filter(x=>x.category===ts.DiagnosticCategory.Error);
if(errors.length){console.error(errors.map(x=>ts.flattenDiagnosticMessageText(x.messageText,'\n')).join('\n'));process.exitCode=1;}else process.stdout.write(result.outputText);
