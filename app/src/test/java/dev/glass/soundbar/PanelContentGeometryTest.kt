package dev.glass.soundbar

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class PanelContentGeometryTest {
    @Test fun unmeasuredCallRowDoesNotHideUsableMediaRowGeometry() {
        val call = PanelContentGeometry.rowWidths(-1, 0, -1, 0)
        val media = PanelContentGeometry.rowWidths(-1, 192, -1, 156)
        assertNull(call)
        assertEquals(PanelContentGeometry.RowWidths(192, 156), listOfNotNull(call, media).firstOrNull())
    }

    @Test fun explicitNativeWidthsDoNotRequireAPreviousCallLayout() {
        assertEquals(PanelContentGeometry.RowWidths(192, 156), PanelContentGeometry.rowWidths(192, 0, 156, 0))
        assertNull(PanelContentGeometry.rowWidths(0, 0, 156, 156))
        assertNull(PanelContentGeometry.rowWidths(192, 192, 0, 0))
        assertNull(PanelContentGeometry.rowWidths(120, 120, 156, 156))
    }

    @Test fun landscapeTopClampHasAStableLayoutTarget() {
        assertEquals(0, PanelContentGeometry.topMargin(18, 28f, 0))
        assertEquals(0, PanelContentGeometry.topMargin(32, 28f, 12))
    }

    @Test fun topMarginAccountsForTheWindowParentOffset() {
        assertEquals(72, PanelContentGeometry.topMargin(120, 24f, 24))
        assertEquals(0, PanelContentGeometry.topMargin(40, 24f, 24))
    }

    @Test fun hiddenLabelsExcludeAsymmetricNativeFrameInsets() {
        val rowHeight = PanelContentGeometry.compactHeight(784, 112, 0)
        val capsuleHeight = rowHeight - 14 - 28
        val panelHeight = PanelContentGeometry.symmetricHeight(capsuleHeight, 28f)
        assertEquals(630, capsuleHeight)
        assertEquals(686, panelHeight)
        assertEquals(28, panelHeight - 28 - capsuleHeight)
    }

    @Test fun finalHeightUsesVisibleMaterialBoundsRatherThanFrameHeight() {
        // A ROM material inset shortens the visible capsule beyond frame padding.
        val visibleCapsuleHeight = 618
        val panelHeight = PanelContentGeometry.symmetricHeight(visibleCapsuleHeight, 24f)
        assertEquals(666, panelHeight)
        assertEquals(24, panelHeight - 24 - visibleCapsuleHeight)
    }

    @Test fun compactTextPreservesSliderHeight() {
        assertEquals(734, PanelContentGeometry.compactHeight(784, 112, 62))
        assertEquals(672, PanelContentGeometry.compactHeight(784, 112, 62) - 62)
    }

    @Test fun hiddenTextReclaimsEntireReservedArea() {
        assertEquals(672, PanelContentGeometry.compactHeight(784, 112, 0))
    }

    @Test fun fallbackCollapsedCapsuleMatchesRightAndLeftGeometry() {
        // Right side portrait & landscape: right = recyclerLeft + recyclerWidth - edgePadding - sideInset
        val rightPortrait = PanelContentGeometry.fallbackCollapsedCapsule(
            recyclerLeft = 0,
            recyclerTop = 420,
            recyclerWidth = 1272,
            recyclerHeight = 784,
            edgePadding = 48,
            rowWidth = 192,
            sliderWidth = 156,
            topInset = 14,
            bottomInset = 28,
            labelReserve = 112,
            leftSide = false,
        )
        assertEquals(PanelContentGeometry.Bounds(1050, 434, 1206, 1064), rightPortrait)

        val rightLandscape = PanelContentGeometry.fallbackCollapsedCapsule(
            recyclerLeft = 100,
            recyclerTop = 200,
            recyclerWidth = 2600,
            recyclerHeight = 600,
            edgePadding = 72,
            rowWidth = 192,
            sliderWidth = 156,
            topInset = 10,
            bottomInset = 20,
            labelReserve = 96,
            leftSide = false,
        )
        assertEquals(PanelContentGeometry.Bounds(2454, 210, 2610, 684), rightLandscape)

        // Left side portrait & landscape: left = recyclerLeft + edgePadding + sideInset
        val leftPortrait = PanelContentGeometry.fallbackCollapsedCapsule(
            recyclerLeft = 0,
            recyclerTop = 420,
            recyclerWidth = 1272,
            recyclerHeight = 784,
            edgePadding = 48,
            rowWidth = 192,
            sliderWidth = 156,
            topInset = 14,
            bottomInset = 28,
            labelReserve = 112,
            leftSide = true,
        )
        assertEquals(PanelContentGeometry.Bounds(66, 434, 222, 1064), leftPortrait)

        val leftLandscape = PanelContentGeometry.fallbackCollapsedCapsule(
            recyclerLeft = 100,
            recyclerTop = 200,
            recyclerWidth = 2600,
            recyclerHeight = 600,
            edgePadding = 72,
            rowWidth = 192,
            sliderWidth = 156,
            topInset = 10,
            bottomInset = 20,
            labelReserve = 96,
            leftSide = true,
        )
        assertEquals(PanelContentGeometry.Bounds(190, 210, 346, 684), leftLandscape)
    }

    @Test fun fallbackCollapsedCapsuleRejectsInvalidDimensions() {
        assertNull(PanelContentGeometry.fallbackCollapsedCapsule(0, 0, 0, 784, 48, 192, 156, 14, 28, 112, false))
        assertNull(PanelContentGeometry.fallbackCollapsedCapsule(0, 0, 1272, 0, 48, 192, 156, 14, 28, 112, false))
        assertNull(PanelContentGeometry.fallbackCollapsedCapsule(0, 0, 1272, 784, 48, 0, 156, 14, 28, 112, false))
        assertNull(PanelContentGeometry.fallbackCollapsedCapsule(0, 0, 1272, 784, 48, 192, 0, 14, 28, 112, false))
        assertNull(PanelContentGeometry.fallbackCollapsedCapsule(0, 0, 1272, 784, 48, 120, 156, 14, 28, 112, false))
    }
}
