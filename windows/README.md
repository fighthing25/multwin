# MULTWIN Windows

Tauri 2, UI bahasa Indonesia, tema gelap/terang, filter provider,
kartu akun + bar kuota, smart-switch, proxy opsional default mati.

Buka akun = jendela WebView2 terpisah dengan `profileIdentifier` UUID
per akun + folder data per akun. Hanya 1 Mode Penuh aktif, karena proxy
WebView2 bersifat per proses. Proxy tanpa password di v1 Windows;
password proxy dan DPAPI menyusul, jangan simpan password di localStorage.

Build: `npm install` lalu `npm run build` (butuh Rust + WebView2).
Installer NSIS belum ditandatangani, SmartScreen akan memperingatkan
sampai ada sertifikat code signing.

Status: belum ter-compile oleh penulis. Error build pertama adalah
verifikasi, paste log-nya untuk diperbaiki.
