# 組員手機試玩驗證

## Android 0.1.4 回呼閃退修正

| 項目 | 結果 |
| --- | --- |
| 安裝包 | `dist/PocketKB-0.1.4-debug-arm64.apk` |
| 大小 | 58,721,734 位元組（約 58.72 MB） |
| 版本與相容性 | `0.1.4`，versionCode `5`，`com.pocketkb.android`，ARM64，Android API 26 以上 |
| 簽章 | `apksigner verify --verbose --print-certs` 通過 APK v2 驗證，與 0.1.3 使用相同憑證 |
| APK SHA-256 | `84a5fccf7e5da8f1d6b7113bf96e9e0e8fa40f089570b4d9f7ea3dd960a07fcc` |

0.1.3 的 ARM64 真機回報顯示，Gemma 推論已完成，但 LiteRT-LM 0.16.1 的 Flow 包裝層在 JNI 執行緒上的 `onDone()` 嘗試呼叫 `SendChannel.close$default`。本機 `javap` 確認，coroutines 1.10.2 將這個方法放在 `SendChannel$DefaultImpls`，因此發生 `NoSuchMethodError`。舊版的 `GemmaChoiceModel` 有兩處會進入該 Flow 方法。

0.1.4 的兩條生成路徑共用 `MessageCallback` 橋接。橋接會同步保護輸出與首字時間，只允許完成一次，並把輸出超限或呼叫失敗交還給協程。取消期間會通知原生端停止，若取消撞上請求註冊，則在註冊返回後處理。撰寫報告時已逐一檢查新編譯的 5 個 `GemmaChoiceModel` 類別檔。原始碼只有一處雙參數 `sendMessageAsync` 呼叫，位元碼只有 `MessageCallback` 的多載，Flow 呼叫與 `SendChannel.close$default` 呼叫均為 0。

| 驗證 | 結果 |
| --- | --- |
| Kotlin 單元測試 | 68／68 通過，含 8 個橋接測試。完成、錯誤與取消的並發測試各從獨立執行緒觸發並重複 32 次 |
| Android API 35 模擬器 | `ChoiceScreenTest` 7 項通過，重啟恢復另分兩階段通過；`DrillResearchRoomTest` 4 項與 `ChoiceModelTranslatedDeviceTest` 1 項通過 |
| 覆蓋安裝 | 模擬器分別從 0.1.1、0.1.2、0.1.3 覆蓋安裝到 0.1.4。三條路徑均保留 Room v3 原始列與模型目錄中的測試檔 |

在 `android` 設定既有 Android SDK 與 Gradle 快取路徑後，可用下列指令重跑 Kotlin 測試與建置。

```powershell
.\.tooling\gradle\gradle-8.13\bin\gradle.bat :app:testDebugUnitTest :app:assembleDebug :app:assembleDebugAndroidTest --offline --daemon '-Pksp.incremental=false'
```

透過模擬器確認的是覆蓋安裝與模型目錄保存。實際 2.59 GB 模型的載入與推論收尾仍待 ARM64 真機複測。請在覆蓋安裝後，載入已下載的模型並試一次宿舍火災教練與回顧問答，讓至少一次逾時回覆在背景跑到推論結束。

## Android 0.1.3 修正版（歷史驗證）

| 項目 | 結果 |
| --- | --- |
| 安裝包 | `dist/PocketKB-0.1.3-debug-arm64.apk` |
| 大小 | 58,705,350 位元組（約 58.71 MB） |
| 版本與相容性 | `0.1.3`，versionCode `4`，`com.pocketkb.android`，ARM64，Android API 26 以上 |
| 簽章 | `apksigner verify --verbose --print-certs` 通過 APK v2 驗證。0.1.1、0.1.2、0.1.3 的憑證 SHA-256 相同 |
| APK SHA-256 | `54ba895f2e3a6ff4357d5c60ec09519255fe64380df00b5f68572b2791883bc1` |

0.1.2 在匯出選擇題研究紀錄時移除了 `sessionId` 與 `requestId`，造成選擇題作答無法納入場次統計，逾時後完成的教練回覆也無法用同一請求追溯。0.1.3 的研究 JSONL 依原順序逐列匯出 Room 保存的原始內容，保留理由、問答、模型回覆與識別碼。請從「紀錄」重新匯出先前用 0.1.2 匯出過的場次。裝置效能 JSON 仍省略上述文字與識別碼。正式實驗的文字保存方式留待教授依知情同意書定案。

Wi-Fi 與有線網路可在確認下載後傳輸。行動網路需另外勾選同意。有線網路改走行動網路時，原下載會停止並保留已下載的部分，需重新確認才可續傳。這項切換以測試傳輸驗證，實際拔除有線網路與行動網路流量仍待真機測試。

| 驗證 | 結果 |
| --- | --- |
| Kotlin 單元測試 | 60／60 通過，包含有線網路切到行動網路後須重新同意才可續傳 |
| Android API 35 模擬器 | Room 4 項、選擇題 Compose 7 項、下載確認 Compose 2 項通過。另完成重啟恢復的準備與驗證兩階段 |
| 覆蓋安裝 | 0.1.1 → 0.1.3、0.1.2 → 0.1.3 各完成寫入與驗證。Room v3 原始列與研究 JSONL 逐列一致，效能 JSON 的欄位與測試文字均查核通過 |
| Node 回歸 | 457／457 通過 |
| 劇本檢查 | `node scripts/pack-lint --strict-narration` 通過 |
| 研究統計匯入 | `node scripts/metrics/index.js --out <輸出目錄> <合成JSONL>` 處理一筆 Android 選擇題作答，`sessions=1`、`ignored=0` |

## Android 0.1.2 修正版（歷史驗證）

| 項目 | 結果 |
| --- | --- |
| 安裝包 | `dist/PocketKB-0.1.2-debug-arm64.apk` |
| 大小 | 58,721,734 位元組（約 58.72 MB） |
| 版本 | `0.1.2`，versionCode `3` |
| App ID 與相容性 | `com.pocketkb.android`，ARM64，Android API 26 以上 |
| 簽章 | `apksigner verify --verbose --print-certs` 通過 APK v2 簽章驗證，與 0.1.1 的憑證 SHA-256 相同 |
| APK SHA-256 | `74a0165c9412738cd66737b5678568c762a9b02cc78540669a42a6e96acffc15` |

下載預設限已通過網路驗證的 Wi-Fi。行動網路需勾選流量同意才能下載，有線網路需確認。進度顯示百分比與已下載 MB，斷線時保留暫存檔供續傳，完整檔案仍須通過 SHA-256。單元測試覆蓋未同意拒絕行動網路、同意後允許、無網路拒絕，以及 Wi-Fi 中斷後保留暫存檔。Compose 測試驗證行動網路確認按鈕的啟用條件與無網路訊息。

Android API 35 模擬器先安裝 0.1.1，在 Room v3 寫入一筆只有 `drill_turns` 的測試場次。用 `adb install -r` 覆蓋安裝 0.1.2 後，逐字比對確認原紀錄保存，兩次補建只產生一筆摘要，並能讀取結局與分數。沒有時間欄位的舊場次會標示「時間未記錄（舊版補回）」。新場次從開始起就會更新摘要。兩種檔案可在回顧或「紀錄」匯出。Android 選擇題 JSONL 以一場一檔保留作答、計時、結局、分數等研究欄位，移除自由輸入、模型文本與場次及請求識別碼。原始 Room 資料供 App 回顧使用，舊版聊天的匯出格式沿用。

教練卡保留玩家選擇與理由，標示使用本地模型或系統預設回饋。Compose 測試在無模型時送出理由，確認畫面顯示理由、模型未載入的說明、預設回饋及「繼續看結果」。

### 0.1.2 測試結果與重現方式

| 測試 | 結果 |
| --- | --- |
| Node（`online-coach/test/*.test.js`） | 457／457 通過 |
| Web 邏輯測試 | 38／38 通過 |
| Kotlin 單元測試 | 59／59 通過，包含 JS／Kotlin 共用向量比對 |
| 嚴格劇本檢查 | `node scripts/pack-lint --strict-narration` 通過 |
| 模擬器一般回歸 | 24 項通過，包括 Compose 18 項、Room 4 項、轉譯裝置降級 1 項、本機連線 1 項。重啟案例另分兩階段執行 |
| 模擬器兩階段測試 | 0.1.1 寫入、0.1.2 覆蓋後讀取各 1 項；強制停止前準備、重新進入後恢復各 1 項，皆通過 |

在 `online-coach` 執行 Node 測試。

```powershell
$f = (Get-ChildItem test\*.test.js).FullName
node --test $f
```

在 `android` 設定現有 Android SDK 與 Gradle 快取路徑後執行單元測試，並建置兩份 APK。

```powershell
.\.tooling\gradle\gradle-8.13\bin\gradle.bat :app:testDebugUnitTest :app:assembleDebug :app:assembleDebugAndroidTest --offline --daemon '-Pksp.incremental=false'
```

安裝 App 與測試 APK 後，在隔離的 API 35 模擬器用以下指令執行裝置測試。連線回歸使用無金鑰的本機教練，並用 `adb reverse` 對應手機端的 5175 連接埠。

```powershell
$ui = 'com.pocketkb.android.ui'
$data = 'com.pocketkb.android.data'
$runner = 'com.pocketkb.android.test/androidx.test.runner.AndroidJUnitRunner'
$classes = "$ui.ChoiceScreenTest,$ui.ModelDownloadDialogTest,$data.DrillResearchRoomTest,$ui.ScenarioV3ContentTest,$ui.OnlineCoachEntryTest,$ui.OnlineCoachConnectionTest,$ui.ChoiceModelTranslatedDeviceTest"
adb shell am instrument -w -r -e class $classes -e pocketkbCheckTranslated true $runner
adb shell am instrument -w -r -e class "$ui.ChoiceScreenTest#resumesAfterForceStop" -e choiceRestart prepare $runner
adb shell am force-stop com.pocketkb.android
adb shell am instrument -w -r -e class "$ui.ChoiceScreenTest#resumesAfterForceStop" -e choiceRestart verify $runner
```

覆蓋安裝驗證先在 0.1.1 執行 `ChoiceHistoryUpgradeTest` 並傳入 `-e historyUpgrade seed`，保留 App 資料、覆蓋安裝 0.1.2 後以 `-e historyUpgrade verify` 重跑。

0.1.2 模擬器驗證使用測試傳輸與無模型流程。組員仍需在 ARM64 實機測試行動網路完整下載、斷線後續傳與完整檔案驗證，再切飛航模式驗證 Gemma 生成。以下 0.1.1 的實際下載紀錄保留供比較。

## Android 0.1.1 安裝包（歷史驗證）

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
