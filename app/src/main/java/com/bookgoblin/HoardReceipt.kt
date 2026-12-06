package com.bookgoblin

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.Path
import android.graphics.Typeface
import android.content.Context
import android.content.Intent
import androidx.core.content.FileProvider
import java.io.File
import java.io.OutputStream

internal fun writeHoardReceipt(lines: List<String>, output: OutputStream) {
    val bitmap = Bitmap.createBitmap(900, 260 + lines.size * 70, Bitmap.Config.ARGB_8888)
    try {
        val canvas = Canvas(bitmap)
        val paint = Paint(Paint.ANTI_ALIAS_FLAG)
        paint.color = 0xfff5e9d2.toInt()
        val path = Path().apply {
            moveTo(0f, 0f); lineTo(900f, 0f); lineTo(900f, bitmap.height - 18f)
            for (x in 900 downTo 0 step 15) lineTo(x.toFloat(), bitmap.height - if (x % 30 == 0) 18f else 0f)
            close()
        }
        canvas.drawPath(path, paint)
        paint.color = 0xff31251c.toInt()
        paint.typeface = Typeface.create(Typeface.MONOSPACE, Typeface.BOLD)
        paint.textSize = 48f
        canvas.drawText("BOOKGOBLIN", 45f, 85f, paint)
        paint.textSize = 27f
        canvas.drawText("HOARD APPRAISAL RECEIPT", 45f, 132f, paint)
        paint.strokeWidth = 2f
        canvas.drawLine(45f, 158f, 855f, 158f, paint)
        paint.typeface = Typeface.MONOSPACE
        lines.forEachIndexed { index, line ->
            paint.textSize = 30f
            while (paint.measureText(line) > 810f && paint.textSize > 12f) paint.textSize -= 1f
            canvas.drawText(line, 45f, 215f + index * 70f, paint)
        }
        check(bitmap.compress(Bitmap.CompressFormat.PNG, 100, output))
    } finally { bitmap.recycle() }
}

internal fun shareHoardReceipt(context: Context, lines: List<String>) {
    val folder = File(context.cacheDir, "hoard_receipts").apply { mkdirs() }
    val file = File(folder, "bookgoblin-receipt.png")
    file.outputStream().use { writeHoardReceipt(lines, it) }
    val uri = FileProvider.getUriForFile(context, context.packageName + ".receipts", file)
    val intent = Intent(Intent.ACTION_SEND).apply {
        type = "image/png"
        putExtra(Intent.EXTRA_STREAM, uri)
        clipData = android.content.ClipData.newRawUri("Hoard receipt", uri)
        addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
    }
    context.startActivity(Intent.createChooser(intent, "Share hoard receipt"))
}
