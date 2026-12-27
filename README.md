# 免蝦米輸入法

通用型 Android 輸入法，不內建字根表。匯入什麼字根表，它就是什麼輸入法。為習慣嘸蝦米的人而做：離線、精簡，匯入你自己的字根表（`.lime` 或 `.cin` 格式）即可使用。字根表請自行準備，沒有字根表就無法輸入中文；與嘸蝦米官方無關。支援 Android 8.0 以上。

**下載 / Download / ダウンロード:** [GitHub Releases](https://github.com/Shuh-Taiwan/mianxiami-ime/releases/latest)

- 離線打字：不收集輸入內容，AndroidManifest 沒有 INTERNET 權限。（語音聽寫使用系統語音辨識服務，是否連網依裝置的辨識服務而定。）
- 預測判定區：依已輸入編碼查字根表，算出下一顆可能的按鍵；可能的按鍵觸控判定區放大、不可能的縮小（鍵帽外觀不變），按偏一點也容易打對。
- QWERTY 鍵盤＋候選字列；空白鍵置中選第一個候選字，Enter 送出編碼原文，退格長按連刪。
- 中／英切換、符號頁（含中文標點）；中文與英文模式上方都有數字列。
- 英文模式長按字母輸入變音字母（如 á à â ã ç õ ñ），Shift 後為大寫版。
- 候選列右上麥克風：鍵盤內原地語音聽寫，文字直接上字（需麥克風權限）。
- 左下鍵盤隱藏鍵。

支援格式：`.lime`（`字根|文字|分數|基礎分數`）與 `.cin`。字根表請自行確認來源合法；字根表檔案的權利屬其原權利人所有。

詳細安裝、匯入與更新方式見 [README.txt](README.txt)。

授權：[GPL-3.0](LICENSE)。打賞：https://ko-fi.com/shuhtaiwan

---

A generic Android IME with no built-in code table. Import a table, and it becomes that input method. Made for Boshiamy （嘸蝦米） users: minimal and offline, just import your own code table (`.lime` or `.cin`) and type. Bring your own table — Chinese input is not possible without one. Not affiliated with the official Boshiamy. Requires Android 8.0 or later.

- Offline typing: no input is collected, and the manifest declares no INTERNET permission. (Voice dictation uses the system speech recognition service; whether it goes online depends on the device's recognizer.)
- Predictive touch targets: based on the code typed so far, likely next keys get larger touch areas and unlikely ones shrink (key caps look unchanged), so slightly off-center taps still land right.
- QWERTY keyboard with a candidate bar; centered Space picks the first candidate, Enter sends the raw code, long-press Backspace deletes repeatedly.
- Chinese/English switching and a symbol page (with Chinese punctuation); a number row sits above both modes.
- Long-press letters in English mode for accented characters (á à â ã ç õ ñ), uppercase after Shift.
- Microphone at the top-right of the candidate bar: inline voice dictation that inserts text in place (microphone permission required).
- Keyboard hide key at the bottom-left.

Supported formats: `.lime` (`code|word|score|basescore`) and `.cin`. Make sure your table comes from a legitimate source; rights to table files belong to their respective owners.

See [README.txt](README.txt) for installation, importing, and updating.

License: [GPL-3.0](LICENSE). Tip jar: https://ko-fi.com/shuhtaiwan

---

字根表を内蔵しない汎用 Android IME。字根表をインポートすれば、その入力方式になります。嘸蝦米（Boshiamy）に慣れた人のために作られた、オフラインでシンプルな IME です。自分の字根表（`.lime` または `.cin`）をインポートすれば使えます。字根表は各自でご用意ください。字根表なしでは中文入力はできません。嘸蝦米公式とは関係ありません。Android 8.0 以上に対応。

- オフライン入力：入力内容は収集されず、マニフェストに INTERNET 権限はありません。（音声入力はシステムの音声認識サービスを使用し、オンラインかどうかは端末の認識サービスによります。）
- 予測タッチ判定：入力済みコードから次のキーを予測し、可能性の高いキーの判定範囲を広げ、低いキーを狭めます（キーの見た目は変わりません）。
- QWERTY キーボード＋候補バー。中央のスペースキーで第一候補を選択、Enter でコード原文を送信、バックスペース長押しで連続削除。
- 中英切替と記号ページ（中文標点を含む）。両モードの上部に数字列があります。
- 英語モードで文字を長押しするとアクセント付き文字（á à â ã ç õ ñ）を入力でき、Shift 後は大文字版になります。
- 候補バー右上のマイク：キーボード内でそのまま音声入力し、文字を直接挿入します（マイク権限が必要です）。
- 左下にキーボード非表示キー。

対応形式：`.lime`（`コード|文字|スコア|基礎スコア`）と `.cin`。字根表の入手元が正当であることを各自で確認してください。字根表ファイルの権利は各権利者に帰属します。

インストール、インポート、更新の詳細は [README.txt](README.txt) を参照してください。

ライセンス：[GPL-3.0](LICENSE)。支援：https://ko-fi.com/shuhtaiwan
