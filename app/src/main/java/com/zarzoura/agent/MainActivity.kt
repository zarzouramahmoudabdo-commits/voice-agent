package com.zarzoura.agent
import android.app.*
import android.app.job.*
import android.content.*
import android.content.pm.PackageInstaller
import android.os.Bundle
import android.provider.Settings
import android.speech.RecognizerIntent
import android.widget.*

class MainActivity : Activity() {
  private var url: String? = null
  override fun onCreate(b: Bundle?) {
    super.onCreate(b)
    val prefs = getSharedPreferences("p", 0)
    val box = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL; setPadding(40, 140, 40, 40) }
    fun button(t: String, f: () -> Unit) = Button(this).apply { text = t; setOnClickListener { f() }; box.addView(this) }
    fun field(h: String, v: String) = EditText(this).apply { hint = h; setText(v); box.addView(this) }
    val up = button("🔄 تحديث (نسخة ${BuildConfig.VERSION_CODE})") {
      val u = url
      if (u == null) toast("مفيش تحديث")
      else if (!packageManager.canRequestPackageInstalls())
        startActivity(Intent(Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES, android.net.Uri.parse("package:$packageName")))
      else { toast("جاري التنزيل..."); Thread { try { Updater.install(this, u) } catch (e: Exception) { runOnUiThread { toast("فشل التحديث") } } }.start() }
    }
    val key = field("مفتاح Gemini API", prefs.getString("key", "")!!).apply { inputType = 129 }
    val model = field("الموديل", prefs.getString("model", "gemini-flash-lite-latest")!!)
    val cmd = field("اكتب الأمر أو اضغط الميكروفون", "")
    fun save() = prefs.edit().putString("key", key.text.toString().trim()).putString("model", model.text.toString().trim()).apply()
    button("تفعيل إمكانية الوصول") { startActivity(Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS)) }
    button("🎤 اتكلم") {
      save()
      startActivityForResult(Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH)
        .putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM)
        .putExtra(RecognizerIntent.EXTRA_LANGUAGE, "ar-EG"), 7)
    }
    button("▶️ نفّذ المكتوب") { save(); run(cmd.text.toString()) }
    setContentView(ScrollView(this).apply { addView(box) })
    requestPermissions(arrayOf("android.permission.POST_NOTIFICATIONS"), 1)
    getSystemService(JobScheduler::class.java).schedule(
      JobInfo.Builder(1, ComponentName(this, UpdateJob::class.java))
        .setRequiredNetworkType(JobInfo.NETWORK_TYPE_ANY).setPeriodic(6 * 3600_000L).build())
    Thread { url = Updater.check(); if (url != null) runOnUiThread { up.text = "🔴 تحديث جديد - اضغط للتثبيت" } }.start()
  }
  private fun toast(s: String) = Toast.makeText(this, s, Toast.LENGTH_LONG).show()
  private fun run(goal: String) {
    val s = AgentService.instance
    if (goal.isBlank()) return
    if (s == null) toast("فعّل إمكانية الوصول الأول") else s.start(goal)
  }
  override fun onActivityResult(r: Int, c: Int, d: Intent?) {
    if (r == 7) d?.getStringArrayListExtra(RecognizerIntent.EXTRA_RESULTS)?.firstOrNull()?.let { run(it) }
  }
  override fun onNewIntent(i: Intent) {
    super.onNewIntent(i)
    if (i.action != "INSTALL") return
    if (i.getIntExtra(PackageInstaller.EXTRA_STATUS, -99) == PackageInstaller.STATUS_PENDING_USER_ACTION)
      @Suppress("DEPRECATION") i.getParcelableExtra<Intent>(Intent.EXTRA_INTENT)?.let { startActivity(it) }
    else toast(i.getStringExtra(PackageInstaller.EXTRA_STATUS_MESSAGE) ?: "تم")
  }
}
