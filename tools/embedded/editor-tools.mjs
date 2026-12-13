import * as prettier from 'prettier/standalone';
import * as babel from 'prettier/plugins/babel';
import * as estree from 'prettier/plugins/estree';
import * as html from 'prettier/plugins/html';
import * as postcss from 'prettier/plugins/postcss';
import * as typescript from 'prettier/plugins/typescript';
import * as markdown from 'prettier/plugins/markdown';
import expand from 'emmet';
export async function format(p){const parsers={HTML:'html',CSS:'css',JS:'babel',TS:'typescript',JSON:'json',SCSS:'scss',MARKDOWN:'markdown',MD:'markdown'};if(typeof p.source!=='string'||p.source.length>2000000||!parsers[p.language])throw Error('Source/language limit');return {text:await prettier.format(p.source,{parser:parsers[p.language],tabWidth:Math.max(1,Math.min(8,Number(p.tabWidth)||2)),useTabs:p.useTabs===true,singleQuote:p.singleQuote===true,plugins:[babel,estree,html,postcss,typescript,markdown]})};}
export function emmet(p){const s=p.source;if(typeof s!=='string'||s.length>250)throw Error('Abbreviation limit');const reps=[...s.matchAll(/\*(\d+)/g)];if(reps.length>3||reps.some(m=>Number(m[1])>30))throw Error('Repeat limit');const text=expand(s,{type:p.language==='CSS'?'stylesheet':'markup',syntax:p.language==='CSS'?'css':'html'});if(text.length>200000)throw Error('Expansion limit');return {text};}
