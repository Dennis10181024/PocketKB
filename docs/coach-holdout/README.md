# 宿舍火災教練回饋獨立驗收

交給組員的是 [空白題組](holdout-reasons.csv) 與本頁。請以初次試玩者的口吻自行寫理由，先填好預期結果，再鎖定題組。把填好的副本保存在 Git 工作樹之外，由驗收者持有。開發者和調校提示詞、檢查規則的人在版本定案前不看這批資料。若驗收揭露問題，記錄在原驗收結果，修正後以新的獨立題組重新驗收。

## 填寫

1. 用 UTF-8 CSV，一列是一個「題目、已選的選項、玩家理由」。理由至少 4 個有效字，最多 320 字元。不填真實人名、住址或聯絡資訊。
2. 預期情況類型填 `right_right`（選對且理由合理）、`right_wrong`（選對但理由有誤或離題）、`wrong_reasonable`（選錯但出發點合理）、`wrong_wrong`（選錯且理由有誤或離題）。選項的正確性依情境包。
3. 預期需要點破的錯誤觀念可填文字，或填下列 ID。多個用半形分號隔開。沒有要更正的觀念就留空。規則表未收錄的說法由驗收者人工判斷。

| 決策 ID | 內容 | 正確選項 ID | 其他選項 ID |
| --- | --- | --- | --- |
| `door` | 小岑想把門拉開時怎麼做 | `close_warn` | `peek`、`elevator`、`close_only` |
| `roommate` | 小岑擔心其他人沒聽到警報 | `help_roommate` | `open_together`、`bathroom`、`warn_only` |
| `report` | 外面不知道房號時怎麼通報 | `full_call` | `signal_only`、`pack_first`、`partial_call` |
| `contact` | 電量不多時怎麼保持通訊 | `keep_line` | `phone_only`、`bathroom_phone`、`keep_room` |

可用的迷思 ID 有 `auto_room_location`（撥號就會顯示房號）、`call_uses_no_power`（通話不耗電）、`group_is_emergency_report`（群組等於報案）、`door_blocks_all_smoke`（關門能完全隔煙）、`opening_disperses_smoke`（開門讓煙往外散）、`small_gap_blocks_smoke`（門只開一條縫不會進煙）、`bystanders_already_know`（樓下的人必然知道房號）、`power_off_helps_location`（關機能讓人更快定位）。

## 執行與人工標註

在 Windows PowerShell 使用已安裝的 Chrome、Playwright、LiteRT-LM Web SDK 和同版 Gemma 4 E2B Web 模型。確認同機其他 GPU 工作已結束或暫停後設定環境變數。將路徑替換成自己的題組、模型與未存在的輸出檔前綴。

```powershell
$env:POCKETKB_GPU_EVALUATION_FINISHED = '1'
node scripts/coach-holdout.js '題組.csv' 'gemma-4-E2B-it-web.litertlm' '輸出前綴'
node scripts/coach-holdout.js --score '已標註結果.csv'
```

產出同名前綴的 JSON 與 CSV，包含模型原文、畫面實際回饋、退回原因、機器檢查與留白的人工欄位。驗收程式取全對路線在該題出現前的狀態，對每列獨立呼叫已離線的 Chrome 推論。模型只收到正式運作需要的資料，預期類型與迷思標籤留在 Node 端。JSON 保存模型版本、開始與結束時間、題組與規則雜湊，便於核對使用的版本。

人工欄填 `1`、`0` 或留空。請對照「生成原文」逐筆標註。有沒有呈現較安全的替代做法，也可核對畫面欄。首句類型、迷思是否被直接更正，依內容意思判斷；「附和錯誤說法」和「透露後續劇情」有發生填 `1`。與這題無關的更正項留空。`--score` 各欄分母只計有標註的筆數。自動標記只是字串規則訊號，常見錯誤的附和或劇透仍須人工逐則核對。

開發方自寫的 [20 句開發題](development-reasons.csv) 用來確認流程與初步品質，保持和既有 16 句回歸題分開。正式獨立驗收使用組員自己填寫且開發階段未看過的版本。
