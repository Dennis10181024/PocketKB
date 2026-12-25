# PocketKB 引導式對話演練與離線檢索協作規格

第一個交付目標是 **T01–T12 可離線試玩的 Android APK**。先完成五場演練、教練、恢復與回歸，再開始 T13–T16 語意向量檢索。這份文件描述預定工作，進度以整合 Draft PR 和各 Issue 為準。

## 開始協作

- 基準為 [android-v0.1.14](https://github.com/Dennis10181024/PocketKB/tree/950abf21a7080715af9470684b4c7a3b77a347a7)。整合分支 `feat/guided-conversation-simulation` 的 Draft PR 送往 `codex/dennis-history-export`。
- 在 [任務清單](https://github.com/Dennis10181024/PocketKB/issues?q=is%3Aissue+is%3Aopen+GCS+in%3Atitle) 找前置工作已完成、無負責人、沒有重複 PR 的項目。先將自己設為 Assignee，再讀一次確認。若有其他人同時認領，先在該 Issue 協調。每人一次主責一項，完成再領下一項。
- 從最新遠端整合分支建立獨立功能分支，例如 `feat/gcs-t02-chat`。保全既有修改，僅提交本項差異。功能 PR 的 base 選整合分支，內文以 `Refs #實際編號` 連結任務。不要把 T 編號當成 GitHub 編號。
- 認領人在 Issue 記下工作範圍、共用檔案區段和阻礙。若兩項會改同一函式，先決定合入順序。提 PR 後請另一人審查，由有權限且獲授權者合併。驗收通過並合入後才手動關閉 Issue，核對總表勾選。非預設分支不依賴自動關單。
- 完成回報附候選 SHA、實際命令、exit、斷言結果及缺口。分開記錄 PASS、FAIL、BLOCKED、NOT RUN。自審記 SELF_REVIEW。具名審查需標明版本。

## 第一階段的使用體驗

**一場演練可以全程用點選完成。** 以每場 4–6 次主決策、3–5 分鐘為試玩目標，先測再調整。簡化重複旁白、確認按鈕與模型等待，保留必要知識、情境判斷與無障礙操作。這些時間尚待實機驗證。

1. 開場說明身分、時間、位置、周圍人物與正在做的事。後續只呈現玩家可合理感知的訊息，分清旁白、事件、NPC 和教練。優先使用內建圖。保留內容提醒、暫停與退出。
2. 在現有 Compose `LazyColumn` 追加訊息，含圖片、觀察、行動、理由、追問、回答、教學、後果、結局及復盤。往上閱讀不強拉回底部。歷史訊息唯讀，只有當前操作可送出。
3. 點選行動先預覽，可取消、改選及補充文字。確認才鎖定 option ID。補充文字不改寫行動。選對時直接顯示簡短固定原理。部分正確僅在遺漏核心條件時追問。
4. 需要理由時，依行動提供 2–4 個可信的想法，避免暗示標準答案。已有理由不重問。點選只填入輸入框，可改寫、清空或自行輸入。允許不知道、拒答與跳過。
5. 每次錯誤最多一次針對理由的追問。依節點預先設計引導方向與相符的回答建議，使用相同可編輯輸入框。回答追問就完成反思，不再要求重選原題。免額外推理產生選項。離題或建議不合適時用通用回答或同方向的劇本引導。
6. 程式固定顯示判定和必要教材，Gemma 參考玩家實際理由、追問與回答做簡短解釋。可跳過模型等待。結算首次行動，實際補救另有合法決策，反思不重計分。教學、查閱、推理及背景等待都不推進模擬時鐘。

## 最小工程範圍

Android Kotlin 路徑以 `android/app/src/main/java/com/pocketkb/android/` 為根。優先擴充既有元件，不預設新增對話管理器、研究紀錄系統或重寫引擎。

| 接點 | 責任與驗收 |
| --- | --- |
| [ChoiceScreen](../android/app/src/main/java/com/pocketkb/android/ui/ChoiceScreen.kt) 和 [ChoiceViewModel](../android/app/src/main/java/com/pocketkb/android/ChoiceViewModel.kt) | 顯示與輸入分離。按 session、attempt、revision、操作階段核對請求，防重送，捨棄取消及過期回覆。保留字級與高對比。 |
| [ChoiceRuntime](../android/app/src/main/java/com/pocketkb/android/core/ChoiceRuntime.kt) 和 [ChoicePack](../android/app/src/main/java/com/pocketkb/android/core/ChoicePack.kt) | 引擎獨占合法性、事件、狀態、評分、傷勢及結局。保留摘要驗證、重試與重播。確認新短劇本的計分分母、結局和補救條件。 |
| [DrillHistory](../android/app/src/main/java/com/pocketkb/android/data/DrillHistory.kt) | 優先沿用 Room 與既有保存流程。中斷恢復已顯示的歷史和待操作階段，區分未送草稿與已提交內容。錯版不套用。維持舊紀錄、匯出和清除相容性。 |
| [CoachFollowUp](../android/app/src/main/java/com/pocketkb/android/ai/CoachFollowUp.kt)、[ChoiceAiService](../android/app/src/main/java/com/pocketkb/android/ai/ChoiceAiService.kt)、[DebriefRag](../android/app/src/main/java/com/pocketkb/android/ai/DebriefRag.kt) | 僅傳當前可見情境、必要近期對話與同版教材。理由視為資料。教練內容檢查保留危險建議、知識衝突、劇情洩漏。移除固定開頭、逐字重疊等僵硬拒絕條件。保留場景安全條件，獨立問答的來源驗證不變。 |

模型未就緒、空白、失敗、取消、主動跳過與內容拒絕分開處理。使用已審的固定引導，區分模型與劇本來源，沿用既有診斷欄位。CPU、GPU、無模型三種路徑都能完成。演練查閱唯讀，取消或撤回不得改寫決策或回填失效來源。

## 劇情範圍

[共用劇情目錄](../web-pwa/scenarios/choice/) 由 Android [建置設定](../android/app/build.gradle.kts) 同步。沿用已公開的 [補充情境](../web-pwa/scenarios/choice/transfer-v1.json)、[畫面與引導資料](../web-pwa/scenarios/choice/scenes.json) 及核可教材。將必要原理融入主線，路線未遇到的核心內容由固定復盤補足，包含提前結局。主動退出不得被強迫答完。私人對照由內容負責人於授權位置驗收。

| 任務 | 劇情包 | 設計方向 |
| --- | --- | --- |
| T06 | [學校地震](../web-pwa/scenarios/choice/earthquake-school.json) | 先做完整示範。以自己感受到的搖晃和疏散途中環境變化取代通知隔壁班的任務。 |
| T07 | [宿舍火災](../web-pwa/scenarios/choice/fire-dorm.json) | 用路線可用性串起不同後果，合併重複提醒室友與回報位置。 |
| T08 | [低窪住家的水聲](../web-pwa/scenarios/choice/flood-low-home-draft.json) | 用警戒、現地變化、移動與災後階段串起自身決策。 |
| T09 | [板南線車廂的突發騷動](../web-pwa/scenarios/choice/metro-attack-draft.json) | 保持有限視角，銜接車廂、月臺與站外資訊。保留內容提醒。 |
| T10 | [震後樓道裡的焦味](../web-pwa/scenarios/choice/earthquake-fire-draft.json) | 同一路線因震損、煙況及設備狀態改變而需要重判，避免重複兩場單災害教學。 |

不複製測驗題型，不降低條件判斷難度。刪除與核心無關的獨立決策、重複練習和冗長補救。保留必要敘事與有因果依據的後果，不臆造傷勢。不要重寫其餘四包、Web 聊天室、雲端圖片服務或模型下載系統。

每包只改自己的資料及共用檔中相應鍵。審查既有產生工具，避免整批覆寫。同步該包摘要、來源、圖片、引導、向量測例和跨平台預期。T11 整合者核對最終集合及正式模式的五場入口，保留待審標示。不得透過取消摘要或跳過測試讓舊資料通過。

## 順序與驗收

- T01 對齊最小介面。T02 畫面、T04 教練、T06 地震可分頭處理。T03 接輸入，T05 處理恢復。T02–T06 先聯測地震，留下一段正常、錯誤、補救和無模型的結果。再擴到 T07–T10，T11 統整，T12 實機驗收及交付。
- 依變更選用 [Android 測試](../android/app/src/test/)、[裝置測試](../android/app/src/androidTest/) 與 [共用測試](../online-coach/test/)。從根目錄可執行 `node --test online-coach/test/choice-pack.test.js online-coach/test/guided-scenes.test.js`。核對 Web 入口、其他四包、原有問答、紀錄與模型設定。打包和實機結果分開記。
- 工程驗證用合成輸入與模型替身。公開提交、PR、Issue、截圖及測試輸出不可含私人測驗、答案、受試者資料、密鑰或未公開研究材料。保留來源權利與版次。正式內容走 Gate S，真實研究走 Gate R，工程通過不等於正式批准。

## 第二階段，T12 驗收後再開始

0.1.14 的演練以詞彙和知識錨點檢索，一般查詢另有 [BM25](../android/app/src/main/java/com/pocketkb/android/core/RagEngine.kt)。[既有評估](RAG_QA_REPORT.md) 記錄了基線。T13 驗證繁中嵌入與離線建庫，T14 在 Android 實作本地向量排序，T15 經 KnowledgeProvider 接回教練與問答，T16 比較同一語料的正確片段命中、無依據拒答、延遲及記憶體。保留原文引用、版本核對、撤回規則與詞彙備援。固定教材不因模型或索引缺失而消失。
