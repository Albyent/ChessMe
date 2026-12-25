package com.chessme.core.database

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

private val Context.chessMeDataStore: DataStore<Preferences> by preferencesDataStore(name = "chessme_prefs")

class UserPreferencesRepository(private val context: Context) {

    private object Keys {
        val APP_THEME = stringPreferencesKey("app_theme")
        val DUOTONE_SWATCH = stringPreferencesKey("duotone_swatch")
        val BOARD_PALETTE = stringPreferencesKey("board_palette")
        val PIECE_SET = stringPreferencesKey("piece_set")
        val SOUND_PACK = stringPreferencesKey("sound_pack")
        val SYNC_BOARD = booleanPreferencesKey("sync_board")
        val HATCHED_SQUARES = booleanPreferencesKey("hatched_squares")
        val COORDINATES = stringPreferencesKey("coordinates")
        val PIECE_ICON_NOTATION = booleanPreferencesKey("piece_icon_notation")
        val MOVE_CONFIRM = booleanPreferencesKey("move_confirm")
        val SOUND = booleanPreferencesKey("sound")
        val HAPTICS = booleanPreferencesKey("haptics")
        val TTS = booleanPreferencesKey("tts")
        val PROFILE_NAME = stringPreferencesKey("profile_name")
    }

    val preferences: Flow<AppPreferences> = context.chessMeDataStore.data.map { p ->
        AppPreferences(
            appTheme = p[Keys.APP_THEME]?.let { runCatching { AppThemeId.valueOf(it) }.getOrNull() } ?: AppThemeId.PAPER_SAGE,
            duotoneSwatch = p[Keys.DUOTONE_SWATCH]?.let { runCatching { DuotoneSwatch.valueOf(it) }.getOrNull() } ?: DuotoneSwatch.ROSE,
            boardPalette = p[Keys.BOARD_PALETTE]?.let { runCatching { BoardPaletteId.valueOf(it) }.getOrNull() } ?: BoardPaletteId.SAGE,
            pieceSet = p[Keys.PIECE_SET]?.let { runCatching { PieceSetId.valueOf(it) }.getOrNull() } ?: PieceSetId.CBURNETT,
            soundPack = p[Keys.SOUND_PACK]?.let { runCatching { SoundPackId.valueOf(it) }.getOrNull() } ?: SoundPackId.CLASSIC_WOOD,
            syncBoardWithTheme = p[Keys.SYNC_BOARD] ?: true,
            hatchedDarkSquares = p[Keys.HATCHED_SQUARES] ?: false,
            coordinatesMode = p[Keys.COORDINATES]?.let { runCatching { CoordinatesMode.valueOf(it) }.getOrNull() } ?: CoordinatesMode.INSIDE,
            pieceIconNotation = p[Keys.PIECE_ICON_NOTATION] ?: false,
            moveConfirmation = p[Keys.MOVE_CONFIRM] ?: false,
            soundEnabled = p[Keys.SOUND] ?: true,
            hapticsEnabled = p[Keys.HAPTICS] ?: true,
            ttsEnabled = p[Keys.TTS] ?: true,
            profileName = p[Keys.PROFILE_NAME] ?: "Alex"
        )
    }

    suspend fun update(transform: (AppPreferences) -> AppPreferences) {
        context.chessMeDataStore.edit { mutable ->
            val current = AppPreferences(
                appTheme = mutable[Keys.APP_THEME]?.let { runCatching { AppThemeId.valueOf(it) }.getOrNull() } ?: AppThemeId.PAPER_SAGE,
                duotoneSwatch = mutable[Keys.DUOTONE_SWATCH]?.let { runCatching { DuotoneSwatch.valueOf(it) }.getOrNull() } ?: DuotoneSwatch.ROSE,
                boardPalette = mutable[Keys.BOARD_PALETTE]?.let { runCatching { BoardPaletteId.valueOf(it) }.getOrNull() } ?: BoardPaletteId.SAGE,
                pieceSet = mutable[Keys.PIECE_SET]?.let { runCatching { PieceSetId.valueOf(it) }.getOrNull() } ?: PieceSetId.CBURNETT,
                soundPack = mutable[Keys.SOUND_PACK]?.let { runCatching { SoundPackId.valueOf(it) }.getOrNull() } ?: SoundPackId.CLASSIC_WOOD,
                syncBoardWithTheme = mutable[Keys.SYNC_BOARD] ?: true,
                hatchedDarkSquares = mutable[Keys.HATCHED_SQUARES] ?: false,
                coordinatesMode = mutable[Keys.COORDINATES]?.let { runCatching { CoordinatesMode.valueOf(it) }.getOrNull() } ?: CoordinatesMode.INSIDE,
                pieceIconNotation = mutable[Keys.PIECE_ICON_NOTATION] ?: false,
                moveConfirmation = mutable[Keys.MOVE_CONFIRM] ?: false,
                soundEnabled = mutable[Keys.SOUND] ?: true,
                hapticsEnabled = mutable[Keys.HAPTICS] ?: true,
                ttsEnabled = mutable[Keys.TTS] ?: true,
                profileName = mutable[Keys.PROFILE_NAME] ?: "Alex"
            )
            val next = transform(current)
            mutable[Keys.APP_THEME] = next.appTheme.name
            mutable[Keys.DUOTONE_SWATCH] = next.duotoneSwatch.name
            mutable[Keys.BOARD_PALETTE] = next.boardPalette.name
            mutable[Keys.PIECE_SET] = next.pieceSet.name
            mutable[Keys.SOUND_PACK] = next.soundPack.name
            mutable[Keys.SYNC_BOARD] = next.syncBoardWithTheme
            mutable[Keys.HATCHED_SQUARES] = next.hatchedDarkSquares
            mutable[Keys.COORDINATES] = next.coordinatesMode.name
            mutable[Keys.PIECE_ICON_NOTATION] = next.pieceIconNotation
            mutable[Keys.MOVE_CONFIRM] = next.moveConfirmation
            mutable[Keys.SOUND] = next.soundEnabled
            mutable[Keys.HAPTICS] = next.hapticsEnabled
            mutable[Keys.TTS] = next.ttsEnabled
            mutable[Keys.PROFILE_NAME] = next.profileName
        }
    }
}
