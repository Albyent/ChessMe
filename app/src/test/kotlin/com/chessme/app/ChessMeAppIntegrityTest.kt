package com.chessme.app

import com.chessme.core.database.AppPreferences
import com.chessme.core.database.AppThemeId
import com.chessme.core.database.BoardPaletteId
import com.chessme.core.database.DuotoneSwatch
import com.chessme.core.database.PieceSetId
import com.chessme.core.database.SoundPackId
import com.chessme.core.engine.BotCatalog
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class ChessMeAppIntegrityTest {
    @Test
    fun catalogsCoverAllDesignRequirements() {
        assertEquals("Should have 6 full-app themes", 6, AppThemeId.entries.size)
        assertEquals("Should have 4 Pop Duotone swatches", 4, DuotoneSwatch.entries.size)
        assertEquals("Should have 8 mix-and-match board palettes", 8, BoardPaletteId.entries.size)
        assertEquals("Should have 5 distinct piece sets", 5, PieceSetId.entries.size)
        assertEquals("Should have 4 acoustic sound packs", 4, SoundPackId.entries.size)
        assertEquals(SoundPackId.CLASSIC_WOOD, AppPreferences().soundPack)
        assertEquals("Should have 16 calibrated bots", 16, BotCatalog.bots.size)
        assertTrue(BotCatalog.bots.minOf { it.elo } <= 300)
        assertTrue(BotCatalog.bots.maxOf { it.elo } >= 3000)
    }

    @Test
    fun themeBoardSyncFollowsPopDuotoneSwatches() {
        val rosePrefs = AppPreferences(
            appTheme = AppThemeId.POP_DUOTONE,
            duotoneSwatch = DuotoneSwatch.ROSE,
            syncBoardWithTheme = true
        )
        assertEquals(BoardPaletteId.ROSE, rosePrefs.effectiveBoardPalette())

        val customPrefs = rosePrefs.copy(syncBoardWithTheme = false, boardPalette = BoardPaletteId.WALNUT)
        assertEquals(BoardPaletteId.WALNUT, customPrefs.effectiveBoardPalette())
    }
}
