# PocketKB 研究演練紀錄介面

本介面供 Android 演練全量匯出及清除功能對接。現有 Android 提供場次或演練 JSONL 與裝置效能 JSON 等個別匯出。下列 ZIP、manifest 及清除條件為待實作契約。

## ZIP 封裝與配對

```text
PK0001.zip
  manifest.json
  S01_drill_fire_dorm/
    choice.jsonl
    device-performance.json
  S02_earthquake_school/
    choice.jsonl
    device-performance.json
  S03_drill_fire_dorm/
    choice.jsonl
    device-performance.json
```

以上識別資料為合成示例。每個場次目錄依獨立場次序號命名。同一劇本的不同 `sessionId` 分開保存。同一場次內的重試保留原 `attempt` 與 `retryFrom`，可另記重試與正式兩場的關係。檔案採 UTF-8，ZIP 內路徑均為相對路徑。

- 根層 manifest 必填 `schemaVersion`、`appVersion`、`exportedAt`（ISO 8601 加時區）、`sessions` 及 `files`。已支援研究代碼時寫入 `researchCode`。採外部配對時記錄穩定的 `externalMatchId`，研究清冊建立識別與研究代碼的一對一關係。
- 每筆 `sessions` 記錄 `sessionId`、`scenarioId`、`packVersion`、`packDigest`（可取得時）、場次順序及相對目錄。每筆 `files` 記錄 `path`、`kind`、`sessionId` 或匯出範圍、位元組數。格式支援 `choice.jsonl`、現有等效的場次操作格式及效能 JSON。若檔案未能取得，於相應場次記錄狀態與原因。
- 保留現有 JSONL 的操作、時間、輸入理由、教練與複盤問答、結局、重試及診斷事件。依事件型別區分實際採用、晚到、回退及模型候選。獨立應急會話與演練紀錄各有自己的資料範圍，須有明確核准和配對才能另行納入。
- 目前的效能 JSON 可由指定 `sessionId` 的研究列產生互動效能，裝置及模型載入資訊則包含匯出時的快照。JSON 本身缺少研究代碼和場次 ID，manifest 須記錄取得報告時所用的 `sessionId` 或快照範圍。CPU/GPU 工程基準排除於受測者資料。真實裝置耗能未取得時記為 `unavailable`。

## 收件及清除

1. 受限位置保存 ZIP。核對 manifest 版本、研究代碼或外部識別、兩場預定的劇本及各自 `sessionId`。核對列出的檔案存在、位元組數一致、記錄可解析及無重複路徑、多餘檔案或越界路徑。重試及未完成場次留可辨識狀態；歸屬不明時保留待查。
2. 研究人員在清冊記錄收件及完整性後，才允許確認清除。刪除前一位受測者的操作與效能紀錄、未完成場次及對話。以重啟及新場次核對查不到先前研究紀錄，並確認模型、離線知識包、劇本與必要設定仍可用。
3. 匯出失敗、上傳失敗或清冊核對未通過時保留記錄，待再次匯出和核對。研究代碼及 `sessionId` 用於配對。姓名、Email、電話和登入資訊不屬於 ZIP 欄位。

介面定位：`ChoiceRuntime.kt`、`ChoiceViewModel.kt`、`DrillHistory.kt`、`ChoicePerfReport.kt`、`DebriefRag.kt`。真機需驗證連續兩位合成參與者、兩場同劇本的重試、上傳後重新取得 ZIP，以及清除後的模型和資料包冷啟動。
