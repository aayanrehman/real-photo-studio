package com.aayanrehman.realphotostudio.camera

import java.nio.ByteBuffer
import org.junit.Assert.assertEquals
import org.junit.Test

class LumaTest {
    @Test fun readsUnsignedBytesAndSkipsRowPadding() {
        // 2 x 2 pixels with a row stride of 4. The value 0 is padding.
        val buffer = ByteBuffer.wrap(byteArrayOf(-1, -1, 0, 0, -1, -1, 0, 0))
        assertEquals(255f, meanLuma(buffer, 2, 2, 4, Region.FULL))
    }

    /** Puts one bright pixel in the upright image, then finds it in the rotated buffer. */
    @Test fun mapsTheUprightRegionToTheBuffer() {
        val topLeft = Region(0f, 0f, 0.25f, 0.25f)
        assertEquals(Region(0f, 0f, 0.25f, 0.25f), topLeft.toBuffer(0))
        // A clockwise turn of 90 degrees moves the bottom-left of the buffer to the top-left.
        assertEquals(Region(0f, 0.75f, 0.25f, 1f), topLeft.toBuffer(90))
        assertEquals(Region(0.75f, 0.75f, 1f, 1f), topLeft.toBuffer(180))
        // A clockwise turn of 270 degrees moves the top-right of the buffer to the top-left.
        assertEquals(Region(0.75f, 0f, 1f, 0.25f), topLeft.toBuffer(270))
    }
}
