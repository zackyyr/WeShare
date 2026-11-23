package com.weshare.server;

import static org.junit.jupiter.api.Assertions.*;

import com.google.gson.JsonArray;
import com.google.gson.JsonObject;
import com.weshare.common.model.FileEntry;
import com.weshare.common.model.Group;
import com.weshare.common.protocol.Protocol;
import com.weshare.common.util.Checksums;
import java.io.IOException;
import java.nio.file.*;
import java.util.*;
import java.util.concurrent.*;
import org.junit.jupiter.api.*;
import org.junit.jupiter.api.io.TempDir;

/** Headless integration tests mapping 1:1 onto docs/06-test-plan.md scenarios. */
class ServerIntegrationTest {
    @TempDir Path tmp;
    Repository repo;
    WeShareServer server;
    int port;

    @BeforeEach
    void up() throws IOException {
        repo = new Repository(tmp.resolve("data"));
        server = new WeShareServer(repo);
        server.start(0);
        port = server.port();
    }

    @AfterEach
    void down() {
        server.stop();
    }

    /** Creates a file of deterministic pseudo-random content. */
    Path makeFile(String name, long size, long seed) throws IOException {
        Path p = tmp.resolve("src-" + name);
        Random r = new Random(seed);
        byte[] b = new byte[64 * 1024];
        try (var os = Files.newOutputStream(p)) {
            long left = size;
            while (left > 0) {
                r.nextBytes(b);
                int n = (int) Math.min(b.length, left);
                os.write(b, 0, n);
                left -= n;
            }
        }
        return p;
    }

    record Fixture(Group group, String pkgId, FileEntry file) {}

    Fixture fixture(String groupName, String fileName, long size, long seed) throws IOException {
        Group g = repo.createGroup(groupName);
        var pkg = repo.createPackage("Pkg for " + groupName);
        FileEntry f = repo.addFile(pkg.id(), makeFile(fileName, size, seed), null);
        g = repo.assignPackage(g.id(), pkg.id());
        return new Fixture(g, pkg.id(), f);
    }

    // ---------------------------------------------------------------- Scenario 1
    @Test
    void scenario1_accessCodeScoping() throws Exception {
        Fixture a = fixture("Kelompok A", "a.bin", 10_000, 1);
        Fixture b = fixture("Kelompok B", "b.bin", 20_000, 2);

        try (RawClient c = new RawClient(port)) {
            JsonObject ok = c.auth(a.group.accessCode());
            assertEquals(Protocol.AUTH_OK, Protocol.type(ok));
            assertEquals("Kelompok A", ok.get("groupName").getAsString());
            JsonArray files = c.list().getAsJsonArray("files");
            assertEquals(1, files.size());
            assertEquals(a.file.id(), files.get(0).getAsJsonObject().get("fileId").getAsString());

            // guessing a fileId from Package 2 -> FILE_NOT_FOUND, same as a nonexistent id
            JsonObject r = c.sendDownload(b.file.id(), 0, null);
            assertEquals(Protocol.FILE_ERROR, Protocol.type(r));
            assertEquals(Protocol.FILE_NOT_FOUND, r.get("reason").getAsString());
            JsonObject r2 = c.sendDownload("f_doesnotexist", 0, null);
            assertEquals(r.get("reason"), r2.get("reason"));
        }
        try (RawClient c = new RawClient(port)) {
            c.auth(b.group.accessCode());
            JsonArray files = c.list().getAsJsonArray("files");
            assertEquals(1, files.size());
            assertEquals(b.file.id(), files.get(0).getAsJsonObject().get("fileId").getAsString());
        }
        try (RawClient c = new RawClient(port)) {
            // LIST before AUTH leaks nothing
            JsonObject r = c.list();
            assertEquals(Protocol.ERROR, Protocol.type(r));
            assertFalse(r.has("files"));
        }
        try (RawClient c = new RawClient(port)) {
            JsonObject r = c.auth("ZZZZZZZZ");
            assertEquals(Protocol.AUTH_FAIL, Protocol.type(r));
            assertFalse(r.has("files"));
            assertFalse(r.has("packageName"));
            // still unauthenticated afterwards
            assertEquals(Protocol.ERROR, Protocol.type(c.list()));
        }
    }

    @Test
    void unassignedGroupAuthenticatesWithEmptyList() throws Exception {
        Group g = repo.createGroup("Kelompok C");
        try (RawClient c = new RawClient(port)) {
            JsonObject ok = c.auth(g.accessCode());
            assertFalse(ok.get("hasPackage").getAsBoolean());
            assertTrue(ok.get("packageName").isJsonNull());
            assertEquals(0, c.list().getAsJsonArray("files").size());
        }
    }

    @Test
    void regeneratedCodeInvalidatesLiveSession() throws Exception {
        Fixture a = fixture("Kelompok A", "a.bin", 10_000, 1);
        try (RawClient c = new RawClient(port)) {
            assertEquals(Protocol.AUTH_OK, Protocol.type(c.auth(a.group.accessCode())));
            assertEquals(Protocol.FILE_LIST, Protocol.type(c.list()));
            Group regenerated = repo.regenerateCode(a.group.id());
            assertNotEquals(a.group.accessCode(), regenerated.accessCode());
            assertEquals(Protocol.ERROR, Protocol.type(c.list()), "old code must fail on the very next request");
        }
        try (RawClient c = new RawClient(port)) {
            assertEquals(Protocol.AUTH_FAIL, Protocol.type(c.auth(a.group.accessCode())));
            assertEquals(Protocol.AUTH_OK, Protocol.type(c.auth(repo.findGroup(a.group.id()).get().accessCode())));
        }
    }

    // ---------------------------------------------------------------- Scenario 2
    @Test
    void scenario2_concurrentDownloadsDoNotSerialize() throws Exception {
        int n = 12;
        long size = 12L * 1024 * 1024;
        server.setThrottleBytesPerSecond(6L * 1024 * 1024); // ~2s per transfer => overlap is observable
        Fixture shared = fixture("Kelompok Shared", "big.bin", size, 7);
        ExecutorService pool = Executors.newFixedThreadPool(n);
        List<Future<double[]>> results = new ArrayList<>();
        long t0 = System.nanoTime();
        for (int i = 0; i < n; i++) {
            final int idx = i;
            results.add(pool.submit(() -> {
                Path dest = tmp.resolve("dl-" + idx + ".bin");
                try (RawClient c = new RawClient(port)) {
                    c.auth(shared.group.accessCode());
                    c.list();
                    long s = System.nanoTime();
                    JsonObject start = c.sendDownload(shared.file.id(), 0, null);
                    assertEquals(Protocol.FILE_START, Protocol.type(start));
                    c.readRaw(size, dest, Long.MAX_VALUE);
                    assertEquals(Protocol.FILE_END, Protocol.type(Protocol.read(c.in)));
                    double secs = (System.nanoTime() - s) / 1e9;
                    assertEquals(shared.file.checksum(), Checksums.sha256(dest));
                    return new double[] {size / secs};
                }
            }));
        }
        // while the transfers are in flight, a brand-new connection must still be served promptly
        Thread.sleep(700);
        long a0 = System.nanoTime();
        try (RawClient c = new RawClient(port)) {
            assertEquals(Protocol.AUTH_OK, Protocol.type(c.auth(shared.group.accessCode())));
        }
        long authMs = (System.nanoTime() - a0) / 1_000_000;
        assertTrue(server.activeSessionCount() >= n - 1, "transfers should still be running");
        assertTrue(authMs < 1000, "auth during load took " + authMs + " ms");

        double minBps = Double.MAX_VALUE;
        for (Future<double[]> f : results) minBps = Math.min(minBps, f.get(60, TimeUnit.SECONDS)[0]);
        double totalSecs = (System.nanoTime() - t0) / 1e9;
        pool.shutdown();
        System.out.printf("[scenario2] %d concurrent downloads of %d MB: wall %.1fs, slowest session %.1f MB/s, auth-under-load %d ms%n",
                n, size >> 20, totalSecs, minBps / (1024 * 1024), authMs);
        // serialised transfers would take n * 2s = 24s; concurrent ones ~2-4s
        assertTrue(totalSecs < 12, "transfers look serialised: " + totalSecs + "s");
        assertTrue(minBps > 2L * 1024 * 1024, "a session's throughput collapsed");
    }

    // ---------------------------------------------------------------- Scenario 3 & 4
    @Test
    void scenario3_resumeAfterNetworkDrop_andScenario4_restart() throws Exception {
        long size = 8L * 1024 * 1024;
        server.setThrottleBytesPerSecond(4L * 1024 * 1024);
        Fixture f = fixture("Kelompok R", "data.bin", size, 42);
        Path part = tmp.resolve("data.bin.part");

        // first attempt: read ~2 MB and slam the socket shut
        try (RawClient c = new RawClient(port)) {
            c.auth(f.group.accessCode());
            JsonObject start = c.sendDownload(f.file.id(), 0, f.file.checksum());
            assertEquals(0, start.get("offset").getAsLong());
            c.readRaw(size, part, 2L * 1024 * 1024);
        } // <- connection dropped mid-transfer
        long onDisk = Files.size(part);
        assertTrue(onDisk > 0 && onDisk < size);

        // "app restart": nothing from the first attempt survives except the .part file's size on disk
        server.setThrottleBytesPerSecond(0);
        try (RawClient c = new RawClient(port)) {
            c.auth(f.group.accessCode());
            long offset = Files.size(part); // read fresh from disk
            JsonObject start = c.sendDownload(f.file.id(), offset, f.file.checksum());
            assertEquals(Protocol.FILE_START, Protocol.type(start));
            assertEquals(offset, start.get("offset").getAsLong());
            assertEquals(size, start.get("totalSize").getAsLong());
            c.readRaw(size - offset, part, Long.MAX_VALUE);
            assertEquals(Protocol.FILE_END, Protocol.type(Protocol.read(c.in)));
        }
        assertEquals(size, Files.size(part));
        String resumed = Checksums.sha256(part);

        // uninterrupted reference download
        Path fresh = tmp.resolve("fresh.bin");
        try (RawClient c = new RawClient(port)) {
            c.auth(f.group.accessCode());
            c.sendDownload(f.file.id(), 0, null);
            c.readRaw(size, fresh, Long.MAX_VALUE);
        }
        assertEquals(Checksums.sha256(fresh), resumed);
        assertEquals(f.file.checksum(), resumed);
    }

    // ---------------------------------------------------------------- Scenario 5
    @Test
    void scenario5_sourceChangedIsDetected() throws Exception {
        long size = 3L * 1024 * 1024;
        Fixture f = fixture("Kelompok S", "ds.bin", size, 5);
        String oldChecksum = f.file.checksum();

        // Asisten swaps the file on disk behind the server's back (different size)
        Path stored = repo.resolveStored(f.file);
        Files.copy(makeFile("replacement", size + 12345, 99), stored, StandardCopyOption.REPLACE_EXISTING);

        try (RawClient c = new RawClient(port)) {
            c.auth(f.group.accessCode());
            JsonObject r = c.sendDownload(f.file.id(), 1_000_000, oldChecksum);
            assertEquals(Protocol.FILE_ERROR, Protocol.type(r));
            assertEquals(Protocol.SOURCE_CHANGED, r.get("reason").getAsString());

            // client restarts from zero against the new file
            JsonObject start = c.sendDownload(f.file.id(), 0, null);
            assertEquals(Protocol.FILE_START, Protocol.type(start));
            long newSize = start.get("totalSize").getAsLong();
            assertEquals(size + 12345, newSize);
            Path dest = tmp.resolve("restart.bin");
            c.readRaw(newSize, dest, Long.MAX_VALUE);
            assertEquals(start.get("checksum").getAsString(), Checksums.sha256(dest));
            assertNotEquals(oldChecksum, start.get("checksum").getAsString());
        }
    }

    @Test
    void sameSizeReplacementIsAlsoDetected() throws Exception {
        long size = 1024 * 1024;
        Fixture f = fixture("Kelompok S2", "same.bin", size, 5);
        Path stored = repo.resolveStored(f.file);
        Files.copy(makeFile("replacement2", size, 1234), stored, StandardCopyOption.REPLACE_EXISTING);
        Files.setLastModifiedTime(stored, java.nio.file.attribute.FileTime.fromMillis(System.currentTimeMillis() + 5000));
        try (RawClient c = new RawClient(port)) {
            c.auth(f.group.accessCode());
            JsonObject r = c.sendDownload(f.file.id(), 500, f.file.checksum());
            assertEquals(Protocol.SOURCE_CHANGED, r.get("reason").getAsString());
        }
    }

    // ---------------------------------------------------------------- Scenario 6
    @Test
    void scenario6_alreadyCompleteAndInvalidOffset() throws Exception {
        long size = 100_000;
        Fixture f = fixture("Kelompok Z", "z.bin", size, 3);
        try (RawClient c = new RawClient(port)) {
            c.auth(f.group.accessCode());
            JsonObject start = c.sendDownload(f.file.id(), size, f.file.checksum());
            assertEquals(Protocol.FILE_START, Protocol.type(start));
            assertEquals(size, start.get("offset").getAsLong());
            // zero bytes follow: the very next frame is FILE_END
            assertEquals(Protocol.FILE_END, Protocol.type(Protocol.read(c.in)));

            JsonObject bad = c.sendDownload(f.file.id(), size + 1, null);
            assertEquals(Protocol.INVALID_OFFSET, bad.get("reason").getAsString());
            JsonObject neg = c.sendDownload(f.file.id(), -5, null);
            assertEquals(Protocol.INVALID_OFFSET, neg.get("reason").getAsString());
            // connection is still healthy afterwards
            assertEquals(Protocol.FILE_LIST, Protocol.type(c.list()));
        }
    }

    // ---------------------------------------------------------------- Scenario 7
    @Test
    void scenario7_persistenceAcrossRestart() throws Exception {
        Fixture f = fixture("Kelompok P", "p.bin", 50_000, 9);
        server.stop();
        Repository reloaded = new Repository(tmp.resolve("data"));
        assertEquals(1, reloaded.groups().size());
        Group g = reloaded.groups().get(0);
        assertEquals(f.group, g);
        assertEquals(f.file, reloaded.findFile(g.packageId(), f.file.id()).orElseThrow());

        WeShareServer s2 = new WeShareServer(reloaded);
        s2.start(0);
        try (RawClient c = new RawClient(s2.port())) {
            assertEquals(Protocol.AUTH_OK, Protocol.type(c.auth(f.group.accessCode())));
            c.sendDownload(f.file.id(), 0, null);
            Path dest = tmp.resolve("after-restart.bin");
            c.readRaw(50_000, dest, Long.MAX_VALUE);
            assertEquals(f.file.checksum(), Checksums.sha256(dest));
        } finally {
            s2.stop();
        }
    }

    @Test
    void misbehavingClientDoesNotAffectOthers() throws Exception {
        Fixture f = fixture("Kelompok M", "m.bin", 1000, 1);
        try (RawClient bad = new RawClient(port)) {
            bad.out.writeInt(Integer.MAX_VALUE); // absurd frame length
            bad.out.flush();
        }
        try (RawClient c = new RawClient(port)) {
            assertEquals(Protocol.AUTH_OK, Protocol.type(c.auth(f.group.accessCode())));
        }
    }

    @Test
    void deletingPackageUnassignsGroups() throws Exception {
        Fixture f = fixture("Kelompok D", "d.bin", 1000, 1);
        assertEquals(1, repo.deletePackage(f.pkgId));
        assertNull(repo.findGroup(f.group.id()).get().packageId());
        assertFalse(Files.exists(tmp.resolve("data/storage").resolve(f.pkgId)));
    }
}
