package id.multwin.app
import android.app.Activity
import android.content.Intent
import android.os.Bundle
// Kompatibilitas: Mode Ringan sekarang hidup di WorkspaceActivity, sesi yang sama.
class LightActivity : Activity() {
    override fun onCreate(b: Bundle?) { super.onCreate(b)
        startActivity(Intent(this, WorkspaceActivity::class.java)
            .putExtra("id", intent.getStringExtra("id")).putExtra("ringan", true))
        finish() }
}
