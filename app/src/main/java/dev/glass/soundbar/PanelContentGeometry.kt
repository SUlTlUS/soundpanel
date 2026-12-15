package dev.glass.soundbar

import kotlin.math.roundToInt

/** Remove only the reserved label area; leave the native slider area unchanged. */
internal object PanelContentGeometry {
    data class RowWidths(val row: Int, val slider: Int)
    data class Bounds(val left: Int, val top: Int, val right: Int, val bottom: Int)

    fun rowWidths(rowLayout: Int, rowMeasured: Int, sliderLayout: Int, sliderMeasured: Int): RowWidths? {
        val row = rowLayout.takeIf { it > 0 } ?: rowMeasured.takeIf { it > 0 } ?: return null
        val slider = sliderLayout.takeIf { it > 0 } ?: sliderMeasured.takeIf { it > 0 } ?: return null
        return if (row >= slider) RowWidths(row, slider) else null
    }

    fun fallbackCollapsedCapsule(
        recyclerLeft: Int,
        recyclerTop: Int,
        recyclerWidth: Int,
        recyclerHeight: Int,
        edgePadding: Int,
        rowWidth: Int,
        sliderWidth: Int,
        topInset: Int,
        bottomInset: Int,
        labelReserve: Int,
        leftSide: Boolean,
    ): Bounds? {
        if (recyclerWidth <= 0 || recyclerHeight <= 0 || rowWidth <= 0 || sliderWidth <= 0 || sliderWidth > rowWidth) {
            return null
        }
        val sideInset = (rowWidth - sliderWidth) / 2
        val left: Int
        val right: Int
        if (leftSide) {
            left = recyclerLeft + edgePadding + sideInset
            right = left + sliderWidth
        } else {
            right = recyclerLeft + recyclerWidth - edgePadding - sideInset
            left = right - sliderWidth
        }
        val top = recyclerTop + topInset
        val bottom = (recyclerTop + recyclerHeight - labelReserve - bottomInset).coerceAtLeast(top + 1)
        return Bounds(left, top, right, bottom)
    }

    fun topMargin(capsuleTop: Int, padding: Float, parentTop: Int): Int =
        (capsuleTop - padding - parentTop).toInt().coerceAtLeast(0)

    fun symmetricHeight(capsuleHeight: Int, padding: Float): Int =
        (capsuleHeight + padding * 2f).roundToInt()

    fun compactHeight(nativeHeight: Int, nativeLabelHeight: Int, visibleLabelHeight: Int): Int =
        nativeHeight - nativeLabelHeight.coerceIn(0, nativeHeight) + visibleLabelHeight.coerceAtLeast(0)
}
