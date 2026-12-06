# SideEvent

Plugin minigame untuk SMP yang menjalankan satu event dalam satu waktu. Versi ini menargetkan **Paper 26.2 dan Java 25**. Build memakai Paper API 26.2 build 135.

| Minigame | Cara main | Region khusus |
| --- | --- | --- |
| Red Light Green Light | Lari saat lampu hijau, berhenti saat merah, dan capai garis finish. | `finish`, volume yang dilewati di garis akhir. |
| TNT Tag | Pukul peserta lain untuk mengoper TNT sebelum timer habis. | Tidak perlu region khusus. |
| TNT Run | Terus bergerak saat lantai di belakangmu menghilang. | `floor`, mencakup lantai yang boleh hilang. Mendukung beberapa tingkat. |
| Musical Chairs | Naik minecart ketika musik berhenti. Pemain tanpa kursi gugur. | `minecart`, satu blok tinggi di udara tepat di atas lantai solid. |
| Block Party | Berdiri di warna yang ditentukan saat lantai lain menghilang. | `floor`, satu blok tinggi. |

## Instalasi dan build

1. Hentikan event aktif sebelum mengganti JAR. Jika sudah memakai SideEvent, cadangkan world dan folder `plugins/SideEvent/`.
2. Masukkan `SideEvent-0.1.2-alpha.jar` ke folder `plugins/`, lalu jalankan Paper dengan Java 25.
3. Buat atau load world event terpisah. Nama default-nya `events`. Set `world` di `config.yml` kalau namanya berbeda.
4. Gunakan PlaceholderAPI jika server perlu menampilkan `%event_win%`.

Untuk build dari source, jalankan `./gradlew clean build` dengan JDK 25. Di Windows, gunakan `gradlew.bat clean build`. Hasilnya ada di `build/libs/SideEvent-0.1.2-alpha.jar`. Workflow GitHub Actions juga menghasilkan artefak JAR.

## Setup arena

Contoh untuk TNT Run dengan arena bernama `desert`.

1. Jalankan `/event arena create tnt-run desert` dari dalam game. Gunakan `/event setup` untuk membuka arena lagi.
2. Ambil wand dengan `/event wand`, pilih `/event region bounds`, lalu klik kiri dan kanan di dua sudut arena. Sertakan seluruh area permainan dan ruang jatuh. `/event setpos1` dan `/event setpos2` menyimpan blok di posisi berdiri jika sudutnya ada di udara.
3. Berdiri di titik join dan jalankan `/event setspawn`. Berdiri di titik penonton yang aman dan jalankan `/event setspectator`. Keduanya harus di dalam bounds.
4. Untuk ruang tunggu yang bisa dipakai bergerak, pilih `/event region spawn` dan tandai dua sudutnya. Titik join harus di dalam region ini. Tanpa region tersebut, pemain menunggu di titik spawn. `/event setstart` menyimpan titik mulai permainan bila berbeda dari titik join.
5. Pilih `/event region floor` dan tandai lantai. Pada TNT Run mode `classic`, gunakan sand, red sand, atau gravel dengan TNT di bawahnya. Pada mode `custom`, atur material di `games.tnt-run.blocks`. Bila ruang tunggu dipisah, letakkan start di atas lantai permainan.
6. Gunakan `/event arena setmin tnt-run desert 4` dan `/event arena setmax tnt-run desert 32` untuk batas peserta. Jalankan `/event validate` lalu `/event start tnt-run desert`.

Untuk Musical Chairs, siapkan ruang yang cukup bagi jumlah kursi dan jarak antarkursi yang dipakai. Untuk Block Party, pilih `floor-mode: random` untuk membuat tile warna atau `floor-mode: custom` untuk membaca warna lantai yang sudah dibangun. Untuk TNT Tag, aturan PvP di world dan plugin proteksi harus mengizinkan hit supaya TNT bisa dipindahkan. SideEvent membatalkan damage-nya.

Arena lama tetap memakai nama region `special` di YAML. Alias `/event region special` juga tetap didukung. Edit langsung tersimpan. `/event cancel` menutup setup, sedangkan `/event clearstart` dan `/event clearspawnregion` menghapus pengaturan opsional yang bersangkutan.

## Command

| Penggunaan | Command |
| --- | --- |
| Pemain | `/event join`, `/event leave`, `/event status` |
| Kontrol event | `/event start <game> [arena]`, `/event forcestart`, `/event stop` |
| Kelola arena | `/event setup`, `/event arena list`, `/event arena <create\|edit\|delete\|enable\|disable\|setmin\|setmax> <game> <arena> [jumlah]` |
| Cek setup | `/event setupstatus`, `/event validate` |
| Konfigurasi dan recovery | `/event reload`, `/event recover` |
| Hadiah | `/event reward <set\|add\|remove\|list> <game> [rank] [command]` |

`sideevent.join` aktif untuk semua pemain secara default. `sideevent.admin` default untuk operator dan mencakup permission setup, start, stop, reward, dan reload.

## Konfigurasi dan reward

- `config.yml` mengatur timer, mekanik per game, dan scheduler. Scheduler default mati. Interval dan jadwal berdasarkan jam dapat aktif bersamaan.
- `arenas.yml` menyimpan lokasi, status arena, serta override min/max peserta.
- `messages.yml` memakai MiniMessage untuk pengumuman. Pesan `/event join` bisa diklik dari klien Java.
- `rewards.yml` memetakan peringkat ke command console dan menerima variabel `%player%` serta `%uuid%`. `%event_win%` bertambah satu untuk setiap pemain yang mendapat rank yang terdaftar, termasuk jika daftar command rank itu kosong. Default-nya rank 1–3 tanpa hadiah ekonomi.

```yaml
musical-chairs:
  '1':
    - 'eco give %player% 50000'
  '2': []
```

Pemain yang meninggalkan pertandingan saat masih aktif dianggap gugur tanpa rank. Pemain yang sudah tereliminasi atau mencapai finish masih bisa mendapat reward setelah keluar. Red Light Green Light hanya memberi rank kepada finisher.

Data pemain dipulihkan dari snapshot saat keluar, event berakhir, atau pemain kembali online. TNT Run dan Block Party menyimpan blok lantai sebelum mengubahnya. Jika world arena belum tersedia untuk recovery, load world dan jalankan `/event recover`. Simpan folder recovery selama proses pemulihan.

Perubahan lantai dan penulisan recovery berjalan sinkron. Uji ukuran arena dan jumlah peserta di staging. Hadiah berupa command console bergantung pada plugin tujuan. Jika proses server terhenti antara pencatatan dan eksekusi command, periksa log serta saldo atau item pemain.

## Struktur source

- `SideEvent` mendaftarkan plugin dan membuka sesi. `EventScheduler` mengatur jadwal otomatis.
- `EventCommand`, `ArenaSetup`, dan `SetupMenu` menangani command, pemilihan lokasi, dan GUI arena.
- `EventSession` menangani countdown, peserta, spectator, hasil, dan penutupan pertandingan. Mekanik masing-masing minigame ada di paket `game`.
- `PlayerStore`, `ArenaJournal`, `RewardStore`, dan `Wins` menangani snapshot, pemulihan arena, hadiah, dan statistik.
