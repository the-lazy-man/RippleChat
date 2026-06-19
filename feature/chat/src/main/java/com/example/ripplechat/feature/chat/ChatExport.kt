package com.example.ripplechat.feature.chat

import android.content.Context
import android.graphics.Color
import android.graphics.Paint
import android.graphics.pdf.PdfDocument
import android.net.Uri
import androidx.core.content.FileProvider
import com.example.ripplechat.core.domain.model.ChatMessage
import java.io.File
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/**
 * Renders [messages] to a simple paginated A4 PDF in the app cache and returns a
 * shareable `content://` [Uri] (via FileProvider), or null on failure. Media messages
 * are rendered as `[Photo]`, `[Video]`, etc. placeholders with any caption.
 */
fun exportChatToPdf(
    context: Context,
    peerName: String,
    myUid: String?,
    messages: List<ChatMessage>
): Uri? {
    return try {
        val pageWidth = 595   // A4 @ ~72 dpi
        val pageHeight = 842
        val margin = 40f
        val lineHeight = 18f
        val maxTextWidth = pageWidth - margin * 2

        val titlePaint = Paint().apply { textSize = 18f; isFakeBoldText = true }
        val metaPaint = Paint().apply { textSize = 9f; color = Color.GRAY }
        val bodyPaint = Paint().apply { textSize = 12f }
        val timeFmt = SimpleDateFormat("dd MMM yyyy, hh:mm a", Locale.getDefault())

        val doc = PdfDocument()
        var pageNum = 1
        var page = doc.startPage(PdfDocument.PageInfo.Builder(pageWidth, pageHeight, pageNum).create())
        var canvas = page.canvas
        var y = margin

        canvas.drawText("RippleChat — conversation with $peerName", margin, y, titlePaint)
        y += lineHeight * 1.5f
        canvas.drawText("Exported ${timeFmt.format(Date())} · ${messages.size} messages", margin, y, metaPaint)
        y += lineHeight * 1.5f

        fun newPage() {
            doc.finishPage(page)
            pageNum++
            page = doc.startPage(PdfDocument.PageInfo.Builder(pageWidth, pageHeight, pageNum).create())
            canvas = page.canvas
            y = margin
        }

        // Naive greedy word-wrap that also respects explicit newlines.
        fun wrap(text: String, paint: Paint): List<String> {
            val out = ArrayList<String>()
            text.split("\n").forEach { para ->
                var line = StringBuilder()
                para.split(" ").forEach { word ->
                    val candidate = if (line.isEmpty()) word else "$line $word"
                    if (paint.measureText(candidate) > maxTextWidth) {
                        if (line.isNotEmpty()) out.add(line.toString())
                        line = StringBuilder(word)
                    } else {
                        line = StringBuilder(candidate)
                    }
                }
                out.add(line.toString())
            }
            return out
        }

        messages.sortedBy { it.timestamp }.forEach { m ->
            val who = if (m.senderId == myUid) "You" else peerName
            val time = timeFmt.format(Date(m.timestamp))
            val caption = if (m.text.isNotBlank() && m.text != "Uploading File...") " ${m.text}" else ""
            val body = when {
                m.isMedia && m.mediaType == "image" -> "[Photo]$caption"
                m.isMedia && m.mediaType == "video" -> "[Video]$caption"
                m.isMedia && m.mediaType == "audio" -> "[Voice message]"
                m.isMedia && m.mediaType == "location" -> "[Location]"
                m.isMedia -> "[Attachment]$caption"
                else -> m.text
            }

            if (y + lineHeight * 2 > pageHeight - margin) newPage()
            canvas.drawText("$who · $time", margin, y, metaPaint)
            y += lineHeight
            wrap(body, bodyPaint).forEach { ln ->
                if (y + lineHeight > pageHeight - margin) newPage()
                canvas.drawText(ln, margin, y, bodyPaint)
                y += lineHeight
            }
            y += lineHeight * 0.5f
        }

        doc.finishPage(page)

        val dir = File(context.cacheDir, "exports").apply { mkdirs() }
        val safeName = peerName.replace(Regex("[^A-Za-z0-9]"), "_").ifBlank { "chat" }
        val file = File(dir, "RippleChat_$safeName.pdf")
        file.outputStream().use { doc.writeTo(it) }
        doc.close()

        FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", file)
    } catch (e: Exception) {
        e.printStackTrace()
        null
    }
}
