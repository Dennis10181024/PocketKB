# 宿舍火災回顧問答驗收

## 現行檢索與計畫書差距

`KnowledgeBase.kt` 把官方來源與防災摘要組成 `KnowledgeChunk`。`RagEngine.kt` 以 BM25 型詞彙計分排序，使用英數詞及中文字元、雙字詞，並有主題篩選和既有猜測補位。`offline_handoff_query.cjs` 建立詞彙集合，按詞項稀有度加權比對。三者目前都沒有 embeddings 或向量索引。這次七段小型資料包在兩端共用明示的別稱加權規則。無命中就停止，避免拿近似主題的內容生成建議。

計畫書構想的「嵌入模型＋向量資料庫」仍是後續研究。保留本版為詞彙基線，固定語料與改寫題組，先用同一份參考標註比較 Recall@3、無依據時拒答率，以及本機檢索延遲。需要跨用語檢索時，在手機端用可離線的多語嵌入模型將問題編碼，再與官方段落的預建向量比對。小語料可先做精確近鄰，大規模才評估索引。生成與引用驗證沿用相同上層介面，用另存的檢索段落與原始輸出做 ROUGE-L／BLEU 和人工安全核對。這裡的五題試玩屬工程驗收資料，與正式 RQ1 評估題本分開。

## 來源與部署

- 知識庫含消防署的浴廁、靠窗、電梯與濕毛巾原則，以及臺北市消防局的報案內容、報案時機、濃煙與退回房間處理。每個片段附頁面與短摘錄。情境包、旁白、選項、評分與向量未改。 [消防署火場公告](https://www.nfa.gov.tw/pro/index.php?article_id=5720&code=list&flag=detail&ids=113) · [消防署防火管理手冊](https://www.nfa.gov.tw/upload/cht/attachment/3c597f5065494536ce8fa714c616de11.pdf#page=110) · [臺北市消防局防災科學教育館](https://fsm.119.gov.taipei/w/fsm119/Fire_21103023510492615?id=21103023510508207)
- Web 固定 `@litert-lm/core@0.20.1` 與 `@litertjs/utils@2.6.0`。權重為 `gemma-4-E2B-it-web.litertlm`，發布版 `73d35ec36cf24347ab4eec1a46f0aafbb9c3a89d`，2,008,432,640 bytes。使用 WebGPU、瀏覽器本機私有檔案系統（OPFS）及 Service Worker 快取 SDK 資產。下載按鈕需確認。一般的本機 Chrome 設定檔較適合，無痕模式可能遇到儲存配額不足。 [Google Web API](https://developers.google.com/edge/litert-lm/js) · [固定版本權重](https://huggingface.co/litert-community/gemma-4-E2B-it-litert-lm/blob/73d35ec36cf24347ab4eec1a46f0aafbb9c3a89d/gemma-4-E2B-it-web.litertlm)
- Android 沿用 LiteRT-LM Android 0.16.1、`ChoiceModelCoordinator` 與內建 E2B 模型管理。兩端使用的是不同的發行檔，交叉比較需保留版本及後端。Android 裝置的問答列以 Room 交易取得下一個序號，避免重試或歷程儲存覆寫問答。

## Android 開發版側載模型

使用已安裝的可偵錯 APK 與既有下載設定相同的 Android `gemma-4-E2B-it.litertlm`。可在電腦用 `Get-FileHash -Algorithm SHA256` 檢查，App 也會驗證檔案大小與 SHA-256 才載入。GPU Web 權重無法用於這套 Android CPU adapter。

```powershell
adb push .\gemma-4-E2B-it.litertlm /data/local/tmp/pocketkb-e2b.litertlm
adb shell am force-stop com.pocketkb.android
adb shell "run-as com.pocketkb.android sh -c 'mkdir -p no_backup/choice-models && cat /data/local/tmp/pocketkb-e2b.litertlm > no_backup/choice-models/gemma-4-E2B-it.litertlm'"
adb shell rm /data/local/tmp/pocketkb-e2b.litertlm
```

使用真機時應驗證 Android E2B 冷啟動／熱啟動、飛航模式重新開 App、五題生成與引用、低記憶體／缺模型退回、返回後原分數與 Room 匯出，並記錄硬體、系統、模型、TTFT、tokens/s 與記憶體。Emulator 的 UI fallback 和 fake adapter 只能證明接線與安全檢查。

## Web 真實模型驗收

回放腳本 `node scripts/rag-web-live.js <Web 權重檔路徑>`，需安裝或指向 Playwright 並已準備 Web SDK。QA 可將官方雜湊已核對的本機權重匯入乾淨 Chrome 設定檔，避免測試期間重複下載 2.01 GB。由實際使用者從回顧頁按下載確認是正式入口。

在這台 Windows 筆電，Chrome 取得 NVIDIA GeForce RTX 5070 Laptop GPU 的 WebGPU adapter。核對權重 SHA-256 `3a08e8d94e23b814ae5414469c370c503813949acb8ceaa17e4ebf8a35af35b5` 後，測試以暫存一般模式設定檔匯入權重，再關網、重載 PWA、完成宿舍火災並依序送出五題。五題都取得實際 Gemma 4 輸出，測試期間沒有對外部位址送出查詢。首次 QA 無痕設定檔的 OPFS 配額不足，改用一般模式。測試未把同一模型由正式畫面的下載按鈕再下載一遍。

第一輪有四題只產生一句，另有一題的後半句未命中既定證據詞，五題皆退回原文。調整提示的逐句格式示例，補入電梯片段原文支持的「梯間」「管道」等證據詞後，第二輪 **2／5 採用生成、3／5 採用原文**。三筆退回均為只產生一句，維持兩句下限。下表為第二輪實測。總時間的第一題包含斷網重載後初始化，後四題沿用已載入引擎。

| 問題 | 檢索段落 ID | Gemma 原始回答 | 檢查／畫面 | TTFT（ms） | tokens/s | 總時間（ms） |
| --- | --- | --- | --- | ---: | ---: | ---: |
| 為什麼火災時不能躲浴室？ | `nfa-bathroom` | 因為塑膠門遇高溫會熔化變形，濃煙會竄入，因此躲在浴室、廁所無法有效阻絕濃煙。[1] | `format`／原文 | 1,636.8 | 13.26 | 27,005 |
| 為什麼火災時不能搭電梯？ | `nfa-elevator` | 火災時不能搭電梯，因為容易因停電而造成受困，且濃煙可能經由梯間管道造成人命傷亡。[1] | `format`／原文 | 974.2 | 14.58 | 3,444 |
| 受困時打 119 要說哪些資訊？ | `taipei-report`, `nfa-window` | 受困時應撥打 119 並提供現場地址、是否有煙或火舌冒出、建築物幾層樓高、是否有受困人員以及受困的具體位置。[1] 此外，應注意關門、靠窗對外求救，不可跳樓，並等待消防人員救援。[2] | `pass`／生成 | 1,989.0 | 14.42 | 6,921 |
| 火災受困時，可以怎麼從窗邊求救？ | `nfa-window` | 火災受困時，可以關門並靠窗向外求救。[1] 撥打119求援，並等待消防人員救援。[1] | `pass`／生成 | 913.0 | 14.84 | 3,347 |
| 樓梯或門外有濃煙時，我應該怎麼辦？ | `taipei-smoke` | 若開啟後發現有煙，應立即關上安全門，並往有窗戶的居室避難，避難時務必關上門。[1] | `format`／原文 | 874.5 | 14.40 | 3,382 |

## 自動驗證

- Node 394 項、Web 37 項、Kotlin 54 項測試通過。新增 JS、Kotlin 各執行同一份 12 筆問答向量，另測建議題與假模型拋錯。既有 181 組情境向量及 1,258 個逐回合檢查點通過，`pack-lint --strict-narration` 通過。
- Chrome 四組既有瀏覽器回歸通過。宿舍火災測試涵蓋斷網下的原文退回、呈現來源、重來與正式模式關閉問答。
- Android Debug App 與測試 APK 建置完成。模擬器的離線可執行測試通過，驗證了來源原文退回、Room 匯出保留問答與重試。需要雲端的舊演練測試不在這輪執行。未在 Android 真機執行模型。OpenAI API 呼叫數為 0。
