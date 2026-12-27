package com.example.smartparking.util

import android.app.DownloadManager
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Environment
import android.util.Log
import android.widget.Toast

object AppInAppUpdater {

    private const val TAG = "AppInAppUpdater"

    fun downloadApkViaSystemDownloadManager(context: Context, downloadUrl: String, versionName: String = "1.16") {
        if (downloadUrl.isBlank()) {
            Toast.makeText(context, "Update download link not available.", Toast.LENGTH_SHORT).show()
            return
        }

        try {
            val fileName = "SmartParkingTracker_v$versionName.apk"

            val request = DownloadManager.Request(Uri.parse(downloadUrl)).apply {
                setTitle("Smart Parking Tracker v$versionName Update")
                setDescription("Downloading latest app update...")
                setNotificationVisibility(DownloadManager.Request.VISIBILITY_VISIBLE_NOTIFY_COMPLETED)
                setDestinationInExternalPublicDir(
                    Environment.DIRECTORY_DOWNLOADS,
                    fileName
                )
                setMimeType("application/vnd.android.package-archive")
            }

            val downloadManager = context.getSystemService(Context.DOWNLOAD_SERVICE) as DownloadManager
            downloadManager.enqueue(request)

            Toast.makeText(
                context,
                "Downloading update in background... Check notification bar.",
                Toast.LENGTH_LONG
            ).show()
        } catch (e: Exception) {
            Log.e(TAG, "DownloadManager launch error", e)
            try {
                val intent = Intent(Intent.ACTION_VIEW, Uri.parse(downloadUrl)).apply {
                    addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                }
                context.startActivity(intent)
            } catch (ex: Exception) {
                Log.e(TAG, "Fallback download error", ex)
            }
        }
    }
}