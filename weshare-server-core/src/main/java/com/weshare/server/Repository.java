package com.weshare.server;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import com.weshare.common.model.FileBundle;
import com.weshare.common.model.FileEntry;
import com.weshare.common.model.Group;
import com.weshare.common.util.Checksums;
import com.weshare.common.util.FileNames;
import com.weshare.common.util.Ids;

import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.file.*;
import java.util.*;
import java.util.concurrent.ConcurrentHashMap;
import java.util.function.LongConsumer;

/**
 * Thread-safe flat-file persistence: {@code <dataDir>/config.json} plus {@code <dataDir>/storage/}.
 * Every mutation rewrites config.json atomically (temp file + rename). All config access is
 * guarded by one monitor; file streaming never touches it.
 */
public class Repository {
    private static final Gson GSON = new GsonBuilder().setPrettyPrinting().create();

    /** On-disk shape of config.json. */
    private static final class Config {
        List<Group> groups = new ArrayList<>();
        List<FileBundle> packages = new ArrayList<>();
    }

    private final Path dataDir;
    private final Path storageDir;
    private final Path configFile;
    private Config config = new Config();

    /** In-memory "last verified" fingerprint of each stored file: fileId -> size:mtime. */
    private final Map<String, String> fingerprints = new ConcurrentHashMap<>();

    public Repository(Path dataDir) {
        this.dataDir = dataDir.toAbsolutePath().normalize();
        this.storageDir = this.dataDir.resolve("storage");
        this.configFile = this.dataDir.resolve("config.json");
        try {
            Files.createDirectories(storageDir);
        } catch (IOException e) {
            throw new UncheckedIOException("Cannot create data directory " + storageDir, e);
        }
        load();
    }

    public Path dataDir() {
        return dataDir;
    }

    // ------------------------------------------------------------------ persistence

    private synchronized void load() {
        if (Files.exists(configFile)) {
            try {
                String json = Files.readString(configFile);
                Config c = GSON.fromJson(json, Config.class);
                if (c != null) {
                    if (c.groups == null) c.groups = new ArrayList<>();
                    if (c.packages == null) c.packages = new ArrayList<>();
                    config = c;
                }
            } catch (IOException | RuntimeException e) {
                throw new IllegalStateException("config.json is unreadable: " + e.getMessage(), e);
            }
        }
        for (FileBundle b : config.packages) {
            for (FileEntry f : b.files()) fingerprints.put(f.id(), fingerprintOrNull(f));
        }
    }

    private void save() {
        try {
            Path tmp = dataDir.resolve("config.json.tmp");
            Files.writeString(tmp, GSON.toJson(config));
            try {
                Files.move(tmp, configFile, StandardCopyOption.ATOMIC_MOVE, StandardCopyOption.REPLACE_EXISTING);
            } catch (AtomicMoveNotSupportedException e) {
                Files.move(tmp, configFile, StandardCopyOption.REPLACE_EXISTING);
            }
        } catch (IOException e) {
            throw new UncheckedIOException("Failed to save config.json", e);
        }
    }

    // ------------------------------------------------------------------ queries

    public synchronized List<Group> groups() {
        return List.copyOf(config.groups);
    }

    public synchronized List<FileBundle> packages() {
        return List.copyOf(config.packages);
    }

    public synchronized Optional<Group> findGroup(String id) {
        return config.groups.stream().filter(g -> g.id().equals(id)).findFirst();
    }

    public synchronized Optional<Group> findGroupByCode(String code) {
        String norm = Ids.normalizeCode(code);
        if (norm.isEmpty()) return Optional.empty();
        return config.groups.stream().filter(g -> g.accessCode().equals(norm)).findFirst();
    }

    public synchronized Optional<FileBundle> findPackage(String id) {
        if (id == null) return Optional.empty();
        return config.packages.stream().filter(p -> p.id().equals(id)).findFirst();
    }

    public synchronized Optional<FileEntry> findFile(String packageId, String fileId) {
        return findPackage(packageId).flatMap(p -> p.files().stream().filter(f -> f.id().equals(fileId)).findFirst());
    }

    public synchronized int groupsUsingPackage(String packageId) {
        int n = 0;
        for (Group g : config.groups) if (packageId.equals(g.packageId())) n++;
        return n;
    }

    // ------------------------------------------------------------------ groups

    public synchronized Group createGroup(String name) {
        name = requireName(name);
        String id = Ids.newId("g_", s -> config.groups.stream().anyMatch(g -> g.id().equals(s)));
        Set<String> codes = new HashSet<>();
        for (Group g : config.groups) codes.add(g.accessCode());
        Group g = new Group(id, name, Ids.newAccessCode(codes::contains), null);
        config.groups.add(g);
        save();
        return g;
    }

    /** Replaces the access code; the old one stops working immediately (sessions re-check every request). */
    public synchronized Group regenerateCode(String groupId) {
        Set<String> codes = new HashSet<>();
        for (Group g : config.groups) codes.add(g.accessCode());
        return replaceGroup(groupId, g -> g.withAccessCode(Ids.newAccessCode(codes::contains)));
    }

    public synchronized void deleteGroup(String groupId) {
        if (config.groups.removeIf(g -> g.id().equals(groupId))) save();
    }

    /** @param packageId null to unassign */
    public synchronized Group assignPackage(String groupId, String packageId) {
        if (packageId != null && findPackage(packageId).isEmpty()) {
            throw new IllegalArgumentException("Unknown package");
        }
        return replaceGroup(groupId, g -> g.withPackageId(packageId));
    }

    private Group replaceGroup(String groupId, java.util.function.UnaryOperator<Group> fn) {
        for (int i = 0; i < config.groups.size(); i++) {
            if (config.groups.get(i).id().equals(groupId)) {
                Group updated = fn.apply(config.groups.get(i));
                config.groups.set(i, updated);
                save();
                return updated;
            }
        }
        throw new NoSuchElementException("Unknown group");
    }

    // ------------------------------------------------------------------ packages & files

    public synchronized FileBundle createPackage(String name) {
        name = requireName(name);
        String id = Ids.newId("pkg_", s -> config.packages.stream().anyMatch(p -> p.id().equals(s)));
        FileBundle b = new FileBundle(id, name, List.of());
        config.packages.add(b);
        save();
        return b;
    }

    /** Deletes the package, un-assigns any groups that used it, and removes its stored files. */
    public synchronized int deletePackage(String packageId) {
        int unassigned = 0;
        for (int i = 0; i < config.groups.size(); i++) {
            Group g = config.groups.get(i);
            if (packageId.equals(g.packageId())) {
                config.groups.set(i, g.withPackageId(null));
                unassigned++;
            }
        }
        FileBundle removed = findPackage(packageId).orElse(null);
        config.packages.removeIf(p -> p.id().equals(packageId));
        save();
        if (removed != null) {
            for (FileEntry f : removed.files()) fingerprints.remove(f.id());
            deleteRecursively(storageDir.resolve(packageId));
        }
        return unassigned;
    }

    /**
     * Copies {@code source} into storage/&lt;packageId&gt;/ and records size + SHA-256. The expensive
     * copy and hash happen outside the repository lock so other sessions are not blocked.
     */
    public FileEntry addFile(String packageId, Path source, LongConsumer onHashedBytes) throws IOException {
        if (!Files.isRegularFile(source)) throw new IOException("Not a regular file: " + source);
        String safeName;
        Path pkgDir;
        synchronized (this) {
            FileBundle b = findPackage(packageId).orElseThrow(() -> new NoSuchElementException("Unknown package"));
            safeName = uniqueName(b, FileNames.sanitize(source.getFileName().toString()));
            pkgDir = storageDir.resolve(packageId);
        }
        Files.createDirectories(pkgDir);
        Path dest = pkgDir.resolve(safeName).normalize();
        if (!dest.startsWith(pkgDir)) throw new IOException("Illegal file name");
        Files.copy(source, dest, StandardCopyOption.REPLACE_EXISTING);
        String checksum;
        try {
            checksum = Checksums.sha256(dest, onHashedBytes);
        } catch (IOException e) {
            Files.deleteIfExists(dest);
            throw e;
        }
        long size = Files.size(dest);
        synchronized (this) {
            FileBundle b = findPackage(packageId).orElse(null);
            if (b == null) { // package was deleted while we were copying
                Files.deleteIfExists(dest);
                throw new IOException("Package no longer exists");
            }
            String fid = Ids.newId("f_", s -> config.packages.stream().flatMap(p -> p.files().stream()).anyMatch(f -> f.id().equals(s)));
            FileEntry entry = new FileEntry(fid, safeName, size, checksum, packageId + "/" + safeName);
            List<FileEntry> files = new ArrayList<>(b.files());
            files.add(entry);
            replacePackage(b.withFiles(files));
            fingerprints.put(fid, fingerprintOrNull(entry));
            return entry;
        }
    }

    public synchronized void removeFile(String packageId, String fileId) {
        FileBundle b = findPackage(packageId).orElseThrow(() -> new NoSuchElementException("Unknown package"));
        FileEntry victim = b.files().stream().filter(f -> f.id().equals(fileId)).findFirst().orElse(null);
        if (victim == null) return;
        List<FileEntry> files = new ArrayList<>(b.files());
        files.remove(victim);
        replacePackage(b.withFiles(files));
        fingerprints.remove(fileId);
        try {
            Files.deleteIfExists(resolveStored(victim));
        } catch (IOException ignored) {
            // The entry is gone from config; a leftover file on disk is harmless.
        }
    }

    private void replacePackage(FileBundle updated) {
        for (int i = 0; i < config.packages.size(); i++) {
            if (config.packages.get(i).id().equals(updated.id())) {
                config.packages.set(i, updated);
                save();
                return;
            }
        }
    }

    // ------------------------------------------------------------------ file resolution / verification

    /** Maps an entry to its on-disk path. Never uses client input; still guards against escaping storage/. */
    public Path resolveStored(FileEntry entry) {
        Path p = storageDir.resolve(entry.storedPath()).normalize();
        if (!p.startsWith(storageDir)) throw new SecurityException("Stored path escapes storage directory");
        return p;
    }

    /**
     * Returns the current truth about a file before it is served (FR7.6): if the file on disk changed since
     * we last looked (size or mtime), the checksum is recomputed and config.json updated.
     * Empty if the file has vanished from disk.
     */
    public Optional<FileEntry> verifyForServing(String packageId, String fileId) throws IOException {
        FileEntry entry = findFile(packageId, fileId).orElse(null);
        if (entry == null) return Optional.empty();
        Path path = resolveStored(entry);
        if (!Files.isRegularFile(path)) return Optional.empty();
        String now = fingerprint(path);
        if (now.equals(fingerprints.get(entry.id()))) return Optional.of(entry);

        // Changed on disk behind our back: rehash (outside the lock), then publish the new truth.
        String checksum = Checksums.sha256(path);
        long size = Files.size(path);
        synchronized (this) {
            FileBundle b = findPackage(packageId).orElse(null);
            if (b == null) return Optional.empty();
            FileEntry fresh = new FileEntry(entry.id(), entry.name(), size, checksum, entry.storedPath());
            List<FileEntry> files = new ArrayList<>(b.files());
            for (int i = 0; i < files.size(); i++) if (files.get(i).id().equals(entry.id())) files.set(i, fresh);
            replacePackage(b.withFiles(files));
            fingerprints.put(entry.id(), now);
            return Optional.of(fresh);
        }
    }

    private String fingerprintOrNull(FileEntry f) {
        try {
            Path p = resolveStored(f);
            return Files.isRegularFile(p) ? fingerprint(p) : null;
        } catch (IOException | RuntimeException e) {
            return null;
        }
    }

    private static String fingerprint(Path p) throws IOException {
        return Files.size(p) + ":" + Files.getLastModifiedTime(p).toMillis();
    }

    // ------------------------------------------------------------------ helpers

    private static String requireName(String name) {
        if (name == null || name.isBlank()) throw new IllegalArgumentException("Name must not be empty");
        name = name.trim();
        if (name.length() > 80) throw new IllegalArgumentException("Name is too long (max 80 characters)");
        return name;
    }

    private static String uniqueName(FileBundle b, String name) {
        Set<String> used = new HashSet<>();
        for (FileEntry f : b.files()) used.add(f.name().toLowerCase());
        if (!used.contains(name.toLowerCase())) return name;
        int dot = name.lastIndexOf('.');
        String stem = dot > 0 ? name.substring(0, dot) : name;
        String ext = dot > 0 ? name.substring(dot) : "";
        for (int i = 1; ; i++) {
            String candidate = stem + " (" + i + ")" + ext;
            if (!used.contains(candidate.toLowerCase())) return candidate;
        }
    }

    private static void deleteRecursively(Path dir) {
        if (!Files.exists(dir)) return;
        try (var walk = Files.walk(dir)) {
            walk.sorted(Comparator.reverseOrder()).forEach(p -> {
                try {
                    Files.deleteIfExists(p);
                } catch (IOException ignored) {
                }
            });
        } catch (IOException ignored) {
        }
    }
}
