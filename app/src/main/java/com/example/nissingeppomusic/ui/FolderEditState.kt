package com.example.nissingeppomusic.ui

import androidx.compose.runtime.getValue
import androidx.compose.runtime.setValue
import androidx.compose.runtime.mutableStateOf

/**
 * フォルダ編集まわりの状態の集約ホルダー（M394）。
 * フォルダ作成／編集／削除・並び替え・非表示モードのダイアログ状態を1クラスにまとめる。
 */
class FolderEditState {
    var showFolderAppSelectDialog by mutableStateOf(false)
    var showNewFolderDialog by mutableStateOf(false)
    val showDeleteFolderDialogState = mutableStateOf(false)
    val showPlaylistReorderDialogState = mutableStateOf(false)
    val isEditingFolderState = mutableStateOf(false)
    val editingFolderNameInputState = mutableStateOf("")
    val editingSelectedPackagesState = mutableStateOf<Set<String>>(emptySet())
    val isHideModeState = mutableStateOf(false)
    val showPasscodeDialogState = mutableStateOf(false)
    val newFolderNameInputState = mutableStateOf("")
}
