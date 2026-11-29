# 低窪淹水旁白工作表

**草稿，待人工審查。** 保留核心句，供 Claude 手寫。每列是一個正式 key，改寫時維持結算資料與引用關係。

觸發欄列出資料節點與條件所在路徑。同回合欄前 6 名依狀態圖中共同結算的次數排序，次數並非真人資料。開場、觀察和單獨問同伴通常獨立顯示。字數不計空白與標點。

| key | 角色 | 何時觸發 | 同回合常出現 | 目前內容 | 目標字數 |
| --- | --- | --- | --- | --- | --- |
| `opening` | opening | initial（initial） | — | 天快黑了，我和合租的阿哲還待在低窪街道旁的一樓住家。大雨敲得窗框喀喀響，外頭的排水口也不時冒出水聲，巷口路燈在水上抖成幾條光線。我走到玄關旁，聞見從門外飄來的濕泥味，屋內這側目前還是乾的。阿哲在我旁邊攥著車庫鑰匙，目光一直停在坡道入口。（108 字）<br>傍晚下起大雨，我和阿哲剛好都在合租處的一樓。雨點沿著窗框落成一串細響，門外的水聲卻比平常近，巷口路燈照出一片晃動的反光。我站在乾燥的地板上，門外帶進一點濕泥味，光看水面分不出那裡到底有多深。阿哲從身上翻出鑰匙，擔心停在地下車庫的車子。（107 字） | 100–160 |
| `principle_flood_power_act_ok` | action | flood_power_act_ok（catalog.principles.0.normal） [{"when":{"all":[{"fact":"handsDry","eq":true},{"fact":"floorDry","eq":true},{"fact":"panelAccessible","eq":true}]}}]<br>flood_power → flood_power_ok（decisions.0.options.0） [{"when":{"clock":{"eq":0}}}] | `scene_flood_panel_off` | 我在乾燥位置關掉總開關，屋內的電器停了。（18 字）<br>我確認能安全到達，關掉屋內總電源。（15 字） | 10–35 |
| `principle_flood_wet_panel_act_ok` | action | flood_wet_panel_act_ok（catalog.principles.1.normal）<br>flood_wet_panel → flood_wet_panel_ok（decisions.1.options.0） [{"when":{"clock":{"eq":1}}}] | `scene_flood_basement` | 我沿還乾的一側後退，腳尖停在梯口。混水從電箱前拖出一條灰線。（27 字）<br>我退到乾側梯口，沒再靠近電箱。後方傳來水打在踢腳板的聲音。（26 字） | 10–35 |
| `principle_flood_basement_act_ok` | action | flood_basement_act_ok（catalog.principles.2.normal）<br>flood_basement → flood_basement_ok（decisions.2.options.0） [{"when":{"clock":{"eq":2}}}] | `scene_flood_road` | 我說我知道他怕車泡水，請他跟我退到乾處。阿哲終於把鑰匙鬆開一點。（29 字）<br>我先叫住阿哲，陪他站回乾側。他把車鑰匙收進口袋，緊了一陣的聲音放輕了。（31 字） | 10–35 |
| `principle_flood_road_act_ok` | action | flood_road_act_ok（catalog.principles.3.normal）<br>flood_road → flood_road_ok（decisions.3.options.0） [{"when":{"clock":{"eq":3}}}] | `scene_flood_vertical`、`peer_flood_2`、`delay_tier_3`、`delay_tier_2`、`delay_tier_1` | 我沒跟車出去，改往屋側的乾梯找上行動線。外面的車聲漸遠。（25 字）<br>我留在乾側，轉向屋內樓梯；巷口的水仍蓋著標線。（20 字） | 10–35 |
| `principle_flood_call_act_ok` | action | flood_call_act_ok（catalog.principles.4.normal）<br>flood_call → flood_call_ok（decisions.5.options.0） [{"when":{"clock":{"eq":5}}}] | `scene_flood_signal` | 我先念門牌和二樓的位置，再報兩人受困。接線員確認後問水和受傷狀況。（30 字）<br>手機一接通，我說出門牌、二樓與人數。電話那端重複一遍位置後接著確認水況。（32 字） | 10–35 |
| `principle_flood_signal_act_ok` | action | flood_signal_act_ok（catalog.principles.5.normal）<br>flood_signal → flood_signal_ok（decisions.6.options.0） [{"when":{"clock":{"eq":6}}}] | `scene_flood_recovery` | 我在乾燥高處揮手，救援人員看見了位置。（17 字）<br>我在窗內示意，沒有離開安全的站立處。（16 字） | 10–35 |
| `principle_flood_recovery_act_ok` | action | flood_recovery_act_ok（catalog.principles.6.normal）<br>flood_recovery → flood_recovery_ok（decisions.7.options.0） [{"when":{"clock":{"eq":7}}}] | `end_delayed`、`end_safe` | 我先不碰曾泡水的電器，請專業人員確認。（17 字）<br>我在乾燥位置等候檢查，沒有自行試電。（16 字） | 10–35 |
| `option_flood_vertical_ok` | action | flood_vertical_act_ok（catalog.principles.7.normal）<br>flood_vertical → flood_vertical_ok（decisions.4.options.0） [{"when":{"clock":{"eq":4}}}] | `scene_flood_call`、`delay_tier_3`、`delay_tier_2` | 我沿乾梯往上，二樓的地面摸起來仍乾。低處的水聲隔了一段。（25 字）<br>我從乾的台階登上二樓平台，等阿哲從同一條乾梯上來。（23 字） | 10–35 |
| `flood_basement_partial` | action | flood_basement_partial（catalog.principles.8.normal）<br>flood_basement → flood_basement_partial（decisions.2.options.3） [{"when":{"clock":{"eq":2}}}] | `peer_flood_1`、`scene_flood_road` | 濕冷貼在我的掌心。我抓住扶手退開，喊阿哲別再往下看，他手裡還抓著鑰匙。（31 字）<br>坡道底下的水聲一陣一陣傳來。我抓著扶手讓出路，朝阿哲喊了一句，他還站在入口附近。（36 字） | 10–35 |
| `flood_wet_panel_act_risk_d1_ok` | action | flood_wet_panel_act_risk_d1_ok（catalog.principles.9.normal）<br>flood_wet_panel_act_risk_d1 → flood_wet_panel_act_risk_d1_ok（decisions.8.options.0） | — | 我喊阿哲留在乾處，請他立刻通報位置。（16 字） | 10–35 |
| `flood_wet_panel_act_risk_d2_ok` | action | flood_wet_panel_act_risk_d2_ok（catalog.principles.10.normal）<br>flood_wet_panel_act_risk_d2 → flood_wet_panel_act_risk_d2_ok（decisions.9.options.0） | `flood_wet_panel_act_risk_assisted`、`end_flood_wet_panel_act_risk_ending` | 我留在原處，向乾側回報身體的狀況。（15 字） | 10–35 |
| `flood_basement_act_risk_d1_ok` | action | flood_basement_act_risk_d1_ok（catalog.principles.11.normal）<br>flood_basement_act_risk_d1 → flood_basement_act_risk_d1_ok（decisions.10.options.0） | — | 我離開車旁，立刻說出地下車庫的位置。（16 字） | 10–35 |
| `flood_basement_act_risk_d2_ok` | action | flood_basement_act_risk_d2_ok（catalog.principles.12.normal）<br>flood_basement_act_risk_d2 → flood_basement_act_risk_d2_ok（decisions.11.options.0） | `flood_basement_act_risk_assisted`、`end_flood_basement_act_risk_ending` | 我跟阿哲留在一起，回報水勢和位置。（15 字） | 10–35 |
| `flood_road_act_risk_d1_ok` | action | flood_road_act_risk_d1_ok（catalog.principles.13.normal）<br>flood_road_act_risk_d1 → flood_road_act_risk_d1_ok（decisions.12.options.0） | — | 我打電話求助、報車號，再說所在位置。（15 字） | 10–35 |
| `flood_road_act_risk_d2_ok` | action | flood_road_act_risk_d2_ok（catalog.principles.14.normal）<br>flood_road_act_risk_d2 → flood_road_act_risk_d2_ok（decisions.13.options.0） | `flood_road_act_risk_assisted`、`end_flood_road_act_risk_ending` | 我握著手機，向外通報車旁水位變化。（15 字） | 10–35 |
| `hazard_flood_power_act_myth` | consequence | flood_power_act_myth（catalog.hazards.0.normal）<br>flood_power → flood_power_myth（decisions.0.options.1） [{"when":{"clock":{"eq":0}}}] | `delay_tier_1`、`scene_flood_wet_panel` | 我整理延長線，總開關還沒動，門外水又漲了一些。（20 字）<br>延長線搬高了，還沒切斷供電。（12 字） | 30–80 |
| `hazard_flood_power_act_risk` | consequence | flood_power_act_risk（catalog.hazards.1.normal）<br>flood_power → flood_power_risk（decisions.0.options.2） [{"when":{"clock":{"eq":0}}}] | `delay_tier_1`、`scene_flood_wet_panel` | 屋內電器仍帶電，進水前的可處理時間縮短。（18 字）<br>我忙著收物，總開關仍在供電。（12 字） | 30–80 |
| `hazard_flood_wet_panel_act_myth` | consequence | flood_wet_panel_act_myth（catalog.hazards.2.normal）<br>flood_wet_panel → flood_wet_panel_myth（decisions.1.options.1） [{"when":{"clock":{"eq":1}}}] | `scene_flood_basement`、`delay_tier_1`、`delay_tier_2` | 拖把還沒清乾，水在地上繼續擴大，我滑了一下。（19 字）<br>積水很快超過毛巾能吸收的範圍，我踩滑了。（18 字） | 30–80 |
| `hazard_flood_wet_panel_act_risk` | consequence | flood_wet_panel_act_risk（catalog.hazards.3.normal） [{"when":{"fact":"powerOff","eq":false}}]<br>flood_wet_panel → flood_wet_panel_risk（decisions.1.options.2） [{"when":{"clock":{"eq":1}}}] | — | 我踏入潮濕區接近電箱，隨即無法繼續移動。（18 字）<br>積水與電力設備形成危險，我無法自行離開。（18 字） | 30–80 |
| `hazard_flood_basement_act_myth` | consequence | flood_basement_act_myth（catalog.hazards.4.normal）<br>flood_basement → flood_basement_myth（decisions.2.options.1） [{"when":{"clock":{"eq":2}}}] | `peer_flood_1`、`scene_flood_road`、`delay_tier_2`、`delay_tier_1`、`delay_tier_3` | 我沒有叫他回來，阿哲在坡道口探頭。水在他腳邊拍了一下。（24 字）<br>阿哲聽見我請他去看，便往車道口多走一步，鑰匙在手裡撞得清脆。（27 字） | 30–80 |
| `hazard_flood_basement_act_risk` | consequence | flood_basement_act_risk（catalog.hazards.5.normal）<br>flood_basement → flood_basement_risk（decisions.2.options.2） [{"when":{"clock":{"eq":2}}}] | — | 低處持續進水，車庫回到樓梯的方向變得模糊。（19 字）<br>我跟到車庫深處，坡道回程已被水擋住。（16 字） | 30–80 |
| `hazard_flood_road_act_myth` | consequence | flood_road_act_myth（catalog.hazards.6.normal）<br>flood_road → flood_road_myth（decisions.3.options.1） [{"when":{"clock":{"eq":3}}}] | `scene_flood_vertical`、`peer_flood_2`、`delay_tier_2`、`delay_tier_3`、`delay_tier_1` | 我等車子先試，車燈只亮了一會兒便停住。水沿門邊又往前推了一截。（28 字）<br>我等候其他車經過，沒人開過看不清的路面。這段等待讓低處更難走。（28 字） | 30–80 |
| `hazard_flood_road_act_risk` | consequence | flood_road_act_risk（catalog.hazards.7.normal）<br>flood_road → flood_road_risk（decisions.3.options.2） [{"when":{"clock":{"eq":3}}}] | — | 車在積水路段停住，水位仍在變。（13 字）<br>我進了積水路段，車輛已無法前行。（14 字） | 30–80 |
| `hazard_flood_call_act_myth` | consequence | flood_call_act_myth（catalog.hazards.8.normal）<br>flood_call → flood_call_myth（decisions.5.options.1） [{"when":{"clock":{"eq":5}}}] | `scene_flood_signal`、`wait_flood_location_1` | 我等房東回覆，救援單位仍未收到確切位置。（18 字）<br>房東還沒答覆，我和阿哲的位置尚待確認。（17 字） | 30–80 |
| `hazard_flood_call_act_risk` | consequence | flood_call_act_risk（catalog.hazards.9.normal）<br>flood_call → flood_call_risk（decisions.5.options.2） [{"when":{"clock":{"eq":5}}}] | `scene_flood_signal`、`wait_flood_location_1` | 照片已貼出，消防仍未收到樓層和位置。（16 字）<br>我盯著貼文等待，救援人員未能靠這張照片找到我。（21 字） | 30–80 |
| `hazard_flood_signal_act_myth` | consequence | flood_signal_act_myth（catalog.hazards.10.normal）<br>flood_signal → flood_signal_myth（decisions.6.options.1） [{"when":{"clock":{"eq":6}}}] | `scene_flood_recovery`、`wait_flood_location_1`、`wait_flood_location_2` | 我下到水邊，腳一滑撞到台階。（12 字）<br>低處比我預想濕滑，我差點站不穩。（14 字） | 30–80 |
| `hazard_flood_signal_act_risk` | consequence | flood_signal_act_risk（catalog.hazards.11.normal）<br>flood_signal → flood_signal_risk（decisions.6.options.2） [{"when":{"clock":{"eq":6}}}] | `scene_flood_recovery`、`wait_flood_location_1`、`wait_flood_location_2` | 門口仍有水，我到了不容易移動的低處。（16 字）<br>迎到入口時，救援方反而要重新確認我在哪。（18 字） | 30–80 |
| `hazard_flood_recovery_act_myth` | consequence | flood_recovery_act_myth（catalog.hazards.12.normal） | `end_delayed`、`end_recovery_check_delay` | 我看了外觀，但內部仍未經檢查。（13 字）<br>我請房東試著恢復供電，設備卻還沒經過檢查。（19 字） | 30–80 |
| `hazard_flood_recovery_act_risk` | consequence | flood_recovery_act_risk（catalog.hazards.13.normal）<br>flood_recovery → flood_recovery_risk（decisions.7.options.2） [{"when":{"clock":{"eq":7}}}] | `end_delayed`、`end_recovery_check_delay` | 潮氣留在延長線上。我試插後看不出設備內部的狀況，還得等電工檢查。（29 字）<br>延長線還濕，我卻先試插了。這次動作增加了設備檢查，供電狀態仍需確認。（30 字） | 30–80 |
| `wet_panel_after_cut` | consequence | flood_wet_panel_slip（catalog.hazards.14.normal） [{"when":{"fact":"powerOff","eq":true}}] | `delay_tier_1`、`scene_flood_basement` | 我在濕地上滑倒，掌根撞到地面；仍得從乾的樓梯離開。（22 字）<br>總電源已切離，積水卻讓我失足，手掌擦到地面。（19 字） | 30–80 |
| `option_flood_vertical_myth` | consequence | flood_vertical_act_myth（catalog.hazards.15.normal）<br>flood_vertical → flood_vertical_myth（decisions.4.options.1） [{"when":{"clock":{"eq":4}}}] | `scene_flood_call`、`delay_tier_3`、`delay_tier_2`、`delay_tier_1` | 水聲追到半層下方，我急著轉身往上時腳踝一扭，扶著乾側欄杆到二樓。（29 字）<br>半層停留讓我必須倉促上行；踩到階緣時扭了腳，二樓只好靠扶手上去。（29 字） | 30–80 |
| `option_flood_vertical_risk` | consequence | flood_vertical_act_risk（catalog.hazards.16.normal）<br>flood_vertical → flood_vertical_risk（decisions.4.options.2） [{"when":{"clock":{"eq":4}}}] | `scene_flood_call`、`delay_tier_3`、`delay_tier_2`、`delay_tier_1` | 在低處繞路時小腿撞到台階。積水堵住門邊，我才折回乾梯走到二樓。（28 字）<br>我找不到能站穩的墊高物，轉回時撞到樓梯邊。最後沿乾梯上到二樓。（28 字） | 30–80 |
| `flood_wet_panel_act_risk_d1_myth` | consequence | flood_wet_panel_act_risk_d1_myth（catalog.hazards.17.normal）<br>flood_wet_panel_act_risk_d1 → flood_wet_panel_act_risk_d1_myth（decisions.8.options.1） | — | 我喊阿哲、伸手指向門口，再請他通知房東。（17 字） | 30–80 |
| `flood_wet_panel_act_risk_d1_risk` | consequence | flood_wet_panel_act_risk_d1_risk（catalog.hazards.18.normal）<br>flood_wet_panel_act_risk_d1 → flood_wet_panel_act_risk_d1_risk（decisions.8.options.2） | — | 再次接觸積水旁的設備增加感電風險。（16 字） | 30–80 |
| `flood_wet_panel_act_risk_d2_myth` | consequence | flood_wet_panel_act_risk_d2_myth（catalog.hazards.19.normal）<br>flood_wet_panel_act_risk_d2 → flood_wet_panel_act_risk_d2_myth（decisions.9.options.1） | `end_flood_wet_panel_act_risk_ending`、`flood_wet_panel_act_risk_assisted` | 我等房東聯絡阿哲後再提供位置。（14 字） | 30–80 |
| `flood_wet_panel_act_risk_d2_risk` | consequence | flood_wet_panel_act_risk_d2_risk（catalog.hazards.20.normal）<br>flood_wet_panel_act_risk_d2 → flood_wet_panel_act_risk_d2_risk（decisions.9.options.2） | `end_flood_wet_panel_act_risk_ending` | 再次靠近和接觸電箱使危險升高。（14 字） | 30–80 |
| `flood_basement_act_risk_d1_myth` | consequence | flood_basement_act_risk_d1_myth（catalog.hazards.21.normal）<br>flood_basement_act_risk_d1 → flood_basement_act_risk_d1_myth（decisions.10.options.1） | — | 我等樓上住戶先聯絡地下車庫的人。（15 字） | 30–80 |
| `flood_basement_act_risk_d1_risk` | consequence | flood_basement_act_risk_d1_risk（catalog.hazards.22.normal）<br>flood_basement_act_risk_d1 → flood_basement_act_risk_d1_risk（decisions.10.options.2） | — | 踏入急流使滑倒與受困風險升高。（14 字） | 30–80 |
| `flood_basement_act_risk_d2_myth` | consequence | flood_basement_act_risk_d2_myth（catalog.hazards.23.normal）<br>flood_basement_act_risk_d2 → flood_basement_act_risk_d2_myth（decisions.11.options.1） | `end_flood_basement_act_risk_ending`、`flood_basement_act_risk_assisted` | 我收起手機，等樓上住戶打電話來。（14 字） | 30–80 |
| `flood_basement_act_risk_d2_risk` | consequence | flood_basement_act_risk_d2_risk（catalog.hazards.24.normal）<br>flood_basement_act_risk_d2 → flood_basement_act_risk_d2_risk（decisions.11.options.2） | `end_flood_basement_act_risk_ending` | 返回進水低處使水中暴露增加。（13 字） | 30–80 |
| `flood_road_act_risk_d1_myth` | consequence | flood_road_act_risk_d1_myth（catalog.hazards.25.normal）<br>flood_road_act_risk_d1 → flood_road_act_risk_d1_myth（decisions.12.options.1） | — | 我打開車上警示燈、按喇叭，再向外招手。（16 字） | 30–80 |
| `flood_road_act_risk_d1_risk` | consequence | flood_road_act_risk_d1_risk（catalog.hazards.26.normal）<br>flood_road_act_risk_d1 → flood_road_act_risk_d1_risk（decisions.12.options.2） | — | 硬闖更深積水使車輛處境惡化。（13 字） | 30–80 |
| `flood_road_act_risk_d2_myth` | consequence | flood_road_act_risk_d2_myth（catalog.hazards.27.normal）<br>flood_road_act_risk_d2 → flood_road_act_risk_d2_myth（decisions.13.options.1） | `end_flood_road_act_risk_ending`、`flood_road_act_risk_assisted` | 我等接線員詢問後再提供水位的變化。（16 字） | 30–80 |
| `flood_road_act_risk_d2_risk` | consequence | flood_road_act_risk_d2_risk（catalog.hazards.28.normal）<br>flood_road_act_risk_d2 → flood_road_act_risk_d2_risk（decisions.13.options.2） | `end_flood_road_act_risk_ending` | 中斷聯絡又踏入急流，增加受傷風險。（15 字） | 30–80 |
| `scene_flood_wet_panel` | world | scene_flood_wet_panel（beats.0.normal） [{"at":1}]<br>presentation.look.1（presentation.look.1） [{"when":{"clock":{"eq":1}}}] | `delay_tier_1`、`hazard_flood_power_act_myth`、`hazard_flood_power_act_risk` | 我聽見玄關進水，電箱前的地面很快被蓋住。（18 字）<br>一層水從門底進來，切斷了安全抵達電箱的路。（19 字） | 30–80 |
| `scene_flood_panel_off` | world | scene_flood_wet_panel → isolated_before_water（beats.0.prevented.result） [{"at":1},{"when":{"fact":"powerOff","eq":true}}] | `principle_flood_power_act_ok` | 先前已切斷屋內總電源，屋內暗了一截。泥水到了電箱前，我仍看得到另一側乾處。（33 字）<br>屋內先前斷了電，只有窗外的光。水已到電箱前，乾側的樓梯口還可辨認。（29 字） | 30–80 |
| `scene_flood_basement` | world | scene_flood_basement（beats.1.normal） [{"at":2,"after":{"beat":"scene_flood_wet_panel","turns":1}}]<br>presentation.look.2（presentation.look.2） [{"when":{"clock":{"eq":2}}}] | `delay_tier_1`、`hazard_flood_wet_panel_act_myth`、`principle_flood_wet_panel_act_ok`、`delay_tier_2`、`wet_panel_after_cut` | 阿哲捏著車鑰匙，坡道下傳來流水聲。（15 字）<br>水往地下入口流，阿哲還在猶豫要不要移車。（18 字） | 30–80 |
| `scene_flood_road` | world | scene_flood_road（beats.2.normal） [{"at":3,"after":{"beat":"scene_flood_basement","turns":1}}] | `peer_flood_1`、`flood_basement_partial`、`hazard_flood_basement_act_myth`、`principle_flood_basement_act_ok`、`delay_tier_2`、`delay_tier_1` | 隔窗看出去，巷口水流把標線都遮住了，一輛車的煞車燈反光照在水面。（29 字）<br>車燈掠過巷口，水面反出一條紅線。底下的路在哪已經看不清。（25 字） | 30–80 |
| `scene_flood_vertical` | world | scene_flood_vertical（beats.3.normal） [{"at":4,"after":{"beat":"scene_flood_road","turns":1}}]<br>presentation.look.4（presentation.look.4） [{"when":{"clock":{"eq":4}}}] | `peer_flood_2`、`hazard_flood_road_act_myth`、`principle_flood_road_act_ok`、`delay_tier_3`、`delay_tier_2`、`delay_tier_1` | 入口傳來一陣撞水聲，門外的路斷了；室內樓梯上行的踏面還乾。（26 字）<br>我聞到水帶上來的泥腥味，一樓出口不再可走。抬眼仍看得到乾燥的二樓平台。（32 字） | 30–80 |
| `scene_flood_call` | world | scene_flood_call（beats.4.normal） [{"at":5,"after":{"beat":"scene_flood_vertical","turns":1}}]<br>presentation.look.5（presentation.look.5） [{"when":{"clock":{"eq":5}}}] | `delay_tier_3`、`option_flood_vertical_myth`、`option_flood_vertical_ok`、`option_flood_vertical_risk`、`delay_tier_2`、`delay_tier_1` | 樓上還乾，手機可以通話。（10 字）<br>我穩穩站在二樓，窗外的道路已被水蓋起。（17 字） | 30–80 |
| `scene_flood_signal` | world | scene_flood_signal（beats.5.normal） [{"at":6,"after":{"beat":"scene_flood_call","turns":1}}] | `wait_flood_location_1`、`hazard_flood_call_act_myth`、`hazard_flood_call_act_risk`、`principle_flood_call_act_ok` | 二樓有一扇可向外示意的窗，樓梯下傳來流水聲。（20 字）<br>我從乾燥處看見外面的救援動線，樓下仍是積水。（20 字） | 30–80 |
| `scene_flood_recovery` | world | scene_flood_recovery（beats.6.normal） [{"at":7,"after":{"beat":"scene_flood_signal","turns":1}}] | `hazard_flood_signal_act_myth`、`hazard_flood_signal_act_risk`、`principle_flood_signal_act_ok`、`wait_flood_location_1`、`wait_flood_location_2` | 外面的人對上位置，上樓接手。後來水慢慢退了，一樓牆上留著濕濕的水線。（30 字）<br>救援人員從可通行的一側上來，先把我們帶離。水退後，插座旁還有一圈泥痕。（31 字） | 30–80 |
| `option_flood_recovery_myth` | action | flood_recovery → flood_recovery_myth（decisions.7.options.1） [{"when":{"clock":{"eq":7}}}] | — | 我看到插座外乾了，但設備仍未確認安全。（17 字）<br>試電沒有證明設備能長時間安全使用，專業檢查延後。（22 字） | 10–35 |
| `peer_flood_1` | consequence | peer_ramp_omission（consequences.0.tiers.0.result） [{"when":{"all":[{"clock":{"gte":3}},{"clock":{"lte":4}},{"fact":"basementResolved","eq":false}]}},{"fromCount":1}] | `scene_flood_road`、`flood_basement_partial`、`hazard_flood_basement_act_myth`、`delay_tier_2`、`delay_tier_1`、`delay_tier_3` | 阿哲從坡道口往前探，急水在他的鞋邊轉了一圈。他還想再看一眼。（27 字）<br>我聽見阿哲喊車就在下面，坡道口的水已拍到他鞋尖。（22 字） | 30–80 |
| `peer_flood_2` | consequence | peer_ramp_omission（consequences.0.tiers.1.result） [{"when":{"all":[{"clock":{"gte":3}},{"clock":{"lte":4}},{"fact":"basementResolved","eq":false}]}},{"fromCount":2}] | `scene_flood_vertical`、`delay_tier_3`、`hazard_flood_road_act_myth`、`principle_flood_road_act_ok`、`delay_tier_2`、`delay_tier_1` | 阿哲回來時鞋子在濕階一滑，手肘碰上牆。他終於肯沿乾側撤。（25 字）<br>我聽見阿哲撞到牆。他按著擦撞的手肘，退回乾側踏階。（22 字） | 30–80 |
| `delay_tier_1` | consequence | escalating_delay（consequences.1.tiers.0.result） [{"when":{"all":[{"clock":{"lte":5}},{"compare":{"left":{"ref":"exposure.delay"},"op":"gt","right":{"ref":"counter.escalating_delay"}}}]}},{"fromCount":1}] | `scene_flood_vertical`、`hazard_flood_road_act_myth`、`peer_flood_2`、`scene_flood_basement`、`scene_flood_call`、`scene_flood_wet_panel` | 我又聽到門縫咕嘟一聲，混水往屋內推進。（17 字）<br>屋外的泥味變濃，水開始沒過門口的低處。（17 字） | 30–80 |
| `delay_tier_2` | consequence | escalating_delay（consequences.1.tiers.1.result） [{"when":{"all":[{"clock":{"lte":5}},{"compare":{"left":{"ref":"exposure.delay"},"op":"gt","right":{"ref":"counter.escalating_delay"}}}]}},{"fromCount":2}] | `scene_flood_call`、`scene_flood_vertical`、`peer_flood_2`、`hazard_flood_road_act_myth`、`option_flood_vertical_myth`、`option_flood_vertical_risk` | 水拍上第一階，玄關的乾處剩下窄窄一截。（17 字）<br>門邊光線在混水裡晃，接近入口的空間又縮小。（19 字） | 30–80 |
| `delay_tier_3` | consequence | escalating_delay（consequences.1.tiers.2.result） [{"when":{"all":[{"clock":{"lte":5}},{"compare":{"left":{"ref":"exposure.delay"},"op":"gt","right":{"ref":"counter.escalating_delay"}}}]}},{"fromCount":3}] | `scene_flood_call`、`option_flood_vertical_myth`、`option_flood_vertical_risk`、`scene_flood_vertical`、`peer_flood_2`、`option_flood_vertical_ok` | 積水蓋掉低處的門檻，出口的地面已看不清。（18 字）<br>越過門檻的水把鞋印沖淡，低處的回程找不到了。（20 字） | 30–80 |
| `wait_flood_location_1` | consequence | missed_location_signal（consequences.2.tiers.0.result） [{"when":{"any":[{"all":[{"clock":{"eq":6}},{"fact":"called","eq":false}]},{"all":[{"clock":{"eq":7}},{"fact":"roofSignal","eq":false}]}]}},{"fromCount":1}] | `scene_flood_recovery`、`scene_flood_signal`、`hazard_flood_call_act_myth`、`hazard_flood_call_act_risk`、`hazard_flood_signal_act_myth`、`hazard_flood_signal_act_risk` | 外頭的燈光掃到隔壁。我聽見有人在重新問位置。（20 字）<br>樓外的喊聲往另一排住家移動，接應還得重新找位置。（22 字） | 30–80 |
| `wait_flood_location_2` | consequence | missed_location_signal（consequences.2.tiers.1.result） [{"when":{"any":[{"all":[{"clock":{"eq":6}},{"fact":"called","eq":false}]},{"all":[{"clock":{"eq":7}},{"fact":"roofSignal","eq":false}]}]}},{"fromCount":2}] | `scene_flood_recovery`、`hazard_flood_signal_act_myth`、`hazard_flood_signal_act_risk` | 接應人員又折回來核對門牌。樓下的水聲沒停，我們在高處多等了一輪。（29 字）<br>另一趟腳步聲停在隔壁，定位又花了一段時間。阿哲縮著肩等回應。（27 字） | 30–80 |
| `end_flood_wet_panel_act_risk_ending` | ending | flood_wet_panel_act_risk_ending（endings.0） [{"phase":"fatal"}] | `flood_wet_panel_act_risk_d2_risk`、`flood_wet_panel_act_risk_d2_myth`、`flood_wet_panel_act_risk_d2_ok` | 到高處的撤離中斷，需外部救援。（13 字）<br>我已無法自行繼續移動。（10 字） | 30–80 |
| `end_flood_basement_act_risk_ending` | ending | flood_basement_act_risk_ending（endings.1） [{"phase":"fatal"}] | `flood_basement_act_risk_d2_risk`、`flood_basement_act_risk_d2_myth`、`flood_basement_act_risk_d2_ok` | 我找不到能安全返回的路，撤離停在車庫。（17 字）<br>地面出口被水擋住，我不能自行上樓。（15 字） | 30–80 |
| `end_flood_road_act_risk_ending` | ending | flood_road_act_risk_ending（endings.2） [{"phase":"fatal"}] | `flood_road_act_risk_d2_risk`、`flood_road_act_risk_d2_myth`、`flood_road_act_risk_d2_ok` | 車在混水裡停住，車燈照不出路面。水推得車身偏離原本的車道，回路不見了。（31 字）<br>我困在車裡，水流把車推離原位。車窗外只剩泥水，原路已辨不出來。（27 字） | 30–80 |
| `end_safe` | ending | safe（endings.3） [{"when":{"all":[{"clock":{"gte":8}},{"compare":{"left":{"ref":"exposure.delay"},"op":"eq","right":0}},{"fact":"recoveryMistake","eq":false}]},"phase":"afterBeats"}] | `principle_flood_recovery_act_ok` | 救援確認二樓位置，帶我和阿哲從乾側接應。退水後，屋裡仍先維持斷電。（29 字）<br>我們在高處讓救援人員找到。濕泥留在屋內，電氣設備原樣等人檢查。（28 字） | 30–80 |
| `end_recovery_check_delay` | ending | recovery_check_delay（endings.4） [{"when":{"all":[{"clock":{"gte":8}},{"compare":{"left":{"ref":"exposure.delay"},"op":"eq","right":0}},{"fact":"recoveryMistake","eq":true}]},"phase":"afterBeats"}] | `hazard_flood_recovery_act_myth`、`hazard_flood_recovery_act_risk` | 我和阿哲已被接出，但復電前還得再查用電設備。水線仍印在牆上。（27 字）<br>安全撤離已完成。用電檢查比原先多了一道，潮氣還留在牆邊。（25 字） | 30–80 |
| `end_delayed` | ending | delayed（endings.5） [{"when":{"clock":{"gte":8}},"phase":"afterBeats"}] | `hazard_flood_recovery_act_myth`、`hazard_flood_recovery_act_risk`、`principle_flood_recovery_act_ok` | 救援隊多花一趟時間才把我和阿哲帶到安全處。退水後，牆上的泥痕還在。（30 字）<br>接應比預期晚。一樓留下濕痕，我和阿哲等專業人員接手後續處理。（27 字） | 30–80 |
| `flood_wet_panel_act_risk_assisted` | ending | flood_wet_panel_act_risk_assisted（endings.6） [{"phase":"downhill"}] | `flood_wet_panel_act_risk_d2_ok`、`flood_wet_panel_act_risk_d2_myth` | 阿哲和鄰居都留在乾側，沒有人再碰電箱或積水，專業救援已接到通報。（29 字）<br>一樓濕區維持淨空，我持續回應意識狀況，等待斷電與安全接近確認。（28 字） | 30–80 |
| `flood_basement_act_risk_assisted` | ending | flood_basement_act_risk_assisted（endings.7） [{"phase":"downhill"}] | `flood_basement_act_risk_d2_ok`、`flood_basement_act_risk_d2_myth` | 我和阿哲不再移車，留在一起遠離進水處，地下車庫受困位置已完成通報。（30 字）<br>兩人依救援指示保持原位，持續回報水勢，沒有再穿越看不清深度的積水。（30 字） | 30–80 |
| `flood_road_act_risk_assisted` | ending | flood_road_act_risk_assisted（endings.8） [{"phase":"downhill"}] | `flood_road_act_risk_d2_ok`、`flood_road_act_risk_d2_myth` | 車輛不再嘗試前進，受困位置與水勢已回報，我和阿哲依接線員指示等待。（30 字）<br>我保留通訊並持續說明車身與水位變化，不再跟隨其他車穿越未知積水。（30 字） | 30–80 |
| `look_flood_power` | world | presentation.look.0（presentation.look.0） [{"when":{"clock":{"eq":0}}}]<br>presentation.look.8（presentation.look.8） | — | 天色已暗，門外水光映在乾燥的玄關。我摸過手，總開關一帶也沒有濕。（28 字）<br>我站在乾地上。門外是混水，但入口到總開關的室內通路仍乾燥。（26 字） | 30–80 |
| `look_flood_road` | world | presentation.look.3（presentation.look.3） [{"when":{"clock":{"eq":3}}}] | — | 從樓梯轉角看出去，雨水已遮住道路邊緣。（17 字）<br>巷口的車燈照在水上，路面深處看不清楚。（17 字） | 30–80 |
| `look_flood_signal` | world | presentation.look.6（presentation.look.6） [{"when":{"clock":{"eq":6}}}] | — | 我站在可退離的窗內，看得到外頭搜尋的燈光；樓梯下方仍有水聲。（27 字）<br>手電筒的亮光掃過二樓外牆，我不用跨出窗就能看見。（22 字） | 30–80 |
| `look_flood_recovery` | world | presentation.look.7（presentation.look.7） [{"when":{"clock":{"eq":7}}}] | — | 水線降了一些，電器旁仍留下潮濕痕跡。（16 字）<br>屋內看得見退水痕，插座與電器仍需確認。（17 字） | 30–80 |
| `companion_observation` | npc | presentation.askCompanion.0（presentation.askCompanion.0） [{"when":{"has":{"set":"seenBeats","id":"scene_flood_basement"}}}] | — | 阿哲指向樓上：「那一階還沒濕，樓梯能走。」（16 字）<br>我聽見阿哲提醒：「樓梯往上的幾階還是乾的。」（18 字） | 10–80 |
| `ask_flood_power` | npc | presentation.askCompanion.1（presentation.askCompanion.1） [{"when":{"clock":{"eq":0}}}]<br>presentation.askCompanion.9（presentation.askCompanion.9） | — | 阿哲說：「門外的水在往上升。」（11 字）<br>阿哲看著玄關，說外面的水聲愈來愈近。（16 字） | 10–80 |
| `ask_flood_wet_panel` | npc | presentation.askCompanion.2（presentation.askCompanion.2） [{"when":{"clock":{"eq":1}}}] | — | 阿哲說：「水碰到電箱前了，那堵牆另一邊還乾。」（18 字）<br>阿哲的聲音發緊，指給我看另一側還看得清楚的踏階。（22 字） | 10–80 |
| `ask_flood_basement` | npc | presentation.askCompanion.3（presentation.askCompanion.3） [{"when":{"clock":{"eq":2}}}] | — | 阿哲的聲音繃緊了：「那台車要是淹掉怎麼辦？我下去看一眼。」（24 字）<br>阿哲緊抓著鑰匙：「現在不移，等一下會不會出不去？」（20 字） | 10–80 |
| `ask_flood_road` | npc | presentation.askCompanion.4（presentation.askCompanion.4） [{"when":{"clock":{"eq":3}}}] | — | 阿哲望向巷口：「我連路面都看不到了，別的車知道多深嗎？」（23 字）<br>阿哲看著幾道煞車燈的倒影，問我還有什麼路可選。（21 字） | 10–80 |
| `ask_flood_vertical` | npc | presentation.askCompanion.5（presentation.askCompanion.5） [{"when":{"clock":{"eq":4}}}] | — | 阿哲看著水線，低聲問現在往哪一層才有乾地。（19 字）<br>阿哲把鑰匙收好，抬頭找還能走的階梯。（16 字） | 10–80 |
| `ask_flood_call` | npc | presentation.askCompanion.6（presentation.askCompanion.6） [{"when":{"clock":{"eq":5}}}] | — | 阿哲問：「門牌和二樓都要講嗎？我們兩個都在這裡。」（20 字）<br>阿哲靠近一點，說他記得門牌，等我撥通。（16 字） | 10–80 |
| `ask_flood_signal` | npc | presentation.askCompanion.7（presentation.askCompanion.7） [{"when":{"clock":{"eq":6}}}] | — | 阿哲側耳聽樓外的喊聲，問我他們是不是在找這一戶。（22 字）<br>阿哲往窗外看了看：「那束光是不是又往我們這邊掃了？」（22 字） | 10–80 |
| `ask_flood_recovery` | npc | presentation.askCompanion.8（presentation.askCompanion.8） [{"when":{"clock":{"eq":7}}}] | — | 阿哲摸著潮濕的門框，問：「牆面乾得慢，插座裡面會一樣嗎？」（23 字）<br>阿哲低頭看水線，問我們要找誰檢查泡過水的設備。（21 字） | 10–80 |
| `idle` | world | presentation.idle.0（presentation.idle.0） | — | 我聽到雨滴敲在鐵窗上。（10 字）<br>屋外的雨聲蓋過了平常的車聲。（13 字） | 30–80 |

## 正式 lint 尚待處理

- flood_basement_partial #2｜action 36 字，範圍 10–35。
- hazard_flood_power_act_myth #1｜consequence 20 字，範圍 30–80。
- hazard_flood_power_act_myth #2｜consequence 12 字，範圍 30–80。
- hazard_flood_power_act_risk #1｜consequence 18 字，範圍 30–80。
- hazard_flood_power_act_risk #2｜consequence 12 字，範圍 30–80。
- hazard_flood_wet_panel_act_myth #1｜consequence 19 字，範圍 30–80。
- hazard_flood_wet_panel_act_myth #2｜consequence 18 字，範圍 30–80。
- hazard_flood_wet_panel_act_risk #1｜consequence 18 字，範圍 30–80。
- hazard_flood_wet_panel_act_risk #2｜consequence 18 字，範圍 30–80。
- hazard_flood_basement_act_myth #1｜consequence 24 字，範圍 30–80。
- hazard_flood_basement_act_myth #2｜consequence 27 字，範圍 30–80。
- hazard_flood_basement_act_risk #1｜consequence 19 字，範圍 30–80。
- hazard_flood_basement_act_risk #2｜consequence 16 字，範圍 30–80。
- hazard_flood_road_act_myth #1｜consequence 28 字，範圍 30–80。
- hazard_flood_road_act_myth #2｜consequence 28 字，範圍 30–80。
- hazard_flood_road_act_risk #1｜consequence 13 字，範圍 30–80。
- hazard_flood_road_act_risk #2｜consequence 14 字，範圍 30–80。
- hazard_flood_call_act_myth #1｜consequence 18 字，範圍 30–80。
- hazard_flood_call_act_myth #2｜consequence 17 字，範圍 30–80。
- hazard_flood_call_act_risk #1｜consequence 16 字，範圍 30–80。
- hazard_flood_call_act_risk #2｜consequence 21 字，範圍 30–80。
- hazard_flood_signal_act_myth #1｜consequence 12 字，範圍 30–80。
- hazard_flood_signal_act_myth #2｜consequence 14 字，範圍 30–80。
- hazard_flood_signal_act_risk #1｜consequence 16 字，範圍 30–80。
- hazard_flood_signal_act_risk #2｜consequence 18 字，範圍 30–80。
- hazard_flood_recovery_act_myth #1｜consequence 13 字，範圍 30–80。
- hazard_flood_recovery_act_myth #2｜consequence 19 字，範圍 30–80。
- hazard_flood_recovery_act_risk #1｜consequence 29 字，範圍 30–80。
- wet_panel_after_cut #1｜consequence 22 字，範圍 30–80。
- wet_panel_after_cut #2｜consequence 19 字，範圍 30–80。
- option_flood_vertical_myth #1｜consequence 29 字，範圍 30–80。
- option_flood_vertical_myth #2｜consequence 29 字，範圍 30–80。
- option_flood_vertical_risk #1｜consequence 28 字，範圍 30–80。
- option_flood_vertical_risk #2｜consequence 28 字，範圍 30–80。
- flood_wet_panel_act_risk_d1_myth #1｜consequence 17 字，範圍 30–80。
- flood_wet_panel_act_risk_d1_risk #1｜consequence 16 字，範圍 30–80。
- flood_wet_panel_act_risk_d2_myth #1｜consequence 14 字，範圍 30–80。
- flood_wet_panel_act_risk_d2_risk #1｜consequence 14 字，範圍 30–80。
- flood_basement_act_risk_d1_myth #1｜consequence 15 字，範圍 30–80。
- flood_basement_act_risk_d1_risk #1｜consequence 14 字，範圍 30–80。
- flood_basement_act_risk_d2_myth #1｜consequence 14 字，範圍 30–80。
- flood_basement_act_risk_d2_risk #1｜consequence 13 字，範圍 30–80。
- flood_road_act_risk_d1_myth #1｜consequence 16 字，範圍 30–80。
- flood_road_act_risk_d1_risk #1｜consequence 13 字，範圍 30–80。
- flood_road_act_risk_d2_myth #1｜consequence 16 字，範圍 30–80。
- flood_road_act_risk_d2_risk #1｜consequence 15 字，範圍 30–80。
- scene_flood_wet_panel #1｜world 18 字，範圍 30–80。
- scene_flood_wet_panel #2｜world 19 字，範圍 30–80。
- scene_flood_panel_off #2｜world 29 字，範圍 30–80。
- scene_flood_basement #1｜world 15 字，範圍 30–80。
- scene_flood_basement #2｜world 18 字，範圍 30–80。
- scene_flood_road #1｜world 29 字，範圍 30–80。
- scene_flood_road #2｜world 25 字，範圍 30–80。
- scene_flood_vertical #1｜world 26 字，範圍 30–80。
- scene_flood_call #1｜world 10 字，範圍 30–80。
- scene_flood_call #2｜world 17 字，範圍 30–80。
- scene_flood_signal #1｜world 20 字，範圍 30–80。
- scene_flood_signal #2｜world 20 字，範圍 30–80。
- peer_flood_1 #1｜consequence 27 字，範圍 30–80。
- peer_flood_1 #2｜consequence 22 字，範圍 30–80。
- peer_flood_2 #1｜consequence 25 字，範圍 30–80。
- peer_flood_2 #2｜consequence 22 字，範圍 30–80。
- delay_tier_1 #1｜consequence 17 字，範圍 30–80。
- delay_tier_1 #2｜consequence 17 字，範圍 30–80。
- delay_tier_2 #1｜consequence 17 字，範圍 30–80。
- delay_tier_2 #2｜consequence 19 字，範圍 30–80。
- delay_tier_3 #1｜consequence 18 字，範圍 30–80。
- delay_tier_3 #2｜consequence 20 字，範圍 30–80。
- wait_flood_location_1 #1｜consequence 20 字，範圍 30–80。
- wait_flood_location_1 #2｜consequence 22 字，範圍 30–80。
- wait_flood_location_2 #1｜consequence 29 字，範圍 30–80。
- wait_flood_location_2 #2｜consequence 27 字，範圍 30–80。
- end_flood_wet_panel_act_risk_ending #1｜ending 13 字，範圍 30–80。
- end_flood_wet_panel_act_risk_ending #2｜ending 10 字，範圍 30–80。
- end_flood_basement_act_risk_ending #1｜ending 17 字，範圍 30–80。
- end_flood_basement_act_risk_ending #2｜ending 15 字，範圍 30–80。
- end_flood_road_act_risk_ending #2｜ending 27 字，範圍 30–80。
- end_safe #1｜ending 29 字，範圍 30–80。
- end_safe #2｜ending 28 字，範圍 30–80。
- end_recovery_check_delay #1｜ending 27 字，範圍 30–80。
- end_recovery_check_delay #2｜ending 25 字，範圍 30–80。
- end_delayed #2｜ending 27 字，範圍 30–80。
- flood_wet_panel_act_risk_assisted #1｜ending 29 字，範圍 30–80。
- flood_wet_panel_act_risk_assisted #2｜ending 28 字，範圍 30–80。
- look_flood_power #1｜world 28 字，範圍 30–80。
- look_flood_power #2｜world 26 字，範圍 30–80。
- look_flood_road #1｜world 17 字，範圍 30–80。
- look_flood_road #2｜world 17 字，範圍 30–80。
- look_flood_signal #1｜world 27 字，範圍 30–80。
- look_flood_signal #2｜world 22 字，範圍 30–80。
- look_flood_recovery #1｜world 16 字，範圍 30–80。
- look_flood_recovery #2｜world 17 字，範圍 30–80。
- idle #1｜world 10 字，範圍 30–80。
- idle #2｜world 13 字，範圍 30–80。
