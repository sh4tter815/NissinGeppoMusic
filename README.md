# 🎵 日進月歩ミュージック (Nissin Geppo Music)

<p>
  <img src="images/top.jpg" width="100%">
</p>

[![Kotlin](https://img.shields.io/badge/Kotlin-2.0%2B-blue.svg)](https://kotlinlang.org)
[![Jetpack Compose](https://img.shields.io/badge/UI-Jetpack%20Compose-brightgreen.svg)](https://developer.android.com/jetpack/compose)
[![License](https://img.shields.io/badge/License-MIT-yellow.svg)](LICENSE)

無料で多機能のAndroid向け音楽プレーヤーアプリです。
ローカルファイルの再生はもちろん、他のストリーミングサービスへの横断検索、通知を取得することで他サービスの歌詞も見れます。
仮名のインデックスや読み仮名登録など、日本語に特化しています（現在はアプリも日本語のみ対応）。
2つの円盤を組み合わせた唯一無二のUIを目指しています。
姉妹アプリ「[日進月歩ランチャー](https://github.com/sh4tter815/NissinGeppoLauncher)」は同じようなUIを採用したランチャー（ホーム画面アプリ）です。ぜひご利用ください！

## 📥 インストール方法

APKファイルを用いてインストールします。[Releasesページ](https://github.com/sh4tter815/NissinGeppoMusic/releases) からダウンロードできます（app-debug.apk）。

> ⚠️ 注意: インストール時に「提供元不明のアプリ」に関する警告が表示される場合がありますが、説明文下にあるボタンで展開し、「このままインストール」を押して進めてください。ビルドによってはバグにより不安定なバージョンもあるので、自己責任でご利用ください。機種によっては、通知権限のアクセスに「制限付き設定」の有効化が求められる場合もあります。

<img src="images/section_install.jpg" width="100%">

## ✨ 主な機能

### 💿 アートワーク

アルバムジャケットがおしゃれに表示できます。CDやレコード盤、MDやUMDなど、さまざまなテーマを用意しています。

<img src="images/section_artwork.jpg" width="100%">

### 🖼 自動でサムネを背景に！

VocaDB, MusicBrainz, ニコニコ動画からミュージックビデオのサムネイルを自動取得し、背景として表示します（ヒットによっては低画質になったり、アルバムのジャケット画像になります）

<img src="images/section_thumb_bg.jpg" width="100%">

### 🎛 円盤UI

左の円盤が「カテゴリ」、右が「項目」となっています。（パソコンの階層をイメージすると、左が親、右が子になっています。）最初は慣れが必要ですが、慣れると片手で簡単に操作できます。

<img src="images/section_disc.jpg" width="100%">

### 🇯🇵 日本語に特化したインデックス

左の円盤インデックス（A〜Z／あ〜ん）をなぞると、項目の頭文字へジャンプできます。

<img src="images/section_japanese.jpg" width="100%">

### 🎤 歌詞

歌詞をLRCLIBやKugouから自動取得し、表示できます。ローカルファイルも、他のサービスも対応しています。文字PVのようにアニメーション表示も可能です。

<img src="images/section_lyrics.jpg" width="100%">

### ▶️ おすすめ・プレイリスト機能

手動のプレイリスト登録はもちろん、自動プレイリストが生成されます。未再生の曲やよく聴く曲、読み仮名を振っていない曲などが自動分類されます。再生TOP5ランキングも表示できます。

<img src="images/section_recommend.jpg" width="100%">

### 👤 充実したアーティスト情報

歌唱、作詞、作曲、マスタリング等クレジットを分けて表記できます。ボカロにありがちなfeat.表記からおさらば。それぞれが個別にアーティストとして登録されます。検索のしやすさはもちろん、アーティスト情報の閲覧も充実。（Wikipediaなどから自動取得できます）
取得データベースはボカロに特化！（VocaDBの情報を自動取得可能）

<img src="images/section_artist.jpg" width="100%">

### ✨ 充実した音質エフェクト

圧縮された音源を高音質化する機能を搭載、逆にアナログ風にチルい音にすることも可能。カラオケや音量調整可能も搭載。

<img src="images/section_audio.jpg" width="100%">

<img src="images/section_karaoke.jpg" width="100%">

## 🔊 対応形式・再生方法

- 対応形式: FLAC / MP3 / WAV / AAC（M4A）/ OGG
- 再生エンジンは Media3（ExoPlayer）。MediaSessionにも対応し、バックグラウンド再生が可能です。

端末内の音楽ファイルを自動で読み込みます（MediaStore対応）。Musicフォルダに入れるのがおすすめです。

## 🔤 フォントカスタマイズ

デフォルトフォントのほか、さまざまなフォントへの切り替えが可能です。UI、日本語歌詞、英語歌詞の3つを指定可能です。
好きなフォントファイル（.ttf / .otf）をインポートして使うこともできます。

<img src="images/section_font.jpg" width="100%">

## 📌 使い方

1. 初回起動時に、端末内のメディアへのアクセス許可を与えてください。
2. 下部のダイアルを長押しし、スライドさせてページを切り替えます（設定／再生中／ライブラリ／フォルダ）。
3. まずはライブラリで曲を選びましょう。

## 🛠 技術スタック

- 言語: Kotlin
- UI: Jetpack Compose
- 再生: Media3 ExoPlayer / MediaSession
- ライブラリ取得: MediaStore API

### 使用ライブラリ

- [Kuromoji](https://github.com/atilika/kuromoji)（Apache License 2.0）: 日本語の形態素解析・読み仮名推定
- [pinyin4j](https://github.com/belerweb/pinyin4j)（BSD License）: 中国語歌詞への拼音付与
- [JAudioTagger](https://github.com/jaudiotagger/jaudiotagger)（LGPL）: 音声ファイルのタグ編集

## 🤖 開発について

Kotlin未経験の作者が、生成AI（前半Gemini、後半Muse）を相棒に日々試行錯誤しながら開発しています。名前の通り、日々少しずつ、一歩ずつアップデートしていきます。

## 📄 ライセンス (License)

このプロジェクトは MIT License のもとで公開されています。ただし、全く同じ物を商用目的に再配布したり、特許の取得をしてこのリポジトリに危害が加わるようなことは一切禁じます。このコードを用いて開発する際は本リポジトリのリンクを表記していただくと嬉しいです。
