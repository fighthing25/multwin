package id.multwin.app
import android.app.Activity
import android.app.AlertDialog
import android.app.DownloadManager
import android.content.Intent
import android.net.Uri
import android.os.Bundle
import android.os.Environment
import android.view.Gravity
import android.view.MotionEvent
import android.webkit.*
import android.widget.*
import androidx.webkit.ProxyConfig
import androidx.webkit.ProxyController
import androidx.webkit.WebViewCompat
import androidx.webkit.WebViewFeature
import org.json.JSONObject
import java.net.InetSocketAddress
import java.net.Socket
import java.util.concurrent.Executors

class WorkspaceActivity : Activity() {
    private lateinit var web: WebView
    private lateinit var account: Account
    private lateinit var composer: LinearLayout
    private lateinit var modeBtn: Button
    private var ringan = false
    private var fileCb: ValueCallback<Array<Uri>>? = null
    private var pausedShown = false
    private var approvalNotified = false
    private val exec = Executors.newSingleThreadExecutor()

    override fun onCreate(b: Bundle?) { super.onCreate(b)
        val id = intent.getStringExtra("id") ?: return finish()
        ringan = intent.getBooleanExtra("ringan", false)
        account = Store.load(this).firstOrNull { it.id == id } ?: return finish()
        if (account.proxyOn && !WebViewFeature.isFeatureSupported(WebViewFeature.PROXY_OVERRIDE)) {
            paused("Proxy aktif, tapi WebView perangkat tidak mendukung proxy override. Akun dijeda agar tidak bocor ke IP asli."); return }
        web = WebView(this)
        if (WebViewFeature.isFeatureSupported(WebViewFeature.MULTI_PROFILE))
            WebViewCompat.setProfile(web, account.id)
        web.settings.apply { javaScriptEnabled = true; domStorageEnabled = true
            mediaPlaybackRequiresUserGesture = false }
        CookieManager.getInstance().setAcceptThirdPartyCookies(web, true)
        web.webViewClient = object : WebViewClient() {
            override fun onReceivedHttpAuthRequest(v: WebView, handler: HttpAuthHandler,
                host: String, realm: String) {
                if (account.proxyOn && host == account.proxyHost && account.proxyUser.isNotBlank())
                    handler.proceed(account.proxyUser, account.proxyPass) else handler.cancel() }
            override fun onReceivedError(v: WebView, req: WebResourceRequest,
                err: WebResourceError) {
                if (req.isForMainFrame && account.proxyOn && !pausedShown)
                    proxyDied("Koneksi lewat proxy gagal (${err.description}). Akun dijeda, tidak dialihkan ke IP asli.") }
            override fun onPageFinished(v: WebView, url: String) { inspectPage(v, url) }
            override fun shouldOverrideUrlLoading(v: WebView, r: WebResourceRequest): Boolean {
                return if (r.url.scheme == "https") false else {
                    try { startActivity(Intent(Intent.ACTION_VIEW, r.url)) }
                    catch (e: Exception) { }; true } } }
        web.webChromeClient = object : WebChromeClient() {
            override fun onShowFileChooser(v: WebView, cb: ValueCallback<Array<Uri>>,
                p: FileChooserParams): Boolean {
                fileCb?.onReceiveValue(null); fileCb = cb
                return try { startActivityForResult(p.createIntent(), 42); true }
                catch (e: Exception) { fileCb = null; false } } }
        web.setDownloadListener { url, ua, disp, mime, _ ->
            val name = URLUtil.guessFileName(url, disp, mime)
            val req = DownloadManager.Request(Uri.parse(url)).apply { setMimeType(mime)
                addRequestHeader("User-Agent", ua)
                CookieManager.getInstance().getCookie(url)?.let { addRequestHeader("Cookie", it) }
                setNotificationVisibility(
                    DownloadManager.Request.VISIBILITY_VISIBLE_NOTIFY_COMPLETED)
                setDestinationInExternalPublicDir(Environment.DIRECTORY_DOWNLOADS, name) }
            (getSystemService(DOWNLOAD_SERVICE) as DownloadManager).enqueue(req)
            Toast.makeText(this, "Download: $name", Toast.LENGTH_SHORT).show() }
        buildUi()
        preflightThenLoad(b) }
    private fun buildUi() {
        val root = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL
            setBackgroundColor(Theme.bg(this@WorkspaceActivity)) }
        val bar = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL
            setPadding(16, 28, 16, 8) }
        bar.addView(Button(this).apply { text = "←"; setOnClickListener { finish() } })
        bar.addView(TextView(this).apply {
            text = "${account.label} · ${account.provider.label}" +
                if (account.proxyOn) " · proxy" else ""
            setTextColor(Theme.text(this@WorkspaceActivity)); textSize = 16f
            gravity = Gravity.CENTER_VERTICAL
            layoutParams = LinearLayout.LayoutParams(0, -2, 1f) })
        if (account.provider == Provider.MUSE)
            bar.addView(Button(this).apply { text = "Spaces"
                setOnClickListener { openSpaces() } })
        modeBtn = Button(this).apply { setOnClickListener { toggleMode() } }
        bar.addView(modeBtn)
        bar.addView(Button(this).apply { text = "↻"; setOnClickListener { web.reload() } })
        root.addView(bar)
        val frame = FrameLayout(this)
        frame.addView(web, FrameLayout.LayoutParams(-1, -1))
        frame.addView(switcher(), FrameLayout.LayoutParams(-2, -2).apply {
            gravity = Gravity.BOTTOM or Gravity.END; setMargins(0, 0, 32, 48) })
        root.addView(frame, LinearLayout.LayoutParams(-1, 0, 1f))
        composer = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL
            setPadding(16, 8, 16, 24) }
        val input = EditText(this).apply { hint = "Tulis prompt… (Mode Ringan)"
            layoutParams = LinearLayout.LayoutParams(0, -2, 1f)
            setText(Store.prefs(this@WorkspaceActivity).getString("draft_${account.id}", "")) }
        composer.addView(input)
        composer.addView(Button(this).apply { text = "Kirim"; setOnClickListener {
            val prompt = input.text.toString().trim()
            if (prompt.isNotEmpty()) { sendPrompt(prompt); input.setText("") } } })
        root.addView(composer)
        setContentView(root); applyMode() }
    private fun applyMode() {
        composer.visibility = if (ringan) android.view.View.VISIBLE else android.view.View.GONE
        modeBtn.text = if (ringan) "Penuh" else "Ringan" }
    private fun toggleMode() { ringan = !ringan; applyMode()
        Toast.makeText(this, if (ringan) "Mode Ringan: composer native, sesi sama"
            else "Mode Penuh: web utuh", Toast.LENGTH_SHORT).show() }
    private fun sendPrompt(prompt: String) {
        Store.prefs(this).edit().putString("draft_${account.id}", "").apply()
        val q = JSONObject.quote(prompt)
        val js = """(function(){var t=$q;
          var sels=['#prompt-textarea','rich-textarea .ql-editor','div[contenteditable="true"]','textarea'];
          var el=null; for(var i=0;i<sels.length;i++){el=document.querySelector(sels[i]); if(el) break;}
          if(!el) return 'no-input';
          el.focus();
          if(el.tagName==='TEXTAREA'||el.tagName==='INPUT'){
            var setter=Object.getOwnPropertyDescriptor(Object.getPrototypeOf(el),'value').set;
            setter.call(el,t); el.dispatchEvent(new Event('input',{bubbles:true}));
          } else { document.execCommand('selectAll',false,null);
            document.execCommand('insertText',false,t);
            el.dispatchEvent(new InputEvent('input',{bubbles:true})); }
          setTimeout(function(){
            var btns=document.querySelectorAll('button');
            for(var j=0;j<btns.length;j++){var b=btns[j];
              var lab=(b.getAttribute('aria-label')||b.textContent||'').toLowerCase();
              if(!b.disabled&&(lab.indexOf('send')>=0||lab.indexOf('kirim')>=0||
                 lab.indexOf('submit')>=0)){b.click(); return;}}
          },350);
          return 'ok';})()"""
        web.evaluateJavascript(js) { r ->
            if (r == null || r.contains("no-input"))
                Toast.makeText(this,
                    "Kotak chat web tidak ketemu. Login dulu atau pakai Mode Penuh.",
                    Toast.LENGTH_LONG).show() } }
    private fun openSpaces() { // Spaces tidak punya URL mandiri, hidup di sidebar.
        val js = """(function(){
          var els=document.querySelectorAll('button,a,[role="button"]');
          for(var i=0;i<els.length;i++){var t=(els[i].textContent||'').trim().toLowerCase();
            if(t==='spaces'||t==='space'||t==='ruang'){els[i].click(); return 'ok';}}
          return 'no';})()"""
        web.evaluateJavascript(js) { r ->
            if (r == null || r.contains("no")) Toast.makeText(this,
                "Item Spaces tidak ketemu di sidebar. Buka sidebar Muse manual.",
                Toast.LENGTH_LONG).show() } }
    private fun inspectPage(v: WebView, url: String) {
        val lower = url.lowercase()
        val loginish = listOf("login", "signin", "sign-in", "auth", "accounts.google")
            .any { lower.contains(it) }
        updateAccount { it.session = if (loginish) "sesi kedaluwarsa / belum login"
            else "sesi aktif" }
        v.evaluateJavascript("document.title") { t ->
            val title = t?.trim('"')?.trim().orEmpty()
            Regex("^\\((\\d+)\\)").find(title)?.let { m ->
                updateAccount { it.unread = m.groupValues[1].toIntOrNull() ?: 0 } }
            val generic = listOf("Claude", "Muse", "ChatGPT", "Gemini", "Google")
            if (title.isNotBlank() && generic.none { title.equals(it, true) })
                updateAccount { it.detected = title.removePrefix("(")
                    .substringAfter(") ").trim().ifBlank { title } } }
        if (!approvalNotified) v.evaluateJavascript(
            "(document.body?document.body.innerText.slice(0,4000):'')") { r ->
            val text = (r ?: "").lowercase()
            if (text.contains("approval") || text.contains("persetujuan") ||
                text.contains("approve")) { approvalNotified = true
                Notify.show(this, "Persetujuan menunggu",
                    "${account.label} · ${account.provider.label} butuh tindakanmu.") } } }
    private fun updateAccount(change: (Account) -> Unit) {
        val list = Store.load(this)
        list.firstOrNull { it.id == account.id }?.let { change(it); account = it
            Store.save(this, list) } }
    private fun preflightThenLoad(b: Bundle?) {
        if (!account.proxyOn) { applyProxyThenLoad(b); return }
        Thread { val ok = try { Socket().use {
                it.connect(InetSocketAddress(account.proxyHost, account.proxyPort), 5000)
                true } } catch (e: Exception) { false }
            runOnUiThread { if (ok) applyProxyThenLoad(b) else proxyDied(
                "Proxy ${account.proxyHost}:${account.proxyPort} tidak terjangkau. Akun dijeda, tidak dialihkan ke IP asli.") } }
            .start() }
    private fun applyProxyThenLoad(b: Bundle?) {
        val load = { runOnUiThread {
            if (b == null) web.loadUrl(account.provider.url) else web.restoreState(b) } }
        if (!WebViewFeature.isFeatureSupported(WebViewFeature.PROXY_OVERRIDE)) { load(); return }
        if (account.proxyOn) {
            val rule = "${account.proxyScheme}://${account.proxyHost}:${account.proxyPort}"
            ProxyController.getInstance().setProxyOverride(
                ProxyConfig.Builder().addProxyRule(rule).build(), exec) { load() }
        } else ProxyController.getInstance().clearProxyOverride(exec) { load() } }
    private fun proxyDied(msg: String) { if (pausedShown) return
        Notify.show(this, "Proxy mati, akun dijeda",
            "${account.label} · ${account.provider.label}")
        paused(msg) }
    private fun paused(msg: String) { pausedShown = true
        val root = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL
            setPadding(48, 96, 48, 48); setBackgroundColor(Theme.bg(this@WorkspaceActivity)) }
        root.addView(TextView(this).apply { text = "⏸ Akun dijeda\n\n$msg"
            textSize = 18f; setTextColor(Theme.text(this@WorkspaceActivity)) })
        root.addView(Button(this).apply { text = "Kembali ke daftar akun"
            setOnClickListener { finish() } })
        setContentView(root) }
    private fun switcher(): Button { val btn = Button(this).apply {
            text = "⇄ Akun"; alpha = 0.92f }
        var dx = 0f; var dy = 0f; var moved = false
        btn.setOnTouchListener { v, e -> when (e.action) {
            MotionEvent.ACTION_DOWN -> { dx = v.x - e.rawX; dy = v.y - e.rawY
                moved = false; true }
            MotionEvent.ACTION_MOVE -> { val nx = e.rawX + dx; val ny = e.rawY + dy
                if (kotlin.math.abs(nx - v.x) + kotlin.math.abs(ny - v.y) > 12) moved = true
                v.x = nx; v.y = ny; true }
            MotionEvent.ACTION_UP -> { if (!moved) showSwitcher(); true }
            else -> false } }; return btn }
    private fun showSwitcher() { val list = Store.load(this)
        AlertDialog.Builder(this).setTitle("Ganti akun (yang lama ditutup)")
            .setItems(list.map { "${it.label} · ${it.provider.label}" }.toTypedArray()) { _, i ->
                if (list[i].id != account.id) {
                    startActivity(Intent(this, WorkspaceActivity::class.java)
                        .putExtra("id", list[i].id).putExtra("ringan", ringan)); finish() } }
            .show() }
    @Deprecated("file chooser") override fun onActivityResult(req: Int, res: Int, data: Intent?) {
        super.onActivityResult(req, res, data)
        if (req == 42) { fileCb?.onReceiveValue(
            WebChromeClient.FileChooserParams.parseResult(res, data)); fileCb = null } }
    override fun onSaveInstanceState(out: Bundle) { super.onSaveInstanceState(out)
        if (::web.isInitialized && !pausedShown) web.saveState(out) }
    @Deprecated("back") override fun onBackPressed() {
        if (::web.isInitialized && !pausedShown && web.canGoBack()) web.goBack()
        else super.onBackPressed() }
    override fun onDestroy() { if (::web.isInitialized) {
        web.stopLoading(); web.destroy() }; super.onDestroy() }
}
