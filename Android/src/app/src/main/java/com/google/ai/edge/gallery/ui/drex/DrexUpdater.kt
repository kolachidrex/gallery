package com.google.ai.edge.gallery.ui.drex

import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.provider.Settings
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.FileProvider
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import org.json.JSONObject
import java.io.File
import java.io.FileOutputStream
import java.net.HttpURLConnection
import java.net.URL

private const val DREX_LATEST_RELEASE_API =
  "https://api.github.com/repos/kolachidrex/gallery/releases/latest"
private const val DREX_LATEST_APK_URL =
  "https://github.com/kolachidrex/gallery/releases/latest/download/drex-latest.apk"

@Composable
fun DrexInAppUpdaterSection() {
  val context = LocalContext.current
  val coroutineScope = rememberCoroutineScope()

  var isChecking by remember { mutableStateOf(false) }
  var isDownloading by remember { mutableStateOf(false) }
  var progress by remember { mutableFloatStateOf(0f) }
  var percent by remember { mutableIntStateOf(0) }
  var statusText by remember { mutableStateOf("Tap Check for Update or update directly inside Drex.") }

  Surface(
    modifier = Modifier.fillMaxWidth(),
    shape = RoundedCornerShape(16.dp),
    color = DrexObsidian,
    border = BorderStroke(1.dp, DrexRoyalGold.copy(alpha = 0.45f)),
  ) {
    Column(
      modifier = Modifier.fillMaxWidth().padding(14.dp),
      verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
      Text(
        text = "Drex In-App Updater",
        style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
        color = DrexRoyalGold,
      )
      Text(
        text = statusText,
        style = MaterialTheme.typography.bodySmall,
        color = DrexIvoryText.copy(alpha = 0.85f),
      )

      if (isDownloading || percent in 1..100) {
        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
          LinearProgressIndicator(
            progress = { progress.coerceIn(0f, 1f) },
            modifier =
              Modifier
                .fillMaxWidth()
                .height(8.dp)
                .clip(RoundedCornerShape(8.dp)),
            color = DrexRoyalGold,
            trackColor = DrexCardSurface,
          )
          Text(
            text = "$percent%",
            fontSize = 12.sp,
            fontWeight = FontWeight.SemiBold,
            color = DrexRoyalGold,
          )
        }
      }

      Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
      ) {
        OutlinedButton(
          onClick = {
            if (isChecking || isDownloading) return@OutlinedButton
            isChecking = true
            statusText = "Checking for updates..."
            coroutineScope.launch {
              try {
                val latestName =
                  withContext(Dispatchers.IO) {
                    val conn = openFollowingRedirects(DREX_LATEST_RELEASE_API, accept = "application/vnd.github+json")
                    try {
                      val json = conn.inputStream.bufferedReader().use { it.readText() }
                      val obj = JSONObject(json)
                      obj.optString("name").ifBlank { obj.optString("tag_name", "Unknown release") }
                    } finally {
                      conn.disconnect()
                    }
                  }
                statusText = "Latest available: $latestName"
              } catch (e: Exception) {
                statusText = "Error checking updates: ${e.message ?: "Unknown error"}"
              } finally {
                isChecking = false
              }
            }
          },
          enabled = !isChecking && !isDownloading,
          border = BorderStroke(1.dp, DrexMutedGold.copy(alpha = 0.7f)),
          shape = RoundedCornerShape(12.dp),
          modifier = Modifier.weight(1f),
        ) {
          Text(
            text = "Check for Update",
            color = DrexIvoryText,
            fontSize = 12.sp,
            maxLines = 1,
          )
        }

        Button(
          onClick = {
            if (isDownloading) return@Button
            isDownloading = true
            progress = 0f
            percent = 0
            statusText = "Downloading Drex update inside app..."
            coroutineScope.launch {
              try {
                val apkFile =
                  withContext(Dispatchers.IO) {
                    downloadLatestApk(context) { downloadedBytes, totalBytes ->
                      val p =
                        if (totalBytes > 0L) {
                          (downloadedBytes.toFloat() / totalBytes.toFloat()).coerceIn(0f, 1f)
                        } else {
                          0f
                        }
                      val pct = (p * 100f).toInt().coerceIn(0, 100)
                      progress = p
                      percent = pct
                    }
                  }
                progress = 1f
                percent = 100
                statusText = "Download complete. Launching installer..."
                installApkOrRequestPermission(context, apkFile) { message ->
                  statusText = message
                }
              } catch (e: Exception) {
                statusText = "Update download failed: ${e.message ?: "Unknown error"}"
              } finally {
                isDownloading = false
              }
            }
          },
          enabled = !isDownloading,
          colors =
            ButtonDefaults.buttonColors(
              containerColor = DrexRoyalGold,
              contentColor = DrexObsidian,
              disabledContainerColor = DrexMutedGold.copy(alpha = 0.4f),
              disabledContentColor = DrexObsidian.copy(alpha = 0.7f),
            ),
          shape = RoundedCornerShape(12.dp),
          modifier = Modifier.weight(1f),
        ) {
          Text(
            text = "Update Inside Drex",
            fontWeight = FontWeight.Bold,
            fontSize = 12.sp,
            maxLines = 1,
          )
        }
      }
      Spacer(modifier = Modifier.height(2.dp))
    }
  }
}

private fun openFollowingRedirects(
  urlString: String,
  accept: String = "*/*",
  maxRedirects: Int = 10,
): HttpURLConnection {
  var currentUrl = urlString
  var redirects = 0
  while (true) {
    val connection = (URL(currentUrl).openConnection() as HttpURLConnection).apply {
      instanceFollowRedirects = true
      connectTimeout = 20_000
      readTimeout = 60_000
      requestMethod = "GET"
      setRequestProperty("Accept", accept)
      setRequestProperty("User-Agent", "Drex-InApp-Updater")
    }
    val code = connection.responseCode
    if (
      code == HttpURLConnection.HTTP_MOVED_PERM ||
      code == HttpURLConnection.HTTP_MOVED_TEMP ||
      code == HttpURLConnection.HTTP_SEE_OTHER ||
      code == 307 ||
      code == 308
    ) {
      val location = connection.getHeaderField("Location")
        ?: throw IllegalStateException("Redirect missing Location header (HTTP $code)")
      connection.disconnect()
      if (++redirects > maxRedirects) {
        throw IllegalStateException("Too many redirects while downloading update")
      }
      currentUrl = URL(URL(currentUrl), location).toString()
      continue
    }
    if (code !in 200..299) {
      connection.disconnect()
      throw IllegalStateException("HTTP $code while accessing update")
    }
    return connection
  }
}

private suspend fun downloadLatestApk(
  context: Context,
  onProgress: (downloadedBytes: Long, totalBytes: Long) -> Unit,
): File {
  val updatesDir = File(context.cacheDir, "updates")
  if (!updatesDir.exists()) {
    updatesDir.mkdirs()
  }
  val apkFile = File(updatesDir, "drex-latest.apk")
  if (apkFile.exists()) {
    apkFile.delete()
  }

  val conn = openFollowingRedirects(DREX_LATEST_APK_URL, accept = "application/vnd.android.package-archive")
  try {
    val totalBytes = conn.contentLengthLong
    var downloadedBytes = 0L
    val buffer = ByteArray(8 * 1024)
    conn.inputStream.use { input ->
      FileOutputStream(apkFile).use { output ->
        while (true) {
          val read = input.read(buffer)
          if (read == -1) break
          output.write(buffer, 0, read)
          downloadedBytes += read
          withContext(Dispatchers.Main) {
            onProgress(downloadedBytes, totalBytes)
          }
        }
        output.flush()
      }
    }
    return apkFile
  } finally {
    conn.disconnect()
  }
}

private fun installApkOrRequestPermission(
  context: Context,
  apkFile: File,
  onStatus: (String) -> Unit,
) {
  if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O && !context.packageManager.canRequestPackageInstalls()) {
    onStatus("Allow 'Install unknown apps' for Drex, then tap Update Inside Drex again.")
    val permissionIntent =
      Intent(
        Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES,
        Uri.parse("package:${context.packageName}"),
      ).apply {
        addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
      }
    context.startActivity(permissionIntent)
    return
  }

  val apkUri = FileProvider.getUriForFile(context, "${context.packageName}.provider", apkFile)
  val installIntent =
    Intent(Intent.ACTION_VIEW).apply {
      setDataAndType(apkUri, "application/vnd.android.package-archive")
      addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
      addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
    }
  context.startActivity(installIntent)
  onStatus("Installer opened. Tap Install / Update to finish.")
}
