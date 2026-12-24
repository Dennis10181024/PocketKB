# PocketKB 0.1.13 個人開場與本地教練

研究團隊試玩草稿，待人工審查。適用 Android 分支試玩版、電腦 Chrome 的 play.html。正式實驗模式仍關閉上傳。請先以無人、無門牌的公共空間測試，切勿把金鑰、照片或試玩紀錄放上 GitHub。

## 先試離線對話

1. 覆蓋安裝 0.1.12 分支試玩版。選宿舍火災，確認已下載並載入 Gemma 4 E2B。可以直接用預設圖，不需要 Gemini 帳號。若確認要在手機上測完全離線，可在準備好模型後開飛航模式。
2. 選搭電梯，理由輸入「電梯還亮著應該有電可以下樓」。看追問有沒有針對燈亮的判斷。重來改填「小岑腳痛我怕她走不動」，比較追問。也可試低窪淹水，在進水後選涉水碰電箱，輸入「水很淺而且我有穿鞋」。
3. 題目屬於迷思、不完整或危險時，先送出理由。App 從當前劇本檢索一段依據，Gemma 只看這段資料、當下的題目或分支線索、所選做法和理由，生成一個問句。問句要用繁體中文，要呼應理由，並通過長度、劇透、危險方向與分支檢查。這些檢查仍可能漏判或誤擋，不等於專家審查。
4. 「本地 Gemma」代表實際採用模型問句。「劇本引導」代表模型未就緒、檢查未通過、發生錯誤或玩家主動改用劇本。Android 等待時可按「改用劇本追問」，網頁另有 40 秒追問上限。接著在既有選項中重新判斷，看到第二次選擇的說明，以及對第一次選擇的教練回饋。兩次生成各自有備援。只有第一次決定推進劇情和計分。
5. 回顧核對當時的追問與回答。匯出研究紀錄時，coach_feedback 的 reflection 含實際採用的 question、source（model 或 script）、validation、獨立 requestId、passageIds、model、ttftMs、totalMs、answerId、answer、correct、reply、elapsedMs 等。例外或手動跳過時部分模型欄位可能無值。作答時間從追問可回答時開始，不含等待生成的時間。正式使用前須確認同意書涵蓋相關文字資料。

## 申請與設定圖片服務

1. 登入 [Google AI Studio 的 API Keys](https://aistudio.google.com/apikey)。接受條款後選專案，若既有專案沒有出現，在 Projects 選 Import projects。建議為研究另建專案，在該專案建立 API 金鑰。參考 [官方金鑰說明](https://aistudio.google.com/docs/api-key)。
2. 依 [Google 帳務說明](https://aistudio.google.com/docs/billing) 在對應專案選 Set up billing，依帳戶提示連結帳單、按需購買預付額度。預設使用 [Gemini 3.1 Flash Image 標準費率](https://aistudio.google.com/docs/pricing#gemini-3.1-flash-image)，每次請求一張 16:9、1K 圖片。1K 圖片輸出約 US$0.067，另計文字、輸入照片等。金鑰只在自己的電腦輸入，不貼給組員或 AI。
3. Windows 安裝 Node.js 20 以上，在專案根目錄開 PowerShell。電腦單機試玩執行下列命令。若已設 GEMINI_API_KEY 會沿用，否則會提示隱藏輸入，貼上金鑰並按 Enter。腳本不寫入檔案。

```powershell
powershell.exe -NoProfile -ExecutionPolicy Bypass -File .\scripts\start-photo-play.ps1 -Limit 5
```

4. 開啟 http://127.0.0.1:4173/play.html ，進入一般試玩，選一個情境後展開「用自己的照片生成開場（選填）」。選照片、查看預覽，輸入終端機顯示的本次配對碼，再按「同意上傳並生成一張」。在按下同意之前，選取照片僅在本機預覽。先用不含私人資訊的測試照。請比對原有物件和出口，若 AI 圖失真就改用內建圖。後續演練使用原本的 184 格離線示意圖，沒有逐幕 API 費用。
5. 按 Ctrl+C 結束服務。腳本預設每次啟動上限 5 次，配對檢查不扣次數。上游呼叫即占一次，失敗也算。重新啟動會換配對碼並重設次數，並非帳戶總消費上限。直接使用 play-server.js 則預設 20 次，需自行提供 POCKETKB_PHOTO_CODE 和 GEMINI_API_KEY。可用 POCKETKB_IMAGE_MODEL 切換相容的 generateContent 圖片模型。

### Android 試玩方法

- **USB 連接自己的 Windows 電腦**。先關閉前述伺服器。僅連一台已授權 USB 偵錯的手機，安裝 [Android Platform Tools](https://developer.android.com/tools/releases/platform-tools) 並讓 adb 在 PATH 或專案的 android/.tooling/android-sdk/platform-tools。執行下列命令，手機在照片預覽下勾選「USB 本機試玩」，輸入配對碼。只對分支除錯版固定的 127.0.0.1:4173 開放這條路徑。測完停止服務，關閉 USB 偵錯。若非正常中斷仍有轉送，確認是本次建立的對應後再執行 adb reverse --remove tcp:4173。

```powershell
powershell.exe -NoProfile -ExecutionPolicy Bypass -File .\scripts\start-photo-play.ps1 -Usb -Limit 5
```

- **同一個私人網路上的 HTTPS**。團隊已有與電腦區網 IP 相符、手機信任的伺服器憑證和私鑰時，可執行下列命令。App 填入終端機顯示的 https 網址至連接埠為止，不包含 /play.html，另填配對碼。一般 HTTP 區網及自簽但未受信任的憑證不能使用。不要公開轉送連接埠。遠端組員只安裝 APK 時沒有共用圖片服務可用，可直接用固定圖遊玩，或自行在可信電腦設定。

```powershell
powershell.exe -NoProfile -ExecutionPolicy Bypass -File .\scripts\start-photo-play.ps1 -Cert C:\certs\server.pem -Key C:\certs\server-key.pem
```

### 圖片資料流與限制

送出前會先以 HEAD 檢查服務與配對，通過後才上傳長邊不超過 1024 像素、重新編碼的 JPEG。試玩伺服器依九個劇本的開場設定編輯提示，呼叫 [Gemini 圖片 API](https://aistudio.google.com/api-reference/generate-content)。只取第一張非思考過程的圖片。照片和生成圖不寫進演練紀錄，系統不自動上傳理由、場次或模型對話。縮圖仍可能有個資，並未在送出前自動遮罩。Google 會處理圖片，取消無法收回已送出的資料。未啟用、配對失敗、達到上限或逾時都能用內建圖繼續。圖像不改變場景判定。

## 離線 Gemma 實測

開發用合成理由，非受試者資料。2026-12-24 台北時間 22:43–22:45，筆電 Chrome WebGPU、LiteRT-LM Web 0.20.1、Gemma 4 E2B。使用 scripts/followup-live.js 加本機模型路徑，驗證匯入後斷網。首輪試跑發現畫面順序會洗牌，以下固定使用劇本選項重新測試。表內保留未採用的原始問句，正式畫面遇到未通過時改用劇本。數字為整個生成請求時間，包含首次載入，不能當成 Android 手機 TTFT。

| 選項 | 測試理由 | 原始問句 | 檢查 | 毫秒 |
|---|---|---|---|---:|
| peek | 我想找比較沒煙的地方 | 你認為走廊的哪個方向比較可靠？ | no_reason_link | 18658 |
| elevator | 電梯還亮著應該有電可以下樓 | 電梯還亮著，你覺得那電路還能正常運作嗎？ | pass | 417 |
| elevator | 小岑腳痛我怕她走不動 | 你覺得「腳痛」這個判斷在火災情況下，是否能完全預測到小岑的實際狀況呢？ | pass | 595 |
| use_triangle | 櫃子旁的空隙應該夠大 | 你認為那個空隙真的夠大嗎？ | pass | 294 |
| metro_distance_myth | 我想拍影片給警察當證據 | 拍下畫面是否能完全證明事件的真實性？ | no_reason_link | 322 |
| flood_power_myth | 放在桌上就碰不到水了 | 桌上離水遠一點，這個判斷是否可靠？ | pass | 337 |
| flood_wet_panel_risk | 水很淺而且我有穿鞋 | 穿鞋是否能確保安全？ | pass | 223 |
| typhoon_light_myth | 蠟燭很亮找東西比較快 | 蠟燭的亮度是否能確保安全，減少火災風險？ | pass | 364 |
| home_cover_myth | 抓緊櫃子它就不會倒了 | 你說的「抓緊櫃子」這個動作，在這種情況下會有多大的穩定性？ | pass | 513 |
| slide_alert_myth | 去年的路線我很熟 | 去年收到的警訊在這次路況判斷上還夠準確嗎？ | pass | 416 |
| lake_alert_myth | 鄰居住很久應該比較懂 | 鄰居的說法是否一定比較可靠？ | leading | 264 |
| quakefire_cover_myth | 杯子打破會割到腳 | 你認為接住杯子是否可靠？ | pass | 256 |

共 9/12 採用。探看走廊和捷運拍影片兩題未對上理由中的具體詞，後者可能是同義改寫被誤擋。堰塞湖一題的「一定」被引導語規則擋下，反問句仍有改善空間。通過檢查不代表教學品質合格，例如腳痛那題仍有書面語感。

## 驗證範圍

- Node 736 項、Kotlin 100 項含共用向量、嚴格劇本檢查通過。Web 九組流程通過，包含上傳前預覽、配對失敗不送照片、替身生成只用於開場、追問與原分支結算。首次網頁回歸測試未等待非同步追問，修正等待與新增紀錄斷言後重跑通過。
- Windows PowerShell 啟動與本機 HEAD 配對用測試憑證驗證。未設定真實 Gemini 金鑰，未送出真實照片，未執行付費生成。Android 真機、相簿、Gemma 推論、USB 與區網實際生成尚待試玩。
- Android arm64 套件 com.pocketkb.android.dennisTrial，versionCode 14，0.1.13-professor。APK 89,836,681 bytes，與 0.1.12 同憑證，SHA-256 為 3A50446DAEAC4A6DFE0ADCB0FD81C693617C9EB921F54C49605223EECA7A9824。
- Android API 35 唯讀模擬器安裝成功，ChoiceScreenTest 回報 14 項通過。另用 prepare、強制停止、verify 兩次獨立執行驗證重開後續玩。
