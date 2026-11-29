# RQ1 離線模型品質與效能評估

本文件記錄 2026 年 11 月 28 日的實作與待測項目。50 題與執行、匯出、比較工具已建置。實機模型結果須在完整模型下載後另行取得。

## 研究問題與變更理由

計畫書原規劃以 Qwen2-1.5B 搭配 llama.cpp 為初始基準，評估手機端量化模型與完整精度參考模型的差異。現階段主測設定改為 Gemma 4 E2B 與 LiteRT-LM Android 0.16.1 CPU。這是模型與執行後端的變更，研究問題仍保留生成品質、延遲、吞吐量和記憶體的比較。選擇原因是現有 Android 程式已採 LiteRT-LM，並有固定來源、檔案大小及 SHA-256 的 E2B 部署包，可共用下載與載入流程。

Google 將 E2B 定位於行動裝置等邊緣用途，名稱代表有效參數。官方模型卡列出約 2.3B 有效參數、含 embedding 約 5.1B 參數。因此評估時要記錄實際檔案、精度和執行後端，避免用「2B」推算整個模型的記憶體需求。[Gemma 官方說明](https://gemma.ai/models/gemma-4/)、[Google 模型卡與 Transformers 範例](https://huggingface.co/google/gemma-4-E2B-it)

手機檔案沿用程式中的固定版本 `litert-community/gemma-4-E2B-it-litert-lm@6e5c4f1e395deb959c494953478fa5cec4b8008f`，SHA-256 為 `181938105e0eefd105961417e8da75903eacda102c4fce9ce90f50b97139a63c`。社群模型卡指出其 base model 為 Google E2B，並提供 LiteRT-LM 部署檔。完整量化配置、轉換方式和上游權重版本仍應在正式報告補齊，檔名本身不足以判定所有張量均為 INT4。[固定版本部署模型卡](https://huggingface.co/litert-community/gemma-4-E2B-it-litert-lm/blob/6e5c4f1e395deb959c494953478fa5cec4b8008f/README.md)

## 比較條件

| 條件 | 手機主測組 | 桌面參考組 |
| --- | --- | --- |
| 模型 | 上述固定 SHA 的 Gemma 4 E2B 部署檔 | 本機保存的 `google/gemma-4-E2B-it` 未量化 checkpoint |
| 執行 | ARM64 Android、LiteRT-LM、CPU | Transformers、CPU 或具足夠記憶體的 GPU |
| 精度 | 預量化 LiteRT-LM 檔，完整位元配置待補 | 可選 FP32、BF16、FP16，輸出中明確標記 |
| 輸入 | 本機 BM25 檢索前三段，保存原始 prompt | 直接讀手機 CSV 中完全相同的 prompt |
| 解碼 | greedy，top-k 1、top-p 1、溫度 0、最多 256 tokens，關閉 thinking | greedy、最多 256 tokens，關閉 thinking |
| 回合 | 單題全新 conversation、先暖機一次 | 單題全新 prompt、先暖機一次 |

FP32 是嚴格的 32-bit 完整精度選項。BF16 和 FP16 是未做低位元量化的 16-bit 參考條件，報告中須寫明精度。兩組同時改變執行器與硬體，社群轉換設定也可能影響結果，因此目前比較回答的是「兩個部署設定的差異」。若要單獨歸因於量化，還要固定上游 checkpoint、tokenizer、提示模板及執行器，另外設置受控組。

## 題庫與來源

`scripts/rq1-eval/dataset.json` 收錄 50 個繁體中文問答，來自目前 Android 知識庫的 24 個片段，涵蓋地震、颱風豪雨、火災、人為災害、複合災害、急救、心理急救及防災整備。每題包含預期答案、知識片段 ID、逐字證據和來源，整份題庫有版本及來源檔 SHA-256。

答案是現有知識庫的逐字摘錄。程式核對摘錄確實存在，教材正確性與原始官方資料的逐條支持仍待防災專業人員複核。這 50 題是開發與流程驗證題庫，後續正式研究應凍結版本，另準備未用於調整提示的保留題。字面相似度較高也可能來自共同抄取片段，需搭配人工檢查回答是否有資料未支持的主張。

如更新 Android 知識庫，執行下列指令重新產生題庫，重新建置 APK。Android 評估開始前會核對目前知識內容與題庫快照，避免在過期題庫上繼續測量。

```powershell
python scripts/rq1-eval/prepare_dataset.py
```

## Android 實機操作

1. 在模型設定選擇並完成 Gemma 4 E2B 下載。下載需要 Wi-Fi 與使用者確認，評估工具不會自動下載模型。
2. 開啟隱藏的開發者設定，進入 **RQ1 Evaluation**。模型僅在知識庫與此研究工具使用。
3. 記錄裝置型號、Android 版本、可用 RAM、電量、是否充電及環境溫度。切換飛航模式，關閉其他重負載 App，確認模型可離線載入。
4. 按「執行本機 50 題」。先以全新引擎記錄載入時間，再暖機一次，逐題生成與保存。批次期間使用同一個模型鎖，完成或取消後釋放引擎。
5. 保持 App 在前景。切到背景或按停止會中止批次，已完成的 CSV 回合保留。新執行建立新 run ID，不覆寫前次資料。
6. 完成後匯出 CSV。手機 app 專屬外部資料夾 `rq1/` 另存同名 JSON，包含模型載入時間、批次狀態和完成題數。開發版也可透過 ADB 取回整個資料夾。
7. 同一裝置建議做三個完整批次，記錄各次裝置條件。每個 CSV 獨立評分，報告各批結果與範圍。

實際匯出為 `run_kind=real`，模擬器欄位另行記錄。這個研究模式直接生成短答，用於量測原始模型行為。正式使用者介面的知識問答還包含檢索門檻與保守回覆，其體驗應另外驗收。

## 桌面未量化參考組

先在可安裝套件且有足夠記憶體的電腦準備 PyTorch、Accelerate 及支援 Gemma 4 的 Transformers，並依 Google 官方模型卡下載完整 E2B instruction-tuned checkpoint。固定上游 commit，保存下載紀錄。執行工具只接受既有本機路徑，使用 `local_files_only=True` 及 Hugging Face 離線模式。

將手機匯出的原始 CSV 放在例如 `output/rq1/mobile-run-1.csv`，再執行下列指令。將 checkpoint 路徑與 commit 改為實際保存值。

```powershell
python scripts/rq1-eval/run_reference.py --mobile output/rq1/mobile-run-1.csv --model D:/models/gemma-4-E2B-it --checkpoint-revision YOUR_PINNED_COMMIT --dtype float32 --output output/rq1/reference-fp32-run-1.csv
```

記憶體有限時，可改用 `--dtype bfloat16`，輸出檔名同步標示 BF16。也可用 `--device-map cpu` 在具足夠主記憶體的桌機運行。FP32 僅權重就可能超過一般筆電的容量，需依硬體準備參考環境。工具保留 checkpoint revision、dtype、套件版本、裝置分配與載入時間。參考模型的 8 GB 以上需求不適用於手機組的 RAM 目標。

## 指標與目標判讀

評分使用 Unicode NFKC、小寫、單個漢字與連續英數字串作為 token，移除標點。ROUGE-L 取最長共同子序列的 F1，各題平均。BLEU 為整體語料的 1–4 gram clipped precision 幾何平均與 brevity penalty，採等權重、不平滑，取值 0–1。這是本專案明確定義的中文 tokenization，和英文工具預設分詞結果會不同。[Lin, 2004, ROUGE](https://aclanthology.org/W04-1013/)、[Papineni et al., 2002, BLEU](https://aclanthology.org/P02-1040/)

主要比較手機回答與未量化參考回答，列出 ROUGE-L > 0.70 與 BLEU > 0.50 是否達成。同時各自對人工摘錄答案評分，觀察兩組是否共同偏離依據。原計畫的門檻需在教授同意本分詞及比較設定後固定使用。

Android 透過 LiteRT-LM 原生 benchmark 取得 token 數、decode tokens/s 與 TTFT。第一個文字片段的應用層延遲另列 `first_fragment_ms`。缺少原生數值時留白，這種情況無法判斷 ≥8 tokens/s 與 TTFT <3 秒。原生 benchmark 的指標定義與 API 可查固定版本原始碼。[LiteRT-LM 0.16.1 Benchmark.kt](https://github.com/google-ai-edge/LiteRT-LM/blob/v0.16.1/kotlin/java/com/google/ai/edge/litertlm/Benchmark.kt)

記憶體保存每 100 毫秒取樣的程序 PSS 批次峰值，以及 `/proc/self/status` 的程序生命週期 VmHWM。PSS 取樣可能漏掉短暫峰值，VmHWM 包含本次批次之前的程序使用量，GPU 或其他程序配置也可能未計入。評分工具因此保留 <8 GB 的整體峰值記憶體結論為待確認，另列目前範圍的量測。正式報告需先確定 RAM 的計算範圍，再補充 Android 系統分析紀錄。

模型載入時間單列於 JSON。50 題效能目標以暖機後原生數值為主，評分列出中位數、最差值與量測覆蓋題數，並採所有 50 題皆達標的保守判讀。桌面 streamer 的 token timing 和手機原生 benchmark 的邊界不同，桌面效能欄位用於追溯該批次，手機門檻由手機數值評估。

```powershell
python scripts/rq1-eval/score.py --self-check
python scripts/rq1-eval/score.py --mobile output/rq1/mobile-run-1.csv --reference output/rq1/reference-fp32-run-1.csv --output output/rq1/analysis-run-1
```

工具會檢查 50 題唯一性、回覆狀態、題庫版本、SHA-256 與逐題 prompt 一致性，產出 `summary.json` 與 `human-review.csv`。缺少參考組時可先只提供 `--mobile`，狀態會記為等待參考組。測試替身、模擬器及缺少原生遙測均不能產生實機門檻結論。`--self-check` 僅檢查已知合成字串的計算。

## 人工標註知識庫未支持的主張

逐題閱讀原始回答與實際檢索片段，在 `human-review.csv` 填寫 reviewer 與 `unsupported_claim`。值為 `yes`、`no` 或 `uncertain`。回答包含任何片段未支持的具體主張時填 yes，`claim_quote` 貼上回答原文，notes 解釋理由。填 no 時在 `evidence_pointer` 記錄知識片段 ID 與支持的文字。資料不足或標註者無法確認時填 uncertain。即使主張在一般常識上成立，超出本次檢索片段仍需標記並說明。

建議由兩人獨立標註，各自保存檔案，再討論分歧。評分工具可匯入一份完整標註檔，計算「50 題中至少含一個未支持主張的題數比例」。此比例採題目為單位，逐項主張的比例需另外建立 claim-level 標註。既有人工標註檔會在重新評分時保留。

```powershell
python scripts/rq1-eval/score.py --mobile output/rq1/mobile-run-1.csv --reference output/rq1/reference-fp32-run-1.csv --annotations output/rq1/analysis-run-1/human-review.csv --output output/rq1/analysis-run-1
```

目前交付的是可重跑的實驗流程與記錄工具。實際 50 題品質、吞吐量、TTFT、完整記憶體峰值，以及人工標註結果，應由後續保存的實機與桌面 CSV、JSON 及標註檔支持。
