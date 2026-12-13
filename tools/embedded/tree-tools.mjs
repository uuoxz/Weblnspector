import {Parser, Language} from 'web-tree-sitter';
import core from 'web-tree-sitter/tree-sitter.wasm';
import html from '@cursorless/tree-sitter-wasms/out/tree-sitter-html.wasm';
import css from '@cursorless/tree-sitter-wasms/out/tree-sitter-css.wasm';
import javascript from '@cursorless/tree-sitter-wasms/out/tree-sitter-javascript.wasm';
import typescript from '@cursorless/tree-sitter-wasms/out/tree-sitter-typescript.wasm';
import json from '@cursorless/tree-sitter-wasms/out/tree-sitter-json.wasm';
import tsx from '@cursorless/tree-sitter-wasms/out/tree-sitter-tsx.wasm';
import python from '@cursorless/tree-sitter-wasms/out/tree-sitter-python.wasm';
import java from '@cursorless/tree-sitter-wasms/out/tree-sitter-java.wasm';
import kotlin from '@cursorless/tree-sitter-wasms/out/tree-sitter-kotlin.wasm';
import rust from '@cursorless/tree-sitter-wasms/out/tree-sitter-rust.wasm';
import go from '@cursorless/tree-sitter-wasms/out/tree-sitter-go.wasm';
import yaml from '@cursorless/tree-sitter-wasms/out/tree-sitter-yaml.wasm';
import xml from '@cursorless/tree-sitter-wasms/out/tree-sitter-xml.wasm';
import markdown from '@cursorless/tree-sitter-wasms/out/tree-sitter-markdown.wasm';

const grammars={HTML:html,CSS:css,JS:javascript,JAVASCRIPT:javascript,TS:typescript,TYPESCRIPT:typescript,JSON:json,TSX:tsx,PYTHON:python,JAVA:java,KOTLIN:kotlin,RUST:rust,GO:go,YAML:yaml,XML:xml,MARKDOWN:markdown,MD:markdown};
let init;const sessions=new Map();
async function language(id){await (init??=Parser.init({wasmBinary:core}));const key=String(id||'').toUpperCase();if(!Object.hasOwn(grammars,key))throw Error('Unsupported Tree-sitter grammar: '+key);return Language.load(grammars[key]);}
function point(source,index){index=Math.max(0,Math.min(source.length,index));const before=source.slice(0,index),line=before.split('\n').length-1;return {row:line,column:index-(before.lastIndexOf('\n')+1)};}
function diffEdit(oldText,newText){let start=0;const max=Math.min(oldText.length,newText.length);while(start<max&&oldText.charCodeAt(start)===newText.charCodeAt(start))start++;let oldEnd=oldText.length,newEnd=newText.length;while(oldEnd>start&&newEnd>start&&oldText.charCodeAt(oldEnd-1)===newText.charCodeAt(newEnd-1)){oldEnd--;newEnd--;}return {startIndex:start,oldEndIndex:oldEnd,newEndIndex:newEnd,startPosition:point(oldText,start),oldEndPosition:point(oldText,oldEnd),newEndPosition:point(newText,newEnd)};}
function summarize(tree,source){const tokens=[],errors=[],folds=[],symbols=new Set(),outline=[],stack=[tree.rootNode];let count=0;
 while(stack.length){const n=stack.pop(),start=n.startIndex,end=n.endIndex,t=n.type;if(++count>300000)throw Error('Syntax tree node limit');if(start<0||end>source.length||start>end)throw Error('Invalid UTF-16 offset');
  if((n.isError||n.isMissing)&&errors.length<500)errors.push({start,end,message:(n.isMissing?'Missing ':'Syntax error: ')+t,line:n.startPosition.row+1,column:n.startPosition.column+1});
  if(n.isNamed&&n.endPosition.row>n.startPosition.row&&/block|body|object|array|element|rule|class|function|comment|section|document|pair/.test(t)&&folds.length<3000)folds.push({start,end,startLine:n.startPosition.row,endLine:n.endPosition.row,label:t});
  if(['identifier','property_identifier','tag_name','class_name','id_name','property_name','function_name','type_identifier','heading_content'].includes(t)&&symbols.size<3000){const text=source.slice(start,Math.min(end,start+200));symbols.add(text);if(outline.length<2000)outline.push({name:text,type:t,start,end,line:n.startPosition.row+1});}
  const kind=t.includes('comment')?'comment':['string','string_fragment','attribute_value','quoted_attribute_value','template_string','text'].includes(t)?'string':['number','integer','float_value'].includes(t)?'number':['identifier','property_identifier','tag_name','property_name','type_identifier'].includes(t)?'symbol':!n.isNamed&&/^[a-z][a-z0-9_-]*$/i.test(t)?'keyword':null;
  if(kind&&end>start&&tokens.length<60000)tokens.push({start,end,kind,type:t});if(kind!=='string'&&kind!=='comment'){const children=n.children;for(let i=children.length-1;i>=0;i--)stack.push(children[i]);}
 }
 return {engine:'Tree-sitter WASM',tokens,errors,folds,symbols:[...symbols].sort(),outline,nodeCount:count};}
export async function analyze(p){const source=p.source;if(typeof source!=='string'||source.length>2000000)throw Error('Source limit');const lang=await language(p.language);const parser=new Parser();let tree;try{parser.setLanguage(lang);tree=parser.parse(source);if(!tree)throw Error('Parse cancelled');return summarize(tree,source);}finally{tree?.delete();parser.delete();}}
export async function update(p){const id=String(p.id||'');if(!/^[A-Za-z0-9._-]{1,100}$/.test(id))throw Error('Invalid session id');const source=p.source;if(typeof source!=='string'||source.length>2000000)throw Error('Source limit');const key=String(p.language||'').toUpperCase();let s=sessions.get(id);if(!s||s.language!==key){if(s){s.tree.delete();s.parser.delete();sessions.delete(id);}const parser=new Parser();parser.setLanguage(await language(key));s={parser,tree:null,source:'',language:key};sessions.set(id,s);}let old=s.tree;if(old){old.edit(diffEdit(s.source,source));}const next=s.parser.parse(source,old||undefined);if(!next)throw Error('Parse cancelled');old?.delete();s.tree=next;s.source=source;return {...summarize(next,source),incremental:!!old,session:id};}
export function close(p){const id=String(p.id||'');const s=sessions.get(id);if(s){s.tree?.delete();s.parser.delete();sessions.delete(id);}return {closed:!!s};}
export function closeAll(){for(const s of sessions.values()){s.tree?.delete();s.parser.delete();}sessions.clear();return {closed:true};}
