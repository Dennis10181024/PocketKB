# PocketKB 組員試玩

**先填 [教練獨立驗收題組](docs/coach-holdout/holdout-reasons.csv)，再開 App。** 請依[填寫說明](docs/coach-holdout/README.md)另存自己的副本，保留原本的理由與預期結果。目前**只有宿舍火災**有選後教練回饋與回顧問答。情境及評分為研究試玩草稿。

## Android 手機

1. 請向主持人取得 `PocketKB-0.1.4-debug-arm64.apk`，或從共用工作區的 `dist/` 取得。需要 ARM64 手機、Android 8.0 以上。已裝 0.1.1、0.1.2 或 0.1.3 的手機請直接覆蓋安裝，保留既有演練紀錄與已下載的 **2.59 GB** 模型，無須重下載。更新後可在宿舍火災開場按「載入已下載的 Gemma 4 E2B」。從「檔案」或瀏覽器開啟 APK。若系統要求授權，到「安裝未知的應用程式」允許本次開檔的程式，返回 APK 安裝。確認檔案來自主持人。 [Android 側載說明](https://developer.android.com/distribute/marketing-tools/alternative-distribution)
2. 開啟「防災 Edge」，進入「開始情境演練」→「宿舍火災」。在開場按「下載或續傳 Gemma 4 E2B」。Wi-Fi 或有線網路下按「確認下載」。使用行動網路時，請先確認門號流量，再勾選流量同意並按「仍用行動網路下載」。從有線網路切到行動網路時，App 會先暫停，待你確認後才能續傳。檔案約 **2.59 GB**，建議至少保留 **6 GB** 可用儲存空間。以 20 Mbps 的實際下載速率估計約 17 分鐘，驗證與首次載入另計。下載時讓 App 保持開啟，可按「暫停下載」，回來從同一按鈕續傳。
3. 等「Gemma 4 E2B 已載入，可離線使用」後開始演練。模型通過 SHA-256 才會載入，保留在 App 內。已下載的模型可在開場按「載入已下載的 Gemma 4 E2B」。App 會檢查當下可用的 RAM，E2B 目前約需 3.13 GB 可用 RAM 才會嘗試載入。如果手機無法載入，教練顯示固定回饋，回顧問答仍可讀原文。 [Gemma 4 E2B 固定版本](https://huggingface.co/litert-community/gemma-4-E2B-it-litert-lm/blob/6e5c4f1e395deb959c494953478fa5cec4b8008f/gemma-4-E2B-it.litertlm)
4. 玩完且完成回顧提問後，按「匯出本場研究紀錄」與「匯出裝置資訊與效能紀錄」，存到「下載」。已離開回顧頁的話，進入底部「紀錄」，展開對應場次即可補匯出兩份檔案。若先前用 0.1.2 匯出過，請更新後從同一場次重新匯出研究紀錄。
   - **`pocketkb-choice.jsonl`** 依網頁版同樣的研究紀錄契約保留完整決策、計時、理由、問答、模型回覆及研究用場次與請求識別碼。請勿輸入姓名、電話、真實地址等個資，檔案請私下交給主持人。
   - **`pocketkb-device-performance.json`** 僅含手機型號、Android 版本、記憶體等裝置資訊和本場模型計時，省略對話文字及場次與請求識別碼。「演練設定」另可匯出只有裝置資訊的版本。

## iPhone 與其他手機

1. 手機與主持人的電腦連同一個 Wi-Fi。在電腦的專案資料夾執行 `.\start-play.bat --lan`，手機掃終端機的 QR code 或開啟它顯示的「手機網址」。主持人需保持試玩伺服器及區網連線。 [iPhone 網頁試玩細節](docs/IOS_WEB_PLAY_REPORT.md)
2. 選「宿舍火災」。一般區網 HTTP 網頁使用預設教練回饋，回顧問答顯示已檢索的原文與來源連結。請直接照畫面繼續。 [WebGPU 的安全連線條件](https://developer.mozilla.org/en-US/docs/Web/API/WebGPU_API)
3. 玩完按「下載試玩紀錄」，傳回 **`PocketKB-*.jsonl`**。iPhone 可在「檔案」App 的「下載」尋找。關閉頁面之前先匯出。

## 有獨立顯卡的筆電

1. 安裝 [Node.js LTS](https://nodejs.org/)，在專案目錄執行 `node scripts/prepare-rag-web-sdk.js` 準備 LiteRT-LM Web SDK，再雙擊 `start-play.bat`。用 Chrome 開終端機顯示的本機網址，預設為 `http://127.0.0.1:4173/play.html`。
2. 選「宿舍火災」，開場展開「準備本地模型」，首次下載約 **2.01 GB** 的 Web 模型。等顯示已載入後開始演練。固定使用同一個 Chrome 設定檔及本機網址，可重用模型快取。Chrome 需支援 WebGPU，並有足夠的記憶體與網站儲存空間。
3. 玩完試一次回顧提問，下載並傳回 **`PocketKB-*.jsonl`**。

網頁版試玩紀錄會保留決策、作答時間與結果，也可能含自由輸入原文及教練回覆。請避免輸入姓名、電話、真實地址等個資，只將指定檔案交給主持人。若要測回顧問答，請保留「正式實驗模式」關閉。
