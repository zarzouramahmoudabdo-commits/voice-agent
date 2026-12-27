package com.zarzoura.agent
import android.app.*
import android.app.job.*
import android.content.*
import android.content.pm.PackageInstaller
import org.json.JSONObject
import java.net.URL

object Updater {
  fun check(): String? = try {
    val j = JSONObject(URL("https://api.github.com/repos/${BuildConfig.REPO}/releases/latest").readText())
    val v = j.getString("tag_name").removePrefix("v").toInt()
    if (v > BuildConfig.VERSION_CODE) j.getJSONArray("assets").getJSONObject(0).getString("browser_download_url") else null
  } catch (e: Exception) { null }

  fun install(c: Context, url: String) {
    val pi = c.packageManager.packageInstaller
    val id = pi.createSession(PackageInstaller.SessionParams(PackageInstaller.SessionParams.MODE_FULL_INSTALL))
    pi.openSession(id).use { s ->
      s.openWrite("apk", 0, -1).use { o -> URL(url).openStream().use { it.copyTo(o) }; s.fsync(o) }
      val i = Intent(c, MainActivity::class.java).setAction("INSTALL")
      s.commit(PendingIntent.getActivity(c, 1, i, PendingIntent.FLAG_MUTABLE or PendingIntent.FLAG_UPDATE_CURRENT).intentSender)
    }
  }
}

class UpdateJob : JobService() {
  override fun onStartJob(p: JobParameters): Boolean {
    Thread {
      if (Updater.check() != null) {
        val m = getSystemService(NotificationManager::class.java)
        m.createNotificationChannel(NotificationChannel("u", "التحديثات", NotificationManager.IMPORTANCE_DEFAULT))
        val open = PendingIntent.getActivity(this, 0, Intent(this, MainActivity::class.java), PendingIntent.FLAG_IMMUTABLE)
        m.notify(1, Notification.Builder(this, "u").setSmallIcon(R.drawable.fg)
          .setContentTitle("فيه تحديث جديد 🔴").setContentIntent(open).setAutoCancel(true).build())
      }
      jobFinished(p, false)
    }.start()
    return true
  }
  override fun onStopJob(p: JobParameters) = false
}
