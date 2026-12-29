# 免蝦米輸入法

通用型 Android 輸入法，不內建字根表。匯入什麼字根表，它就是什麼輸入法。

開發目的：讓習慣嘸蝦米的人，在 Android 上有一支離線、精簡的輸入法。匯入你自己的字根表（`.lime` 或 `.cin` 格式）即可使用。本程式不附字根表，字根表請自行準備；與嘸蝦米官方無關。支援 Android 8.0 以上。

- 離線打字：不收集輸入內容，AndroidManifest 沒有 INTERNET 權限。
- 預測判定區：依已輸入編碼查字根表，算出下一顆可能的按鍵；可能的按鍵觸控判定區放大、不可能的縮小（鍵帽外觀不變），按偏一點也容易打對。
- QWERTY 鍵盤＋候選字列；空白鍵置中選第一個候選字，Enter 送出編碼原文，退格長按連刪。
- 中／英切換、符號頁（含中文標點）；中文與英文模式上方都有數字列。
- 英文模式長按字母輸入變音字母（如 á à â ã ç õ ñ），Shift 後為大寫版。
- 候選列右上麥克風：鍵盤內原地語音聽寫，文字直接上字（使用系統語音辨識服務，需麥克風權限；辨識服務的行為依裝置而定）。
- 左下鍵盤隱藏鍵；候選列右邊地球鍵切換其他輸入法。
- 中文模式打 `,,t`＋空白繁體、`,,c`＋空白簡體、`,,j`＋空白日文（假名與日文漢字），候選字依模式篩選。
- 支援藍牙／USB 實體鍵盤：中文模式字母進組字、空白選字、數字鍵選候選字、Ctrl+空白切中英。

字根表請自行準備，本程式不附任何字根表，沒有字根表就無法輸入中文。支援格式：`.lime`（`字根|文字|分數|基礎分數`）與 `.cin`。字根表請自行確認來源合法；字根表檔案的權利屬其原權利人所有，不得任意散布。

詳細安裝、匯入與更新方式見 [README.txt](README.txt)。

繁簡分類表衍生自 OpenCC 字典（Apache License 2.0）；日文漢字表為日本政府公布的常用漢字＋人名用漢字。

授權：[GPL-3.0](LICENSE)。打賞：https://ko-fi.com/shuhtaiwan

---

A generic Android IME with no built-in code table. Import a table, and it becomes that input method.

Why it exists: to give Boshiamy （嘸蝦米） users a minimal, offline IME on Android. Import your own code table (`.lime` or `.cin`) and type. No table is bundled — bring your own. Not affiliated with the official Boshiamy. Requires Android 8.0 or later.

- Offline typing: no input is collected, and the manifest declares no INTERNET permission.
- Predictive touch targets: based on the code typed so far, likely next keys get larger touch areas and unlikely ones shrink (key caps look unchanged), so slightly off-center taps still land right.
- QWERTY keyboard with a candidate bar; centered Space picks the first candidate, Enter sends the raw code, long-press Backspace deletes repeatedly.
- Chinese/English switching and a symbol page (with Chinese punctuation); a number row sits above both modes.
- Long-press letters in English mode for accented characters (á à â ã ç õ ñ), uppercase after Shift.
- Microphone at the top-right of the candidate bar: inline voice dictation that inserts text in place (uses the system speech recognition service and needs microphone permission; recognizer behavior depends on the device).
- Keyboard hide key at the bottom-left; globe key beside the microphone switches to another IME.
- In Chinese mode, `,,t`+Space is Traditional, `,,c`+Space is Simplified, `,,j`+Space is Japanese (kana and Japanese kanji); candidates are filtered by mode.

Bring your own code table; none is bundled, and Chinese input is not possible without one. Supported formats: `.lime` (`code|word|score|basescore`) and `.cin`. Make sure your table comes from a legitimate source; rights to table files belong to their respective owners and they must not be redistributed.

See [README.txt](README.txt) for installation, importing, and updating.

Traditional/Simplified character sets are derived from the OpenCC dictionaries (Apache License 2.0); the Japanese kanji set is the official joyo + jinmeiyo lists.

License: [GPL-3.0](LICENSE). Tip jar: https://ko-fi.com/shuhtaiwan

---

字根表を内蔵しない汎用 Android IME。字根表をインポートすれば、その入力方式になります。

開発目的：嘸蝦米（Boshiamy）に慣れた人が、Android で使えるオフラインのシンプルな IME を持てるようにすること。自分の字根表（`.lime` または `.cin`）をインポートすれば使えます。字根表は付属しません。嘸蝦米公式とは関係ありません。Android 8.0 以上に対応。

- オフライン入力：入力内容は収集されず、マニフェストに INTERNET 権限はありません。
- 予測タッチ判定：入力済みコードから次のキーを予測し、可能性の高いキーの判定範囲を広げ、低いキーを狭めます（キーの見た目は変わりません）。
- QWERTY キーボード＋候補バー。中央のスペースキーで第一候補を選択、Enter でコード原文を送信、バックスペース長押しで連続削除。
- 中英切替と記号ページ（中文標点を含む）。両モードの上部に数字列があります。
- 英語モードで文字を長押しするとアクセント付き文字（á à â ã ç õ ñ）を入力でき、Shift 後は大文字版になります。
- 候補バー右上のマイク：キーボード内でそのまま音声入力し、文字を直接挿入します（システムの音声認識サービスを使用し、マイク権限が必要です。認識の挙動は端末によります）。
- 左下にキーボード非表示キー。候補バー右側の地球キーで他の IME に切り替えられます。
- 中文モードで `,,t`＋スペースは繁体、`,,c`＋スペースは簡体、`,,j`＋スペースは日本語（仮名と日本の漢字）。候補はモードで絞り込まれます。

字根表は各自でご用意ください。本プログラムには含まれておらず、字根表なしでは中文入力はできません。対応形式：`.lime`（`コード|文字|スコア|基礎スコア`）と `.cin`。字根表の入手元が正当であることを各自で確認してください。字根表ファイルの権利は各権利者に帰属し、再配布はできません。

インストール、インポート、更新の詳細は [README.txt](README.txt) を参照してください。

繁簡の文字分類は OpenCC 辞書（Apache License 2.0）から派生。日本の漢字表は常用漢字＋人名用漢字の公式一覧です。

ライセンス：[GPL-3.0](LICENSE)。支援：https://ko-fi.com/shuhtaiwan
