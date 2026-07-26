package com.example.printer

import android.graphics.Bitmap
import android.graphics.Color
import com.google.zxing.BarcodeFormat
import com.google.zxing.MultiFormatWriter
import com.google.zxing.qrcode.QRCodeWriter
import java.io.ByteArrayOutputStream

enum class Alignment {
    LEFT, CENTER, RIGHT
}

enum class FontType {
    FONT_A, FONT_B
}

enum class TextStyle {
    NORMAL, BOLD, UNDERLINE, DOUBLE_WIDTH, DOUBLE_HEIGHT, LARGE, REVERSE
}

class EscPosBuilder(private val charsPerLine: Int = 32) {

    private val outputStream = ByteArrayOutputStream()

    init {
        reset()
    }

    fun reset(): EscPosBuilder {
        outputStream.write(byteArrayOf(0x1B, 0x40)) // ESC @
        return this
    }

    fun setAlignment(alignment: Alignment): EscPosBuilder {
        val cmd = when (alignment) {
            Alignment.LEFT -> byteArrayOf(0x1B, 0x61, 0x00)
            Alignment.CENTER -> byteArrayOf(0x1B, 0x61, 0x01)
            Alignment.RIGHT -> byteArrayOf(0x1B, 0x61, 0x02)
        }
        outputStream.write(cmd)
        return this
    }

    /**
     * Font Selection: Font A (ESC M 0) or Font B (ESC M 1)
     */
    fun setFont(font: FontType): EscPosBuilder {
        val cmd = byteArrayOf(0x1B, 0x4D, if (font == FontType.FONT_A) 0x00 else 0x01)
        outputStream.write(cmd)
        return this
    }

    /**
     * Line Spacing: Default 1/6" (ESC 2) or Custom Dots (ESC 3 n)
     */
    fun setLineSpacing(dots: Int? = null): EscPosBuilder {
        if (dots == null) {
            outputStream.write(byteArrayOf(0x1B, 0x32)) // ESC 2 (Default 1/6 inch)
        } else {
            outputStream.write(byteArrayOf(0x1B, 0x33, dots.coerceIn(0, 255).toByte())) // ESC 3 n
        }
        return this
    }

    /**
     * Right-side Character Spacing (ESC SP n)
     */
    fun setCharacterSpacing(dots: Int): EscPosBuilder {
        outputStream.write(byteArrayOf(0x1B, 0x20, dots.coerceIn(0, 255).toByte()))
        return this
    }

    /**
     * Sound Beep Buzzer (ESC B n t) & BEL (0x07)
     */
    fun beep(times: Int = 1, duration: Int = 2): EscPosBuilder {
        val t = times.coerceIn(1, 9).toByte()
        val d = duration.coerceIn(1, 9).toByte()
        outputStream.write(byteArrayOf(0x1B, 0x42, t, d)) // ESC B n t
        outputStream.write(byteArrayOf(0x07))             // BEL
        return this
    }

    fun setStyle(
        bold: Boolean = false,
        underline: Boolean = false,
        doubleWidth: Boolean = false,
        doubleHeight: Boolean = false,
        large: Boolean = false,
        reverse: Boolean = false
    ): EscPosBuilder {
        // Bold
        outputStream.write(byteArrayOf(0x1B, 0x45, if (bold) 0x01 else 0x00))
        // Underline
        outputStream.write(byteArrayOf(0x1B, 0x2D, if (underline) 0x01 else 0x00))
        // Reverse
        outputStream.write(byteArrayOf(0x1D, 0x42, if (reverse) 0x01 else 0x00))

        // Text size mode (GS ! n)
        var mode = 0x00
        if (large || (doubleWidth && doubleHeight)) {
            mode = 0x11 // 2x Width, 2x Height
        } else {
            if (doubleWidth) mode = mode or 0x10
            if (doubleHeight) mode = mode or 0x01
        }
        outputStream.write(byteArrayOf(0x1D, 0x21, mode.toByte()))
        return this
    }

    fun printText(text: String, lineFeed: Boolean = true): EscPosBuilder {
        try {
            outputStream.write(text.toByteArray(charset("GBK")))
        } catch (_: Exception) {
            outputStream.write(text.toByteArray(Charsets.UTF_8))
        }
        if (lineFeed) {
            outputStream.write(byteArrayOf(0x0A))
        }
        return this
    }

    fun printTextFormatted(
        text: String,
        alignment: Alignment = Alignment.LEFT,
        bold: Boolean = false,
        underline: Boolean = false,
        doubleWidth: Boolean = false,
        doubleHeight: Boolean = false,
        reverse: Boolean = false
    ): EscPosBuilder {
        setAlignment(alignment)
        setStyle(bold = bold, underline = underline, doubleWidth = doubleWidth, doubleHeight = doubleHeight, reverse = reverse)
        printText(text, lineFeed = true)
        setStyle() // reset style
        setAlignment(Alignment.LEFT)
        return this
    }

    fun printLineDivider(char: Char = '-'): EscPosBuilder {
        val divider = char.toString().repeat(charsPerLine)
        return printText(divider, lineFeed = true)
    }

    fun printDoubleLineDivider(): EscPosBuilder {
        return printLineDivider('=')
    }

    fun printRow(left: String, right: String): EscPosBuilder {
        val spaceNeeded = charsPerLine - left.length - right.length
        val formatted = if (spaceNeeded > 0) {
            left + " ".repeat(spaceNeeded) + right
        } else {
            val truncatedLeft = if (left.length > charsPerLine - right.length - 1) {
                left.substring(0, (charsPerLine - right.length - 1).coerceAtLeast(0))
            } else left
            val spaces = (charsPerLine - truncatedLeft.length - right.length).coerceAtLeast(1)
            truncatedLeft + " ".repeat(spaces) + right
        }
        return printText(formatted, lineFeed = true)
    }

    fun print3ColumnRow(col1: String, col2: String, col3: String): EscPosBuilder {
        // e.g. "Item Name     2x   $10.00"
        val col3Width = 10
        val col2Width = 6
        val col1Width = (charsPerLine - col2Width - col3Width).coerceAtLeast(8)

        val c1 = if (col1.length > col1Width) col1.substring(0, col1Width) else col1.padEnd(col1Width)
        val c2 = col2.padStart(col2Width)
        val c3 = col3.padStart(col3Width)

        return printText(c1 + c2 + c3, lineFeed = true)
    }

    /**
     * Feed Paper by line count (ESC d n) or single LF
     */
    fun feedLines(count: Int = 1): EscPosBuilder {
        if (count == 1) {
            outputStream.write(byteArrayOf(0x0A))
        } else if (count > 1) {
            outputStream.write(byteArrayOf(0x1B, 0x64, count.coerceIn(1, 255).toByte())) // ESC d n
        }
        return this
    }

    /**
     * Feed Paper by dot motion units (ESC J n)
     */
    fun feedPaperDots(dots: Int): EscPosBuilder {
        outputStream.write(byteArrayOf(0x1B, 0x4A, dots.coerceIn(0, 255).toByte())) // ESC J n
        return this
    }

    /**
     * Cut Paper: Full Cut (GS V 0) or Partial Cut (GS V 1)
     */
    fun autoCut(partial: Boolean = false): EscPosBuilder {
        feedLines(3)
        if (partial) {
            outputStream.write(byteArrayOf(0x1D, 0x56, 0x01)) // GS V 1 (Partial Cut)
        } else {
            outputStream.write(byteArrayOf(0x1D, 0x56, 0x00)) // GS V 0 (Full Cut)
        }
        return this
    }

    /**
     * Open Cash Drawer Pulse (ESC p m t1 t2)
     */
    fun openCashDrawer(pin: Int = 0): EscPosBuilder {
        val m = if (pin == 1) 0x01.toByte() else 0x00.toByte()
        outputStream.write(byteArrayOf(0x1B, 0x70, m, 0x19, 0xFA.toByte())) // ESC p m 25 250
        return this
    }

    fun printImage(bitmap: Bitmap, targetWidth: Int = if (charsPerLine >= 42) 576 else 384): EscPosBuilder {
        val monochromeBitmap = convertToMonochrome(bitmap, targetWidth)
        val rasterBytes = bitmapToEscPosRaster(monochromeBitmap)
        outputStream.write(rasterBytes)
        feedLines(1)
        return this
    }

    fun printQrCode(content: String, sizePx: Int = 240): EscPosBuilder {
        try {
            val writer = QRCodeWriter()
            val bitMatrix = writer.encode(content, BarcodeFormat.QR_CODE, sizePx, sizePx)
            val bitmap = Bitmap.createBitmap(sizePx, sizePx, Bitmap.Config.ARGB_8888)
            for (x in 0 until sizePx) {
                for (y in 0 until sizePx) {
                    bitmap.setPixel(x, y, if (bitMatrix.get(x, y)) Color.BLACK else Color.WHITE)
                }
            }
            setAlignment(Alignment.CENTER)
            printImage(bitmap, sizePx)
            setAlignment(Alignment.LEFT)
        } catch (_: Exception) {
            printTextFormatted("QR Code: $content", alignment = Alignment.CENTER, bold = true)
        }
        return this
    }

    fun printBarcode(content: String, type: String = "CODE128", widthPx: Int = 360, heightPx: Int = 90): EscPosBuilder {
        try {
            val format = when (type.uppercase()) {
                "EAN13", "EAN_13" -> BarcodeFormat.EAN_13
                "UPC", "UPC_A" -> BarcodeFormat.UPC_A
                else -> BarcodeFormat.CODE_128
            }
            val writer = MultiFormatWriter()
            val bitMatrix = writer.encode(content, format, widthPx, heightPx)
            val bitmap = Bitmap.createBitmap(widthPx, heightPx, Bitmap.Config.ARGB_8888)
            for (x in 0 until widthPx) {
                for (y in 0 until heightPx) {
                    bitmap.setPixel(x, y, if (bitMatrix.get(x, y)) Color.BLACK else Color.WHITE)
                }
            }
            setAlignment(Alignment.CENTER)
            printImage(bitmap, widthPx)
            printTextFormatted(content, alignment = Alignment.CENTER, bold = true)
            setAlignment(Alignment.LEFT)
        } catch (_: Exception) {
            printTextFormatted("[$type Barcode: $content]", alignment = Alignment.CENTER, bold = true)
        }
        return this
    }

    fun build(): ByteArray {
        return outputStream.toByteArray()
    }

    companion object {
        fun convertToMonochrome(original: Bitmap, targetWidth: Int): Bitmap {
            val aspect = original.height.toFloat() / original.width.toFloat()
            val targetHeight = (targetWidth * aspect).toInt().coerceAtLeast(1)
            val scaled = Bitmap.createScaledBitmap(original, targetWidth, targetHeight, true)

            val mono = Bitmap.createBitmap(targetWidth, targetHeight, Bitmap.Config.ARGB_8888)
            for (x in 0 until targetWidth) {
                for (y in 0 until targetHeight) {
                    val px = scaled.getPixel(x, y)
                    val r = (px shr 16) and 0xFF
                    val g = (px shr 8) and 0xFF
                    val b = px and 0xFF
                    val luminance = (0.299 * r + 0.587 * g + 0.114 * b)
                    mono.setPixel(x, y, if (luminance < 128) Color.BLACK else Color.WHITE)
                }
            }
            return mono
        }

        fun bitmapToEscPosRaster(bitmap: Bitmap): ByteArray {
            val width = bitmap.width
            val height = bitmap.height
            val widthBytes = (width + 7) / 8

            val stream = ByteArrayOutputStream()
            // GS v 0 mode widthL widthH heightL heightH
            val header = byteArrayOf(
                0x1D, 0x76, 0x30, 0x00,
                (widthBytes and 0xFF).toByte(),
                ((widthBytes shr 8) and 0xFF).toByte(),
                (height and 0xFF).toByte(),
                ((height shr 8) and 0xFF).toByte()
            )
            stream.write(header)

            for (y in 0 until height) {
                for (xByte in 0 until widthBytes) {
                    var byteVal = 0
                    for (b in 0 until 8) {
                        val x = xByte * 8 + b
                        if (x < width) {
                            val pixel = bitmap.getPixel(x, y)
                            if (pixel == Color.BLACK) {
                                byteVal = byteVal or (1 shl (7 - b))
                            }
                        }
                    }
                    stream.write(byteVal)
                }
            }
            return stream.toByteArray()
        }
    }
}
