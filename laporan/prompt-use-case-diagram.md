# Prompt GPT untuk Use Case Diagram WeShare

Cara pakai:

1. Buka ChatGPT yang bisa membuat gambar.
2. Salin seluruh isi **Prompt A** (di dalam kotak kode) lalu kirim.
3. Jika latar belakang gambar tidak transparan, kirim pesan lanjutan: `Buat ulang dengan latar belakang transparan (PNG dengan alpha channel). Jangan ubah isi diagram.`
4. Simpan hasilnya sebagai `laporan/images/usecase.png`. Gambar akan langsung muncul di `LAPORAN.md`.

Jika hasil gambar tulisannya berantakan, pakai **Prompt B**. Prompt B meminta file draw.io yang bisa dibuka di https://app.diagrams.net lalu diekspor sebagai PNG transparan (File > Export as > PNG > centang Transparent Background).

---

## Prompt A (menghasilkan gambar)

```
Create a UML USE CASE DIAGRAM image for a system called "Sistem WeShare" (a LAN file distribution app for lab practicum). Use the visual style of a plain diagrams.net (draw.io) default diagram: pure diagram only, no color, transparent background.

VISUAL STYLE (strict):
- Background: fully TRANSPARENT (PNG with alpha channel). No white box, no grid, no paper texture, no frame, no title banner, no watermark.
- Only black (#000000) 1 px lines and black text. NO colors at all, NO fills (shapes are empty/transparent inside), NO shadows, NO gradients, NO icons, NO 3D effects, NO rounded decorative styling.
- Font: Arial / Helvetica, regular weight, about 12 pt, black.
- Shapes exactly like draw.io's UML use case shapes:
  * Actors: classic black stick figure with the name below it.
  * Use cases: plain ellipses (empty inside) with the text centered.
  * System boundary: one large plain rectangle (empty inside) with the title "Sistem WeShare" at its top-left or top-center inside the rectangle.
  * Association (actor to use case): solid straight lines, no arrowheads.
  * <<include>> and <<extend>>: DASHED lines with an open arrowhead, with the label «include» or «extend» written next to the line.
- Actors are OUTSIDE the boundary rectangle (Asisten on the left, Mahasiswa on the right). All use cases are INSIDE the rectangle.
- Layout: clean, aligned, evenly spaced, minimal line crossings, all text fully readable, nothing overlapping.

ACTORS (2):
1. Asisten (left side)
2. Mahasiswa (right side)

USE CASES inside "Sistem WeShare":

Connected to actor Asisten (solid lines):
- Menyalakan dan menghentikan server
- Melihat alamat server
- Membuat kelompok
- Membuat ulang kode akses
- Menghapus kelompok
- Membuat paket
- Menambah berkas ke paket
- Menghapus berkas atau paket
- Memasang paket ke kelompok
- Memantau aktivitas
- Mengatur batas kecepatan demo

Connected to actor Mahasiswa (solid lines):
- Masuk dengan kode akses
- Melihat daftar berkas
- Memuat ulang daftar berkas
- Mengunduh berkas
- Menjeda unduhan
- Melanjutkan unduhan (resume)
- Memilih folder unduhan

Supporting use cases (no actor line, only connected by dashed arrows):
- Memeriksa keutuhan berkas (checksum)
- Mengulang dari awal saat berkas berubah

RELATIONSHIPS (dashed arrows with label):
- "Melihat daftar berkas" --«include»--> "Masuk dengan kode akses"
- "Mengunduh berkas" --«include»--> "Masuk dengan kode akses"
- "Mengunduh berkas" --«include»--> "Memeriksa keutuhan berkas (checksum)"
- "Menjeda unduhan" --«extend»--> "Mengunduh berkas"
- "Melanjutkan unduhan (resume)" --«extend»--> "Mengunduh berkas"
- "Mengulang dari awal saat berkas berubah" --«extend»--> "Melanjutkan unduhan (resume)"

Write all text exactly as given above (Indonesian). Do not translate, do not add or remove use cases, do not add extra actors.

DO NOT: add colors, add background, add shadows, add decorative elements, add a legend, add a caption, change the wording, draw the actors as photos or avatars, or crop any text.

Output: one single image, wide landscape orientation, high resolution (at least 2000 px wide), transparent background.
```

---

## Prompt B (cadangan: menghasilkan file draw.io)

```
Generate a draw.io (diagrams.net) file in mxGraph XML format for a UML use case diagram, so I can import it into app.diagrams.net and export it as a transparent PNG. Output ONLY the XML inside one code block, nothing else.

Style requirements:
- Plain default draw.io look: black 1 px strokes, black Arial 12 text, NO fill colors (fillColor=none), NO shadow, NO gradient, NO rounded corners.
- Set the diagram background to none (background="none" on mxGraphModel and page="0" so there is no page background).
- Actors use the shape "umlActor" (style: shape=umlActor;verticalLabelPosition=bottom;verticalAlign=top;html=1;fillColor=none;strokeColor=#000000;).
- Use cases are ellipses (style: ellipse;whiteSpace=wrap;html=1;fillColor=none;strokeColor=#000000;).
- The system boundary is one rectangle (style: rounded=0;whiteSpace=wrap;html=1;fillColor=none;strokeColor=#000000;verticalAlign=top;align=left;spacingLeft=10;) with the label "Sistem WeShare". Actors are outside it, use cases inside it.
- Associations: solid lines without arrows (endArrow=none).
- Include and extend: dashed lines (dashed=1) with an open arrow (endArrow=open) and a label «include» or «extend».
- Lay the elements out on a clean grid without overlapping, Asisten on the left, Mahasiswa on the right.

Actors: Asisten, Mahasiswa.

Use cases of Asisten: Menyalakan dan menghentikan server; Melihat alamat server; Membuat kelompok; Membuat ulang kode akses; Menghapus kelompok; Membuat paket; Menambah berkas ke paket; Menghapus berkas atau paket; Memasang paket ke kelompok; Memantau aktivitas; Mengatur batas kecepatan demo.

Use cases of Mahasiswa: Masuk dengan kode akses; Melihat daftar berkas; Memuat ulang daftar berkas; Mengunduh berkas; Menjeda unduhan; Melanjutkan unduhan (resume); Memilih folder unduhan.

Supporting use cases (no actor): Memeriksa keutuhan berkas (checksum); Mengulang dari awal saat berkas berubah.

Relationships:
- Melihat daftar berkas «include» Masuk dengan kode akses
- Mengunduh berkas «include» Masuk dengan kode akses
- Mengunduh berkas «include» Memeriksa keutuhan berkas (checksum)
- Menjeda unduhan «extend» Mengunduh berkas
- Melanjutkan unduhan (resume) «extend» Mengunduh berkas
- Mengulang dari awal saat berkas berubah «extend» Melanjutkan unduhan (resume)

Keep the Indonesian wording exactly as written. Every edge must reference valid source and target ids. The XML must open without errors in draw.io.
```

---

## Catatan

- Arah panah `include` dan `extend` pada UML: `include` menunjuk ke use case yang **dipakai**, `extend` menunjuk ke use case **induk** yang diperluas. Prompt di atas sudah mengikuti aturan ini.
- Gambar di laporan tidak berwarna dan tanpa latar belakang, jadi aman ditaruh di halaman putih maupun gelap.
- Jika GPT menambahkan warna atau latar belakang, kirim: `Remove all colors and the background. Black outlines only, transparent background.`
