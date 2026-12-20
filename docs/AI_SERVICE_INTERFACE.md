# 口袋知識庫與本地 AI 共用介面

適用於宿舍火災的選後教練與回顧問答。Web 和 Android 使用相同契約，由各平台包裝本機程式。演練與災時引導可各自管理畫面、請求和會話。

## 知識庫

`KnowledgeProvider.retrieve(query, hazard, k)` 回傳依相關度排列、最多 `k` 個來源。Web 可回傳 Promise，Android 使用 suspend。現行 `fire` 的資料來自 `web-pwa/kb/fire.json`，Android 建置從 Web 同一檔複製，`DebriefRag` 負責本機字詞檢索。之後組員可替換檢索層。

每筆 JSON 有 `id`（穩定段落 ID）、`title`（來源標題）、`sourceUrl`（官方 HTTPS 頁面）、`text`（可離線讀取的精簡摘錄）。建議來源版本與索引版本另存於知識庫包的 manifest，Web 與 Android 使用同版本。模組需維持段落順序，畫面與提示詞中的 [1]、[2] 和 [3] 都依原順序編號。無命中回傳空陣列。回顧問答會顯示查無資料；教練則使用劇本本題資料與本機包的一段通用官方資料。

## 本地模型

`LocalAiService.generate({ type, prompt, passages, maxTokens, timeoutMs, requestId })` 回傳 `{ text, citations, latencyMs, ttftMs, tokensPerSec, model, failureReason }`（不可用的欄位可為空）。`type` 為 `coach` 或 `qa`；`citations` 是輸出中出現的來源編號，由呼叫端再驗證。功能端建立提示詞並另外傳遞本輪段落。服務將段落編號、標題和原文加入提示詞，教練先讀來源，再讀本題和玩家理由。呼叫端依同一組段落驗證回傳的引用。

- `status()` 是本機能力狀態，可對應可用、已下載待載入、未下載、不支援或不可用。Web 使用現有 LiteRT-LM 的可用性和快取檢查。Android 先查看模型選擇與檔案大小，首次載入會做 SHA-256 驗證及記憶體檢查。
- `cancel(requestId)` 只作用於該請求。Web 排隊等候共用引擎，Android 由 `ChoiceModelCoordinator` 序列化生成並共用已載入的模型。
- `failureReason` 由服務回報，例如 `model_unavailable`、`model_error`、`timeout`、`duplicate_request` 或 `cancelled`。Android 呼叫端取消 coroutine 也可能以 cancellation 結束。
- 教練的顯示期限為 8 秒。服務可同時提供內部 `late` Promise／Deferred；演練端先顯示固定回饋，收到晚到結果時另寫一筆研究紀錄。超過期限的結果不更新畫面、不推進劇情。JSON 匯出反映匯出當時已收到的紀錄。
- 演練端驗證簡體字、長度、引用、已知矛盾、教練劇透和人身批評。選後教練退回本題固定文字；回顧問答退回檢索段落原文。服務不決定選項、後果、分數與回顧內容。
- 採用生成回饋且玩家選了非正確選項時，教練卡另顯示「較安全的選擇」，直接取情境包正確選項原文，並以 `saferOptionText` 另存。使用固定回饋時，由固定文字交代這個做法。
- 選後教練先比對宿舍火災的已知迷思，保留命中的 `misconceptionIds`。生成須先交代選擇與理由的判斷，命中迷思時還須直接更正。首句不符或缺少對應更正時，使用固定回饋。固定文字優先顯示經確認的更正，再依篇幅接本題提示。回顧問答沿用原本的引用與格式契約。

請求以情境包、場次、嘗試次數、決策與出現次數對應到畫面；同一個 `requestId` 只屬於一次請求。跨入口共用的是資料與模型能力，各自保有自己的場景或災時資訊，查詢不讀取演練尚未發生的節點。

## 研究紀錄

Web 用試玩 JSONL 匯出，Android 用 Room 及同格式 JSONL。教練採 `coach_feedback`；晚到而有生成文字時追加 `coach_feedback_late`，用原 `requestId` 關聯。欄位涵蓋 `decisionId`、`occurrence`、`keyDecision`、`optionId`、`optionText`、`reason`、`skipped`、`reasonLength`、`reasonTimeMs`、`response`、`modelAnswer`、`validation`、`fallback`、`ttftMs`、`tokensPerSecond`、`totalMs`、`modelVersion`、`passageIds`。略過與設定為不詢問分別記為 `skipped` 與 `not_asked`。研究組分析時，以 `coach_feedback` 的 `response` 為實際顯示的回饋；晚到列只用於模型品質與延遲分析。紀錄包含自由輸入原文，正式收案時須讓知情同意文件反映實際資料項目。
