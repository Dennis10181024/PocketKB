# 組員手機試玩驗證

## Android 安裝包

| 項目 | 結果 |
| --- | --- |
| 檔案 | `dist/PocketKB-0.1.1-debug-arm64.apk` |
| 大小 | 58,797,529 位元組（約 58.80 MB） |
| 版本 | `0.1.1`，versionCode `2` |
| App ID | `com.pocketkb.android` |
| CPU 與最低版本 | ARM64，Android API 26 |
| 簽章 | Debug APK，apksigner 驗證 v2 簽章通過 |
| SHA-256 | `55c7949c6d23f8d6aa83520ab9ba296ce0eff8c0a1caf20efcd622ee0cb53769` |

APK 在本機 `dist/`，由主持人交給組員。GitHub 分支提供原始碼與試玩說明。

## App 內模型下載

宿舍火災開場可直接下載或續傳 E2B。確認對話框顯示約 2.59 GB。App 綁定通過網路驗證的 Wi-Fi，續傳時比對 HTTP 位元組範圍，最後驗證 SHA-256，再將檔案移入可載入的位置。下載成功會嘗試載入 E2B；重新開 App 可手動載入已下載的檔案。公開固定版本的伺服器回傳 HTTP 206，總大小 2,588,147,712 位元組，與 App 內的 SHA-256 設定相符。 [LiteRT Community 的固定版本](https://huggingface.co/litert-community/gemma-4-E2B-it-litert-lm/blob/6e5c4f1e395deb959c494953478fa5cec4b8008f/gemma-4-E2B-it.litertlm)

Android API 35 模擬器以 App 畫面確認下載，暫停時留下 690,289 位元組，再從畫面按續傳。測試在 397.5 秒內完成，正式檔案為 2,588,147,712 位元組，App 已通過 SHA-256 才將暫存檔移入正式位置。2 GB RAM 的模擬器下載成功後顯示無法載入，保留固定回饋與原文查詢。模型由 App 的 Wi-Fi 流程取得；ADB 用於測試 APK 安裝與結果查核。

同一模型在 5 GB RAM 的 x86_64 模擬器嘗試原生載入時，測試程序崩潰。試玩 APK 現在先檢查裝置首選 ABI，只在原生 ARM64 環境載入 Gemma。後續的 x86_64 裝置測試確認直接降級，未啟動原生模型。 [Android ABI 順序](https://developer.android.com/reference/android/os/Build#SUPPORTED_ABIS)

真機驗收需使用組員的 ARM64 手機，確認首次安裝、Wi-Fi 下載、暫停或關掉 App 再續傳，以及驗證成功後切到飛航模式實際生成選後教練與回顧問答。請實測首次載入時間、記憶體是否足夠、TTFT、tokens/s、每則總時間，以及 8 秒時限下的教練退回次數。Android 版本或手機廠商的系統限制也由真機回報。

## Android 效能紀錄

從回顧頁的「匯出裝置資訊與效能紀錄」開啟 Android 的檔案儲存視窗。JSON 包含 App 版本、手機型號、Android 版本、總記憶體、匯出當下可用記憶體、本次 App 行程最近一次成功載入 E2B 的時間，以及本場的教練、回顧問答及逾時後才完成的生成。每則記錄 TTFT、tokens/s、總時間與該次生成使用的模型載入時間。未測到的欄位留空；逾時後完成的資料另有一列，分析回應數時需和原回合合併閱讀。「演練設定」匯出的版本只有裝置與模型載入資訊。

輸出由程式選取必要欄位，省略理由、問題、回覆、試玩場次 ID、請求 ID、帳號、裝置識別碼與網路資料。組員需另匯出本場試玩 JSONL。 [Android 檔案選擇器說明](https://developer.android.com/training/data-storage/shared/documents-files)

## 手機網頁退路

用 Chrome 以 402 × 874 的手機尺寸造訪區網 HTTP，停用 GPU 並停用 WebGPU API。宿舍火災可開始、選擇、填理由並完成演練。教練卡顯示「此裝置無法執行本地模型，以下為預設回饋」，回顧問答呈現被檢索到的官方摘錄及來源連結。另外用假的 GPU 記憶體不足錯誤驗證相同的降級判定。 [WebGPU 的安全連線條件](https://developer.mozilla.org/en-US/docs/Web/API/WebGPU_API)

- [手機教練降級畫面](phone-playtest-screens/lan-coach.png)
- [手機回顧原文檢索畫面](phone-playtest-screens/lan-knowledge.png)

## 回歸

Node 457 項、Web 36 項、Kotlin 57 項、五套 Chrome 流程、Android 模擬器 Compose 六項，以及轉譯裝置降級測試通過。Compose 回歸也核對檔案選擇器寫出的 JSON 含效能資料，且省略對話和請求識別碼。嚴格 pack-lint 和 JS／Kotlin 共用向量一致。宿舍火災手寫旁白與選項原樣保留，測試未使用 OpenAI API。
