# Data Model & Persistence

## Entities

### Group
```java
record Group(
    String id,          // e.g. "g_1a2b3c", server-generated
    String name,         // e.g. "Kelompok 3", Asisten-provided
    String accessCode,   // e.g. "K3X7QPMN", server-generated, see 03-protocol.md
    String packageId      // nullable — id of assigned FileBundle, or null if unassigned
) {}
```

### FileBundle (a "package" — named to avoid clashing with Java's `package` keyword)
```java
record FileBundle(
    String id,            // e.g. "pkg_7f8e9d"
    String name,           // e.g. "Modul 5 + Dataset"
    List<FileEntry> files
) {}
```

### FileEntry
```java
record FileEntry(
    String id,             // e.g. "f_1a2b3c"
    String name,            // original filename, e.g. "dataset.csv"
    long size,               // bytes
    String checksum,         // "sha256:<hex>"
    String storedPath        // relative path under data/storage/, e.g. "pkg_7f8e9d/dataset.csv"
) {}
```

### AccessCode
Not necessarily its own persisted entity — it's just the `accessCode`
field on `Group`. Modeled separately in `weshare-common` only if useful
for code-generation utilities (`AccessCodeGenerator.generate()`) and for
protocol message typing.

## Relationships

- A `Group` has zero or one `FileBundle` (via `packageId`).
- A `FileBundle` may be assigned to zero, one, or multiple `Group`s (the
  assignment lives on the `Group`, not the bundle — a bundle doesn't need
  to know who it's assigned to).
- A `FileBundle` contains zero or more `FileEntry` items.

## On-disk format: `data/config.json`

```json
{
  "groups": [
    {
      "id": "g_1a2b3c",
      "name": "Kelompok 3",
      "accessCode": "K3X7QPMN",
      "packageId": "pkg_7f8e9d"
    }
  ],
  "packages": [
    {
      "id": "pkg_7f8e9d",
      "name": "Modul 5 + Dataset",
      "files": [
        {
          "id": "f_1a2b3c",
          "name": "dataset.csv",
          "size": 20971520,
          "checksum": "sha256:9f86d081884c7d659a2feaa0c55ad015a3bf4f1b2b0b822cd15d6c15b0f00a08",
          "storedPath": "pkg_7f8e9d/dataset.csv"
        }
      ]
    }
  ]
}
```

- This file is the full source of truth for groups/codes/packages. The
  `Repository` class (server-core) loads it on startup and rewrites it
  (atomically — write to a temp file then rename) on every mutation
  (create group, regenerate code, add file, assign package, etc.).
- Checksums are computed once, when a file is added to a package (at
  admin-app "add file" time), and cached here — not recomputed on every
  request. If a file is replaced on disk outside the app (shouldn't
  happen in normal use, but defend against it per FR7.6), the server can
  optionally re-verify the checksum lazily before a `DOWNLOAD` and
  recompute+update `config.json` if it no longer matches — flagging this
  as a `SOURCE_CHANGED` case to any client resuming against the old
  checksum.

## On-disk layout: `data/storage/`

```
data/storage/
└── pkg_7f8e9d/
    ├── dataset.csv
    └── modul5.pdf
```

Files are copied here (not referenced by original path) when added to a
package via the admin app, so the admin can delete/move the original
file afterward without breaking WeShare. Sanitize filenames on copy
(strip path separators, reject `..`) even though the source is a local
file picker, since the resulting path also doubles as something derived
from client-controllable `fileId` lookups on the server side — never
build a filesystem path directly from client input; always resolve
`fileId` → `FileEntry.storedPath` via the in-memory/`config.json` model,
never by trusting a client-supplied path string.

## Client-side local state

```
<download folder>/
├── dataset.csv            (completed)
├── modul5.pdf.part         (in progress — partial bytes only)
└── .weshare-downloads.json (optional manifest, see below)
```

Optional manifest format (if implemented):
```json
{
  "downloads": [
    {
      "fileId": "f_1a2b3c",
      "fileName": "dataset.csv",
      "expectedSize": 20971520,
      "expectedChecksum": "sha256:....",
      "serverHost": "192.168.1.42",
      "serverPort": 5050,
      "status": "IN_PROGRESS"
    }
  ]
}
```
Purely a UX convenience (lets the client app show "Resume download of
dataset.csv" on next launch without the user re-navigating). The
authoritative resume offset is always `<file>.part`'s actual size on
disk at the moment of resuming (per FR7.2) — this manifest is never used
as the offset source itself.

## ID generation

Simple, dependency-free approach is fine: prefix + random hex/base36
chunk, e.g. `"g_" + Long.toHexString(ThreadLocalRandom.current().nextLong())`
truncated to a reasonable length, or use `java.util.UUID` truncated/encoded
as needed. Collisions are checked against existing IDs in `config.json`
at creation time (same pattern as access codes).
