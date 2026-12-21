package com.example.smartparking.util

import android.content.Context
import android.content.Intent
import androidx.core.content.FileProvider
import com.example.smartparking.data.model.FullParkingSession
import java.io.File

object CsvExporter {

    fun exportSessionsToCsv(context: Context, sessions: List<FullParkingSession>): File {
        val fileName = "smart_parking_report_${System.currentTimeMillis()}.csv"
        val exportDir = File(context.filesDir, "exports").apply { mkdirs() }
        val file = File(exportDir, fileName)

        file.bufferedWriter().use { writer ->
            writer.write("Vehicle Number,Status,Location,Slot,Entry Date Time,Removal Date Time,Duration,Notes\n")
            for (item in sessions) {
                val s = item.session
                val v = item.vehicle
                val entryDate = DateTimeFormatter.formatDateTime(s.entryDateTime)
                val removalDate = s.removalDateTime?.let { DateTimeFormatter.formatDateTime(it) } ?: "N/A"
                val duration = DateTimeFormatter.formatDuration(s.entryDateTime, s.removalDateTime ?: System.currentTimeMillis())
                val notes = s.notes.replace("\"", "\"\"")

                writer.write("\"${v.displayVehicleNumber}\",\"${s.status}\",\"${s.parkingLocation}\",\"${s.slotNumber}\",\"$entryDate\",\"$removalDate\",\"$duration\",\"$notes\"\n")
            }
        }

        return file
    }

    fun shareCsvFile(context: Context, csvFile: File) {
        val uri = FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", csvFile)
        val intent = Intent(Intent.ACTION_SEND).apply {
            type = "text/csv"
            putExtra(Intent.EXTRA_STREAM, uri)
            putExtra(Intent.EXTRA_SUBJECT, "Smart Parking Vehicles CSV Export")
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
        context.startActivity(Intent.createChooser(intent, "Share CSV Report"))
    }
}