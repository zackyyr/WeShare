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

Dalam kegiatan praktikum, asisten harus membagikan banyak jenis berkas kepada mahasiswa, misalnya modul, paket
soal, dataset, dan templat laporan. Pada kegiatan tertentu, setiap kelompok bahkan mendapat paket berkas yang
**berbeda** sesuai tugasnya masing-masing. Pembagian berkas ini kelihatannya sepele, tetapi di lapangan sering
menjadi sumber masalah yang menyita waktu di awal praktikum.

Selama ini berkas biasanya dibagikan lewat satu tempat bersama, seperti satu grup chat atau satu folder
bersama. Masalah pertama muncul karena semua paket berada di tempat yang sama. Kelompok A bisa tidak sengaja
mengunduh paket kelompok B, dan asisten harus memeriksa satu per satu apakah setiap kelompok sudah memegang
berkas yang benar. Masalah kedua muncul saat praktikum dimulai. Semua kelompok mengunduh pada waktu yang hampir
bersamaan, sehingga jika server hanya melayani satu orang pada satu waktu, kelompok lain harus menunggu giliran
dan satu unduhan yang lambat bisa menghambat semuanya.

Masalah ketiga berkaitan dengan koneksi. Berkas seperti dataset bisa berukuran ratusan megabyte. Kalau koneksi
Wi-Fi putus di tengah jalan dan aplikasi tidak mengingat bagian yang sudah tersimpan, mahasiswa terpaksa
mengunduh ulang dari nol. Hal ini membuang waktu dan memperlambat persiapan praktikum, apalagi jika jaringan
laboratorium sedang ramai.

Karena itu dibuatlah **WeShare**, yaitu aplikasi distribusi berkas praktikum berbasis Java dengan arsitektur
client-server pada jaringan lokal. Setiap kelompok mendapat **kode akses** untuk melihat dan mengunduh paket
yang sudah ditetapkan asisten. Aplikasi memakai **TCP Socket** dan **Stream I/O** untuk mengirim berkas, serta
**multithreading** agar server dapat melayani banyak mahasiswa sekaligus. WeShare juga memiliki fitur
**resume**, yaitu melanjutkan unduhan dari bagian terakhir yang sudah tersimpan setelah koneksi kembali.

## 1.2 Rumusan Masalah

Berdasarkan latar belakang di atas, rumusan masalah dalam proyek ini adalah sebagai berikut.

1. Bagaimana membuat kode akses untuk setiap kelompok, sehingga mahasiswa hanya dapat mengunduh paket milik
   kelompoknya?
2. Bagaimana menerapkan TCP Socket, Stream I/O, dan multithreading di Java agar server dapat melayani
   beberapa unduhan secara bersamaan?
3. Bagaimana melanjutkan unduhan dari bagian terakhir yang sudah tersimpan ketika koneksi terputus sebelum
   transfer selesai?

## 1.3 Tujuan

Tujuan proyek ini mengikuti ketiga rumusan masalah tersebut.

1. Membuat mekanisme kode akses per kelompok yang mengatur pembagian paket sesuai tugas.
2. Membuat server berbasis TCP Socket, Stream I/O, dan multithreading yang sanggup melayani banyak unduhan
   sekaligus.
3. Membuat fitur resume berdasarkan jumlah byte yang sudah tersimpan di perangkat mahasiswa, sehingga
   unduhan bisa lanjut setelah koneksi kembali.

## 1.4 Manfaat

Bagi asisten, WeShare menghilangkan kebutuhan memeriksa satu per satu apakah setiap kelompok memegang berkas
yang benar, karena pembagian paket sudah diatur lewat kode akses. Asisten juga dapat melihat secara langsung
kelompok mana yang sedang terhubung dan berapa jauh unduhan mereka berjalan.

Bagi mahasiswa, aplikasi ini hanya menampilkan berkas milik kelompoknya sehingga tidak membingungkan. Jika
koneksi putus di tengah unduhan, mahasiswa cukup menekan tombol lanjut tanpa harus mengulang dari awal. Dari sisi
pembelajaran, proyek ini menjadi contoh nyata penerapan socket, stream, thread, dan protokol komunikasi buatan
sendiri.

## 1.5 Batasan Masalah

Proyek ini sengaja dibatasi agar tetap sederhana dan fokus. Aplikasi hanya dipakai di **jaringan lokal** (satu
Wi-Fi atau satu LAN), bukan di internet. Tidak ada akun pengguna, karena **kode akses itu sendiri yang menjadi
kunci** dan berlaku per kelompok. Pengiriman hanya berjalan satu arah, dari asisten ke mahasiswa, sehingga
mahasiswa tidak dapat mengunggah berkas.

Dari sisi teknis, aplikasi tidak memakai server database. Data disimpan dalam berkas JSON dan folder biasa agar
mudah dipasang di komputer laboratorium tanpa internet. Komunikasi memakai TCP biasa tanpa enkripsi (TLS) karena
penggunaannya terbatas di jaringan lokal.

## 1.6 Istilah yang Dipakai

Agar laporan mudah dibaca, beberapa istilah yang sering muncul dirangkum pada Tabel 1.1 berikut.

**Tabel 1.1** Istilah yang dipakai dalam laporan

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

Berdasarkan Tabel 1.1, istilah-istilah tersebut terbagi menjadi tiga kelompok, yaitu peran (asisten, mahasiswa,
kelompok), data (paket, kode akses, checksum, berkas `.part`), dan konsep teknis (server, client, socket, thread,
offset). Istilah-istilah ini akan dipakai konsisten di seluruh bab berikutnya.

---

# BAB 2 Dasar Teori Singkat

Bab ini menjelaskan konsep-konsep yang dipakai dalam WeShare dengan bahasa yang sederhana.

## 2.1 Arsitektur Client-Server

Pada arsitektur client-server ada dua peran. **Server** menunggu dan melayani permintaan, sedangkan **client**
mengirim permintaan. Pada WeShare, server berjalan di komputer asisten dan setiap laptop mahasiswa menjalankan
client. Client menyambung ke server memakai alamat IP dan port, misalnya `192.168.1.42:5050`.

## 2.2 TCP Socket

TCP adalah cara mengirim data lewat jaringan dengan jaminan **urutannya benar dan tidak ada yang hilang**. Di
Java, sisi server memakai `ServerSocket` untuk menunggu sambungan masuk, dan sisi client memakai `Socket` untuk
menyambung. Setelah tersambung, kedua sisi dapat saling mengirim data seperti membaca dan menulis berkas.

## 2.3 Stream I/O

Stream adalah aliran data. Di Java, data dibaca dengan `InputStream` dan ditulis dengan `OutputStream`. Untuk
berkas besar, berkas **tidak boleh dimuat sekaligus ke memori**. Karena itu WeShare membacanya sepotong demi
sepotong (64 KB per putaran) lalu langsung mengirimnya. Dengan cara ini, berkas 1 GB pun tidak membuat memori
penuh.

## 2.4 Multithreading dan Virtual Thread

Jika server hanya punya satu jalur kerja, ia hanya dapat melayani satu mahasiswa pada satu waktu. Dengan
**multithreading**, setiap mahasiswa dilayani di jalurnya sendiri sehingga unduhan satu orang tidak menghalangi
orang lain. WeShare memakai **virtual thread** dari Java 21. Virtual thread sangat ringan, sehingga server boleh
membuat satu thread untuk setiap koneksi tanpa takut kehabisan sumber daya.

## 2.5 Resume Download

Resume berarti melanjutkan unduhan dari titik terakhir, dan untuk itu diperlukan kerja sama dua pihak. Client
harus menyimpan bagian yang sudah diterima (di berkas `.part`), dan server harus mampu **meloncat** ke posisi
tertentu di berkas (`RandomAccessFile.seek()`) lalu hanya mengirim sisanya. Posisi lanjutan (offset) selalu
dihitung dari **ukuran berkas `.part` yang sebenarnya di disk**, bukan dari angka di memori, sehingga tetap
benar walaupun aplikasi sempat ditutup.

## 2.6 Checksum SHA-256

SHA-256 mengubah isi berkas menjadi deretan karakter unik. Jika satu byte saja berubah, hasilnya jauh berbeda.
WeShare memakainya untuk memastikan berkas hasil unduhan **sama persis** dengan aslinya, dan untuk mendeteksi
kalau berkas di server sudah diganti di tengah jalan.

## 2.7 JSON dan JavaFX

**JSON** adalah format teks untuk menulis data terstruktur. WeShare memakainya untuk pesan kecil antara client
dan server, serta untuk menyimpan data. **JavaFX** adalah pustaka Java untuk membuat aplikasi desktop bergambar
(tombol, kartu, dan sebagainya). Kedua aplikasi WeShare dibuat dengan JavaFX.

---

# BAB 3 Perancangan Sistem

## 3.1 Gambaran Umum

WeShare terdiri dari tiga bagian yang bekerja bersama. **Aplikasi Asisten** dipakai asisten untuk membuat
kelompok, membuat paket, memasang paket ke kelompok, dan memantau unduhan, dan server ada di dalam aplikasi
ini. **Server** bertugas menerima sambungan, memeriksa kode akses, serta mengirim daftar berkas dan isi berkas.
**Aplikasi Mahasiswa** dipakai mahasiswa untuk masuk dengan kode, melihat berkas, lalu mengunduh, menjeda, dan
melanjutkan.

Ada dua pihak yang berinteraksi dengan sistem. Peran keduanya dirangkum pada Tabel 3.1.

**Tabel 3.1** Aktor dalam sistem

| Aktor | Peran |
|---|---|
| **Asisten** | Menyalakan server, mengelola kelompok dan paket, memantau aktivitas. |
| **Mahasiswa** | Masuk dengan kode akses, melihat dan mengunduh berkas kelompoknya, menjeda dan melanjutkan unduhan. |

Berdasarkan Tabel 3.1, asisten berperan sebagai pengelola yang mengatur isi dan akses, sedangkan mahasiswa
berperan sebagai pengguna akhir yang hanya mengambil berkas. Pembagian peran yang tegas ini menjadi dasar
perancangan use case pada subbab 3.3.

## 3.2 Kebutuhan Sistem

Kebutuhan sistem dibagi menjadi kebutuhan fungsional, yaitu apa yang harus bisa dilakukan sistem, dan
kebutuhan non-fungsional, yaitu bagaimana sistem harus bekerja. Kebutuhan fungsional ditunjukkan pada Tabel 3.2.

**Tabel 3.2** Kebutuhan fungsional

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

Berdasarkan Tabel 3.2, terdapat delapan kebutuhan fungsional. FR1 sampai FR3 menyangkut pengelolaan kelompok,
paket, dan kode akses. FR4 sampai FR7 menyangkut proses unduhan, mulai dari pelayanan paralel sampai resume.
FR8 menyangkut pemantauan oleh asisten.

Selanjutnya, kebutuhan non-fungsional ditunjukkan pada Tabel 3.3.

**Tabel 3.3** Kebutuhan non-fungsional

| Kode | Kebutuhan |
|---|---|
| NFR1 | Berjalan di jaringan lokal memakai TCP biasa. |
| NFR2 | Berjalan di Windows, Linux, dan macOS (Java 21). |
| NFR3 | Data kelompok, kode, dan paket tetap ada setelah server dimatikan lalu dinyalakan lagi. |
| NFR4 | Pesan kesalahan jelas dan manusiawi, tanpa tampilan error teknis. |
| NFR5 | Tampilan rapi dan modern, bukan tampilan bawaan JavaFX. |
| NFR6 | Tidak butuh internet saat dipakai. |

Tabel 3.3 menunjukkan enam kebutuhan non-fungsional. Kebutuhan ini menekankan kemudahan pemasangan (tanpa
internet dan lintas sistem operasi), ketahanan data setelah server dimatikan, serta kenyamanan pengguna lewat
pesan kesalahan yang jelas dan tampilan yang rapi.

## 3.3 Use Case Diagram

Use case diagram menggambarkan **apa saja yang bisa dilakukan setiap aktor terhadap sistem**. Diagram untuk
WeShare ditunjukkan pada Gambar 3.1. Asisten berada di sisi kiri dan mahasiswa di sisi kanan, sedangkan seluruh
use case berada di dalam batas sistem.

![Use Case Diagram WeShare](images/diagram/usecase.png)

**Gambar 3.1** Use case diagram WeShare

### Daftar use case

Use case milik asisten berjumlah dua belas dan dirinci pada Tabel 3.4.

**Tabel 3.4** Use case milik Asisten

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

Berdasarkan Tabel 3.4, kegiatan asisten dapat dikelompokkan menjadi empat bagian: mengelola server (UC-01 dan
UC-02), mengelola kelompok (UC-03 sampai UC-05), mengelola paket dan berkas (UC-06 sampai UC-10), serta memantau
dan mengatur demo (UC-11 dan UC-12).

Sementara itu, use case milik mahasiswa berjumlah sembilan dan dirinci pada Tabel 3.5.

**Tabel 3.5** Use case milik Mahasiswa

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

Berdasarkan Tabel 3.5, alur utama mahasiswa dimulai dari masuk (UC-13), melihat daftar (UC-14 dan UC-15),
lalu mengunduh (UC-16). Use case lainnya berfungsi mendukung unduhan, yaitu pemeriksaan keutuhan (UC-17), jeda
dan lanjut (UC-18 dan UC-19), penanganan berkas yang berubah (UC-20), serta pengaturan folder (UC-21). Secara
keseluruhan, sistem memiliki 21 use case.

### Hubungan antar use case

Beberapa use case tidak berdiri sendiri, melainkan saling bergantung. Hubungan `include` berarti use case
tersebut selalu menjalankan use case lain, sedangkan `extend` berarti use case tersebut hanya kadang-kadang
terjadi sebagai tambahan. Hubungan yang ada dirangkum pada Tabel 3.6.

**Tabel 3.6** Hubungan include dan extend antar use case

| Hubungan | Penjelasan |
|---|---|
| UC-14 `<<include>>` UC-13 | Melihat daftar berkas selalu didahului masuk dengan kode akses. |
| UC-16 `<<include>>` UC-13 | Mengunduh juga selalu membutuhkan kode akses yang valid. |
| UC-16 `<<include>>` UC-17 | Setiap unduhan yang selesai selalu diperiksa keutuhannya. |
| UC-18 `<<extend>>` UC-16 | Menjeda hanya terjadi kadang-kadang, saat unduhan sedang berjalan. |
| UC-19 `<<extend>>` UC-16 | Melanjutkan hanya terjadi jika ada unduhan yang terputus atau dijeda. |
| UC-20 `<<extend>>` UC-19 | Mengulang dari awal hanya terjadi jika berkas di server ternyata berubah. |
| UC-07 `<<include>>` menghitung checksum | Setiap berkas yang ditambahkan dihitung checksum-nya (proses di dalam sistem, tidak digambar sebagai use case terpisah). |

Berdasarkan Tabel 3.6, tiga hubungan `include` menunjukkan langkah yang wajib (kode akses harus valid dan
berkas harus diperiksa), sedangkan tiga hubungan `extend` menunjukkan kejadian opsional di sekitar unduhan,
yaitu jeda, lanjut, dan mengulang dari awal. Rantai `extend` dari UC-20 ke UC-19 lalu ke UC-16 menggambarkan
bahwa pengulangan dari awal hanyalah salah satu kemungkinan saat melanjutkan unduhan.

### Deskripsi use case utama

Empat use case yang paling penting dijelaskan lebih rinci, yaitu masuk dengan kode akses, mengunduh berkas,
melanjutkan unduhan, dan membuat ulang kode akses. Use case pertama, UC-13, dirinci pada Tabel 3.7.

**Tabel 3.7** Deskripsi UC-13 Masuk dengan kode akses

| Bagian | Isi |
|---|---|
| Aktor | Mahasiswa |
| Prasyarat | Server menyala dan mahasiswa tahu alamat serta kode kelompoknya. |
| Alur utama | 1) Mahasiswa mengisi alamat server dan kode. 2) Mahasiswa menekan Connect. 3) Aplikasi menyambung ke server dan mengirim kode. 4) Server memeriksa kode. 5) Server menjawab berhasil, lalu aplikasi menampilkan daftar berkas. |
| Alur alternatif | Kode salah: tampil pesan merah di bawah kolom kode, tanpa jendela popup dan tanpa informasi berkas. Server tidak ditemukan: tampil pesan "Can't reach the server". Kelompok belum punya paket: tampil keadaan kosong "Nothing assigned yet". |
| Hasil | Mahasiswa masuk dan hanya melihat paket kelompoknya. |

Berdasarkan Tabel 3.7, proses masuk hanya butuh dua isian dan satu tombol. Jika gagal, pesan ditampilkan
langsung di layar tanpa popup, dan tidak ada informasi berkas yang bocor sebelum kode benar.

Use case berikutnya, UC-16, menjelaskan alur unduhan biasa dan ditunjukkan pada Tabel 3.8.

**Tabel 3.8** Deskripsi UC-16 Mengunduh berkas

| Bagian | Isi |
|---|---|
| Aktor | Mahasiswa |
| Prasyarat | Mahasiswa sudah masuk dan berkas ada di daftar. |
| Alur utama | 1) Mahasiswa menekan Download. 2) Aplikasi membuka sambungan baru dan meminta berkas. 3) Server mengirim berkas sepotong demi sepotong. 4) Aplikasi menyimpan ke berkas `.part` dan menampilkan progres, kecepatan, serta sisa waktu. 5) Setelah selesai, aplikasi memeriksa checksum. 6) Jika cocok, `.part` diganti namanya menjadi nama berkas asli. |
| Alur alternatif | Koneksi putus: status menjadi "Paused" dengan pesan "Connection lost - you can resume", dan berkas `.part` tetap disimpan. Checksum tidak cocok: berkas `.part` disimpan dan aplikasi meminta mahasiswa mencoba lagi. |
| Hasil | Berkas utuh tersimpan di folder unduhan. |

Berdasarkan Tabel 3.8, setiap unduhan memakai sambungan sendiri dan berkas hanya diberi nama asli setelah
checksum cocok. Dengan begitu, mahasiswa tidak pernah memegang berkas rusak yang tampak seperti berkas utuh.

Selanjutnya, UC-19 menjelaskan bagaimana unduhan dilanjutkan, seperti pada Tabel 3.9.

**Tabel 3.9** Deskripsi UC-19 Melanjutkan unduhan (resume)

| Bagian | Isi |
|---|---|
| Aktor | Mahasiswa |
| Prasyarat | Ada berkas `.part` untuk berkas tersebut, karena dijeda, koneksi putus, atau aplikasi ditutup. |
| Alur utama | 1) Mahasiswa menekan Resume. 2) Aplikasi **membaca ukuran berkas `.part` dari disk** sebagai offset. 3) Aplikasi meminta berkas dari offset itu. 4) Server loncat ke offset dan hanya mengirim sisanya. 5) Aplikasi menambahkan data ke `.part`. Progres bar langsung terisi sampai titik lanjutan. 6) Setelah selesai, checksum diperiksa. |
| Alur alternatif | Berkas di server berubah: server menjawab `SOURCE_CHANGED`. Aplikasi menghapus `.part` dan mengulang dari nol (UC-20). |
| Hasil | Berkas hasil resume identik dengan berkas unduhan normal. |

Berdasarkan Tabel 3.9, kunci dari resume adalah offset yang dibaca dari disk dan server yang hanya mengirim
sisanya. Jika ternyata berkas di server sudah berganti, aplikasi memilih mengulang dari nol daripada
menyambung berkas yang tidak cocok.

Terakhir, UC-04 menjelaskan pergantian kode akses oleh asisten dan ditunjukkan pada Tabel 3.10.

**Tabel 3.10** Deskripsi UC-04 Membuat ulang kode akses

| Bagian | Isi |
|---|---|
| Aktor | Asisten |
| Prasyarat | Kelompok sudah ada. |
| Alur utama | 1) Asisten menekan ikon panah melingkar pada kelompok. 2) Tombol berubah menjadi "Regenerate?" (konfirmasi dua langkah). 3) Asisten menekan sekali lagi. 4) Sistem membuat kode baru yang unik dan menyimpannya. |
| Alur alternatif | Asisten tidak menekan lagi dalam 3 detik: tombol kembali normal, tidak ada perubahan. |
| Hasil | Kode lama langsung ditolak, bahkan oleh mahasiswa yang sedang terhubung pada permintaan berikutnya. |

Berdasarkan Tabel 3.10, konfirmasi dua langkah mencegah kode terganti karena salah klik, dan setelah
diganti, kode lama langsung tidak berlaku sehingga akses kelompok dapat dicabut seketika.

## 3.4 Arsitektur Sistem

Secara umum, WeShare terdiri dari dua sisi yang terhubung lewat jaringan, seperti terlihat pada Gambar 3.2.
Di komputer asisten ada aplikasi asisten, server, dan penyimpanan data. Di laptop mahasiswa ada aplikasi
mahasiswa, pengunduh, dan folder unduhan. Keduanya berkomunikasi lewat TCP socket dengan pesan JSON dan byte
berkas mentah.

![Arsitektur WeShare](images/diagram/arsitektur.png)

**Gambar 3.2** Arsitektur sistem WeShare

Kode proyek dipecah menjadi empat modul Maven yang masing-masing punya tugas sendiri, seperti ditunjukkan pada
Tabel 3.11.

**Tabel 3.11** Pembagian modul

| Modul | Fungsi | Bergantung pada |
|---|---|---|
| `weshare-common` | Model data, aturan pesan, checksum, format ukuran, tampilan bersama (CSS, ikon, font). | tidak ada |
| `weshare-server-core` | Server: terima sambungan, cek kode, kirim berkas, simpan data. Bisa dijalankan tanpa tampilan. | common |
| `weshare-admin-app` | Aplikasi Asisten. Menanam server di dalamnya. | common, server-core |
| `weshare-client-app` | Aplikasi Mahasiswa. Hanya bicara ke server lewat jaringan. | common |

Berdasarkan Tabel 3.11, modul `common` menjadi fondasi yang dipakai semua modul lain, sedangkan modul server
dan modul client tidak saling bergantung. Aplikasi mahasiswa **sengaja tidak memakai kode server**. Ia hanya
tahu aturan pesan dari `common` dan bicara lewat socket sungguhan, sehingga client benar-benar client jaringan
dan bukan memanggil objek server secara langsung.

Server melayani banyak client dengan cara berikut. Server membuka `ServerSocket` pada port tertentu lalu
menjalankan satu jalur penerima (accept loop). Setiap kali ada sambungan masuk, server membuat `ClientSession`
dan menjalankannya pada **virtual thread sendiri**. Setiap sesi memegang socket-nya sendiri dan tidak berbagi
data dengan sesi lain, kecuali lewat `Repository` yang aman untuk banyak thread. Karena itu, jika satu sesi
bermasalah, hanya sesi itu yang ditutup dan sesi lain tidak terganggu.

Aplikasi asisten mengetahui kejadian di server lewat antarmuka pendengar `ServerEventListener`. Server memberi
tahu kejadian seperti klien terhubung, unduhan dimulai, progres bertambah, unduhan selesai, atau koneksi putus.
Aplikasi asisten menerima kejadian itu lalu memindahkannya ke thread tampilan JavaFX (`Platform.runLater`)
untuk memperbarui layar. Dengan cara ini, tampilan tidak perlu menyentuh isi socket.

## 3.5 Alur Kerja Sistem

Alur kerja lengkap dari masuk sampai unduhan selesai, termasuk saat unduhan dilanjutkan dari bagian yang sudah
ada, digambarkan dengan sequence diagram pada Gambar 3.3. Pada contoh ini berkas `.part` sudah berisi 30 MB,
sehingga permintaan unduhan dikirim dengan offset 30 MB.

![Alur masuk, daftar berkas, dan unduh dengan resume](images/diagram/sequence-diagram.png)

**Gambar 3.3** Sequence diagram masuk, daftar berkas, dan unduh dengan resume

Berdasarkan Gambar 3.3, client lebih dulu membaca ukuran `.part` dari disk, lalu mengirim `DOWNLOAD` dengan
offset tersebut. Server memeriksa paket, checksum, dan offset sebelum menjawab `FILE_START` dan mengirim byte
mentah dari posisi yang diminta. Setelah `FILE_END`, client menghitung SHA-256 dan baru mengganti nama `.part`
menjadi nama berkas asli.

Setiap berkas pada aplikasi mahasiswa selalu berada pada salah satu dari lima status. Perpindahan antar status
digambarkan pada Gambar 3.4.

![Status sebuah berkas](images/diagram/status-berkas.png)

**Gambar 3.4** State diagram status berkas pada aplikasi mahasiswa

Berdasarkan Gambar 3.4, berkas dimulai dari status belum mulai, lalu masuk ke status mengunduh saat tombol
Download ditekan. Dari mengunduh, berkas bisa dijeda (lalu dilanjutkan), selesai jika checksum cocok, atau
gagal jika terjadi kesalahan. Berkas yang gagal dapat dicoba lagi, dan berkas yang selesai dapat diunduh
ulang bila diperlukan.

## 3.6 Rancangan Protokol Komunikasi

Protokol dibuat sendiri di atas TCP dan membawa dua jenis data. Jenis pertama adalah **pesan kontrol** berupa
JSON kecil yang diawali **4 byte** berisi panjang pesan. Jenis kedua adalah **byte berkas mentah**, yaitu
setelah pesan `FILE_START` server langsung mengirim byte berkas apa adanya tanpa pembungkus apa pun. Cara ini
membuat transfer berkas besar cepat dan sederhana.

Pesan yang dikirim client ke server ada empat jenis, seperti pada Tabel 3.12.

**Tabel 3.12** Pesan dari client ke server

| Pesan | Isi | Fungsi |
|---|---|---|
| `AUTH` | `code` | Mengirim kode akses. |
| `LIST` | - | Meminta daftar berkas. |
| `DOWNLOAD` | `fileId`, `offset`, `expectedChecksum` | Meminta berkas mulai dari posisi `offset`. Offset 0 berarti unduhan baru, offset lebih dari 0 berarti resume. |
| `CLOSE` | - | Menutup sambungan dengan sopan. |

Berdasarkan Tabel 3.12, resume tidak memerlukan pesan khusus. Pesan `DOWNLOAD` yang sama dipakai untuk unduhan
baru dan unduhan lanjutan, dibedakan hanya oleh nilai `offset`.

Sebaliknya, server membalas dengan tujuh jenis pesan yang ditunjukkan pada Tabel 3.13.

**Tabel 3.13** Pesan dari server ke client

| Pesan | Isi | Fungsi |
|---|---|---|
| `AUTH_OK` | `groupName`, `packageName`, `hasPackage` | Kode benar. |
| `AUTH_FAIL` | `reason` | Kode salah. Tidak ada data berkas yang bocor. |
| `FILE_LIST` | daftar `fileId`, `name`, `size`, `checksum` | Daftar berkas paket. |
| `FILE_START` | `fileId`, `totalSize`, `offset`, `checksum` | Pemberitahuan: setelah ini ada `totalSize - offset` byte mentah. |
| `FILE_END` | `fileId`, `checksum` | Transfer selesai. |
| `FILE_ERROR` | `fileId`, `reason` | Permintaan berkas ditolak. Alasannya `FILE_NOT_FOUND`, `INVALID_OFFSET`, atau `SOURCE_CHANGED`. |
| `ERROR` | `reason` | Kesalahan umum, misalnya belum masuk. |

Berdasarkan Tabel 3.13, server selalu memberi tahu ukuran dan offset lewat `FILE_START` sebelum mengirim byte
mentah, sehingga client tahu persis berapa byte yang harus dibaca. Tiga alasan penolakan pada `FILE_ERROR`
membedakan berkas yang tidak ada, offset yang tidak masuk akal, dan berkas yang sudah berubah. Aturan lengkap
protokol ada di [`../PROTOCOL.md`](../PROTOCOL.md).

## 3.7 Rancangan Data

Data WeShare terdiri dari tiga entitas, yaitu kelompok, paket, dan berkas. Isi masing-masing entitas ditunjukkan
pada Tabel 3.14.

**Tabel 3.14** Entitas data

| Entitas | Isi |
|---|---|
| Group (kelompok) | `id`, `name`, `accessCode`, `packageId` (boleh kosong). |
| FileBundle (paket) | `id`, `name`, daftar `FileEntry`. |
| FileEntry (berkas) | `id`, `name`, `size`, `checksum`, `storedPath`. |

Berdasarkan Tabel 3.14, kelompok hanya menyimpan `packageId`, yaitu rujukan ke paket, bukan salinan isinya.
Hubungan antar ketiga entitas digambarkan pada Gambar 3.5. Satu kelompok punya nol atau satu paket, satu paket
boleh dipakai banyak kelompok (misalnya dua kelompok dengan tugas yang sama), dan satu paket berisi nol atau
banyak berkas.

![Relasi data](images/diagram/relasi-data.png)

**Gambar 3.5** Relasi data kelompok, paket, dan berkas

Di disk, data disimpan dalam folder biasa. Berkas `config.json` menyimpan daftar kelompok, kode, paket, dan
pemasangannya, sedangkan isi berkas disimpan di folder `storage` per paket:

```
data/
  config.json              daftar kelompok, kode, paket, dan pemasangannya
  storage/
    pkg_7f8e9d/
      dataset.csv
      modul5.pdf
```

Contoh isi `config.json` adalah sebagai berikut.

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

Pada sisi mahasiswa, unduhan disimpan di folder `~/WeShareDownloads/`. Berkas yang sudah selesai memakai nama
aslinya, unduhan yang belum selesai berakhiran `.part`, dan di sebelahnya ada berkas `.part.meta` berisi
catatan kecil tentang berkas asal `.part` tersebut.

```
~/WeShareDownloads/
  dataset.csv              berkas yang sudah selesai
  modul5.pdf.part          unduhan yang belum selesai
  modul5.pdf.part.meta     catatan kecil: .part ini milik berkas yang mana
```

## 3.8 Rancangan Antarmuka

Tampilan dibuat terang, bersih, dan memenuhi satu jendela, dengan satu warna aksen biru. Komponen utamanya
adalah bilah atas berisi pill, sidebar abu terang, panel putih besar, kartu berisi baris-baris bergambar ikon,
tombol berbentuk pill, dan grafik batang. Font memakai Inter untuk teks dan JetBrains Mono untuk kode.

Aplikasi asisten memiliki tiga layar utama yang dijelaskan pada Tabel 3.15.

**Tabel 3.15** Layar pada aplikasi Asisten

| Layar | Isi |
|---|---|
| Groups | Daftar kelompok: nama, status online, kode akses (bisa disalin), paket, tombol ganti paket, buat ulang kode, hapus. |
| Packages | Daftar paket dan isinya. Tombol tambah berkas, pasang ke kelompok, hapus. |
| Activity | Grafik kecepatan gabungan, kelompok yang sedang terhubung beserta progres unduhan, dan riwayat kejadian. |

Berdasarkan Tabel 3.15, ketiga layar asisten dipisah menurut tugas: Groups untuk mengatur siapa yang punya
akses, Packages untuk mengatur apa yang dibagikan, dan Activity untuk melihat apa yang sedang terjadi.

Aplikasi mahasiswa dibuat lebih sederhana, hanya dengan dua layar seperti pada Tabel 3.16.

**Tabel 3.16** Layar pada aplikasi Mahasiswa

| Layar | Isi |
|---|---|
| Connect | Kolom alamat server dan kolom besar untuk kode akses. Pesan salah tampil di tempat, tanpa popup. |
| Daftar berkas | Nama grup dan paket, daftar berkas dengan status, progres, tombol Download, Pause, Resume. |

Berdasarkan Tabel 3.16, mahasiswa hanya perlu melewati dua layar, yaitu mengisi kode lalu langsung masuk ke
daftar berkas. Rancangan yang ringkas ini dimaksudkan agar aplikasi bisa dipakai tanpa penjelasan tambahan.

## 3.9 Rancangan Keamanan

Karena kode akses adalah satu-satunya penjaga, sistem diatur agar kode itu sungguh-sungguh melindungi. Server
**tidak mengirim informasi berkas apa pun** sebelum kode benar. Setelah itu, setiap permintaan berkas diperiksa
lagi untuk memastikan `fileId` tersebut milik paket kelompok yang bersangkutan. Jika tidak, server menjawab
"tidak ditemukan" yang sama persis seperti untuk berkas yang memang tidak ada, sehingga pihak luar tidak bisa
menebak keberadaan berkas di paket lain.

Kode juga diperiksa ulang **pada setiap permintaan**. Jika asisten membuat ulang kode atau menghapus
kelompok, sesi yang sedang berjalan langsung kehilangan akses. Selain itu, setelah 8 kali salah memasukkan kode
pada satu sambungan, sambungan tersebut ditutup untuk mempersulit tebak-tebakan kode.

Dari sisi berkas, nama berkas dibersihkan dari karakter berbahaya seperti `../`, dan **server tidak pernah
membentuk jalur berkas dari teks yang dikirim client**. Jalur selalu diambil dari data milik server sendiri.
Terakhir, kode dibuat dari 31 karakter yang tidak membingungkan (tanpa 0, O, 1, I, L) sepanjang 8 huruf dengan
generator acak yang aman (`SecureRandom`).

---

# BAB 4 Implementasi

## 4.1 Lingkungan Pengembangan

Proyek dikembangkan dengan perangkat yang dirangkum pada Tabel 4.1.

**Tabel 4.1** Lingkungan pengembangan

| Bagian | Yang dipakai |
|---|---|
| Bahasa | Java 21 (dikompilasi dengan `--release 21`, diuji pada JDK 22) |
| Build | Maven (multi-module) |
| Tampilan | JavaFX 21.0.5 dengan CSS sendiri |
| JSON | Gson 2.11.0 |
| Tes | JUnit 5.10.2 |
| Font | Inter dan JetBrains Mono (lisensi SIL OFL), disertakan di dalam aplikasi |
| Sistem uji | macOS |

Berdasarkan Tabel 4.1, seluruh perangkat yang dipakai gratis dan umum digunakan. Font disertakan di dalam
aplikasi sehingga tampilan sama di semua komputer, dan pengujian dilakukan di macOS.

## 4.2 Struktur Proyek

Proyek disusun sebagai satu induk Maven dengan empat modul, ditambah folder dokumentasi dan laporan:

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

Ukuran kode di setiap modul ditunjukkan pada Tabel 4.2.

**Tabel 4.2** Ukuran kode (baris Java)

| Modul | Berkas | Kode utama | Kode tes |
|---|---|---|---|
| weshare-common | 9 | 327 | 42 |
| weshare-server-core | 5 | 858 | 400 |
| weshare-admin-app | 9 | 1.723 | 0 |
| weshare-client-app | 18 | 1.952 | 172 |
| **Total** | **41** | **4.860** | **614** |

Berdasarkan Tabel 4.2, proyek terdiri dari 41 berkas Java dengan total 4.860 baris kode utama dan 614 baris
kode tes. Modul admin dan client paling besar karena memuat tampilan JavaFX. Sebaliknya, modul server hanya
858 baris tetapi punya kode tes terbanyak (400 baris), karena bagian itulah yang paling kritis dan paling
perlu diuji.

Kelas-kelas penting di setiap modul dirangkum pada Tabel 4.3.

**Tabel 4.3** Kelas-kelas penting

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

Berdasarkan Tabel 4.3, tiga kelas yang menjadi inti pembahasan implementasi berikutnya adalah `ClientSession`
(melayani satu sambungan di server), `Downloader` (mengunduh dan melanjutkan di client), dan `Repository`
(menyimpan data dengan aman).

## 4.3 Implementasi Masalah 1: Kode Akses per Kelompok

Kode akses dibuat oleh `Ids.newAccessCode`. Fungsi ini mengambil 8 karakter acak dari huruf dan angka yang tidak
membingungkan, dan mengulang jika ternyata kode itu sudah dipakai kelompok lain. Daftar karakter dan panjang
kode didefinisikan sebagai berikut.

```java
public static final String CODE_ALPHABET = "ABCDEFGHJKMNPQRSTUVWXYZ23456789";
public static final int CODE_LENGTH = 8;
```

Saat mahasiswa mengirim `AUTH`, server mencari kelompok dengan kode itu. Setelahnya, **setiap** `LIST` dan
`DOWNLOAD` melewati `requireAuth()`, yang memeriksa ulang kode tersebut ke data terbaru:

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
permintaan berikutnya. Pembatasan berkas juga dilakukan di server. Pada `handleDownload`, `fileId` hanya dicari
**di dalam paket milik kelompok itu**, dan berkas di luar paket diberi jawaban yang sama dengan berkas yang
tidak ada, yaitu `FILE_NOT_FOUND`:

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

Pada `WeShareServer`, jalur penerima menerima socket lalu menyerahkannya ke executor virtual thread. Setiap
sambungan otomatis mendapat thread sendiri:

```java
executor = Executors.newVirtualThreadPerTaskExecutor();
...
Socket socket = ss.accept();
ClientSession session = new ClientSession(this, socket, sessionIds.incrementAndGet());
executor.execute(session);
```

Setiap `ClientSession` punya aliran masuk dan keluarnya sendiri (dibungkus buffer), membaca satu permintaan,
menjawab, lalu mengulang sampai client pergi. Jika terjadi kesalahan, `try/catch` pada sesi itu membersihkan
sumber daya dan memberi tahu tampilan bahwa client terputus, tanpa mengganggu sesi lain.

Untuk mengirim berkas, WeShare memakai Stream I/O dengan buffer 64 KB. Berkas dibaca dan dikirim sepotong demi
sepotong sehingga tidak pernah dimuat utuh ke memori:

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

`Repository` hanya memakai kunci saat membaca atau menulis `config.json`. Saat mengirim berkas, setiap sesi
membuka `RandomAccessFile` miliknya sendiri, sehingga tidak ada kunci global yang membuat unduhan antre.

Agar mudah memperagakan resume saat demo, aplikasi asisten juga menyediakan pembatas kecepatan per unduhan
(512 KB/s, 2 MB/s, 10 MB/s, atau mati). Pembatas ini menghitung jatah dari saat pengaturan terakhir diubah,
jadi perubahan langsung terasa walaupun diubah di tengah unduhan.

## 4.5 Implementasi Masalah 3: Resume Download

Resume bekerja dengan kerja sama dua sisi. Di sisi client, setiap kali mulai atau melanjutkan, client membaca
**ukuran berkas `.part` saat itu juga**. Tidak ada angka yang diingat di memori:

```java
// The resume offset: re-read from disk at request time, never a cached counter.
long offset = LocalFiles.partialSize(dir, info);

JsonObject req = Protocol.message(Protocol.DOWNLOAD);
req.addProperty("fileId", info.fileId());
req.addProperty("offset", offset);
if (expectedChecksum != null) req.addProperty("expectedChecksum", expectedChecksum);
```

Karena itu, resume tetap berhasil walaupun aplikasi sempat ditutup lalu dibuka lagi, sebab satu-satunya hal
yang dibutuhkan adalah berkas `.part` di disk. Data yang datang kemudian ditambahkan di ujung `.part`:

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

Di sisi server, permintaan diperiksa lebih dulu sebelum server meloncat ke posisi yang diminta dengan
`raf.seek(offset)` (lihat kode pada subbab 4.4) dan hanya mengirim sisanya. Pemeriksaan pertama memastikan
berkas milik paket kelompok, kalau tidak server menjawab `FILE_NOT_FOUND`. Pemeriksaan kedua membandingkan
checksum yang diingat client dengan checksum berkas sekarang, kalau berbeda server menjawab `SOURCE_CHANGED`.
Pemeriksaan ketiga memastikan offset berada antara 0 dan ukuran berkas, kalau tidak server menjawab
`INVALID_OFFSET`. Jika offset sama persis dengan ukuran berkas, berkas sudah lengkap, sehingga server cukup
mengirim `FILE_START` lalu `FILE_END` tanpa byte tambahan.

Resume bisa menghasilkan berkas campuran yang rusak jika asisten mengganti berkas di server saat unduhan masih
setengah jalan. WeShare mencegahnya di dua tempat. **Server** membandingkan ukuran dan waktu ubah berkas dengan
catatan terakhir. Jika berbeda, checksum dihitung ulang dan datanya diperbarui, lalu `expectedChecksum` dari
client dibandingkan dan server menjawab `SOURCE_CHANGED` bila tidak sama. **Client** yang menerima
`SOURCE_CHANGED` menghapus `.part` dan mengulang dari nol, sekali saja. Selain itu, berkas kecil `.part.meta`
mencatat checksum berkas asal `.part`, sehingga jika ada dua berkas bernama sama tetapi isinya beda (misalnya
dari paket berbeda), `.part` yang salah tidak akan dilanjutkan.

Setelah semua byte diterima, client menghitung SHA-256 berkas, membandingkannya dengan checksum dari server,
lalu **baru** mengganti nama `.part` menjadi nama asli. Jika tidak cocok, `.part` dipertahankan dan mahasiswa
diminta mencoba lagi. Dengan demikian, berkas rusak tidak pernah diterima begitu saja.

## 4.6 Penyimpanan Data

`Repository` menyimpan seluruh data ke `config.json` setiap kali ada perubahan. Cara menulisnya aman: data
ditulis ke berkas sementara, lalu berkas sementara itu diganti menjadi `config.json` dalam satu langkah
(atomic move). Jadi bila komputer mati saat menulis, `config.json` tidak akan setengah rusak.

Saat berkas ditambahkan ke paket, salinannya disimpan di `data/storage/<paket>/`, sehingga asisten boleh
menghapus atau memindahkan berkas aslinya. Checksum dihitung satu kali saat itu dan disimpan, tidak dihitung
ulang setiap ada permintaan.

## 4.7 Implementasi Antarmuka

Seluruh gaya tampilan ada di satu berkas CSS bersama (`weshare.css`) yang dipakai kedua aplikasi, sehingga
tampilannya konsisten. Ikon digambar dari data path SVG. Semua pekerjaan jaringan berjalan di thread latar dan
hasilnya dikirim kembali ke thread tampilan, sehingga layar tidak pernah membeku.

Beberapa detail sengaja dibuat agar nyaman dipakai. Kode akses tampil dengan font monospace dan punya tombol
salin. Tombol yang berbahaya seperti hapus dan buat ulang kode memakai konfirmasi dua langkah di tempat, tanpa
popup. Setiap daftar yang kosong punya keadaan kosong yang ramah lengkap dengan tombol tindakan. Saat resume,
bar progres langsung terisi sampai titik lanjutan, bukan mulai dari nol, dan pesan kesalahan ditulis dengan
bahasa manusia, misalnya "Can't reach the server" atau "Connection lost - you can resume".

Gambar 4.1 sampai Gambar 4.5 menunjukkan hasil tampilan aplikasi. Layar pertama adalah daftar kelompok pada
aplikasi asisten.

![Groups](images/ui/admin-groups.png)

**Gambar 4.1** Aplikasi Asisten: daftar kelompok

Layar berikutnya menampilkan paket dan berkas di dalamnya.

![Packages](images/ui/admin-packages.png)

**Gambar 4.2** Aplikasi Asisten: paket dan berkas

Layar aktivitas menampilkan grafik kecepatan dan kelompok yang sedang mengunduh secara langsung.

![Activity](images/ui/admin-activity.png)

**Gambar 4.3** Aplikasi Asisten: aktivitas langsung dengan grafik kecepatan

Pada sisi mahasiswa, layar pertama adalah layar masuk.

![Connect](images/ui/client-connect.png)

**Gambar 4.4** Aplikasi Mahasiswa: layar masuk

Setelah masuk, mahasiswa melihat daftar berkas dan dapat mengunduhnya.

![Downloading](images/ui/client-downloading.png)

**Gambar 4.5** Aplikasi Mahasiswa: mengunduh berkas

## 4.8 Cara Membangun dan Menjalankan

Untuk membangun dan menjalankan aplikasi dibutuhkan Java 21 atau lebih baru dan Maven 3.9 atau lebih baru.
Perintahnya adalah sebagai berikut.

```bash
mvn clean package                                              # build dan jalankan semua tes
java -jar weshare-admin-app/target/weshare-admin-app.jar       # aplikasi Asisten (server nyala di port 5050)
java -jar weshare-client-app/target/weshare-client-app.jar     # aplikasi Mahasiswa
```

Aplikasi asisten punya pilihan tambahan, yaitu `--port 5099` untuk mengganti port, `--data folder` untuk
mengganti folder data, dan `-Dweshare.host=192.168.1.42` untuk memaksa alamat yang ditampilkan. Server juga
bisa dijalankan tanpa tampilan dengan perintah
`java -cp weshare-admin-app/target/weshare-admin-app.jar com.weshare.server.ServerMain 5050 data`.

## 4.9 Pengujian

Ada **24 tes otomatis** (4 di common, 11 di server-core, 9 di client-app) yang semuanya lulus pada
`mvn clean package`. Tes server tidak memanggil kode server secara langsung. Tes memakai **socket sungguhan**
dan berbicara dengan format pesan yang asli, sehingga yang diuji adalah protokol yang sebenarnya. Delapan
skenario utama dan hasilnya ditunjukkan pada Tabel 4.4.

**Tabel 4.4** Hasil pengujian per skenario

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

Berdasarkan Tabel 4.4, kedelapan skenario lulus. Skenario 1 membuktikan bahwa kode akses benar-benar membatasi
paket (jawaban atas rumusan masalah pertama). Skenario 2 membuktikan bahwa unduhan berjalan paralel, karena 12
unduhan selesai dalam sekitar 2,1 detik, jauh lebih cepat daripada sekitar 24 detik jika dikerjakan satu per
satu (jawaban atas rumusan masalah kedua). Skenario 3 sampai 6 membuktikan bahwa resume menghasilkan berkas yang
identik dan aman terhadap berkas yang berubah (jawaban atas rumusan masalah ketiga). Selain itu, tes-tes kecil
memeriksa generator kode (unik dan karakternya benar), pembersih nama berkas, format ukuran, dan klien yang
menolak `.part` rusak.

Perlu dicatat juga hal yang belum diuji. Pengujian tampilan baru sebatas membuka kedua aplikasi dan melihat
tangkapan layar tiap layar. Klik pada dialog, pemilih folder, dan tombol-tombol satu per satu belum diuji
secara otomatis. Aplikasi juga belum diuji di Windows dan Linux.

## 4.10 Kendala yang Dihadapi dan Solusinya

Selama pengerjaan ada beberapa kendala yang berhasil diselesaikan. Kendala-kendala tersebut dirangkum pada
Tabel 4.5.

**Tabel 4.5** Kendala dan solusinya

| Kendala | Penyebab | Solusi |
|---|---|---|
| Ukuran berkas tampil "1,00 MB" dengan koma pada komputer berbahasa tertentu. | Format angka mengikuti bahasa komputer. | Format dipaksa memakai titik desimal (`Locale.ROOT`). |
| Pembatas kecepatan membuat unduhan macet jika dinyalakan di tengah transfer. | Jatah dihitung dari rata-rata sejak awal sesi, sehingga server "tidur" untuk mengejar rata-rata. | Jatah dihitung ulang dari saat pengaturan berubah. Kecepatan yang tampil juga diganti menjadi kecepatan terkini. |
| Jar gagal jalan dengan pesan "Unresolved compilation problems". | Kompilator editor menimpa hasil build Maven. | Build ulang dengan `mvn clean package`. |
| Jar tunggal hanya cocok untuk satu sistem operasi. | Komponen asli JavaFX berbeda tiap OS. | Dicatat di README: bangun ulang di OS tujuan, atau pakai `mvn javafx:run`. |

Berdasarkan Tabel 4.5, kendala yang muncul terbagi menjadi masalah tampilan angka, masalah logika pembatas
kecepatan, dan masalah build. Dua kendala pertama diperbaiki di dalam kode, sedangkan dua lainnya diatasi lewat
cara membangun yang benar dan dicatat di dokumentasi.

---

# BAB 5 Penutup

## 5.1 Kesimpulan

WeShare berhasil dibuat sebagai aplikasi client-server berbasis Java untuk membagikan berkas praktikum di
jaringan lokal. Untuk rumusan masalah pertama, setiap kelompok punya kode unik 8 karakter, dan server memeriksa
kode serta batas paket pada setiap permintaan. Dengan begitu mahasiswa hanya dapat melihat dan mengunduh paket
kelompoknya, dan kode yang dibuat ulang langsung tidak berlaku, bahkan pada sesi yang sedang terhubung.

Untuk rumusan masalah kedua, server memakai `ServerSocket`, satu virtual thread untuk setiap sambungan, dan
pengiriman berkas dengan buffer 64 KB tanpa penguncian global. Pengujian dengan 12 unduhan paralel
membuktikan bahwa unduhan tidak saling menunggu.

Untuk rumusan masalah ketiga, offset selalu dibaca dari ukuran berkas `.part` di disk dan server meloncat ke
posisi itu dengan `seek`. Berkas hasil resume terbukti identik (checksum sama) dengan unduhan tanpa gangguan,
baik setelah koneksi putus maupun setelah aplikasi ditutup dan dibuka lagi. Selain tiga hal tersebut, aplikasi
juga dilengkapi pemeriksaan SHA-256, deteksi berkas yang berubah, penyimpanan yang tahan mati listrik,
pemantauan langsung untuk asisten, dan tampilan yang rapi.

## 5.2 Keterbatasan

WeShare masih memiliki beberapa keterbatasan. Aplikasi hanya cocok untuk jaringan lokal, tanpa enkripsi dan
tanpa akun pengguna, serta hanya mendukung satu arah dari asisten ke mahasiswa sehingga belum ada fitur unggah.
Belum ada pula antrean unduhan dengan prioritas. Dari sisi pengujian, tampilan belum diuji menyeluruh dan
aplikasi belum diuji di Windows maupun Linux. Terakhir, jar siap-jalan hanya cocok untuk sistem operasi tempat
ia dibuat.

## 5.3 Saran Pengembangan

Ke depan, aplikasi dapat dikembangkan dengan menambahkan enkripsi (TLS) bila akan dipakai di luar jaringan
lokal, dan fitur unggah agar mahasiswa dapat mengumpulkan laporan. Kode akses juga dapat diberi batas waktu
berlaku, misalnya hanya aktif selama sesi praktikum. Dari sisi kualitas, perlu ditambahkan pengujian tampilan
otomatis dan pengujian di Windows serta Linux. Terakhir, paket instalasi per sistem operasi akan membuat
aplikasi lebih mudah dipasang tanpa menginstal Java dan Maven secara manual.

---

# Lampiran

## Lampiran A. Daftar Dokumen Pendukung

Dokumen-dokumen pendukung proyek ini ditunjukkan pada Tabel L.1.

**Tabel L.1** Dokumen pendukung

| Dokumen | Isi |
|---|---|
| [`../README.md`](../README.md) | Ringkasan proyek dan cara menjalankan. |
| [`../PROTOCOL.md`](../PROTOCOL.md) | Aturan protokol lengkap. |
| [`../docs/00-overview.md`](../docs/00-overview.md) sampai [`07-build-and-run.md`](../docs/07-build-and-run.md) | Rancangan awal: gambaran, kebutuhan, arsitektur, protokol, data, tampilan, rencana tes, build. |
| [`../docs/08-test-results.md`](../docs/08-test-results.md) | Catatan hasil tes. |

Berdasarkan Tabel L.1, pembaca yang ingin mendalami protokol dapat membuka `PROTOCOL.md`, sedangkan rancangan
awal dan catatan hasil tes ada di folder `docs`.

## Lampiran B. Contoh Pesan Protokol

Berikut contoh permintaan unduhan yang dilanjutkan dari byte ke-4.194.304:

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

Skenario berikut dapat dipakai untuk memperagakan resume. Langkahnya berurutan, sehingga ditulis sebagai
daftar bernomor.

1. Siapkan berkas besar: `head -c 300000000 /dev/urandom > dataset.csv`.
2. Jalankan aplikasi Asisten. Buat paket, tambahkan berkas, buat dua kelompok, lalu pasang paket.
3. Pada menu Activity, atur **Demo speed limit** ke 2 MB/s.
4. Jalankan aplikasi Mahasiswa. Masuk dengan kode kelompok, lalu Download.
5. Saat sekitar 30 persen, tekan Pause. Status menjadi "Paused at 30%".
6. Tekan Resume. Bar progres langsung terisi 30 persen dan lanjut.
7. Bandingkan hasilnya: `shasum -a 256 dataset.csv ~/WeShareDownloads/dataset.csv`. Kedua hash harus sama.
