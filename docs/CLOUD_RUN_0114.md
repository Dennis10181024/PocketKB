# PocketKB 0.1.14｜用 Google Cloud Run 產生個人化開場圖

研究試玩草稿，待人工審查。這是選填功能。只要一位主持人完成部署，組員不必開 Google Cloud 帳戶，不需要你的電腦或同一個 Wi-Fi。正式實驗模式仍不提供照片入口。**安裝 APK 不會自動開通雲端服務。**

## 一、主持人申請一次

1. 用你有權管理帳單的 Google 帳號登入 [Google Cloud 建立專案](https://console.cloud.google.com/projectcreate)。若學校有雲端或研究資料政策，先確認可使用的帳號與付款方式。建立獨立測試專案，例如 `PocketKB Images`。有「無機構」且適用才能選。記下 **專案 ID**（例如 `pocketkb-images-abc123`，請用自己的值），不是名稱，也不是純數字編號。
2. 開 [Cloud Billing](https://console.cloud.google.com/billing)，選「我的專案」，確認剛建立的 ID 有連結有效帳單帳戶。沒有就按「建立帳單帳戶」，如實選所在地與付款資料，再由專案旁的動作選單連結帳單。只在 Google 網站填寫。確認預算授權後才啟用付費。不要為了測試把既有共用專案改成公開。
3. 進入「帳單 → 預算與快訊」，只勾該專案，設一個可以接受的小額月預算和 50%、90%、100% 電郵通知。**一般快訊不會自動停用服務**，帳單也可能延後反映。[Google 預算說明](https://docs.cloud.google.com/billing/docs/how-to/budgets)
4. 同帳號開 [Google AI Studio](https://aistudio.google.com/)，第一次進入先看使用條款。到 Dashboard → Projects → Import projects，依 ID 選剛才的專案 → Import。專案已在清單就略過。進入該專案 Billing，確認可用 Gemini API 付費層級與圖片模型。如果出現 Set up billing，連結同一個帳單帳戶，依畫面要求完成驗證或預付。預付最低額通常為 US$5，實際以帳戶為準。試玩可先不啟用自動儲值。[計費說明](https://ai.google.dev/gemini-api/docs/billing)
5. 開 [API Keys](https://aistudio.google.com/apikey) → Create API key，命名 `pocketkb-image-test`，選 **同一個專案**。若可選 API 限制，只開 Gemini API（Generative Language API）。不要選只能由 Android 或特定網頁來源呼叫的限制，實際發出請求的是 Cloud Run。金鑰只在下面部署時的隱藏欄位使用。**不貼到聊天、GitHub、App 或命令列參數。** [官方建立金鑰說明](https://ai.google.dev/gemini-api/docs/api-key)

## 二、在瀏覽器部署

1. 在 [Cloud Shell](https://shell.cloud.google.com/) 或 Google Cloud 主控台右上角的 `>_` 開啟終端機。Google 提示時核對帳號並授權。請用自己的終端機，不分享螢幕。下面是 Linux 指令，不要貼在 Windows PowerShell。若已經有同名的 `pk14.zip` 或 `pocketkb014` 資料夾，先換一個空目錄。
2. 複製整段貼上。第一個指令從 [該版本發行頁](https://github.com/Dennis10181024/PocketKB/releases/tag/android-v0.1.14) 下載公開部署包。校驗不符時後面不會執行。

```bash
curl -fsSL https://github.com/Dennis10181024/PocketKB/releases/download/android-v0.1.14/PocketKB-0.1.14-Cloud-Shell.zip -o pk14.zip &&
echo 'c15c896e542d0665822ec6233b9dd41d9a7fa5156f206a29b29d91e93d494dc8  pk14.zip' | sha256sum -c - &&
unzip -oq pk14.zip -d pocketkb014 &&
python3 pocketkb014/scripts/cloud-run/deploy.py
```

3. 依提示輸入專案 ID。畫面會顯示該 ID、專案編號及費用提醒。確認是專用專案再輸入一次相同 ID。出現「請貼上 Gemini API 金鑰」才貼上剛才建立的金鑰，按 Enter。輸入不回顯是正常現象。等建置及部署完成。不要關閉分頁。
4. 看到「已完成服務配對檢查」及兩組 `PK14.` 開頭的邀請碼，表示兩組邀請碼都已透過 HTTPS 驗證。此時尚未驗證 Gemini 生圖權限。各私下分給一人，邀請碼也是通行憑證，不要轉貼截圖。**不需要在 App 打網址、重編 APK 或傳 API 金鑰。** 別人給的邀請碼會指向他管理的服務，請先核對畫面網址中的專案編號。
5. 部署後可以關閉 Cloud Shell 和筆電。重跑只需執行 `python3 pocketkb014/scripts/cloud-run/deploy.py`，會重新建置並讀取原本兩組邀請碼，已用次數不會歸零。若要換 Gemini 金鑰，先建立新金鑰，再加上 `--replace-key` 執行。確認新金鑰可用後，在 AI Studio 撤銷舊金鑰。

## 三、組員用手機驗收

1. 安裝 [0.1.14 Android ARM64 試玩版](https://github.com/Dennis10181024/PocketKB/releases/download/android-v0.1.14/PocketKB-0.1.14-Cloud-Trial-arm64.apk)，開啟一般試玩模式，選「開始情境演練 → 宿舍火災」。不必先下載 Gemma，雲端生圖跟本地教練是兩件事。
2. 關閉 Wi-Fi，用 4G／5G。按「用自己的照片生成開場（選填）」，先用自己的空教室或空房間照片，避開人臉、地址、證件及螢幕內容。照片選取後只會在手機上預覽。
3. 選「雲端邀請碼」，貼入自己那組完整的碼。核對圖片服務網址、照片與同意說明後，按「同意上傳並生成一張」。手機先用 HEAD 查詢能否使用，再送出長邊最多 1024 像素的重新編碼 JPEG 和劇本代號。收到圖片時檢查是否僅取代第一幕，後續仍是內建圖。測完可按「清除邀請碼」（若已生成，可在下次選圖時清除），換人前關閉 App。
4. 使用錯碼時應被拒絕，不消耗次數。飛航模式、生成失敗或「停止等待，改用內建圖」均應能繼續演練。取消不能撤回已送出的影像或已產生的費用。回報時只需測試時間、情境、結果及錯誤提示，勿傳邀請碼或私人照片。

## 四、費用、資料與停止使用

- 試玩採兩組邀請碼，各最多 5 次，專案合計 10 次，沒有每日補充。通過檢查的 POST 會先預占一次，後續被模型拒絕、失敗或取消也不退還。HEAD 不呼叫 Gemini。這是應用程式的生成次數上限，無法限制同一金鑰被其他程式使用或其他 Google Cloud 費用。
- 預設 `gemini-3.1-flash-image`，16:9、1K。[圖片模型](https://ai.google.dev/gemini-api/docs/image-generation)與[價格表](https://ai.google.dev/gemini-api/docs/pricing)以 Google 最新說明為準。圖片輸出若按每張 US$0.067 計，10 張約 US$0.67，另計輸入、文字、[Cloud Run](https://cloud.google.com/run/pricing)、建置、映像、密鑰和儲存等成本。預付儲值和實際單次費用分開計算。
- [Cloud Run 原始碼部署](https://docs.cloud.google.com/run/docs/deploying-source-code)只傳 Dockerfile 和 3 支 JS。台灣區 `asia-east1` 的 `pocketkb-images` 接受公開連線，由程式驗證邀請碼。最少 0、最多設定 2 個執行個體，每個同時處理 1 筆。攻擊流量仍可能產生基礎設施費用，限小規模試玩。正式實驗開放前另審同意條款、保存、存取控制和防濫用。
- 建置帳戶 `pocketkb-builder` 與執行帳戶 `pocketkb-photo` 分開。[Secret Manager](https://docs.cloud.google.com/run/docs/configuring/services/secrets) 保存 Gemini 金鑰和邀請種子。執行帳戶僅授予讀取圖片金鑰與專用計數桶的物件權限。私有桶 `pocketkb-usage-專案編號` 的 `usage.json` 只保存名額代號與計數，以[版本條件寫入](https://cloud.google.com/storage/docs/request-preconditions)避免超額。請勿清除或手改計數。
- App 不把照片、邀請碼或生成圖寫進研究紀錄。服務程式不將照片存檔。Google 的基礎設施可能保留請求中繼資料（例如 IP），Gemini 依其[服務條款](https://ai.google.dev/gemini-api/terms)處理上傳內容。Cloud Run 位於台灣不代表所有模型處理都在台灣。
- 暫停使用時進入 [Cloud Run 服務](https://console.cloud.google.com/run)，確認專案與區域後刪除 `pocketkb-images`，會立即影響所有組員。若邀請碼外流，先停用服務，不要直接重跑舊碼。若永久結束，撤銷 API 金鑰並檢查 Secret Manager、Artifact Registry 和 Cloud Storage 的殘留費用。只在確定是無其他用途的專案、無須保留資料後，才考慮關閉該專案。

## 五、常見問題與驗證邊界

| 看到什麼 | 下一步 |
|---|---|
| 帳單未啟用 | 核對專案 ID、Cloud Billing 連結和 AI Studio 的額度。 |
| IAM / permission denied | 確認使用專案管理者帳號。新建權限可能尚未生效，稍等後重跑。學校限制公開服務時請找管理員，不要自行放寬組織政策。 |
| 配對檢查未通過 | 到 Cloud Run 確認服務已就緒、允許外部連線且有[預設網址](https://docs.cloud.google.com/run/docs/triggering/https-request)。勿把邀請碼放進網址。 |
| 403 / 424 / 429 | 分別先查邀請碼、Gemini 金鑰或模型權限、剩餘額度或服務忙碌。 |
| 503 / 504 | 前者查密鑰和計數桶權限，後者可能是逾時。請先用內建圖，避免連續重送。 |

本機驗證包含 APK 簽章、Android 模擬器、分支試玩流程、假 Gemini 回應、跨執行個體搶最後一份額度，以及部署指令模擬。尚未在持有人專案實際部署，未使用真實照片或付費 API，仍需完成章節三的跨網路驗收。
