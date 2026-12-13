var seen=Object.create(null);var out=[];input.split(/\r?\n/).forEach(function(line){if(line&&!seen[line]){seen[line]=true;out.push(line);}});print(out.join('\n'));
