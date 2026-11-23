# Architecture

## Tech stack

- **Language**: Java 21 (LTS). Take advantage of modern Java where it
  helps: records for immutable models, virtual threads
  (`Executors.newVirtualThreadPerTaskExecutor()`) as a option for the
  server's per-connection concurrency model (plain fixed/cached thread
  pool `ExecutorService` is also acceptable and arguably more "textbook"
  for a networking-course rubric that explicitly asks for
  multithreading — pick one and document the choice in the server-core
  README).
- **Build**: Maven, multi-module reactor.
- **UI**: JavaFX (desktop), styled with custom CSS — not default Modena
  look. FXML or pure-Java scene construction both acceptable; keep
  styling centralized in shared `.css` files.
- **JSON**: a small library (Gson or Jackson) for protocol metadata
  messages and on-disk config, pulled in via Maven (Maven Central is
  reachable during build).
- **Transport**: raw TCP via `java.net.ServerSocket` / `java.net.Socket`,
  `InputStream`/`OutputStream` (buffered). No HTTP framework — the
  assignment specifically wants raw socket + stream I/O work shown.

## Module layout

```
weshare/                        (Maven reactor root)
├── pom.xml                     (parent POM: shared deps/versions, modules list)
├── docs/                       (this folder)
├── PROTOCOL.md                 (generated during implementation — exact wire format, see 03-protocol.md)
├── README.md                   (generated during implementation — build/run guide)
│
├── weshare-common/             (shared library, no main UI/network loop)
│   └── model/                  Group, FileBundle (package), FileEntry, AccessCode
│   └── protocol/               message types, command enum, (de)serialization helpers
│   └── util/                   checksum helpers, human-readable size/speed formatting
│
├── weshare-server-core/        (server engine, embeddable + has its own main() for headless run)
│   └── WeShareServer           start(port)/stop(), owns ServerSocket + executor
│   └── ClientSession           per-connection handler (one per thread/virtual thread)
│   └── Repository              loads/saves data/config.json, manages storage/ files
│   └── events/                 listener interface for admin UI to observe connections/transfers
│
├── weshare-admin-app/          (JavaFX app — Asisten)
│   └── embeds weshare-server-core, adds management screens + live dashboard
│
└── weshare-client-app/         (JavaFX app — Mahasiswa)
    └── pure client: connect screen, file list, download manager with resume
```

Dependency direction: `admin-app` and `client-app` both depend on
`common`. `admin-app` additionally depends on `server-core`. `client-app`
does **not** depend on `server-core` — it only knows the wire protocol
(via `common`) and talks to the server purely over a `Socket`. This keeps
the client honest as a real network client rather than cheating via
shared in-process objects.

## Runtime topology

```
┌─────────────────────────────┐          ┌─────────────────────────────┐
│   Asisten's machine          │          │  Student's laptop            │
│                               │          │                               │
│  weshare-admin-app (JavaFX)  │          │  weshare-client-app (JavaFX) │
│   ├─ management UI            │          │   ├─ connect screen           │
│   └─ embeds WeShareServer ────┼─ TCP ───▶│   ├─ file list                │
│        (ServerSocket:PORT)   │  socket  │   └─ download manager/resume  │
│                               │          │                               │
│  data/config.json            │          │  ~/WeShareDownloads/*.part    │
│  data/storage/<pkg>/<files>  │          │  (partial + completed files)  │
└─────────────────────────────┘          └─────────────────────────────┘
```

One Asisten machine runs the admin app, which starts the embedded server
on a chosen port (default e.g. `5050`) and shows its LAN IP:port. Each
student runs the client app on their own laptop, types in that IP:port
plus their group's code, and downloads.

## Server concurrency model

- `WeShareServer.start(port)` opens a `ServerSocket` and runs an accept
  loop on a dedicated thread.
- Each accepted `Socket` is handed to an `ExecutorService`
  (`Executors.newVirtualThreadPerTaskExecutor()` recommended on Java 21 —
  cheap enough to not need a bounded pool, naturally gives "one thread
  (-equivalent) per client" semantics that map cleanly onto the
  assignment's multithreading requirement) which runs a `ClientSession`.
- `ClientSession` owns the socket's streams for the life of the
  connection: read one request, handle it (auth / list / download chunk),
  write one response, loop until the client disconnects or an
  unrecoverable error occurs.
- File streaming during a download must use a bounded buffer
  (e.g. 64 KB `byte[]`) and loop `read`/`write` calls — never load a whole
  file into memory. This matters both for correctness on large datasets
  and because the rubric explicitly calls out Stream I/O usage.
- Each `ClientSession` must be independent — no shared mutable state
  between sessions except through the `Repository`, which must be
  thread-safe (synchronize around config reads/writes; file streaming
  itself needs no locking since each session opens its own
  `RandomAccessFile`/`FileInputStream` handle on the target file).

## Server-core → Admin-app event hookup

`WeShareServer` exposes a listener interface (e.g. `ServerEventListener`)
with callbacks like `onClientConnected(sessionId, remoteAddr)`,
`onAuthenticated(sessionId, groupId)`, `onDownloadProgress(sessionId,
fileId, bytesSent, totalBytes)`, `onDownloadComplete(...)`,
`onClientDisconnected(sessionId)`. The admin app registers a listener and
marshals these callbacks onto the JavaFX Application Thread
(`Platform.runLater`) to update the dashboard. This is how FR8 (live
monitoring) gets implemented without the admin UI reaching into socket
internals directly.

## Persistence layout on disk (server/admin side)

```
<admin app working dir>/data/
├── config.json              groups, codes, packages, assignments (see 04-data-model.md)
└── storage/
    └── <packageId>/
        └── <original-or-sanitized-filename>
```

## Client-side local state

```
<user-chosen download folder>/
├── <filename>                completed file
└── <filename>.part           in-progress/partial download (renamed to final name on completion)
```

A small client-local manifest (e.g. `.weshare-downloads.json` in the
download folder) can track, per file, which server/package it came from
and its expected total size — useful so the client can detect and offer
"resume" for a `.part` file even after the app was fully closed and
relaunched (FR7.5b). At minimum this is optional convenience; the offset
itself must always be derived from the actual `.part` file's size on
disk (FR7.2), never trusted purely from the manifest, in case the file
was tampered with/truncated externally.
