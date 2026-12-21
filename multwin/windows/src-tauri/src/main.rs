#![cfg_attr(not(debug_assertions), windows_subsystem = "windows")]
use tauri::{AppHandle, Manager, WebviewUrl, WebviewWindowBuilder};

#[tauri::command]
fn open_account(
    app: AppHandle,
    account_id: String,
    profile_uuid: Vec<u8>,
    url: String,
    title: String,
    proxy: Option<String>,
) -> Result<(), String> {
    let label = format!("account-{}", account_id);
    // 1 Mode Penuh aktif: proxy WebView2 itu per proses, bukan per profil.
    for (l, w) in app.webview_windows() {
        if l.starts_with("account-") && l != label {
            let _ = w.close();
        }
    }
    if let Some(w) = app.get_webview_window(&label) {
        let _ = w.set_focus();
        return Ok(());
    }
    let bytes: [u8; 16] = profile_uuid
        .try_into()
        .map_err(|_| "profile_uuid harus 16 byte".to_string())?;
    let dir = app
        .path()
        .app_data_dir()
        .map_err(|e| e.to_string())?
        .join("profiles")
        .join(&account_id);
    let args = match &proxy {
        Some(p) if !p.is_empty() => format!("--proxy-server={}", p),
        _ => "--no-proxy-server".to_string(),
    };
    WebviewWindowBuilder::new(
        &app,
        &label,
        WebviewUrl::External(url.parse().map_err(|e: url::ParseError| e.to_string())?),
    )
    .title(title)
    .inner_size(1200.0, 820.0)
    .data_directory(dir)
    .profile_identifier(bytes)
    .additional_browser_args(&args)
    .build()
    .map_err(|e| e.to_string())?;
    Ok(())
}

fn main() {
    tauri::Builder::default()
        .invoke_handler(tauri::generate_handler![open_account])
        .run(tauri::generate_context!())
        .expect("error menjalankan MULTWIN");
}
