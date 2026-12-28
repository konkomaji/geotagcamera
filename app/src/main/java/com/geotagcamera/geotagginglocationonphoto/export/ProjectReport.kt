package com.geotagcamera.geotagginglocationonphoto.export

import com.geotagcamera.geotagginglocationonphoto.i18n.Lang
import com.geotagcamera.geotagginglocationonphoto.i18n.tr
import com.geotagcamera.geotagginglocationonphoto.data.ExistingPhotoStamper
import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.RectF
import android.graphics.Typeface
import android.graphics.pdf.PdfDocument
import android.net.Uri
import android.text.Layout
import android.text.StaticLayout
import android.text.TextPaint
import androidx.core.content.res.ResourcesCompat
import androidx.core.graphics.drawable.toBitmap
import com.geotagcamera.geotagginglocationonphoto.BuildConfig
import com.geotagcamera.geotagginglocationonphoto.R
import com.geotagcamera.geotagginglocationonphoto.data.PhotoEntity
import com.geotagcamera.geotagginglocationonphoto.location.map.MapEngine
import com.geotagcamera.geotagginglocationonphoto.security.KeyFingerprint
import com.geotagcamera.geotagginglocationonphoto.security.PhotoIntegrity
import com.geotagcamera.geotagginglocationonphoto.security.PhotoVerification
import com.geotagcamera.geotagginglocationonphoto.security.VerificationOutcome
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.withContext
import java.io.File
import java.security.MessageDigest
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import kotlin.coroutines.coroutineContext

/**
 * A printable site report on A4: a cover with counts, an overview map and an
 * index table (which runs on over as many pages as it needs), then two photo
 * cards per page, then the full text of notes too long for their card. Each
 * file is checked against its signature while building, not copied from the
 * database. Every text is measured before it is drawn, so nothing leaves its box.
 */
class ProjectReport(private val context: Context) {

    data class Input(
        val title: String,
        val subtitle: String?,
        val organisation: String?,
        val photos: List<PhotoEntity>
    )

    /** Builds the PDF into [out]. [onProgress] gets (done, total) photos. Throws only on I/O failure. */
    suspend fun build(input: Input, out: File, onProgress: (Int, Int) -> Unit = { _, _ -> }) {
        val photos = input.photos.sortedBy { it.capturedAtEpochMs }
        val overview = runCatching {
            MapEngine(context).overview(photos.map { it.latitude to it.longitude }, MAP_W_PX, MAP_H_PX)
        }.getOrNull()

        withContext(Dispatchers.IO) {
            // Checked first: the counts and the index on the cover need every result.
            val checks = photos.mapIndexed { i, p ->
                coroutineContext.ensureActive()
                check(p).also { onProgress((i + 1) / 2, photos.size) }
            }
            val coverRows = ((BOTTOM - indexTop(input, overview) - ROW_H) / ROW_H).toInt().coerceAtLeast(0)
            val restRows = ((BOTTOM - BODY_TOP - ROW_H) / ROW_H).toInt()
            val rows = photos.indices.toList()
            val indexPages = rows.drop(coverRows).chunked(restRows)
            val photoPages = rows.chunked(PER_PAGE)
            val notePages = layOutNotes(photos)
            val totalPages = 1 + indexPages.size + photoPages.size + notePages.size
            fun photoPage(index: Int) = 2 + indexPages.size + index / PER_PAGE

            val id = reportId(photos)
            val doc = PdfDocument()
            try {
                var pageNo = 1
                doc.page(pageNo) { c ->
                    brandBand(c, id)
                    drawCover(c, input, photos, checks, overview)
                    drawIndex(c, indexTop(input, overview), rows.take(coverRows), photos, checks, ::photoPage)
                    footer(c, id, pageNo, totalPages)
                }
                indexPages.forEach { chunk ->
                    pageNo++
                    doc.page(pageNo) { c ->
                        header(c, input)
                        drawIndex(c, BODY_TOP, chunk, photos, checks, ::photoPage)
                        footer(c, id, pageNo, totalPages)
                    }
                }
                photoPages.forEach { chunk ->
                    coroutineContext.ensureActive()
                    pageNo++
                    doc.page(pageNo) { c ->
                        header(c, input)
                        chunk.forEachIndexed { slot, i ->
                            drawPhotoCard(c, photos[i], checks[i], i + 1, BODY_TOP + slot * (CARD_H + CARD_GAP), lean = photos.size > LEAN_ABOVE)
                            onProgress((photos.size + i + 1) / 2, photos.size)
                        }
                        footer(c, id, pageNo, totalPages)
                    }
                }
                notePages.forEach { notes ->
                    pageNo++
                    doc.page(pageNo) { c ->
                        header(c, input)
                        var y = text(c, tr("Notes added after capture"), LEFT, BODY_TOP, CONTENT_W, heading, 1) + 10
                        notes.forEach { (number, note) ->
                            y = text(c, tr("Photo {0}", number), LEFT, y, CONTENT_W, label, 1) + 2
                            y = text(c, note, LEFT, y, CONTENT_W, small, Int.MAX_VALUE) + NOTE_GAP
                        }
                        footer(c, id, pageNo, totalPages)
                    }
                }
                out.outputStream().use { doc.writeTo(it) }
            } finally {
                doc.close()
            }
        }
    }

    private inline fun PdfDocument.page(number: Int, draw: (Canvas) -> Unit) {
        val page = startPage(PdfDocument.PageInfo.Builder(PAGE_W, PAGE_H, number).create())
        try { draw(page.canvas) } finally { finishPage(page) }
    }

    // ---- Cover and index ----

    private fun mapHeight(overview: Bitmap?): Float = if (overview == null) 0f else CONTENT_W * overview.height / overview.width.toFloat()

    /** Height of everything on the cover above the index, measured with the same texts that are drawn. */
    private fun indexTop(input: Input, overview: Bitmap?): Float =
        coverHead(null, input) + STAT_H + 14 + (if (overview != null) mapHeight(overview) + 14 else 0f)

    /** Organisation, title and dates; draws when [c] is given. Returns the y below. */
    private fun coverHead(c: Canvas?, input: Input): Float {
        var y = MARGIN + BAND_H
        fun line(s: String, paint: TextPaint, maxLines: Int, gap: Int) {
            val layout = layout(s, CONTENT_W, paint, maxLines)
            c?.let { draw(it, layout, LEFT, y) }
            y += layout.height + gap
        }
        input.organisation?.takeIf { it.isNotBlank() }?.let { line(it.uppercase(Lang.locale), label, 1, 6) }
        line(input.title, title, 2, 2)
        val times = input.photos.map { it.capturedAtEpochMs }
        val range = if (times.isEmpty()) tr("No photos") else {
            val first = dateOnly(times.min()); val last = dateOnly(times.max())
            if (first == last) first else tr("{0} to {1}", first, last)
        }
        line(listOfNotNull(input.subtitle, range).joinToString("  ·  "), body, 2, 14)
        return y
    }

    /** Who made this report: the app's icon and name, and the report's own number. */
    private fun brandBand(c: Canvas, id: String) {
        val top = MARGIN - 8f
        icon?.let { c.drawBitmap(it, null, RectF(LEFT, top, LEFT + ICON, top + ICON), bitmapPaint) }
        val x = LEFT + ICON + 9
        text(c, "GeoTag Camera", x, top + 1, 240, brand, 1)
        text(c, tr("Geotagged photo report"), x, top + 16, 240, muted, 1)
        val half = CONTENT_W / 2f
        draw(c, layout(tr("Report ID").uppercase(Lang.locale), half, label, 1, Layout.Alignment.ALIGN_OPPOSITE), LEFT + half, top + 3)
        draw(c, layout(id, half, monoDark, 1, Layout.Alignment.ALIGN_OPPOSITE), LEFT + half, top + 14)
        c.drawLine(LEFT, top + ICON + 9, LEFT + CONTENT_W, top + ICON + 9, hairline)
    }

    private val icon: Bitmap? by lazy {
        runCatching { ResourcesCompat.getDrawable(context.resources, R.mipmap.ic_launcher, null)?.toBitmap(192, 192) }.getOrNull()
    }

    private fun drawCover(c: Canvas, input: Input, photos: List<PhotoEntity>, checks: List<Check>, overview: Bitmap?) {
        var y = coverHead(c, input)
        val stats = listOf(
            Triple(photos.size, tr("Photos"), INK),
            Triple(checks.count { it.color == GREEN }, tr("Verified"), GREEN),
            Triple(checks.count { it.color == GREY || it.color == AMBER }, tr("Not fully verified"), GREY),
            Triple(checks.count { it.color == RED }, tr("Changed"), RED)
        )
        val w = (CONTENT_W - 8f * (stats.size - 1)) / stats.size
        stats.forEachIndexed { i, (count, name, color) ->
            val x = LEFT + i * (w + 8f)
            c.drawRoundRect(RectF(x, y, x + w, y + STAT_H), 5f, 5f, panel)
            c.drawCircle(x + w - 13, y + 14, 3.5f, fill(color))
            text(c, count.toString(), x + 10, y + 6, w - 34, statNumber, 1)
            text(c, name, x + 10, y + STAT_H - 17, w - 20, muted, 1)
        }
        y += STAT_H + 14
        if (overview != null) {
            val dst = RectF(LEFT, y, LEFT + CONTENT_W, y + mapHeight(overview))
            c.drawBitmap(overview, null, dst, bitmapPaint)
            c.drawRect(dst, hairline)
        }
    }

    /** One table part: a header row, then one line per photo. Long cells end in "…". */
    private fun drawIndex(c: Canvas, top: Float, rows: List<Int>, photos: List<PhotoEntity>, checks: List<Check>, pageOf: (Int) -> Int) {
        if (rows.isEmpty()) return
        val widths = floatArrayOf(28f, 92f, 257f, 104f, 34f) // = CONTENT_W
        fun row(y: Float, cells: List<String>, paint: TextPaint, dot: Int? = null) {
            var x = LEFT
            cells.forEachIndexed { i, s ->
                val inset = if (i == 3 && dot != null) 9f else 0f
                if (inset > 0f) c.drawCircle(x + 3, y + ROW_H / 2, 2.5f, fill(dot!!))
                val cell = layout(s, widths[i] - 8 - inset, paint, 1)
                val right = if (i == cells.lastIndex) widths[i] - cell.getLineWidth(0) else inset
                draw(c, cell, x + right, y + (ROW_H - cell.height) / 2)
                x += widths[i]
            }
            c.drawLine(LEFT, y + ROW_H, LEFT + CONTENT_W, y + ROW_H, hairline)
        }
        row(top, listOf(tr("No."), tr("Taken"), tr("Place or note"), tr("Check"), tr("Page")).map { it.uppercase(Lang.locale) }, label)
        rows.forEachIndexed { n, i ->
            val p = photos[i]
            val what = listOfNotNull(p.note, p.placeName ?: coords(p)).joinToString("  ·  ").replace('\n', ' ')
            row(top + (n + 1) * ROW_H, listOf("${i + 1}", timeShort(p.capturedAtEpochMs), what, checks[i].short, "${pageOf(i)}"), small, checks[i].color)
        }
    }

    /** Notes that don't fit a card, packed onto pages by measured height. */
    private fun layOutNotes(photos: List<PhotoEntity>): List<List<Pair<Int, String>>> {
        val pages = mutableListOf<MutableList<Pair<Int, String>>>()
        var y = 0f
        photos.forEachIndexed { i, p ->
            val note = p.laterNote?.takeIf(::isLong) ?: return@forEachIndexed
            val h = layout("0", CONTENT_W, label, 1).height + 2 + layout(note, CONTENT_W, small, Int.MAX_VALUE).height + NOTE_GAP
            if (pages.isEmpty() || y + h > BOTTOM) {
                pages += mutableListOf<Pair<Int, String>>()
                y = BODY_TOP + layout("Ag", CONTENT_W, heading, 1).height + 10
            }
            pages.last() += (i + 1) to note
            y += h
        }
        return pages
    }

    private fun isLong(note: String) = note.length > SHORT_NOTE_CHARS || note.count { it == '\n' } > 1

    // ---- One photo card (half a page) ----

    private fun drawPhotoCard(c: Canvas, p: PhotoEntity, check: Check, number: Int, top: Float, lean: Boolean) {
        val card = RectF(LEFT, top, LEFT + CONTENT_W, top + CARD_H)
        c.drawRoundRect(card, 6f, 6f, hairline)
        val slot = RectF(card.left + PAD, card.top + PAD, card.left + PAD + IMAGE_W, card.bottom - PAD)
        c.drawRect(slot, panel)
        drawPhoto(c, p, slot, lean)

        val x = slot.right + 14
        val w = card.right - PAD - x

        // The result keeps its place at the foot of every card; the facts get the room above it.
        val status = layout(check.text, w - 26, body, 4)
        val hash = layout("SHA-256 ${p.sha256Hash.take(16)}…", w - 26, mono, 1)
        val boxH = status.height + hash.height + 17f
        val box = RectF(x, slot.bottom - boxH, x + w, slot.bottom)
        c.drawRoundRect(box, 4f, 4f, panel)
        c.drawRoundRect(RectF(box.left, box.top, box.left + 4, box.bottom), 2f, 2f, fill(check.color))
        draw(c, status, x + 14, box.top + 6)
        draw(c, hash, x + 14, box.top + 6 + status.height + 4)
        val floor = box.top - 8

        var y = slot.top
        y = text(c, tr("Photo {0}", number), x, y, w, label, 1) + 2
        val head = p.note ?: p.placeName ?: coords(p)
        y = text(c, head, x, y, w, heading, 4) + 7
        fun fact(label: String, value: String, maxLines: Int, atX: Float = x, width: Float = w): Float {
            val name = layout(label.uppercase(Lang.locale), width, this.label, 1)
            val lineH = layout("Ag", width, small, 1).height
            val lines = minOf(maxLines, ((floor - y - name.height) / lineH).toInt())
            if (lines < 1) return y
            draw(c, name, atX, y)
            return text(c, value, atX, y + name.height, width, small, lines) + 5
        }
        y = fact(tr("Taken"), fullTime(p.capturedAtEpochMs), 2)
        p.placeName?.takeIf { it != head }?.let { y = fact(tr("Place"), it, 2) }
        p.address?.let { y = fact(tr("Address"), it, 3) }
        val gps = listOfNotNull(
            p.accuracyMeters?.let { "±%.0f m".format(Locale.US, it) },
            p.altitudeMeters?.let { "alt %.0f m".format(Locale.US, it) },
            p.bearingDegrees?.let { com.geotagcamera.geotagginglocationonphoto.location.formatBearing(it) }
        ).joinToString("  ·  ")
        if (head != coords(p)) y = fact(tr("Coordinates"), coords(p), 1)
        if (gps.isNotEmpty()) y = fact(tr("GPS"), gps, 1)
        if (p.fieldWorkerSignature) y = fact(tr("Signature"), tr("Field worker signed"), 1)
        p.laterNote?.let {
            y = if (isLong(it)) fact(tr("Added after capture"), tr("Long note: see the end of this report."), 2)
            else fact(tr("Added after capture"), it, 5)
        }
    }

    /** The photo as large as its panel allows, centred, or the reason it is missing. */
    private fun drawPhoto(c: Canvas, p: PhotoEntity, slot: RectF, lean: Boolean) {
        var missingReason = tr("Photo file not found on this phone")
        val bmp = try {
            loadScaled(Uri.parse(p.filePath), (slot.width() * 2).toInt(), (slot.height() * 2).toInt(), lean)
        } catch (e: java.io.FileNotFoundException) {
            null
        } catch (e: SecurityException) {
            missingReason = tr("Photo not readable: access to it was removed"); null
        } catch (e: OutOfMemoryError) {
            missingReason = tr("Photo not shown: not enough memory to include it"); null
        } catch (e: Exception) {
            missingReason = tr("Photo couldn't be read"); null
        }
        if (bmp == null) {
            val reason = layout(missingReason, slot.width() - 32, muted, 4, Layout.Alignment.ALIGN_CENTER)
            draw(c, reason, slot.left + 16, slot.centerY() - reason.height / 2)
            return
        }
        val scale = minOf(slot.width() / bmp.width, slot.height() / bmp.height)
        val w = bmp.width * scale
        val h = bmp.height * scale
        val x = slot.centerX() - w / 2
        val y = slot.centerY() - h / 2
        c.drawBitmap(bmp, null, RectF(x, y, x + w, y + h), bitmapPaint)
    }

    /** One file's result now: the full sentence, a short form for the index, and its colour. */
    private class Check(val text: String, val short: String, val color: Int)

    private val deviceKey by lazy { PhotoIntegrity.devicePublicKeyBase64OrNull() }

    private fun check(p: PhotoEntity): Check =
        when (val outcome = runCatching { PhotoVerification.verifyUri(context, Uri.parse(p.filePath)) }.getOrDefault(VerificationOutcome.Unreadable)) {
            is VerificationOutcome.Untampered -> when {
                // Anyone can sign with a key of their own: consistent, but not vouched for by this phone.
                outcome.payload.publicKeyBase64.trim() != deviceKey?.trim() ->
                    Check(tr("Matches its signature, made with another key: {0}", KeyFingerprint.of(outcome.payload.publicKeyBase64)), tr("Other key"), GREY)
                outcome.payload.claims == null -> Check(tr("Image unchanged since capture; location and time not covered"), tr("Image only"), AMBER)
                else -> Check(tr("Verified: unchanged since capture"), tr("Verified"), GREEN)
            }
            is VerificationOutcome.MetadataUnavailable -> Check(tr("Image intact; location metadata missing, not checked"), tr("Image only"), AMBER)
            is VerificationOutcome.Edited -> Check(tr("Changed since capture: does not match its signature"), tr("Changed"), RED)
            VerificationOutcome.NoProof ->
                if (p.signingKeyAlias.startsWith(ExistingPhotoStamper.SOURCE_PREFIX)) Check(tr("Imported from another app: not verified"), tr("Imported"), GREY)
                else Check(tr("No GeoTag proof in this file"), tr("No proof"), GREY)
            VerificationOutcome.Unreadable -> Check(tr("File missing or unreadable, not verified"), tr("Unreadable"), GREY)
        }

    /** The report's name at the top of every page after the cover. */
    private fun header(c: Canvas, input: Input) {
        text(c, listOfNotNull(input.organisation?.takeIf { it.isNotBlank() }, input.title).joinToString("  ·  "), LEFT, MARGIN - 12f, CONTENT_W, muted, 1)
        c.drawLine(LEFT, BODY_TOP - 10, LEFT + CONTENT_W, BODY_TOP - 10, hairline)
    }

    private fun footer(c: Canvas, id: String, page: Int, total: Int) {
        val y = (PAGE_H - MARGIN + 6).toFloat()
        c.drawLine(MARGIN.toFloat(), y - 8, (MARGIN + CONTENT_W).toFloat(), y - 8, hairline)
        val left = id + "  ·  " + tr("GeoTag Camera {0}  ·  generated {1}", BuildConfig.VERSION_NAME, fullTime(System.currentTimeMillis()))
        text(c, left, MARGIN.toFloat(), y, CONTENT_W * 0.8f, muted, 1)
        val right = "$page / $total"
        c.drawText(right, (MARGIN + CONTENT_W) - muted.measureText(right), y + muted.textSize, muted)
    }

    private fun layout(s: String, width: Number, paint: TextPaint, maxLines: Int, align: Layout.Alignment = Layout.Alignment.ALIGN_NORMAL): StaticLayout =
        StaticLayout.Builder.obtain(s, 0, s.length, paint, width.toFloat().toInt().coerceAtLeast(1))
            .setAlignment(align)
            .setMaxLines(maxLines)
            .setEllipsize(android.text.TextUtils.TruncateAt.END)
            .setIncludePad(false)
            .build()

    private fun draw(c: Canvas, layout: StaticLayout, x: Float, y: Float) {
        c.save()
        c.translate(x, y)
        layout.draw(c)
        c.restore()
    }

    /** Draws wrapped text and returns the y below it. */
    private fun text(c: Canvas, s: String, x: Float, y: Float, width: Number, paint: TextPaint, maxLines: Int): Float =
        layout(s, width, paint, maxLines).let { draw(c, it, x, y); y + it.height }

    private fun fill(color: Int) = Paint(Paint.ANTI_ALIAS_FLAG).apply { this.color = color }

    /** Null when the file is gone or not an image; throws for the other reasons, so the page can say which. */
    internal fun loadScaled(uri: Uri, maxW: Int, maxH: Int, lean: Boolean): Bitmap? {
        val resolver = context.contentResolver
        val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        // decodeStream always returns null here (bounds only), so "?: return" belongs to the stream, not to its result.
        (resolver.openInputStream(uri) ?: return null).use { BitmapFactory.decodeStream(it, null, bounds) }
        if (bounds.outWidth <= 0) return null
        var sample = 1
        while (bounds.outWidth / (sample * 2) >= maxW && bounds.outHeight / (sample * 2) >= maxH) sample *= 2
        val decoded = resolver.openInputStream(uri)?.use { BitmapFactory.decodeStream(it, null, BitmapFactory.Options().apply {
            inSampleSize = sample
            if (lean) inPreferredConfig = Bitmap.Config.RGB_565
        }) } ?: return null
        // Every page keeps its photos in memory until the PDF is written, so none is bigger than it is drawn.
        val scale = minOf(maxW / decoded.width.toFloat(), maxH / decoded.height.toFloat())
        if (scale >= 1f) return decoded
        return Bitmap.createScaledBitmap(decoded, (decoded.width * scale).toInt().coerceAtLeast(1), (decoded.height * scale).toInt().coerceAtLeast(1), true)
            .also { if (it !== decoded) decoded.recycle() }
    }

    private fun coords(p: PhotoEntity) = "%.6f, %.6f".format(Locale.US, p.latitude, p.longitude)
    private fun dateOnly(ms: Long) = SimpleDateFormat("d MMM yyyy", Lang.locale).format(Date(ms))
    private fun timeShort(ms: Long) = SimpleDateFormat("d MMM, HH:mm", Lang.locale).format(Date(ms))
    private fun fullTime(ms: Long) = SimpleDateFormat("d MMM yyyy, HH:mm (z)", Lang.locale).format(Date(ms))

    // ---- Type and paint ----

    private val poppins: Typeface = runCatching { ResourcesCompat.getFont(context, R.font.poppins_regular) }.getOrNull() ?: Typeface.DEFAULT
    private val poppinsSemi: Typeface = runCatching { ResourcesCompat.getFont(context, R.font.poppins_semibold) }.getOrNull() ?: Typeface.DEFAULT_BOLD
    private val robotoMono: Typeface = runCatching { ResourcesCompat.getFont(context, R.font.roboto_mono_regular) }.getOrNull() ?: Typeface.MONOSPACE

    private fun paint(face: Typeface, size: Float, color: Int, spacing: Float = 0f) =
        TextPaint(Paint.ANTI_ALIAS_FLAG).apply { typeface = face; textSize = size; this.color = color; letterSpacing = spacing }

    private val title = paint(poppinsSemi, 26f, INK)
    private val heading = paint(poppinsSemi, 13f, INK)
    private val body = paint(poppins, 10.5f, INK)
    private val small = paint(poppins, 9f, INK)
    private val muted = paint(poppins, 8f, MUTED)
    private val label = paint(poppinsSemi, 7f, MUTED, 0.08f)
    private val mono = paint(robotoMono, 7.5f, MUTED)
    private val bitmapPaint = Paint(Paint.FILTER_BITMAP_FLAG)
    private val hairline = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.rgb(0xD8, 0xD5, 0xCF); style = Paint.Style.STROKE; strokeWidth = 0.6f }
    private val panel = fill(Color.rgb(0xF4, 0xF3, 0xF0))
    private val statNumber = paint(poppinsSemi, 17f, INK)
    private val brand = paint(poppinsSemi, 11f, INK)
    private val monoDark = paint(robotoMono, 9.5f, INK)

    internal companion object {
        /** The same photos always give the same number; a changed, added or missing photo gives another. */
        fun reportId(photos: List<PhotoEntity>): String {
            val digest = MessageDigest.getInstance("SHA-256").digest(photos.map { it.sha256Hash }.sorted().joinToString("\n").toByteArray())
            return "GT-" + digest.take(6).joinToString("") { "%02X".format(it) }.chunked(4).joinToString("-")
        }

        // A4 in PDF points.
        const val PAGE_W = 595
        const val PAGE_H = 842
        const val MARGIN = 40
        const val FOOTER = 24
        const val CONTENT_W = PAGE_W - MARGIN * 2
        const val LEFT = MARGIN.toFloat()
        /** Below the running header; nothing but the footer goes under [BOTTOM]. */
        const val BODY_TOP = MARGIN + 16f
        const val BOTTOM = (PAGE_H - MARGIN - FOOTER + 10).toFloat()
        const val PER_PAGE = 2
        const val CARD_GAP = 12f
        const val CARD_H = (BOTTOM - BODY_TOP - CARD_GAP) / PER_PAGE
        const val PAD = 10f
        const val IMAGE_W = 258f
        const val STAT_H = 46f
        const val ICON = 30f
        const val BAND_H = 46f
        const val ROW_H = 17f
        const val NOTE_GAP = 12f
        /** A longer note is printed in full at the end instead of on the card. */
        const val SHORT_NOTE_CHARS = 140
        /** Reports with more photos than this use half the memory per photo, at slightly coarser colours. */
        const val LEAN_ABOVE = 100
        const val MAP_W_PX = 1030
        const val MAP_H_PX = 560
        val INK = Color.rgb(0x16, 0x18, 0x1A)
        val MUTED = Color.rgb(0x6A, 0x6F, 0x75)
        val GREEN = Color.rgb(0x2F, 0xA8, 0x78)
        val AMBER = Color.rgb(0xE5, 0xA2, 0x4B)
        val RED = Color.rgb(0xE2, 0x49, 0x47)
        val GREY = Color.rgb(0x9A, 0xA0, 0xA6)
    }
}
