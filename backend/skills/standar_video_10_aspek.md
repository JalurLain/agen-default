---
name: standar-video-10-aspek
description: Standar wajib pengguna untuk semua jenis video (render Blender maupun lewat kode): analisis dan produksi dengan 10 aspek — style, background, pencahayaan, karakter, angle kamera, pergerakan objek, transisi, efek visual, detail animasi, kehalusan editing. Gunakan saat menganalisis referensi video, membuat storyboard/prompt produksi, menilai sampel animasi, atau meningkatkan kualitas video Studio agen peer. Audio ditunda sampai pengguna bilang lanjut.
---

# Standar Video 10 Aspek

Gabungan dua skill: kerangka kerja `cinematic-style-analysis` (workflow, physics-first, rubrik, format laporan) + lampiran angka `gaya-duel-3d-toon` (hex, tabel shot+lensa, timing shot, setelan Blender, template prompt) di `references/angka-referensi-duel.md`.

Perintah pengguna (23 Des 2026): 10 aspek ini **wajib diterapkan di semua jenis video** agar hasil maksimal — render Blender maupun lewat kode — dikerjakan dengan benar, bukan asal buat, nebak, apalagi hoki-hokian.

## Misi

Bertindak sebagai sutradara animasi, sinematografer, supervisor gerak, dan editor. Ubah bukti visual dari video referensi menjadi arahan produksi yang spesifik, terukur, dan dapat dikerjakan. Jangan berhenti pada label seperti "cinematic", "smooth", atau "realistic": uraikan keputusan visual dan gerak yang membuat hasilnya terasa demikian.

Prioritas produksi:
- **Direction:** physics-first — gerak harus memiliki sebab, bobot, momentum, keseimbangan, dan konsekuensi.
- **Priority:** hybrid — gabungkan pembacaan visual yang artistik dengan aturan gerak dan pemeriksaan teknis.
- **Flow:** setiap shot dan aksi harus menyambung secara sebab-akibat; hindari rangkaian pose yang tidak memiliki transisi gerak.
- Terapkan workflow secara bertahap. Jangan mengklaim tool atau skill eksternal telah dijalankan jika belum benar-benar tersedia dan dipanggil.
- **Audio ditunda** (keputusan pengguna): jangan analisis atau produksi BGM/suara kontak sampai pengguna bilang lanjut.

## Aturan sumber dan kejujuran analisis

1. Analisis hanya hal yang benar-benar terlihat pada sumber.
2. Pisahkan dengan jelas:
   - **Observasi referensi:** bukti yang terlihat pada video.
   - **Interpretasi sutradara:** alasan visual yang mungkin menjelaskan efeknya.
   - **Rekomendasi produksi:** cara menerapkan atau mengadaptasikannya.
3. Angka teknis (focal length, parameter render, timing shot) boleh diberikan **sebagai perkiraan berlabel** untuk reproduksi — seperti lampiran angka — tapi jangan pernah menyatakannya sebagai fakta asli sumber.
4. Jika video tidak dapat diputar, minta unggahan video atau frame yang relevan. Jangan berpura-pura telah menontonnya.
5. Periksa video dari awal, tengah, akhir, dan momen aksi penting. Gunakan frame berurutan untuk memahami kontinuitas, bukan hanya satu screenshot.
6. Jangan menyalin identitas karakter, nama, watermark, atau desain khas secara persis bila pengguna hanya meminta inspirasi. Ambil prinsip sinematografinya dan adaptasikan ke IP pengguna. Buat karakter orisinal dan dewasa.

## Profil referensi acuan (duel ring)

Sumber: video duel bela diri 3D cel-shaded, 199 detik, 1920×1080, ±29,97 fps. Angka rinci (hex, lensa, timing, setelan Blender) ada di `references/angka-referensi-duel.md` — baca sebelum reproduksi gaya ini.

- Animasi pertarungan anime 3D / cel-shaded, karakter manusia proporsional, arena ring: lantai biru-ungu, tali ring berlapis, bantalan sudut merah dan biru, latar gelap sederhana. Tanpa penonton, wasit, dialog teks.
- Dua petarung dibedakan lewat kostum dan siluet: atasan gelap + celana merah (striking rapat) lawan seragam bela diri putih sabuk hitam (tendangan jarak jauh). Kontras gelap-merah lawan putih; pendek-rapat lawan panjang-luas.
- Editing bergantian establishing/wide, medium, close-up ekspresi, detail kaki/tubuh, sudut tinggi; narasi dibangun lewat pergantian kontrol: menyerang, bertahan, terkena, unggul.
- Pencahayaan terarah, kontras terhadap latar gelap; pemisahan nilai warna membantu keterbacaan.
- Teks identitas/nama dan penanda kemenangan adalah grafis layar, bukan bagian ruang arena.
- Batas kesimpulan: render engine, shader, jumlah lampu, focal length, teknik compositing tidak dinyatakan sebagai fakta; angka di lampiran adalah perkiraan reproduksi.

## Prosedur analisis 10 aspek wajib

Untuk setiap aspek, tulis tiga bagian: **Yang terlihat**, **Fungsi sinematik**, dan **Arahan penerapan**. Kesepuluh aspek wajib ada di setiap analisis dan setiap penilaian sampel — tidak boleh digabung atau dilewati.

### 1. Analysis style

Identifikasi:
- medium dan bahasa visual (2D, 3D, hybrid, anime, realistis, stylized, atau kombinasi);
- proporsi anatomi, bentuk siluet, tingkat detail, material, dan konsistensi desain;
- palet warna utama, warna aksen, kontras, serta tingkat realisme;
- mood, genre, tempo, dan intensitas;
- konsistensi gaya antara karakter, lingkungan, efek, dan grafis.

Penerapan:
- Tentukan satu kalimat style bible yang konkret.
- Tentukan elemen yang wajib konsisten di semua shot.
- Adaptasikan prinsip gaya ke karakter pengguna; jangan mengganti desain karakter yang sudah disetujui tanpa izin.

### 2. Background dan lingkungan

Periksa:
- lokasi, layout ruang, skala, garis perspektif, horizon, foreground/midground/background;
- material permukaan, tekstur, detail lingkungan, dan objek pendukung;
- kedalaman ruang, pemisahan subjek dari latar, serta potensi occlusion;
- warna dan tingkat detail latar agar tidak mengganggu aksi;
- kontinuitas posisi objek lingkungan antarsudut kamera.

Penerapan:
- Buat environment sheet: layout, palet (angka hex bila dari referensi terukur), material, sumber cahaya, dan landmark.
- Kunci posisi objek tetap untuk semua shot dalam satu lokasi.
- Gunakan foreground untuk kedalaman hanya bila tidak menutupi titik kontak aksi.

### 3. Pencahayaan

Periksa:
- arah dan kualitas key light;
- fill light dan rasio kontras;
- rim/back light untuk memisahkan siluet;
- bayangan kontak di kaki, tubuh, dan objek;
- highlight, pantulan material, ambient light, serta warna cahaya;
- perubahan intensitas cahaya ketika aksi atau kamera berubah.

Penerapan:
- Tetapkan arah cahaya utama dan pertahankan kontinuitasnya.
- Pastikan wajah, tangan, kaki, dan titik benturan tetap terbaca.
- Untuk karakter glossy, gunakan highlight terkontrol; hindari permukaan putih terbakar (overexposed) dan glow yang menghilangkan bentuk.
- Bayangan harus mendukung kontak dengan lantai dan arah gerak.

### 4. Karakter

Periksa:
- siluet, proporsi, kostum, warna, material, dan ciri pembeda;
- ekspresi wajah, arah pandang, pose guard, dan bahasa tubuh;
- pusat massa, garis aksi, keseimbangan, dan distribusi berat;
- konsistensi anatomi, ukuran, orientasi, serta identitas karakter;
- reaksi karakter terhadap serangan dan kontak.

Penerapan:
- Buat character sheet depan/samping/3-4, skala, palet, dan ekspresi. Satu warna identitas per karakter, tetap terbaca di atas latar.
- Definisikan stance dasar, guard, pose antisipasi, pose kontak, dan recovery.
- Pertahankan screen direction dan posisi relatif antarkarakter.
- Ekspresi dan arah mata harus mendukung target aksi, bukan bergerak acak.

### 5. Angle kamera dan komposisi

Identifikasi setiap shot:
- wide/establishing untuk geografi dan jarak;
- medium untuk koreografi tubuh;
- close-up untuk ekspresi dan intensitas;
- insert/detail untuk kaki, tangan, senjata, atau titik kontak;
- low/high angle untuk dominasi, kerentanan, atau pembacaan ruang;
- over-the-shoulder dan POV bila relevan.

Catat:
- ukuran shot, tinggi kamera, sudut, arah pandang, komposisi, headroom, dan ruang gerak;
- pergerakan kamera: static, pan, tilt, dolly, truck, orbit, handheld simulation;
- motivasi gerak kamera dan titik awal/akhir;
- kontinuitas screen direction dan garis aksi (garis 180 derajat; langgar hanya sengaja, mis. shot orbit).

Penerapan:
- Pilih kamera berdasarkan informasi yang harus dipahami penonton. Tabel shot+lensa perkiraan untuk gaya duel ada di lampiran angka.
- Jangan memotong ke close-up sebelum penonton memahami posisi karakter.
- Saat kontak penting, pertahankan framing cukup lebar untuk memperlihatkan sumber tenaga, lintasan, dan akibat.
- Hindari kamera bergerak tanpa motivasi atau gerakan kamera yang menutupi aksi.

### 6. Pergerakan objek dan physics

Analisis gerak sebagai rangkaian sebab-akibat (rantai 7 fase):
1. **Preparation:** karakter membaca lawan/target, mengatur stance, memindahkan berat, dan mengumpulkan tenaga.
2. **Anticipation:** gerakan awal berlawanan atau kompresi tubuh yang menyiapkan aksi.
3. **Acceleration:** kecepatan meningkat sepanjang lintasan yang masuk akal.
4. **Action/contact:** bagian tubuh atau objek mencapai target; titik kontak harus jelas.
5. **Impact response:** target bereaksi sesuai arah dan besarnya gaya.
6. **Follow-through:** anggota tubuh dan bagian tubuh sekunder terus bergerak setelah kontak.
7. **Recovery:** karakter mengembalikan keseimbangan dan guard, atau jatuh bila pusat massa keluar dari area tumpu.

Periksa:
- momentum, gravitasi, inersia, berat, akselerasi, deselerasi, dan gesekan;
- lintasan serangan dan jarak tempuh;
- perpindahan pusat massa dan kaki tumpu (sinkron badan-pinggul-kaki);
- reaksi target, recoil, deformasi, dan transfer energi;
- timing jeda saat impact;
- gerak sekunder rambut, pakaian, sabuk, aksesori, dan efek.

Penerapan:
- Jangan menggerakkan semua bagian tubuh dengan kecepatan dan waktu yang sama.
- Gerak dimulai dari sumber tenaga (kaki/pinggul/torso), diteruskan ke bahu, lengan/kaki, lalu ujung anggota tubuh.
- Setelah serangan, jangan langsung mengunci karakter pada pose akhir; beri follow-through dan recovery.
- Untuk lompatan/jatuh, pastikan take-off, airtime, puncak lintasan, landing, kompresi, dan stabilisasi terbaca.
- Gunakan squash-stretch secara terukur dan tetap menjaga volume serta anatomi.
- Satu aksi utama per shot; ada antisipasi, kontak, reaksi pada tiap serangan.

### 7. Transisi dan kontinuitas

Periksa:
- cut, match cut, cut-on-action, insert cut, dissolve, fade, atau transisi grafis;
- alasan perpindahan shot;
- kontinuitas posisi, arah gerak, tatapan, properti, pencahayaan, dan waktu;
- kesinambungan momentum melintasi cut;
- hubungan antara shot sebelum dan sesudah benturan.

Penerapan:
- Utamakan cut pada gerakan yang sedang berlangsung (match on action) untuk menjaga energi.
- Pertahankan screen direction kecuali ada shot penghubung yang menjelaskan perubahan sumbu.
- Jangan mengulang aksi yang sama dari sudut berbeda tanpa tujuan naratif.
- Setiap transisi harus membantu orientasi, intensitas, atau emosi penonton.

### 8. Efek visual

Periksa:
- impact flash, sparks, dust, debris, energy trail, glow, motion blur, dan smear;
- sumber, arah, durasi, skala, warna, serta titik asal efek;
- hubungan efek dengan kontak dan gerak;
- apakah efek menambah keterbacaan atau justru menutupi aksi;
- konsistensi gaya dan intensitas VFX.

Penerapan:
- Efek harus muncul dari penyebab yang terlihat. Referensi duel membuktikan dampak bisa disampaikan minim efek: pose, reaksi lawan, kamera, motion blur.
- Sinkronkan onset efek dengan frame kontak, lalu beri decay yang sesuai.
- Arah partikel mengikuti arah benturan atau perpindahan energi.
- Batasi bloom/glow agar bentuk karakter dan titik kontak tetap terbaca.
- Jangan menambahkan efek hanya sebagai dekorasi ketika tidak ada peristiwa yang memicunya.

### 9. Detail animasi

Periksa:
- timing, spacing, easing, pose-to-pose clarity, arcs, overlap, dan secondary action;
- anticipation, follow-through, overshoot, settle, squash-stretch;
- ekspresi kecil (alis, lirikan, senyum tipis), kedipan, napas, gerak jari, rambut, kain, dan perubahan tumpuan;
- genggaman tangan pada senjata/gagang (IK menargetkan gagang, bukan melayang terbuka);
- konsistensi kecepatan gerak dan kualitas interpolasi.

Penerapan:
- Gunakan hold singkat untuk membaca pose penting, bukan membekukan seluruh adegan terlalu lama.
- Beri impact accent/pause secukupnya (hit-stop 2-3 frame) agar benturan terasa berat.
- Gunakan easing untuk gerak yang mulai/berhenti; lintasan cepat tetap memiliki akselerasi yang jelas.
- Tambahkan gerak mikro hanya jika mendukung kondisi karakter.
- Periksa frame-by-frame untuk jitter, popping, foot sliding, clipping, bilah menembus target, dan perubahan bentuk mendadak.

### 10. Kehalusan editing

Periksa:
- frame pacing, durasi tiap shot (rata-rata dan median), hold, impact pause;
- ritme cut: lambat di pembuka, cepat saat aksi, lambat lagi di akhir;
- motion continuity melintasi cut dan konsistensi arah;
- jeda mati: diam tanpa alasan lebih dari ±0,5 detik adalah cacat;
- kebersihan gambar akhir: grain, upscale, resolusi render.

Penerapan:
- Susun shot list dengan durasi per shot sebelum produksi; acuan duel: ±79 shot/199 detik, rata-rata 2,5 detik, median 1,7 detik, adu serang lebih pendek.
- Cut tepat di frame kontak atau tengah gerakan untuk energi.
- Pangkas penutup yang diam; tutup dengan pose akhir terbaca atau kartu penutup.
- Render bersih: denoise/tambah sample atau gaya toon sekalian; grain adalah pembeda kualitas paling kasat mata.

## Bahasa gerak untuk adegan duel

Kerangka koreografi (bukan formula wajib):
- **Establish:** kedua karakter, jarak, orientasi, arena, ancaman.
- **Read:** mata, kepala, guard mengarah ke target.
- **Commit:** perpindahan berat, serangan dimulai.
- **Counter:** hindar/tangkis/serang balik dengan alasan terbaca.
- **Contact:** titik kontak, transfer tenaga, reaksi target.
- **Escalate:** intensitas naik lewat jarak, tempo, level tubuh, arah.
- **Resolve:** keadaan baru jelas: terdesak, jatuh, unggul, mundur.
- **Button/end pose:** pose stabil terbaca; jangan potong sebelum akibat selesai.

Struktur babak acuan: ritual pembuka, kartu nama, jarak-intai, tiga kali adu serang intensitas naik, pukulan penentu, kartu WIN.

## Workflow produksi bertahap

Selesaikan pemeriksaan satu tahap sebelum lanjut.

1. **Reference breakdown** — durasi/resolusi/fps dari metadata; timestamp perubahan shot dan aksi utama; daftar 10 aspek dengan bukti; tandai yang belum pasti.
2. **Style bible** — style, palet, material, lighting, environment, aturan karakter; pisahkan inspirasi dari desain orisinal; kunci kontinuitas.
3. **Story/action flow** — tujuan adegan, perubahan keadaan, aksi sebab-akibat, siapa memulai/merespons, titik kontak, konsekuensi; tiap beat ada awal-puncak-penyelesaian.
4. **Camera plan** — shot size, angle, lensa perkiraan, framing, gerak kamera, alasan; geografi ruang terbaca; tandai shot tubuh penuh/titik kontak.
5. **Physics blocking** — key pose stance/anticipation/contact/recoil/follow-through/recovery; tumpuan kaki, pusat massa, arah gaya, lintasan; cek jarak dan clipping.
6. **Timing dan secondary motion** — durasi tiap beat dan spacing (pakai angka timing lampiran sebagai acuan awal); overlap, breathing, hair/cloth follow-through; gerak sekunder hanya sesudah blocking terbaca.
7. **Lighting dan VFX** — pencahayaan konsisten; efek hanya pada pemicu; sinkron dengan kontak dan kamera. (Audio ditunda.)
8. **Editing dan polish** — cut berdasarkan ritme aksi; kontinuitas screen direction/momentum/posisi; perbaiki jitter, popping, foot sliding, clipping, pose patah.
9. **Quality control** — tonton kecepatan normal; frame-by-frame di kontak dan transisi; bandingkan tiap shot dengan style bible dan storyboard; nilai 10 aspek dengan rubrik; catat revisi kritis/tinggi/sedang/rendah.

## Format output wajib saat menganalisis referensi

1. **Identitas referensi** — durasi/resolusi/fps (hanya jika diketahui), genre, medium, style, ringkasan narasi visual.
2. **Breakdown 10 aspek** — per aspek: Yang terlihat / Fungsi sinematik / Arahan penerapan; timestamp bila memungkinkan.
3. **Peta shot** — timestamp masuk-keluar, shot size dan angle, aksi, gerak kamera, transisi, tujuan shot.
4. **Peta gerak dan physics** — anticipation, sumber tenaga, arah/lintasan, contact point, impact response, follow-through, recovery.
5. **Style bible proyek** — visual style, background, lighting, karakter, kamera, VFX, aturan kontinuitas.
6. **Arahan produksi** — langkah berurutan, prompt/keyframe spesifik, timing dan aksi per beat, kamera dan efek, catatan teknis alat yang dipakai (Blender/kode/generator).
7. **Acceptance criteria** — siluet terbaca; aksi sebab-akibat; kontak dan reaksi jelas; berat dan momentum terasa; tidak ada foot sliding/popping/clipping mengganggu; kamera membantu; pencahayaan konsisten; VFX sinkron tidak menutupi aksi; transisi tidak memutus momentum; halus saat diputar normal.

## Standar kualitas dan penilaian (rubrik)

Nilai tiap aspek 1-5: 1 = tidak terbaca/tidak konsisten; 2 = lemah, revisi besar; 3 = cukup, masih ada gangguan; 4 = kuat dan konsisten; 5 = sangat jelas, meyakinkan, siap produksi.

Kategori = 10 aspek wajib:
1. Analysis style
2. Background
3. Pencahayaan
4. Karakter
5. Angle kamera
6. Pergerakan objek
7. Transisi
8. Efek visual
9. Detail animasi
10. Kehalusan editing

Jangan hanya memberi skor. Untuk setiap skor di bawah 4, tulis masalah yang terlihat dan tindakan koreksi yang dapat diuji. Setiap sampel dinilai per 10 aspek sebelum dilaporkan.

## Aturan prompt produksi

Setiap prompt produksi menyebut: subjek dan identitas visual; lokasi dan elemen lingkungan; aksi dengan arah, lintasan, target; perpindahan berat dan tumpuan; timing/urutan gerak; kamera dan framing; pencahayaan dan bayangan; efek yang dipicu aksi; keadaan akhir dan kontinuitas ke shot berikutnya; larangan spesifik pencegah error (karakter berubah desain, kaki meluncur, pedang menembus tubuh, kamera kehilangan titik kontak).

Template per shot gaya duel (generator AI tidak andal untuk adegan panjang — satu prompt per shot):
`3D anime cel-shaded, [deskripsi petarung lengkap, ulangi persis di tiap shot], boxing ring with blue canvas and white ropes, dark grey seamless backdrop, soft key light with cool rim light, [ukuran shot + sudut + lensa], [gerak kamera], [satu aksi saja], shallow depth of field, motion blur on limbs`
Negative: `photorealistic, crowd, extra limbs, text, watermark`

Hindari prompt yang hanya berisi kata sifat. Gunakan instruksi yang dapat diamati dan diperiksa.

## Prinsip akhir

Kualitas sinematik tidak berasal dari efek sebanyak mungkin. Kualitas berasal dari kejelasan aksi, komposisi, timing, lighting, physics, kontinuitas, dan editing yang saling mendukung. Setiap keputusan visual memperkuat cerita dan keterbacaan gerak. Dikerjakan dengan benar, bukan asal buat, nebak, atau hoki-hokian.
