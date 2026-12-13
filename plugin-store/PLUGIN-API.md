# WebInspector plugin API — isolated scripts

Isolated Plugin Studio runs a reviewed JavaScript file in a separate Android service. Source limit 32,000 characters, input limit 40,000 characters. Scripts have `input` (string), `print(...)`, and `console.log/warn/error`. No Java, network, filesystem or shell bridge. No automatic permission to run after installation/update. A timeout bounds execution. Avoid including credentials in inputs or reports.

```js
var rows = input.split('\n').filter(function (line) { return line.trim(); });
print(JSON.stringify({lines: rows.length}));
```

## Native forms
Return a JSON string as the final expression without additional output. The form must have `webinspectorForm: 1`, a title (up to 100 chars), optional message (up to 2000 chars), up to six fields, and one to four buttons. IDs must be unique within each list and match `[A-Za-z][A-Za-z0-9_-]{0,31}`. A button re-runs the reviewed script with input containing `event`, `id`, and `fields`. Total form output up to 4000 chars.

```js
var event;
try { event = JSON.parse(input); } catch (e) { event = {}; }
if (event && event.event === 'action') {
  JSON.stringify({webinspectorForm:1,title:'Result',message:String(event.fields.text || '').toUpperCase(),buttons:[{id:'again',label:'Again'}]});
} else {
  JSON.stringify({webinspectorForm:1,title:'Uppercase',fields:[{id:'text',label:'Text',value:''}],buttons:[{id:'convert',label:'Convert'}]});
}
```

Trusted Plugin Studio is a separate execution mode with explicit grants; it exposes HTTP.get, HTML.parse(...).querySelectorAll, Files.writeJSON/read, and UI.notify. Those functions are not available in the isolated store runner. Prefer the isolated mode for third-party plugins.

## Distribution and rollback
Use the existing index generator and GitHub Pages workflow in this project. Each catalogue entry has a source URL pinned to a revision and a SHA-256 digest. Hashes verify content consistency, not publisher identity. Check and review the full source before installation. Updates save one previous version for review and rollback (32 KB limit), never run automatically, and invalidate scheduled job approval. Backups can preserve retained versions. The catalogue is not deployed by the source archive alone.
