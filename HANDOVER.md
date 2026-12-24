# PocketKB 交接入口

> 交接人：Claude（前任專案總指揮）→ 接任：Google Antigravity
> 交接日期：2026-12-16（台北時間）
> Git：分支 `codex/dennis-development`，HEAD `4ee4654`（已 push）。本交接文件**尚未 commit**，由 Dennis 決定何時 commit。
> 本文件不含任何密碼、API 金鑰或憑證。

## 30 秒摘要

PocketKB 是國科會大專生計畫〈結合離線 RAG 口袋知識庫的災難情境對話演練以提升防災韌性〉的實作。手機離線 App 提供災難情境**選擇題**演練。每題選完，玩家打字說明理由，手機上的 **Gemma 4 E2B**（LiteRT-LM）立即回饋；劇情照原選擇推進，走到分級結局；最後有檢討、逃生評分與離線 RAG 回顧問答。狀態機與手寫旁白負責劇情事實，AI 只負責回饋與問答。

現況：宿舍火災功能完整（手寫旁白＋教練＋RAG）。Android 試玩 APK 0.1.1 已在 12/15 交給組員做第一次真機測試，**正在等組員回傳資料**。學校地震、低窪淹水（正式實驗用）還沒有教練與 RAG。距離計畫書規定的系統完成日（2027-01-02）約 2.5 週。

## 閱讀順序

| 順序 | 檔案 | 內容 | 預估時間 |
|---|---|---|---|
| 1 | `docs/handover/LEADER_INSTRUCTIONS.md` | 你的角色、權限、規範 | 5 分 |
| 2 | `docs/handover/PROJECT_CONTEXT.md` | 專案背景、計畫書重點、人、限制、待決需求（A） | 10 分 |
| 3 | `docs/handover/USER_REQUIREMENTS.md` | Dennis 的要求與偏好（B） | 10 分 |
| 4 | `docs/handover/PROJECT_STATUS.md` | 目前進度、測試、git 狀態（D） | 10 分 |
| 5 | `docs/handover/DECISIONS.md` | 24 項決策與依據，⚠️ 為踩雷點（E） | 20 分 |
| 6 | `docs/handover/ARCHITECTURE.md` | 技術架構、目錄、指令（C） | 15 分 |
| 7 | `docs/handover/WORKFLOW.md` | 總指揮工作方式、Codex 範本、驗收標準（F） | 10 分 |
| 8 | `docs/handover/KNOWN_ISSUES.md` | 已知問題、風險、教訓（G） | 10 分 |
| 9 | `docs/handover/TASKS.md` | 路線圖、第一件事、下一個 Codex 任務全文（H） | 10 分 |
| 10 | `docs/narration/STYLE_GUIDE.md` | 旁白與選項寫作規範＋改動後流程（既有） | 10 分 |
| 11 | `web-pwa/scenarios/choice/fire-dorm.json` | 一個完整情境包 | 15 分 |

## 知識庫索引（交接指令要求的七種文件對照）

| 用途 | 文件 | 備註 |
|---|---|---|
| PROJECT_CONTEXT | `docs/handover/PROJECT_CONTEXT.md` | 新建。根目錄 `README.md`（11/21）只部分重疊且較舊 |
| ARCHITECTURE | `docs/handover/ARCHITECTURE.md` | 新建的總覽；細節沿用 `docs/OFFLINE_CHOICE_ARCHITECTURE.md`、`docs/AI_SERVICE_INTERFACE.md`、`docs/RAG_QA_SPEC.md` |
| DECISIONS | `docs/handover/DECISIONS.md` | 新建；過去沒有集中的決策紀錄 |
| PROJECT_STATUS | `docs/handover/PROJECT_STATUS.md` | 新建；Codex 報告散在 `docs/*_REPORT.md`、`docs/OVERNIGHT_LOG*.md` |
| TASKS | `docs/handover/TASKS.md` | 新建；`docs/SCENARIO_NEXT_STEPS.md` 是 GPT 時代的舊規格，已過時 |
| KNOWN_ISSUES | `docs/handover/KNOWN_ISSUES.md` | 新建 |
| WORKFLOW | `docs/handover/WORKFLOW.md` | 新建 |
| 使用者要求 | `docs/handover/USER_REQUIREMENTS.md` | 新建 |
| 角色指令 | `docs/handover/LEADER_INSTRUCTIONS.md` | 新建 |

repo 根目錄**沒有** `AGENTS.md`、`CLAUDE.md`（`open-slide-deck/` 子專案裡的那份與本專案無關）。

### 既有文件中仍有效、常用的
- `README_試玩.md`：組員試玩說明（最新，12/15）
- `docs/COACH_FEEDBACK_REPORT.md`、`docs/RAG_QA_REPORT.md`、`docs/PHONE_PLAYTEST_REPORT.md`、`docs/DEBRIEF_V2_REPORT.md`
- `docs/coach-holdout/README.md`：holdout 驗收流程
- `docs/RQ1_EVAL_PLAN.md`、`docs/METRICS_GUIDE.md`
- `docs/experiment/*`：實驗文件草稿
- `docs/SCENARIO_PACK_AUTHORING.md`、`docs/ENDING_DESIGN.md`

### 已過時、只當歷史參考
根目錄 `PROFESSOR_*.md`、`SCENARIO_*.md`、`COMPETITION_READINESS_*.md`、`RELEASE_NOTES_*.md`、`FIRE_DRILL_IMPLEMENTATION.md`、`DESIGN.md`；`docs/DIAGNOSIS*`、`docs/STEP_*`、`docs/GEMINI_REVIEW_PACKET*.md`、`docs/SCENARIO_NEXT_STEPS.md`、`online-coach/`（GPT 導演）。

## 交接完成情況

| 項目 | 狀態 |
|---|---|
| A 專案全貌 | 完成 |
| B 使用者要求（區分指示、建議、推測） | 完成 |
| C 技術架構 | 完成（總覽＋索引） |
| D 進度（區分實際、據回報、計畫、未確認） | 完成；本次親自重跑 Node 457/457、parity、strict lint |
| E 決策紀錄 | 完成（24 項） |
| F 工作模式＋Codex 範本＋驗收標準 | 完成 |
| G 已知問題與教訓 | 完成 |
| H 路線圖＋下一個 Codex 任務全文 | 完成（未派發） |
| I 角色指令 | 完成 |

## 交接缺口（無法移轉或未確認的資訊）

1. **計畫書 v4 PDF 不在 repo**：前任總指揮是從對話附件讀的，頁碼與指標是當時的筆記。請向 Dennis 索取原檔。
2. **過去對話全文無法移轉**：前任總指揮的上下文曾被壓縮，早期細節（9–11 月）只剩摘要與記憶；決策日期可能有 ±1 天誤差。
3. **給教授的 Docs 文件**（架構整合規劃）：`https://claude.ai/artifact/6Fu8ZDdFBJQ3hpNSNThsWU`，在 Dennis 的 Claude 帳號內，Antigravity 可能打不開。repo 內有相近的 `docs/PRE_DISASTER_DRILL_INTEGRATION_PLAN_2026-11-23.pdf`。
4. **過去給 Codex 的 prompt 原文**沒有集中保存；成果都在 commit 與 `docs/*_REPORT.md`、`docs/OVERNIGHT_LOG*.md`。
5. **Web 36、Kotlin 57、Compose 6、Chrome 5 套測試**本次沒有重跑（需要 Chrome、Android SDK、模擬器），依 Codex 回報。
6. **教授是否已撤銷外流的 API 金鑰**：未確認。
7. **組員 Kaito 知識庫的實作進度**：未知。
8. **大鈞同學的分工**：未知。
9. 組員試玩（12/15 發出）的結果：尚未回傳。

## 最大風險（前三）

1. **Android 真機效能未知**：如果 TTFT 或 tok/s 不達標、RAM 不夠，教練大多會退回固定文字，RQ1 也會不達標。
2. **時程**：正式三劇本中有兩個還沒有教練與 RAG，實驗文件與倫理審查也未定稿，距離 2027-01-02 約 2.5 週。
3. **教練品質可能過擬合**：目前正確率來自開發題；holdout 驗收還沒做。

## 接任者第一個任務

照 `docs/handover/TASKS.md` §0：問 Dennis 組員資料是否回來（回來就做 T1 判讀＋T2 holdout），同時派 T3（把教練與 RAG 擴充到學校地震、低窪淹水，prompt 全文在 TASKS §4），並擬一則給教授的待決事項訊息。

## 自我審查（以完全不了解專案的人來看）

| 能否做到 | 文件 |
|---|---|
| 理解目的與背景 | PROJECT_CONTEXT |
| 理解技術架構 | ARCHITECTURE＋既有規格 |
| 知道已完成與未完成 | PROJECT_STATUS |
| 理解決策原因 | DECISIONS |
| 知道 Dennis 的要求 | USER_REQUIREMENTS |
| 避免重複錯誤 | KNOWN_ISSUES、DECISIONS ⚠️ |
| 正確指揮 Codex | WORKFLOW §10、TASKS §3–4 |
| 驗證 Codex 成果 | WORKFLOW §6、§11 |
| 不靠原對話繼續管理 | LEADER_INSTRUCTIONS；剩下的缺口列在上方 |
