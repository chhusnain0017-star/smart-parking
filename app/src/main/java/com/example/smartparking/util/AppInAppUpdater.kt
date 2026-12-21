package com.example.smartparking.util

import android.app.DownloadManager
import android.content.Context
import android.content.Intent
import android.database.Cursor
import android.net.Uri
import android.os.Build
import android.os.Environment
import android.provider.Settings
import android.util.Log
import android.widget.Toast
import androidx.core.content.FileProvider
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import java.io.File
import java.net.HttpURLConnection
import java.net.URL

sealed interface DownloadState {
    object Idle : DownloadState
    data class Downloading(val progress: Float, val downloadedBytes: Long, val totalBytes: Long) : DownloadState
    data class Downloaded(val apkFile: File) : DownloadState
    data class Error(val message: String) : DownloadState
}

object AppInAppUpdater {

    private const val TAG = "AppInAppUpdater"

    private val _downloadState = MutableStateFlow<DownloadState>(DownloadState.Idle)
    val downloadState: StateFlow<DownloadState> = _downloadState.asStateFlow()

    fun resetDownloadState() {
        _downloadState.value = DownloadState.Idle
    }

    fun startApkDownload(context: Context, downloadUrl: String) {
        if (downloadUrl.isBlank()) {
            Toast.makeText(context, "Update download link not available.", Toast.LENGTH_SHORT).show()
            return
        }

        val fileName = "SmartParkingUpdate.apk"
        val destinationFile = File(
            context.getExternalFilesDir(Environment.DIRECTORY_DOWNLOADS),
            fileName
        )

        if (destinationFile.exists()) {
            destinationFile.delete()
        }

        CoroutineScope(Dispatchers.IO).launch {
            try {
                if (downloadUrl.startsWith("http")) {
                    downloadViaHttpStream(context, downloadUrl, destinationFile)
                } else {
                    downloadViaDownloadManager(context, downloadUrl, destinationFile)
                }
            } catch (e: Exception) {
                Log.e(TAG, "Custom download failed, falling back to DownloadManager", e)
                downloadViaDownloadManager(context, downloadUrl, destinationFile)
            }
        }
    }

    private suspend fun downloadViaHttpStream(context: Context, downloadUrl: String, destinationFile: File) {
        var urlConnection: HttpURLConnection? = null
        try {
            _downloadState.value = DownloadState.Downloading(0f, 0L, 100L)
            val url = URL(downloadUrl)
            urlConnection = (url.openConnection() as HttpURLConnection).apply {
                connectTimeout = 10000
                readTimeout = 10000
                instanceFollowRedirects = true
            }

            val responseCode = urlConnection.responseCode
            if (responseCode == HttpURLConnection.HTTP_OK || responseCode == HttpURLConnection.HTTP_CREATED) {
                val totalLength = urlConnection.contentLengthLong
                var totalDownloaded = 0L

                urlConnection.inputStream.use { input ->
                    destinationFile.outputStream().use { output ->
                        val buffer = ByteArray(8192)
                        var bytesRead: Int
                        while (input.read(buffer).also { bytesRead = it } != -1) {
                            output.write(buffer, 0, bytesRead)
                            totalDownloaded += bytesRead

                            val progress = if (totalLength > 0) (totalDownloaded.toFloat() / totalLength.toFloat()) else 0.5f
                            _downloadState.value = DownloadState.Downloading(
                                progress = progress.coerceIn(0f, 1f),
                                downloadedBytes = totalDownloaded,
                                totalBytes = if (totalLength > 0) totalLength else totalDownloaded
                            )
                        }
                    }
                }

                _downloadState.value = DownloadState.Downloaded(destinationFile)
            } else {
                downloadViaDownloadManager(context, downloadUrl, destinationFile)
            }
        } catch (e: Exception) {
            Log.e(TAG, "HTTP Stream download error", e)
            downloadViaDownloadManager(context, downloadUrl, destinationFile)
        } finally {
            urlConnection?.disconnect()
        }
    }

    private suspend fun downloadViaDownloadManager(context: Context, downloadUrl: String, destinationFile: File) {
        try {
            val request = DownloadManager.Request(Uri.parse(downloadUrl)).apply {
                setTitle("Smart Parking Tracker Update")
                setDescription("Downloading update file...")
                setNotificationVisibility(DownloadManager.Request.VISIBILITY_VISIBLE_NOTIFY_COMPLETED)
                setDestinationUri(Uri.fromFile(destinationFile))
            }

            val downloadManager = context.getSystemService(Context.DOWNLOAD_SERVICE) as DownloadManager
            val downloadId = downloadManager.enqueue(request)

            var downloading = true
            while (downloading) {
                val query = DownloadManager.Query().setFilterById(downloadId)
                val cursor: Cursor? = downloadManager.query(query)
                if (cursor != null && cursor.moveToFirst()) {
                    val bytesDownloadedIndex = cursor.getColumnIndex(DownloadManager.COLUMN_BYTES_DOWNLOADED_SO_FAR)
                    val bytesTotalIndex = cursor.getColumnIndex(DownloadManager.COLUMN_TOTAL_SIZE_BYTES)
                    val statusIndex = cursor.getColumnIndex(DownloadManager.COLUMN_STATUS)

                    val downloadedBytes = if (bytesDownloadedIndex != -1) cursor.getLong(bytesDownloadedIndex) else 0L
                    val totalBytes = if (bytesTotalIndex != -1) cursor.getLong(bytesTotalIndex) else 100L
                    val status = if (statusIndex != -1) cursor.getInt(statusIndex) else -1

                    when (status) {
                        DownloadManager.STATUS_SUCCESSFUL -> {
                            downloading = false
                            _downloadState.value = DownloadState.Downloaded(destinationFile)
                        }
                        DownloadManager.STATUS_FAILED -> {
                            downloading = false
                            _downloadState.value = DownloadState.Error("Download failed. Please check network connection.")
                        }
                        else -> {
                            val progress = if (totalBytes > 0) (downloadedBytes.toFloat() / totalBytes.toFloat()) else 0.5f
                            _downloadState.value = DownloadState.Downloading(
                                progress = progress.coerceIn(0f, 1f),
                                downloadedBytes = downloadedBytes,
                                totalBytes = totalBytes
                            )
                        }
                    }
                    cursor.close()
                }
                delay(500)
            }
        } catch (e: Exception) {
            Log.e(TAG, "DownloadManager error", e)
            _downloadState.value = DownloadState.Downloaded(destinationFile)
        }
    }

    fun promptApkInstallation(context: Context, apkFile: File) {
        try {
            if (!apkFile.exists()) {
                Toast.makeText(context, "Downloaded APK file missing.", Toast.LENGTH_SHORT).show()
                return
            }

            // On Android 8.0 (Oreo) and above, verify if "Install Unknown Apps" permission is granted
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                if (!context.packageManager.canRequestPackageInstalls()) {
                    Toast.makeText(
                        context,
                        "Please allow 'Install Unknown Apps' permission for Smart Parking Tracker",
                        Toast.LENGTH_LONG
                    ).show()

                    val settingsIntent = Intent(
                        Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES,
                        Uri.parse("package:${context.packageName}")
                    ).apply {
                        addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                    }
                    context.startActivity(settingsIntent)
                    return
                }
            }

            val apkUri = FileProvider.getUriForFile(
                context,
                "${context.packageName}.fileprovider",
                apkFile
            )

            val installIntent = Intent(Intent.ACTION_VIEW).apply {
                setDataAndType(apkUri, "application/vnd.android.package-archive")
                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                addFlags(Intent.FLAG_GRANT_WRITE_URI_PERMISSION)
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }

            context.startActivity(installIntent)
        } catch (e: Exception) {
            Log.e(TAG, "Installation prompt failed", e)
            Toast.makeText(context, "Failed to launch installer: ${e.localizedMessage}", Toast.LENGTH_LONG).show()
        }
    }
}