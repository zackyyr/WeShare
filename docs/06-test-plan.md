# Test Plan / Definition of Done

A coding agent should not mark this project "done" until every scenario
below has been actually run and verified (not just reasoned about from
reading the code). Where GUI interaction can't be automated/observed
(no display available), prove the underlying logic via a headless
integration test or a plain `main()` test harness that drives the
server-core and a raw `Socket` client directly, per the protocol in
`03-protocol.md`.

## Build

- [ ] `mvn clean package` succeeds from the repo root with zero errors
      across all four modules.

## Scenario 1 — Access code scoping (FR1, FR3)

1. Create two groups, "Kelompok A" and "Kelompok B", each with its own
   generated code.
2. Create two packages with different, non-overlapping files; assign
   Package 1 to Kelompok A, Package 2 to Kelompok B.
3. Connect a client with Kelompok A's code → `LIST` must return exactly
   Package 1's files, never Package 2's.
4. Connect a client with Kelompok B's code → must return exactly Package
   2's files.
5. Connect a client with a made-up/invalid code → `AUTH_FAIL`, and a
   subsequent `LIST` attempt without a successful auth must be rejected
   (`ERROR "not authenticated"`), confirming no file metadata leaks
   through an unauthenticated connection.
6. From an authenticated Kelompok A session, attempt `DOWNLOAD` with a
   `fileId` that belongs to Package 2 (not A's package) → must get
   `FILE_ERROR FILE_NOT_FOUND`, not the file.

**Pass condition**: all five checks behave exactly as specified above.

## Scenario 2 — Concurrency (FR4)

1. Create a package with at least one reasonably large file (suggest
   generating a synthetic ~100–500 MB file for this test so transfer
   time is long enough to measure overlap — don't rely on a tiny file
   where both downloads finish before you can observe concurrency).
2. Assign it (or separate large files) so at least 2 groups can download
   simultaneously.
3. Start N (≥10) concurrent client connections programmatically (a test
   harness spinning up N `Socket` clients against the running
   server-core in the same JVM or a separate process) performing `AUTH`
   → `LIST` → `DOWNLOAD` at roughly the same time.
4. Verify: all N downloads complete successfully, each resulting file
   matches its expected checksum, and no download's throughput
   collapsed to near-zero while another was active (i.e. confirm you
   don't have an accidental global lock serializing transfers — log
   each session's bytes-per-second and sanity check they're all
   progressing, not one-at-a-time).
5. While the N transfers are in flight, open one more fresh connection
   and confirm `AUTH` for it still responds promptly (server accept loop
   isn't blocked).

**Pass condition**: all N downloads complete with correct checksums; a
new connection during load gets a prompt response; no serialization of
transfers observed.

## Scenario 3 — Resume after network drop (FR7 — headline feature)

1. Start a download of a file large enough to not finish instantly
   (same synthetic large file as Scenario 2 is fine).
2. Mid-transfer, forcibly close the client socket (simulating a dropped
   connection) after some bytes but before completion. Confirm the
   `.part` file on disk has a nonzero size less than the total.
3. Reconnect with the same access code, re-authenticate, and send
   `DOWNLOAD` for the same file with `offset` = the actual current size
   of the `.part` file (read fresh from disk, per FR7.2 — don't reuse
   any in-memory value from before the drop).
4. Confirm the server's `FILE_START` response has `offset` matching what
   was sent and `totalSize - offset` bytes follow.
5. Let the transfer finish; rename `.part` → final name.
6. Compute the SHA-256 checksum of the resulting file and compare
   against the checksum of a fresh, uninterrupted download of the same
   file (download it a second, separate time with no interruption).
   **They must be byte-identical (matching checksums).**

**Pass condition**: resumed file's checksum == uninterrupted download's
checksum == the checksum recorded in `config.json`/`FILE_START`.

## Scenario 4 — Resume after full app/process restart (FR7.5b)

1. Same setup as Scenario 3, but instead of just closing the socket,
   fully terminate the client process (or, if testing within one JVM,
   discard all in-memory state related to that download and only keep
   the `.part` file on disk) — simulating the user closing and
   reopening the client app.
2. Start a *new* client process/session, detect the existing `.part`
   file (or just read its size directly for the test harness), and issue
   `DOWNLOAD` with that offset.
3. Verify completion and checksum match, same as Scenario 3.

**Pass condition**: same as Scenario 3 — proves the offset is correctly
sourced from disk state, not any transient in-memory counter that
wouldn't have survived a real restart.

## Scenario 5 — Source file changed mid-resume (FR7.6)

1. Begin a download, interrupt it partway (as in Scenario 3), leaving a
   `.part` file.
2. Before resuming, replace the source file on the server with a
   different file of a different size/checksum (simulating the Asisten
   updating a dataset between sessions).
3. Attempt to resume with the old offset → server must detect the
   checksum mismatch and respond `FILE_ERROR SOURCE_CHANGED`, not stream
   mismatched bytes.
4. Client, on receiving `SOURCE_CHANGED`, discards the old `.part` file
   and restarts the download from offset 0 against the new file;
   confirm this completes successfully with the new file's checksum.

**Pass condition**: no corrupted hybrid file is ever produced; the
restart-from-zero path completes correctly.

## Scenario 6 — Already-complete file re-request

1. Fully download a file.
2. Re-issue `DOWNLOAD` for the same file with `offset` equal to the
   file's full size (simulating a client that thinks it has a partial
   file but actually already has everything, or simply re-requesting
   after completion).

**Pass condition**: server responds `FILE_START` with zero bytes to
follow, or an equivalent "already complete" signal, and the client
handles this gracefully (no error, no infinite wait for bytes that never
arrive — make sure the client's read loop correctly handles a zero-length
remaining transfer).

## Scenario 7 — Server restart persistence (NFR3)

1. Create groups/packages/assignments via the admin app.
2. Stop and restart the server/admin app.
3. Confirm all groups, codes, packages, and assignments reloaded exactly
   as left, and existing access codes still authenticate correctly.

## Scenario 8 — Error messaging quality (NFR4)

1. Attempt to connect a client to a host:port with nothing listening →
   client must show a clear, human-readable "Can't reach server" style
   message, not hang indefinitely or show a raw exception.
2. Submit a wrong access code → clear inline message, not a crash/popup
   with a stack trace.
3. Disconnect mid-transfer (Scenario 3 setup) → client UI must reflect
   "Connection lost — you can resume" rather than appearing frozen or
   silently stuck at some percentage with no explanation.

## Reporting

When these are run, record pass/fail per scenario (and for Scenario 2,
the measured concurrency numbers) in the top-level `README.md`'s testing
section or a `docs/08-test-results.md` file, so there's a record of what
was actually verified versus what's still outstanding.
