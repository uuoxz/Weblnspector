import expandAbbreviation from 'emmet';
let input='';for await (const chunk of process.stdin) input+=chunk;
if(input.length>250)throw Error('Abbreviation too long');
// Bound repetitions before invoking the real Emmet engine.
for(const m of input.matchAll(/\*(\d+)/g))if(Number(m[1])>30)throw Error('Repeat limit 30');
if([...input.matchAll(/\*\d+/g)].length>3)throw Error('Too many repeat operators');
const result=expandAbbreviation(input,{type:'markup',syntax:'html'});
if(result.length>200000)throw Error('Expansion too large');process.stdout.write(result);
