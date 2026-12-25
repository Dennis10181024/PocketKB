# T01｜從一次初選到一次結算

Refs #6，整合 PR #5。工程契約 v1，合成案例，草稿待審。以 0.1.14 的 950abf2 為產品基準，整合起點 76c2ed0。這份文件約定 T02–T06 的接法，尚未更動 Android 畫面與資料庫。

## 一、操作順序

沿用 ChoiceViewModel 的 CoachTurn 與 ChoiceInput。下表的英文字是共用階段值。畫面只讀取先前訊息和當前唯一可操作階段。

| 階段 | 可做的事 | 離開條件 |
|---|---|---|
| select、preview | 選擇、改選、補充、取消 | 取消回 select。確認時檢查目前選項、revision、未鎖定，原子鎖定首次 ChoiceInput，停止作答計時。補充文字不能改變 optionId |
| reason | 按建議填入草稿，可改寫、清空、手打 | 已有理由直接沿用。送出實際文字或選不知道、拒答、跳過 |
| asking、answer | 顯示同方向的一句追問，回答沿用可編輯輸入框 | 回答一次即完成反思，不重選原題。跳過等待改固定問句，跳過回答直達 teach |
| explaining、teach | 顯示固定判定、必要教材及通過檢查的短解釋 | 跳過等待仍顯示教材。選對或非核心遺漏直接 teach。教材只追加一次 |
| settle | 使用鎖定的 inputId、decisionId、optionId、revision 結算 | 寫入結果後才顯示事件及下一題或復盤。若引擎提供補救，另開新的 select，保留初選 |

用場次內穩定的 ID，不用按鈕位置、顯示文字或回答 ID 推算選項。以 decisionId 和 optionId 查已驗摘要的包內 class，畫面快照不含判定。correct 直接教學，misconception、risk_or_delay 走反思，partial 僅在該選項標記 coreGap=true 才追問。跳過理由、拒答直接給教材，不強迫補寫。不知道可走一次固定引導。預覽、查閱、反思與等候不呼叫 submitChoice。教學不揭露隱藏事件。主動退出不自動提交未結算行動。

## 二、資料接點

[地震合成資料](../online-coach/test/gcs-t01.json) 的 guidance 對應 scenes.json → packId → decisions → decisionId → guidance，以 optionId 為鍵。例中的 phases 是測試預期，不寫入劇本。

- 每筆包含 directionId、question、reasonSuggestions、answerSuggestions，partial 可加 coreGap。方向由內容端定義，例 cover_position 只詢問位置判斷。建議各 2–4 個非空字串，選取只填草稿，修改後送最終文字。模型不產生選項。追問偏離方向就回同一方向的固定問句。
- 缺 guidance 時沿用 frame、ask、reasonCues 和既有教材。若舊問句要求重選，改問「剛才哪個現場線索影響了你的判斷？」。缺少或無效的建議以「我還不確定」「我想先保留看法」填入，另保留跳過。無 coreGap 預設 false。舊 responses 與 reflection.answerId 供舊資料閱讀，新回答不得假造 optionId。
- 初選與反思分開。內部草稿存 text、suggestionIndex（手打為空）、edited。提交後保存實際 reason、question、answer、directionId 和各自的狀態（submitted、unknown、declined、skipped）。編輯建議不改寫原文資料。既有研究匯出不自動擴充。
- T04 接收當前可見情境、同版教材、鎖定行動、已送理由及方向。解釋階段才加實際問答。沿用 LocalAiService 和既有安全檢查，問答來源核對不放寬。記錄來源 model 或 script、requestId 與拒絕原因，區分未載入、空白、服務失敗、取消、跳過、檢查拒絕。無模型可全程用固定教材。

## 三、歷史、取消和恢復

1. 訊息包含 id、role、文字或 frame、來源。id 以 sessionId / attempt / revision / role / ordinal 組成，ordinal 在同一回合相同角色內遞增並保存。角色含開場、圖片、旁白、事件、同伴、觀察、初選、理由、追問、回答、教學、後果、結局和復盤。按追加順序顯示，重組依 id 去重，舊項唯讀。
2. 每次推理發新 requestId。只有 digest、sessionId、attempt、revision、phase、requestId 全部相符且仍在等候才採用，採用後立即消耗該 ID。略過、離頁、重試、換場、清除或撤回先讓 ID 失效再 cancel。只在仍停於原階段且要求繼續時使用固定回退。取消查閱不動演練。
3. T05 把版本、引擎快照、歷史、草稿、鎖定輸入、目前階段與已結算標記一起保存。背景暫停有效計時。恢復時未送草稿可編輯，已確認不可改。等待中斷作廢舊請求，採固定回退，不重發推理。結算前中斷只可續用同一 inputId。結算後依已存 revision 與歷史恢復，不重播。錯版拒套，舊快照無對話時沿用舊流程，不杜撰歷史。
4. 沿用 settle 的複製、提交、持久化、顯示順序。請求過期不追加訊息、不改分。補救是否推進時鐘由引擎決定。比對結局用 state.ending.type 與 injury，復盤顯示文字不當代碼。

## 四、分工及交接順序

| 任務 | 負責區段 | 交接 |
|---|---|---|
| T02 #7 | ChoiceScreenContent、CoachConversation、ScenePhoto、ChoiceScreenState 的歷史呈現 | 先合入唯讀訊息與底部輸入槽。保留閱讀位置、字級與高對比 |
| T04 #9 | CoachFollowUp、ChoiceAiService、DebriefRag 和 ViewModel 推理呼叫 | 可平行寫服務。由 T03 持有 sendCoachReason 入口，T04 提供追問及解釋函式，T03 接線，避免雙改 |
| T06 #11 | earthquake_school 的包、scenes.json 專屬鍵、transfer、profiles、摘要與測例 | 只由 T06 編輯地震資料。同步新 ID、引導方向與短版預期。T03 用合成資料開發 |
| T03 #8 | T02 輸入槽、choose、editCoachReason、sendCoachReason、reflectOn | T02 合入後接預覽、可編輯建議與文字回答。取代以行動 ID 重選的流程 |
| T05 #10 | persist、display、settle、恢復、DrillHistory、ChoiceRuntime.save/restore | T03 後交接狀態保存，等 T04 和 T06 合入同一 SHA 後主持地震聯測 |

T05 記錄同版全點選正常、錯誤、實際補救和無模型四條路線。T02 驗證歷史與讀序，T03 核對輸入，T04 測取消及晚到結果，T06 查事件先後與教材。另在草稿、鎖定、等待、結算後各中斷一次。驗收後再展開其餘四包。正式內容與研究核准分別走 Gate S、Gate R。

## 五、基準與限制

在專案根目錄執行。兩路均以既有 JS 狀態機走到復盤，其餘行動採包內 correct。T06 改版時須同步本案例並在此保留 0.1.14 的結果。

| 命令 | exit | 結果 |
|---|---|---|
| `node --test online-coach/test/choice-pack.test.js online-coach/test/guided-scenes.test.js` | 0 | PASS 387/387 |
| `node --test online-coach/test/gcs-t01.test.js` | 0 | PASS 4/4，含缺建議、過期回覆、正常及錯誤路徑 |

正常初選 take_cover 進 companion，第 7 刻 SELF_EVACUATION / NONE。錯選 use_triangle 後，即使反思已完成仍進 cover_retry。補救 cover_retry_ok 不另耗一刻，最後 DELAYED_EVACUATION / MILD。重送同一 inputId 不新增紀錄。

SELF_REVIEW。操作階段、回退和中斷以測試替身示範，沒有驗證正式 UI 或 Room。Android 聊天室、實機模型、打包與 3–5 分鐘目標為 NOT RUN，留給後續任務。
