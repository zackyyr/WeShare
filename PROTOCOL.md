<!-- Canonical copy lives in docs/03-protocol.md; this file mirrors it. Implementation notes below the spec. -->
# Wire Protocol

This is the normative spec for client↔server communication. Implement
exactly this (or, if the coding agent deviates, it must update this file
to match reality — the doc and the code must never drift apart).

## Transport framing

One persistent TCP connection per client session. Over that connection,
two kinds of payloads flow:

1. **Control messages** — small JSON objects, each framed with a 4-byte
   big-endian length prefix (`int`) followed by that many UTF-8 bytes of
   JSON. This avoids needing delimiter-escaping and makes reading
   trivial: read 4 bytes → length → read exactly that many bytes → parse
   JSON.
2. **Raw file bytes** — for file transfer, after the server sends a
   `FILE_START` control message announcing the byte count that will
   follow, the next N bytes on the stream are the *raw file content*,
   with no additional framing or encoding. The client reads exactly N
   bytes and writes them to disk. This keeps large-file transfer at
   zero encoding overhead and lets both sides use simple buffered
   stream copy loops.

Every control message is a JSON object with a `"type"` field (string,
matches one of the command names below) plus type-specific fields.

Use UTF-8 throughout. Use `DataInputStream`/`DataOutputStream` wrapping
buffered socket streams for convenient length-prefixed reads/writes
(`writeInt`/`readInt` already do 4-byte big-endian).

## Session lifecycle

```
Client                                   Server
  │──── AUTH { code } ────────────────────▶│
  │                                          │ validate code
  │◀─── AUTH_OK { groupName, packageName }  │   (or AUTH_FAIL)
  │        or AUTH_FAIL { reason }          │
  │                                          │
  │──── LIST ───────────────────────────────▶│
  │◀─── FILE_LIST { files: [...] } ─────────│
  │                                          │
  │──── DOWNLOAD { fileId, offset } ────────▶│
  │                                          │ validate fileId belongs to
  │                                          │ this session's package;
  │                                          │ validate offset against
  │                                          │ actual file size/checksum
  │◀─── FILE_START { fileId, totalSize,     │
  │       offset, checksum } ◀──────────────│
  │◀═══ <raw bytes, (totalSize - offset)    │  (raw stream, not JSON)
  │       bytes long> ═══════════════════◀──│
  │◀─── FILE_END { fileId, checksum } ──────│
  │                                          │
  │   (client may send DOWNLOAD again       │
  │    for another file, or LIST again,     │
  │    or just close the socket)            │
  │──── CLOSE ──────────────────────────────▶│  (optional graceful close)
  └──────────────────────────────────────────┘
```

The server only accepts `LIST` / `DOWNLOAD` after a successful `AUTH` on
that connection. If a client sends any command before `AUTH_OK`, the
server responds `ERROR { reason: "not authenticated" }` and may close
the connection.

## Message types

### Client → Server

**AUTH**
```json
{ "type": "AUTH", "code": "K3-7XQ2" }
```

**LIST** (no body needed beyond type)
```json
{ "type": "LIST" }
```

**DOWNLOAD**
```json
{ "type": "DOWNLOAD", "fileId": "f_1a2b3c", "offset": 4194304 }
```
- `offset` is the number of bytes the client already has on disk for
  this file (0 for a fresh download). This is how resume is requested —
  there is no separate "RESUME" command; resume is just `DOWNLOAD` with
  a non-zero offset.
- Client must send the **actual size of its local `.part` file** as
  `offset`, read fresh from the filesystem at request time (FR7.2) —
  never a cached in-memory counter.

**CLOSE** (optional, graceful)
```json
{ "type": "CLOSE" }
```

### Server → Client

**AUTH_OK**
```json
{
  "type": "AUTH_OK",
  "groupName": "Kelompok 3",
  "packageName": "Modul 5 + Dataset",
  "hasPackage": true
}
```
If the group has no package assigned yet, `hasPackage` is `false` and
`packageName` is `null`; client shows an empty-state, not an error.

**AUTH_FAIL**
```json
{ "type": "AUTH_FAIL", "reason": "Invalid access code" }
```
Connection may remain open to allow retry with a different code, or the
server may close it — client must handle either (attempt re-send of
`AUTH`; if the socket is closed, reconnect first).

**FILE_LIST**
```json
{
  "type": "FILE_LIST",
  "files": [
    { "fileId": "f_1a2b3c", "name": "dataset.csv", "size": 20971520, "checksum": "sha256:...." },
    { "fileId": "f_4d5e6f", "name": "modul5.pdf", "size": 1048576, "checksum": "sha256:...." }
  ]
}
```

**FILE_START**
```json
{
  "type": "FILE_START",
  "fileId": "f_1a2b3c",
  "totalSize": 20971520,
  "offset": 4194304,
  "checksum": "sha256:...."
}
```
Immediately after this message, exactly `(totalSize - offset)` raw bytes
follow on the stream — the remainder of the file starting at `offset`.
`checksum` is the checksum of the **whole file** (not just the remaining
portion) so the client can verify the complete file after reassembly.

**FILE_ERROR** (sent instead of `FILE_START` if the download request is
invalid)
```json
{ "type": "FILE_ERROR", "fileId": "f_1a2b3c", "reason": "FILE_NOT_FOUND" }
```
Reason codes: `FILE_NOT_FOUND` (not in this session's package — also used
to hide existence of files outside scope, per FR3.3), `INVALID_OFFSET`
(offset > current file size on server — shouldn't normally happen, but
guard against it), `SOURCE_CHANGED` (see below — triggers client restart
from zero).

**FILE_END**
```json
{ "type": "FILE_END", "fileId": "f_1a2b3c", "checksum": "sha256:...." }
```
Sent after the raw bytes finish, confirming the transfer completed from
the server's point of view. Client should already be able to verify
independently by checksumming the reassembled file against
`FILE_START.checksum`; `FILE_END.checksum` is a cheap double-check /
explicit "done" signal so the client knows the byte stream for this file
is finished and it's safe to read the next control message.

**ERROR** (generic, e.g. sent for commands before auth)
```json
{ "type": "ERROR", "reason": "Not authenticated" }
```

## Resume-specific behavior (FR7)

1. Client always derives `offset` for a `DOWNLOAD` request from the real
   on-disk size of its `<file>.part` file (or `0` if no partial file
   exists).
2. Server, on receiving `DOWNLOAD`, must:
   a. Resolve `fileId` against the authenticated session's assigned
      package only (FR3.3) — unknown/out-of-scope `fileId` → `FILE_ERROR
      FILE_NOT_FOUND`, same error whether the file doesn't exist at all
      or just isn't in this group's package (don't leak which).
   b. Compare the **current** server-side file's checksum against the
      checksum the client remembers for this file, if the client sends
      one (optional `expectedChecksum` field on `DOWNLOAD` — recommended
      so the server can detect FR7.6 without extra round-trips).
      - If mismatched → `FILE_ERROR SOURCE_CHANGED`. Client must then
        discard its local `.part` file and re-issue `DOWNLOAD` with
        `offset: 0`.
   c. Validate `0 <= offset <= totalSize`. If `offset == totalSize`, the
      file is already fully downloaded — server may respond `FILE_START`
      with `totalSize - offset == 0` bytes following (i.e. just the
      `FILE_START`/`FILE_END` pair with no bytes), letting the client
      treat this as "already complete."
      If `offset > totalSize` → `FILE_ERROR INVALID_OFFSET`.
   d. Open the file (`RandomAccessFile` in `"r"` mode or
      `FileChannel`), seek/position to `offset`, then stream the
      remaining bytes using a buffered copy loop
      (`FileChannel.transferTo` to the socket's channel, or a manual
      `byte[8192]`-or-larger buffer with a read/write loop — either is
      fine; the manual loop is more obviously "Stream I/O" for the
      rubric if that framing matters to the grader).
3. Client appends the incoming bytes to the existing `.part` file
   (open in append mode, or seek to `offset` before writing — either
   works since offset == current file length) rather than overwriting
   it from scratch.
4. On `FILE_END`, client renames `<file>.part` → `<file>` and verifies
   the full-file checksum against `FILE_START.checksum` before marking
   the download UI state "Complete." If checksum fails, client keeps the
   `.part` file (does not delete evidence) and surfaces an error asking
   the user to retry — do not silently accept a corrupted file.

## Error handling / disconnect semantics

- If the TCP connection drops at any point (mid `FILE_START`...bytes
  stream, mid control-message read), both sides should treat it as an
  ordinary `IOException` → close their side of the socket → (client)
  surface "Connection lost" in the UI and leave the `.part` file exactly
  as far as it got; (server) clean up that `ClientSession`'s resources,
  log it, notify the admin dashboard listener that the client
  disconnected. No special "abort" message is needed — a mid-stream
  disconnect *is* the abort signal.
- The server must not crash or affect other sessions when one
  `ClientSession` throws — wrap each session's main loop in a try/catch
  that logs and cleans up, never lets an exception propagate to the
  executor in a way that kills other tasks.

## Access code format

- Generated by the server/admin app, not user-chosen.
- Recommended: 8 characters, uppercase alphanumeric, excluding visually
  ambiguous characters (`0/O`, `1/I/L`), e.g. generated from the alphabet
  `ABCDEFGHJKMNPQRSTUVWXYZ23456789`. Example: `K3X7QPMN`.
- Uniqueness enforced at generation time (regenerate on collision,
  astronomically rare at lab-session scale but check anyway).

---

## Implementation notes (as built)

- `AUTH` code is normalised server-side (trim, strip spaces/dashes, upper-case).
- Server answers `LIST` with extra fields `hasPackage` and `packageName` besides `files`.
- After 8 failed `AUTH` attempts on one connection the server closes it.
- Commands before `AUTH_OK` get `ERROR "Not authenticated"` and the connection is closed.
- Every `LIST`/`DOWNLOAD` re-validates the session against live config: if the group's code was
  regenerated or the group deleted, the next request gets `ERROR "Access code is no longer valid"`
  and the connection is closed (FR1.3).
- `DOWNLOAD.expectedChecksum` is sent by the client; the server also re-fingerprints the stored file
  (size + mtime) before serving and rehashes if it changed behind its back (FR7.6).
- Client: one persistent "presence" connection (AUTH + LIST) while signed in; every download opens its
  own connection, so files transfer concurrently and a dropped connection just means "connect again".
- Client sidecar `<name>.part.meta` records which remote checksum a `.part` belongs to; it is never
  used as the resume offset (that is always the `.part` file's size on disk).
