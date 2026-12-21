# MULTWIN — Spek v1 (terkompres, usulan kunci)

Android + Windows. Multi-akun **Claude, Muse, GPT, Gemini** saja.
UI bahasa Indonesia, tema gelap/terang/sistem. Branding orisinal, disclaimer
tidak berafiliasi. Rencana dijual: cek merek ID + domain + toko aplikasi dulu.

## Mode per akun
- **Penuh**: WebView terisolasi (Android: ProfileStore; Windows: profil
  WebView2). Login, Spaces Muse, approval, upload. **1 aktif saja**,
  sisanya hibernasi. Alasan: proxy Android/Windows bersifat global per
  proses, bukan per profil; 2-3 hangat + proxy beda = mustahil.
- **Ringan v1**: panel native lokal (status, draft prompt, salin, lompat ke
  Penuh). Chat protokol native hasil reverse (Muse/GPT di repo A) **bukan
  v1 jualan**: rapuh + risiko ToS/sanksi akun. Slot arsitektur disiapkan,
  diisi hanya bila legal & stabil. Claude/Gemini memang belum ada jalurnya.

## Inti v1
Tambah/rename/hapus/reset sesi per provider. Kartu: nama, provider, status
login, kuota+reset **hanya bila provider terbukti menyediakannya**
(Muse/GPT), selain itu tulis "tidak tersedia", jangan kosongkan.
Ganti akun 1 ketuk. Tanpa cloud sync: Android & Windows login sendiri-sendiri.

## Proxy (opsi, default MATI, langsung)
Manual HTTP/SOCKS host/port/user/pass saja di v1; link langganan
(Clash/vmess/dll) = v2, itu sing-box dan membengkakkan aplikasi.
Wizard bahasa sederhana, peringatan proxy gratis, Tes Koneksi sebelum aktif,
1 akun = 1 proxy tetap (sticky), indikator aktif. Ganti IP hanya bila
penyedia proxy memberi banyak endpoint, selain itu tombol nonaktif jujur.
Proxy mati saat aktif = akun dijeda + notifikasi, **tidak** fallback ke IP
asli. Password proxy wajib terenkripsi (Keystore/DPAPI) sebelum dijual.

## Dibuang v1
Provider lain, WeChat/QQ, computer-use/MCP, ekstensi, sync, notebook,
group orchestration, import cookie, protokol lightweight, langganan proxy.
v2 kandidat: notifikasi approval, smart-switch kuota, backup terenkripsi,
group/broadcast, langganan proxy.

## Arsitektur (koreksi dari draft)
Bukan Tauri di Android: profileIdentifier Tauri tidak mendukung Android.
Android = Kotlin native tipis (ProfileStore + ProxyController).
Windows = Tauri 2 (profil WebView2; proxy beda = environment/proses beda,
jadi tetap 1 Penuh aktif). UI & bahasa disamakan lewat design token,
bukan memaksa satu runtime.

## Risiko yang mengunci/tidak
1. Isolasi 2 akun provider sama di Android, bertahan setelah restart.
2. Login Google di WebView diblokir (disallowed_useragent): uji Gemini &
   tombol Google di Claude/GPT/Muse. Gagal = perlu jalur login lain yang
   sah, bukan akal-akalan user-agent.
3. Multi-akun + proxy + baca kuota/DOM bisa melanggar ketentuan provider.
   Wajib Ketentuan + Privasi (data lokal), peringatan di aplikasi, dan
   jangan memasarkan sebagai cara mengakali batas/kuota.
4. Signing: APK + installer Windows (SmartScreen), kebijakan toko aplikasi
   untuk wrapper WebView dicek terpisah.
