# Review draft Zoe 2026-12-21

## Yang sudah benar, jangan diubah
4 provider saja; proxy opsi default mati + fail-closed; buang
computer-use/MCP/sync/notebook/group; clean-room dari repo B (tanpa lisensi);
branding orisinal + disclaimer; sadar risiko ToS sebelum jualan.

## Yang kukoreksi
1. Tauri satu codebase -> shell tipis per platform. profileIdentifier tidak
   ada di Android, jadi Tauri Android tetap butuh Kotlin native; memaksa
   Tauri hanya menambah runtime tanpa menyelesaikan isolasi.
2. WebView hangat 2-3 -> 1 Penuh aktif. ProxyController Android berlaku
   untuk semua WebView; proxy WebView2 per proses browser. Hangat banyak +
   proxy per akun tidak bisa coexist. 1 aktif juga paling hemat RAM.
3. Mode Ringan chat native -> keluar dari v1 jualan. Itu reverse protocol:
   putus tiap provider berubah, dan menjualnya memperbesar risiko sanksi
   akun pembeli. Ringan v1 = panel lokal; protokol = eksperimen terpisah.
4. Proxy link langganan -> v2. Parsing Clash/Base64/vmess/vless/ss/trojan/
   hysteria2/tuic = mesin sing-box (Go), lawan dari kata "ringan".
   Manual HTTP/SOCKS menutup kebutuhan sticky 1 akun 1 IP.
5. Kuota semua provider -> hanya yang terbukti. Kartu menulis
   "tidak tersedia" untuk Claude/Gemini sampai ada sumber sah & stabil.
6. Import cookie dibuang itu benar, tapi konsekuensinya login Google di
   WebView kemungkinan diblokir. Ini harus jadi tes spike, terutama Gemini.

## Spike sebelum UI dipoles (urut)
[ ] Android: 2 akun Muse + 2 akun GPT, login, restart, sesi tidak bocor.
[ ] Android: login Gemini; tombol Google di Claude/GPT/Muse. Catat error.
[ ] Android: proxy manual aktif di akun A, ganti akun B tanpa proxy,
    pastikan override benar-benar bersih; matikan proxy, pastikan dijeda.
[ ] Windows: 2 profil WebView2 provider sama; ganti proxy = proses baru.
[ ] Ukur APK & installer hasil build, baru klaim "ringan" dengan angka.

## Status kode di repo ini
Android: kerangka v1 jalan di atas kertas (4 provider, tema, Ringan lokal,
Penuh terisolasi, proxy manual fail-closed) BELUM ter-compile di lingkungan
penulis, build pertama via GitHub Actions adalah verifikasinya.
Windows: skeleton Tauri + UI, belum terverifikasi, jangan dijual dari ini.
Password proxy di kode Android saat ini masih di SharedPreferences:
WAJIB pindah Keystore sebelum distribusi.
