# Requirements

## Actors

- **Asisten** (lab assistant / admin): runs the server, creates groups,
  generates access codes, assembles file packages, assigns a package to a
  group, monitors active transfers.
- **Mahasiswa** (student / client): enters the server address + their
  group's access code, sees only their assigned package, downloads files,
  can resume an interrupted download.

## Functional requirements

### FR1 — Group & access-code management (Asisten)
- FR1.1 Create a group with a human-readable name (e.g. "Kelompok 3").
- FR1.2 Generate a unique access code per group (system-generated, not
  user-typed, to avoid collisions — e.g. 6–8 character alphanumeric,
  unambiguous charset, no 0/O/1/I confusion).
- FR1.3 Regenerate a group's code (invalidates the old one immediately —
  any client currently using the old code should fail auth on its next
  request, not just new connections).
- FR1.4 Delete a group (its code stops working; package assignment is
  removed).
- FR1.5 View all groups with their code, assigned package, and current
  connection/transfer status at a glance.

### FR2 — Package & file management (Asisten)
- FR2.1 Create a package (named collection of files), e.g. "Modul 5 +
  Dataset".
- FR2.2 Add one or more files to a package via a file picker; files are
  copied into WeShare's own storage (don't rely on the original path
  staying valid).
- FR2.3 Remove a file from a package.
- FR2.4 Delete a package (only if no group is currently assigned to it, or
  warn and cascade-unassign).
- FR2.5 Assign exactly one package to a group (a group has at most one
  active package at a time; a package may be reused across multiple
  groups — e.g. two groups doing the same task).

### FR3 — Authentication & authorization (Server)
- FR3.1 A client connects and must submit an access code before any file
  listing or download is permitted.
- FR3.2 An invalid/unknown code is rejected with a clear error; the
  connection is not given any file metadata.
- FR3.3 A valid code scopes the session to exactly that group's assigned
  package — the client can never see or request files outside it, even by
  guessing a file ID (server must validate that the requested file belongs
  to the authenticated session's package on every request, not just at
  listing time).
- FR3.4 If a group has no package assigned yet, authentication succeeds
  but the file list is empty with a clear "not assigned yet" state.

### FR4 — Concurrency (Server)
- FR4.1 The server must accept and service multiple client connections at
  the same time.
- FR4.2 A slow or stalled client (e.g. large dataset download) must not
  block or measurably slow down other clients' concurrent downloads or
  new connection attempts.
- FR4.3 The server must remain responsive (accepts new connections,
  handles auth) while N downloads are in progress. Target: comfortably
  handle at least 10 concurrent client connections on a single lab
  machine (see `06-test-plan.md` for the concrete load test).

### FR5 — File listing (Client)
- FR5.1 After successful auth, the client requests and displays the list
  of files in its group's package: name, size (human-readable, e.g.
  "245 MB"), and whether a partial download already exists locally.

### FR6 — Download (Client ↔ Server)
- FR6.1 Client requests a specific file by ID.
- FR6.2 Server streams the file's bytes over the same TCP connection using
  stream I/O (`InputStream`/`OutputStream`, buffered).
- FR6.3 Client writes bytes to a local file as they arrive and shows live
  progress: bytes transferred / total bytes, percentage, and transfer
  speed (e.g. "12.4 MB/s").
- FR6.4 On completion, the client verifies the downloaded file's integrity
  (checksum or at minimum exact byte-size match against server-reported
  size) before marking the download "complete."

### FR7 — Resume (Client ↔ Server) — the headline feature
- FR7.1 If a download is interrupted (network drop, app closed, user
  cancels), the partially-downloaded bytes remain on disk as a
  recognizable partial file (not deleted, not corrupted by a failed
  retry).
- FR7.2 On resume (user clicks "Resume", or app detects a partial file for
  a listed file on next launch and offers to resume), the client
  determines the resume offset from **the actual size of the partial file
  on disk** — not from any in-memory counter that could be stale or lost
  across an app restart.
- FR7.3 The client sends the file ID *and* the offset to the server. The
  server seeks to that byte offset in the source file (e.g. via
  `RandomAccessFile.seek()` or `FileChannel.position()`) and streams only
  the remaining bytes — it must not re-send bytes already transferred.
- FR7.4 After resume completes, the resulting file must be byte-identical
  to a fresh, uninterrupted download of the same file (verified by
  checksum — see test plan).
- FR7.5 Resume must survive at least these two interruption modes:
  (a) the network connection drops / is forcibly closed mid-transfer;
  (b) the client application is fully closed and relaunched mid-transfer,
  and the user resumes later in a new session.
- FR7.6 If the source file on the server has changed since the partial
  download started (different size or checksum), the server must detect
  this and tell the client to discard the partial file and restart from
  zero, rather than silently producing a corrupted hybrid file.

### FR8 — Monitoring (Asisten)
- FR8.1 The admin app shows, live, which groups are currently connected
  and what they're downloading (file name, progress).
- FR8.2 The admin app shows the server's listen address/port so the
  Asisten can tell students what to type into their client app (e.g.
  "connect to 192.168.1.42:5000").

## Non-functional requirements

- **NFR1 — Network**: local-network only (LAN/same campus Wi-Fi). No
  requirement for internet-facing deployment, TLS, or NAT traversal. Plain
  TCP is acceptable; this is an academic networking exercise, not a
  security product.
- **NFR2 — Platform**: both apps are JavaFX desktop apps, cross-platform
  (must run on Windows and Linux at minimum — campus lab machines and
  student laptops are a mix). Target Java 21 (LTS, already the toolchain
  available).
- **NFR3 — Persistence**: survives a server restart — groups, codes,
  packages, and file assignments must reload from disk exactly as left.
- **NFR4 — Usability under demo pressure**: this will be presented live to
  a grader. Error states (wrong code, server unreachable, disconnected
  mid-download) must show clear, human-readable messages — never a raw
  stack trace or a silently frozen UI.
- **NFR5 — Visual quality**: UI must look like a deliberately designed
  modern SaaS product (see `05-ui-ux-guidelines.md`). This is treated as a
  real grading/demo criterion by the project owner, not a nice-to-have.
- **NFR6 — No external services required at runtime**: no cloud DB, no
  external API calls needed for the app to function during a demo with no
  internet access. (Maven dependency resolution during *build* can use
  the internet; the *running* app must not need it.)

## Acceptance criteria (summary — see `06-test-plan.md` for full scenarios)

- [ ] Two different groups with two different codes see two different,
      correctly-scoped file lists.
- [ ] A wrong code is rejected with a clear message, no file metadata
      leaked.
- [ ] Two clients can download large files concurrently without one
      stalling the other (measurable: neither download's throughput
      collapses when the other starts).
- [ ] Killing a download mid-transfer and resuming produces a file with a
      checksum identical to an uninterrupted download of the same file.
- [ ] Restarting the client app entirely mid-download and resuming later
      still works (offset read from disk, not memory).
- [ ] Both apps look like a designed product, not default JavaFX chrome.
