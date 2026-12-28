# Debug log

`app/src/main/java/de/wg/debuglog/DebugLog.kt` and its test are copies of the template in Metron (guide there: `docs/development/debug-log-template.md`). Change nothing in them; a fault is fixed in Metron and copied again.

Cadmus's side is `cadmus/CadmusLog.kt` (what is measured) and `cadmus/DebugLogSettings.kt` (the rows in Help and about). The files are in `noBackupFilesDir/debuglog`, so no backup has them.

| Event | Fields | When |
| --- | --- | --- |
| `app.start`, `service.create` | `dur_ms` | process and service come up |
| `service.destroy` | | service ends |
| `keyboard.show` | `dur_ms` from `showWindow`, with building the views, until the next frame | each time the hidden keyboard comes up |
| `speed.chars`, `speed.suggestions` | `count`, `p50_ms`, `p95_ms`, `max_ms` | keyboard goes |
| `main.io` | `name` of the access, the same figures | keyboard goes; database of the clipboard, file of blocked words, emoji files, loading a layout |
| `touch.dropped` | `name`, `count` | keyboard goes; the noise filter |
| `view.changes` | `view`, `count` | keyboard goes |
| `memory.used` | `pss_kb`, `java_kb`, `native_kb` | keyboard goes, at most hourly |
| `setting.changed` | `setting` | a setting known to `Settings` changes |
| `app.warning`, `app.error` | the tag, the stack without its message | every `Log.w` and `Log.e` |
| `run.previous_exit`, `crash` | from the template | next start, or the crash |

Rules for a new line:

- Only figures and names from the code. A field name goes into `CadmusLog.FIELDS`, and must not contain `key` or `token`: the template blanks such a field.
- Redaction has no switch here, unlike in the template: it would let error messages in, and they can hold typed words.
- `CadmusLogTest` sends invented secrets through the real ways; extend it with each new way.
