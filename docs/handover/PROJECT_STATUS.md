# D. 目前專案進度（截至 2026-12-16 15:30 台北時間）

> 狀態標記：
> - **[實際完成]**：前任總指揮本次親自用指令驗證，或為前任總指揮親手完成的 commit。
> - **[據回報完成]**：Codex 回報完成，前任總指揮審查過報告，但沒有逐項重跑。
> - **[計畫完成]**：已排定、尚未開始。
> - **[尚未確認]**：沒有證據。

## 1. Git 狀態 [實際完成，2026-12-16 檢查]

- 目前分支：`codex/dennis-development`；HEAD `4ee4654`（2026-12-15 15:16 +0800），與 `origin/codex/dennis-development` 相同（**已 push**）。
- `main` 沒有動過（依規則）。分支共 64 個 commit。
- 未追蹤檔案：
  1. `docs/experiment/PocketKB_研究參與者知情同意書_送審草稿.docx`：Dennis 的檔案，**由 Dennis 自己決定要不要 commit**，不要動。
  2. 根目錄 `h-only fallback narration (live replay pending)"`：內容是 `less` 指令的說明頁，是 2026-11-22 某次 shell 指令打錯產生的**垃圾檔**。要刪除須經 Dennis 同意（device bash 預設不能刪，可改移到 `_to_delete/`）。
- 本次交接新增 `HANDOVER.md` 與 `docs/handover/*`，**尚未 commit**（依交接指令不 commit）。

## 2. 最近一次測試 [實際完成，2026-12-16]

| 測試 | 結果 |
|---|---|
| `cd online-coach && npm test` | 457/457 pass，約 8.6 秒 |
| `node online-coach/test/step52-parity.js` | exit 0 |
| `node scripts/pack-lint --strict-narration` | 自動檢查通過 |
| Web 36 項、Kotlin 57 項、Chrome 5 套、Compose 6 項 | [據回報完成] commit 4ee4654（`docs/PHONE_PLAYTEST_REPORT.md` 第 42 行） |
| 真機 Android | **[尚未確認]**，等組員回傳 |

## 3. 功能進度

### 已完成
| 功能 | 狀態 | 依據 |
|---|---|---|
| 情境包 schema v1、JS runtime、Kotlin runtime、parity | [據回報完成]＋本次 parity 通過 | 7cfbea1、9980bf1、step52 |
| 宿舍火災：手寫旁白 111 個 key、選項改寫 | [實際完成]（前任總指揮親寫） | c5f1cc4、2737e44、e3f8609 |
| 學校地震、低窪淹水、捷運突發騷動、震後火災：手寫旁白與選項 | [實際完成]（前任總指揮親寫，Codex 套用） | c499ce6、31d84b5、f80ffb8、e59147b |
| 旁白與選項寫作規範 | [實際完成] | ff08efa `docs/narration/STYLE_GUIDE.md` |
| 致命路線傷勢下限、下坡路線、部分給分 | [據回報完成] | e243530、6ae4f4e |
| 檢討 v2（逐題錯誤分析、逃生評分） | [據回報完成] | e0e4956、`docs/DEBRIEF_V2_REPORT.md` |
| 回顧問答 RAG（宿舍火災，Web＋Android） | [據回報完成] | 6a10f8c、3a88cfc、`docs/RAG_QA_REPORT.md` |
| 選後教練回饋（宿舍火災 4 個關鍵題，Web＋Android） | [據回報完成] | dc06e7b、d8a9d1c、`docs/COACH_FEEDBACK_REPORT.md` |
| 教練品質（Web＋RTX 5070） | [據回報完成] 開發題 20 句：17/20 採用生成；迷思 8/8 點破；既有 16 句 16/16；問答 5/5 | d8a9d1c |
| 教練獨立驗收工具 | [據回報完成] | `scripts/coach-holdout.js`、`docs/coach-holdout/` |
| AI 服務共用介面（給 Kaito） | [據回報完成] | `docs/AI_SERVICE_INTERFACE.md` |
| Android 試玩 APK 0.1.1（App 內下載模型、效能匯出、ABI 檢查） | [據回報完成]（模擬器）；APK 檔已存在 [實際完成] | 4ee4654 |
| Web 無 WebGPU 降級 | [據回報完成] | 4ee4654 |
| 無障礙（字級、高對比、讀屏） | [據回報完成] | f7cdb12 |
| 實驗文件草稿（程序、同意書、知識測驗、GSE、KSA） | [據回報完成]，**都是草稿** | fb958bc、9aaa9e4、`docs/experiment/` |
| RQ1 評估工具（50 題、匯出、比較） | [據回報完成]，**沒有真機數據** | `docs/RQ1_EVAL_PLAN.md` |
| 研究指標管線（以合成資料驗證） | [據回報完成] | bb9795c、`docs/METRICS_GUIDE.md` |

### 已實作、未驗證
- Android 真機上的 Gemma 載入、教練、回顧問答、效能（TTFT、tok/s、RAM）。
- iPhone 區網網頁版（組員實際體驗）。
- 教練對**組員獨立撰寫理由**的表現（holdout）。
- 2 則離題理由沒被教練指出（開發題 #17、#18），尚未修正。

### 進行中
- **組員試玩（2026-12-15 發出）**：Android 組員收到 APK、`holdout-reasons.csv`（空白）、`docs/coach-holdout/README.md` 與說明訊息。等待回傳：填好的 CSV、`pocketkb-choice.jsonl`、`pocketkb-device-performance.json`、手機型號、等待秒數、是否發燙或閃退。
- **Codex 目前沒有未完成任務**（最後一個任務 4ee4654 已完成並 push）。[實際完成：git 工作樹乾淨，只有上述兩個未追蹤檔]

### 尚未開始
- 學校地震、低窪淹水的教練回饋與「關鍵題」標記（目前只有宿舍火災有）。
- 學校地震、低窪淹水的回顧問答知識庫（目前只有 `kb/fire.json`）。
- 接上 Kaito 的知識庫（介面已定，實作未接）。
- RQ1 真機評估（Rouge-L、BLEU、TTFT、tok/s、RAM）。
- 正式實驗文件定稿、倫理審查。
- 高難度主題劇本（待教授決定）。

### 暫停／阻塞
- **教練 holdout 驗收**：等組員填 CSV。
- **RQ1 判讀**：等第一份 Android 效能紀錄。
- **實驗手機規格**：等 RQ1 數據。
- **多項實驗設計決定**：等教授（見 `PROJECT_CONTEXT.md` §7）。

### 已取消
| 工作 | 原因 |
|---|---|
| GPT 導演模式（自由輸入，雲端 GPT 即時演出） | 教授要求改選擇題＋手機本地 AI；GPT 會產生荒謬或不一致的內容（`docs/DIAGNOSIS*.md`）；API 額度用完 |
| 本地 AI 生成旁白或劇情 | 2B 模型品質與幻覺風險、實驗需要可重現；改成手寫固定旁白 |
| 自由輸入推進劇情（12/8 曾想恢復） | Dennis 12/8 最終決定維持選擇題 |
| Codex 依「感官詞＋字數下限」自動生成旁白 | 結果塞套句湊數；改成手寫＋重複句／6-gram 檢查 |
| 原定 9 個劇本全部做完 | 縮減為 5 大災種各 1 個高品質劇本；其餘 4 個保留為草稿 |
| 捷運攻擊列入正式實驗 | 方案 B 改用低窪淹水，捷運改為自主練習 |

## 4. 劇本狀態（`web-pwa/scenarios/choice/manifest.json`）

| 劇本 | 檔案 | manifest status | 用途 | 手寫旁白 | 教練 | RAG |
|---|---|---|---|---|---|---|
| 宿舍火災 | fire-dorm.json | pending_review | 正式實驗 | ✅ | ✅ | ✅ |
| 學校地震 | earthquake-school.json | pending_review | 正式實驗 | ✅ | ❌ | ❌ |
| 低窪淹水 | flood-low-home-draft.json | pending_review | 正式實驗 | ✅ | ❌ | ❌ |
| 板南線車廂突發騷動 | metro-attack-draft.json | practice_review | 自主練習（人為災害） | ✅ | ❌ | ❌ |
| 震後火災 | earthquake-fire-draft.json | practice_review | 自主練習（複合災害） | ✅ | ❌ | ❌ |
| 颱風停電、住家地震受困、山區土石流、堰塞湖下游 | *-draft.json | draft | 草稿，不列入交付 | ❌ | ❌ | ❌ |

`pending_review` 表示尚待人工（防災專業）審查，**不是已核可**。

## 5. 目前最迫切的事（依優先順序）

1. 收組員試玩資料 → 判讀 RQ1 真機效能 → 決定實驗手機規格。
2. 教練 holdout 驗收（Codex 跑，開發者不先看題目）。
3. 把教練回饋＋關鍵題擴充到學校地震、低窪淹水（正式實驗三劇本都要有）。
4. 跟教授確認實驗設計待決事項（分數顯示、前測、量表、倫理、手機、高難度主題）。
5. 實驗文件定稿。距離 2027 年 1 月實驗只剩約 2.5 週。
