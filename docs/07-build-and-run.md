# Build & Run

## Toolchain (confirmed available in the dev environment)

- Java 21 (OpenJDK 21.0.13, Ubuntu build) — `java -version` / `javac -version`
- Maven 3.9.11 — `mvn -version`
- Network access to Maven Central during build (for JavaFX, JSON lib,
  javafx-maven-plugin, shade/assembly plugin, JUnit).

Target Java version for `maven.compiler.release` / `<release>`: **21**.

## Expected Maven setup

Root `pom.xml` (parent, `pom` packaging) declares:
- `<modules>` listing `weshare-common`, `weshare-server-core`,
  `weshare-admin-app`, `weshare-client-app`, in that dependency order.
- Shared `<properties>`: `maven.compiler.release=21`,
  `project.build.sourceEncoding=UTF-8`, a shared JavaFX version
  property (use a recent JavaFX 21.x release matching the JDK major
  version), shared JSON-library version property.
- `org.openjfx:javafx-maven-plugin` configured in `weshare-admin-app`
  and `weshare-client-app` (not needed in `common`/`server-core`) so
  `mvn javafx:run` works per-module for fast dev iteration.
- `maven-shade-plugin` (or `maven-assembly-plugin`) in both app modules
  to produce a runnable fat jar (`java -jar weshare-admin-app.jar`)
  for the final "hand this to someone else to run" deliverable — note
  JavaFX fat jars need care (either shade the platform-specific JavaFX
  natives in, or document that the runner needs JavaFX on their own
  module path / use `javafx-maven-plugin`'s run goal instead of a bare
  `java -jar` for simplicity). Document whichever approach is actually
  implemented in the top-level `README.md`.

## Build commands

```bash
# from /home/claude/weshare
mvn clean package
```

Must complete with `BUILD SUCCESS` across all 4 modules before any
feature is considered done.

## Run commands (dev mode, fastest iteration)

```bash
# Admin app (Asisten) — starts embedded server from within the app
cd weshare-admin-app
mvn javafx:run

# Client app (Mahasiswa) — in a separate terminal/machine
cd weshare-client-app
mvn javafx:run
```

## Run commands (packaged jar, for distributing to lab machines / students)

Document the actual working invocation once the shade/assembly config is
finalized, e.g.:

```bash
java -jar weshare-admin-app/target/weshare-admin-app-<version>.jar
java -jar weshare-client-app/target/weshare-client-app-<version>.jar
```

If JavaFX modules can't be cleanly shaded (common pain point with
JavaFX + shade plugin across platforms), fall back to documenting a
`java --module-path <path-to-javafx-lib> --add-modules javafx.controls,javafx.fxml -jar ...`
invocation, or ship a small `run-admin.sh` / `run-admin.bat` wrapper
script alongside the jar that sets this up. Whatever is actually made to
work should be written down precisely in the top-level `README.md` —
don't leave the run instructions aspirational if the packaged-jar path
turns out to need extra flags.

## Headless testing

Server-core and the protocol logic must be testable without a display
(no JavaFX `Application` needed to test `WeShareServer`,
`ClientSession`, `Repository`, and the resume logic). Use plain JUnit 5
tests and/or a `main()`-based integration harness (see
`06-test-plan.md`) that:
1. Starts `WeShareServer` on an ephemeral port in-process.
2. Connects via a raw `java.net.Socket` and speaks the protocol exactly
   as specified in `03-protocol.md` (no shortcuts through in-process
   method calls — this is testing the real wire format).
3. Asserts on responses and on resulting file checksums on disk.

This is the primary mechanism for proving the resume feature works
correctly, since the actual JavaFX GUIs can't be screenshotted/driven in
this environment.

## Working directory / data location

Both the admin app's embedded server and any headless test harness
should default to a `data/` directory relative to the process's current
working directory (per `02-architecture.md` / `04-data-model.md`), with
an option to override via a constructor/CLI argument for testing so
integration tests don't stomp on real demo data (e.g. a test harness
should point `Repository` at a temp directory per test run).

## Deliverable checklist before calling this "done"

- [ ] `mvn clean package` → BUILD SUCCESS
- [ ] All scenarios in `06-test-plan.md` executed and recorded
- [ ] Top-level `README.md` written: project description, architecture
      summary, build/run instructions (dev + packaged), demo script for
      showing off the resume feature live, known limitations
- [ ] `PROTOCOL.md` at repo root matches `docs/03-protocol.md` exactly
      (or `docs/03-protocol.md` is updated if implementation reality
      diverged — keep exactly one of these as the canonical copy and
      have the other reference it, to avoid drift)
