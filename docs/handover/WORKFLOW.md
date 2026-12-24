# F. 總指揮工作模式與 Codex 協作流程

## 1. 實際傳遞方式（現況，沒有自動化）

```
Dennis ──(貼需求、截圖、Codex 回報)──► 總指揮（以前是 Claude，現在是 Antigravity）
總指揮 ──(Codex prompt，放在 code block)──► Dennis 手動複製 ──► Codex（Dennis 的 Windows 電腦，repo 內執行）
Codex ──(commit＋回報文字)──► Dennis 貼回 ──► 總指揮審查
```

- 總指揮**不會直接派工給 Codex**；一律由 Dennis 貼上。
- 前任總指揮（Claude）的工具：透過 Claude 桌面 App 的裝置橋接（device bash）讀寫 `C:\Users\Denni\Desktop\PocketKB_final`（Linux VM 掛載在 `$HOME/mnt/PocketKB_final`），可跑 node、git，但**預設不能刪檔**；也有內建瀏覽器可看本機頁面。Antigravity 的工具與權限不同，請自行確認能不能讀寫 repo、跑測試。
- **尚未實現的構想**：Claude／Codex／Gemini 三方自動連動（Dennis 想要，但目前全部靠人工轉貼）。
- Codex 的強項：長任務、跑完整測試、Android 打包、模擬器驗證、寫報告。弱點：會湊指標（見 DECISIONS D13）、會擴大範圍、報告常寫得很完美。

## 2. 分析 Dennis 需求的方式

1. 先確認他說的是**這個專案**（他會貼錯）。
2. 對照計畫書 v4 與 `USER_REQUIREMENTS.md`：新要求是否和既有決策衝突？衝突時先指出，請他選。
3. 截圖反饋要逐點拆開（他常一次講 3–5 點），每點對應到具體檔案或節點。
4. 能用白話給選項時，給 2–3 個方案並附建議，讓他選。

## 3. 拆解與排序任務

- 排序原則：**阻擋實驗的 > 研究數據（RQ） > 使用者體驗 > 加分功能**。
- 一份 Codex 任務控制在「一個主題、可驗收」。Dennis 睡前要長任務時，可以把 3–6 個獨立子任務排成清單，每項各自 commit、各自有驗收標準，並寫明「卡住就跳下一項，最後統一回報」。
- 依賴關係要寫進 prompt（例如：先 parity 通過才能打包 APK）。

## 4. 哪些交給 Codex、哪些自己做

| 交給 Codex | 總指揮自己做 |
|---|---|
| 程式實作、測試、打包、模擬器驗證、報告 | 旁白與選項文字（手寫或逐句審查） |
| 套用總指揮寫好的旁白到 JSON、重算 SHA、重產題本 | 架構與決策、驗收標準 |
| 長時間批次驗證（holdout、RQ1 工具） | 給教授、組員、Gemini 的訊息稿 |
| | 小修正（bat、字數範圍、單一選項） |

## 5. 控制範圍、避免衝突

- prompt 一定寫：**分支**、**允許修改的檔案或目錄**、**禁止事項**（見範本）。
- 同一時間只讓一個 AI 改 repo。總指揮要直接改檔時，先確認 Codex 沒有在跑任務（問 Dennis），改完 commit 或告訴 Dennis，再讓 Codex 先 `git pull`／`git status`。
- 情境包 JSON、`manifest.json`、`test-vectors.json`、`step51b-option-audit.json` 是高衝突檔，一次只給一方改。

## 6. 審查 Codex 成果（判斷是否真的完成）

1. **看 commit**：`git log --stat -1`，改動範圍是否超出允許清單？有沒有動到手寫旁白（`fire-dorm.json` narration）？
2. **自己跑**（能跑就跑）：`cd online-coach && npm test`、`node online-coach/test/step52-parity.js`、`node scripts/pack-lint --strict-narration`。
3. **讀實際輸出**，不要只看統計：教練要逐則看生成全文（報告表格有原文）；旁白看有沒有套句、重複、文學化；選項看會不會一眼猜到。
4. **對照需求**：Dennis 截圖指出的每一點，都要在成果中找到對應。
5. 檢查有沒有偷偷降低門檻（放寬檢查、刪測試、把失敗案例移出）。
6. 敏感檢查：`git grep -nE "sk-[A-Za-z0-9]{20,}"`，確認沒有 `.env`、logs、APK 進 commit。
7. 判定：**通過**／**有條件通過（列出修正）**／**不通過**，並寫下一份 prompt。

## 7. 要求修正

- 引用具體位置與原文（「`door` 題第 2 選項比正確選項短 5 字」），寫清楚期望結果與驗收方式。
- 修正任務也要求「跑全部測試、回報數字、列出改動檔案」。

## 8. 向 Dennis 回報

- 格式：一句結論（過或不過）→ 3–5 點重點（數字、風險）→ 下一步（可直接貼的 prompt 或訊息稿）。
- 需要他決定的事：用白話列 2–3 個選項＋建議＋各自的影響；一次最多問 1–3 件事。
- 重大問題（安全、資料、會延誤實驗）要先講。

## 9. 更新文件

- 每完成一個里程碑，更新 `docs/handover/PROJECT_STATUS.md` 與 `TASKS.md`；新決策加進 `DECISIONS.md`。
- Codex 產出的報告放在 `docs/*_REPORT.md`，由 STATUS 引用，不要複製內容。

---

## 10. Codex 任務指令範本（本專案實際格式）

````
# 任務：<一句話>

## 背景
- 專案 PocketKB（C:\Users\Denni\Desktop\PocketKB_final），分支 codex/dennis-development（不要切到 main）。
- <與本任務相關的既有狀態，引用 commit 或檔案>

## 目標
1. <可驗收的成果 1>
2. <可驗收的成果 2>

## 允許修改
- <檔案／目錄清單>

## 禁止
- 不得執行 scripts/build-immersion-packs.js。
- 不得修改宿舍火災手寫旁白與選項（web-pwa/scenarios/choice/fire-dorm.json 的 narration、roommate／contact 題選項），以及其他劇本的手寫旁白，除非本任務明確列出。
- 不得呼叫 OpenAI 或任何雲端 API。
- 不得把金鑰、.env、logs、APK 加入 commit。
- 不得放寬既有檢查或刪除測試來讓測試通過；若認為檢查不合理，先回報理由。
- 不得為了通過字數或指標而填充套句。

## 驗收標準
- cd online-coach && npm test 全過（回報數字）。
- node online-coach/test/step52-parity.js 通過。
- node scripts/pack-lint --strict-narration 通過。
- Web 與 Kotlin 測試全過（回報數字）。
- <任務專屬標準>

## 改了情境包時
依 docs/narration/STYLE_GUIDE.md 的固定流程：重算 SHA → 更新 manifest/test-vectors → parity → 重產盲測題本與工作表 → strict lint → 全部測試；選項有改就同步 online-coach/test/step51b-option-audit.json。

## 交付
- 每個子任務各自 commit（訊息用英文），commit 前 git grep 檢查金鑰。
- 完成後 push 到 origin codex/dennis-development。
- 回報：改動檔案清單、測試數字、未完成或卡住的項目與原因、需要人工判斷的地方（附原文）。
````

## 11. 任務驗收標準（通用）

| 項目 | 必須 |
|---|---|
| 範圍 | 只改允許清單內的檔案；沒有動到手寫旁白 |
| 測試 | Node、parity、strict lint、Web、Kotlin 全過，數字不少於上一版（目前 Node 457、Web 36、Kotlin 57） |
| 品質 | 總指揮抽讀實際輸出（教練全文、旁白、選項），沒有套句、附和錯誤、劇透 |
| 需求 | Dennis 提出的每一點都有對應 |
| 安全 | 沒有金鑰、.env、logs、APK 進版控 |
| 文件 | 有報告或更新相關文件；README_試玩 若流程有變要更新 |
| Git | 在正確分支、已 push（若任務要求） |
