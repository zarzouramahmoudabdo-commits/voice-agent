package com.zarzoura.agent
import android.app.*
import android.app.job.*
import android.content.*
import android.content.pm.PackageInstaller
import android.graphics.Color
import android.graphics.drawable.GradientDrawable
import android.os.Bundle
import android.provider.Settings
import android.view.Gravity
import android.view.View
import android.widget.*

class MainActivity : Activity() {
  private var url: String? = null
  private fun dp(v: Int) = (v * resources.displayMetrics.density).toInt()
  private fun round(color: String, r: Int) = GradientDrawable().apply { setColor(Color.parseColor(color)); cornerRadius = dp(r).toFloat() }

  override fun onCreate(b: Bundle?) {
    super.onCreate(b)
    val prefs = getSharedPreferences("p", 0)
    val box = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL; gravity = Gravity.CENTER_HORIZONTAL; setPadding(dp(20), dp(48), dp(20), dp(24)) }
    fun add(v: View, w: Int = -1, h: Int = -2, top: Int = 14, to: LinearLayout = box) =
      to.addView(v, LinearLayout.LayoutParams(w, h).apply { topMargin = dp(top) })
    fun pill(t: String, color: String, f: () -> Unit) = Button(this).apply {
      text = t; setTextColor(Color.WHITE); background = round(color, 28); setOnClickListener { f() } }
    fun field(h: String, v: String) = EditText(this).apply {
      hint = h; setText(v); setTextColor(Color.WHITE); setHintTextColor(Color.GRAY)
      background = round("#1E2745", 16); setPadding(dp(16), dp(12), dp(16), dp(12)) }

    val up = pill("🔄 تحديث (نسخة ${BuildConfig.VERSION_CODE})", "#1E2745") { update() }
    add(up, -2)
    add(TextView(this).apply { text = "مساعدي"; textSize = 34f; setTextColor(Color.WHITE); gravity = Gravity.CENTER }, top = 28)
    add(TextView(this).apply { text = "دوس على المايك واتكلم • قول «وقف» أو «اقفل المايك»"; setTextColor(Color.LTGRAY); gravity = Gravity.CENTER }, top = 6)
    val mic = pill("🎤", "#5B3DF5") {}.apply { textSize = 56f }
    add(mic, dp(160), dp(160), 36)
    mic.background = round("#5B3DF5", 80)
    mic.setOnClickListener {
      val s = AgentService.instance
      if (checkSelfPermission(android.Manifest.permission.RECORD_AUDIO) != 0) requestPermissions(arrayOf(android.Manifest.permission.RECORD_AUDIO), 2)
      else if (s == null) toast("فعّل إمكانية الوصول من الإعدادات")
      else { s.setListening(!s.listening); mic.background = round(if (s.listening) "#12A594" else "#5B3DF5", 80) }
    }
    if (AgentService.instance?.listening == true) mic.background = round("#12A594", 80)
    val cmd = field("أو اكتب الأمر هنا", "")
    add(cmd, top = 36)
    add(pill("▶️ نفّذ", "#5B3DF5") {
      val s = AgentService.instance
      if (s == null) toast("فعّل إمكانية الوصول") else if (cmd.text.isNotBlank()) s.start(cmd.text.toString())
    })

    val set = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL; visibility = if (prefs.getString("key", "")!!.isEmpty()) View.VISIBLE else View.GONE }
    add(pill("⚙️ الإعدادات", "#1E2745") { set.visibility = if (set.visibility == View.GONE) View.VISIBLE else View.GONE }, top = 24)
    val key = field("مفتاح Gemini API", prefs.getString("key", "")!!).apply { inputType = 129 }
    val model = field("الموديل", prefs.getString("model", "gemini-flash-lite-latest")!!)
    add(key, to = set); add(model, to = set)
    add(pill("حفظ", "#12A594") {
      prefs.edit().putString("key", key.text.toString().trim()).putString("model", model.text.toString().trim()).apply(); toast("اتحفظ") }, to = set)
    add(pill("تفعيل إمكانية الوصول", "#1E2745") { startActivity(Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS)) }, to = set)
    add(set)

    setContentView(ScrollView(this).apply { setBackgroundColor(Color.parseColor("#0B1024")); addView(box) })
    requestPermissions(arrayOf("android.permission.POST_NOTIFICATIONS", android.Manifest.permission.RECORD_AUDIO), 1)
    getSystemService(JobScheduler::class.java).schedule(
      JobInfo.Builder(1, ComponentName(this, UpdateJob::class.java))
        .setRequiredNetworkType(JobInfo.NETWORK_TYPE_ANY).setPeriodic(6 * 3600_000L).build())
    Thread { url = Updater.check(); if (url != null) runOnUiThread { up.text = "🔴 تحديث جديد - اضغط للتثبيت" } }.start()
  }

  private fun update() {
    val u = url
    if (u == null) toast("مفيش تحديث")
    else if (!packageManager.canRequestPackageInstalls())
      startActivity(Intent(Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES, android.net.Uri.parse("package:$packageName")))
    else { toast("جاري التنزيل..."); Thread { try { Updater.install(this, u) } catch (e: Exception) { runOnUiThread { toast("فشل التحديث") } } }.start() }
  }
  private fun toast(s: String) = Toast.makeText(this, s, Toast.LENGTH_LONG).show()
  override fun onNewIntent(i: Intent) {
    super.onNewIntent(i)
    if (i.action != "INSTALL") return
    if (i.getIntExtra(PackageInstaller.EXTRA_STATUS, -99) == PackageInstaller.STATUS_PENDING_USER_ACTION)
      @Suppress("DEPRECATION") i.getParcelableExtra<Intent>(Intent.EXTRA_INTENT)?.let { startActivity(it) }
    else toast(i.getStringExtra(PackageInstaller.EXTRA_STATUS_MESSAGE) ?: "تم")
  }
}
