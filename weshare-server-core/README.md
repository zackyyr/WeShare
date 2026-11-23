# weshare-server-core

Embeddable WeShare server (`WeShareServer`, `ClientSession`, `Repository`) plus a headless `ServerMain`.

**Concurrency choice:** `Executors.newVirtualThreadPerTaskExecutor()` (Java 21). Each accepted socket runs a
`ClientSession` on its own virtual thread — one thread-equivalent per client, no pool sizing, and blocking
socket/file I/O never starves other sessions. Sessions share state only via the synchronised `Repository`;
file streaming holds no lock (each session opens its own `RandomAccessFile`, 64 KB buffer).

Headless run: `java -cp weshare-admin-app/target/weshare-admin-app.jar com.weshare.server.ServerMain [port] [dataDir]`
