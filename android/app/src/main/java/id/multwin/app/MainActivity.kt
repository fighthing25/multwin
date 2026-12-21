package id.multwin.app
import android.app.Activity
import android.app.AlertDialog
import android.content.Intent
import android.graphics.drawable.GradientDrawable
import android.os.Build
import android.os.Bundle
import android.text.InputType
import android.widget.*
import androidx.webkit.ProfileStore
import androidx.webkit.WebViewFeature
import org.json.JSONArray
import org.json.JSONObject
import java.net.InetSocketAddress
import java.net.Socket

class MainActivity : Activity() {
    private lateinit var listBox: LinearLayout
    private var accounts = mutableListOf<Account>()
    private var filter: Provider? = null
    override fun onCreate(b: Bundle?) { super.onCreate(b)
        if (Build.VERSION.SDK_INT >= 33) requestPermissions(
            arrayOf(android.Manifest.permission.POST_NOTIFICATIONS), 1)
        val root = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL
            setPadding(40, 52, 40, 32); setBackgroundColor(Theme.bg(this@MainActivity)) }
        val head = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL }
        head.addView(TextView(this).apply { text = "MULTWIN"; textSize = 28f
            setTextColor(Theme.text(this@MainActivity))
            layoutParams = LinearLayout.LayoutParams(0, -2, 1f) })
        head.addView(Button(this).apply { text = "⋯"; setOnClickListener { appMenu() } })
        root.addView(head)
        root.addView(TextView(this).apply {
            text = "Claude · Muse · GPT · Gemini. Bukan aplikasi resmi provider mana pun."
            setTextColor(Theme.sub(this@MainActivity)); setPadding(0, 8, 0, 18) })
        if (!WebViewFeature.isFeatureSupported(WebViewFeature.MULTI_PROFILE))
            root.addView(TextView(this).apply {
                text = "⚠ WebView perangkat tidak mendukung isolasi profil. Update Android System WebView."
                setTextColor(0xFFFFAA00.toInt()); setPadding(0, 0, 0, 18) })
        val row = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL }
        row.addView(Button(this).apply { text = "+ Akun"; setOnClickListener { addAccount() } })
        row.addView(Button(this).apply { text = "⚡ Kuota terbanyak"; setOnClickListener { smartSwitch() } })
        row.addView(Button(this).apply { text = "Tema: ${Theme.mode(this@MainActivity)}"
            setOnClickListener { Theme.cycle(this@MainActivity); recreate() } })
        root.addView(row)
        val chips = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL; setPadding(0, 14, 0, 0) }
        chips.addView(chip("Semua", null))
        Provider.values().forEach { chips.addView(chip(it.label, it)) }
        root.addView(HorizontalScrollView(this).apply { addView(chips) })
        val scroll = ScrollView(this)
        listBox = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL; setPadding(0, 20, 0, 0) }
        scroll.addView(listBox); root.addView(scroll); setContentView(root)
        if (!Store.prefs(this).getBoolean("accepted", false)) showTerms(first = true) }
    private fun chip(label: String, p: Provider?) = Button(this).apply { text = label
        alpha = if (filter == p) 1f else 0.55f
        setOnClickListener { filter = p; recreate() } }
    override fun onResume() { super.onResume(); accounts = Store.load(this); render() }
    private fun render() { listBox.removeAllViews()
        val shown = accounts.filter { filter == null || it.provider == filter }
            .sortedByDescending { it.lastOpened }
        if (shown.isEmpty()) listBox.addView(TextView(this).apply {
            text = "Belum ada akun di filter ini. Tap + Akun."
            setTextColor(Theme.sub(this@MainActivity)) })
        shown.forEach { a ->
            val card = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL
                setPadding(36, 28, 36, 28)
                background = GradientDrawable().apply { cornerRadius = 36f
                    setColor(Theme.card(this@MainActivity)) }
                layoutParams = LinearLayout.LayoutParams(-1, -2).apply { bottomMargin = 24 }
                setOnLongClickListener { menu(a); true } }
            val title = a.label + "  ·  " + a.provider.label +
                if (a.unread > 0) "  (${a.unread})" else ""
            card.addView(TextView(this).apply { text = title; textSize = 19f
                setTextColor(Theme.text(this@MainActivity)) })
            val quota = when { !a.provider.quotaKnown -> "kuota: tidak tersedia"
                a.quotaUsedPct >= 0 -> "kuota terpakai ${a.quotaUsedPct}%" +
                    if (a.quotaReset.isNotBlank()) ", reset ${a.quotaReset}" else ""
                else -> "kuota: belum terbaca, tahan kartu untuk isi manual" }
            val session = when { a.session.isNotBlank() -> a.session
                hasCookie(a) -> "sesi tersimpan"; else -> "belum login" }
            val sub = listOf(a.detected.takeIf { it.isNotBlank() }, quota, session,
                if (a.proxyOn) "proxy AKTIF ${a.proxyHost}:${a.proxyPort}"
                else "proxy mati (langsung)").filterNotNull().joinToString(" · ")
            card.addView(TextView(this).apply { text = sub
                setTextColor(Theme.sub(this@MainActivity)); setPadding(0, 6, 0, 10) })
            if (a.provider.quotaKnown && a.quotaUsedPct >= 0)
                card.addView(ProgressBar(this, null,
                    android.R.attr.progressBarStyleHorizontal).apply {
                    max = 100; progress = a.quotaUsedPct
                    layoutParams = LinearLayout.LayoutParams(-1, 18).apply { bottomMargin = 14 } })
            val btns = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL }
            btns.addView(Button(this).apply { text = "Ringan"
                setOnClickListener { open(a, ringan = true) } })
            btns.addView(Button(this).apply { text = "Penuh"
                setOnClickListener { open(a, ringan = false) } })
            card.addView(btns); listBox.addView(card) } }
    private fun hasCookie(a: Account) = try {
        WebViewFeature.isFeatureSupported(WebViewFeature.MULTI_PROFILE) &&
        !(ProfileStore.getInstance().getProfile(a.id)?.cookieManager
            ?.getCookie(a.provider.url).isNullOrBlank())
    } catch (e: Exception) { false }
    private fun open(a: Account, ringan: Boolean) {
        a.lastOpened = System.currentTimeMillis(); a.unread = 0; Store.save(this, accounts)
        startActivity(Intent(this, WorkspaceActivity::class.java)
            .putExtra("id", a.id).putExtra("ringan", ringan)) }
    private fun smartSwitch() {
        val best = accounts.filter { it.provider.quotaKnown && it.quotaUsedPct >= 0 }
            .minByOrNull { it.quotaUsedPct }
        if (best == null) Toast.makeText(this,
            "Belum ada data kuota. Tahan kartu akun Muse/GPT, isi kuota manual.",
            Toast.LENGTH_LONG).show() else open(best, ringan = false) }
    private fun input(title: String, hint: String, ok: (String) -> Unit) {
        val e = EditText(this).apply { this.hint = hint }
        AlertDialog.Builder(this).setTitle(title).setView(e)
            .setPositiveButton("Simpan") { _, _ -> ok(e.text.toString().trim()) }
            .setNegativeButton("Batal", null).show() }
    private fun addAccount() {
        AlertDialog.Builder(this).setTitle("Provider")
            .setItems(Provider.values().map { it.label }.toTypedArray()) { _, i ->
                val p = Provider.values()[i]
                input("Nama akun ${p.label}", "mis. ${p.label} 1") { name ->
                    accounts.add(Account(Store.newId(),
                        name.ifBlank { "${p.label} ${accounts.count { it.provider == p } + 1}" }, p))
                    Store.save(this, accounts); render() } }.show() }
    private fun menu(a: Account) {
        val items = arrayOf("Rename", "Set kuota manual (%)", "Set waktu reset kuota",
            "Proxy (opsi, default mati)", "Reset sesi", "Hapus akun")
        AlertDialog.Builder(this).setTitle("${a.label} · ${a.provider.label}")
            .setItems(items) { _, i -> when (i) {
                0 -> input("Rename", a.label) { a.label = it.ifBlank { a.label }
                    Store.save(this, accounts); render() }
                1 -> input("Kuota terpakai %", "0-100") {
                    a.quotaUsedPct = it.toIntOrNull()?.coerceIn(0, 100) ?: -1
                    Store.save(this, accounts); render() }
                2 -> input("Waktu reset", "mis. Senin 09.00") { a.quotaReset = it
                    Store.save(this, accounts); render() }
                3 -> proxyWizard(a)
                4 -> { deleteProfile(a); a.detected = ""; a.session = ""
                    Store.save(this, accounts); render() }
                5 -> { deleteProfile(a); accounts.remove(a)
                    Store.save(this, accounts); render() } } }.show() }
    private fun proxyWizard(a: Account) {
        val box = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL
            setPadding(48, 24, 48, 0) }
        fun field(hint: String, value: String, pass: Boolean = false) = EditText(this).apply {
            this.hint = hint; setText(value)
            if (pass) inputType = InputType.TYPE_CLASS_TEXT or
                InputType.TYPE_TEXT_VARIATION_PASSWORD
            box.addView(this) }
        val scheme = field("Jenis: http atau socks", a.proxyScheme)
        val host = field("Host proxy", a.proxyHost)
        val port = field("Port", if (a.proxyPort > 0) a.proxyPort.toString() else "")
        val user = field("Username (boleh kosong)", a.proxyUser)
        val pass = field("Password (boleh kosong)", a.proxyPass, true)
        box.addView(TextView(this).apply { setPadding(0, 16, 0, 0)
            text = "Hanya pakai proxy dari penyedia yang kamu percaya. Proxy gratis/tidak dikenal bisa mengintip sesi login. Kosongkan host untuk mematikan. Password tersimpan terenkripsi di perangkat." })
        AlertDialog.Builder(this).setTitle("Proxy ${a.label}").setView(box)
            .setNeutralButton("Tes Koneksi") { _, _ ->
                testProxy(host.text.toString().trim(), port.text.toString().toIntOrNull() ?: 0) }
            .setPositiveButton("Simpan & aktifkan") { _, _ ->
                a.proxyScheme = if (scheme.text.toString().trim().lowercase()
                    .startsWith("socks")) "socks" else "http"
                a.proxyHost = host.text.toString().trim()
                a.proxyPort = port.text.toString().toIntOrNull() ?: 0
                a.proxyUser = user.text.toString().trim(); a.proxyPass = pass.text.toString()
                a.proxyOn = a.proxyHost.isNotBlank() && a.proxyPort > 0
                Store.save(this, accounts); render()
                Toast.makeText(this, if (a.proxyOn) "Proxy aktif untuk akun ini"
                    else "Proxy mati, koneksi langsung", Toast.LENGTH_LONG).show() }
            .setNegativeButton("Batal", null).show() }
    private fun testProxy(host: String, port: Int) {
        if (host.isBlank() || port <= 0) {
            Toast.makeText(this, "Isi host & port dulu", Toast.LENGTH_SHORT).show(); return }
        Toast.makeText(this, "Menguji $host:$port …", Toast.LENGTH_SHORT).show()
        Thread { val ok = try { Socket().use {
                it.connect(InetSocketAddress(host, port), 5000); true } }
            catch (e: Exception) { false }
            runOnUiThread { Toast.makeText(this, if (ok)
                "Proxy terjangkau. Ini tes jangkauan, bukan bukti IP keluar."
                else "Proxy tidak terjangkau. Jangan aktifkan.",
                Toast.LENGTH_LONG).show() } }.start() }
    private fun deleteProfile(a: Account) { try {
        if (WebViewFeature.isFeatureSupported(WebViewFeature.MULTI_PROFILE))
            ProfileStore.getInstance().deleteProfile(a.id) } catch (e: Exception) { } }
    private fun appMenu() {
        AlertDialog.Builder(this).setTitle("MULTWIN")
            .setItems(arrayOf("Ketentuan & peringatan", "Privasi", "Export daftar akun (tanpa password/cookie)")) { _, i ->
                when (i) { 0 -> showTerms(false); 1 -> showPrivacy(); 2 -> exportAccounts() } }
            .show() }
    private fun showTerms(first: Boolean) {
        AlertDialog.Builder(this).setTitle("Ketentuan & peringatan")
            .setMessage("MULTWIN bukan aplikasi resmi dan tidak berafiliasi dengan Claude, Muse, GPT, atau Gemini.\n\n" +
                "Kamu login sendiri di Mode Penuh. Aplikasi tidak memanen password, tidak membypass paywall/kuota, dan tidak menjual cookie.\n\n" +
                "Mengelola banyak akun dan memakai proxy bisa melanggar ketentuan provider dan berisiko sanksi akun. Itu tanggung jawabmu. Jangan pakai aplikasi ini untuk mengakali batas layanan.")
            .setPositiveButton(if (first) "Saya paham" else "Tutup") { _, _ ->
                Store.prefs(this).edit().putBoolean("accepted", true).apply() }
            .setCancelable(!first).show() }
    private fun showPrivacy() {
        AlertDialog.Builder(this).setTitle("Privasi").setMessage(
            "Semua data lokal di perangkat ini: daftar akun, draft, cookie sesi di profil WebView terisolasi, dan password proxy terenkripsi Keystore.\n\n" +
            "Tidak ada server MULTWIN, tidak ada cloud sync, tidak ada analitik. Menghapus akun menghapus profil sesinya.")
            .setPositiveButton("Tutup", null).show() }
    private fun exportAccounts() {
        val arr = JSONArray(); accounts.forEach { a -> arr.put(JSONObject()
            .put("label", a.label).put("provider", a.provider.name)
            .put("quotaUsedPct", a.quotaUsedPct).put("quotaReset", a.quotaReset)
            .put("proxyOn", a.proxyOn).put("proxyScheme", a.proxyScheme)
            .put("proxyHost", a.proxyHost).put("proxyPort", a.proxyPort)
            .put("proxyUser", a.proxyUser)) }
        val intent = Intent(Intent.ACTION_SEND).apply { type = "text/plain"
            putExtra(Intent.EXTRA_SUBJECT, "MULTWIN daftar akun")
            putExtra(Intent.EXTRA_TEXT, arr.toString(2)) }
        startActivity(Intent.createChooser(intent, "Export daftar akun")) }
}
