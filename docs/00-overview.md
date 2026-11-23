# WeShare — Project Overview

## What this is

WeShare is a Java client–server application built for a university practicum
(Mata Kuliah Pemrograman Internet / Internet Programming lab). It solves a
real logistics problem for lab assistants (**Asisten**) who need to
distribute different file packages to different student groups
(**Kelompok**) during a session.

This `docs/` folder is the **single source of truth** for building WeShare.
A coding agent (Claude Code or otherwise) should be able to read everything
in this folder and implement the full project without further clarification.
If something here is ambiguous, prefer the interpretation that makes the
three core technical requirements (access codes, concurrency, resume)
unambiguously demonstrable — this is a graded practicum deliverable.

## Background (Latar Belakang) — original brief, Indonesian

> Dalam kegiatan praktikum, asisten perlu membagikan berbagai berkas kepada
> mahasiswa, seperti modul, paket soal, dataset, dan templat laporan. Pada
> kegiatan tertentu, setiap kelompok menerima paket berkas yang berbeda
> sesuai dengan tugasnya. Ketika beberapa paket dibagikan melalui satu kanal
> komunikasi, mahasiswa dapat keliru memilih berkas dan asisten perlu
> memastikan bahwa setiap kelompok menerima paket yang sesuai.
>
> Praktikum juga dapat melibatkan beberapa kelompok yang mengunduh berkas
> pada waktu yang sama. Dalam kondisi tersebut, server perlu melayani
> beberapa permintaan secara bersamaan agar satu proses unduhan tidak
> menghambat unduhan kelompok lain. Jika koneksi terputus sebelum transfer
> selesai, mahasiswa harus mengulang unduhan dari awal apabila aplikasi
> tidak menyimpan posisi terakhir transfer. Pengulangan ini dapat
> memperlambat persiapan praktikum, terutama untuk berkas berukuran besar
> seperti dataset.
>
> Berdasarkan permasalahan tersebut, dikembangkan **WeShare**, aplikasi
> distribusi berkas praktikum berbasis Java dengan arsitektur klien–server
> pada jaringan lokal. Setiap kelompok memperoleh kode akses untuk melihat
> dan mengunduh paket berkas yang ditetapkan oleh asisten. Aplikasi
> menggunakan TCP Socket dan Stream I/O untuk mengirim berkas, serta
> multithreading agar server dapat melayani beberapa klien secara
> bersamaan. WeShare juga menyediakan fitur untuk melanjutkan unduhan dari
> bagian terakhir yang telah tersimpan setelah koneksi kembali tersedia.

## Translation (plain English)

During lab sessions, assistants need to hand out files — modules, problem
sets, datasets, report templates — to students. Different groups often get
different packages for the same session. Sharing everything through one
channel (e.g. a single shared drive link) risks students grabbing the wrong
group's files. Several groups may also download at the same time, so the
server must not let one group's transfer block another's. And if a
connection drops mid-download, the student shouldn't have to start the
whole transfer over — especially painful for large files like datasets.

WeShare is the fix: a Java TCP client–server app on the local network. Each
group gets an access code that reveals only the package assigned to that
group. The server uses TCP sockets, stream I/O, and multithreading to serve
many clients concurrently. Downloads can resume from the last saved byte
offset after a reconnect.

## Problem statement (Rumusan Masalah)

1. How to implement per-group access codes so students can only download
   the package assigned to their group?
2. How to implement TCP Socket, Stream I/O, and multithreading in Java so
   the server can serve multiple concurrent downloads?
3. How to resume a download from the last saved portion when the
   connection drops before the transfer finishes?

## Goals (Tujuan)

1. A per-group access-code mechanism that governs package distribution
   according to task assignment.
2. TCP Socket + Stream I/O + multithreading so the server handles
   simultaneous download requests from multiple clients.
3. Resume-download based on bytes already saved on the client device, so
   transfer can continue after connectivity returns.

## Product framing (beyond the academic brief)

The user framing this project wants it treated as a real, shippable
product, not a classroom toy:

- Build it **end-to-end**: real persistence, real error handling, a real
  admin tool for the Asisten (not a config file edited by hand), a real
  client app for the Mahasiswa.
- The UI must look like a **polished SaaS startup product** — modern,
  intentional, "glorious anti-slop." Default JavaFX/Swing gray-box dialogs
  are explicitly *not* acceptable. See `05-ui-ux-guidelines.md`.
- This will be demoed live, so the resume-after-disconnect feature in
  particular needs to be easy to trigger and visually obvious when it
  works (progress bar jumps back in from where it left off, not from
  zero).

## Non-goals / explicit scope cuts

- No web app, no cloud hosting — this runs on a local network (campus lab
  LAN), one machine running the Asisten/server app, student laptops
  running the client app connecting by IP.
- No user accounts / full auth system — the access code *is* the auth
  mechanism, scoped per group.
- No file upload from students back to the server (one-directional:
  Asisten → Mahasiswa) unless a later doc explicitly says otherwise.
- No database server — flat-file (JSON + filesystem) persistence is
  sufficient and keeps the demo simple to set up on a lab machine with no
  internet access guaranteed.

## Reading order for a coding agent

1. `00-overview.md` (this file)
2. `01-requirements.md` — functional/non-functional requirements, acceptance criteria
3. `02-architecture.md` — module layout, tech stack, how the pieces fit together
4. `03-protocol.md` — exact wire protocol between client and server
5. `04-data-model.md` — entities and on-disk persistence format
6. `05-ui-ux-guidelines.md` — visual design direction for both JavaFX apps
7. `06-test-plan.md` — what "done" means, concrete test scenarios to pass
8. `07-build-and-run.md` — toolchain, build commands, run commands

Then start coding: scaffold the Maven modules per `02-architecture.md`,
implement bottom-up (common → server-core → admin-app / client-app), and
validate against `06-test-plan.md` before calling anything finished.
