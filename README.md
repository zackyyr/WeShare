![WeShare](docs/images/banner.png)

# WeShare

WeShare adalah aplikasi Java untuk membagikan file praktikum lewat jaringan lokal (satu Wi-Fi atau satu LAN).
Asisten membuat kelompok, memberi tiap kelompok sebuah kode akses, lalu memasang paket file ke kelompok itu.
Mahasiswa cukup memasukkan alamat server dan kode, lalu mengunduh file milik kelompoknya saja.

Proyek ini dibuat untuk praktikum Pemrograman Internet. Isinya dua aplikasi desktop (JavaFX) dan satu server
yang memakai TCP Socket, Stream I/O, dan multithreading.

## Kenapa WeShare

Dalam praktikum, asisten sering membagikan file yang berbeda ke tiap kelompok. WeShare menjawab tiga masalah:

1. **Salah ambil file.** Setiap kelompok punya kode akses sendiri. Dengan kode itu, mahasiswa hanya melihat
   paket yang ditentukan asisten. Kode kelompok lain tidak bisa dipakai untuk mengintip.
2. **Unduhan saling menghambat.** Server melayani banyak mahasiswa sekaligus. Unduhan yang lambat tidak
   membuat unduhan lain ikut lambat.
3. **Koneksi putus, unduh lagi dari awal.** WeShare mengingat bagian yang sudah tersimpan. Setelah koneksi
   kembali, unduhan lanjut dari bagian terakhir, tidak mulai dari nol.

## Tampilan

Aplikasi Asisten:

![Daftar kelompok](docs/images/admin-groups.png)

![Aktivitas langsung](docs/images/admin-activity.png)

Aplikasi Mahasiswa:

![Layar masuk](docs/images/client-connect.png)

![Mengunduh file](docs/images/client-downloading.png)

## Yang perlu disiapkan

- Java 21 atau lebih baru
- Maven 3.9 atau lebih baru (di Mac: `brew install maven`)
- Koneksi internet hanya saat build pertama (untuk mengunduh library). Setelah itu aplikasi jalan tanpa internet.

## Cara menjalankan

Build satu kali:

```bash
mvn clean package
```

Jalankan aplikasi Asisten (server otomatis menyala di port 5050):

```bash
java -jar weshare-admin-app/target/weshare-admin-app.jar
```

Jalankan aplikasi Mahasiswa (di laptop yang sama atau laptop lain):

```bash
java -jar weshare-client-app/target/weshare-client-app.jar
```

Pilihan tambahan untuk aplikasi Asisten:

- `--port 5099` memakai port lain, misalnya kalau 5050 sudah dipakai.
- `--data folder-saya` menyimpan data di folder lain. Bawaannya folder `data` di tempat aplikasi dijalankan.
- `-Dweshare.host=192.168.1.42` memaksa alamat yang ditampilkan, berguna kalau laptop punya banyak kartu jaringan.
  Contoh: `java -Dweshare.host=192.168.1.42 -jar weshare-admin-app/target/weshare-admin-app.jar`

Cara lain saat mengembangkan: masuk ke folder `weshare-admin-app` atau `weshare-client-app`, lalu jalankan `mvn javafx:run`.

Catatan: file jar hanya membawa komponen JavaFX untuk sistem operasi tempat file itu dibuat. Untuk Windows atau
Linux, jalankan `mvn clean package` di komputer tersebut.

## Cara pakai

### Sebagai Asisten

1. Buka aplikasi. Lihat alamat server di bagian atas, misalnya `192.168.1.42:5050`. Alamat ini yang diberikan ke mahasiswa.
2. Buka menu **Packages**, klik **New package**, beri nama, lalu klik **Add files** untuk memilih file.
3. Buka menu **Groups**, klik **New group**. Kode akses dibuat otomatis. Klik ikon salin untuk menyalinnya.
4. Klik **Assign** pada kelompok untuk memilih paket yang boleh mereka lihat.
5. Buka menu **Activity** untuk melihat siapa yang sedang terhubung dan apa yang sedang diunduh.

Kalau kode bocor, klik ikon panah melingkar untuk membuat kode baru. Kode lama langsung tidak berlaku.

### Sebagai Mahasiswa

1. Buka aplikasi.
2. Isi **Server address** dengan alamat dari asisten, lalu isi **Access code** dengan kode kelompok.
3. Klik **Connect**. Daftar file kelompok kamu akan muncul.
4. Klik **Download** pada file. Klik **Pause** kapan saja untuk berhenti.
5. Klik **Resume** untuk melanjutkan. Unduhan lanjut dari bagian terakhir yang tersimpan.

File hasil unduhan ada di folder `~/WeShareDownloads` (bisa diganti lewat **Download folder**).
File yang belum selesai berakhiran `.part`.

## Contoh demo (menunjukkan resume)

1. Siapkan file besar, misalnya: `head -c 300000000 /dev/urandom > dataset.csv`
2. Di aplikasi Asisten, buat paket, tambahkan file itu, buat kelompok, lalu pasang paketnya.
3. Buka menu **Activity**, atur **Demo speed limit** ke **2 MB/s** supaya file tidak selesai terlalu cepat.
4. Di aplikasi Mahasiswa, masuk dengan kode kelompok lalu klik **Download**.
5. Saat sekitar 30 persen, klik **Pause**. Status berubah menjadi "Paused at 30%".
6. Klik **Resume**. Bar langsung terisi 30 persen, tidak mulai dari nol.
7. Coba juga klik **Stop server** di aplikasi Asisten saat unduhan berjalan. Mahasiswa melihat
   "Connection lost - you can resume". Nyalakan server lagi, lalu klik **Resume**.
8. Cek file tidak rusak: `shasum -a 256 dataset.csv ~/WeShareDownloads/dataset.csv`. Kedua hasilnya harus sama.

## Isi proyek

| Folder | Fungsi |
|---|---|
| `weshare-common` | Model data, format pesan, checksum, tampilan bersama (CSS, ikon, font) |
| `weshare-server-core` | Server: terima koneksi, cek kode, kirim file, simpan data |
| `weshare-admin-app` | Aplikasi Asisten (memakai server di dalamnya) |
| `weshare-client-app` | Aplikasi Mahasiswa (hanya bicara ke server lewat jaringan) |
| `docs` | Dokumen rancangan, aturan protokol, rencana tes, dan hasil tes |

Server juga bisa dijalankan tanpa tampilan:
`java -cp weshare-admin-app/target/weshare-admin-app.jar com.weshare.server.ServerMain 5050 data`

## Cara kerja singkat

- Komunikasi memakai TCP. Pesan kecil berbentuk JSON dengan awalan panjang 4 byte. Isi file dikirim apa adanya (byte mentah).
- Urutannya: kirim kode (`AUTH`), minta daftar (`LIST`), minta file (`DOWNLOAD` dengan nomor file dan posisi awal).
- Untuk resume, posisi awal diambil dari ukuran asli file `.part` di disk, bukan dari ingatan aplikasi.
  Server lalu loncat ke posisi itu dan hanya mengirim sisanya.
- Setiap sambungan berjalan di thread sendiri (virtual thread Java 21), jadi satu unduhan tidak menahan yang lain.
- Setelah selesai, aplikasi mahasiswa mengecek SHA-256 file sebelum menandainya selesai.
- Kalau file di server diganti saat unduhan masih setengah jalan, server mendeteksinya dan unduhan diulang dari nol
  supaya file tidak rusak.

Aturan lengkap ada di [PROTOCOL.md](PROTOCOL.md).

## Tes

```bash
mvn test
```

Ada 24 tes otomatis. Tes server memakai socket sungguhan dan bicara dengan format asli. Hasilnya dicatat di
[docs/08-test-results.md](docs/08-test-results.md).

## Batasan

- Hanya untuk jaringan lokal. Tidak ada enkripsi (TLS) dan tidak ada akun pengguna. Kode akses adalah satu-satunya penjaga.
- Hanya satu arah: dari asisten ke mahasiswa. Belum ada unggah file.
- Pengujian tampilan baru sebatas membuka aplikasi dan melihat tangkapan layar. Belum diuji di Windows dan Linux.

## Dokumen lain

- [Gambaran proyek](docs/00-overview.md)
- [Kebutuhan](docs/01-requirements.md)
- [Arsitektur](docs/02-architecture.md)
- [Aturan protokol](docs/03-protocol.md)
- [Model data](docs/04-data-model.md)
- [Panduan tampilan](docs/05-ui-ux-guidelines.md)
- [Rencana tes](docs/06-test-plan.md)
- [Build dan jalankan](docs/07-build-and-run.md)
- [Hasil tes](docs/08-test-results.md)

## Lisensi font

Font Inter dan JetBrains Mono yang ikut di dalam aplikasi memakai lisensi SIL Open Font License 1.1.
