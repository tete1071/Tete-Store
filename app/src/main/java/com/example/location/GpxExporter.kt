package com.example.location

import android.content.Context
import android.content.Intent
import androidx.core.content.FileProvider
import com.example.auto.AutoDashboardScreen
import com.example.data.local.TrackPointEntity
import com.example.data.local.TripEntity
import java.io.File
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.TimeZone
import kotlin.math.roundToInt

object GpxExporter {

    fun buildGpxXml(trip: TripEntity, points: List<TrackPointEntity>): String {
        val isoFormat = SimpleDateFormat("yyyy-MM-dd'T'HH:mm:ss'Z'", Locale.US).apply {
            timeZone = TimeZone.getTimeZone("UTC")
        }
        val safeTitle = escapeXml(trip.title)
        val descParts = buildList {
            trip.startAddress?.let { s ->
                trip.endAddress?.let { e -> add("$s -> $e") }
            }
            add("Mesafe: ${AutoDashboardScreen.formatDistance(trip.distanceMeters)}")
            add("Ort Hız: ${trip.avgSpeedKmh.roundToInt()} km/s")
            add("Maks Hız: ${trip.maxSpeedKmh.roundToInt()} km/s")
            add("Sürüş Puanı: ${trip.drivingScore}/100")
        }.joinToString(" | ")

        return buildString {
            appendLine("""<?xml version="1.0" encoding="UTF-8"?>""")
            appendLine("""<gpx version="1.1" creator="YolDostu" xmlns="http://www.topografix.com/GPX/1/1">""")
            appendLine("  <metadata>")
            appendLine("    <name>$safeTitle</name>")
            appendLine("    <desc>${escapeXml(descParts)}</desc>")
            appendLine("    <time>${isoFormat.format(Date(trip.startTimeMillis))}</time>")
            appendLine("  </metadata>")
            appendLine("  <trk>")
            appendLine("    <name>$safeTitle</name>")
            appendLine("    <trkseg>")
            points.forEach { pt ->
                appendLine("""      <trkpt lat="${pt.latitude}" lon="${pt.longitude}">""")
                appendLine("        <ele>${String.format(Locale.US, "%.1f", pt.altitudeMeters)}</ele>")
                appendLine("        <time>${isoFormat.format(Date(pt.timestampMillis))}</time>")
                appendLine("        <extensions><speed>${String.format(Locale.US, "%.2f", pt.speedKmh / 3.6f)}</speed></extensions>")
                appendLine("      </trkpt>")
            }
            appendLine("    </trkseg>")
            appendLine("  </trk>")
            appendLine("</gpx>")
        }
    }

    fun writeGpxFile(context: Context, trip: TripEntity, points: List<TrackPointEntity>): File {
        val dir = File(context.cacheDir, "gpx").apply { mkdirs() }
        val fileName = "yoldostu_rota_${trip.id}.gpx"
        val outFile = File(dir, fileName)
        outFile.writeText(buildGpxXml(trip, points), Charsets.UTF_8)
        return outFile
    }

    fun shareTripGpx(context: Context, trip: TripEntity, points: List<TrackPointEntity>) {
        val file = writeGpxFile(context, trip, points)
        val uri = FileProvider.getUriForFile(
            context,
            "${context.packageName}.fileprovider",
            file
        )
        val shareIntent = Intent(Intent.ACTION_SEND).apply {
            type = "application/gpx+xml"
            putExtra(Intent.EXTRA_STREAM, uri)
            putExtra(Intent.EXTRA_SUBJECT, trip.title)
            putExtra(Intent.EXTRA_TEXT, buildShareSummaryText(trip))
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
        val chooser = Intent.createChooser(shareIntent, "GPX Rotasını Paylaş").apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        context.startActivity(chooser)
    }

    fun shareTripSummaryText(context: Context, trip: TripEntity) {
        val sendIntent = Intent(Intent.ACTION_SEND).apply {
            type = "text/plain"
            putExtra(Intent.EXTRA_SUBJECT, trip.title)
            putExtra(Intent.EXTRA_TEXT, buildShareSummaryText(trip))
        }
        val chooser = Intent.createChooser(sendIntent, "Yolculuk Özetini Paylaş").apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        context.startActivity(chooser)
    }

    fun buildShareSummaryText(trip: TripEntity): String {
        val routeText = if (!trip.startAddress.isNullOrBlank() && !trip.endAddress.isNullOrBlank()) {
            "\nGüzergah: ${trip.startAddress} -> ${trip.endAddress}"
        } else {
            ""
        }
        return buildString {
            append("YolDostu Sürüş Özeti: ${trip.title}")
            append(routeText)
            append("\nMesafe: ${AutoDashboardScreen.formatDistance(trip.distanceMeters)}")
            append("\nSüre: ${AutoDashboardScreen.formatDuration(trip.durationSeconds)}")
            append("\nOrt. Hız: ${trip.avgSpeedKmh.roundToInt()} km/s | Maks: ${trip.maxSpeedKmh.roundToInt()} km/s")
            append("\nSürüş Puanı: ${trip.drivingScore}/100")
            if (trip.estimatedFuelCost > 0.0) {
                append("\nTahmini Yakıt/Enerji: ${String.format(Locale.forLanguageTag("tr-TR"), "%.1f ₺", trip.estimatedFuelCost)}")
            }
        }
    }

    fun buildTripsCsvReport(trips: List<TripEntity>): String {
        val dateFmt = SimpleDateFormat("yyyy-MM-dd HH:mm", Locale.US)
        return buildString {
            append('\uFEFF')
            appendLine("Tarih,Baslangic,Bitis,Mesafe_km,Sure_dk,Ort_Hiz_kms,Maks_Hiz_kms,Surus_Puani,Tahmini_Maliyet_TL")
            trips.forEach { trip ->
                val date = dateFmt.format(Date(trip.startTimeMillis))
                val start = csvEscape(trip.startAddress ?: "")
                val end = csvEscape(trip.endAddress ?: "")
                val distKm = String.format(Locale.US, "%.2f", trip.distanceMeters / 1000.0)
                val durMin = String.format(Locale.US, "%.1f", trip.durationSeconds / 60.0)
                val avgSpd = String.format(Locale.US, "%.1f", trip.avgSpeedKmh)
                val maxSpd = String.format(Locale.US, "%.1f", trip.maxSpeedKmh)
                val cost = String.format(Locale.US, "%.2f", trip.estimatedFuelCost)
                appendLine("$date,$start,$end,$distKm,$durMin,$avgSpd,$maxSpd,${trip.drivingScore},$cost")
            }
        }
    }

    fun shareTripsReport(context: Context, trips: List<TripEntity>, rangeLabel: String) {
        if (trips.isEmpty()) return
        val dir = File(context.cacheDir, "gpx").apply { mkdirs() }
        val safeRange = rangeLabel.lowercase(Locale.US).replace(Regex("[^a-z0-9]+"), "_").trim('_').ifBlank { "rapor" }
        val outFile = File(dir, "yoldostu_rapor_$safeRange.csv")
        outFile.writeText(buildTripsCsvReport(trips), Charsets.UTF_8)
        val uri = FileProvider.getUriForFile(
            context,
            "${context.packageName}.fileprovider",
            outFile
        )
        val totalKm = trips.sumOf { it.distanceMeters } / 1000.0
        val sendIntent = Intent(Intent.ACTION_SEND).apply {
            type = "text/csv"
            putExtra(Intent.EXTRA_STREAM, uri)
            putExtra(Intent.EXTRA_SUBJECT, "YolDostu Yolculuk Raporu ($rangeLabel)")
            putExtra(
                Intent.EXTRA_TEXT,
                "YolDostu Raporu ($rangeLabel): ${trips.size} yolculuk, ${String.format(Locale.forLanguageTag("tr-TR"), "%.1f km", totalKm)}"
            )
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
        val chooser = Intent.createChooser(sendIntent, "Yolculuk Raporunu Dışa Aktar").apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        runCatching { context.startActivity(chooser) }
    }

    private fun csvEscape(value: String): String {
        val cleaned = value.replace("\n", " ").replace("\r", " ")
        return if (cleaned.contains(",") || cleaned.contains("\"")) {
            "\"${cleaned.replace("\"", "\"\"")}\""
        } else {
            cleaned
        }
    }

    private fun escapeXml(input: String): String = input
        .replace("&", "&amp;")
        .replace("<", "&lt;")
        .replace(">", "&gt;")
        .replace("\"", "&quot;")
        .replace("'", "&apos;")
}
