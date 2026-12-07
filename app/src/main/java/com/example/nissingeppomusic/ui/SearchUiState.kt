package com.example.nissingeppomusic.ui

import androidx.compose.runtime.getValue
import androidx.compose.runtime.setValue
import androidx.compose.runtime.mutableStateOf

/**
 * 検索まわりの状態の集約ホルダー（M394）。
 */
class SearchUiState {
    val searchDestJumpKeyState = mutableStateOf(0)
    val searchQueryState = mutableStateOf("")
    val searchPanelOpenState = mutableStateOf(false)
    val isSearchActiveState = mutableStateOf(false)
}
