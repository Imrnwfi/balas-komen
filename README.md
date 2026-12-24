# Balas Komen

Balas komen TikTok dan YouTube dengan jawapan siap, terus dari keyboard Android. Setiap petak ialah satu app, dengan nama, logo dan warna logonya.

- **Web** (`docs/`): tambah, ubah dan susun jawapan, kemudian hantar ke keyboard.
- **Keyboard Android** (`android/`): pilih petak app, tekan jawapan. Teks masuk ke ruangan komen; anda sendiri yang tekan Hantar.

## Terbitkan web

Di GitHub: Settings, Pages, pilih branch `main` dan folder `/docs`, kemudian Save.

## Pasang keyboard

Perlukan Android 6 atau lebih baharu.

1. Muat turun [`balas-komen.apk`](docs/balas-komen.apk) di telefon dan pasang.
2. Buka app Balas Komen, tekan **Buka tetapan keyboard** dan hidupkan Balas Komen.
3. Kembali ke app dan tekan **Pilih keyboard**.

Untuk kembali ke keyboard biasa, tekan butang glob. Tekan lama untuk pilih keyboard lain.

Untuk ke Balas Komen terus dari Gboard, matikan Emoji key dalam Preferences Gboard supaya glob keluar, kemudian ketik glob.

Versi 1.8 guna kunci tandatangan baharu. Jika versi 1.7 atau lebih lama sudah dipasang, simpan jawapan melalui Sandaran, buang app lama, kemudian pasang yang baharu.

## Kemas kini terus dari Setempat

Tekan **Hantar ke keyboard** dalam Setempat, kemudian pilih **Sentiasa** dalam app ini. Selepas itu jawapan diganti tanpa ditanya. App bertanya semula jika jawapan pernah diubah dalam app ini, dan sentiasa bertanya bagi laman lain.

## Cari komen kerap di YouTube

Web boleh membaca sehingga 1,000 komen awam terbaru dan mengumpulkan yang serupa. Anda perlukan API key YouTube Data API v3 sendiri; caranya ada dalam web. Jangan letak key dalam repo ini.

## Privasi

Keyboard tiada kebenaran internet, jadi ia tidak boleh menghantar apa yang ditaip ke mana-mana. Semasa menambah app di web, nama yang dicari dihantar ke carian App Store Apple untuk mendapatkan logo. Link Google Play dan laman lain dihantar ke Microlink untuk tujuan yang sama. Web menyimpan jawapan dan API key dalam browser anda sahaja. Jawapan peribadi tidak masuk ke repo ini; hanya contoh dalam `docs/default.js` yang awam.

## App dari channel

`docs/channel.js` menyenaraikan app yang kerap muncul dalam channel. Web memasukkannya sekali sahaja, bersama jawapan yang ada link video.

## Logo dikemas kini sendiri

Web membandingkan logo dengan App Store setiap 12 jam apabila dibuka. Keyboard membaca logo terus dari app yang dipasang. Logo atau warna yang dipilih sendiri tidak disentuh.

## Bina semula APK

Lihat arahan di bahagian atas `android/build.sh`. Untuk setiap versi baharu, naikkan `versionCode` dalam `AndroidManifest.xml` dan guna kunci tandatangan yang sama. Jangan muat naik fail `.jks` ke GitHub.
