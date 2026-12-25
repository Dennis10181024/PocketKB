# GCS 第一階段 Android 研究試玩候選

草稿，待人工審查。SELF_REVIEW。Git 基準為 `76c2ed0aee985a257d0fd55cc9dd815564aa9070`。依 #22 契約草案聯測，整合與另一人審查仍待完成。

## 手機試玩

使用內部 ARM64 測試機。請避開已有同套件試玩紀錄的手機，先備份紀錄。APK 僅在 Dennis 的本機 dist 保存，未上傳 GitHub。安裝後開啟「開始情境演練」→「演練設定」→「正式實驗模式」。清單會標示研究試玩，五場內容仍待審。關閉模式回到原包。捷運保留提醒與跳過，跳過不算完成。

1. 先在飛航模式且無模型下測試。點選後允許取消、改選與補充。按「確認行動」後鎖定首次選擇。正確直接看原理。錯誤或缺少核心步驟時，點一個想法，可改寫或清空，按送出。回應追問後，檢查執行的仍是初選。
2. 回看先前的情境與對話。離開前景再回來、關閉程式再開，核對反思草稿、回合與分數。無模型或略過仍看得到固定教材。回顧保留該次的回答。不要輸入個資。
3. 另以實機測 CPU、GPU 或自動回退、跳過等待、退出後晚到結果與耗時。問卷核對留在有權限的位置，不放在公開分支。

## 五場內容與測例

|劇本|主線變更|安全路線|一次失誤後補救|危急路線|
|---|---|---|---|---|
|學校地震|小維想離開座位，主震結束再遇餘震，集合與點名合併|6／100|7／71|5／35|
|宿舍火災|移除獨立電量題，依定位時點接應。另一翼出口仍以跨情境教材補充，未增加獨立撤離結局|6／100|7／66|3／15|
|低窪淹水|乾濕變化、自己的車與退路、樓層和通報，退水復電移至回顧|6／100|7／71|5／35|
|捷運|車廂到月臺、避開人流再到站外，區分親見及轉述|6／100|7／71|3／15|
|震後火災|停搖後的氣味、通道再判、煙封路及餘震|6／100|7／71|6／40|

欄內為合成路徑的選擇次數／引擎分數。補救、下坡與延誤分支會改變長度。未量測受試者完成時間。原始九包及網頁流程保留。執行 `node scripts/gcs-packs.js` 僅從五個原包衍生 guided 子目錄。請一併審查摘要、素材、來源與 routes.json 差異。原包不套用研究包摘要。重用原有圖格，按保留的決策 ID 對應。未走到的必要教材固定列在回顧，不依賴生成。實際教學成效與情境正確性待審。

## 重現與限制

- 在 android 目錄執行 `gradle --offline -PpocketkbParallelTrial=true :app:assembleDebug :app:testDebugUnitTest :app:assembleDebugAndroidTest`。Gradle 8.13，llama.cpp 本機版本 `45cac7ca703fb9085eae62b9121fca01d20177f6`。不提交原生依賴和簽章。
- JS 與 Kotlin 共用 15 條路徑，逐步核對決策、時鐘、結局和傷勢，並對照最後總分。Kotlin 每步存取後再繼續。未作每個欄位的窮舉等價證明。
- `node --test` 加上 online-coach/test 內全部 *.test.js 路徑。原包另跑 `node scripts/pack-lint --strict-narration`。研究包由 gcs-guided.test.js 及 ChoiceParityTest 檢查，未把原包 lint 的結果算給衍生包。
- Android 裝置測試用獨立唯讀 API 35 模擬器及 `com.pocketkb.android.dennisTrial.test/androidx.test.runner.AndroidJUnitRunner`，指定 com.pocketkb.android.ui.ChoiceScreenTest。恢復測例需另外以 `-e choiceRestart prepare`、強制停止測試 App、`-e choiceRestart verify` 執行。只對隔離的測試機操作。
- 模型採用替身或未載入回退。歷史以回合為單位存入本機續玩資料，未另建研究匯出。需人工檢查生成品質、各類追問與建議是否一致、畫面長度、長字級和 TalkBack。正式內容 Gate S 及研究 Gate R 未核准。

## 本次結果

- PASS（exit 0）Gradle 建置、JVM 103 項。Node 745 項、嚴格 pack-lint。
- PASS（各 exit 0）在 web-pwa 下以 node 執行 guided-browser-test.js、choice-browser-test.js、play-browser-test.js、rag-cache-browser-test.js、fire-app-test.js、fire-engine-test.js、scenario-engine-v3-test.js、scenario-v3-contract-test.js、step21-test.js。
- PASS（exit 0 且檢查 instrumentation 結果）ChoiceScreenTest 顯示 OK (15 tests)，含五場免鍵盤安全路線、八包補救、原版宿舍結局與重來。恢復測例另跑 prepare、verify 各 OK (1 test)，在學校地震第二題追問輸入草稿後強制停止，重開核對已鎖定的行動、歷史和未送出草稿。DrillResearchRoomTest 和 ModelDownloadDialogTest 合計 OK (7 tests)。早期重裝與恢復測試重疊導致程序中斷，該輪無效。最終串行重跑。
- PASS（exit 0）apksigner verify。com.pocketkb.android.dennisTrial，0.1.14-professor（15），arm64-v8a，90,325,786 bytes。SHA-256 為 `366832591bb2ce64214d233bda453c4f5817e4a17ccf2faa6c16eee34572ba82`。
- NOT RUN 全套真機、生成中強制停止、五場真人耗時、真實模型引導效果及獨立內容審查。BLOCKED 整合後 T12、T13–16。候選不代表已驗收。未修改 main、未自行合併。
