# H. 後續路線圖與待辦

> 今天 2026-12-16。計畫書甘特圖：系統開發到 **2027-01-02**，**2027 年 1 月**正式實驗，計畫到 2027-02-28 結束。

## 0. 接手後第一件事

1. 讀完 `HANDOVER.md` 指定的文件。
2. 問 Dennis：**組員回傳試玩資料了嗎？**（CSV、`pocketkb-choice.jsonl`、`pocketkb-device-performance.json`、手機型號、等待秒數、是否發燙或閃退）
   - 收到效能檔 → 判讀 RQ1（T1）。
   - 收到 CSV → 派 holdout 驗收（T2，prompt 在 §3）。**你自己不要打開 CSV 看內容。**
3. 沒收到也不要等：派下一個 Codex 任務 T3（§4 全文）。
4. 擬一則給教授的訊息，列出待決事項（T6），讓 Dennis 確認後發送。

## 1. 任務清單（含優先順序、依賴、完成條件）

| ID | 任務 | 優先 | 依賴 | 完成條件 | 執行者 |
|---|---|---|---|---|---|
| T1 | 判讀第一份 Android 真機效能 | P0 | 組員回傳 | 對照 TTFT < 3 s、≥ 8 tok/s、RAM < 8 GB；寫出結論與實驗手機建議（存進 `docs/` 或 STATUS） | 總指揮 |
| T2 | 教練 holdout 獨立驗收 | P0 | 組員 CSV | Codex 跑 `coach-holdout.js`＋人工標註欄；首句正確率、迷思點破率、附和或劇透次數；未達標的列為修正項，修正後用**新題組**重驗 | Codex 跑，總指揮看結果 |
| T3 | 教練回饋＋關鍵題擴充到學校地震、低窪淹水；兩劇本的回顧問答知識段落 | P0 | 無（可立即開始） | 見 §4 驗收標準 | Codex（固定回饋與迷思文字由總指揮審） |
| T4 | 修 B1：離題理由沒被指出 | P1 | T2 結果（避免拿 holdout 調） | 新增開發用離題案例（不能用 holdout 題）；離題時首句或固定文字要說明理由與題目無關 | Codex |
| T5 | Android 真機完整走查（第二輪） | P1 | T1、T3 | 正式三劇本在真機離線完成，含教練與問答；匯出檔齊全 | 組員＋Codex |
| T6 | 教授待決事項（分數顯示、前測時間、GSE／KSA 來源、倫理審查、資料保存、實驗手機、高難度主題方案甲或乙、劇本專業審查） | P0 | 無 | 每項都有教授的回覆並記入 DECISIONS | 總指揮擬稿，Dennis 發送 |
| T7 | 實驗文件定稿（程序、同意書、知識測驗 20–30 題、GSE、KSA） | P0 | T6 | 教授確認；同意書內容與實際資料蒐集一致（理由文字是否保存） | Codex 整理，總指揮審 |
| T8 | RQ1 完整評估（50 題 Rouge-L／BLEU、效能） | P1 | T1，有 Android 真機 | `scripts/rq1-eval/` 輸出報告，對照門檻 | Codex＋組員手機 |
| T9 | 接上 Kaito 的知識庫（`retrieve()`） | P1 | Kaito 實作 | 介面測試通過；回顧問答與教練改用他的檢索；Web 與 Android 一致 | Codex＋Kaito |
| T10 | 正式實驗版本凍結（APK 0.2.x）：正式模式設定（非關鍵題不問理由、分數顯示依教授決定）、版本號、雜湊 | P0 | T3、T6、T7 | APK＋SHA＋版本紀錄；全部測試過；README 更新 | Codex |
| T11 | 高難度劇本（依全民安全指引：斷網、資訊不明、軍事封鎖） | P2（方案甲）／P0（方案乙） | T6 | 依 STYLE_GUIDE 手寫；pack-lint strict 過 | 總指揮寫，Codex 套用 |
| T12 | 文件債：更新 `OFFLINE_CHOICE_ARCHITECTURE.md` 狀態；請 Dennis 決定是否刪除垃圾檔 | P3 | 無 | — | Codex／Dennis |
| T13 | 旅文風格開場示範（Dennis 尚未回應前任總指揮的提議） | P3 | Dennis 同意 | 一段示範＋Dennis 判斷 | 總指揮 |

## 2. 時程

- **短期（12/16–12/23）**：T1、T2、T3、T6；收教授回覆。
- **中期（12/24–1/2）**：T4、T5、T7、T10（凍結正式實驗版本）、T8 開始。
- **長期（2027-01）**：正式實驗、資料分析（`scripts/metrics/`）、RQ1 報告；T9、T11 視時間；2 月結案報告。
- **下一個里程碑**：**正式實驗版本凍結（目標 2027-01-02）**：三個正式劇本都有教練與 RAG、真機驗證過、實驗文件定稿。

## 3. holdout 驗收 prompt（收到組員 CSV 後使用）

````
# 任務：宿舍火災教練獨立 holdout 驗收

## 背景
分支 codex/dennis-development。組員填好的題組 CSV 由 Dennis 提供，路徑：<Dennis 填入，放在 Git 工作樹之外>。
依 docs/coach-holdout/README.md 執行。這批題目開發者未看過。

## 步驟
1. 確認同機沒有其他 GPU 工作，設定 $env:POCKETKB_GPU_EVALUATION_FINISHED='1'。
2. node scripts/coach-holdout.js '<題組.csv>' '<gemma-4-E2B-it-web.litertlm 路徑>' '<工作樹外的輸出前綴>'
3. 對照「生成原文」逐筆填人工欄（首句類型、迷思是否直接更正、有無附和錯誤、有無劇透、有無較安全替代做法）。
4. node scripts/coach-holdout.js --score '<已標註結果.csv>'

## 禁止
- 不得修改提示詞、檢查規則或任何程式碼；本任務只做驗收。
- 不得把 holdout 題目加入 repo 或回歸測試。
- 不得呼叫雲端 API。

## 回報
- 總筆數、採用生成比例、首句與預期四類一致比例、迷思點破比例、附和錯誤次數、劇透次數、逾時次數。
- 每筆不合格案例附：題目 ID、玩家理由、生成全文、畫面實際回饋、問題類型。
- 結果檔只放在工作樹外，不要 commit。
````

## 4. 下一個 Codex 任務（完整指令，尚未派發）

````
# 任務：把選後教練回饋與回顧問答擴充到「學校地震」與「低窪淹水」

## 背景
- 專案 C:\Users\Denni\Desktop\PocketKB_final，分支 codex/dennis-development（不要切到 main）。HEAD 起點應為 4ee4654 或之後。
- 目前只有宿舍火災有：關鍵題標記（door、roommate、report、contact）、迷思表、固定回饋、教練提示、回顧問答知識段落（web-pwa/kb/fire.json）、共用向量（web-pwa/kb/coach-vectors.json、fire-vectors.json）。實作見 dc06e7b、d8a9d1c、docs/COACH_FEEDBACK_REPORT.md、docs/AI_SERVICE_INTERFACE.md。
- 正式實驗三劇本是宿舍火災、學校地震（earthquake-school.json）、低窪淹水（flood-low-home-draft.json），後兩者目前沒有教練與問答。
- 規則：關鍵題理由必填、不能略過；非關鍵題可略過；正式實驗模式預設不問非關鍵題理由。劇情照玩家原選擇推進，教練回饋不改變後果。

## 目標
1. 為學校地震、低窪淹水各選 3–4 題關鍵決策（選最能區分「懂原則」與「憑常識」的題），在情境包中用與宿舍火災相同的機制標記。在報告中逐題說明為什麼選它。
2. 為兩劇本建立迷思表（每劇本 4–8 個），每個迷思附官方來源 URL（消防署、氣象署、水利署、教育部防災教育、國家災害防救科技中心等 HTTPS 官方頁面）。
3. 為每個關鍵題撰寫固定回饋草稿（Gemma 不可用或被退回時顯示）。風格依 docs/narration/STYLE_GUIDE.md：白話、具體、不說教、不塞套句。在 JSON 中標記為待總指揮審查，並在報告中列出全文，方便逐句審。
4. 新增 web-pwa/kb/earthquake.json、web-pwa/kb/flood.json（格式同 fire.json：id、title、sourceUrl、text），每劇本 8–15 段，只摘官方內容，不自行編寫事實。Android 建置照 fire.json 的方式複製。
5. 讓教練與回顧問答依情境包的 hazard 取用對應知識庫（Web＋Android 一致），宿舍火災行為不變。
6. 擴充共用向量：每個新關鍵題至少 4 種理由情況（right_right、right_wrong、wrong_reasonable、wrong_wrong）＋離題、亂打、空白、命中迷思；兩劇本各 5 題回顧問答。Web 與 Kotlin 讀同一份 JSON。
7. 用筆電 Chrome＋Web Gemma 實跑兩劇本的教練（每個關鍵題 4 種理由）與問答（各 5 題），把生成全文、採用或退回、TTFT／總時間寫進新報告 docs/COACH_EXPANSION_REPORT.md，逐則人工核對事實是否偏離引用來源。

## 允許修改
- web-pwa/scenarios/choice/earthquake-school.json、flood-low-home-draft.json（只限關鍵題標記、迷思與固定回饋相關欄位）
- web-pwa/scenarios/choice/manifest.json、test-vectors.json、parity-v1.json（重算 SHA 與向量）
- web-pwa/kb/（新增檔案、擴充向量）
- web-pwa/ 下教練與問答相關 JS、對應測試
- android/app/src/main/java/com/pocketkb/android/ai/、ChoiceViewModel.kt、對應測試與建置複製設定
- docs/COACH_EXPANSION_REPORT.md、docs/AI_SERVICE_INTERFACE.md（若介面有補充）、README_試玩.md（劇本支援狀態）

## 禁止
- 不得修改任何劇本的旁白（narration）與選項文字；宿舍火災情境包完全不動。
- 不得執行 scripts/build-immersion-packs.js。
- 不得呼叫 OpenAI 或任何雲端 API。
- 不得讀取或使用任何組員填寫的 holdout 題組（只能用 docs/coach-holdout/development-reasons.csv 與自建開發案例）。
- 不得放寬既有教練檢查或刪測試；不得為通過指標填充套句。
- 不得把金鑰、.env、logs、APK、模型檔加入 commit。

## 驗收標準
- cd online-coach && npm test 全過（目前 457 項，只能增加）。
- node online-coach/test/step52-parity.js 通過；node scripts/pack-lint --strict-narration 通過。
- Web 測試、Kotlin 單元測試、Compose 測試全過，回報數字（目前 Web 36、Kotlin 57、Compose 6）。
- 宿舍火災既有 16 句教練回歸與 5 題問答結果不退步。
- 新兩劇本在 Chrome 實跑：每個關鍵題 4 種理由都有紀錄；人工核對沒有附和迷思、沒有劇透、沒有與來源矛盾的事實；有問題的寫在報告「待處理」段。
- 每段知識與每個迷思都有可開啟的官方 HTTPS 來源。
- 正式實驗模式下：三劇本的關鍵題必填、非關鍵題預設不問。

## 交付
- 分成數個 commit（例：關鍵題與迷思、知識庫、Web 實作、Android 實作、向量與報告），commit 前 git grep 檢查金鑰。
- 完成後 push 到 origin codex/dennis-development。
- 回報：改動檔案清單、測試數字、兩劇本關鍵題清單與選題理由、固定回饋全文、需要總指揮審查的文字、卡住的項目。
````

**派發前檢查**：確認 Codex 沒有其他進行中任務；Dennis 同意；這個任務不會和 holdout 驗收同時佔用 GPU（holdout 要求 GPU 空閒）。

## 5. 必須先經 Dennis／教授確認的決策

- 高難度主題方案甲或乙（建議甲）。
- 正式實驗是否顯示分數；非關鍵題是否完全不問。
- 理由文字是否保存（同意書）。
- 實驗用手機（依 T1）。
- 是否刪除垃圾檔、是否 commit 知情同意書 docx（Dennis 的檔案）。
- 任何劇本、選項、旁白的方向性改動。

## 6. 離最終目標還缺什麼

1. 正式三劇本都要有教練＋RAG（T3）。
2. 真機效能與品質證據（T1、T5、T8）。
3. 教練的獨立驗收（T2）。
4. 實驗文件定稿與倫理（T6、T7）。
5. 正式實驗版本凍結（T10）。
6. 實驗執行與分析（metrics 管線已用合成資料驗證，需要真實資料）。
7. 結案報告：誠實交代模型變更（Qwen→Gemma）、檢索方式（字詞 vs 向量）、劇本未經專業審查等偏離處。
8. 知識庫整合（T9）與第五大災種以外的延伸（非必要）。
