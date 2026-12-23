package com.example.nissingeppomusic.data

import android.content.Context
import android.content.SharedPreferences
import org.json.JSONArray
import org.json.JSONObject

/** 背景画像の切り取り範囲（曲ごと）。fitWhole=true は横向き全体表示（切り抜かず fit） */
data class BgCrop(val focusX: Float, val focusY: Float, val zoom: Float, val fitWhole: Boolean = false)

class AppPreferenceManager(private val context: Context) {
    private val prefs: SharedPreferences = context.getSharedPreferences("nisshin_geppo_prefs", Context.MODE_PRIVATE)

    // ---------------- ユーザーデータのDB集約（M401） ----------------
    // 再生数・最終再生・歌詞補正・お気に入り・非表示・検索エイリアスは、ローカル曲分を
    // ライブラリDB（tracks の列）へ寄せた。外部再生分（曲と一致しないキー）は従来どおり設定側に残る。
    // getter は両方を合成して返し、setter は曲が引ければDBへ書く。

    private val libraryDb: LibraryDatabase? by lazy {
        try {
            LibraryDatabase(context)
        } catch (e: Exception) {
            null
        }
    }

    private fun dbTrackIdByUri(uri: String): Long? = try {
        libraryDb?.findTrackIdByUri(uri)
    } catch (e: Exception) {
        null
    }

    private fun dbTrackIdByPath(path: String): Long? = try {
        libraryDb?.findTrackIdByPath(path)
    } catch (e: Exception) {
        null
    }

    /** プレイリスト（フォルダ）がDBへ移行済みかどうか（M402） */
    private fun playlistsImported(): Boolean = try {
        libraryDb?.getMetaValue("playlists_v1") == "1"
    } catch (e: Exception) {
        false
    }

    /**
     * 設定側のプレイリスト（フォルダ・親子関係・アイコン）をDBへ移す（初回だけ。M402）。
     * MusicRepository がライブラリを読み込む時に呼ばれる。設定側のJSONは安全網として残すが、
     * 移行後は読み書きともDBが正になる。
     */
    fun importPlaylistsToDb() {
        val db = libraryDb ?: return
        try {
            if (db.getMetaValue("playlists_v1") == "1") return
            val folders = parseFoldersJson(prefs.getString("folders_map_json", "{}") ?: "{}")
            val parents = parseStringMapJson(prefs.getString("folder_parents_json", "{}") ?: "{}")
            val icons = parseStringMapJson(prefs.getString("folder_icons_json", "{}") ?: "{}")
            val rows = folders.map { (id, pair) ->
                LibraryDatabase.PlaylistRow(
                    id = id,
                    name = pair.first,
                    parentId = parents[id] ?: "",
                    icon = icons[id] ?: "",
                    trackUris = pair.second
                )
            }
            db.savePlaylists(rows)
            db.setMetaValue("playlists_v1", "1")
        } catch (e: Exception) {
            // 移行に失敗しても従来データは設定側に残っているので、次回また試す
        }
    }

    /** folders_map_json の素のパース */
    private fun parseFoldersJson(jsonStr: String): Map<String, Pair<String, List<String>>> {
        val map = mutableMapOf<String, Pair<String, List<String>>>()
        try {
            val jsonObj = JSONObject(jsonStr)
            jsonObj.keys().forEach { folderId ->
                val obj = jsonObj.getJSONObject(folderId)
                val name = obj.getString("name")
                val pkgArray = obj.getJSONArray("packages")
                val pkgs = mutableListOf<String>()
                for (i in 0 until pkgArray.length()) {
                    pkgs.add(pkgArray.getString(i))
                }
                map[folderId] = Pair(name, pkgs)
            }
        } catch (_: Exception) {}
        return map
    }

    /** {キー: 文字列} 形式JSONの素のパース（親子関係・アイコン用） */
    private fun parseStringMapJson(jsonStr: String): Map<String, String> {
        val map = mutableMapOf<String, String>()
        try {
            val jsonObj = JSONObject(jsonStr)
            jsonObj.keys().forEach { key ->
                map[key] = jsonObj.getString(key)
            }
        } catch (_: Exception) {}
        return map
    }

    /** aliases_map_json の素のパース（DBと合成する前の、設定側だけの内容） */
    private fun parseAliasesJson(jsonStr: String): Map<String, List<String>> {
        val map = mutableMapOf<String, List<String>>()
        try {
            val jsonObj = JSONObject(jsonStr)
            jsonObj.keys().forEach { key ->
                val arr = jsonObj.getJSONArray(key)
                val list = mutableListOf<String>()
                for (i in 0 until arr.length()) {
                    list.add(arr.getString(i))
                }
                map[key] = list
            }
        } catch (_: Exception) {}
        return map
    }

    /**
     * 設定側に残っているローカル曲分のユーザーデータをDBへ移す（初回だけ。M401）。
     * MusicRepository がライブラリを読み込む時に呼ばれる。移した項目は設定側から消す
     * （外部分と、DBに無い曲の分は設定側に残る）。
     */
    fun importUserDataToDb() {
        val db = libraryDb ?: return
        try {
            if (db.getMetaValue("user_data_v1") == "1") return
            val records = db.loadTracks() ?: return
            val historyObj = try {
                prefs.getString("play_history_json", null)?.let { JSONObject(it) }
            } catch (e: Exception) {
                null
            }
            val favPkgs = (prefs.getStringSet("favorite_packages", emptySet()) ?: emptySet()).toMutableSet()
            val favPaths = (prefs.getStringSet("favorite_paths", emptySet()) ?: emptySet()).toMutableSet()
            val hiddenPkgs = (prefs.getStringSet("hidden_packages", emptySet()) ?: emptySet()).toMutableSet()
            val aliasesRaw = parseAliasesJson(prefs.getString("aliases_map_json", "{}") ?: "{}").toMutableMap()
            var favPkgsChanged = false
            var favPathsChanged = false
            var hiddenChanged = false
            var aliasesChanged = false
            var historyChanged = false
            val editor = prefs.edit()
            for (r in records) {
                val entry = historyObj?.optJSONObject(r.filePath)
                val count = entry?.optInt("c", 0) ?: 0
                val last = entry?.optLong("t", 0L) ?: 0L
                val fav = r.uriString in favPkgs || r.filePath in favPaths
                val hid = r.uriString in hiddenPkgs
                val aliases = aliasesRaw[r.uriString]
                val offsetKey = "lyric_offset_" + lyricOffsetKey(r.title, r.artist)
                val offset = prefs.getLong(offsetKey, 0L)
                if (count > 0 || last > 0L || fav || hid || !aliases.isNullOrEmpty() || offset != 0L) {
                    db.updateUserData(
                        r.id,
                        playCount = if (count > 0) count else null,
                        lastPlayedAt = if (last > 0L) last else null,
                        lyricOffsetMs = if (offset != 0L) offset else null,
                        isFavorite = if (fav) true else null,
                        isHidden = if (hid) true else null,
                        searchAliases = aliases?.takeIf { it.isNotEmpty() }
                    )
                }
                if (entry != null) {
                    historyObj.remove(r.filePath)
                    historyChanged = true
                }
                if (favPkgs.remove(r.uriString)) favPkgsChanged = true
                if (favPaths.remove(r.filePath)) favPathsChanged = true
                if (hiddenPkgs.remove(r.uriString)) hiddenChanged = true
                if (aliasesRaw.remove(r.uriString) != null) aliasesChanged = true
                if (offset != 0L) editor.remove(offsetKey)
            }
            if (historyChanged) {
                if (historyObj == null || historyObj.length() == 0) editor.remove("play_history_json")
                else editor.putString("play_history_json", historyObj.toString())
            }
            if (favPkgsChanged) editor.putStringSet("favorite_packages", favPkgs)
            if (favPathsChanged) editor.putStringSet("favorite_paths", favPaths)
            if (hiddenChanged) editor.putStringSet("hidden_packages", hiddenPkgs)
            if (aliasesChanged) {
                val obj = JSONObject()
                aliasesRaw.forEach { (k, v) -> obj.put(k, JSONArray(v)) }
                editor.putString("aliases_map_json", obj.toString())
            }
            editor.apply()
            db.setMetaValue("user_data_v1", "1")
        } catch (e: Exception) {
            // 移行に失敗しても従来データは設定側に残っているので、次回また試す
        }
    }

    fun getFavoritePackages(): Set<String> {
        // M401: 設定側（外部分）＋DB（ローカル曲分）の合成
        val base = (prefs.getStringSet("favorite_packages", emptySet()) ?: emptySet()).toMutableSet()
        try {
            libraryDb?.favoriteUris()?.let { base.addAll(it) }
        } catch (e: Exception) {
        }
        return base
    }

    fun setFavoritePackage(packageName: String, isFavorite: Boolean) {
        val id = dbTrackIdByUri(packageName)
        if (id != null) {
            try {
                libraryDb?.updateUserData(id, isFavorite = isFavorite)
            } catch (e: Exception) {
            }
            // 設定側に残っていた分は掃除する（DBが正）
            val cur = (prefs.getStringSet("favorite_packages", emptySet()) ?: emptySet()).toMutableSet()
            if (cur.remove(packageName)) prefs.edit().putStringSet("favorite_packages", cur).apply()
            return
        }
        val current = (prefs.getStringSet("favorite_packages", emptySet()) ?: emptySet()).toMutableSet()
        if (isFavorite) {
            current.add(packageName)
        } else {
            current.remove(packageName)
        }
        prefs.edit().putStringSet("favorite_packages", current).apply()
    }

    fun getHiddenPackages(): Set<String> {
        // M401: 設定側（外部分）＋DB（ローカル曲分）の合成
        val base = (prefs.getStringSet("hidden_packages", emptySet()) ?: emptySet()).toMutableSet()
        try {
            libraryDb?.hiddenUris()?.let { base.addAll(it) }
        } catch (e: Exception) {
        }
        return base
    }

    fun setHiddenPackage(packageName: String, isHidden: Boolean) {
        val id = dbTrackIdByUri(packageName)
        if (id != null) {
            try {
                libraryDb?.updateUserData(id, isHidden = isHidden)
            } catch (e: Exception) {
            }
            val cur = (prefs.getStringSet("hidden_packages", emptySet()) ?: emptySet()).toMutableSet()
            if (cur.remove(packageName)) prefs.edit().putStringSet("hidden_packages", cur).apply()
            return
        }
        val current = (prefs.getStringSet("hidden_packages", emptySet()) ?: emptySet()).toMutableSet()
        if (isHidden) {
            current.add(packageName)
        } else {
            current.remove(packageName)
        }
        prefs.edit().putStringSet("hidden_packages", current).apply()
    }

    fun getNigatePackages(): Set<String> {
        // M435: 非表示と同じ合成方式（設定側＋DB）
        val base = (prefs.getStringSet("nigate_packages", emptySet()) ?: emptySet()).toMutableSet()
        try {
            libraryDb?.nigateUris()?.let { base.addAll(it) }
        } catch (e: Exception) {
        }
        return base
    }

    fun setNigatePackage(packageName: String, isNigate: Boolean) {
        val id = dbTrackIdByUri(packageName)
        if (id != null) {
            try {
                libraryDb?.updateUserData(id, isNigate = isNigate)
            } catch (e: Exception) {
            }
            val cur = (prefs.getStringSet("nigate_packages", emptySet()) ?: emptySet()).toMutableSet()
            if (cur.remove(packageName)) prefs.edit().putStringSet("nigate_packages", cur).apply()
            return
        }
        val current = (prefs.getStringSet("nigate_packages", emptySet()) ?: emptySet()).toMutableSet()
        if (isNigate) {
            current.add(packageName)
        } else {
            current.remove(packageName)
        }
        prefs.edit().putStringSet("nigate_packages", current).apply()
    }

    // 読み仮名マップのパース結果を使い回す（M379: 呼ばれるたびに JSON をパースし直さない。
    // 保存内容が変わったら自動で読み直す）
    @Volatile private var yomiMapCacheRaw: String? = null
    @Volatile private var yomiMapCache: Map<String, String>? = null

    fun getYomiMap(): Map<String, String> {
        val jsonStr = prefs.getString("yomi_map_json", "{}") ?: "{}"
        val cached = yomiMapCache
        if (cached != null && yomiMapCacheRaw == jsonStr) return cached
        val map = mutableMapOf<String, String>()
        try {
            val jsonObj = JSONObject(jsonStr)
            jsonObj.keys().forEach { key ->
                map[key] = jsonObj.getString(key)
            }
        } catch (_: Exception) {}
        yomiMapCacheRaw = jsonStr
        yomiMapCache = map
        return map
    }

    fun setYomi(packageName: String, yomi: String) {
        setYomi(packageName, yomi, estimated = false)
    }

    /**
     * 読み仮名を登録する（M405: estimated=true は自動推定の印つき登録。
     * 手動保存（estimated=false）では印が外れ、空にして消すと印も消える）
     */
    fun setYomi(packageName: String, yomi: String, estimated: Boolean) {
        val currentMap = getYomiMap().toMutableMap()
        if (yomi.isBlank()) {
            currentMap.remove(packageName)
        } else {
            currentMap[packageName] = yomi.trim()
        }
        val jsonObj = JSONObject(currentMap as Map<*, *>)
        val estKeys = getEstimatedYomiKeys().toMutableSet()
        if (yomi.isBlank() || !estimated) {
            estKeys.remove(packageName)
        } else {
            estKeys.add(packageName)
        }
        prefs.edit()
            .putString("yomi_map_json", jsonObj.toString())
            .putString("yomi_estimated_keys_json", org.json.JSONArray(estKeys.toList()).toString())
            .apply()
    }

    /** 自動推定で登録された読み仮名のキー一覧（M405） */
    fun getEstimatedYomiKeys(): Set<String> {
        val jsonStr = prefs.getString("yomi_estimated_keys_json", "[]") ?: "[]"
        return try {
            val arr = org.json.JSONArray(jsonStr)
            val out = mutableSetOf<String>()
            for (i in 0 until arr.length()) {
                arr.optString(i).takeIf { it.isNotBlank() }?.let { out.add(it) }
            }
            out
        } catch (e: Exception) {
            emptySet()
        }
    }

    // カタカナ読み（漢字の読みとは別枠。スペル順モードでは無効になる）
    fun getYomiKanaMap(): Map<String, String> {
        val jsonStr = prefs.getString("yomi_kana_map_json", "{}") ?: "{}"
        val map = mutableMapOf<String, String>()
        try {
            val jsonObj = JSONObject(jsonStr)
            jsonObj.keys().forEach { key ->
                map[key] = jsonObj.getString(key)
            }
        } catch (_: Exception) {}
        return map
    }

    fun setYomiKana(packageName: String, yomi: String) {
        val currentMap = getYomiKanaMap().toMutableMap()
        if (yomi.isBlank()) {
            currentMap.remove(packageName)
        } else {
            currentMap[packageName] = yomi.trim()
        }
        val jsonObj = JSONObject(currentMap as Map<*, *>)
        prefs.edit().putString("yomi_kana_map_json", jsonObj.toString()).apply()
    }

    // 検索可能な別名（複数登録可能）
    fun getAliasesMap(): Map<String, List<String>> {
        // M401: 設定側（外部分）にDB（ローカル曲分）を重ねる（DBが正）
        val map = parseAliasesJson(prefs.getString("aliases_map_json", "{}") ?: "{}").toMutableMap()
        try {
            libraryDb?.aliasesByUri()?.forEach { (k, v) -> map[k] = v }
        } catch (e: Exception) {
        }
        return map
    }

    fun addAlias(packageName: String, alias: String) {
        val cleanAlias = alias.trim()
        if (cleanAlias.isBlank()) return
        val id = dbTrackIdByUri(packageName)
        if (id != null) {
            try {
                val cur = (libraryDb?.readUserData(id)?.searchAliases ?: emptyList()).toMutableList()
                if (!cur.contains(cleanAlias)) {
                    cur.add(cleanAlias)
                    libraryDb?.updateUserData(id, searchAliases = cur)
                }
            } catch (e: Exception) {
            }
            removeAliasKeyFromPrefs(packageName)
            return
        }
        val currentMap = getAliasesMap().toMutableMap()
        val currentList = (currentMap[packageName] ?: emptyList()).toMutableList()
        if (!currentList.contains(cleanAlias)) {
            currentList.add(cleanAlias)
        }
        currentMap[packageName] = currentList
        saveAliasesMap(currentMap)
    }

    fun removeAlias(packageName: String, alias: String) {
        val id = dbTrackIdByUri(packageName)
        if (id != null) {
            try {
                val cur = (libraryDb?.readUserData(id)?.searchAliases ?: emptyList()).toMutableList()
                if (cur.remove(alias)) {
                    libraryDb?.updateUserData(id, searchAliases = cur)
                }
            } catch (e: Exception) {
            }
            removeAliasKeyFromPrefs(packageName)
            return
        }
        val currentMap = getAliasesMap().toMutableMap()
        val currentList = (currentMap[packageName] ?: emptyList()).toMutableList()
        currentList.remove(alias)
        if (currentList.isEmpty()) {
            currentMap.remove(packageName)
        } else {
            currentMap[packageName] = currentList
        }
        saveAliasesMap(currentMap)
    }

    /** 設定側のエイリアスマップから1キーを消す（DBへ寄せた曲の掃除用） */
    private fun removeAliasKeyFromPrefs(packageName: String) {
        val raw = parseAliasesJson(prefs.getString("aliases_map_json", "{}") ?: "{}").toMutableMap()
        if (raw.remove(packageName) != null) saveAliasesMap(raw)
    }

    private fun saveAliasesMap(map: Map<String, List<String>>) {
        val jsonObj = JSONObject()
        map.forEach { (pkg, list) ->
            val arr = JSONArray(list)
            jsonObj.put(pkg, arr)
        }
        prefs.edit().putString("aliases_map_json", jsonObj.toString()).apply()
    }

    // フォルダ管理 (folder_id -> Pair<folderName, List<packageName>>)
    fun getFoldersMap(): Map<String, Pair<String, List<String>>> {
        // M402: 移行後はDBが正
        if (playlistsImported()) {
            try {
                val rows = libraryDb?.loadPlaylists() ?: emptyList()
                val map = mutableMapOf<String, Pair<String, List<String>>>()
                for (row in rows) {
                    map[row.id] = Pair(row.name, row.trackUris)
                }
                return map
            } catch (e: Exception) {
                // DBが読めない場合は設定側の控えへフォールバックする
            }
        }
        return parseFoldersJson(prefs.getString("folders_map_json", "{}") ?: "{}")
    }

    fun saveFolder(folderId: String, name: String, packages: List<String>) {
        val currentMap = getFoldersMap().toMutableMap()
        currentMap[folderId] = Pair(name, packages)
        saveFoldersMap(currentMap)
    }

    fun deleteFolder(folderId: String) {
        val currentMap = getFoldersMap().toMutableMap()
        currentMap.remove(folderId)
        saveFoldersMap(currentMap)
    }

    // フォルダの親子関係 (folder_id -> parent_folder_id)。記録が無いフォルダはルート直下
    fun getFolderParents(): Map<String, String> {
        // M402: 移行後はDBが正
        if (playlistsImported()) {
            try {
                val rows = libraryDb?.loadPlaylists() ?: emptyList()
                val map = mutableMapOf<String, String>()
                for (row in rows) {
                    if (row.parentId.isNotEmpty()) map[row.id] = row.parentId
                }
                return map
            } catch (e: Exception) {
                // DBが読めない場合は設定側の控えへフォールバックする
            }
        }
        return parseStringMapJson(prefs.getString("folder_parents_json", "{}") ?: "{}")
    }

    fun setFolderParent(folderId: String, parentId: String?) {
        if (playlistsImported()) {
            try {
                libraryDb?.updatePlaylistParent(folderId, parentId ?: "")
                return
            } catch (e: Exception) {
                // DBへ書けない場合は設定側へフォールバックする
            }
        }
        val map = parseStringMapJson(prefs.getString("folder_parents_json", "{}") ?: "{}").toMutableMap()
        if (parentId == null) map.remove(folderId) else map[folderId] = parentId
        val jsonObj = JSONObject()
        map.forEach { (id, pid) -> jsonObj.put(id, pid) }
        prefs.edit().putString("folder_parents_json", jsonObj.toString()).apply()
    }

    private fun saveFoldersMap(map: Map<String, Pair<String, List<String>>>) {
        // M402: 移行後はDBへ保存する（親子関係とアイコンはDBの既存値を保つ）
        if (playlistsImported()) {
            try {
                val db = libraryDb
                if (db != null) {
                    val existing = db.loadPlaylists().associateBy { it.id }
                    val rows = map.map { (id, pair) ->
                        LibraryDatabase.PlaylistRow(
                            id = id,
                            name = pair.first,
                            parentId = existing[id]?.parentId ?: "",
                            icon = existing[id]?.icon ?: "",
                            trackUris = pair.second
                        )
                    }
                    db.savePlaylists(rows)
                    return
                }
            } catch (e: Exception) {
                // DBへ書けない場合は設定側へフォールバックする
            }
        }
        val jsonObj = JSONObject()
        map.forEach { (id, pair) ->
            val folderObj = JSONObject()
            folderObj.put("name", pair.first)
            folderObj.put("packages", JSONArray(pair.second))
            jsonObj.put(id, folderObj)
        }
        prefs.edit().putString("folders_map_json", jsonObj.toString()).apply()
    }

    // 非表示説明ダイアログを今後は表示しない設定
    fun isDontShowHideGuide(): Boolean {
        return prefs.getBoolean("dont_show_hide_guide", false)
    }

    fun setDontShowHideGuide(dontShow: Boolean) {
        prefs.edit().putBoolean("dont_show_hide_guide", dontShow).apply()
    }

    // カスタム背景画像のURI/パス
    fun getCustomBackgroundPath(): String? {
        return prefs.getString("custom_background_path", null)
    }

    fun setCustomBackgroundPath(path: String?) {
        prefs.edit().putString("custom_background_path", path).apply()
    }

    // App Disc Customization Settings
    fun getAppDiscIconSizeDp(): Float = prefs.getFloat("app_disc_icon_size", 25f)
    fun setAppDiscIconSizeDp(size: Float) = prefs.edit().putFloat("app_disc_icon_size", size).apply()

    fun getAppDiscTextSizeSp(): Float = prefs.getFloat("app_disc_text_size", 14f)
    fun setAppDiscTextSizeSp(size: Float) = prefs.edit().putFloat("app_disc_text_size", size).apply()

    fun getAppDiscLetterSpacingSp(): Float = prefs.getFloat("app_disc_letter_spacing", 2.6f)
    fun setAppDiscLetterSpacingSp(spacing: Float) = prefs.edit().putFloat("app_disc_letter_spacing", spacing).apply()

    fun getAppDiscStepAngle(): Float = prefs.getFloat("app_disc_step_angle", 18.6f)
    // ページ切り替え方法 ("buttons" / "dial")
    fun getPageSwitchStyle(): String = prefs.getString("page_switch_style", "dial") ?: "dial"
    fun setPageSwitchStyle(style: String) { prefs.edit().putString("page_switch_style", style).apply() }
    fun setAppDiscStepAngle(angle: Float) = prefs.edit().putFloat("app_disc_step_angle", angle).apply()

    // アクセントカラー (デフォルト: 赤 #E53935)
    fun getAccentColorHex(): String {
        // アクセントカラーに「自動」が増えたことへの移行: 合わせる系を使っていた人は自動（空文字）に寄せる
        if (!prefs.getBoolean("accent_auto_migrated", false)) {
            if (isMatchArtworkColor() || isMatchWallpaperColor()) {
                prefs.edit().putString("accent_color_hex", "").apply()
            }
            prefs.edit().putBoolean("accent_auto_migrated", true).apply()
        }
        return prefs.getString("accent_color_hex", "#E53935") ?: "#E53935"
    }
    fun setAccentColorHex(hex: String) = prefs.edit().putString("accent_color_hex", hex).apply()

    /** サブ色の手動指定（空文字 = 自動） */
    fun getSubColorHex(): String = prefs.getString("sub_color_hex", "") ?: ""
    fun getThirdColorHex(): String = prefs.getString("third_color_hex", "") ?: ""
    fun setThirdColorHex(hex: String) = prefs.edit().putString("third_color_hex", hex).apply()

    fun setSubColorHex(hex: String) = prefs.edit().putString("sub_color_hex", hex).apply()

    // アートワーク連動カラー（再生中の曲のアートワークから配色を決める）
    fun isMatchArtworkColor(): Boolean = prefs.getBoolean("match_artwork_color", false)
    fun setMatchArtworkColor(enabled: Boolean) = prefs.edit().putBoolean("match_artwork_color", enabled).apply()

    fun isMatchWallpaperColor(): Boolean = prefs.getBoolean("match_wallpaper_color", false)

    fun setMatchWallpaperColor(enabled: Boolean) = prefs.edit().putBoolean("match_wallpaper_color", enabled).apply()

    fun isBlurArtworkBackground(): Boolean = prefs.getBoolean("blur_artwork_background", false)
    fun setBlurArtworkBackground(enabled: Boolean) = prefs.edit().putBoolean("blur_artwork_background", enabled).apply()

    /** アートワーク背景の見せ方: "solid"（単色）/ "blur"（ぼかし画像） */
    fun getArtworkBackgroundStyle(): String = prefs.getString("artwork_background_style", "solid") ?: "solid"

    // 背景モード: "wallpaper"（設定した壁紙画像）/ "artwork_solid"（アートワーク単色）/ "artwork_blur"（アートワークぼかし）
    // 未設定のときは旧設定（再生中はアートワーク背景を使う＋見せ方）から引き継ぐ
    fun getBackgroundMode(): String {
        val saved = prefs.getString("background_mode", null)
        if (saved != null) return saved
        return if (isBlurArtworkBackground()) {
            if (getArtworkBackgroundStyle() == "blur") "artwork_blur" else "artwork_solid"
        } else {
            "wallpaper"
        }
    }

    fun setBackgroundMode(mode: String) = prefs.edit().putString("background_mode", mode).apply()
    fun getBackgroundOverlay(): String = prefs.getString("background_overlay", "off") ?: "off"
    fun setBackgroundOverlay(mode: String) = prefs.edit().putString("background_overlay", mode).apply()
    fun isOverlayDiscTouchEnabled(): Boolean = prefs.getBoolean("overlay_disc_touch", true)
    fun setOverlayDiscTouchEnabled(v: Boolean) = prefs.edit().putBoolean("overlay_disc_touch", v).apply()
    fun getOverlayDiscDoubleTap(): String = prefs.getString("overlay_disc_double_tap", "music") ?: "music"
    fun setOverlayDiscDoubleTap(v: String) = prefs.edit().putString("overlay_disc_double_tap", v).apply()
    fun setArtworkBackgroundStyle(style: String) = prefs.edit().putString("artwork_background_style", style).apply()

    fun isLiquidBackgroundEnabled(): Boolean = prefs.getBoolean("liquid_background", true)
    fun setLiquidBackgroundEnabled(enabled: Boolean) { prefs.edit().putBoolean("liquid_background", enabled).apply() }
    fun getHomeDiscLayout(): String = prefs.getString("home_disc_layout", "classic") ?: "classic"
    fun setHomeDiscLayout(layout: String) { prefs.edit().putString("home_disc_layout", layout).apply() }

    // UIの形（円形=disc / リスト式=list）をエリアごとに選ぶ（M441）
    fun getUiStyleLibrary(): String = prefs.getString("ui_style_library", "disc") ?: "disc"
    fun setUiStyleLibrary(v: String) { prefs.edit().putString("ui_style_library", v).apply() }
    fun getUiStyleFolder(): String = prefs.getString("ui_style_folder", "disc") ?: "disc"
    fun setUiStyleFolder(v: String) { prefs.edit().putString("ui_style_folder", v).apply() }
    fun getUiStyleSettings(): String = prefs.getString("ui_style_settings", "disc") ?: "disc"
    fun setUiStyleSettings(v: String) { prefs.edit().putString("ui_style_settings", v).apply() }
    fun getUiStylePopup(): String = prefs.getString("ui_style_popup", "disc") ?: "disc"
    fun setUiStylePopup(v: String) { prefs.edit().putString("ui_style_popup", v).apply() }
    fun isStyleOnboardingDone(): Boolean = prefs.getBoolean("style_onboarding_done", false)
    fun setStyleOnboardingDone(v: Boolean) { prefs.edit().putBoolean("style_onboarding_done", v).apply() }
    fun isDisc3dEnabled(): Boolean = prefs.getBoolean("disc_3d", false)
    fun setDisc3dEnabled(enabled: Boolean) { prefs.edit().putBoolean("disc_3d", enabled).apply() }
    fun isDisc3dTiltEnabled(): Boolean = prefs.getBoolean("disc_3d_tilt", false)
    fun setDisc3dTiltEnabled(enabled: Boolean) { prefs.edit().putBoolean("disc_3d_tilt", enabled).apply() }

    fun isLyricsPvMode(): Boolean = prefs.getBoolean("lyrics_pv_mode", false)
    fun setLyricsPvMode(enabled: Boolean) { prefs.edit().putBoolean("lyrics_pv_mode", enabled).apply() }
    fun getLyricsPvFont(): String = prefs.getString("lyrics_pv_font", "default") ?: "default"
    fun setLyricsPvFont(value: String) { prefs.edit().putString("lyrics_pv_font", value).apply() }
    // 歌詞の英字フォント: "same"=日本語フォントと同じ / それ以外は歌詞フォントと同じキー体系
    fun getLyricsEnFont(): String = prefs.getString("lyrics_pv_font_en", "f56") ?: "f56"
    fun setLyricsEnFont(value: String) { prefs.edit().putString("lyrics_pv_font_en", value).apply() }
    fun getLyricsEnCustomFontPath(): String? = prefs.getString("lyrics_en_custom_font_path", null)
    fun setLyricsEnCustomFontPath(value: String?) { prefs.edit().putString("lyrics_en_custom_font_path", value).apply() }
    fun isLyricsBold(): Boolean = prefs.getBoolean("lyrics_bold", false)
    fun setLyricsBold(value: Boolean) { prefs.edit().putBoolean("lyrics_bold", value).apply() }
    fun getLyricsBoldScope(): String = prefs.getString("lyrics_bold_scope", "both") ?: "both"
    fun setLyricsBoldScope(v: String) { prefs.edit().putString("lyrics_bold_scope", v).apply() }
    fun isLyricsBoldHome(): Boolean = isLyricsBold() && getLyricsBoldScope() != "pages"
    fun isLyricsBoldPages(): Boolean = isLyricsBold() && getLyricsBoldScope() != "home"
    fun isPvPartsEntryEnabled(): Boolean = prefs.getBoolean("pv_parts_entry", false)
    fun setPvPartsEntryEnabled(value: Boolean) { prefs.edit().putBoolean("pv_parts_entry", value).apply() }
    fun isDopagakiEnabled(): Boolean = prefs.getBoolean("dopagaki_mode", false)
    fun setDopagakiEnabled(value: Boolean) { prefs.edit().putBoolean("dopagaki_mode", value).apply() }
    fun isDopaBlackFontEnabled(): Boolean = prefs.getBoolean("dopagaki_black_font", true)
    fun setDopaBlackFontEnabled(value: Boolean) { prefs.edit().putBoolean("dopagaki_black_font", value).apply() }
    // スリープタイマー: 終了時刻（epoch ms、0=無効）と選択中の分数
    fun getSleepTimerEndMs(): Long = prefs.getLong("sleep_timer_end_ms", 0L)
    fun setSleepTimerEndMs(value: Long) { prefs.edit().putLong("sleep_timer_end_ms", value).apply() }
    fun getSleepTimerMinutes(): Int = prefs.getInt("sleep_timer_minutes", 0)
    fun setSleepTimerMinutes(value: Int) { prefs.edit().putInt("sleep_timer_minutes", value).apply() }

    fun isLyricTranslationEnabled(): Boolean = prefs.getBoolean("lyric_translation", false)
    fun setLyricTranslationEnabled(value: Boolean) { prefs.edit().putBoolean("lyric_translation", value).apply() }
    /** 歌詞の表示モード: "line"=現在の行のみ / "video"=リリックビデオ（文字PV） / "multi"=複数行 */
    fun getLyricsDisplayMode(): String {
        val saved = prefs.getString("lyrics_display_mode", null)
        if (saved != null) return saved
        return if (isLyricsPvMode()) "video" else "line"
    }
    fun setLyricsDisplayMode(value: String) { prefs.edit().putString("lyrics_display_mode", value).apply() }

    /** 曲ごとの歌詞タイミング補正（ミリ秒）。M401でローカル曲はDBが正（キーはタイトル|アーティストのMD5） */
    fun getLyricOffsetMs(title: String, artist: String): Long {
        try {
            val id = libraryDb?.findTrackId(title, artist, "")
            if (id != null) {
                val v = libraryDb?.readUserData(id)?.lyricOffsetMs ?: 0L
                if (v != 0L) return v
            }
        } catch (e: Exception) {
        }
        return prefs.getLong("lyric_offset_" + lyricOffsetKey(title, artist), 0L)
    }
    fun setLyricOffsetMs(title: String, artist: String, offsetMs: Long) {
        try {
            val id = libraryDb?.findTrackId(title, artist, "")
            if (id != null) {
                libraryDb?.updateUserData(id, lyricOffsetMs = offsetMs)
                prefs.edit().remove("lyric_offset_" + lyricOffsetKey(title, artist)).apply()
                return
            }
        } catch (e: Exception) {
        }
        prefs.edit().putLong("lyric_offset_" + lyricOffsetKey(title, artist), offsetMs).apply()
    }
    private fun lyricOffsetKey(title: String, artist: String): String {
        val digest = java.security.MessageDigest.getInstance("MD5")
            .digest("$title|$artist".toByteArray(Charsets.UTF_8))
        return digest.joinToString("") { "%02x".format(it) }
    }

    // ホーム時計の日付の表示方式: "sideways"=常時横倒し（時刻の右） / "under"=常時時計の下 / "auto"=歌詞の有無で切替
    fun getDateDisplayMode(): String = prefs.getString("date_display_mode", "auto") ?: "auto"
    fun setDateDisplayMode(mode: String) { prefs.edit().putString("date_display_mode", mode).apply() }

    // ホーム画面背景の不透明度 (暗さ)
    fun getHomeWallpaperAlpha(): Float = prefs.getFloat("home_wallpaper_alpha", 0.35f)
    fun setHomeWallpaperAlpha(alpha: Float) = prefs.edit().putFloat("home_wallpaper_alpha", alpha).apply()

    // フォント設定
    fun getFontFamilyName(): String = prefs.getString("font_family_name", "Default") ?: "Default"
    fun setFontFamilyName(name: String) = prefs.edit().putString("font_family_name", name).apply()

    fun getFontWeightIndex(): Int = prefs.getInt("font_weight_index", 0) // 0: Light
    fun setFontWeightIndex(index: Int) = prefs.edit().putInt("font_weight_index", index).apply()

    fun getCustomFontPath(): String? = prefs.getString("custom_font_path", null)
    fun setCustomFontPath(path: String?) = prefs.edit().putString("custom_font_path", path).apply()

    fun isUseCustomFont(): Boolean = prefs.getBoolean("use_custom_font", true)
    fun setUseCustomFont(use: Boolean) = prefs.edit().putBoolean("use_custom_font", use).apply()

    // セキュリティ設定 (パスコード & 生体認証)
    fun getPasscode(): String = prefs.getString("security_passcode", "1234") ?: "1234"
    fun setPasscode(code: String) = prefs.edit().putString("security_passcode", code).apply()

    fun getUseBiometric(): Boolean = prefs.getBoolean("security_use_biometric", true)
    fun setUseBiometric(use: Boolean) = prefs.edit().putBoolean("security_use_biometric", use).apply()

    fun isUsePasscodeForHidden(): Boolean = prefs.getBoolean("security_use_passcode_for_hidden", true)
    fun setUsePasscodeForHidden(use: Boolean) = prefs.edit().putBoolean("security_use_passcode_for_hidden", use).apply()

    // チュートリアル表示フラグ
    fun isFirstWelcomeTutorialShown(): Boolean = prefs.getBoolean("tutorial_welcome_shown", false)
    fun setFirstWelcomeTutorialShown(shown: Boolean) = prefs.edit().putBoolean("tutorial_welcome_shown", shown).apply()

    fun isFirstIndexTutorialShown(): Boolean = prefs.getBoolean("tutorial_index_shown", false)
    fun setFirstIndexTutorialShown(shown: Boolean) = prefs.edit().putBoolean("tutorial_index_shown", shown).apply()

    fun isFirstHideTutorialShown(): Boolean = prefs.getBoolean("tutorial_hide_shown", false)
    fun setFirstHideTutorialShown(shown: Boolean) = prefs.edit().putBoolean("tutorial_hide_shown", shown).apply()

    // 動作設定 (スクロール方向反転)
    fun isReverseScroll(): Boolean = prefs.getBoolean("reverse_scroll", false)
    fun setReverseScroll(reverse: Boolean) = prefs.edit().putBoolean("reverse_scroll", reverse).apply()

    // モバイルデータでの取得制限（M348。既定オン: 自動取得を止め、手動取得は確認する）
    fun isMobileDataRestricted(): Boolean = prefs.getBoolean("restrict_mobile_data", true)
    fun setMobileDataRestricted(v: Boolean) = prefs.edit().putBoolean("restrict_mobile_data", v).apply()

    // Wi-Fi 先行キャッシュ（M349。既定オン）
    fun isWifiPrecacheEnabled(): Boolean = prefs.getBoolean("wifi_precache", true)
    fun setWifiPrecacheEnabled(v: Boolean) = prefs.edit().putBoolean("wifi_precache", v).apply()

    // ===== 追加設定（2026-11-23 一括追加分） =====
    // 円盤の慣性の強さ（フリックの飛び具合の倍率）
    fun getDiscInertia(): Float = prefs.getFloat("disc_inertia", 1.0f)
    fun setDiscInertia(v: Float) = prefs.edit().putFloat("disc_inertia", v).apply()
    // 振動フィードバック（円盤のカチッという触覚）
    fun isHapticsEnabled(): Boolean = prefs.getBoolean("haptics_enabled", true)
    fun setHapticsEnabled(v: Boolean) = prefs.edit().putBoolean("haptics_enabled", v).apply()
    // 時計: 秒表示 / 12時間表示 / バッテリー残量 / 和暦
    fun isClockShowSeconds(): Boolean = prefs.getBoolean("clock_show_seconds", false)
    fun setClockShowSeconds(v: Boolean) = prefs.edit().putBoolean("clock_show_seconds", v).apply()

    fun isClockHorizontal(): Boolean = prefs.getBoolean("clock_horizontal", false)
    fun setClockHorizontal(v: Boolean) = prefs.edit().putBoolean("clock_horizontal", v).apply()
    fun isClock12h(): Boolean = prefs.getBoolean("clock_12h", false)
    fun setClock12h(v: Boolean) = prefs.edit().putBoolean("clock_12h", v).apply()
    fun isClockShowBattery(): Boolean = prefs.getBoolean("clock_show_battery", false)
    fun setClockShowBattery(v: Boolean) = prefs.edit().putBoolean("clock_show_battery", v).apply()
    fun isDateWareki(): Boolean = prefs.getBoolean("date_wareki", false)
    fun setDateWareki(v: Boolean) = prefs.edit().putBoolean("date_wareki", v).apply()
    // 歌詞マスター（オフでPV・時計下の歌詞を全部消す）
    fun isLyricsEnabled(): Boolean = prefs.getBoolean("lyrics_enabled", true)
    fun setLyricsEnabled(v: Boolean) = prefs.edit().putBoolean("lyrics_enabled", v).apply()

    fun isPvEnabled(): Boolean = prefs.getBoolean("pv_enabled", true)
    fun setPvEnabled(v: Boolean) = prefs.edit().putBoolean("pv_enabled", v).apply()

    // カラオケ風（歌唱部分に白文字の下敷きを敷く）かどうか
    fun isKaraokeUnderlayEnabled(): Boolean = prefs.getBoolean("karaoke_underlay", true)
    fun setKaraokeUnderlayEnabled(v: Boolean) = prefs.edit().putBoolean("karaoke_underlay", v).apply()
    // 歌詞ページ（標準・カラオケ）の自動ふりがな（M560）
    fun isFuriganaEnabled(): Boolean = prefs.getBoolean("lyric_furigana", false)
    fun setFuriganaEnabled(v: Boolean) = prefs.edit().putBoolean("lyric_furigana", v).apply()
    // ふりがなの読み修正（表層→読み、M561）
    fun getFuriganaOverrides(): Map<String, String> {
        val raw = prefs.getString("lyric_furigana_overrides", null) ?: return emptyMap()
        return try {
            val obj = org.json.JSONObject(raw)
            val map = mutableMapOf<String, String>()
            for (key in obj.keys()) map[key] = obj.optString(key)
            map
        } catch (e: Exception) {
            emptyMap()
        }
    }
    fun setFuriganaOverrides(map: Map<String, String>) {
        val obj = org.json.JSONObject()
        for ((k, v) in map) obj.put(k, v)
        prefs.edit().putString("lyric_furigana_overrides", obj.toString()).apply()
    }
    // 背景画像の切り取り範囲（曲ごと、M593）: "focusX,focusY,zoom[,fit]"（focusは-1..1、zoomは1以上）。
    // M669: 4つ目の fit=1 は横向き全体表示。旧データ（3つ）は縦（切り取り）扱いで互換維持
    fun getBgCrop(title: String, artist: String): BgCrop? {
        val raw = prefs.getString("bg_crop_map", null) ?: return null
        return try {
            val obj = org.json.JSONObject(raw)
            val v = obj.optString("$title|$artist", "")
            if (v.isBlank()) null else {
                val parts = v.split(",")
                BgCrop(parts[0].toFloat(), parts[1].toFloat(), parts[2].toFloat(), parts.getOrNull(3) == "1")
            }
        } catch (e: Exception) {
            null
        }
    }
    fun setBgCrop(title: String, artist: String, crop: BgCrop?) {
        val obj = try {
            org.json.JSONObject(prefs.getString("bg_crop_map", null) ?: "{}")
        } catch (e: Exception) {
            org.json.JSONObject()
        }
        if (crop == null) obj.remove("$title|$artist")
        else obj.put("$title|$artist", "${crop.focusX},${crop.focusY},${crop.zoom},${if (crop.fitWhole) 1 else 0}")
        prefs.edit().putString("bg_crop_map", obj.toString()).apply()
    }
    fun getKaraokeUnderlayHalo(): Float = prefs.getFloat("karaoke_underlay_halo", 0.75f)
    fun setKaraokeUnderlayHalo(v: Float) = prefs.edit().putFloat("karaoke_underlay_halo", v).apply()
    // PV: 文字サイズ倍率 / 縦位置オフセット(dp) / 文字色 / ルビ / 間奏アート
    fun getPvFontScale(): Float = prefs.getFloat("pv_font_scale", 1.0f)
    fun setPvFontScale(v: Float) = prefs.edit().putFloat("pv_font_scale", v).apply()
    fun getIconCornerRatio(): Float = prefs.getFloat("icon_corner_ratio", 0.6f)
    fun setIconCornerRatio(v: Float) = prefs.edit().putFloat("icon_corner_ratio", v).apply()
    fun getPvTopOffsetDp(): Float = prefs.getFloat("pv_top_offset", 0f)
    fun setPvTopOffsetDp(v: Float) = prefs.edit().putFloat("pv_top_offset", v).apply()
    fun getPvTextColor(): String = prefs.getString("pv_text_color", "white") ?: "white"
    fun setPvTextColor(v: String) = prefs.edit().putString("pv_text_color", v).apply()
    fun isPvInterludeArtEnabled(): Boolean = prefs.getBoolean("pv_interlude_art", true)
    fun setPvInterludeArtEnabled(v: Boolean) = prefs.edit().putBoolean("pv_interlude_art", v).apply()
    // 液体: 速さ倍率 / 濃さ倍率
    fun getLiquidSpeed(): Float = prefs.getFloat("liquid_speed", 1.0f)
    fun setLiquidSpeed(v: Float) = prefs.edit().putFloat("liquid_speed", v).apply()
    fun getLiquidAlpha(): Float = prefs.getFloat("liquid_alpha", 1.0f)
    fun setLiquidAlpha(v: Float) = prefs.edit().putFloat("liquid_alpha", v).apply()
    // 起動時に開くページ: "home" / "last"（last のときは getLastPage を使う）
    fun getStartupPage(): String = prefs.getString("startup_page", "home") ?: "home"
    fun setStartupPage(v: String) = prefs.edit().putString("startup_page", v).apply()
    fun getLastPage(): Int = prefs.getInt("last_page", 1)
    fun setLastPage(v: Int) = prefs.edit().putInt("last_page", v).apply()
    // 下ダイヤルの表示方法: "auto"（ラック中などは隠れる） / "always" / "hidden"
    fun getDialVisibility(): String {
        val v = prefs.getString("dial_visibility", "auto") ?: "auto"
        return if (v == "hidden") "auto" else v
    }
    fun setDialVisibility(v: String) = prefs.edit().putString("dial_visibility", v).apply()
    // ページ切り替えアニメの速さ倍率
    fun getPageTransitionSpeed(): Float = prefs.getFloat("page_transition_speed", 1.0f)
    fun setPageTransitionSpeed(v: Float) = prefs.edit().putFloat("page_transition_speed", v).apply()
    // 再生中は画面を点けたまま
    fun isKeepScreenOn(): Boolean = prefs.getBoolean("keep_screen_on", false)
    fun setKeepScreenOn(v: Boolean) = prefs.edit().putBoolean("keep_screen_on", v).apply()
    // 壁紙のぼかし (dp)
    fun getWallpaperBlurDp(): Float = prefs.getFloat("wallpaper_blur", 0f)
    fun setWallpaperBlurDp(v: Float) = prefs.edit().putFloat("wallpaper_blur", v).apply()
    // ページごとの壁紙（未設定のページは共通の壁紙にフォールバック）
    fun getPageWallpaperPath(page: Int): String? = prefs.getString("wallpaper_path_page_$page", null)
    fun getNightWallpaperPath(): String? = prefs.getString("wallpaper_path_night", null)
    fun setNightWallpaperPath(path: String?) = prefs.edit().putString("wallpaper_path_night", path).apply()
    fun isNightWallpaperEnabled(): Boolean = prefs.getBoolean("wallpaper_night_enabled", false)
    fun setNightWallpaperEnabled(v: Boolean) = prefs.edit().putBoolean("wallpaper_night_enabled", v).apply()
    fun getLyricsCacheLimitMb(): Float = prefs.getFloat("lyrics_cache_limit_mb", 0f)
    fun setLyricsCacheLimitMb(v: Float) = prefs.edit().putFloat("lyrics_cache_limit_mb", v).apply()
    fun setPageWallpaperPath(page: Int, path: String?) = prefs.edit().putString("wallpaper_path_page_$page", path).apply()

    // インデックスに英語（A〜Z）を含めるか
    fun isIndexShowEnglish(): Boolean = prefs.getBoolean("index_show_english", false)
    fun setIndexShowEnglish(v: Boolean) = prefs.edit().putBoolean("index_show_english", v).apply()
    fun isIndexHideEmptyEnabled(): Boolean = prefs.getBoolean("index_hide_empty", false)
    fun setIndexHideEmptyEnabled(v: Boolean) = prefs.edit().putBoolean("index_hide_empty", v).apply()
    fun getIndexMode(): String = prefs.getString("index_mode", "row") ?: "row"
    fun setIndexMode(v: String) = prefs.edit().putString("index_mode", v).apply()

    // アプリ一覧の並び順 ("name" = 名前順, "usage" = よく使う順, "recent" = 最近使った順)
    fun isAppSortDescending(): Boolean = prefs.getBoolean("app_sort_descending", false)

    fun setAppSortDescending(v: Boolean) {
        prefs.edit().putBoolean("app_sort_descending", v).apply()
    }

    fun getAppSortMode(): String = prefs.getString("app_sort_mode", "name") ?: "name"
    fun setAppSortMode(v: String) = prefs.edit().putString("app_sort_mode", v).apply()
    // 英語名アプリの並び ("yomi" = 読み仮名で並べる, "spell" = スペルで並べる)
    fun getEnglishAppSort(): String = prefs.getString("english_app_sort", "yomi") ?: "yomi"
    fun setEnglishAppSort(v: String) = prefs.edit().putString("english_app_sort", v).apply()

    // 通知バッジ（アプリアイコン右上に通知数）
    fun isNotificationBadgesEnabled(): Boolean = prefs.getBoolean("notification_badges", true)
    fun setNotificationBadgesEnabled(v: Boolean) = prefs.edit().putBoolean("notification_badges", v).apply()

    // アートワーク表示（左円とラックの画像そのもの）
    fun isArtworkEnabled(): Boolean = prefs.getBoolean("artwork_enabled", true)
    fun setArtworkEnabled(v: Boolean) = prefs.edit().putBoolean("artwork_enabled", v).apply()

    fun isArtworkOutlineEnabled(): Boolean = prefs.getBoolean("artwork_outline", true)
    fun setArtworkOutlineEnabled(v: Boolean) = prefs.edit().putBoolean("artwork_outline", v).apply()
    fun isCurvedTitleEnabled(): Boolean = prefs.getBoolean("curved_title", true)
    fun setCurvedTitleEnabled(v: Boolean) = prefs.edit().putBoolean("curved_title", v).apply()
    fun isCaseCircleClipEnabled(): Boolean = prefs.getBoolean("case_circle_clip", false)
    fun setCaseCircleClipEnabled(v: Boolean) = prefs.edit().putBoolean("case_circle_clip", v).apply()
    fun isTonearmEnabled(): Boolean = prefs.getBoolean("tonearm_enabled", false)
    fun setTonearmEnabled(v: Boolean) = prefs.edit().putBoolean("tonearm_enabled", v).apply()
    // テーマ: ディスクの見た目（digital / vinyl / cd）とターンテーブル（none / wood / silver / black）
    fun getDiscStyle(): String = prefs.getString("disc_style", "digital") ?: "digital"
    fun setDiscStyle(v: String) = prefs.edit().putString("disc_style", v).apply()
    // M600: シーク円盤の現在地点マーカーの形（triangle/rocket/star/note/dot/walk）
    fun getSeekMarker(): String = prefs.getString("seek_marker", "triangle") ?: "triangle"
    fun setSeekMarker(v: String) = prefs.edit().putString("seek_marker", v).apply()
    // ランダムモードの候補（CSV保存。未設定なら空＝全種類が候補）
    fun getDiscRandomPool(): Set<String> {
        val raw = prefs.getString("disc_random_pool", null)
        if (raw.isNullOrBlank()) return emptySet()
        return raw.split(",").map { it.trim() }.filter { it.isNotBlank() }.toSet()
    }
    fun setDiscRandomPool(pool: Set<String>) = prefs.edit().putString("disc_random_pool", pool.joinToString(",")).apply()
    // 検索パネルに表示する外部サービス（CSV保存。未設定なら空＝全サービス表示）
    fun getSearchDestinations(): Set<String> {
        val raw = prefs.getString("search_destinations", null)
        if (raw.isNullOrBlank()) return emptySet()
        return raw.split(",").map { it.trim() }.filter { it.isNotBlank() }.toSet()
    }
    fun setSearchDestinations(dests: Set<String>) = prefs.edit().putString("search_destinations", dests.joinToString(",")).apply()
    fun getDeckStyle(): String = prefs.getString("deck_style", "none") ?: "none"
    fun setDeckStyle(v: String) = prefs.edit().putString("deck_style", v).apply()
    fun isDiscDropOnPvEnabled(): Boolean = prefs.getBoolean("disc_drop_on_pv", true)
    fun setDiscDropOnPvEnabled(v: Boolean) = prefs.edit().putBoolean("disc_drop_on_pv", v).apply()
    fun getWidgetLongPressAction(): String = prefs.getString("widget_long_press_action", "grab") ?: "grab"
    fun setWidgetLongPressAction(v: String) = prefs.edit().putString("widget_long_press_action", v).apply()
    fun getWidgetTapAction(): String = prefs.getString("widget_tap_action", "toggle") ?: "toggle"
    fun setWidgetTapAction(v: String) = prefs.edit().putString("widget_tap_action", v).apply()
    fun getWidgetDoubleTapAction(): String = prefs.getString("widget_double_tap_action", "app") ?: "app"
    fun setWidgetDoubleTapAction(v: String) = prefs.edit().putString("widget_double_tap_action", v).apply()
    fun getWidgetTripleTapAction(): String = prefs.getString("widget_triple_tap_action", "theme") ?: "theme"
    fun setWidgetTripleTapAction(v: String) = prefs.edit().putString("widget_triple_tap_action", v).apply()
    fun getWidgetDoubleTapHoldAction(): String = prefs.getString("widget_double_tap_hold_action", "rack") ?: "rack"
    fun setWidgetDoubleTapHoldAction(v: String) = prefs.edit().putString("widget_double_tap_hold_action", v).apply()
    fun requestSettingsPath(csv: String) = prefs.edit().putString("settings_deep_link", csv).apply()
    fun getSettingsNavPath(): List<String> = prefs.getString("settings_nav_path", null)?.split(",")?.filter { it.isNotBlank() } ?: emptyList()
    // 設定ページのフォーカス位置の保持（M190）
    fun getSettingsFocusId(): String? = prefs.getString("settings_focus_id", null)
    fun saveSettingsFocusId(v: String?) = prefs.edit().putString("settings_focus_id", v).apply()
    fun getSettingsRightFocus(): String? = prefs.getString("settings_right_focus", null)
    fun saveSettingsRightFocus(parentId: String, childId: String) = prefs.edit().putString("settings_right_focus", parentId + "\u0001" + childId).apply()
    fun saveSettingsNavPath(path: List<String>) = prefs.edit().putString("settings_nav_path", path.joinToString(",")).apply()
    fun getAppListIndexChar(): String? = prefs.getString("app_list_index_char", null)
    fun getIconPackPackage(): String? = prefs.getString("icon_pack_package", null)

    fun getIconStyle(): String = prefs.getString("icon_style", "standard") ?: "standard"
    fun setIconStyle(v: String) = prefs.edit().putString("icon_style", v).apply()
    fun isThemedIconsEnabled(): Boolean = getIconStyle() == "themed"
    fun isForcedMonoEnabled(): Boolean = prefs.getBoolean("themed_force_mono", false)
    fun setForcedMonoEnabled(v: Boolean) = prefs.edit().putBoolean("themed_force_mono", v).apply()
    fun getMonoColorMode(): String = prefs.getString("mono_color_mode", "primary") ?: "primary"
    fun setMonoColorMode(v: String) = prefs.edit().putString("mono_color_mode", v).apply()
    // 単色アイコンの背景色: 未設定なら旧「単色アイコンの色」を引き継ぐ（既定は第1カラー）
    fun getMonoBgMode(): String = prefs.getString("mono_bg_mode", null) ?: getMonoColorMode()
    fun setMonoBgMode(v: String) = prefs.edit().putString("mono_bg_mode", v).apply()
    // 単色アイコンの前景色: 既定は白（背景と同色だと柄が見えなくなるため）
    fun getMonoFgMode(): String = prefs.getString("mono_fg_mode", null) ?: "white"
    fun setMonoFgMode(v: String) = prefs.edit().putString("mono_fg_mode", v).apply()
    fun setIconPackPackage(v: String?) = prefs.edit().putString("icon_pack_package", v).apply()
    fun getAppListFocusPackage(): String? = prefs.getString("app_list_focus_package", null)
    fun saveAppListFocusPackage(v: String) = prefs.edit().putString("app_list_focus_package", v).apply()
    fun getFolderIcons(): Map<String, String> {
        // M402: 移行後はDBが正
        if (playlistsImported()) {
            try {
                val rows = libraryDb?.loadPlaylists() ?: emptyList()
                val map = mutableMapOf<String, String>()
                for (row in rows) {
                    if (row.icon.isNotEmpty()) map[row.id] = row.icon
                }
                return map
            } catch (e: Exception) {
                // DBが読めない場合は設定側の控えへフォールバックする
            }
        }
        val jsonStr = prefs.getString("folder_icons_json", "{}") ?: "{}"
        return try {
            val obj = org.json.JSONObject(jsonStr)
            val map = mutableMapOf<String, String>()
            val keys = obj.keys()
            while (keys.hasNext()) {
                val k = keys.next()
                map[k] = obj.optString(k)
            }
            map
        } catch (e: Exception) {
            emptyMap()
        }
    }

    fun getFolderIcon(folderId: String): String = getFolderIcons()[folderId] ?: ""

    fun setFolderIcon(folderId: String, kind: String?) {
        if (playlistsImported()) {
            try {
                libraryDb?.updatePlaylistIcon(folderId, kind ?: "")
                return
            } catch (e: Exception) {
                // DBへ書けない場合は設定側へフォールバックする
            }
        }
        val map = parseStringMapJson(prefs.getString("folder_icons_json", "{}") ?: "{}").toMutableMap()
        if (kind.isNullOrBlank()) map.remove(folderId) else map[folderId] = kind
        val obj = org.json.JSONObject()
        for ((k, v) in map) obj.put(k, v)
        prefs.edit().putString("folder_icons_json", obj.toString()).apply()
    }

    fun getFolderPath(): List<String> = prefs.getString("folder_path", null)?.split(",")?.filter { it.isNotBlank() } ?: emptyList()
    fun getFavoriteFolderIds(): List<String> = prefs.getString("favorite_folder_ids", null)?.split(",")?.filter { it.isNotBlank() } ?: emptyList()
    fun setFavoriteFolderIds(ids: List<String>) = prefs.edit().putString("favorite_folder_ids", ids.joinToString(",")).apply()
    fun getFavoriteAppOrder(): List<String> = prefs.getString("favorite_app_order", null)?.split(",")?.filter { it.isNotBlank() } ?: emptyList()
    fun setFavoriteAppOrder(pkgs: List<String>) = prefs.edit().putString("favorite_app_order", pkgs.joinToString(",")).apply()

    // ホーム円盤でのアプリとフォルダを混ぜた並び順（"a:<パッケージ名>" / "f:<フォルダID>" の列）
    fun getFavoriteOrder(): List<String> = prefs.getString("favorite_order", null)?.split(",")?.filter { it.isNotBlank() } ?: emptyList()
    fun setFavoriteOrder(order: List<String>) = prefs.edit().putString("favorite_order", order.joinToString(",")).apply()
    fun toggleFavoriteFolder(id: String): List<String> {
        val cur = getFavoriteFolderIds()
        val next = if (id in cur) cur - id else cur + id
        setFavoriteFolderIds(next)
        return next
    }
    fun saveFolderPath(path: List<String>) = prefs.edit().putString("folder_path", path.joinToString(",")).apply()
    fun saveAppListIndexChar(v: String) = prefs.edit().putString("app_list_index_char", v).apply()
    fun consumeSettingsPath(): List<String> {
        val csv = prefs.getString("settings_deep_link", null)
        if (csv != null) prefs.edit().remove("settings_deep_link").apply()
        return csv?.split(",")?.filter { it.isNotBlank() } ?: emptyList()
    }
    // ラック専用のスクロール反転（円盤の反転とは別）
    fun isRackReverseScroll(): Boolean = prefs.getBoolean("rack_reverse", false)
    fun setRackReverseScroll(v: Boolean) = prefs.edit().putBoolean("rack_reverse", v).apply()

    // レイアウト自由移動のオフセット（dp）
    fun getClockOffsetXDp(): Float = prefs.getFloat("clock_offset_x", -3.51f)
    fun getClockOffsetYDp(): Float = prefs.getFloat("clock_offset_y", -24.98f)
    fun setClockOffset(x: Float, y: Float) = prefs.edit().putFloat("clock_offset_x", x).putFloat("clock_offset_y", y).apply()
    // 1行歌詞パーツの位置（未保存なら時計の位置＋70dp下を初期値にする）
    fun getLyricsLineOffsetXDp(): Float = prefs.getFloat("lyrics_line_offset_x", Float.NaN).let { if (it.isNaN()) getClockOffsetXDp() else it }
    fun getLyricsLineOffsetYDp(): Float = prefs.getFloat("lyrics_line_offset_y", Float.NaN).let { if (it.isNaN()) getClockOffsetYDp() + 70f else it }
    fun setLyricsLineOffset(x: Float, y: Float) = prefs.edit().putFloat("lyrics_line_offset_x", x).putFloat("lyrics_line_offset_y", y).apply()
    // 複数行歌詞パーツの位置（土台の基準点からのオフセット。初期値は従来の表示位置）
    fun getLyricsMultiOffsetXDp(): Float = prefs.getFloat("lyrics_multi_offset_x", 0f)
    fun getLyricsMultiOffsetYDp(): Float = prefs.getFloat("lyrics_multi_offset_y", 117f)
    fun setLyricsMultiOffset(x: Float, y: Float) = prefs.edit().putFloat("lyrics_multi_offset_x", x).putFloat("lyrics_multi_offset_y", y).apply()
    fun getDiscOffsetX(): Float = prefs.getFloat("disc_offset_x", 0f)
    fun getDiscOffsetY(): Float = prefs.getFloat("disc_offset_y", 0f)
    fun setDiscOffset(x: Float, y: Float) = prefs.edit().putFloat("disc_offset_x", x).putFloat("disc_offset_y", y).apply()

    // オーバーレイ編集（5回タップ）で決めた表示位置・サイズ
    fun getOverlayPvOffsetX(): Float = prefs.getFloat("overlay_pv_offset_x", 0f)
    fun getOverlayPvOffsetY(): Float = prefs.getFloat("overlay_pv_offset_y", 0f)
    fun setOverlayPvOffset(x: Float, y: Float) = prefs.edit().putFloat("overlay_pv_offset_x", x).putFloat("overlay_pv_offset_y", y).apply()
    fun getOverlayPvW(): Float = prefs.getFloat("overlay_pv_w", 0f)
    fun getOverlayPvH(): Float = prefs.getFloat("overlay_pv_h", 0f)
    fun setOverlayPvGeometry(x: Float, y: Float, w: Float, h: Float) = prefs.edit()
        .putFloat("overlay_pv_offset_x", x).putFloat("overlay_pv_offset_y", y)
        .putFloat("overlay_pv_w", w).putFloat("overlay_pv_h", h).apply()
    fun getHeaderOffsetY(): Float = prefs.getFloat("header_offset_y", 0f)
    fun setHeaderOffsetY(v: Float) = prefs.edit().putFloat("header_offset_y", v).apply()
    fun getArtHealVersion(): Int = prefs.getInt("art_heal_version", 0)
    fun setArtHealVersion(v: Int) = prefs.edit().putInt("art_heal_version", v).apply()
    fun getDateOffsetX(): Float = prefs.getFloat("date_offset_x", 40.40f)
    fun getDateOffsetY(): Float = prefs.getFloat("date_offset_y", -26.56f)
    fun setDateOffset(x: Float, y: Float) = prefs.edit().putFloat("date_offset_x", x).putFloat("date_offset_y", y).apply()
    fun getBatteryOffsetX(): Float = prefs.getFloat("battery_offset_x", -2.31f)
    fun getBatteryOffsetY(): Float = prefs.getFloat("battery_offset_y", 70.73f)
    fun setBatteryOffset(x: Float, y: Float) = prefs.edit().putFloat("battery_offset_x", x).putFloat("battery_offset_y", y).apply()
    fun getSecondsOffsetX(): Float = prefs.getFloat("seconds_offset_x", 43.34f)
    fun getSecondsOffsetY(): Float = prefs.getFloat("seconds_offset_y", 46.20f)
    fun setSecondsOffset(x: Float, y: Float) = prefs.edit().putFloat("seconds_offset_x", x).putFloat("seconds_offset_y", y).apply()
    fun getLayoutScale(key: String): Float = prefs.getFloat(
        "layout_scale_$key",
        when (key) {
            "date" -> 0.776f
            "battery" -> 1.271f
            "seconds" -> 0.964f
            else -> 1f
        }
    )
    fun setLayoutScale(key: String, v: Float) = prefs.edit().putFloat("layout_scale_$key", v).apply()
    fun getPvOffsetXDp(): Float = prefs.getFloat("pv_offset_x", 0f)
    fun setPvOffsetX(v: Float) = prefs.edit().putFloat("pv_offset_x", v).apply()
    fun getPvWidth(): Float = prefs.getFloat("pv_width", Float.NaN)
    fun setPvWidth(v: Float) = prefs.edit().putFloat("pv_width", v).apply()
    fun getPvHeight(): Float = prefs.getFloat("pv_height", Float.NaN)
    fun setPvHeight(v: Float) = prefs.edit().putFloat("pv_height", v).apply()
    fun getTonearmScale(): Float = prefs.getFloat("tonearm_scale", 1f)
    fun setTonearmScale(v: Float) = prefs.edit().putFloat("tonearm_scale", v).apply()
    fun getTonearmStyle(): String = prefs.getString("tonearm_style", "auto") ?: "auto"
    fun setTonearmStyle(v: String) = prefs.edit().putString("tonearm_style", v).apply()
    fun getCassetteStyle(): String = prefs.getString("cassette_style", "clear") ?: "clear"
    fun setCassetteStyle(v: String) = prefs.edit().putString("cassette_style", v).apply()
    fun getPowerSaveMode(): String = prefs.getString("power_save_mode", "auto") ?: "auto"
    fun setPowerSaveMode(v: String) = prefs.edit().putString("power_save_mode", v).apply()
    fun isPowerSaveChargingExempt(): Boolean = prefs.getBoolean("power_save_charging_exempt", true)
    fun setPowerSaveChargingExempt(v: Boolean) = prefs.edit().putBoolean("power_save_charging_exempt", v).apply()
    fun isCharging(context: Context): Boolean {
        val intent = context.registerReceiver(null, android.content.IntentFilter(android.content.Intent.ACTION_BATTERY_CHANGED))
        val status = intent?.getIntExtra(android.os.BatteryManager.EXTRA_STATUS, -1) ?: -1
        return status == android.os.BatteryManager.BATTERY_STATUS_CHARGING || status == android.os.BatteryManager.BATTERY_STATUS_FULL
    }
    fun getPowerSaveBatteryThreshold(): Int = (prefs.getFloat("power_save_battery_threshold", 0f) * 100).toInt()
    fun setPowerSaveBatteryThreshold(v: Float) = prefs.edit().putFloat("power_save_battery_threshold", v).apply()
    fun batteryLevel(context: Context): Int {
        val intent = context.registerReceiver(null, android.content.IntentFilter(android.content.Intent.ACTION_BATTERY_CHANGED)) ?: return 100
        val level = intent.getIntExtra(android.os.BatteryManager.EXTRA_LEVEL, -1)
        val scale = intent.getIntExtra(android.os.BatteryManager.EXTRA_SCALE, -1)
        return if (level >= 0 && scale > 0) level * 100 / scale else 100
    }
    fun isAppIconHidden(): Boolean = prefs.getBoolean("app_icon_hidden", false)
    fun setAppIconHidden(v: Boolean) = prefs.edit().putBoolean("app_icon_hidden", v).apply()
    fun isDiscOutlineEnabled(): Boolean = prefs.getBoolean("disc_outline", true)
    fun setDiscOutlineEnabled(v: Boolean) = prefs.edit().putBoolean("disc_outline", v).apply()
    fun isLabelsWhilePlayingEnabled(): Boolean = prefs.getBoolean("labels_while_playing", false)
    fun setLabelsWhilePlayingEnabled(v: Boolean) = prefs.edit().putBoolean("labels_while_playing", v).apply()
    fun isDialOutlineEnabled(): Boolean = prefs.getBoolean("dial_outline", true)
    fun setDialOutlineEnabled(v: Boolean) = prefs.edit().putBoolean("dial_outline", v).apply()
    fun isPowerSaveNightEnabled(): Boolean = prefs.getBoolean("power_save_night", false)
    fun setPowerSaveNightEnabled(v: Boolean) = prefs.edit().putBoolean("power_save_night", v).apply()
    fun getPowerSaveNightStart(): Float = prefs.getFloat("power_save_night_start", 23f)
    fun setPowerSaveNightStart(v: Float) = prefs.edit().putFloat("power_save_night_start", v).apply()
    fun getPowerSaveNightEnd(): Float = prefs.getFloat("power_save_night_end", 7f)
    fun setPowerSaveNightEnd(v: Float) = prefs.edit().putFloat("power_save_night_end", v).apply()
    fun isNightTimeNow(): Boolean {
        val start = getPowerSaveNightStart().toInt()
        val end = getPowerSaveNightEnd().toInt()
        val hour = java.util.Calendar.getInstance().get(java.util.Calendar.HOUR_OF_DAY)
        return if (start <= end) hour in start until end else hour >= start || hour < end
    }
    fun isPowerSaveActive(context: Context): Boolean {
        if (isPowerSaveChargingExempt() && isCharging(context)) return false
        if (isPowerSaveNightEnabled() && isNightTimeNow()) return true
        val threshold = getPowerSaveBatteryThreshold()
        if (threshold > 0 && batteryLevel(context) <= threshold) return true
        return when (getPowerSaveMode()) {
            "on" -> true
            "auto" -> {
                val pm = context.getSystemService(Context.POWER_SERVICE) as? android.os.PowerManager
                pm?.isPowerSaveMode == true
            }
            else -> false
        }
    }
    // 設定画面からレイアウト編集モードを開くための一時フラグ
    fun requestLayoutEdit() = prefs.edit().putBoolean("layout_edit_request", true).apply()
    fun isLayoutEditRequested(): Boolean = prefs.getBoolean("layout_edit_request", false)
    fun clearLayoutEditRequest() = prefs.edit().putBoolean("layout_edit_request", false).apply()
    fun requestOpenLyrics() = prefs.edit().putBoolean("open_lyrics_request", true).apply()
    fun isOpenLyricsRequested(): Boolean = prefs.getBoolean("open_lyrics_request", false)
    fun clearOpenLyricsRequest() = prefs.edit().putBoolean("open_lyrics_request", false).apply()

    // ===== 設定バックアップ（読み仮名・お気に入り・フォルダを含む全設定をJSONへ） =====
    // --- 他社製ウィジェットの配置 ---

    fun exportAllJson(): String {
        val prefsObj = org.json.JSONObject()
        for ((k, v) in prefs.all) {
            val o = org.json.JSONObject()
            when (v) {
                is Boolean -> { o.put("t", "b"); o.put("v", v) }
                is Int -> { o.put("t", "i"); o.put("v", v) }
                is Long -> { o.put("t", "l"); o.put("v", v) }
                is Float -> { o.put("t", "f"); o.put("v", v.toDouble()) }
                is String -> { o.put("t", "s"); o.put("v", v) }
                is Set<*> -> { o.put("t", "set"); o.put("v", org.json.JSONArray(v.map { it.toString() })) }
                else -> continue
            }
            prefsObj.put(k, o)
        }
        return org.json.JSONObject().apply {
            put("app", "NissinGeppoLauncher")
            put("kind", "settings-backup")
            put("version", 1)
            put("prefs", prefsObj)
        }.toString()
    }

    fun importAllJson(text: String): Boolean {
        return try {
            val root = org.json.JSONObject(text)
            if (root.optString("kind") != "settings-backup") return false
            val prefsObj = root.getJSONObject("prefs")
            val e = prefs.edit()
            e.clear()
            val keys = prefsObj.keys()
            while (keys.hasNext()) {
                val k = keys.next()
                val o = prefsObj.getJSONObject(k)
                when (o.getString("t")) {
                    "b" -> e.putBoolean(k, o.getBoolean("v"))
                    "i" -> e.putInt(k, o.getInt("v"))
                    "l" -> e.putLong(k, o.getLong("v"))
                    "f" -> e.putFloat(k, o.getDouble("v").toFloat())
                    "s" -> e.putString(k, o.getString("v"))
                    "set" -> {
                        val arr = o.getJSONArray("v")
                        val s = mutableSetOf<String>()
                        for (i in 0 until arr.length()) s.add(arr.getString(i))
                        e.putStringSet(k, s)
                    }
                }
            }
            e.apply()
            true
        } catch (_: Exception) {
            false
        }
    }

    // フォント選択 ("default" = デフォルト, "receipt" = レシートフォント, "custom" = カスタムファイル)
    fun getFontChoice(): String = prefs.getString("font_choice", "lubrifont") ?: "lubrifont"
    fun setFontChoice(choice: String) = prefs.edit().putString("font_choice", choice).apply()

    // UIの英語・数字用フォント（M259）
    // --- 音楽アプリ固有（ライブラリ・再生数・DSP帯域拡張） ---
    fun addExcludedFolder(path: String) {
        val current = getExcludedFolders().toMutableSet()
        current.add(path)
        prefs.edit().putStringSet("excluded_folders", current).apply()
    }

    fun getBandwidthExtensionLevel(): Float = prefs.getFloat("bandwidth_extension_level", 0.5f)

    // お気に入り曲（ファイルパスの集合。M401でローカル曲分はDBと合成）
    /** 説明文を手動で選んだアーティスト（M488）: 自動取得で上書きしない */
    fun getManualDescArtists(): Set<String> =
        prefs.getStringSet("manual_desc_artists", emptySet()) ?: emptySet()

    fun isManualDescArtist(name: String): Boolean = name in getManualDescArtists()

    fun setManualDescArtist(name: String, manual: Boolean) {
        val cur = getManualDescArtists().toMutableSet()
        if (manual) cur.add(name) else cur.remove(name)
        prefs.edit().putStringSet("manual_desc_artists", cur).apply()
    }

    fun getFavoritePaths(): Set<String> {
        val base = (prefs.getStringSet("favorite_paths", emptySet()) ?: emptySet()).toMutableSet()
        try {
            libraryDb?.favoritePaths()?.let { base.addAll(it) }
        } catch (e: Exception) {
        }
        return base
    }

    /** お気に入りの登録順（新しい順。M479）: JSON配列でキーを保持する（パスにカンマが含まれても壊れない） */
    fun getFavoritePathsOrder(): List<String> {
        val raw = prefs.getString("favorite_paths_order", null) ?: return emptyList()
        return try {
            val arr = org.json.JSONArray(raw)
            (0 until arr.length()).map { arr.optString(it) }.filter { it.isNotBlank() }
        } catch (e: Exception) {
            emptyList()
        }
    }

    private fun setFavoritePathsOrder(order: List<String>) {
        try {
            val arr = org.json.JSONArray()
            order.forEach { arr.put(it) }
            prefs.edit().putString("favorite_paths_order", arr.toString()).apply()
        } catch (e: Exception) {
        }
    }

    fun setFavoritePath(path: String, favorite: Boolean) {
        // 登録順（新しい順）の記録（M479）: 登録は先頭へ、解除は除く。再登録は先頭へ繰り上がる
        val order = getFavoritePathsOrder().toMutableList()
        order.remove(path)
        if (favorite) order.add(0, path)
        setFavoritePathsOrder(order)
        val id = dbTrackIdByPath(path)
        if (id != null) {
            try {
                libraryDb?.updateUserData(id, isFavorite = favorite)
            } catch (e: Exception) {
            }
            val cur = (prefs.getStringSet("favorite_paths", emptySet()) ?: emptySet()).toMutableSet()
            if (cur.remove(path)) prefs.edit().putStringSet("favorite_paths", cur).apply()
            return
        }
        val cur = (prefs.getStringSet("favorite_paths", emptySet()) ?: emptySet()).toMutableSet()
        if (favorite) cur.add(path) else cur.remove(path)
        prefs.edit().putStringSet("favorite_paths", cur).apply()
    }

    fun getExcludedFolders(): Set<String> {
        return prefs.getStringSet("excluded_folders", emptySet()) ?: emptySet()
    }

    /** DB側の再生回数を重ねる（M401。DBが正） */
    private fun overlayDbPlayCounts(map: HashMap<String, Int>): Map<String, Int> {
        try {
            libraryDb?.playStatsByPath()?.forEach { (path, st) -> if (st.first > 0) map[path] = st.first }
        } catch (e: Exception) {
        }
        return map
    }

    /** DB側の最終再生日時を重ねる（M401。DBが正） */
    private fun overlayDbLastPlayed(map: HashMap<String, Long>): Map<String, Long> {
        try {
            libraryDb?.playStatsByPath()?.forEach { (path, st) -> if (st.second > 0L) map[path] = st.second }
        } catch (e: Exception) {
        }
        return map
    }

    fun getLastPlayedMap(): Map<String, Long> {
        val map = HashMap<String, Long>()
        try {
            val jsonStr = prefs.getString("play_history_json", null) ?: return overlayDbLastPlayed(map)
            val obj = JSONObject(jsonStr)
            val keys = obj.keys()
            while (keys.hasNext()) {
                val k = keys.next()
                map[k] = obj.optJSONObject(k)?.optLong("t", 0L) ?: 0L
            }
        } catch (e: Exception) {
        }
        return overlayDbLastPlayed(map)
    }

    fun getLibrarySortDescending(): Boolean = prefs.getBoolean("library_sort_descending", false)

    fun getLibrarySortMode(): String = prefs.getString("library_sort_mode", "title") ?: "title"
    // スリープタイマー: 終了時刻（epoch ms、0=無効）と選択中の分数

    fun getPlayCounts(): Map<String, Int> {
        val map = HashMap<String, Int>()
        try {
            val jsonStr = prefs.getString("play_history_json", null) ?: return overlayDbPlayCounts(map)
            val obj = JSONObject(jsonStr)
            val keys = obj.keys()
            while (keys.hasNext()) {
                val k = keys.next()
                map[k] = obj.optJSONObject(k)?.optInt("c", 0) ?: 0
            }
        } catch (e: Exception) {
        }
        return overlayDbPlayCounts(map)
    }

    fun getRepeatMode(): Int = prefs.getInt("repeat_mode", 0)

    fun isBandwidthExtensionEnabled(): Boolean = prefs.getBoolean("bandwidth_extension", false)

    fun isShuffleEnabled(): Boolean = prefs.getBoolean("shuffle_enabled", false)

    fun recordPlay(packageName: String) {
        // ローカル曲（キーがファイルパス）はDBへ、外部再生（ext|...）は従来のJSONへ（M401）
        val id = dbTrackIdByPath(packageName)
        if (id != null) {
            try {
                libraryDb?.incrementPlay(id, System.currentTimeMillis())
            } catch (e: Exception) {
            }
            return
        }
        try {
            val jsonStr = prefs.getString("play_history_json", null)
            val obj = if (jsonStr != null) JSONObject(jsonStr) else JSONObject()
            val entry = obj.optJSONObject(packageName) ?: JSONObject()
            entry.put("c", entry.optInt("c", 0) + 1)
            entry.put("t", System.currentTimeMillis())
            obj.put(packageName, entry)
            prefs.edit().putString("play_history_json", obj.toString()).apply()
        } catch (e: Exception) {
        }
    }

    fun removeExcludedFolder(path: String) {
        val current = getExcludedFolders().toMutableSet()
        current.remove(path)
        prefs.edit().putStringSet("excluded_folders", current).apply()
    }

    // ライブラリの並び替え基準 ("title" = 曲名, "artist" = アーティスト, "album" = アルバム)

    fun setBandwidthExtensionEnabled(v: Boolean) {
        prefs.edit().putBoolean("bandwidth_extension", v).apply()
        BandwidthExtensionConfig.enabled = v
    }

    fun setBandwidthExtensionLevel(v: Float) {
        prefs.edit().putFloat("bandwidth_extension_level", v).apply()
        BandwidthExtensionConfig.level = v
    }

    // ===== カラオケ系DSP（ボーカルキャンセル／カセット）と再生チューニング、ビットパーフェクト =====

    fun isVocalCancelEnabled(): Boolean = prefs.getBoolean("vocal_cancel", false)

    fun setVocalCancelEnabled(v: Boolean) {
        prefs.edit().putBoolean("vocal_cancel", v).apply()
        VocalCancelConfig.enabled = v
    }

    fun getVocalCancelLevel(): Float = prefs.getFloat("vocal_cancel_level", 1.0f) // M537: 既定値を実測の自然な設定へ

    fun setVocalCancelLevel(v: Float) {
        prefs.edit().putFloat("vocal_cancel_level", v).apply()
        VocalCancelConfig.level = v
    }

    fun getVocalCancelWidth(): Float = prefs.getFloat("vocal_cancel_width", 0.48f)

    fun setVocalCancelWidth(v: Float) {
        prefs.edit().putFloat("vocal_cancel_width", v).apply()
        WideCenterConfig.width = v
    }

    fun getVocalCancelMidBoost(): Float = prefs.getFloat("vocal_cancel_mid_boost", 0.76f)

    fun setVocalCancelMidBoost(v: Float) {
        prefs.edit().putFloat("vocal_cancel_mid_boost", v).apply()
        VocalCancelConfig.midBoost = v
    }

    fun getVocalCancelHighCut(): Float = prefs.getFloat("vocal_cancel_high_cut", 0f)

    fun setVocalCancelHighCut(v: Float) {
        prefs.edit().putFloat("vocal_cancel_high_cut", v).apply()
        VocalCancelConfig.highCut = v
    }

    fun isInterludeBypassEnabled(): Boolean = prefs.getBoolean("interlude_bypass", false)

    fun setInterludeBypassEnabled(v: Boolean) {
        prefs.edit().putBoolean("interlude_bypass", v).apply()
        VocalCancelConfig.interludeBypass = v
    }

    // ローカル .lrc の無視リスト（M327: 違う曲の歌詞が割り当てられたファイル用）
    fun getIgnoredLocalLrc(): Set<String> = prefs.getStringSet("ignored_local_lrc", emptySet()) ?: emptySet()

    fun isLocalLrcIgnored(path: String): Boolean = getIgnoredLocalLrc().contains(path)

    fun setLocalLrcIgnored(path: String, ignored: Boolean) {
        val cur = getIgnoredLocalLrc().toMutableSet()
        if (ignored) cur.add(path) else cur.remove(path)
        prefs.edit().putStringSet("ignored_local_lrc", cur).apply()
    }

    fun getVocalBandLowHz(): Float = prefs.getFloat("vocal_band_low_hz", 400f)

    fun setVocalBandLowHz(v: Float) {
        prefs.edit().putFloat("vocal_band_low_hz", v).apply()
        VocalCancelConfig.bandLowHz = v
    }

    fun getVocalBandHighHz(): Float = prefs.getFloat("vocal_band_high_hz", 6000f)

    fun setVocalBandHighHz(v: Float) {
        prefs.edit().putFloat("vocal_band_high_hz", v).apply()
        VocalCancelConfig.bandHighHz = v
    }

    fun isCassetteModeEnabled(): Boolean = prefs.getBoolean("cassette_mode", false)

    fun setCassetteModeEnabled(v: Boolean) {
        prefs.edit().putBoolean("cassette_mode", v).apply()
        CassetteConfig.enabled = v
    }

    fun isPitch432Enabled(): Boolean = prefs.getBoolean("pitch_432", false)

    fun setPitch432Enabled(v: Boolean) {
        prefs.edit().putBoolean("pitch_432", v).apply()
        Pitch432Config.enabled = v
    }

    fun getCassetteLevel(): Float = prefs.getFloat("cassette_level", 0.5f)

    fun setCassetteLevel(v: Float) {
        prefs.edit().putFloat("cassette_level", v).apply()
        CassetteConfig.level = v
    }

    // ===== 音量調整DSP（ノーマライズ／コンプレッサー） =====

    fun isNormalizeEnabled(): Boolean = prefs.getBoolean("normalize", false)

    fun setNormalizeEnabled(v: Boolean) {
        prefs.edit().putBoolean("normalize", v).apply()
        NormalizeConfig.enabled = v
    }

    fun isCompressorEnabled(): Boolean = prefs.getBoolean("compressor", false)

    fun setCompressorEnabled(v: Boolean) {
        prefs.edit().putBoolean("compressor", v).apply()
        CompressorConfig.enabled = v
    }

    fun getCompressorLevel(): Float = prefs.getFloat("compressor_level", 0.5f)

    fun setCompressorLevel(v: Float) {
        prefs.edit().putFloat("compressor_level", v).apply()
        CompressorConfig.level = v
    }

    fun isEnhancerEnabled(): Boolean = prefs.getBoolean("enhancer", false)

    fun setEnhancerEnabled(v: Boolean) {
        prefs.edit().putBoolean("enhancer", v).apply()
        EnhancerConfig.enabled = v
    }

    // 圧縮音源（300kbps以下）でエンハンサーを自動で有効化するか（M211）
    fun isEnhancerAutoCompressed(): Boolean = prefs.getBoolean("enhancer_auto_compressed", false)

    fun setEnhancerAutoCompressed(v: Boolean) {
        prefs.edit().putBoolean("enhancer_auto_compressed", v).apply()
    }

    fun getEnhancerLevel(): Float = prefs.getFloat("enhancer_level", 0.5f)

    fun setEnhancerLevel(v: Float) {
        prefs.edit().putFloat("enhancer_level", v).apply()
        EnhancerConfig.level = v
    }

    fun isSurroundEnabled(): Boolean = prefs.getBoolean("surround", false)

    fun setSurroundEnabled(v: Boolean) {
        prefs.edit().putBoolean("surround", v).apply()
        SurroundConfig.enabled = v
    }

    fun getSurroundLevel(): Float = prefs.getFloat("surround_level", 0.5f)

    fun setSurroundLevel(v: Float) {
        prefs.edit().putFloat("surround_level", v).apply()
        SurroundConfig.level = v
    }

    fun isVinylNoiseEnabled(): Boolean = prefs.getBoolean("vinyl_noise", false)

    fun setVinylNoiseEnabled(v: Boolean) {
        prefs.edit().putBoolean("vinyl_noise", v).apply()
        VinylNoiseConfig.enabled = v
    }

    fun getVinylNoiseLevel(): Float = prefs.getFloat("vinyl_noise_level", 0.5f)

    fun setVinylNoiseLevel(v: Float) {
        prefs.edit().putFloat("vinyl_noise_level", v).apply()
        VinylNoiseConfig.level = v
    }

    fun isAnalogAmpEnabled(): Boolean = prefs.getBoolean("analog_amp", false)

    fun setAnalogAmpEnabled(v: Boolean) {
        prefs.edit().putBoolean("analog_amp", v).apply()
        AnalogAmpConfig.enabled = v
    }

    fun getAnalogAmpLevel(): Float = prefs.getFloat("analog_amp_level", 0.5f)

    fun setAnalogAmpLevel(v: Float) {
        prefs.edit().putFloat("analog_amp_level", v).apply()
        AnalogAmpConfig.level = v
    }

    fun getPlaybackSpeed(): Float = prefs.getFloat("playback_speed", 1.0f)

    fun setPlaybackSpeed(v: Float) {
        prefs.edit().putFloat("playback_speed", v).apply()
        PlaybackTuningConfig.speed = v
    }

    fun getKeySemitones(): Int = prefs.getInt("key_semitones", 0)

    fun setKeySemitones(v: Int) {
        prefs.edit().putInt("key_semitones", v).apply()
        PlaybackTuningConfig.keySemitones = v
    }

    fun isBitPerfectEnabled(): Boolean = prefs.getBoolean("bit_perfect", false)

    // ===== PVオーバーレイ（対象ランチャーのホーム画面の上に出す） =====

    fun isPvOverlayEnabled(): Boolean = prefs.getBoolean("pv_overlay", false)

    fun setPvOverlayEnabled(v: Boolean) = prefs.edit().putBoolean("pv_overlay", v).apply()

    // ランチャー用オーバーレイの形式: "off"（なし）/"pv"（PV）/"line"（一行）/"multi"（複数行）。
    // 未設定のときは従来の pv_overlay トグルから導出する（オン→"pv"、オフ→"off"）
    fun getPvOverlayMode(): String {
        val m = prefs.getString("pv_overlay_mode", null)
        if (m != null) return m
        return if (isPvOverlayEnabled()) "pv" else "off"
    }

    fun setPvOverlayMode(v: String) {
        prefs.edit().putString("pv_overlay_mode", v).apply()
        setPvOverlayEnabled(v != "off")
    }

    /** オーバーレイをOFFにする前のモード（歌詞ページのメニューでONに戻すときに復元する） */
    fun getPvOverlayLastMode(): String = prefs.getString("pv_overlay_last_mode", "pv") ?: "pv"

    fun setPvOverlayLastMode(v: String) = prefs.edit().putString("pv_overlay_last_mode", v).apply()

    /** オーバーレイを表示する対象ランチャーのパッケージ名（空 = 現在のデフォルトホームアプリ） */
    fun getOverlayTargetLauncher(): String = prefs.getString("overlay_target_launcher", "") ?: ""

    fun setOverlayTargetLauncher(pkg: String) = prefs.edit().putString("overlay_target_launcher", pkg).apply()

    fun setBitPerfectEnabled(v: Boolean) {
        prefs.edit().putBoolean("bit_perfect", v).apply()
        BitPerfectConfig.enabled = v
    }

    fun setLibrarySortDescending(v: Boolean) = prefs.edit().putBoolean("library_sort_descending", v).apply()


    // ===== ランチャー版から移植した追加設定 =====

    fun setLibrarySortMode(mode: String) = prefs.edit().putString("library_sort_mode", mode).apply()

    fun setRepeatMode(mode: Int) = prefs.edit().putInt("repeat_mode", mode).apply()

    fun setShuffleEnabled(enabled: Boolean) = prefs.edit().putBoolean("shuffle_enabled", enabled).apply()

    // ホーム画面背景の不透明度 (暗さ)

}
