package com.weshare.client.net;

import static org.junit.jupiter.api.Assertions.*;

import com.weshare.common.model.FileEntry;
import com.weshare.common.model.Group;
import com.weshare.common.util.Checksums;
import com.weshare.server.Repository;
import com.weshare.server.WeShareServer;
import java.io.IOException;
import java.nio.file.*;
import java.util.Random;
import java.util.concurrent.atomic.AtomicLong;
import org.junit.jupiter.api.*;
import org.junit.jupiter.api.io.TempDir;

/** Exercises the real client library (Downloader, resume, SOURCE_CHANGED) against an in-process server. */
class ClientDownloadTest {
    @TempDir Path tmp;
    Repository repo;
    WeShareServer server;
    ServerAddress addr;
    Group group;
    FileEntry entry;
    Path downloads;
    static final long SIZE = 8L * 1024 * 1024;

    Path makeFile(String name, long size, long seed) throws IOException {
        Path p = tmp.resolve("src-" + name);
        byte[] b = new byte[(int) size];
        new Random(seed).nextBytes(b);
        Files.write(p, b);
        return p;
    }

    @BeforeEach
    void up() throws IOException {
        repo = new Repository(tmp.resolve("data"));
        server = new WeShareServer(repo);
        server.start(0);
        addr = new ServerAddress("127.0.0.1", server.port());
        var pkg = repo.createPackage("Modul 5");
        entry = repo.addFile(pkg.id(), makeFile("dataset.csv", SIZE, 11), null);
        group = repo.assignPackage(repo.createGroup("Kelompok 3").id(), pkg.id());
        downloads = tmp.resolve("downloads");
    }

    @AfterEach
    void down() {
        server.stop();
    }

    FileInfo info() throws WeShareException {
        return WeShareClient.fetchPackage(addr, group.accessCode()).files().get(0);
    }

    @Test
    void fetchPackageAndWrongCode() throws Exception {
        PackageInfo p = WeShareClient.fetchPackage(addr, group.accessCode().toLowerCase());
        assertEquals("Kelompok 3", p.groupName());
        assertEquals("Modul 5", p.packageName());
        assertEquals(1, p.files().size());
        var ex = assertThrows(WeShareException.class, () -> WeShareClient.fetchPackage(addr, "NOPE1234"));
        assertEquals(WeShareException.Kind.AUTH_FAILED, ex.kind());
    }

    @Test
    void unreachableServerGivesFriendlyError() {
        var ex = assertThrows(WeShareException.class,
                () -> WeShareClient.fetchPackage(new ServerAddress("127.0.0.1", 1), "ABCDEFGH"));
        assertEquals(WeShareException.Kind.UNREACHABLE, ex.kind());
        assertTrue(ex.getMessage().contains("Can't reach"), ex.getMessage());
    }

    @Test
    void freshDownloadVerifiesAndRenames() throws Exception {
        FileInfo fi = info();
        Path out = Downloader.download(addr, group.accessCode(), fi, downloads, null, new CancelToken());
        assertEquals(entry.checksum(), Checksums.sha256(out));
        assertFalse(Files.exists(LocalFiles.partPath(downloads, fi)));
        assertTrue(LocalFiles.isComplete(downloads, fi));
    }

    @Test
    void resumeAfterPauseProducesIdenticalFile_andBarStartsPrefilled() throws Exception {
        FileInfo fi = info();
        server.setThrottleBytesPerSecond(4L * 1024 * 1024);
        CancelToken token = new CancelToken();
        var ex = assertThrows(WeShareException.class, () ->
                Downloader.download(addr, group.accessCode(), fi, downloads, (done, total, bps) -> {
                    if (done > 2L * 1024 * 1024) token.cancel();
                }, token));
        assertEquals(WeShareException.Kind.CANCELLED, ex.kind());
        long partial = LocalFiles.partialSize(downloads, fi);
        assertTrue(partial > 0 && partial < SIZE, "partial=" + partial);

        // Resume (fresh token, fresh everything — only the .part file survives)
        server.setThrottleBytesPerSecond(0);
        AtomicLong firstReported = new AtomicLong(-1);
        Path out = Downloader.download(addr, group.accessCode(), fi, downloads, (done, total, bps) -> {
            firstReported.compareAndSet(-1, done);
        }, new CancelToken());
        assertEquals(partial, firstReported.get(), "progress must start at the resume point, not 0");
        assertEquals(entry.checksum(), Checksums.sha256(out));
    }

    @Test
    void serverStopMidTransferReportsConnectionLostAndKeepsPartial() throws Exception {
        FileInfo fi = info();
        server.setThrottleBytesPerSecond(4L * 1024 * 1024);
        var ex = assertThrows(WeShareException.class, () ->
                Downloader.download(addr, group.accessCode(), fi, downloads, (done, total, bps) -> {
                    if (done > 1024 * 1024) server.stop();
                }, new CancelToken()));
        assertEquals(WeShareException.Kind.CONNECTION_LOST, ex.kind());
        assertTrue(ex.getMessage().contains("resume"));
        assertTrue(LocalFiles.partialSize(downloads, fi) > 0);
    }

    @Test
    void sourceChangedDiscardsPartialAndRestartsFromZero() throws Exception {
        FileInfo fi = info();
        server.setThrottleBytesPerSecond(4L * 1024 * 1024);
        CancelToken token = new CancelToken();
        assertThrows(WeShareException.class, () ->
                Downloader.download(addr, group.accessCode(), fi, downloads, (d, t, b) -> {
                    if (d > 2L * 1024 * 1024) token.cancel();
                }, token));
        assertTrue(LocalFiles.partialSize(downloads, fi) > 0);

        // Asisten replaces the dataset on the server
        server.setThrottleBytesPerSecond(0);
        Files.copy(makeFile("new", SIZE + 777, 99), repo.resolveStored(entry), StandardCopyOption.REPLACE_EXISTING);

        StringBuilder status = new StringBuilder();
        Path out = Downloader.download(addr, group.accessCode(), fi, downloads, new Downloader.Listener() {
            public void onProgress(long d, long t, double b) {}
            public void onStatus(String m) { status.append(m); }
        }, new CancelToken());
        assertTrue(status.toString().contains("restarting from zero"), status.toString());
        assertEquals(SIZE + 777, Files.size(out));
        assertEquals(repo.findFile(group.packageId() == null ? repo.groups().get(0).packageId() : group.packageId(), entry.id()).get().checksum(),
                Checksums.sha256(out));
    }

    @Test
    void alreadyCompletePartialIsFinalisedWithoutError() throws Exception {
        FileInfo fi = info();
        Files.createDirectories(downloads);
        Files.copy(repo.resolveStored(entry), LocalFiles.partPath(downloads, fi)); // crashed right before the rename
        Path out = Downloader.download(addr, group.accessCode(), fi, downloads, null, new CancelToken());
        assertEquals(entry.checksum(), Checksums.sha256(out));
    }

    @Test
    void corruptedPartialIsNeverSilentlyAccepted() throws Exception {
        FileInfo fi = info();
        // A .part of the right size but wrong bytes (e.g. disk tampering): must end up byte-identical anyway.
        Files.createDirectories(downloads);
        Files.write(LocalFiles.partPath(downloads, fi), new byte[(int) SIZE]);
        Path out = Downloader.download(addr, group.accessCode(), fi, downloads, null, new CancelToken());
        assertEquals(entry.checksum(), Checksums.sha256(out));
    }

    @Test
    void addressParsing() {
        assertEquals(new ServerAddress("192.168.1.42", 5050), ServerAddress.parse("192.168.1.42"));
        assertEquals(new ServerAddress("192.168.1.42", 6000), ServerAddress.parse(" 192.168.1.42:6000 "));
        assertThrows(IllegalArgumentException.class, () -> ServerAddress.parse("host:abc"));
        assertThrows(IllegalArgumentException.class, () -> ServerAddress.parse(""));
    }
}
