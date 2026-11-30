AI(Gemini)使ってます

# MC-TranslateMOD

Minecraft Java Edition (現行最新版 `26.3`) 向けの Fabric クライアント翻訳MODです。
手持ちの本(記入済みの本・本と羽根ペン)・書見台(`Lectern`)で開いた本のテキストを、Google Apps Script (GAS) ベースの翻訳API経由で翻訳表示できます。

## 対応環境
- **Minecraft Java Edition**: `26.3`
- **Fabric Loader**: `0.20.1` 以上
- **Fabric API**: `0.167.0+26.3`
- **ModMenu**: `21.0.1` (設定画面の利用に推奨)
- **Java**: `25` 以上

## 主な機能
- **ModMenu からの設定管理**:
  - 翻訳API URL (GAS WebアプリURL) の入力と接続テスト
  - 翻訳元言語の指定 (デフォルト: 「自動検出」)
  - 翻訳先言語の指定 (デフォルト: 「言語設定に従う」)
  - 検索機能付き言語選択画面・カスタム言語コード入力対応
  - 本を開いたときの自動翻訳 ON/OFF・次ページ先読み ON/OFF
  - チャットの自動翻訳 ON/OFF・チャット翻訳アイコン位置 (前 / 後 / なし)
- **本画面での翻訳表示 (`BookViewScreen` / `LecternScreen`)**:
  - `翻訳: ON` / `翻訳: OFF` ボタンで原文と翻訳をいつでも切り替え可能
  - `再翻訳` ボタンでキャッシュを消去して再取得
  - `翻訳設定` ボタンから本を閉じた後の戻り付きで設定画面へアクセス
  - 翻訳後の文章が14行を超える場合、マウスホイールや上下キーでスクロール表示に対応
- **チャットの翻訳・強制翻訳アイコン (`ChatComponent` / `ChatScreen`)**:
  - チャット自動翻訳が ON のとき、受信したチャットメッセージを非同期で翻訳しチャット履歴上で自動更新
  - チャット自動翻訳が OFF のときも、各メッセージの前または後に表示される翻訳アイコンをクリックすると強制翻訳 (翻訳済みやエラー時はキャッシュを破棄して強制再翻訳)
  - 翻訳済みアイコンにカーソルを合わせると原文プレビューを確認可能

## 翻訳API (Google Apps Script) の準備
[Google翻訳APIを無料で作る方法 (Qiita)](https://qiita.com/satto_sann/items/be4177360a0bc3691fdf) を参考に、Google Apps Script を作成してデプロイしてください。

1. [Google Apps Script](https://script.google.com/) で新規プロジェクトを作成し、`doGet(e)` を実装します。
   ```javascript
   // ADD: GAS Web App endpoint compatible with MC-TranslateMOD
   function doGet(e) {
       var p = e.parameter;
       var translatedText = LanguageApp.translate(p.text, p.source, p.target);
       var body = translatedText
           ? { code: 200, text: translatedText }
           : { code: 400, text: "Bad Request" };
       var response = ContentService.createTextOutput();
       response.setMimeType(ContentService.MimeType.JSON);
       response.setContent(JSON.stringify(body));
       return response;
   }
   ```
2. 「デプロイ」→「新しいデプロイ」→種類「ウェブアプリ」を選択し、**アクセスできるユーザーを「全員」** にしてデプロイします。
3. 発行された `/exec` で終わるURLをコピーし、Minecraft 内の ModMenu → `MC Translate MOD` → 設定画面の「翻訳API URL」欄に貼り付けて「接続テスト」→「保存して閉じる」を押します。

## ビルド方法
Java 25 (JDK 25) が必要です。

```powershell
$env:JAVA_HOME = 'C:\Program Files\Zulu\zulu-25'
.\gradlew.bat test build
```

ビルド後のMOD JARファイルは `build/libs/mctranslatemod-1.0.0.jar` に出力されます。
