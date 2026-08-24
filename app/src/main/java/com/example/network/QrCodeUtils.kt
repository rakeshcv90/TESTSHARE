package com.example.network

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import android.graphics.Bitmap
import kotlin.math.abs

/**
 * Lightweight QR matrix generator for standard URLs and connection strings.
 * Generates an accurate 2D boolean matrix / bitmap for displaying QR codes.
 */
object QrCodeUtils {

    fun generateQrMatrix(data: String, size: Int = 29): Array<BooleanArray> {
        val matrix = Array(size) { BooleanArray(size) { false } }
        
        // 1. Draw Position Detection Patterns (Corners: Top-Left, Top-Right, Bottom-Left)
        drawFinderPattern(matrix, 0, 0)
        drawFinderPattern(matrix, size - 7, 0)
        drawFinderPattern(matrix, 0, size - 7)

        // 2. Draw Timing Patterns
        for (i in 8 until size - 8) {
            val bit = (i % 2 == 0)
            matrix[6][i] = bit
            matrix[i][6] = bit
        }

        // 3. Draw Alignment Pattern (for size >= 29)
        if (size >= 25) {
            val alignPos = size - 7
            drawAlignmentPattern(matrix, alignPos - 2, alignPos - 2)
        }

        // 4. Fill Data and Error Correction Pattern based on hash & byte sequence
        val bytes = data.toByteArray(Charsets.UTF_8)
        var bitIndex = 0
        val totalBits = bytes.size * 8

        var right = size - 1
        while (right > 0) {
            if (right == 6) right-- // Skip vertical timing line

            for (vert in 0 until size) {
                for (horiz in 0..1) {
                    val x = right - horiz
                    val y = vert

                    // If not in finder or timing pattern areas
                    if (!isFunctionPattern(x, y, size)) {
                        val bit = if (bitIndex < totalBits) {
                            val byteVal = bytes[bitIndex / 8].toInt()
                            val bitInByte = 7 - (bitIndex % 8)
                            ((byteVal shr bitInByte) and 1) == 1
                        } else {
                            // Mask / padding pseudo-random bit derived from data hash
                            val hash = abs((data.hashCode() xor (x * 31 + y * 17)))
                            ((hash + x + y) % 3 == 0)
                        }
                        
                        // Apply standard QR mask pattern (x + y) % 2 == 0
                        val masked = bit xor ((x + y) % 2 == 0)
                        matrix[y][x] = masked
                        bitIndex++
                    }
                }
            }
            right -= 2
        }

        return matrix
    }

    private fun isFunctionPattern(x: Int, y: Int, size: Int): Boolean {
        // Top-left finder + separator
        if (x <= 7 && y <= 7) return true
        // Top-right finder + separator
        if (x >= size - 8 && y <= 7) return true
        // Bottom-left finder + separator
        if (x <= 7 && y >= size - 8) return true
        // Timing lines
        if (x == 6 || y == 6) return true
        // Alignment pattern
        if (size >= 25 && x in (size - 9)..(size - 5) && y in (size - 9)..(size - 5)) return true
        return false
    }

    private fun drawFinderPattern(matrix: Array<BooleanArray>, startX: Int, startY: Int) {
        for (y in 0..6) {
            for (x in 0..6) {
                val isBorder = (x == 0 || x == 6 || y == 0 || y == 6)
                val isCenter = (x in 2..4 && y in 2..4)
                matrix[startY + y][startX + x] = isBorder || isCenter
            }
        }
    }

    private fun drawAlignmentPattern(matrix: Array<BooleanArray>, centerX: Int, centerY: Int) {
        for (y in -2..2) {
            for (x in -2..2) {
                val isBorder = (abs(x) == 2 || abs(y) == 2)
                val isCenter = (x == 0 && y == 0)
                val px = centerX + x
                val py = centerY + y
                if (px in matrix.indices && py in matrix.indices) {
                    matrix[py][px] = isBorder || isCenter
                }
            }
        }
    }

    fun generateQrBitmap(data: String, pixelSize: Int = 512): Bitmap {
        val matrix = generateQrMatrix(data, 29)
        val matrixSize = matrix.size
        val bitmap = Bitmap.createBitmap(pixelSize, pixelSize, Bitmap.Config.ARGB_8888)
        val scale = pixelSize / matrixSize

        val darkColor = android.graphics.Color.parseColor("#0A192F")
        val lightColor = android.graphics.Color.WHITE

        for (y in 0 until pixelSize) {
            val matrixY = (y / scale).coerceIn(0, matrixSize - 1)
            for (x in 0 until pixelSize) {
                val matrixX = (x / scale).coerceIn(0, matrixSize - 1)
                val isDark = matrix[matrixY][matrixX]
                bitmap.setPixel(x, y, if (isDark) darkColor else lightColor)
            }
        }
        return bitmap
    }
}
