# Test results

Run: `mvn clean package` on macOS arm64, JDK 22 (compiled with `--release 21`). 24 automated tests, all passing.
Server tests speak the real wire protocol over raw `java.net.Socket`s; client tests drive the real `Downloader`.

| Scenario | Result | Where |
|---|---|---|
| Build (4 modules) | PASS | BUILD SUCCESS |
| 1 Access-code scoping (+ unauth LIST, cross-package fileId, live code regeneration) | PASS | `ServerIntegrationTest` |
| 2 Concurrency | PASS — 12 parallel 12 MB downloads (6 MB/s per-session cap): wall 2.1 s (serialised would be ~24 s), slowest session 6.0 MB/s, fresh AUTH under load 1 ms | `scenario2_*` |
| 3 Resume after network drop | PASS — resumed checksum == uninterrupted == config.json | `scenario3_*`, `ClientDownloadTest` |
| 4 Resume after restart (offset from disk only) | PASS | same tests; only the `.part` file survives |
| 5 Source changed | PASS — `SOURCE_CHANGED`, client restarts from 0 (also same-size replacement via mtime) | both test classes |
| 6 Already complete / invalid offset | PASS — zero-byte `FILE_START`/`FILE_END`; `INVALID_OFFSET` | `scenario6_*` |
| 7 Persistence across restart | PASS | `scenario7_*` |
| 8 Error messaging | PASS at library level (unreachable → "Can't reach…", wrong code → inline message, drop → "Connection lost — you can resume") | `ClientDownloadTest` |

**Not verified:** GUI interaction beyond launch. Both packaged jars start cleanly; the admin Groups screen was
visually checked in a screenshot. The client screens, Pause/Resume clicks, and admin modal flows were not
clicked through. Windows/Linux were not tested.
