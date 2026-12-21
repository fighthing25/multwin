package id.multwin.app
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.res.Configuration
import android.graphics.Color
import android.os.Build
import android.security.keystore.KeyGenParameterSpec
import android.security.keystore.KeyProperties
import android.util.Base64
import org.json.JSONArray
import org.json.JSONObject
import java.security.KeyStore
import java.util.UUID
import javax.crypto.Cipher
import javax.crypto.KeyGenerator
import javax.crypto.SecretKey
import javax.crypto.spec.GCMParameterSpec

enum class Provider(val label: String, val url: String, val quotaKnown: Boolean) {
    CLAUDE("Claude", "https://claude.ai", false),
    MUSE("Muse", "https://muse.ai", true),
    GPT("GPT", "https://chatgpt.com", true),
    GEMINI("Gemini", "https://gemini.google.com", false)
}
data class Account(val id: String, var label: String, val provider: Provider,
    var detected: String = "", var quotaUsedPct: Int = -1, var quotaReset: String = "",
    var lastOpened: Long = 0, var session: String = "", var unread: Int = 0,
    var proxyOn: Boolean = false, var proxyScheme: String = "http",
    var proxyHost: String = "", var proxyPort: Int = 0,
    var proxyUser: String = "", var proxyPass: String = "")

object Crypto { // Password proxy: AES-GCM, kunci di Android Keystore.
    private fun key(): SecretKey {
        val ks = KeyStore.getInstance("AndroidKeyStore").apply { load(null) }
        (ks.getEntry("multwin_proxy", null) as? KeyStore.SecretKeyEntry)?.let { return it.secretKey }
        val gen = KeyGenerator.getInstance(KeyProperties.KEY_ALGORITHM_AES, "AndroidKeyStore")
        gen.init(KeyGenParameterSpec.Builder("multwin_proxy",
            KeyProperties.PURPOSE_ENCRYPT or KeyProperties.PURPOSE_DECRYPT)
            .setBlockModes(KeyProperties.BLOCK_MODE_GCM)
            .setEncryptionPaddings(KeyProperties.ENCRYPTION_PADDING_NONE).build())
        return gen.generateKey() }
    fun enc(s: String): String { if (s.isBlank() || s.startsWith("enc:")) return s
        return try { val c = Cipher.getInstance("AES/GCM/NoPadding")
            c.init(Cipher.ENCRYPT_MODE, key())
            "enc:" + Base64.encodeToString(c.iv + c.doFinal(s.toByteArray()), Base64.NO_WRAP)
        } catch (e: Exception) { s } }
    fun dec(s: String): String { if (!s.startsWith("enc:")) return s
        return try { val raw = Base64.decode(s.drop(4), Base64.NO_WRAP)
            val c = Cipher.getInstance("AES/GCM/NoPadding")
            c.init(Cipher.DECRYPT_MODE, key(), GCMParameterSpec(128, raw.copyOfRange(0, 12)))
            String(c.doFinal(raw.copyOfRange(12, raw.size))) } catch (e: Exception) { "" } }
}
object Store {
    fun prefs(c: Context) = c.getSharedPreferences("multwin", Context.MODE_PRIVATE)
    fun load(c: Context): MutableList<Account> {
        val arr = JSONArray(prefs(c).getString("list", "[]") ?: "[]")
        return MutableList(arr.length()) { i -> val o = arr.getJSONObject(i)
            Account(o.getString("id"), o.getString("label"),
                runCatching { Provider.valueOf(o.optString("provider", "MUSE")) }.getOrDefault(Provider.MUSE),
                o.optString("detected"), o.optInt("quota", -1), o.optString("quotaReset"),
                o.optLong("last"), o.optString("session"), o.optInt("unread"),
                o.optBoolean("proxyOn"), o.optString("proxyScheme", "http"),
                o.optString("proxyHost"), o.optInt("proxyPort"),
                o.optString("proxyUser"), Crypto.dec(o.optString("proxyPass"))) } }
    fun save(c: Context, list: List<Account>) { val arr = JSONArray()
        list.forEach { a -> arr.put(JSONObject().put("id", a.id).put("label", a.label)
            .put("provider", a.provider.name).put("detected", a.detected)
            .put("quota", a.quotaUsedPct).put("quotaReset", a.quotaReset)
            .put("last", a.lastOpened).put("session", a.session).put("unread", a.unread)
            .put("proxyOn", a.proxyOn).put("proxyScheme", a.proxyScheme)
            .put("proxyHost", a.proxyHost).put("proxyPort", a.proxyPort)
            .put("proxyUser", a.proxyUser).put("proxyPass", Crypto.enc(a.proxyPass))) }
        prefs(c).edit().putString("list", arr.toString()).apply() }
    fun newId() = "mw_" + UUID.randomUUID().toString().replace("-", "").take(12)
}
object Theme {
    fun mode(c: Context) = Store.prefs(c).getString("theme", "sistem") ?: "sistem"
    fun cycle(c: Context): String { val n = when (mode(c)) {
        "sistem" -> "gelap"; "gelap" -> "terang"; else -> "sistem" }
        Store.prefs(c).edit().putString("theme", n).apply(); return n }
    fun dark(c: Context) = when (mode(c)) { "gelap" -> true; "terang" -> false
        else -> (c.resources.configuration.uiMode and Configuration.UI_MODE_NIGHT_MASK) ==
            Configuration.UI_MODE_NIGHT_YES }
    fun bg(c: Context) = if (dark(c)) Color.parseColor("#101014") else Color.parseColor("#F6F6F8")
    fun card(c: Context) = if (dark(c)) Color.parseColor("#1C1C22") else Color.WHITE
    fun text(c: Context) = if (dark(c)) Color.WHITE else Color.parseColor("#141418")
    fun sub(c: Context) = if (dark(c)) Color.GRAY else Color.parseColor("#666670")
    fun accent() = Color.parseColor("#4F7CFF")
}
object Notify {
    fun show(c: Context, title: String, body: String) {
        val nm = c.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
        if (Build.VERSION.SDK_INT >= 26) nm.createNotificationChannel(
            NotificationChannel("multwin", "MULTWIN", NotificationManager.IMPORTANCE_DEFAULT))
        val pi = PendingIntent.getActivity(c, 0, Intent(c, MainActivity::class.java),
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT)
        val n = android.app.Notification.Builder(c, "multwin")
            .setSmallIcon(android.R.drawable.stat_notify_chat)
            .setContentTitle(title).setContentText(body).setContentIntent(pi)
            .setAutoCancel(true).build()
        try { nm.notify((System.currentTimeMillis() % 100000).toInt(), n) } catch (e: Exception) { } }
}
