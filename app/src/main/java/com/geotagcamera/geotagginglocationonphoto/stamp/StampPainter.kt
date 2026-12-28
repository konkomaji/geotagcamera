package com.geotagcamera.geotagginglocationonphoto.stamp

import com.geotagcamera.geotagginglocationonphoto.i18n.tr
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.RoundRect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.text.TextMeasurer
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import kotlin.math.roundToInt
import com.geotagcamera.geotagginglocationonphoto.ui.theme.StampColors
import com.geotagcamera.geotagginglocationonphoto.ui.theme.StampType

/**
 * One draw path for both stamp templates, shared by the live viewfinder
 * overlay ([StampOverlay]) and the final bitmap burn-in ([StampRenderer]).
 * Both call [draw] with the same [StampSpec] and the same synthetic density
 * (the frame's shorter side is [StampRenderer.REFERENCE_SHORT_SIDE_DP] dp), so
 * what you frame is what burns in.
 *
 * Bar layout (1.3): a compact inset card on the top or bottom edge, built to
 * a height budget instead of growing a row per field.
 *
 *   [map]  [ Place name  (flag)                    | logo or     ]
 *   [tile] [ Plus code, full address, wrapping onto | signature   ]
 *   [    ] [ as many lines as it needs             |             ]
 *   [    ] [ Lat 22.834455°  Long 87.970336°       | org name    ]
 *   [    ] [ Tue, 13/10/2026 12:35 am GMT +05:30   |             ]
 *   [    ] [ Pole 12  ·  Contract A-123            |             ]
 *   [    ] [ ±5 m · ALT 34 m · 312°      SIGNED · GEOTAG        ]
 *
 * Text lines wrap instead of being cut, so a long place name, address or
 * note is shown in full and the card grows to fit it. Absent fields drop
 * their line and the card shrinks; the map tile is a square matching the card
 * height (capped, so a tall card does not eat the text width). With every
 * field on one line it stays near 17% of a portrait 4:3 frame.
 */
object StampPainter {

    fun draw(scope: DrawScope, spec: StampSpec, textMeasurer: TextMeasurer) {
        when (spec.template) {
            StampTemplate.BAR -> drawBar(scope, spec, textMeasurer)
            StampTemplate.MINIMAL -> drawMinimal(scope, spec, textMeasurer)
        }
    }

    // ---- Bar (default) ----

    private fun drawBar(scope: DrawScope, spec: StampSpec, tm: TextMeasurer) = with(scope) {
        val margin = px(8f)
        val gap = px(4f)
        val padH = px(8f)
        val padV = px(6f)
        val lineGap = px(1.5f)

        // Wide (landscape) frames would stretch the card into a thin ribbon;
        // cap it and let the anchor's column decide where it sits.
        val outerWidth = (size.width - margin * 2).coerceAtMost(px(MAX_BAR_WIDTH_DP))

        // Right column: logo and/or signature with the org name under them.
        val rightImages = listOfNotNull(spec.orgLogo, spec.signature)
        val hasRightColumn = rightImages.isNotEmpty() || spec.orgLabel != null

        // Card height depends on the wrapped text, the text width on the tile, and the
        // tile on the card height. Start from the one-line height and settle in a few
        // passes; the tile cap keeps it from feeding on itself.
        val tileCap = outerWidth * MAX_TILE_SHARE
        var cardHeight = (barTextHeight(spec, tm, lineGap) + padV * 2).coerceAtLeast(px(28f))
        var lines = BarLines(null, null, false, emptyList(), null, null, 0f, 0f)
        var textWidth = 1f
        var cardWidth = outerWidth
        var rightColWidth = 0f
        var tileSize = 0f
        val orgLabelWidth = spec.orgLabel?.let { tm.measure(it, StampType.Caption, maxLines = 1).size.width.toFloat() } ?: 0f
        // The right column takes only the width its images need at the card's height
        // (and its label), up to a quarter of the card, so the text keeps the rest.
        fun rightColumnWidth(): Float {
            if (!hasRightColumn) return 0f
            val labelH = if (spec.orgLabel != null) tm.measure("Ag", StampType.Caption, maxLines = 1).size.height + lineGap else 0f
            val imagesH = (cardHeight - padV * 2 - (if (lines.metaHeight > 0f) lines.metaHeight + lineGap * 2 else 0f) - labelH).coerceAtLeast(0f)
            val imagesW = rightImages.sumOf { img -> if (img.height > 0) (img.width.toDouble() / img.height * imagesH) else 0.0 }.toFloat() +
                gap * (rightImages.size - 1).coerceAtLeast(0)
            return minOf(cardWidth * MAX_RIGHT_SHARE, maxOf(imagesW, orgLabelWidth)).coerceAtLeast(px(24f))
        }
        fun pass() {
            tileSize = if (spec.mapTile != null) minOf(cardHeight, tileCap) else 0f
            cardWidth = outerWidth - (if (tileSize > 0f) tileSize + gap else 0f)
            rightColWidth = rightColumnWidth()
            textWidth = (cardWidth - padH * 2 - (if (hasRightColumn) rightColWidth + padH else 0f)).coerceAtLeast(1f)
            // The bottom row runs under the right column too: the column ends above it.
            lines = barLines(spec, tm, textWidth, cardWidth - padH * 2, lineGap)
        }
        repeat(4) {
            pass()
            val next = (lines.height + padV * 2).coerceAtLeast(px(28f))
            val settled = kotlin.math.abs(next - cardHeight) < 0.5f
            cardHeight = next
            if (settled) return@repeat
        }
        // A last pass at the settled height, so what is drawn is what was measured.
        pass()
        cardHeight = (lines.height + padV * 2).coerceAtLeast(px(28f))

        val totalWidth = (if (tileSize > 0f) tileSize + gap else 0f) + cardWidth
        val x0 = when (spec.anchor.column) {
            0 -> margin
            2 -> size.width - margin - totalWidth
            else -> (size.width - totalWidth) / 2f
        }
        val y0 = if (spec.anchor.row == 0) margin else size.height - margin - cardHeight
        val corner = CornerRadius(px(8f))

        // Map tile: its own rounded rect, left of the card.
        // Always the card's full height, so tile and card are flush top and bottom; when
        // the width is capped the map is centre-cropped to the taller shape.
        spec.mapTile?.let { tile ->
            drawImageClipped(tile, Offset(x0, y0), Size(tileSize, cardHeight), corner, crop = true)
            val tileRect = Rect(Offset(x0, y0), Size(tileSize, cardHeight))
            spec.bearingDegrees?.let { drawDirection(tm, tileRect, it) }
            drawPin(tileRect)
            drawMapCredit(tm, tileRect, corner)
            drawRoundRect(StampColors.Border, Offset(x0, y0), Size(tileSize, cardHeight), corner, style = Stroke(px(1f)))
        }

        val cardX = x0 + (if (tileSize > 0f) tileSize + gap else 0f)
        drawRoundRect(StampColors.Scrim, Offset(cardX, y0), Size(cardWidth, cardHeight), corner)
        drawRoundRect(StampColors.Border, Offset(cardX, y0), Size(cardWidth, cardHeight), corner, style = Stroke(px(1f)))

        val textX = cardX + padH
        var y = y0 + padV

        // Line 1: place name + country flag (or ISO-3 chip) after its last line.
        lines.title?.let { title ->
            drawText(title, topLeft = Offset(textX, y))
            lines.country?.let { c ->
                val chipPadH = if (lines.countryIsFlag) 0f else px(3f)
                val last = title.lineCount - 1
                val chipX = textX + title.getLineRight(last) + px(5f)
                val chipH = c.size.height.toFloat()
                val lineTop = title.getLineTop(last)
                val chipY = y + lineTop + (title.getLineBottom(last) - lineTop - chipH) / 2f
                if (!lines.countryIsFlag) drawRoundRect(StampColors.CountryChip, Offset(chipX, chipY), Size(c.size.width + chipPadH * 2, chipH), CornerRadius(px(2.5f)))
                drawText(c, topLeft = Offset(chipX + chipPadH, chipY))
            }
            y += title.size.height + lineGap
        }
        lines.body.forEach { drawText(it, topLeft = Offset(textX, y)); y += it.size.height + lineGap }

        // Last row: meta chips as one dotted run on the left (wrapping between chips,
        // never inside one), marks on the right of its first line.
        lines.meta?.let { drawText(it, topLeft = Offset(textX, y)) }
        lines.marks?.let {
            val firstLineH = lines.meta?.let { m -> m.getLineBottom(0) - m.getLineTop(0) } ?: it.size.height.toFloat()
            val lineH = maxOf(firstLineH, it.size.height.toFloat())
            drawText(it, topLeft = Offset(cardX + cardWidth - padH - it.size.width, y + (lineH - it.size.height) / 2f))
        }

        if (hasRightColumn) {
            val colX = cardX + cardWidth - padH - rightColWidth
            val colTop = y0 + padV
            // Keep the bottom line free for the marks when there are any.
            val reservedBottom = if (lines.marks != null || lines.meta != null) lines.metaHeight + lineGap * 2 else 0f
            val colHeight = cardHeight - padV * 2 - reservedBottom
            val label = spec.orgLabel?.let { wrap(tm, it, StampType.Caption, rightColWidth) }
            val labelHeight = label?.let { it.size.height + lineGap } ?: 0f
            val imagesHeight = (colHeight - labelHeight).coerceAtLeast(0f)
            if (rightImages.isNotEmpty() && imagesHeight > 0f) {
                val slotWidth = (rightColWidth - gap * (rightImages.size - 1)) / rightImages.size
                rightImages.forEachIndexed { i, img ->
                    val fit = fitInside(img, slotWidth, imagesHeight)
                    val slotX = colX + i * (slotWidth + gap) + (slotWidth - fit.width) / 2f
                    drawImageClipped(img, Offset(slotX, colTop + (imagesHeight - fit.height) / 2f), fit, CornerRadius(px(3f)), crop = false)
                }
            }
            label?.let {
                val labelY = if (rightImages.isEmpty()) colTop + (colHeight - it.size.height) / 2f else colTop + imagesHeight + lineGap
                drawText(it, topLeft = Offset(colX + (rightColWidth - it.size.width) / 2f, labelY))
            }
        }
    }

    /** Height of the Bar's text column; every line is single-line so width doesn't matter. */
    private fun barTextHeight(spec: StampSpec, tm: TextMeasurer, lineGap: Float): Float {
        val heights = buildList {
            if (spec.placeName != null) add(tm.measure("Ag", StampType.Title, maxLines = 1).size.height)
            if (spec.addressLine != null) add(tm.measure("Ag", StampType.Body, maxLines = 1).size.height)
            if (spec.coordinatesText != null) add(tm.measure("Ag", StampType.Data, maxLines = 1).size.height)
            if (dateTimeLine(spec) != null) add(tm.measure("Ag", StampType.Body, maxLines = 1).size.height)
            if (spec.noteLine != null) add(tm.measure("Ag", StampType.Note, maxLines = 1).size.height)
            if (spec.importedLine != null) add(tm.measure("Ag", StampType.Body, maxLines = 1).size.height)
            if (spec.chips.isNotEmpty() || marksText(spec) != null) {
                add(maxOf(tm.measure("Ag", StampType.Meta, maxLines = 1).size.height, tm.measure("AG", StampType.Mark, maxLines = 1).size.height))
            }
        }
        if (heights.isEmpty()) return 0f
        return heights.sum() + lineGap * (heights.size - 1)
    }

    private class BarLines(
        val title: TextLayoutResult?,
        val country: TextLayoutResult?,
        val countryIsFlag: Boolean,
        val body: List<TextLayoutResult>,
        val meta: TextLayoutResult?,
        val marks: TextLayoutResult?,
        val metaHeight: Float,
        val height: Float
    )

    /** Measures the Bar's text at [width]: every line wraps, nothing is cut. */
    private fun DrawScope.barLines(spec: StampSpec, tm: TextMeasurer, width: Float, metaRowWidth: Float, lineGap: Float): BarLines {
        val country = spec.countryFlag?.let { tm.measure(it, StampType.Flag, maxLines = 1) }
            ?: spec.countryCode?.let { tm.measure(it, StampType.Country, maxLines = 1) }
        val chipReserve = country?.let { it.size.width + (if (spec.countryFlag != null) 0f else px(3f) * 2) + px(5f) } ?: 0f
        val title = spec.placeName?.let { place ->
            // The chip sits after the last line. Wrap at full width; only if the chip then
            // does not fit after the last line is the title laid out narrower for it.
            val full = wrap(tm, place, StampType.Title, width)
            if (full.getLineRight(full.lineCount - 1) + chipReserve <= width) full
            else wrap(tm, place, StampType.Title, (width - chipReserve).coerceAtLeast(1f))
        }
        val body = listOfNotNull(
            spec.addressLine?.let { wrap(tm, it, StampType.Body, width) },
            spec.coordinatesText?.let { wrap(tm, it, StampType.Data, width) },
            dateTimeLine(spec)?.let { wrap(tm, it, StampType.Body, width) },
            spec.noteLine?.let { wrap(tm, it, StampType.Note, width) },
            spec.importedLine?.let { wrap(tm, it, StampType.Body, width) }
        )
        val marks = marksText(spec)?.let { tm.measure(it, StampType.Mark, maxLines = 1) }
        val markReserve = marks?.let { it.size.width + px(8f) } ?: 0f
        // No-break spaces inside a chip ("±3 m", "ALT 38 m") so lines only break between chips.
        // The dot is glued to the chip before it, so a wrapped line never starts with "·".
        val metaText = spec.chips.joinToString("$NBSP$NBSP·  ") { it.text.replace(' ', NBSP) }.takeIf { it.isNotBlank() }
        val meta = metaText?.let { wrap(tm, it, StampType.Meta, metaRowWidth, firstLineReserve = markReserve) }
        val metaHeight = maxOf(meta?.size?.height?.toFloat() ?: 0f, marks?.size?.height?.toFloat() ?: 0f)
        val heights = listOfNotNull(title?.size?.height?.toFloat()) + body.map { it.size.height.toFloat() } +
            listOfNotNull(metaHeight.takeIf { it > 0f })
        val height = if (heights.isEmpty()) 0f else heights.sum() + lineGap * (heights.size - 1)
        return BarLines(title, country, spec.countryFlag != null, body, meta, marks, metaHeight, height)
    }

    private fun dateTimeLine(spec: StampSpec): String? =
        listOfNotNull(spec.dateTimeText, spec.gmtOffsetText?.replace(' ', NBSP)).joinToString(" ").takeIf { it.isNotBlank() }

    private fun marksText(spec: StampSpec): String? =
        listOfNotNull(if (spec.showSignedMark) tr("SIGNED") else null, if (spec.showBrandMark) "GEOTAG" else null)
            .joinToString("  ·  ").takeIf { it.isNotBlank() }

    // ---- Minimal: a small pill, coordinates and date/time only ----

    private fun drawMinimal(scope: DrawScope, spec: StampSpec, tm: TextMeasurer) = with(scope) {
        val margin = px(8f)
        val padH = px(7f)
        val padV = px(5f)
        val lineGap = px(1.5f)
        val maxW = size.width * 0.7f
        val lines = listOfNotNull(
            spec.coordinatesText?.let { one(tm, it, StampType.Data, maxW) },
            dateTimeLine(spec)?.let { one(tm, it, StampType.Body, maxW) },
            spec.importedLine?.let { wrap(tm, it, StampType.Body, maxW) }
        )
        if (lines.isEmpty()) return@with

        val width = lines.maxOf { it.size.width } + padH * 2
        val height = lines.sumOf { it.size.height } + lineGap * (lines.size - 1) + padV * 2
        val x = when (spec.anchor.column) {
            0 -> margin
            2 -> size.width - margin - width
            else -> (size.width - width) / 2f
        }
        val y = when (spec.anchor.row) {
            0 -> margin
            1 -> (size.height - height) / 2f
            else -> size.height - margin - height
        }
        drawRoundRect(StampColors.Scrim, Offset(x, y), Size(width, height), CornerRadius(px(7f)))
        var ty = y + padV
        lines.forEach { drawText(it, topLeft = Offset(x + padH, ty)); ty += it.size.height + lineGap }
    }

    // ---- Shared helpers ----

    private fun one(tm: TextMeasurer, text: String, style: TextStyle, maxWidth: Float): TextLayoutResult =
        tm.measure(
            text = text,
            style = style,
            overflow = TextOverflow.Ellipsis,
            maxLines = 1,
            softWrap = false,
            constraints = Constraints(maxWidth = maxWidth.roundToInt().coerceAtLeast(1))
        )

    /**
     * Wraps [text] to [maxWidth] with no line limit. [firstLineReserve] keeps room at
     * the end of the first line (for the country chip): the text is first laid out
     * narrower, and if that already wraps, the rest is laid out again at full width.
     */
    private fun wrap(tm: TextMeasurer, text: String, style: TextStyle, maxWidth: Float, firstLineReserve: Float = 0f): TextLayoutResult {
        val full = Constraints(maxWidth = maxWidth.roundToInt().coerceAtLeast(1))
        if (firstLineReserve <= 0f) return tm.measure(text, style, softWrap = true, constraints = full)
        val narrow = tm.measure(text, style, softWrap = true,
            constraints = Constraints(maxWidth = (maxWidth - firstLineReserve).roundToInt().coerceAtLeast(1)))
        if (narrow.lineCount <= 1) return narrow
        // First line ends where the narrow layout broke it; the rest uses the full width.
        val breakAt = narrow.getLineEnd(0, visibleEnd = true)
        val rest = text.substring(breakAt).trimStart()
        return tm.measure(text.substring(0, breakAt).trimEnd() + "\n" + rest, style, softWrap = true, constraints = full)
    }

    private fun fitInside(img: ImageBitmap, maxW: Float, maxH: Float): Size {
        if (img.width <= 0 || img.height <= 0) return Size(0f, 0f)
        val scale = minOf(maxW / img.width, maxH / img.height)
        return Size(img.width * scale, img.height * scale)
    }

    /** Draws [img] into the rect; [crop] = fill and centre-crop, else stretch to the (already aspect-fit) rect. */
    private fun DrawScope.drawImageClipped(img: ImageBitmap, topLeft: Offset, dst: Size, corner: CornerRadius, crop: Boolean) {
        if (dst.width < 1f || dst.height < 1f) return
        var srcOffset = IntOffset.Zero
        var srcSize = IntSize(img.width, img.height)
        if (crop) {
            val dstAspect = dst.width / dst.height
            val imgAspect = img.width.toFloat() / img.height
            srcSize = if (imgAspect > dstAspect) IntSize((img.height * dstAspect).roundToInt(), img.height)
            else IntSize(img.width, (img.width / dstAspect).roundToInt())
            srcOffset = IntOffset((img.width - srcSize.width) / 2, (img.height - srcSize.height) / 2)
        }
        val path = Path().apply { addRoundRect(RoundRect(Rect(topLeft, dst), corner)) }
        clipPath(path) {
            drawImage(
                img, srcOffset = srcOffset, srcSize = srcSize,
                dstOffset = IntOffset(topLeft.x.roundToInt(), topLeft.y.roundToInt()),
                dstSize = IntSize(dst.width.roundToInt().coerceAtLeast(1), dst.height.roundToInt().coerceAtLeast(1))
            )
        }
    }

    /** Where the camera pointed: a cone from the photo's place, and the north mark that makes it readable. The map is always north-up. */
    private fun DrawScope.drawDirection(tm: TextMeasurer, tile: Rect, degrees: Float) {
        if (tile.width < 1f) return
        val radius = tile.width * 0.42f
        val circle = Rect(tile.center, radius)
        // Compose angles start at east; a compass starts at north. shortcut: fixed width, use the lens angle if someone measures from it.
        val cone = Path().apply {
            moveTo(tile.center.x, tile.center.y)
            arcTo(circle, degrees - 90f - CONE_DEGREES / 2, CONE_DEGREES, forceMoveTo = false)
            close()
        }
        drawPath(cone, Brush.radialGradient(listOf(StampColors.Cone, StampColors.ConeEdge), tile.center, radius))
        drawPath(cone, StampColors.ConeLine, style = Stroke(tile.width * 0.008f, join = StrokeJoin.Round))

        val n = tm.measure("N", StampType.North.copy(fontSize = (tile.width * 0.085f).toSp()), softWrap = false, maxLines = 1)
        val arrow = tile.width * 0.055f
        val pad = tile.width * 0.025f
        val w = maxOf(n.size.width.toFloat(), arrow * 1.4f) + pad * 2
        val h = arrow + n.size.height + pad * 2
        val at = Offset(tile.right - w - pad * 1.6f, tile.top + pad * 1.6f)
        drawRoundRect(StampColors.NorthBack, at, Size(w, h), CornerRadius(w * 0.3f))
        val mid = at.x + w / 2
        drawPath(Path().apply {
            moveTo(mid, at.y + pad); lineTo(mid + arrow * 0.6f, at.y + pad + arrow); lineTo(mid - arrow * 0.6f, at.y + pad + arrow); close()
        }, StampColors.Pin)
        drawText(n, topLeft = Offset(mid - n.size.width / 2f, at.y + pad + arrow))
    }

    /** Teardrop pin whose tip sits exactly on the capture point. */
    private fun DrawScope.drawPin(tile: Rect) {
        val (cx, cy) = tile.center
        val r = maxOf(tile.width, tile.height) * 0.055f
        val pin = Path().apply {
            moveTo(cx, cy)
            cubicTo(cx - r * 0.35f, cy - r * 0.9f, cx - r, cy - r * 1.3f, cx - r, cy - r * 2.0f)
            arcTo(Rect(cx - r, cy - r * 3.0f, cx + r, cy - r * 1.0f), 180f, 180f, forceMoveTo = false)
            cubicTo(cx + r, cy - r * 1.3f, cx + r * 0.35f, cy - r * 0.9f, cx, cy)
            close()
        }
        drawOval(StampColors.PinShadow, Offset(cx - r * 0.6f, cy - r * 0.18f), Size(r * 1.2f, r * 0.36f))
        drawPath(pin, StampColors.Pin)
        drawPath(pin, Color.White, style = Stroke(r * 0.16f))
        drawCircle(Color.White, r * 0.38f, Offset(cx, cy - r * 2.0f))
    }

    /** The credit the map licence asks for, sized to the tile so it is always whole. */
    private fun DrawScope.drawMapCredit(tm: TextMeasurer, tile: Rect, corner: CornerRadius) {
        if (tile.width < 1f) return
        val text = tm.measure("© OpenStreetMap", StampType.MapCredit.copy(fontSize = (tile.width * 0.055f).toSp()), softWrap = false, maxLines = 1)
        val pad = tile.width * 0.02f
        val topLeft = Offset(tile.right - text.size.width - pad * 2, tile.bottom - text.size.height - pad)
        clipPath(Path().apply { addRoundRect(RoundRect(tile, corner)) }) {
            drawRect(StampColors.MapCreditBack, Offset(topLeft.x - pad, topLeft.y - pad), Size(tile.right - topLeft.x + pad, tile.bottom - topLeft.y + pad))
            drawText(text, topLeft = topLeft)
        }
    }

    /** [value] is in dp; converts to px using this DrawScope's own (synthetic) density. */
    private fun DrawScope.px(value: Float): Float = value.dp.toPx()

    /** Widest the Bar gets, in reference dp (the frame's short side is 360). */
    private const val MAX_BAR_WIDTH_DP = 560f

    private const val CONE_DEGREES = 60f

    private const val NBSP = ' '

    /** Largest share of the Bar width the map tile may take when the card grows tall. */
    private const val MAX_TILE_SHARE = 0.28f

    /** Largest share of the card the logo/signature column may take. */
    private const val MAX_RIGHT_SHARE = 0.2f
}
