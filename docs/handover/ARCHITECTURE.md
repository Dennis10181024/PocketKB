# C. 技術架構

> 本文件是索引與總覽。細節以 repo 內既有文件為準，不重複抄寫：
> - 情境包格式與 DSL：`docs/OFFLINE_CHOICE_ARCHITECTURE.md`（標題寫「設計草案」，但 schema v1 已實作並在使用）
> - 本地 AI／知識庫介面：`docs/AI_SERVICE_INTERFACE.md`
> - 情境包撰寫：`docs/SCENARIO_PACK_AUTHORING.md`、`docs/narration/STYLE_GUIDE.md`
> - RAG：`docs/RAG_QA_SPEC.md`；教練：`docs/COACH_FEEDBACK_REPORT.md`
> - RQ1：`docs/RQ1_EVAL_PLAN.md`；手機試玩：`docs/PHONE_PLAYTEST_REPORT.md`

## 1. 一張圖

```
            ┌──────────── 情境包 JSON（schema v1，資料 DSL，無程式碼）────────────┐
            │ web-pwa/scenarios/choice/*.json  + manifest.json（SHA-256）          │
            └───────────────┬──────────────────────────────┬────────────────────┘
                            │ 同一份資料                     │ Android 建置時複製
             ┌──────────────▼───────────┐       ┌──────────▼────────────────────┐
             │ Web JS runtime（參考版）  │       │ Android Kotlin runtime（正式） │
             │ web-pwa/choice-runtime.js │◄─────►│ android/app/.../core          │
             │ choice-view.js, play.js   │ 共用  │ ChoiceViewModel, Compose UI    │
             └──────────────┬───────────┘ 測試  └──────────┬────────────────────┘
                            │ parity-v1.json / test-vectors.json │
             ┌──────────────▼───────────┐       ┌──────────▼────────────────────┐
             │ Gemma 4 E2B Web           │       │ Gemma 4 E2B Android            │
             │ @litert-lm/core 0.20.1    │       │ litertlm-android 0.16.1 (CPU) │
             │ 需 WebGPU（2.01 GB）       │       │ ChoiceModelCoordinator(Mutex) │
             └──────────────┬───────────┘       │ ChoiceModelStore（下載/SHA）   │
                            │                   └──────────┬────────────────────┘
                            └────────── 用途：①選後教練 ②回顧問答 RAG ──────────┘
                                        知識：web-pwa/kb/fire.json（DebriefRag 字詞檢索）
                                        未來換成 Kaito 的 KnowledgeProvider.retrieve()
```

**責任劃分（最重要）**：狀態機（情境包＋runtime）決定事實、後果、結局、分數。旁白是手寫固定文字。Gemma **只**負責：①選後對玩家理由的回饋 ②演練後回顧問答。Gemma 不決定選項、後果、分數、回顧內容，也不生成劇情或旁白。

## 2. 語言、框架、版本

| 部分 | 技術 | 版本／位置 |
|---|---|---|
| Android App（正式端） | Kotlin、Jetpack Compose、Room、Navigation、Coroutines | `android/app/build.gradle.kts`：compileSdk/targetSdk 36、minSdk 26、versionName 0.1.1、Compose BOM 2026.04.01、Room 2.8.4、coroutines 1.10.2、`com.google.ai.edge.litertlm:litertlm-android:0.16.1` |
| Android 模型 | `gemma-4-E2B-it.litertlm` | 2,588,147,712 bytes；固定版本 `litert-community/gemma-4-E2B-it-litert-lm@6e5c4f1e395deb959c494953478fa5cec4b8008f`；SHA-256 `181938105e0eefd105961417e8da75903eacda102c4fce9ce90f50b97139a63c`；App 內 Wi-Fi 下載＋續傳＋SHA 驗證；只在 ARM64 原生環境載入；約需 3.13 GB 可用 RAM 才嘗試載入 |
| Web PWA（參考版／iPhone 區網試玩／研究） | 原生 JS、Service Worker | `web-pwa/`；`play.html` 為選擇題演練入口 |
| Web 模型 | `gemma-4-E2B-it-web.litertlm`（2,008,432,640 bytes）、`@litert-lm/core@0.20.1` | 需 WebGPU；iPhone Safari 通常不能跑，會顯示固定回饋 |
| 試玩伺服器 | Node（`scripts/play-server.js`），`start-play.bat [--lan]` | Node ≥ 20.19 |
| 舊線上 GPT 教練（已停用） | `online-coach/`（server.js、director-engine.js） | 保留作為歷史與測試；**現在不呼叫** OpenAI |
| 測試 | `node --test`、自製 JS 測試、Gradle JVM 測試、Compose instrumented 測試、Playwright／Chrome 流程 | 見 §7 |
| 舊 iOS Swift 原型 | 根目錄 `PocketKBApp.swift`、`Models/`、`Views/`、`DesignTokens.swift` | 2026 年 3–4 月的早期原型，**已不使用** [推測] |

## 3. 目錄結構（只列重要的）

```
PocketKB_final/
├─ HANDOVER.md                ← 交接入口（本次新增）
├─ README.md / README_試玩.md ← 專案說明 / 組員試玩說明（最新）
├─ start-play.bat             ← 啟動 Web 試玩伺服器（CRLF、只用 ASCII）
├─ web-pwa/
│  ├─ scenarios/choice/       ← ★ 情境包（正式來源）、manifest、schema、parity 與測試向量
│  ├─ choice-runtime.js       ← JS 狀態機
│  ├─ choice-view.js / play.js← 選擇題 UI、教練卡、檢討頁
│  ├─ test-choice-coach.js    ← 教練輸出檢查
│  ├─ rag-qa.js / rag-web-model.js ← 回顧問答、Web Gemma 載入
│  ├─ kb/fire.json, coach-vectors.json, fire-vectors.json ← 火災知識段落與共用向量
│  └─ (fire-engine.js, scenario-engine-v3.js, online-coach.js… 早期版本，仍有測試)
├─ android/app/src/main/java/com/pocketkb/android/
│  ├─ ChoiceViewModel.kt, MainActivity.kt, PocketKbViewModel.kt
│  ├─ core/  (Kotlin 情境包 runtime)   ai/ (Gemma、DebriefRag、Rq1Evaluator)
│  ├─ data/  (Room)                    ui/ (Compose)
├─ scripts/
│  ├─ pack-lint               ← ★ 情境包檢查（node scripts/pack-lint --strict-narration）
│  ├─ narration-audit.js      ← 旁白角色字數範圍
│  ├─ create-blind-option-test.js, write-narration-worksheets.js ← 改旁白／選項後要重跑
│  ├─ coach-holdout.js        ← 教練獨立驗收
│  ├─ rq1-eval/, metrics/     ← RQ1 與研究指標工具
│  ├─ play-server.js          ← 試玩伺服器
│  └─ build-immersion-packs.js← ⛔ 禁止執行（會覆寫手寫旁白）
├─ online-coach/              ← 舊 GPT 導演與 Node 測試（457 項，npm test）
│  └─ test/step51b-option-audit.json ← 每個選項的文字/動作/語氣，改選項要同步
├─ docs/                      ← 規格、報告、實驗草稿（見 HANDOVER 索引）
│  ├─ narration/STYLE_GUIDE.md← ★ 旁白與選項寫作規範＋改動後固定流程
│  ├─ coach-holdout/          ← 教練獨立驗收題組
│  └─ experiment/             ← 程序、同意書、知識測驗、GSE、KSA 草稿
└─ dist/PocketKB-0.1.1-debug-arm64.apk ← 試玩 APK（gitignore，不進 GitHub）
```

## 4. 資料流與控制流程（一場演練）

1. 載入情境包 → 驗證 SHA-256（對 manifest）→ 語意驗證（ID、引用、可達性）。
2. 開場旁白 → 決策點（`decisions`，第一個 `when` 成立者）→ 玩家選一個選項。
3. **理由輸入**：關鍵題必填；非關鍵題可略過（正式實驗模式預設不問）。
4. **選後教練**：比對已知迷思（`misconceptionIds`）→ 呼叫 `LocalAiService.generate({type:'coach'})`，8 秒顯示期限 → 檢查（簡體字、長度、引用、已知矛盾、劇透、人身批評、首句判斷、迷思更正）→ 通過就顯示生成；否則顯示固定回饋。選錯且採用生成時，加顯示「較安全的選擇」（取情境包正確選項原文，存 `saferOptionText`）。晚到結果只寫研究紀錄。
5. 狀態機套用選項效果 → `beats`／`consequences`（missed／reckless／world）→ 下一題，或進入結局。致命路線先走 2 回合「下坡路線」再結束，傷勢有下限（一般中度、跳窗類重傷）。
6. 結局 → **檢討 v2**：逐題錯誤分析、逃生評分（決策 60＋結果 40＋受困應變最多 15，四捨五入，總分上限 100；致命路線上限 40）。細節見 `docs/DEBRIEF_V2_REPORT.md`。
7. **回顧問答**：玩家提問 → `KnowledgeProvider.retrieve()`（目前 `kb/fire.json` 字詞檢索）→ Gemma `type:'qa'` 帶引用 → 驗證引用；失敗就顯示檢索段落原文。
8. 匯出：研究紀錄 `pocketkb-choice.jsonl`；裝置效能 `pocketkb-device-performance.json`（不含對話文字與裝置識別碼）。

## 5. 外部服務與資料

- **無資料庫伺服器、無雲端 API**（正式流程）。Android 本機用 Room 存場次。
- 模型下載：Hugging Face（固定 revision）。只在 App 內 Wi-Fi 下載時連網。
- OpenAI API：只存在舊 `online-coach/`，額度已用完，**不使用**。
- 知識來源：官方 HTTPS 頁面（每段知識都附 `sourceUrl`）。

## 6. 環境變數與設定（只列名稱，不列值）

| 名稱 | 用途 |
|---|---|
| `OPENAI_API_KEY` | 舊線上教練用。存在 Windows 使用者環境變數。**現在不用，不得寫入任何檔案** |
| `POCKETKB_GPU_EVALUATION_FINISHED=1` | 執行 `scripts/coach-holdout.js` 前，確認同機沒有其他 GPU 工作 |
| `local.properties` | Android SDK 路徑（gitignore） |

## 7. 建置、執行、測試

| 項目 | 指令／方式 | 備註 |
|---|---|---|
| Web 試玩 | `start-play.bat`（本機）或 `start-play.bat --lan`（給同 Wi-Fi 手機） | 終端機會顯示網址與 QR code |
| Node 測試 | `cd online-coach && npm test`（即 `node --test test/*.test.js`） | **2026-12-16 前任總指揮親自執行：457/457 通過** |
| JS／Kotlin parity | `node online-coach/test/step52-parity.js` | 2026-12-16 親自執行：exit 0 |
| 情境包 lint | `node scripts/pack-lint --strict-narration` | 2026-12-16 親自執行：「自動檢查通過」 |
| Web 測試（36 項）、Chrome 流程（5 套） | `web-pwa/*-test.js`，Playwright | 依 Codex 回報（commit 4ee4654）通過，本次未重跑 |
| Kotlin（57 項）、Compose instrumented（6 項） | Android Studio／Gradle（`gradlew` 單元測試與 connected 測試） | 依 Codex 回報通過，本次未重跑；精確 task 名稱請讓 Codex 列出 |
| APK | Codex 以 Gradle 打包 debug ARM64 | `dist/PocketKB-0.1.1-debug-arm64.apk`，SHA-256 `55c7949c…53769`（全文見 `docs/PHONE_PLAYTEST_REPORT.md`） |
| 教練獨立驗收 | `node scripts/coach-holdout.js <題組.csv> <模型> <輸出前綴>`，再 `--score` | 需要 Chrome＋WebGPU＋本機 Web 模型，見 `docs/coach-holdout/README.md` |

**改旁白或選項之後的固定流程**（`docs/narration/STYLE_GUIDE.md`）：改 JSON → 重算 SHA-256 並更新 `manifest.json` 與 `test-vectors.json` → `node online-coach/test/step52-parity.js` → `node scripts/create-blind-option-test.js` 與 `node scripts/write-narration-worksheets.js` → `node scripts/pack-lint --strict-narration` → 全部測試。若有改選項，同步改 `online-coach/test/step51b-option-audit.json`。

## 8. 已知相容性、安全性、效能問題

- **Android 真機尚未實測 Gemma**：只在模擬器驗證下載。x86_64 模擬器原生載入會崩潰（已改成只在 ARM64 載入）；2 GB RAM 模擬器無法載入（會降級成固定回饋）。
- **iPhone**：Safari 多半沒有可用的 WebGPU → Web Gemma 不能跑 → 教練顯示固定回饋（正常行為）。Dennis 自己的手機是 iPhone。
- Web 版靠筆電 RTX 5070：TTFT 約 0.1 s，大多 1 秒內；**不能代表手機效能**。
- RQ1 的 Rouge-L／BLEU 評估工具已建置（`scripts/rq1-eval/`，50 題），尚未用真機跑。
- `.gitattributes`：情境包 JSON 強制 LF（SHA 以 checkout 位元組計算），`.bat` 強制 CRLF。Windows 上 autocrlf 會讓 git 把很多檔顯示成已修改 → 用 `git -c core.autocrlf=true …`。
- device bash（Linux VM 掛載 Windows 資料夾）上刪除預設被禁止，git 可能留下 `.lock` 檔。

## 9. 新任總指揮必讀程式碼（依序）

1. `web-pwa/scenarios/choice/fire-dorm.json`（看一個完整情境包長什麼樣）
2. `docs/OFFLINE_CHOICE_ARCHITECTURE.md` §1（schema 與 DSL）
3. `web-pwa/choice-runtime.js`（狀態機）
4. `web-pwa/choice-view.js`、`web-pwa/test-choice-coach.js`（教練卡與輸出檢查）
5. `docs/AI_SERVICE_INTERFACE.md`
6. `android/app/src/main/java/com/pocketkb/android/ai/`（ChoiceModelCoordinator、ChoiceModelStore、DebriefRag、Rq1Evaluator）
7. `scripts/pack-lint`、`scripts/narration-audit.js`
