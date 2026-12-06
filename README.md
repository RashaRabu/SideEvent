# SideEvent 0.1.1-alpha

Plugin event sampingan SMP untuk Paper 26.2, Java 25. Source original, tidak menggabungkan source plugin minigame lain. **Belum di-compile dengan Paper API atau diuji di server. Jangan install di server produksi sebelum staging dan backup.**

## Build JAR

1. Install JDK 25 dan Gradle 9.4+.
2. Jalankan `gradle clean build` di folder ini (butuh internet untuk dependency).
3. Jika sukses, JAR ada di `build/libs/SideEvent-0.1.1-alpha.jar`.

Alternatif GitHub: buat repository kosong milik sendiri (private juga bisa), upload isi folder ini termasuk `.github/workflows/build.yml`, buka Actions > Build SideEvent > Run workflow. Jika build sukses, unduh artifact SideEvent, ekstrak JAR. Workflow belum pernah dijalankan. Tidak ada repo GitHub yang dibuat otomatis. Paper API menggunakan versi dinamis `26.2.build.+`; pin build yang berhasil untuk reproduksibilitas.

## Setup server

1. Backup world dan playerdata. Jalankan di server staging Paper 26.2 dengan Java 25.
2. Masukkan JAR hasil build ke plugins, nyalakan server. PlaceholderAPI opsional (dibutuhkan untuk `%event_win%`).
3. Buat dan load world event terpisah bernama `events` memakai metode pengelolaan world server. Plugin tidak membuat world otomatis. Ubah `world` di config.yml bila berbeda. Event world harus loaded sebelum event/recovery.
4. Build arena sendiri. Admin dapat membangun ketika event tidak aktif. Tempat spawn/spectator harus aman, di dalam bounds, dan spectator sebaiknya berada di lokasi yang tidak mengganggu peserta.
5. Setup setiap arena, contoh TNT Run:

```
/event arena create tnt-run desert
/event wand
/event region bounds
# Klik kiri dan kanan dengan axe plugin untuk batas seluruh arena (termasuk area jatuh)
/event setspawn
/event setspectator
/event region special
# Pilih area lantai minigame. Untuk TNT Run boleh mencakup beberapa lantai.
/event arena setmin tnt-run desert 4
/event arena setmax tnt-run desert 32
/event validate
/event start tnt-run desert
```

`/event setspawn` dan `/event setspectator` menyimpan posisi berdiri saat command dilakukan. `/event setpos1` dan `/event setpos2` dapat digunakan sebagai alternatif wand, terutama saat memilih blok udara. `/event setup` membuka GUI pemilihan game/arena dan shortcut setup. Edit arena tersimpan langsung; `/event cancel` hanya keluar dari mode setup, tidak membatalkan edit sebelumnya.

## Spawn region dan region khusus (v0.1.1-alpha)

Arena lama tetap dapat digunakan. Tanpa spawn region, pemain masih dibekukan saat pendaftaran seperti versi sebelumnya. Untuk mengaktifkan gerak bebas:

1. Jalankan `/event arena edit <game> <arena>`, lalu tutup GUI.
2. Jalankan `/event region spawn`. Pilih dua sudut volume area tunggu, termasuk ruang untuk melompat, dengan wand atau `/event setpos1` dan `/event setpos2`. Seluruh volume wajib di dalam bounds.
3. Berdiri di dalam spawn region dan jalankan `/event setspawn`. Ini titik teleport saat join, bukan region.
4. Opsional: `/event setstart` di posisi mulai pertandingan. Untuk TNT Run/Block Party, ketika spawn region diatur, pemain dipindahkan ke start point (atau spawn point jika tidak ada start point) dan lokasi tersebut wajib berada di atas lantai permainan. Red Light Green Light tidak boleh memulai di finish; start point eksplisit wajib di spawn region jika region tersebut ada.
5. Gunakan `/event region finish` (RLGL), `/event region minecart` (Musical Chairs), atau `/event region floor` (TNT Run/Block Party). TNT Tag tidak perlu region khusus. Nama lama `special` masih didukung dan format data lama tetap dipakai.
6. `/event setupstatus` menampilkan posisi yang sudah disimpan dan alasan validasi gagal. GUI juga menampilkan status 0/2, 1/2 atau 2/2. Membuka kembali arena yang sama tidak mereset mode seleksi.
7. `/event validate`, lalu mulai event. Peserta dapat bergerak di spawn region saat JOINING; keluar region diblokir tanpa eliminasi. Setelah start, batas spawn tidak berlaku dan batas arena tetap aktif. Proteksi inventory, teleport dan command tidak berubah.

`/event clearstart` menghapus start point opsional. `/event clearspawnregion` mengembalikan perilaku freeze lama. Semua edit langsung tersimpan. Stop event sebelum mengganti JAR; simpan folder plugin dan backup data. Build dan pengujian gameplay/recovery harus dilakukan ulang.

## Special region tiap game

| Game | Special region |
|---|---|
| Red Light Green Light | Region garis finish yang bisa dimasuki peserta; spawn di garis awal |
| Musical Chairs | Region udara satu blok tinggi tepat di atas lantai solid; minecart muncul acak, tidak perlu tandai lokasi satu per satu. Sediakan cukup ruang untuk 50% dari jumlah maksimum peserta. |
| TNT Run | Seluruh lantai yang boleh hilang; classic membutuhkan sand/red sand/gravel dengan TNT di bawahnya, custom menggunakan daftar `blocks`. Bounds harus mencakup TNT di bawah lantai dan area jatuh. |
| TNT Tag | Tidak perlu special region. World/region protection lain harus mengizinkan hit pemain agar transfer TNT dapat terdeteksi; SideEvent membatalkan damage. |
| Block Party | Region lantai satu blok tinggi. Random membentuk tile warna; custom membaca material yang termasuk daftar `colors`. Jangan buat platform aman di luar floor. |

Gunakan `config.yml` untuk opsi global dan per game; `arenas.yml` untuk override min/max dan lokasi. Ubah `mode: custom` untuk TNT Run atau `floor-mode: custom` untuk Block Party. Pastikan floor TNT Run dan Block Party tidak memuat container atau blok yang membutuhkan tile entity. Validasi command masih bersifat dasar; validasi lantai dan jumlah tempat minecart juga terjadi saat event mulai.

## Reward dan win

`plugins/SideEvent/rewards.yml`:

```yaml
musical-chairs:
  '1':
    - 'eco give %player% 50000'
  '2':
    - 'eco give %player% 25000'
  '3':
    - 'eco give %player% 10000'
  '4':
    - 'eco give %player% 5000'
  '5':
    - 'eco give %player% 2500'
```

`%event_win%` bertambah 1 untuk setiap peserta dengan rank yang ada di rewards.yml, termasuk peringkat 2-5. Daftar kosong `[]` memberi win tanpa menjalankan command. Rank yang tidak ada tidak dihitung. Default rank 1-3, tanpa hadiah ekonomi sampai admin mengisi. Reward console menerima `%player%` dan `%uuid%`. Reward untuk spectator yang keluar setelah eliminasi tetap diproses saat online dan recovery selesai. Peserta yang leave/disconnect saat aktif dianggap forfeited, tidak mendapat reward. Red Light Green Light hanya meranking finisher. Jika semua peserta tereliminasi bersamaan tanpa pemenang atau batas waktu habis tanpa pemenang, event dibatalkan tanpa reward. Untuk game eliminasi, peserta terakhir menang dan ranking berikutnya mengikuti urutan eliminasi terbalik; eliminasi serentak memakai urutan internal (Musical Chairs menggunakan waktu duduk ronde sebelumnya jika tersedia). Kebijakan tie-break ini default alpha, belum disepakati eksplisit.

## Command

`/event join`, `/event leave`, `/event status`, `/event start <game> [arena]`, `/event forcestart`, `/event stop`, `/event reload`, `/event recover`, `/event setup`, `/event arena create/edit/delete/enable/disable/setmin/setmax <game> <arena> [value]`, `/event arena list`, `/event reward set/add <game> <rank> <console command>`, `/event reward remove <game> <rank>`, `/event reward list <game>`.

Permission: `sideevent.join` default true. `sideevent.admin` default op, dengan child setup/start/stop/reward/reload. Tidak ada VIP priority. Tidak ada combat timer bawaan. Jika plugin combat lain membatalkan teleport, join dibatalkan dan data dipulihkan.

Scheduler default **disabled** sampai arena sudah diuji; set `scheduler.enabled: true` dan aktifkan interval/jam tertentu. Keduanya bisa berjalan bersamaan, tanpa voting, satu event aktif. `messages.yml` mendukung MiniMessage untuk announcement dan `/event join` clickable pada Java; Bedrock dapat mengetik manual. Tidak ada integrasi Geyser wajib. Bossbar hanya peserta, tanpa scoreboard/actionbar/title.

## Safety dan batas alpha

- Snapshot player disimpan sebelum inventory dikosongkan (YAML atomic replacement). Data recovery belum dianggap terbukti aman sampai crash test pada Paper yang sebenarnya. Recovery gagal membuat player ditendang dan file tidak dihapus. Jangan hapus folder recovery secara manual. Data ender chest tidak disentuh. Plugin melindungi event melalui Bukkit listeners, namun tidak dapat menjamin perlindungan dari plugin lain yang memodifikasi player secara langsung.
- Floor mutable dicatat sebelum perubahan, di-reset ketika event berakhir atau startup. `World.save()` dan penulisan journal sinkron sengaja dipakai demi durabilitas; ini bisa membuat spike pada arena besar. Belum ada benchmark, reset per tick yang diangsur, atau jaminan exactly-once terhadap crash sistem/file system. Batasi ukuran floor dan peserta. Tidak ada clone world/NMS/SQL.
- Reward eksternal tidak transaksional: tiap command ditandai consumed sebelum dispatch supaya tidak diulang ketika crash. Crash antara penandaan dan dispatch dapat kehilangan reward; cek log dan koreksi manual. Win dan pending reward file terpisah sehingga belum atomic lintas keduanya. Tidak menjamin exactly-once pada plugin ekonomi pihak ketiga.
- GUI dasar untuk navigasi dan setup lokasi; reward/min/max lewat command/YAML, bukan editor GUI penuh. Pengaturan mekanisme game global per minigame, override arena hanya lokasi/min/max/enabled. Arena menu menampilkan hingga 45 arena; arena lebih banyak dapat diedit lewat command.
- Kompatibilitas Java/Bedrock, plugin lain, API 26.2, beban TPS, recovery item kompleks dan exploit belum diverifikasi.
- Event idle tidak menjalankan task minigame; scheduler opsional mengecek satu kali per detik. Event aktif memakai satu repeating task; beberapa game memproses peserta setiap tick, bukan semua pemain. File backup menggunakan cache UUID sehingga tidak memeriksa disk setiap gerakan.

## Checklist staging wajib

- Compile JAR; cek startup dan semua command, PAPI dengan/ tanpa dependency.
- Join/leave, cancel min player, max player, forcestart, spectator, reconnect, restart normal.
- Crash paksa saat join, setelah inventory kosong, saat floor hilang, saat restore, saat reward. Bandingkan inventory, armor, offhand, XP, health, efek, gamemode, lokasi. Cek tidak ada dupe. Lakukan hanya di staging.
- Musical Chairs 32 -> 16 -> 8 -> 4 -> 2 -> 1; cek seat collision dan tidak ada cart tersisa.
- RLGL movement/grace period/finish; TNT Run classic/custom dan multi-floor; TNT Tag hit transfer/cooldown; Block Party random/custom; hasil reward/win rank 1-5.
- Scheduler interval + jam bentrok, world unload, disconnect, plugin teleport, external combat restriction, Geyser/Bedrock.
- Profiling dengan 32/64 peserta; pantau MSPT/TPS, disk dan chunk loading. Jangan pakai di production jika ada kegagalan recovery.
