package com.github.chsssssss.eonje.domain.model

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class FolderVisualsTest {

    @Test
    fun `아직 안 쓴 색을 먼저 고른다`() {
        val palette = FolderVisuals.colorPalette
        assertEquals(palette[0], FolderVisuals.nextColor(emptyList()))
        assertEquals(palette[1], FolderVisuals.nextColor(listOf(palette[0], palette[2])))
    }

    @Test
    fun `색을 다 썼어도 팔레트 안에서 고른다`() {
        val palette = FolderVisuals.colorPalette
        assertTrue(FolderVisuals.nextColor(palette + palette[0]) in palette)
    }
}
