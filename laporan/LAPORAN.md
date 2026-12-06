# LAPORAN PROYEK WeShare

**Aplikasi Distribusi Berkas Praktikum Berbasis Java (Client-Server, TCP Socket, Multithreading, dan Resume Download)**

| | |
|---|---|
| Mata kuliah | Pemrograman Internet |
| Nama penyusun | [isi nama] |
| NIM | [isi NIM] |
| Dosen / asisten pengampu | [isi nama] |
| Program studi / kampus | [isi] |
| Tahun | 2026 |
| Repositori | https://github.com/zackyyr/WeShare |

---

## Daftar Isi

1. [Pendahuluan](#bab-1-pendahuluan)
2. [Dasar Teori Singkat](#bab-2-dasar-teori-singkat)
3. [Perancangan Sistem](#bab-3-perancangan-sistem)
4. [Implementasi](#bab-4-implementasi)
5. [Penutup](#bab-5-penutup)
6. [Lampiran](#lampiran)

---

# BAB 1 Pendahuluan

## 1.1 Latar Belakang

Dalam kegiatan praktikum, asisten harus membagikan banyak jenis berkas kepada mahasiswa. Contohnya modul,
paket soal, dataset, dan templat laporan. Pada kegiatan tertentu, setiap kelompok mendapat paket berkas yang
**berbeda**, sesuai tugas masing-masing.

Selama ini berkas biasanya dibagikan lewat satu tempat bersama, misalnya satu grup chat atau satu folder
bersama. Cara ini menimbulkan beberapa masalah.

1. **Mahasiswa bisa salah ambil berkas.** Semua paket ada di satu tempat. Kelompok A bisa tidak sengaja
   mengunduh paket kelompok B. Asisten lalu harus memeriksa satu per satu apakah tiap kelompok sudah
   memegang berkas yang benar.
2. **Banyak kelompok mengunduh bersamaan.** Saat praktikum dimulai, semua kelompok mengunduh pada waktu yang
   hampir sama. Jika server hanya melayani satu orang pada satu waktu, kelompok lain harus menunggu giliran.
   Satu unduhan yang lambat bisa menghambat semuanya.
3. **Unduhan putus harus diulang dari awal.** Berkas seperti dataset bisa berukuran ratusan megabyte. Kalau
   koneksi Wi-Fi putus di tengah jalan dan aplikasi tidak mengingat bagian yang sudah tersimpan, mahasiswa
   harus mengunduh ulang dari nol. Ini membuang waktu dan memperlambat persiapan praktikum.

Karena itu dibuatlah **WeShare**, yaitu aplikasi distribusi berkas praktikum berbasis Java dengan arsitektur
client-server pada jaringan lokal. Setiap kelompok mendapat **kode akses** untuk melihat dan mengunduh paket
yang sudah ditetapkan asisten. Aplikasi memakai **TCP Socket** dan **Stream I/O** untuk mengirim berkas, serta
**multithreading** agar server dapat melayani banyak mahasiswa sekaligus. WeShare juga punya fitur
**resume**, yaitu melanjutkan unduhan dari bagian terakhir yang sudah tersimpan setelah koneksi kembali.

## 1.2 Rumusan Masalah

1. Bagaimana membuat kode akses untuk setiap kelompok, sehingga mahasiswa hanya dapat mengunduh paket milik
   kelompoknya?
2. Bagaimana menerapkan TCP Socket, Stream I/O, dan multithreading di Java agar server dapat melayani
   beberapa unduhan secara bersamaan?
3. Bagaimana melanjutkan unduhan dari bagian terakhir yang sudah tersimpan ketika koneksi terputus sebelum
   transfer selesai?

## 1.3 Tujuan

1. Membuat mekanisme kode akses per kelompok yang mengatur pembagian paket sesuai tugas.
2. Membuat server berbasis TCP Socket, Stream I/O, dan multithreading yang sanggup melayani banyak unduhan
   sekaligus.
3. Membuat fitur resume berdasarkan jumlah byte yang sudah tersimpan di perangkat mahasiswa, sehingga
   unduhan bisa lanjut setelah koneksi kembali.

## 1.4 Manfaat

- **Bagi asisten:** tidak perlu memeriksa satu per satu apakah kelompok memegang berkas yang benar. Asisten
  juga bisa melihat siapa yang sedang mengunduh secara langsung.
- **Bagi mahasiswa:** hanya melihat berkas miliknya sehingga tidak bingung. Jika koneksi putus, unduhan tidak
  perlu diulang dari awal.
- **Bagi pembelajaran:** menjadi contoh nyata penerapan socket, stream, thread, dan protokol komunikasi buatan sendiri.

## 1.5 Batasan Masalah

- Aplikasi hanya untuk **jaringan lokal** (satu Wi-Fi atau satu LAN), bukan untuk internet.
- Tidak ada akun pengguna. **Kode akses itu sendiri yang menjadi kuncinya**, dan berlaku per kelompok.
- Pengiriman satu arah saja, dari asisten ke mahasiswa. Mahasiswa tidak dapat mengunggah berkas.
- Tidak memakai server database. Data disimpan dalam berkas JSON dan folder biasa agar mudah dipasang di
  komputer laboratorium tanpa internet.
- Komunikasi memakai TCP biasa tanpa enkripsi (TLS), karena penggunaannya di jaringan lokal.

## 1.6 Istilah yang Dipakai

| Istilah | Arti sederhana |
|---|---|
| Asisten | Pengelola praktikum. Menjalankan server dan membagikan berkas. |
| Mahasiswa | Pengguna yang mengunduh berkas. |
| Kelompok | Sekumpulan mahasiswa yang memegang satu kode akses. |
| Paket | Kumpulan berkas yang diberi nama, misalnya "Modul 5 + Dataset". |
| Kode akses | Deretan 8 karakter (huruf dan angka) yang menjadi "kunci" sebuah kelompok. |
| Server | Program yang menyimpan berkas dan melayani permintaan. Berjalan di komputer asisten. |
| Client | Program yang dipakai mahasiswa untuk meminta berkas dari server. |
| Socket | "Colokan" program untuk mengirim dan menerima data lewat jaringan. |
| Thread | Jalur kerja di dalam program. Banyak thread membuat banyak pekerjaan jalan bersamaan. |
| Offset | Posisi byte tempat sebuah unduhan akan dilanjutkan. |
| Checksum | "Sidik jari" berkas (SHA-256). Dua berkas yang sama persis punya sidik jari yang sama. |
| Berkas `.part` | Berkas unduhan yang belum selesai. |

---

# BAB 2 Dasar Teori Singkat

Bagian ini menjelaskan konsep yang dipakai, dengan bahasa sederhana.

## 2.1 Arsitektur Client-Server

Pada arsitektur ini ada dua peran. **Server** menunggu dan melayani permintaan. **Client** mengirim permintaan.
Pada WeShare, server berjalan di komputer asisten, dan setiap laptop mahasiswa menjalankan client. Client
menyambung ke server memakai alamat IP dan port, misalnya `192.168.1.42:5050`.

## 2.2 TCP Socket

TCP adalah cara mengirim data lewat jaringan dengan jaminan **urutannya benar dan tidak ada yang hilang**.
Di Java, sisi server memakai `ServerSocket` untuk menunggu sambungan masuk, dan sisi client memakai `Socket`
untuk menyambung. Setelah tersambung, kedua sisi bisa saling mengirim data seperti membaca dan menulis berkas.

## 2.3 Stream I/O

Stream adalah aliran data. Di Java, data dibaca dengan `InputStream` dan ditulis dengan `OutputStream`.
Untuk berkas besar, berkas **tidak boleh dimuat sekaligus ke memori**. Karena itu WeShare membacanya
sepotong demi sepotong (64 KB per putaran) lalu langsung mengirimnya. Dengan begitu berkas 1 GB pun tidak
membuat memori penuh.

## 2.4 Multithreading dan Virtual Thread

Jika server hanya punya satu jalur kerja, ia hanya dapat melayani satu mahasiswa pada satu waktu. Dengan
**multithreading**, setiap mahasiswa dilayani di jalurnya sendiri sehingga unduhan satu orang tidak
menghalangi orang lain. WeShare memakai **virtual thread** dari Java 21. Virtual thread sangat ringan,
sehingga server boleh membuat satu thread untuk setiap koneksi tanpa takut kehabisan sumber daya.

## 2.5 Resume Download

Resume berarti melanjutkan unduhan dari titik terakhir. Syaratnya ada dua. Pertama, client menyimpan bagian
yang sudah diterima (di berkas `.part`). Kedua, server mampu **loncat** ke posisi tertentu di berkas
(`RandomAccessFile.seek()`) dan hanya mengirim sisanya. Posisi lanjutan (offset) selalu dihitung dari
**ukuran berkas `.part` yang sebenarnya di disk**, bukan dari angka di memori, sehingga tetap benar walaupun
aplikasi sempat ditutup.

## 2.6 Checksum SHA-256

SHA-256 mengubah isi berkas menjadi deretan karakter unik. Jika satu byte saja berubah, hasilnya jauh
berbeda. WeShare memakainya untuk memastikan berkas hasil unduhan **sama persis** dengan aslinya, dan untuk
mendeteksi kalau berkas di server sudah diganti di tengah jalan.

## 2.7 JSON dan JavaFX

**JSON** adalah format teks untuk menulis data terstruktur. WeShare memakainya untuk pesan kecil antara
client dan server, serta untuk menyimpan data. **JavaFX** adalah pustaka Java untuk membuat aplikasi desktop
bergambar (tombol, kartu, dan sebagainya). Kedua aplikasi WeShare dibuat dengan JavaFX.

---

# BAB 3 Perancangan Sistem

## 3.1 Gambaran Umum

WeShare terdiri dari tiga bagian yang bekerja bersama.

- **Aplikasi Asisten (admin).** Dipakai asisten untuk membuat kelompok, membuat paket, memasang paket ke
  kelompok, dan memantau unduhan. Server ada di dalam aplikasi ini.
- **Server.** Menerima sambungan, memeriksa kode akses, mengirim daftar berkas dan isi berkas.
- **Aplikasi Mahasiswa (client).** Dipakai mahasiswa untuk masuk dengan kode, melihat berkas, lalu mengunduh,
  menjeda, dan melanjutkan.

### Aktor

| Aktor | Peran |
|---|---|
| **Asisten** | Menyalakan server, mengelola kelompok dan paket, memantau aktivitas. |
| **Mahasiswa** | Masuk dengan kode akses, melihat dan mengunduh berkas kelompoknya, menjeda dan melanjutkan unduhan. |

## 3.2 Kebutuhan Sistem

### Kebutuhan fungsional

| Kode | Kebutuhan |
|---|---|
| FR1 | Asisten dapat membuat kelompok, membuat ulang kode akses, dan menghapus kelompok. Kode dibuat otomatis dan unik. |
| FR2 | Asisten dapat membuat paket, menambah dan menghapus berkas di paket, dan memasang satu paket ke satu kelompok. |
| FR3 | Server hanya memberi daftar berkas setelah kode akses benar, dan hanya berkas dari paket kelompok itu. |
| FR4 | Server melayani banyak client sekaligus tanpa saling menghambat. |
| FR5 | Client menampilkan daftar berkas lengkap dengan nama, ukuran, dan status unduhan. |
| FR6 | Client mengunduh berkas dengan progres, kecepatan, dan sisa waktu, lalu memeriksa keutuhannya. |
| FR7 | Unduhan yang terputus dapat dilanjutkan dari bagian terakhir, dan hasil akhirnya identik dengan unduhan normal. |
| FR8 | Aplikasi asisten menampilkan kelompok yang sedang terhubung dan unduhan yang berjalan, serta alamat server. |

### Kebutuhan non-fungsional

| Kode | Kebutuhan |
|---|---|
| NFR1 | Berjalan di jaringan lokal memakai TCP biasa. |
| NFR2 | Berjalan di Windows, Linux, dan macOS (Java 21). |
| NFR3 | Data kelompok, kode, dan paket tetap ada setelah server dimatikan lalu dinyalakan lagi. |
| NFR4 | Pesan kesalahan jelas dan manusiawi, tanpa tampilan error teknis. |
| NFR5 | Tampilan rapi dan modern, bukan tampilan bawaan JavaFX. |
| NFR6 | Tidak butuh internet saat dipakai. |

## 3.3 Use Case Diagram

Use case diagram menggambarkan **apa saja yang bisa dilakukan setiap aktor terhadap sistem**.

> **Catatan:** gambar diagram dibuat dari prompt yang ada di
> [`prompt-use-case-diagram.md`](prompt-use-case-diagram.md). Simpan hasilnya dengan nama
> `images/usecase.png` di folder `laporan` ini, maka gambar di bawah akan muncul otomatis.

![Use Case Diagram WeShare](images/usecase.png)

### Daftar use case

**Use case milik Asisten**

| ID | Use case | Penjelasan singkat |
|---|---|---|
| UC-01 | Menyalakan dan menghentikan server | Memulai atau menutup layanan pada port tertentu. |
| UC-02 | Melihat dan menyalin alamat server | Menampilkan alamat yang harus diketik mahasiswa. |
| UC-03 | Membuat kelompok | Membuat kelompok baru dan kode aksesnya otomatis. |
| UC-04 | Membuat ulang kode akses | Mengganti kode. Kode lama langsung tidak berlaku. |
| UC-05 | Menghapus kelompok | Menghapus kelompok beserta kodenya. |
| UC-06 | Membuat paket | Membuat paket kosong dengan nama tertentu. |
| UC-07 | Menambah berkas ke paket | Memilih berkas, menyalinnya ke penyimpanan WeShare, dan menghitung checksum. |
| UC-08 | Menghapus berkas dari paket | Menghapus satu berkas dari paket. |
| UC-09 | Menghapus paket | Menghapus paket. Kelompok yang memakainya otomatis tidak punya paket. |
| UC-10 | Memasang paket ke kelompok | Menentukan paket yang boleh dilihat suatu kelompok. |
| UC-11 | Memantau aktivitas | Melihat kelompok yang online, unduhan yang berjalan, grafik kecepatan, dan riwayat kejadian. |
| UC-12 | Mengatur batas kecepatan demo | Membatasi kecepatan tiap unduhan agar mudah memperagakan resume. |

**Use case milik Mahasiswa**

| ID | Use case | Penjelasan singkat |
|---|---|---|
| UC-13 | Masuk dengan kode akses | Mengisi alamat server dan kode untuk bergabung. |
| UC-14 | Melihat daftar berkas | Menampilkan berkas di paket kelompok. |
| UC-15 | Memuat ulang daftar berkas | Meminta daftar terbaru dari server. |
| UC-16 | Mengunduh berkas | Mengambil berkas dari server dan menyimpannya. |
| UC-17 | Memeriksa keutuhan berkas | Membandingkan checksum hasil unduhan dengan checksum asli. |
| UC-18 | Menjeda unduhan | Menghentikan sementara. Bagian yang sudah ada tetap disimpan. |
| UC-19 | Melanjutkan unduhan (resume) | Melanjutkan dari bagian terakhir yang tersimpan. |
| UC-20 | Mengulang dari awal saat berkas berubah | Terjadi otomatis jika berkas di server diganti. |
| UC-21 | Memilih folder unduhan | Menentukan tempat penyimpanan berkas. |

### Hubungan antar use case

| Hubungan | Penjelasan |
|---|---|
| UC-14 `<<include>>` UC-13 | Melihat daftar berkas selalu didahului masuk dengan kode akses. |
| UC-16 `<<include>>` UC-13 | Mengunduh juga selalu membutuhkan kode akses yang valid. |
| UC-16 `<<include>>` UC-17 | Setiap unduhan yang selesai selalu diperiksa keutuhannya. |
| UC-18 `<<extend>>` UC-16 | Menjeda hanya terjadi kadang-kadang, saat unduhan sedang berjalan. |
| UC-19 `<<extend>>` UC-16 | Melanjutkan hanya terjadi jika ada unduhan yang terputus atau dijeda. |
| UC-20 `<<extend>>` UC-19 | Mengulang dari awal hanya terjadi jika berkas di server ternyata berubah. |
| UC-07 `<<include>>` menghitung checksum | Setiap berkas yang ditambahkan dihitung checksum-nya (proses di dalam sistem, tidak digambar sebagai use case terpisah). |

### Deskripsi use case utama

**UC-13 Masuk dengan kode akses**

| Bagian | Isi |
|---|---|
| Aktor | Mahasiswa |
| Prasyarat | Server menyala dan mahasiswa tahu alamat serta kode kelompoknya. |
| Alur utama | 1) Mahasiswa mengisi alamat server dan kode. 2) Mahasiswa menekan Connect. 3) Aplikasi menyambung ke server dan mengirim kode. 4) Server memeriksa kode. 5) Server menjawab berhasil, lalu aplikasi menampilkan daftar berkas. |
| Alur alternatif | Kode salah: tampil pesan merah di bawah kolom kode, tanpa jendela popup dan tanpa informasi berkas. Server tidak ditemukan: tampil pesan "Can't reach the server". Kelompok belum punya paket: tampil keadaan kosong "Nothing assigned yet". |
| Hasil | Mahasiswa masuk dan hanya melihat paket kelompoknya. |

**UC-16 Mengunduh berkas**

| Bagian | Isi |
|---|---|
| Aktor | Mahasiswa |
| Prasyarat | Mahasiswa sudah masuk dan berkas ada di daftar. |
| Alur utama | 1) Mahasiswa menekan Download. 2) Aplikasi membuka sambungan baru dan meminta berkas. 3) Server mengirim berkas sepotong demi sepotong. 4) Aplikasi menyimpan ke berkas `.part` dan menampilkan progres, kecepatan, serta sisa waktu. 5) Setelah selesai, aplikasi memeriksa checksum. 6) Jika cocok, `.part` diganti namanya menjadi nama berkas asli. |
| Alur alternatif | Koneksi putus: status menjadi "Paused" dengan pesan "Connection lost - you can resume", dan berkas `.part` tetap disimpan. Checksum tidak cocok: berkas `.part` disimpan dan aplikasi meminta mahasiswa mencoba lagi. |
| Hasil | Berkas utuh tersimpan di folder unduhan. |

**UC-19 Melanjutkan unduhan (resume)**

| Bagian | Isi |
|---|---|
| Aktor | Mahasiswa |
| Prasyarat | Ada berkas `.part` untuk berkas tersebut, karena dijeda, koneksi putus, atau aplikasi ditutup. |
| Alur utama | 1) Mahasiswa menekan Resume. 2) Aplikasi **membaca ukuran berkas `.part` dari disk** sebagai offset. 3) Aplikasi meminta berkas dari offset itu. 4) Server loncat ke offset dan hanya mengirim sisanya. 5) Aplikasi menambahkan data ke `.part`. Progres bar langsung terisi sampai titik lanjutan. 6) Setelah selesai, checksum diperiksa. |
| Alur alternatif | Berkas di server berubah: server menjawab `SOURCE_CHANGED`. Aplikasi menghapus `.part` dan mengulang dari nol (UC-20). |
| Hasil | Berkas hasil resume identik dengan berkas unduhan normal. |

**UC-04 Membuat ulang kode akses**

| Bagian | Isi |
|---|---|
| Aktor | Asisten |
| Prasyarat | Kelompok sudah ada. |
| Alur utama | 1) Asisten menekan ikon panah melingkar pada kelompok. 2) Tombol berubah menjadi "Regenerate?" (konfirmasi dua langkah). 3) Asisten menekan sekali lagi. 4) Sistem membuat kode baru yang unik dan menyimpannya. |
| Alur alternatif | Asisten tidak menekan lagi dalam 3 detik: tombol kembali normal, tidak ada perubahan. |
| Hasil | Kode lama langsung ditolak, bahkan oleh mahasiswa yang sedang terhubung pada permintaan berikutnya. |

## 3.4 Arsitektur Sistem

### Bentuk umum

```
 Komputer Asisten                                  Laptop Mahasiswa
+----------------------------------+             +----------------------------------+
|  Aplikasi Asisten (JavaFX)       |             |  Aplikasi Mahasiswa (JavaFX)     |
|   - layar Groups, Packages,      |             |   - layar masuk (connect)        |
|     Activity                     |             |   - daftar berkas                |
|   - Server WeShare di dalamnya --+--- TCP ----->   - pengunduh + resume            |
|        (port 5050)               |   socket    |                                  |
|                                  |             |                                  |
|  data/config.json                |             |  ~/WeShareDownloads/             |
|  data/storage/<paket>/<berkas>   |             |    berkas, berkas.part           |
+----------------------------------+             +----------------------------------+
```

### Pembagian modul

| Modul | Fungsi | Bergantung pada |
|---|---|---|
| `weshare-common` | Model data, aturan pesan, checksum, format ukuran, tampilan bersama (CSS, ikon, font). | tidak ada |
| `weshare-server-core` | Server: terima sambungan, cek kode, kirim berkas, simpan data. Bisa dijalankan tanpa tampilan. | common |
| `weshare-admin-app` | Aplikasi Asisten. Menanam server di dalamnya. | common, server-core |
| `weshare-client-app` | Aplikasi Mahasiswa. Hanya bicara ke server lewat jaringan. | common |

Aplikasi mahasiswa **sengaja tidak memakai kode server**. Ia hanya tahu aturan pesan (dari `common`) dan
bicara lewat socket sungguhan. Jadi client benar-benar client jaringan, bukan memanggil objek server
secara langsung.

### Cara server melayani banyak client

1. Server membuka `ServerSocket` pada port tertentu, lalu menjalankan satu "jalur penerima" (accept loop).
2. Setiap kali ada sambungan masuk, server membuat `ClientSession` dan menjalankannya pada **virtual thread
   sendiri**.
3. Setiap sesi memegang socket-nya sendiri dan tidak berbagi data dengan sesi lain, kecuali lewat
   `Repository` yang aman untuk banyak thread.
4. Jika satu sesi bermasalah, hanya sesi itu yang ditutup. Sesi lain tidak terganggu.

### Aplikasi Asisten tahu kejadian di server lewat "pendengar"

Server memberi tahu kejadian lewat antarmuka `ServerEventListener`, misalnya klien terhubung, unduhan
dimulai, progres bertambah, unduhan selesai, atau koneksi putus. Aplikasi asisten mendengarkan lalu
memindahkan kejadian itu ke thread tampilan JavaFX (`Platform.runLater`) untuk memperbarui layar. Dengan
cara ini tampilan tidak perlu menyentuh isi socket.

## 3.5 Alur Kerja Sistem

### Alur masuk, daftar berkas, dan unduh (termasuk resume)

```mermaid
sequenceDiagram
    participant M as Aplikasi Mahasiswa
    participant S as Server WeShare
    participant D as Disk mahasiswa

    M->>S: AUTH (kode akses)
    S-->>M: AUTH_OK (nama kelompok, nama paket)
    M->>S: LIST
    S-->>M: FILE_LIST (id, nama, ukuran, checksum)
    M->>D: Baca ukuran berkas .part (misal 30 MB)
    M->>S: DOWNLOAD (fileId, offset = 30 MB, checksum yang diingat)
    S->>S: Cek berkas milik paket kelompok, cek checksum, cek offset
    S-->>M: FILE_START (ukuran total, offset, checksum)
    S-->>M: byte mentah mulai dari posisi 30 MB
    S-->>M: FILE_END
    M->>M: Hitung SHA-256 lalu bandingkan
    M->>D: Ganti nama .part menjadi nama berkas asli
```

### Status sebuah berkas pada aplikasi mahasiswa

```mermaid
stateDiagram-v2
    [*] --> BelumMulai
    BelumMulai --> Mengunduh: Download
    Mengunduh --> Dijeda: Pause atau koneksi putus
    Dijeda --> Mengunduh: Resume
    Mengunduh --> Selesai: checksum cocok
    Mengunduh --> Gagal: kesalahan
    Gagal --> Mengunduh: Retry
    Selesai --> Mengunduh: Download lagi
```

## 3.6 Rancangan Protokol Komunikasi

Protokol dibuat sendiri di atas TCP. Ada dua jenis data yang lewat.

1. **Pesan kontrol**: JSON kecil. Diawali **4 byte** yang berisi panjang pesan, lalu isi JSON.
2. **Byte berkas mentah**: setelah pesan `FILE_START`, server langsung mengirim byte berkas apa adanya,
   tanpa pembungkus apa pun. Ini membuat transfer berkas besar cepat dan sederhana.

### Pesan dari client ke server

| Pesan | Isi | Fungsi |
|---|---|---|
| `AUTH` | `code` | Mengirim kode akses. |
| `LIST` | - | Meminta daftar berkas. |
| `DOWNLOAD` | `fileId`, `offset`, `expectedChecksum` | Meminta berkas mulai dari posisi `offset`. Offset 0 berarti unduhan baru, offset lebih dari 0 berarti resume. |
| `CLOSE` | - | Menutup sambungan dengan sopan. |

### Pesan dari server ke client

| Pesan | Isi | Fungsi |
|---|---|---|
| `AUTH_OK` | `groupName`, `packageName`, `hasPackage` | Kode benar. |
| `AUTH_FAIL` | `reason` | Kode salah. Tidak ada data berkas yang bocor. |
| `FILE_LIST` | daftar `fileId`, `name`, `size`, `checksum` | Daftar berkas paket. |
| `FILE_START` | `fileId`, `totalSize`, `offset`, `checksum` | Pemberitahuan: setelah ini ada `totalSize - offset` byte mentah. |
| `FILE_END` | `fileId`, `checksum` | Transfer selesai. |
| `FILE_ERROR` | `fileId`, `reason` | Permintaan berkas ditolak. Alasannya `FILE_NOT_FOUND`, `INVALID_OFFSET`, atau `SOURCE_CHANGED`. |
| `ERROR` | `reason` | Kesalahan umum, misalnya belum masuk. |

Aturan lengkap ada di [`../PROTOCOL.md`](../PROTOCOL.md).

## 3.7 Rancangan Data

### Entitas

| Entitas | Isi |
|---|---|
| Group (kelompok) | `id`, `name`, `accessCode`, `packageId` (boleh kosong). |
| FileBundle (paket) | `id`, `name`, daftar `FileEntry`. |
| FileEntry (berkas) | `id`, `name`, `size`, `checksum`, `storedPath`. |

Hubungannya: satu kelompok punya nol atau satu paket. Satu paket boleh dipakai banyak kelompok (misalnya dua
kelompok dengan tugas sama). Satu paket berisi nol atau banyak berkas.

### Penyimpanan di disk

```
data/
  config.json              daftar kelompok, kode, paket, dan pemasangannya
  storage/
    pkg_7f8e9d/
      dataset.csv
      modul5.pdf
```

Contoh isi `config.json`:

```json
{
  "groups": [
    { "id": "g_1a2b3c", "name": "Kelompok 3", "accessCode": "K3X7QPMN", "packageId": "pkg_7f8e9d" }
  ],
  "packages": [
    {
      "id": "pkg_7f8e9d",
      "name": "Modul 5 + Dataset",
      "files": [
        { "id": "f_1a2b3c", "name": "dataset.csv", "size": 20971520,
          "checksum": "sha256:9f86d0...", "storedPath": "pkg_7f8e9d/dataset.csv" }
      ]
    }
  ]
}
```

Data pada sisi mahasiswa:

```
~/WeShareDownloads/
  dataset.csv              berkas yang sudah selesai
  modul5.pdf.part          unduhan yang belum selesai
  modul5.pdf.part.meta     catatan kecil: .part ini milik berkas yang mana
```

## 3.8 Rancangan Antarmuka

Tampilan dibuat terang, bersih, dan memenuhi satu jendela, dengan satu warna aksen biru. Komponen utamanya:
bilah atas berisi pill, sidebar abu terang, panel putih besar, kartu berisi baris-baris bergambar ikon, tombol
berbentuk pill, dan grafik batang. Font memakai Inter untuk teks dan JetBrains Mono untuk kode.

Aplikasi Asisten:

| Layar | Isi |
|---|---|
| Groups | Daftar kelompok: nama, status online, kode akses (bisa disalin), paket, tombol ganti paket, buat ulang kode, hapus. |
| Packages | Daftar paket dan isinya. Tombol tambah berkas, pasang ke kelompok, hapus. |
| Activity | Grafik kecepatan gabungan, kelompok yang sedang terhubung beserta progres unduhan, dan riwayat kejadian. |

Aplikasi Mahasiswa:

| Layar | Isi |
|---|---|
| Connect | Kolom alamat server dan kolom besar untuk kode akses. Pesan salah tampil di tempat, tanpa popup. |
| Daftar berkas | Nama grup dan paket, daftar berkas dengan status, progres, tombol Download, Pause, Resume. |

## 3.9 Rancangan Keamanan

Karena kode akses adalah satu-satunya penjaga, sistem diatur agar kode itu sungguh-sungguh melindungi:

- Server **tidak mengirim informasi berkas apa pun** sebelum kode benar.
- Setiap permintaan berkas diperiksa lagi: apakah `fileId` itu milik paket kelompok ini? Jika tidak, server
  menjawab "tidak ditemukan" yang sama persis seperti berkas yang memang tidak ada, jadi pihak luar tidak
  bisa menebak keberadaan berkas.
- Kode diperiksa ulang **pada setiap permintaan**. Jika asisten membuat ulang kode atau menghapus kelompok,
  sesi yang sedang berjalan langsung kehilangan akses.
- Setelah 8 kali salah memasukkan kode pada satu sambungan, sambungan ditutup.
- Nama berkas dibersihkan dari karakter berbahaya (misalnya `../`) dan **server tidak pernah membentuk jalur
  berkas dari teks yang dikirim client**. Jalur selalu diambil dari data milik server sendiri.
- Kode dibuat dari 31 karakter yang tidak membingungkan (tanpa 0, O, 1, I, L) sepanjang 8 huruf, memakai
  generator acak yang aman (`SecureRandom`).

---

# BAB 4 Implementasi

## 4.1 Lingkungan Pengembangan

| Bagian | Yang dipakai |
|---|---|
| Bahasa | Java 21 (dikompilasi dengan `--release 21`, diuji pada JDK 22) |
| Build | Maven (multi-module) |
| Tampilan | JavaFX 21.0.5 dengan CSS sendiri |
| JSON | Gson 2.11.0 |
| Tes | JUnit 5.10.2 |
| Font | Inter dan JetBrains Mono (lisensi SIL OFL), disertakan di dalam aplikasi |
| Sistem uji | macOS |

## 4.2 Struktur Proyek

```
weshare/
  pom.xml                       induk Maven
  README.md  PROTOCOL.md
  docs/                         dokumen rancangan awal
  laporan/                      laporan ini
  weshare-common/               model, protokol, utilitas, CSS, ikon, font
  weshare-server-core/          Repository, WeShareServer, ClientSession, ServerMain
  weshare-admin-app/            aplikasi Asisten
  weshare-client-app/           aplikasi Mahasiswa (dan pustaka unduh)
```

Ukuran kode (baris Java):

| Modul | Berkas | Kode utama | Kode tes |
|---|---|---|---|
| weshare-common | 9 | 327 | 42 |
| weshare-server-core | 5 | 858 | 400 |
| weshare-admin-app | 9 | 1.723 | 0 |
| weshare-client-app | 18 | 1.952 | 172 |
| **Total** | **41** | **4.860** | **614** |

### Kelas-kelas penting

| Kelas | Modul | Tugas |
|---|---|---|
| `Protocol` | common | Menulis dan membaca pesan JSON berawalan panjang 4 byte. |
| `Checksums`, `Ids`, `FileNames`, `Format` | common | SHA-256, pembuat kode dan id, pembersih nama berkas, format ukuran dan kecepatan. |
| `Repository` | server-core | Menyimpan dan memuat `config.json`, mengelola kelompok, paket, dan berkas. Aman untuk banyak thread. |
| `WeShareServer` | server-core | Membuka `ServerSocket`, menerima sambungan, menjalankan sesi. |
| `ClientSession` | server-core | Melayani satu sambungan: `AUTH`, `LIST`, `DOWNLOAD`, `CLOSE`. |
| `ServerEventListener` | server-core | Antarmuka pemberi kabar kejadian ke tampilan. |
| `AdminModel` | admin-app | Menampung data yang dilihat tampilan dan menjembatani kejadian server ke thread JavaFX. |
| `GroupsView`, `PackagesView`, `ActivityView` | admin-app | Tiga layar utama Asisten. |
| `Connection`, `PackageSession` | client-app | Sambungan ke server dan sambungan "hadir" selama masuk. |
| `Downloader`, `LocalFiles` | client-app | Mengunduh dan melanjutkan berkas, mengelola `.part`. |
| `FileRow` | client-app | Mesin status satu berkas (belum mulai, mengunduh, dijeda, selesai, gagal). |

## 4.3 Implementasi Masalah 1: Kode Akses per Kelompok

### Membuat kode

`Ids.newAccessCode` mengambil 8 karakter acak dari huruf dan angka yang tidak membingungkan, dan mengulang
jika ternyata sudah dipakai kelompok lain.

```java
public static final String CODE_ALPHABET = "ABCDEFGHJKMNPQRSTUVWXYZ23456789";
public static final int CODE_LENGTH = 8;
```

### Memeriksa kode pada setiap permintaan

Saat mahasiswa mengirim `AUTH`, server mencari kelompok dengan kode itu. Setelahnya, **setiap** `LIST` dan
`DOWNLOAD` melewati `requireAuth()`, yang memeriksa ulang ke data terbaru:

```java
private Group requireAuth() throws IOException {
    if (groupId == null) {
        sendError("Not authenticated");
        return null;
    }
    Optional<Group> g = repo.findGroup(groupId);
    if (g.isEmpty() || !g.get().accessCode().equals(authedCode)) {
        sendError("Access code is no longer valid");
        return null;
    }
    return g.get();
}
```

Akibatnya, jika kode dibuat ulang atau kelompok dihapus, mahasiswa yang sedang terhubung ditolak pada
permintaan berikutnya.

### Membatasi berkas ke paket kelompok

Pada `handleDownload`, `fileId` hanya dicari **di dalam paket milik kelompok itu**. Berkas di luar paket dan
berkas yang tidak ada diberi jawaban yang sama, yaitu `FILE_NOT_FOUND`:

```java
Optional<FileEntry> entryOpt = fileId == null || g.packageId() == null
        ? Optional.empty()
        : repo.verifyForServing(g.packageId(), fileId);
if (entryOpt.isEmpty()) {
    fileError(fileId, Protocol.FILE_NOT_FOUND);
    return;
}
```

## 4.4 Implementasi Masalah 2: TCP Socket, Stream I/O, dan Multithreading

### Satu sambungan, satu virtual thread

Pada `WeShareServer`, jalur penerima menerima socket lalu menyerahkannya ke executor virtual thread:

```java
executor = Executors.newVirtualThreadPerTaskExecutor();
...
Socket socket = ss.accept();
ClientSession session = new ClientSession(this, socket, sessionIds.incrementAndGet());
executor.execute(session);
```

Setiap `ClientSession` punya aliran masuk dan keluarnya sendiri (dibungkus buffer), membaca satu permintaan,
menjawab, lalu mengulang sampai client pergi. Jika terjadi kesalahan, `try/catch` pada sesi itu
membersihkan sumber daya dan memberi tahu tampilan bahwa client terputus, tanpa mengganggu sesi lain.

### Mengirim berkas dengan Stream I/O

Berkas dibaca dan dikirim sepotong demi sepotong memakai buffer 64 KB. Berkas tidak pernah dimuat utuh ke
memori:

```java
byte[] buf = new byte[Protocol.STREAM_BUFFER];   // 64 KB
try (RandomAccessFile raf = new RandomAccessFile(path.toFile(), "r")) {
    raf.seek(offset);
    while (pos < total) {
        int want = (int) Math.min(buf.length, total - pos);
        int n = raf.read(buf, 0, want);
        if (n < 0) throw new EOFException("Source file shrank while streaming");
        out.write(buf, 0, n);
        pos += n;
        ...
    }
    out.flush();
}
```

### Tidak ada penguncian saat mengirim

`Repository` hanya memakai kunci saat membaca atau menulis `config.json`. Saat mengirim berkas, setiap sesi
membuka `RandomAccessFile` miliknya sendiri, sehingga tidak ada kunci global yang membuat unduhan antre.

### Pembatas kecepatan untuk demo

Agar mudah memperagakan resume, aplikasi asisten punya pembatas kecepatan per unduhan (512 KB/s, 2 MB/s, 10
MB/s, atau mati). Pembatas ini menghitung jatah dari saat pengaturan terakhir diubah, jadi perubahan
langsung terasa walaupun diubah di tengah unduhan.

## 4.5 Implementasi Masalah 3: Resume Download

Resume bekerja dengan kerja sama dua sisi.

### Sisi client: offset dibaca dari disk

Setiap kali mulai atau melanjutkan, client membaca **ukuran berkas `.part` saat itu juga**. Tidak ada angka
yang diingat di memori:

```java
// The resume offset: re-read from disk at request time, never a cached counter.
long offset = LocalFiles.partialSize(dir, info);

JsonObject req = Protocol.message(Protocol.DOWNLOAD);
req.addProperty("fileId", info.fileId());
req.addProperty("offset", offset);
if (expectedChecksum != null) req.addProperty("expectedChecksum", expectedChecksum);
```

Karena itu, resume tetap berhasil walaupun aplikasi sempat ditutup lalu dibuka lagi, sebab satu-satunya hal
yang dibutuhkan adalah berkas `.part` di disk.

Data yang datang ditambahkan di ujung `.part`:

```java
try (RandomAccessFile raf = new RandomAccessFile(part.toFile(), "rw")) {
    raf.setLength(offset);   // buang ekor yang mungkin rusak
    raf.seek(offset);
    while (received < remaining) {
        int n = c.in.read(buf, 0, (int) Math.min(buf.length, remaining - received));
        if (n < 0) throw new EOFException("Connection closed mid-transfer");
        raf.write(buf, 0, n);
        received += n;
        ...
    }
}
```

### Sisi server: loncat ke offset

Server memeriksa permintaan lebih dulu, lalu meloncat ke posisi itu dengan `raf.seek(offset)` (lihat kode di
bagian 4.4), dan hanya mengirim sisanya. Pemeriksaannya:

1. Berkas harus milik paket kelompok (kalau tidak, `FILE_NOT_FOUND`).
2. Checksum yang diingat client harus sama dengan checksum berkas sekarang (kalau tidak, `SOURCE_CHANGED`).
3. Offset harus antara 0 dan ukuran berkas (kalau tidak, `INVALID_OFFSET`).
4. Jika offset sama dengan ukuran berkas, berkas sudah lengkap. Server cukup mengirim `FILE_START` lalu
   `FILE_END` tanpa byte tambahan.

### Berkas berubah di tengah jalan

Jika asisten mengganti berkas di server saat unduhan masih setengah jalan, melanjutkan begitu saja akan
menghasilkan berkas campuran yang rusak. WeShare mencegahnya di dua tempat:

- **Server** membandingkan ukuran dan waktu ubah berkas dengan catatan terakhir. Jika berbeda, checksum
  dihitung ulang dan datanya diperbarui. Lalu `expectedChecksum` dari client dibandingkan, dan jika berbeda
  server menjawab `SOURCE_CHANGED`.
- **Client** yang menerima `SOURCE_CHANGED` menghapus `.part` dan mengulang dari nol, sekali saja.

Selain itu, ada berkas kecil `.part.meta` yang mencatat checksum berkas asal `.part`. Jika ada dua berkas
bernama sama tetapi isinya beda (misalnya dari paket berbeda), `.part` yang salah tidak akan dilanjutkan.

### Pemeriksaan akhir

Setelah semua byte diterima, client menghitung SHA-256 berkas, membandingkannya dengan checksum dari server,
lalu **baru** mengganti nama `.part` menjadi nama asli. Jika tidak cocok, `.part` dipertahankan dan mahasiswa
diminta mencoba lagi. Berkas rusak tidak pernah diterima begitu saja.

## 4.6 Penyimpanan Data

`Repository` menyimpan seluruh data ke `config.json` setiap kali ada perubahan. Cara menulisnya aman:
data ditulis ke berkas sementara, lalu berkas sementara itu diganti menjadi `config.json` dalam satu langkah
(atomic move). Jadi bila komputer mati saat menulis, `config.json` tidak akan setengah rusak.

Saat berkas ditambahkan ke paket, salinannya disimpan di `data/storage/<paket>/`, jadi asisten boleh
menghapus atau memindahkan berkas aslinya. Checksum dihitung satu kali saat itu dan disimpan, tidak dihitung
ulang setiap ada permintaan.

## 4.7 Implementasi Antarmuka

Seluruh gaya ada di satu berkas CSS bersama (`weshare.css`) yang dipakai kedua aplikasi, jadi tampilan
konsisten. Ikon digambar dari data path SVG. Semua pekerjaan jaringan berjalan di thread latar, dan hasilnya
dikirim kembali ke thread tampilan, sehingga layar tidak pernah membeku.

Hal-hal yang disengaja agar nyaman dipakai:

- Kode akses tampil dengan font monospace dan ada tombol salin.
- Tombol yang berbahaya (hapus, buat ulang kode) memakai konfirmasi dua langkah di tempat, tanpa popup.
- Setiap daftar yang kosong punya keadaan kosong yang ramah, lengkap dengan tombol tindakan.
- Saat resume, bar progres langsung terisi sampai titik lanjutan, bukan mulai dari nol.
- Pesan kesalahan ditulis dengan bahasa manusia, misalnya "Can't reach the server" atau
  "Connection lost - you can resume".

### Tangkapan layar

**Aplikasi Asisten: daftar kelompok**

![Groups](../docs/images/admin-groups.png)

**Aplikasi Asisten: paket dan berkas**

![Packages](../docs/images/admin-packages.png)

**Aplikasi Asisten: aktivitas langsung dengan grafik kecepatan**

![Activity](../docs/images/admin-activity.png)

**Aplikasi Mahasiswa: layar masuk**

![Connect](../docs/images/client-connect.png)

**Aplikasi Mahasiswa: mengunduh berkas**

![Downloading](../docs/images/client-downloading.png)

## 4.8 Cara Membangun dan Menjalankan

Kebutuhan: Java 21 atau lebih baru dan Maven 3.9 atau lebih baru.

```bash
mvn clean package                                              # build dan jalankan semua tes
java -jar weshare-admin-app/target/weshare-admin-app.jar       # aplikasi Asisten (server nyala di port 5050)
java -jar weshare-client-app/target/weshare-client-app.jar     # aplikasi Mahasiswa
```

Pilihan tambahan untuk aplikasi Asisten: `--port 5099` (ganti port), `--data folder` (ganti folder data),
dan `-Dweshare.host=192.168.1.42` (paksa alamat yang ditampilkan).

Server juga bisa dijalankan tanpa tampilan: `java -cp weshare-admin-app/target/weshare-admin-app.jar com.weshare.server.ServerMain 5050 data`.

## 4.9 Pengujian

### Cara pengujian

Ada **24 tes otomatis** (4 di common, 11 di server-core, 9 di client-app) yang semuanya lulus pada
`mvn clean package`. Tes server tidak memanggil kode server secara langsung. Tes memakai **socket sungguhan**
dan berbicara dengan format pesan yang asli, sehingga yang diuji adalah protokol yang sebenarnya.

### Hasil per skenario

| No | Skenario | Hasil | Keterangan |
|---|---|---|---|
| 1 | Pembatasan kode akses | Lulus | Dua kelompok melihat daftar berbeda. Kode salah ditolak tanpa bocor data. `LIST` sebelum masuk ditolak. `fileId` milik paket lain dijawab `FILE_NOT_FOUND`. Kode yang dibuat ulang langsung tidak berlaku pada sesi yang sedang berjalan. |
| 2 | Banyak unduhan bersamaan | Lulus | 12 unduhan paralel @ 12 MB (batas 6 MB/s per sesi) selesai dalam 2,1 detik. Jika berurutan butuh sekitar 24 detik. Sesi paling lambat tetap 6,0 MB/s. Sambungan baru saat beban penuh dilayani dalam 1 ms. Semua checksum benar. |
| 3 | Resume setelah koneksi putus | Lulus | Berkas hasil resume memiliki checksum yang sama dengan unduhan tanpa gangguan dan dengan checksum di `config.json`. |
| 4 | Resume setelah aplikasi ditutup | Lulus | Hanya berkas `.part` yang bertahan. Offset dibaca dari disk. Hasil identik. |
| 5 | Berkas berubah saat resume | Lulus | Server menjawab `SOURCE_CHANGED`. Client mengulang dari nol dan selesai dengan checksum baru. Pergantian berkas bahkan yang berukuran sama pun terdeteksi. |
| 6 | Berkas sudah lengkap diminta lagi | Lulus | Server mengirim `FILE_START` dan `FILE_END` tanpa byte. Client tidak error dan tidak menunggu. `INVALID_OFFSET` untuk offset negatif atau terlalu besar. |
| 7 | Data bertahan setelah server restart | Lulus | Kelompok, kode, paket, dan pemasangan sama persis. Kode lama tetap bisa masuk. |
| 8 | Kualitas pesan kesalahan | Lulus | Server tidak ditemukan, kode salah, dan koneksi putus masing-masing memberi pesan yang jelas. |

Selain itu, tes kecil memeriksa generator kode (unik, karakter benar), pembersih nama berkas, format ukuran,
dan klien yang menolak `.part` rusak.

### Yang belum diuji

Pengujian tampilan baru sebatas membuka kedua aplikasi dan melihat tangkapan layar tiap layar. Klik pada
dialog, pemilih folder, dan tombol-tombol satu per satu belum diuji secara otomatis. Aplikasi juga belum diuji
di Windows dan Linux.

## 4.10 Kendala yang Dihadapi dan Solusinya

| Kendala | Penyebab | Solusi |
|---|---|---|
| Ukuran berkas tampil "1,00 MB" dengan koma pada komputer berbahasa tertentu. | Format angka mengikuti bahasa komputer. | Format dipaksa memakai titik desimal (`Locale.ROOT`). |
| Pembatas kecepatan membuat unduhan macet jika dinyalakan di tengah transfer. | Jatah dihitung dari rata-rata sejak awal sesi, sehingga server "tidur" untuk mengejar rata-rata. | Jatah dihitung ulang dari saat pengaturan berubah. Kecepatan yang tampil juga diganti menjadi kecepatan terkini. |
| Jar gagal jalan dengan pesan "Unresolved compilation problems". | Kompilator editor menimpa hasil build Maven. | Build ulang dengan `mvn clean package`. |
| Jar tunggal hanya cocok untuk satu sistem operasi. | Komponen asli JavaFX berbeda tiap OS. | Dicatat di README: bangun ulang di OS tujuan, atau pakai `mvn javafx:run`. |

---

# BAB 5 Penutup

## 5.1 Kesimpulan

WeShare berhasil dibuat sebagai aplikasi client-server berbasis Java untuk membagikan berkas praktikum di
jaringan lokal. Jawaban atas tiga rumusan masalah:

1. **Kode akses per kelompok.** Setiap kelompok punya kode unik 8 karakter. Server memeriksa kode dan batas paket
   pada setiap permintaan, sehingga mahasiswa hanya dapat melihat dan mengunduh paket kelompoknya. Kode
   yang dibuat ulang langsung tidak berlaku, bahkan pada sesi yang sedang terhubung.
2. **TCP Socket, Stream I/O, dan multithreading.** Server memakai `ServerSocket`, satu virtual thread untuk
   setiap sambungan, dan pengiriman berkas dengan buffer 64 KB tanpa penguncian global. Pengujian dengan 12
   unduhan paralel membuktikan unduhan tidak saling menunggu.
3. **Resume download.** Offset selalu dibaca dari ukuran berkas `.part` di disk, dan server loncat ke posisi
   itu dengan `seek`. Berkas hasil resume terbukti identik (checksum sama) dengan unduhan tanpa gangguan, baik
   setelah koneksi putus maupun setelah aplikasi ditutup dan dibuka lagi.

Selain itu, aplikasi dilengkapi pemeriksaan SHA-256, deteksi berkas yang berubah, penyimpanan yang tahan
mati listrik, pemantauan langsung untuk asisten, dan tampilan yang rapi.

## 5.2 Keterbatasan

- Hanya untuk jaringan lokal, tanpa enkripsi dan tanpa akun pengguna.
- Hanya satu arah (asisten ke mahasiswa). Belum ada unggah.
- Belum ada pembatalan atau pengunduhan dalam antrean yang diatur prioritasnya.
- Pengujian tampilan belum menyeluruh, dan belum diuji di Windows serta Linux.
- Jar siap-jalan hanya cocok untuk sistem operasi tempat ia dibuat.

## 5.3 Saran Pengembangan

- Menambahkan enkripsi (TLS) bila akan dipakai di luar jaringan lokal.
- Menambahkan fitur unggah, misalnya agar mahasiswa mengumpulkan laporan.
- Menambahkan batas waktu berlakunya kode akses (misalnya hanya aktif selama sesi praktikum).
- Menambahkan pengujian tampilan otomatis dan menguji pada Windows serta Linux.
- Membuat paket instalasi per sistem operasi agar tidak perlu menginstal Java dan Maven secara manual.

---

# Lampiran

## Lampiran A. Daftar Dokumen Pendukung

| Dokumen | Isi |
|---|---|
| [`../README.md`](../README.md) | Ringkasan proyek dan cara menjalankan. |
| [`../PROTOCOL.md`](../PROTOCOL.md) | Aturan protokol lengkap. |
| [`../docs/00-overview.md`](../docs/00-overview.md) sampai [`07-build-and-run.md`](../docs/07-build-and-run.md) | Rancangan awal: gambaran, kebutuhan, arsitektur, protokol, data, tampilan, rencana tes, build. |
| [`../docs/08-test-results.md`](../docs/08-test-results.md) | Catatan hasil tes. |
| [`prompt-use-case-diagram.md`](prompt-use-case-diagram.md) | Prompt untuk membuat gambar use case diagram. |

## Lampiran B. Contoh Pesan Protokol

Permintaan unduhan yang dilanjutkan dari byte ke-4.194.304:

```json
{ "type": "DOWNLOAD", "fileId": "f_1a2b3c", "offset": 4194304, "expectedChecksum": "sha256:..." }
```

Jawaban server:

```json
{ "type": "FILE_START", "fileId": "f_1a2b3c", "totalSize": 20971520, "offset": 4194304, "checksum": "sha256:..." }
```

Setelah pesan ini, server langsung mengirim `20971520 - 4194304 = 16777216` byte mentah, lalu:

```json
{ "type": "FILE_END", "fileId": "f_1a2b3c", "checksum": "sha256:..." }
```

## Lampiran C. Skenario Demo Singkat

1. Siapkan berkas besar: `head -c 300000000 /dev/urandom > dataset.csv`.
2. Jalankan aplikasi Asisten. Buat paket, tambahkan berkas, buat dua kelompok, lalu pasang paket.
3. Pada menu Activity, atur **Demo speed limit** ke 2 MB/s.
4. Jalankan aplikasi Mahasiswa. Masuk dengan kode kelompok, lalu Download.
5. Saat sekitar 30 persen, tekan Pause. Status menjadi "Paused at 30%".
6. Tekan Resume. Bar progres langsung terisi 30 persen dan lanjut.
7. Bandingkan hasilnya: `shasum -a 256 dataset.csv ~/WeShareDownloads/dataset.csv`. Kedua hash harus sama.
