# 宿舍火災旁白工作表

**草稿，待人工審查。** 保留核心句，供 Claude 手寫。每列是一個正式 key，改寫時維持結算資料與引用關係。

觸發欄列出資料節點與條件所在路徑。同回合欄前 6 名依狀態圖中共同結算的次數排序，次數並非真人資料。開場、觀察和單獨問同伴通常獨立顯示。字數不計空白與標點。

| key | 角色 | 何時觸發 | 同回合常出現 | 目前內容 | 目標字數 |
| --- | --- | --- | --- | --- | --- |
| `opening` | opening | initial（initial） | — | 晚上十一點，我和同校的室友小岑都還在宿舍 A 棟五樓 503 室。我剛放下手邊的東西，走廊上的警報就一聲接一聲響起，焦味從半開的門縫飄進來。門外的走道很快變得灰暗，原本看得清的牆角只剩一片影子。小岑站在門邊，手還靠著門把，轉過臉來看我。（104 字）<br>深夜，我在 A 棟五樓的 503 宿舍房裡和室友小岑說話。走廊的警報猛然響起，聲音隔著半開的門板傳進來，尖得讓我一時聽不清她在說什麼。門外灰煙把走廊的燈光遮得模糊，空氣裡多了一股嗆鼻的焦味。小岑還站在房門旁，視線一直往外，手停在門把附近。（105 字） | 100–160 |
| `principle_barrier` | action | barrier（catalog.principles.0.normal） [{"when":{"fact":"firefightersHere","eq":false}}] | `gap_first`、`seep`、`arrival`、`principle_wait_inside`、`principle_seal_gap`、`seep_mild` | 我把房門關緊。（6 字）<br>房門在我面前喀一聲闔上。（11 字） | 10–35 |
| `principle_stop_roommate` | action | stop_roommate（catalog.principles.1.normal） [{"when":{"fact":"firefightersHere","eq":false}}] | `principle_reassure`、`smoke_in`、`npc_fear`、`principle_barrier` | 小岑把手從門把收回來。（10 字）<br>小岑停下開門的動作。（9 字） | 10–35 |
| `principle_reassure` | action | reassure（catalog.principles.2.normal） [{"when":{"fact":"npcVoiced","eq":true}}] | `principle_stop_roommate`、`smoke_in` | 小岑點頭，站回我旁邊。（9 字）<br>小岑聽我說完，把手移開。（10 字） | 10–35 |
| `principle_seal_gap` | action | seal_gap（catalog.principles.3.normal） [{"when":{"fact":"doorClosed","eq":true}}] | `seep_mild`、`principle_barrier`、`smoke_moderate`、`smoke_severe` | 我把手邊的濕布壓在門縫。（11 字）<br>布條被我壓進了門底的縫隙。（12 字） | 10–35 |
| `principle_dial` | action | dial（catalog.principles.4.normal） | — | 接線員接起電話。（7 字）<br>手機傳來接線的聲音。（9 字） | 10–35 |
| `principle_address` | action | address（catalog.principles.5.normal） [{"when":{"fact":"called","eq":true}}] | `channel_call_119`、`principle_headcount`、`smoke_in`、`principle_condition`、`principle_room`、`gap_first` | 報出地址與棟別。（7 字） | 10–35 |
| `principle_room` | action | room（catalog.principles.6.normal） [{"when":{"fact":"called","eq":true}}] | `channel_call_119`、`principle_keep_contact`、`smoke_in`、`gap_worse`、`smoke_severe`、`principle_address` | 報出樓層與房號。（7 字） | 10–35 |
| `principle_headcount` | action | headcount（catalog.principles.7.normal） [{"when":{"fact":"called","eq":true}}] | `channel_call_119`、`principle_address`、`smoke_in`、`principle_condition`、`principle_room`、`gap_first` | 報出受困人數。（6 字） | 10–35 |
| `principle_condition` | action | condition（catalog.principles.8.normal） [{"when":{"fact":"called","eq":true}}] | `channel_call_119`、`principle_address`、`principle_headcount`、`principle_room`、`smoke_in`、`gap_first` | 報出現場煙況。（6 字） | 10–35 |
| `principle_check_window` | action | check_window（catalog.principles.9.normal） [{"when":{"fact":"firefightersHere","eq":false}}] | `battery`、`smoke_in`、`principle_signal`、`smoke_severe`、`smoke_moderate`、`gap_worse` | 我從室內看見窗外沒有煙。（11 字）<br>隔著玻璃，我看清窗外沒有煙。（12 字） | 10–35 |
| `principle_signal` | action | signal（catalog.principles.10.normal） [{"when":{"fact":"windowChecked","eq":true}}] | `battery`、`principle_check_window`、`smoke_in`、`gap_worse`、`smoke_severe`、`smoke_moderate` | 我留在窗內揮衣呼救。（9 字）<br>我在窗內舉起衣物示意。（10 字） | 10–35 |
| `principle_keep_contact` | action | keep_contact（catalog.principles.11.normal） [{"when":{"fact":"called","eq":true}}] | `channel_call_119`、`principle_room`、`smoke_in`、`gap_worse`、`smoke_severe` | 我保持和接線員聯絡。（9 字）<br>電話保持接通。（6 字） | 10–35 |
| `principle_wait_inside` | action | wait_inside（catalog.principles.12.normal） | `arrival`、`gap_worse`、`smoke_in`、`no_reply`、`no_reply_again`、`end_forced_rescue` | 我留在房內。（5 字）<br>我在房內等消息。（7 字） | 10–35 |
| `principle_save_power` | action | save_power（catalog.principles.13.normal） | `option_phone_only`、`principle_wait_inside`、`smoke_in`、`gap_worse`、`smoke_severe` | 我把不使用的程式關掉。（10 字）<br>我把手機螢幕調暗。（8 字） | 10–35 |
| `principle_handoff` | action | handoff（catalog.principles.14.normal） [{"when":{"fact":"firefightersHere","eq":true}}] | `end_handoff_delayed`、`end_handoff_safe` | 我回應消防員，說明房裡有兩個人。（14 字）<br>我朝門外回報房號和受困人數。（13 字） | 10–35 |
| `elevator_d1_ok` | action | elevator_d1_ok（catalog.principles.15.normal）<br>elevator_d1 → elevator_d1_ok（decisions.8.options.0） | — | 我按鈕求救、報樓層，再說明外面有煙。（15 字） | 10–35 |
| `elevator_d2_ok` | action | elevator_d2_ok（catalog.principles.16.normal）<br>elevator_d2 → elevator_d2_ok（decisions.9.options.0） | `elevator_assisted`、`end_elevator_fatal` | 我留在轎廂，用對講回報兩人的狀況。（15 字） | 10–35 |
| `jump_d1_ok` | action | jump_d1_ok（catalog.principles.17.normal）<br>jump_d1 → jump_d1_ok（decisions.10.options.0） | — | 我保持原姿勢，用手機說出受傷的位置。（16 字） | 10–35 |
| `jump_d2_ok` | action | jump_d2_ok（catalog.principles.18.normal）<br>jump_d2 → jump_d2_ok（decisions.11.options.0） | `jump_assisted`、`end_jump_fatal` | 我留在平台上，用聲音回報所在方位。（15 字） | 10–35 |
| `climb_window_d1_ok` | action | climb_window_d1_ok（catalog.principles.19.normal）<br>climb_window_d1 → climb_window_d1_ok（decisions.12.options.0） | — | 我停在有支撐的位置，立刻喊人求助。（15 字） | 10–35 |
| `climb_window_d2_ok` | action | climb_window_d2_ok（catalog.principles.20.normal）<br>climb_window_d2 → climb_window_d2_ok（decisions.13.options.0） | `climb_window_assisted`、`end_jump_fatal` | 我維持姿勢，出聲說出手腳的狀況。（14 字） | 10–35 |
| `smoke_d1_ok` | action | smoke_d1_ok（catalog.principles.21.normal）<br>smoke_d1 → smoke_d1_ok（decisions.14.options.0） | — | 我停止摸索，用手機說出最後認得的位置。（17 字） | 10–35 |
| `smoke_d2_ok` | action | smoke_d2_ok（catalog.principles.22.normal）<br>smoke_d2 → smoke_d2_ok（decisions.15.options.0） | `smoke_assisted`、`end_jump_fatal` | 我留在原處，用手機回報能辨認的位置。（16 字） | 10–35 |
| `option_pack_rescuer` | consequence | pack_before_handoff（catalog.hazards.0.normal）<br>handoff → pack_rescuer（decisions.0.options.2） [{"when":{"fact":"firefightersHere","eq":true}}] | `no_reply_again`、`no_reply`、`end_forced_rescue`、`smoke_in`、`end_rescue_limit` | 我還在收東西。（6 字）<br>門外喊話時我還未答。（9 字） | 30–80 |
| `hazard_open` | consequence | open（catalog.hazards.1.normal） [{"when":{"fact":"firefightersHere","eq":false}}] | `smoke_in`、`smoke_severe`、`smoke_moderate`、`smoke_mild`、`npc_fear` | 房門一拉開，濃煙立刻灌進房間。（13 字）<br>門開了一道縫，濃煙衝了進來。（12 字） | 30–80 |
| `hazard_bathroom` | consequence | bathroom（catalog.hazards.2.normal） [{"when":{"fact":"firefightersHere","eq":false}}] | `arrival`、`gap_worse`、`smoke_in`、`smoke_severe`、`smoke_moderate`、`smoke_mild` | 我進浴室後失去對外示意的位置，煙仍從門縫滲入。（21 字）<br>浴室看不到窗外，煙沿門底進來，我的位置更難確認。（21 字） | 30–80 |
| `hazard_collect` | consequence | collect（catalog.hazards.3.normal） | — | 我忙著收拾東西，錯過當下的處理機會。（16 字）<br>我停下找物品，時間繼續過去。（12 字） | 30–80 |
| `collect_exposed` | consequence | collect（catalog.hazards.3.cases.0.result） [{"when":{"fact":"sealed","eq":false}}] | `smoke_in`、`smoke_moderate`、`gap_first`、`seep`、`smoke_mild`、`smoke_severe` | 我停下來找物品，還沒撥出電話。（13 字）<br>我低頭翻找房卡，一時沒能通報。（13 字） | 30–80 |
| `hazard_hot_handle` | consequence | hot_handle（catalog.hazards.4.normal） [{"when":{"fact":"firefightersHere","eq":false}}] | `smoke_in`、`gap_worse`、`smoke_moderate`、`smoke_mild`、`smoke_severe` | 我握到發燙的門把，掌心灼痛，立刻縮手。（16 字）<br>發燙的門把燙傷我的掌心，我一下子鬆開手。（18 字） | 30–80 |
| `hazard_elevator` | consequence | elevator（catalog.hazards.5.normal） | — | 電梯突然停住，門打不開。（10 字）<br>我困在停住的轎廂裡，開門鍵沒有反應。（16 字） | 30–80 |
| `hazard_jump` | consequence | jump（catalog.hazards.6.normal） | — | 我翻過窗台落到下方平台，無法繼續行動。（17 字）<br>我從窗台往下後跌落，無法回到房間。（15 字） | 30–80 |
| `hazard_climb_window` | consequence | climb_window（catalog.hazards.7.normal） | — | 我沿外牆滑落，不能回到房間。（12 字）<br>外牆沒有穩固落腳點，我滑落後無法返回。（17 字） | 30–80 |
| `hazard_smoke` | consequence | smoke（catalog.hazards.8.normal） | — | 我走進濃煙，找不到原來的房門。（13 字）<br>走廊能見度突然消失，我無法辨認回房的路。（18 字） | 30–80 |
| `elevator_d1_myth` | consequence | elevator_d1_myth（catalog.hazards.9.normal）<br>elevator_d1 → elevator_d1_myth（decisions.8.options.1） | — | 我收起手機，先等待外面主動聯絡。（14 字） | 30–80 |
| `elevator_d1_risk` | consequence | elevator_d1_risk（catalog.hazards.10.normal）<br>elevator_d1 → elevator_d1_risk（decisions.8.options.2） | — | 強行扳門增加受傷風險。（10 字） | 30–80 |
| `elevator_d2_myth` | consequence | elevator_d2_myth（catalog.hazards.11.normal）<br>elevator_d2 → elevator_d2_myth（decisions.9.options.1） | `end_elevator_fatal`、`elevator_assisted` | 我把手機收進口袋，等門外有人。（13 字） | 30–80 |
| `elevator_d2_risk` | consequence | elevator_d2_risk（catalog.hazards.12.normal）<br>elevator_d2 → elevator_d2_risk（decisions.9.options.2） | `end_elevator_fatal` | 自行扳門且中斷通訊，使救援更難。（14 字） | 30–80 |
| `jump_d1_myth` | consequence | jump_d1_myth（catalog.hazards.13.normal）<br>jump_d1 → jump_d1_myth（decisions.10.options.1） | — | 我拍打地面、高聲呼喊，再揮衣袖吸引路人。（17 字） | 30–80 |
| `jump_d1_risk` | consequence | jump_d1_risk（catalog.hazards.14.normal）<br>jump_d1 → jump_d1_risk（decisions.10.options.2） | — | 墜落後勉強移動，加重傷勢。（11 字） | 30–80 |
| `jump_d2_myth` | consequence | jump_d2_myth（catalog.hazards.15.normal）<br>jump_d2 → jump_d2_myth（decisions.11.options.1） | `end_jump_fatal`、`jump_assisted` | 我原地等樓下的人打電話來聯絡。（14 字） | 30–80 |
| `jump_d2_risk` | consequence | jump_d2_risk（catalog.hazards.16.normal）<br>jump_d2 → jump_d2_risk（decisions.11.options.2） | `end_jump_fatal` | 起身和挪動使原有傷勢加重。（12 字） | 30–80 |
| `climb_window_d1_myth` | consequence | climb_window_d1_myth（catalog.hazards.17.normal）<br>climb_window_d1 → climb_window_d1_myth（decisions.12.options.1） | — | 我伸手摸手機、打開螢幕，翻找宿舍電話。（16 字） | 30–80 |
| `climb_window_d1_risk` | consequence | climb_window_d1_risk（catalog.hazards.18.normal）<br>climb_window_d1 → climb_window_d1_risk（decisions.12.options.2） | — | 轉移重心使外側支撐更不穩。（12 字） | 30–80 |
| `climb_window_d2_myth` | consequence | climb_window_d2_myth（catalog.hazards.19.normal）<br>climb_window_d2 → climb_window_d2_myth（decisions.13.options.1） | `end_jump_fatal`、`climb_window_assisted` | 我喊小岑名字、揮手示意，再等她看過來。（16 字） | 30–80 |
| `climb_window_d2_risk` | consequence | climb_window_d2_risk（catalog.hazards.20.normal）<br>climb_window_d2 → climb_window_d2_risk（decisions.13.options.2） | `end_jump_fatal` | 再次攀爬，加重原有傷勢。（10 字） | 30–80 |
| `smoke_d1_myth` | consequence | smoke_d1_myth（catalog.hazards.21.normal）<br>smoke_d1 → smoke_d1_myth（decisions.14.options.1） | — | 我沿著聲音靠邊、停下喊小岑，再等她回應。（17 字） | 30–80 |
| `smoke_d1_risk` | consequence | smoke_d1_risk（catalog.hazards.22.normal）<br>smoke_d1 → smoke_d1_risk（decisions.14.options.2） | — | 繼續深入增加濃煙暴露。（10 字） | 30–80 |
| `smoke_d2_myth` | consequence | smoke_d2_myth（catalog.hazards.23.normal）<br>smoke_d2 → smoke_d2_myth（decisions.15.options.1） | `end_jump_fatal`、`smoke_assisted` | 我收起手機，把電留給外面來聯絡。（14 字） | 30–80 |
| `smoke_d2_risk` | consequence | smoke_d2_risk（catalog.hazards.24.normal）<br>smoke_d2 → smoke_d2_risk（decisions.15.options.2） | `end_jump_fatal` | 中斷聯絡且深入濃煙，增加暴露。（13 字） | 30–80 |
| `channel_call_119` | action | call_119（catalog.channels.0.normal） | `principle_keep_contact`、`principle_room`、`smoke_in`、`gap_worse`、`smoke_severe`、`principle_address` | 電話接通。（4 字）<br>我聽見接線員的聲音。（9 字） | 10–35 |
| `npc_fear` | npc | npc_fear（beats.0.normal） [{"at":1}] | `principle_barrier`、`hazard_open`、`principle_stop_roommate`、`smoke_in`、`smoke_mild` | 小岑低聲說她很擔心隔壁的人。（13 字）<br>小岑停在門邊，問其他人有沒有聽見警報。（17 字） | 10–80 |
| `smoke_in` | world | smoke_in（beats.1.normal） [{"at":1,"when":{"fact":"doorClosed","eq":false}}] | `no_reply`、`hazard_bathroom`、`arrival`、`option_pack_rescuer`、`principle_wait_inside`、`option_wait_rescuer` | 半開的門一直進煙。（8 字）<br>煙從門邊斷續飄進房間。（10 字） | 30–80 |
| `seep` | world | seep（beats.2.normal） [{"at":3,"when":{"fact":"doorClosed","eq":true}}] | `gap_first`、`principle_barrier`、`arrival`、`principle_wait_inside`、`option_stay_ready`、`principle_check_window` | 門底傳來一陣焦味。（8 字）<br>我聞到一點從門底飄過的味道。（13 字） | 30–80 |
| `seep_mild` | world | seep → seep_mild（beats.2.prevented.result） [{"at":3,"when":{"fact":"doorClosed","eq":true}},{"when":{"fact":"sealed","eq":true}}] | `principle_seal_gap`、`principle_barrier`、`smoke_moderate`、`smoke_severe` | 布條壓住了門縫，門底沒有新的煙團。（15 字）<br>我看見濕布仍塞在門底。（10 字） | 30–80 |
| `battery` | world | battery（beats.3.normal） [{"at":5}] | `principle_check_window`、`smoke_in`、`principle_signal`、`gap_worse`、`option_look_window`、`smoke_severe` | 手機顯示低電量。（7 字）<br>手機的電量警示亮起。（9 字） | 30–80 |
| `plan_arrival_1` | world | plan_arrival_1（beats.4.normal） [{"at":0,"when":{"all":[{"fact":"firefightersHere","eq":false},{"compare":{"left":{"ref":"facts.locatedAt"},"op":"ne","right":null}}]}}]<br>plan_arrival_2（beats.5.normal） [{"at":0,"when":{"all":[{"fact":"firefightersHere","eq":false},{"compare":{"left":{"ref":"clock"},"op":"gte","right":{"op":"add","args":[{"op":"coalesce","args":[{"ref":"facts.signalAt"},99]},3]}}}]}}]<br>plan_arrival_3（beats.6.normal） [{"at":0,"when":{"all":[{"fact":"firefightersHere","eq":false},{"all":[{"fact":"called","eq":true},{"clock":{"gte":9}}]}]}}]<br>plan_arrival_4（beats.7.normal） [{"at":0,"when":{"all":[{"fact":"firefightersHere","eq":false},{"clock":{"gte":11}}]}}] | — | 救援安排已更新。（7 字）<br>搜尋安排已有進展。（8 字） | 30–80 |
| `arrival` | world | arrival（beats.8.normal） [{"at":7,"when":{"all":[{"fact":"firefightersHere","eq":false},{"compare":{"left":{"ref":"clock"},"op":"gte","right":{"ref":"facts.arriveAt"}}}]}}] | `gap_worse`、`hazard_bathroom`、`option_stay_still`、`principle_wait_inside`、`option_stay_ready`、`smoke_in` | 消防員敲門喊：「房裡有人嗎？」（11 字）<br>門外傳來敲門聲，有人詢問這間房是否有人。（18 字） | 30–80 |
| `option_answer_rescuer` | action | handoff → answer_rescuer（decisions.0.options.0） [{"when":{"fact":"firefightersHere","eq":true}}] | — | 我答應了一聲。（6 字）<br>消防員聽見我的回應。（9 字） | 10–35 |
| `option_wait_rescuer` | action | handoff → wait_rescuer（decisions.0.options.1） [{"when":{"fact":"firefightersHere","eq":true}}] | `no_reply_again`、`no_reply`、`end_forced_rescue`、`end_rescue_limit`、`smoke_in` | 我沒有出聲。（5 字）<br>門外還沒聽到回應。（8 字） | 10–35 |
| `option_close_warn` | action | door → close_warn（decisions.1.options.0） [{"when":{"clock":{"eq":0}}}] | — | 我和小岑一起退離門邊。（10 字）<br>門關緊後，小岑停了下來。（10 字） | 10–35 |
| `option_peek` | action | door → peek（decisions.1.options.1） [{"when":{"clock":{"eq":0}}}] | — | 煙從門口進來。（6 字）<br>走廊的煙灌進房內。（8 字） | 10–35 |
| `option_elevator` | action | door → elevator（decisions.1.options.2） [{"when":{"clock":{"eq":0}}}] | — | 我進了電梯。（5 字）<br>電梯門在我面前關上。（9 字） | 10–35 |
| `option_close_only` | action | door → close_only（decisions.1.options.3） [{"when":{"clock":{"eq":0}}}] | — | 我先把門闔上。（6 字）<br>門關上了，小岑還在旁邊。（10 字） | 10–35 |
| `option_help_roommate` | action | roommate → help_roommate（decisions.2.options.0） [{"when":{"clock":{"eq":1}}}] | — | 小岑把手收回來，跟我核對位置。（13 字）<br>她退離門邊，和我一起看房號。（12 字） | 10–35 |
| `option_open_together` | action | roommate → open_together（decisions.2.options.1） [{"when":{"clock":{"eq":1}}}] | — | 煙湧向兩人。（5 字）<br>門縫變大，濃煙立刻往房內跑。（12 字） | 10–35 |
| `option_bathroom` | action | roommate → bathroom（decisions.2.options.2） [{"when":{"clock":{"eq":1}}}] | — | 我離開可以對外示意的窗邊。（12 字）<br>兩人移到了沒有對外窗的浴室。（13 字） | 10–35 |
| `option_warn_only` | action | roommate → warn_only（decisions.2.options.3） [{"when":{"clock":{"eq":1}}}] | — | 小岑沒有打開門。（7 字）<br>她把扶在門把上的手拿開。（11 字） | 10–35 |
| `option_full_call` | action | report → full_call（decisions.3.options.0） [{"when":{"clock":{"eq":2}}}] | — | 接線員核對了完整的位置與現況。（14 字）<br>我把地址、房號、人數和煙況都報了出去。（16 字） | 10–35 |
| `option_signal_only` | action | report → signal_only（decisions.3.options.1） [{"when":{"clock":{"eq":2}}}] | `principle_check_window`、`principle_signal`、`smoke_in`、`gap_first`、`seep`、`smoke_moderate` | 樓下可能看得到我，電話仍未接通。（14 字）<br>我有對外示意，接線員還未收到房號。（15 字） | 10–35 |
| `option_pack_first` | action | report → pack_first（decisions.3.options.2） [{"when":{"clock":{"eq":2}}}] | — | 我在桌上找房卡。（7 字）<br>手機留在旁邊，我先翻找物品。（12 字） | 10–35 |
| `option_partial_call` | action | report → partial_call（decisions.3.options.3） [{"when":{"clock":{"eq":2}}}] | — | 電話接通，但對方還沒有樓層房號。（14 字）<br>接線員記下地址及兩人受困，樓層房號仍待確認。（20 字） | 10–35 |
| `option_seal_gap` | action | seal → seal_gap（decisions.4.options.0） [{"when":{"clock":{"eq":3}}}] | — | 門底的縫被布塞好。（8 字）<br>我壓實門縫裡的布。（8 字） | 10–35 |
| `option_grab_handle` | action | seal → grab_handle（decisions.4.options.1） [{"when":{"clock":{"eq":3}}}] | — | 我的手立刻縮了回來。（9 字）<br>門把的高溫讓我放開手。（10 字） | 10–35 |
| `option_reopen` | action | seal → reopen（decisions.4.options.2） [{"when":{"clock":{"eq":3}}}] | — | 濃煙沿著門口灌入。（8 字）<br>我打開房門時煙更快進來了。（12 字） | 10–35 |
| `option_close_again` | action | seal → close_again（decisions.4.options.3） [{"when":{"clock":{"eq":3}}}] | `gap_first`、`gap_worse`、`seep`、`smoke_moderate`、`smoke_mild`、`smoke_severe` | 房門關緊了。（5 字）<br>我把門重新拉緊。（7 字） | 10–35 |
| `option_window_signal` | action | window → window_signal（decisions.5.options.0） [{"when":{"clock":{"eq":4}}}] | `battery`、`smoke_in`、`gap_worse`、`smoke_severe`、`smoke_moderate` | 我在窗內示意。（6 字）<br>樓下有人抬頭往這扇窗看。（11 字） | 10–35 |
| `option_climb_out` | action | window → climb_out（decisions.5.options.1） [{"when":{"clock":{"eq":4}}}] | — | 我從窗跨向外牆。（7 字）<br>我伸腳往窗外架子踩。（9 字） | 10–35 |
| `option_jump_out` | action | window → jump_out（decisions.5.options.2） [{"when":{"clock":{"eq":4}}}] | — | 我翻出了窗。（5 字）<br>我從窗台往下離開房間。（10 字） | 10–35 |
| `option_look_window` | action | window → look_window（decisions.5.options.3） [{"when":{"clock":{"eq":4}}}] | `battery`、`gap_worse`、`smoke_in`、`smoke_severe`、`smoke_moderate` | 我確認了窗外狀況。（8 字）<br>我靠近窗內，看清外面的情況。（12 字） | 10–35 |
| `option_keep_line` | action | contact → keep_line（decisions.6.options.0） [{"when":{"clock":{"eq":5}}}] | — | 接線員確認了五樓 503 室。（12 字）<br>通話保持接通，房號已被記下。（12 字） | 10–35 |
| `option_phone_only` | action | contact → phone_only（decisions.6.options.1） [{"when":{"clock":{"eq":5}}}] | `principle_save_power`、`smoke_in`、`gap_worse`、`smoke_severe` | 我先省下手機電量，救援方沒有收到新消息。（18 字）<br>手機亮度調低了，位置還沒更新。（13 字） | 10–35 |
| `option_bathroom_phone` | action | contact → bathroom_phone（decisions.6.options.2） [{"when":{"clock":{"eq":5}}}] | — | 我走進了看不到外面的浴室。（12 字）<br>我離開房間對外窗的旁邊。（11 字） | 10–35 |
| `option_keep_room` | action | contact → keep_room（decisions.6.options.3） [{"when":{"clock":{"eq":5}}}] | — | 我把手機留在手上。（8 字）<br>我留在房內，調暗手機。（9 字） | 10–35 |
| `option_stay_ready` | action | wait → stay_ready（decisions.7.options.0） | `gap_worse`、`arrival`、`gap_first`、`seep`、`smoke_severe` | 我留在房內等可以辨認的聲音。（13 字）<br>我安靜留在房內，留意門外的呼喊。（14 字） | 10–35 |
| `option_bathroom_wait` | action | wait → bathroom_wait（decisions.7.options.1） | — | 我移到沒有對外窗的位置。（11 字）<br>我暫時失去對外示意的窗戶。（12 字） | 10–35 |
| `option_walk_smoke` | action | wait → walk_smoke（decisions.7.options.2） | — | 我踏進走廊。（5 字）<br>濃煙擋住了我的去路。（9 字） | 10–35 |
| `option_stay_still` | action | wait → stay_still（decisions.7.options.3） | `arrival`、`gap_worse`、`smoke_in`、`smoke_severe` | 我站在房內等候。（7 字）<br>我沒有往濃煙裡走。（8 字） | 10–35 |
| `gap_first` | consequence | unsealed_gap（consequences.0.tiers.0.result） [{"when":{"all":[{"clock":{"gte":3}},{"fact":"doorClosed","eq":true},{"fact":"sealed","eq":false},{"fact":"firefightersHere","eq":false}]}},{"fromCount":1}] | `seep`、`principle_barrier`、`arrival`、`principle_wait_inside`、`option_stay_ready`、`principle_check_window` | 煙從門底貼著地面進來。（10 字）<br>門縫還沒有壓實，我聞到新一陣焦味。（15 字） | 30–80 |
| `gap_worse` | consequence | unsealed_gap（consequences.0.tiers.1.result） [{"when":{"all":[{"clock":{"gte":3}},{"fact":"doorClosed","eq":true},{"fact":"sealed","eq":false},{"fact":"firefightersHere","eq":false}]}},{"fromCount":2}] | `arrival`、`hazard_bathroom`、`option_stay_ready`、`option_stay_still`、`principle_wait_inside`、`principle_save_power` | 煙不再只是薄薄一縷，我開始咳。（13 字）<br>門底的煙更濃了，我的喉嚨開始刺。（14 字） | 30–80 |
| `npc_opened` | consequence | npc_opened_closed_door（consequences.1.tiers.0.result） [{"when":{"all":[{"fact":"doorClosed","eq":true},{"fact":"npcStopped","eq":false}]}},{"fromCount":1}] | `hazard_bathroom`、`smoke_in`、`smoke_mild` | 小岑把門拉開，煙一下灌入，她劇烈咳嗽。（16 字）<br>小岑沒有收到阻止，她拉開門，吸到煙後退了一步。（20 字） | 30–80 |
| `smoke_mild` | consequence | smoke_mild（consequences.2.tiers.0.result） [{"when":{"all":[{"fact":"smokeMild","eq":false},{"compare":{"left":{"ref":"exposure.smoke"},"op":"gte","right":2}}]}},{"fromCount":1}] | `hazard_bathroom`、`arrival`、`gap_worse`、`smoke_in`、`hazard_open`、`gap_first` | 我的眼睛刺痛，喉嚨也開始發乾。（13 字）<br>濃煙暴露累積：眼與喉嚨受濃煙刺激。（15 字） | 30–80 |
| `smoke_moderate` | consequence | smoke_moderate（consequences.3.tiers.0.result） [{"when":{"all":[{"fact":"smokeModerate","eq":false},{"compare":{"left":{"ref":"exposure.smoke"},"op":"gte","right":4}}]}},{"fromCount":1}] | `hazard_bathroom`、`smoke_in`、`arrival`、`battery`、`gap_worse`、`principle_check_window` | 我咳個不停，說話得停下喘氣。（12 字）<br>持續咳嗽。（4 字） | 30–80 |
| `smoke_severe` | consequence | smoke_severe（consequences.4.tiers.0.result） [{"when":{"all":[{"fact":"smokeSevere","eq":false},{"compare":{"left":{"ref":"exposure.smoke"},"op":"gte","right":6}}]}},{"fromCount":1}] | `hazard_bathroom`、`smoke_in`、`gap_worse`、`arrival`、`principle_wait_inside`、`principle_save_power` | 我呼吸變得吃力，已說不出完整的句子。（16 字）<br>呼吸困難。（4 字） | 30–80 |
| `no_reply` | consequence | no_rescuer_reply（consequences.5.tiers.0.result） [{"when":{"all":[{"fact":"firefightersHere","eq":true},{"fact":"handedOff","eq":false}]}},{"fromCount":1}] | `option_pack_rescuer`、`option_wait_rescuer`、`smoke_in`、`principle_wait_inside` | 門外沒有聽到回應，消防員又喊了一次。（16 字）<br>消防員在門外多問了一次房內是否有人。（17 字） | 30–80 |
| `no_reply_again` | consequence | no_rescuer_reply（consequences.5.tiers.1.result） [{"when":{"all":[{"fact":"firefightersHere","eq":true},{"fact":"handedOff","eq":false}]}},{"fromCount":2}] | `end_forced_rescue`、`option_pack_rescuer`、`option_wait_rescuer`、`end_rescue_limit`、`principle_wait_inside`、`smoke_in` | 消防員等不到回音，得逐一確認房間。（15 字）<br>門口一直沒收到答覆，消防員開始逐間確認。（18 字） | 30–80 |
| `locate_room` | world | locate_room（phaseRules.0.result） [{"when":{"all":[{"fact":"called","eq":true},{"fact":"room","eq":true},{"fact":"locatedAt","eq":null}]},"phase":"afterActions"}] | — | 房號已超過口頭確認階段。（11 字）<br>消防員搜尋範圍縮小了。（10 字） | 30–80 |
| `end_elevator_fatal` | ending | elevator_fatal（endings.0） [{"phase":"fatal"}] | `elevator_d2_risk`、`elevator_d2_myth`、`elevator_d2_ok` | 救難人員須先確認樓內通行狀況，救援還需要時間。（21 字）<br>我只能在轎廂裡等救援人員處理樓內狀況。（18 字） | 30–80 |
| `end_jump_fatal` | ending | jump_fatal（endings.1） [{"phase":"fatal"}]<br>climb_window_fatal（endings.2） [{"phase":"fatal"}]<br>smoke_fatal（endings.3） [{"phase":"fatal"}] | `smoke_d2_risk`、`smoke_d2_myth`、`smoke_d2_ok`、`climb_window_d2_risk`、`jump_d2_risk`、`climb_window_d2_myth` | 我已無法自行繼續撤離。（10 字）<br>我停在原處，這次的撤離中斷了。（13 字） | 30–80 |
| `end_handoff_safe` | ending | handoff_safe（endings.4） [{"when":{"all":[{"fact":"handedOff","eq":true},{"fact":"delayed","eq":false},{"fact":"npcSmoke","eq":false},{"compare":{"left":{"ref":"facts.arriveAt"},"op":"lte","right":7}}]},"phase":"beforeBeats"}] | `principle_handoff` | 消防員確認房號，把我和小岑帶出房間。（16 字）<br>救援人員找到正確房間，接手我們的撤離。（17 字） | 30–80 |
| `end_handoff_delayed` | ending | handoff_delayed（endings.5） [{"when":{"fact":"handedOff","eq":true},"phase":"beforeBeats"}] | `principle_handoff` | 消防員確認到正確房間後，把我們帶出。（16 字）<br>等到消防員核對我們的位置後，兩人才離開房間。（20 字） | 30–80 |
| `end_forced_rescue` | ending | forced_rescue（endings.6） [{"when":{"all":[{"fact":"firefightersHere","eq":true},{"compare":{"left":{"ref":"clock"},"op":"gt","right":{"op":"add","args":[{"op":"coalesce","args":[{"ref":"facts.arrivedAt"},99]},1]}}},{"clock":{"lt":13}}]},"phase":"beforeBeats"}] | `no_reply_again`、`option_pack_rescuer`、`option_wait_rescuer`、`principle_wait_inside` | 消防員逐間搜尋，最後到房內找到我和小岑。（18 字）<br>消防員花時間核對房間後進入，把我們帶離。（18 字） | 30–80 |
| `end_rescue_limit` | ending | rescue_limit（endings.7） [{"when":{"clock":{"gte":13}},"phase":"afterBeats"}] | `no_reply_again`、`option_pack_rescuer`、`option_wait_rescuer`、`smoke_in`、`principle_wait_inside` | 搜尋隊最後找到房間並安排撤離。（14 字）<br>消防員找到正確房間後接手。（12 字） | 30–80 |
| `elevator_assisted` | ending | elevator_assisted（endings.8） [{"phase":"downhill"}] | `elevator_d2_ok`、`elevator_d2_myth` | 我沒有再碰車門，緊急對講持續連線，救援人員已知道受困電梯與人數。（29 字）<br>兩人留在轎廂內依指示等待，位置與狀況已回報，後續交由救援人員處理。（30 字） | 30–80 |
| `jump_assisted` | ending | jump_assisted（endings.9） [{"phase":"downhill"}] | `jump_d2_ok`、`jump_d2_myth` | 我留在平台內側，沒有再次攀爬；位置和身體狀況已由電話與房內同伴回報。（31 字）<br>救援方已知道我在窗下平台，我依指示保持不動，等待專業人員接近。（28 字） | 30–80 |
| `climb_window_assisted` | ending | climb_window_assisted（endings.10） [{"phase":"downhill"}] | `climb_window_d2_ok`、`climb_window_d2_myth` | 我停止沿外牆移動，位置已被房內同伴和救援方確認，接下來依指示保持不動。（32 字）<br>我沒有再次攀爬，救援人員已知道 503 窗外有人，正在接手後續處理。（29 字） | 30–80 |
| `smoke_assisted` | ending | smoke_assisted（endings.11） [{"phase":"downhill"}] | `smoke_d2_ok`、`smoke_d2_myth` | 我沒有再往濃煙深處走，五樓走廊的受困位置已通報，救援人員正用聲音確認。（32 字）<br>我留在原處保持回應，小岑也留在隔煙房內，沒有再增加一名走廊受困者。（30 字） | 30–80 |
| `look_open` | world | presentation.look.0（presentation.look.0） [{"when":{"fact":"doorClosed","eq":false}}] | — | 門仍開著，走廊看不清，房內有對外窗。（15 字）<br>從半開的門看出去，濃煙遮住了走廊。（15 字） | 30–80 |
| `look_closed` | world | presentation.look.1（presentation.look.1） | — | 房門關著，手機與對外窗都在房內。（14 字）<br>我看見門、窗和放在手邊的手機。（13 字） | 30–80 |
| `companion_observation` | npc | presentation.askCompanion.0（presentation.askCompanion.0） | — | 小岑往門底看了一眼：「這邊好像還在冒煙。」（17 字）<br>我聽見小岑指著門底說：「這裡還看得到煙。」（17 字） | 10–80 |
| `ask_roommate` | npc | presentation.askCompanion.1（presentation.askCompanion.1） | — | 小岑說：「我聽得到警報，走廊那邊看不清楚。」（17 字）<br>小岑指向窗戶，說她看不清門外的狀況。（16 字） | 10–80 |
| `idle` | world | presentation.idle.0（presentation.idle.0） | — | 我聽見警報還在響。（8 字）<br>警報聲持續從走廊傳來。（10 字） | 30–80 |

## 正式 lint 尚待處理

- principle_barrier #1｜action 6 字，範圍 10–35。
- principle_stop_roommate #2｜action 9 字，範圍 10–35。
- principle_reassure #1｜action 9 字，範圍 10–35。
- principle_dial #1｜action 7 字，範圍 10–35。
- principle_dial #2｜action 9 字，範圍 10–35。
- principle_address #1｜action 7 字，範圍 10–35。
- principle_room #1｜action 7 字，範圍 10–35。
- principle_headcount #1｜action 6 字，範圍 10–35。
- principle_condition #1｜action 6 字，範圍 10–35。
- principle_signal #1｜action 9 字，範圍 10–35。
- principle_keep_contact #1｜action 9 字，範圍 10–35。
- principle_keep_contact #2｜action 6 字，範圍 10–35。
- principle_wait_inside #1｜action 5 字，範圍 10–35。
- principle_wait_inside #2｜action 7 字，範圍 10–35。
- principle_save_power #2｜action 8 字，範圍 10–35。
- option_pack_rescuer #1｜consequence 6 字，範圍 30–80。
- option_pack_rescuer #2｜consequence 9 字，範圍 30–80。
- hazard_open #1｜consequence 13 字，範圍 30–80。
- hazard_open #2｜consequence 12 字，範圍 30–80。
- hazard_bathroom #1｜consequence 21 字，範圍 30–80。
- hazard_bathroom #2｜consequence 21 字，範圍 30–80。
- hazard_collect #1｜consequence 16 字，範圍 30–80。
- hazard_collect #2｜consequence 12 字，範圍 30–80。
- collect_exposed #1｜consequence 13 字，範圍 30–80。
- collect_exposed #2｜consequence 13 字，範圍 30–80。
- hazard_hot_handle #1｜consequence 16 字，範圍 30–80。
- hazard_hot_handle #2｜consequence 18 字，範圍 30–80。
- hazard_elevator #1｜consequence 10 字，範圍 30–80。
- hazard_elevator #2｜consequence 16 字，範圍 30–80。
- hazard_jump #1｜consequence 17 字，範圍 30–80。
- hazard_jump #2｜consequence 15 字，範圍 30–80。
- hazard_climb_window #1｜consequence 12 字，範圍 30–80。
- hazard_climb_window #2｜consequence 17 字，範圍 30–80。
- hazard_smoke #1｜consequence 13 字，範圍 30–80。
- hazard_smoke #2｜consequence 18 字，範圍 30–80。
- elevator_d1_myth #1｜consequence 14 字，範圍 30–80。
- elevator_d1_risk #1｜consequence 10 字，範圍 30–80。
- elevator_d2_myth #1｜consequence 13 字，範圍 30–80。
- elevator_d2_risk #1｜consequence 14 字，範圍 30–80。
- jump_d1_myth #1｜consequence 17 字，範圍 30–80。
- jump_d1_risk #1｜consequence 11 字，範圍 30–80。
- jump_d2_myth #1｜consequence 14 字，範圍 30–80。
- jump_d2_risk #1｜consequence 12 字，範圍 30–80。
- climb_window_d1_myth #1｜consequence 16 字，範圍 30–80。
- climb_window_d1_risk #1｜consequence 12 字，範圍 30–80。
- climb_window_d2_myth #1｜consequence 16 字，範圍 30–80。
- climb_window_d2_risk #1｜consequence 10 字，範圍 30–80。
- smoke_d1_myth #1｜consequence 17 字，範圍 30–80。
- smoke_d1_risk #1｜consequence 10 字，範圍 30–80。
- smoke_d2_myth #1｜consequence 14 字，範圍 30–80。
- smoke_d2_risk #1｜consequence 13 字，範圍 30–80。
- channel_call_119 #1｜action 4 字，範圍 10–35。
- channel_call_119 #2｜action 9 字，範圍 10–35。
- smoke_in #1｜world 8 字，範圍 30–80。
- smoke_in #2｜world 10 字，範圍 30–80。
- seep #1｜world 8 字，範圍 30–80。
- seep #2｜world 13 字，範圍 30–80。
- seep_mild #1｜world 15 字，範圍 30–80。
- seep_mild #2｜world 10 字，範圍 30–80。
- battery #1｜world 7 字，範圍 30–80。
- battery #2｜world 9 字，範圍 30–80。
- plan_arrival_1 #1｜world 7 字，範圍 30–80。
- plan_arrival_1 #2｜world 8 字，範圍 30–80。
- arrival #1｜world 11 字，範圍 30–80。
- arrival #2｜world 18 字，範圍 30–80。
- option_answer_rescuer #1｜action 6 字，範圍 10–35。
- option_answer_rescuer #2｜action 9 字，範圍 10–35。
- option_wait_rescuer #1｜action 5 字，範圍 10–35。
- option_wait_rescuer #2｜action 8 字，範圍 10–35。
- option_peek #1｜action 6 字，範圍 10–35。
- option_peek #2｜action 8 字，範圍 10–35。
- option_elevator #1｜action 5 字，範圍 10–35。
- option_elevator #2｜action 9 字，範圍 10–35。
- option_close_only #1｜action 6 字，範圍 10–35。
- option_open_together #1｜action 5 字，範圍 10–35。
- option_warn_only #1｜action 7 字，範圍 10–35。
- option_pack_first #1｜action 7 字，範圍 10–35。
- option_seal_gap #1｜action 8 字，範圍 10–35。
- option_seal_gap #2｜action 8 字，範圍 10–35。
- option_grab_handle #1｜action 9 字，範圍 10–35。
- option_reopen #1｜action 8 字，範圍 10–35。
- option_close_again #1｜action 5 字，範圍 10–35。
- option_close_again #2｜action 7 字，範圍 10–35。
- option_window_signal #1｜action 6 字，範圍 10–35。
- option_climb_out #1｜action 7 字，範圍 10–35。
- option_climb_out #2｜action 9 字，範圍 10–35。
- option_jump_out #1｜action 5 字，範圍 10–35。
- option_look_window #1｜action 8 字，範圍 10–35。
- option_keep_room #1｜action 8 字，範圍 10–35。
- option_keep_room #2｜action 9 字，範圍 10–35。
- option_walk_smoke #1｜action 5 字，範圍 10–35。
- option_walk_smoke #2｜action 9 字，範圍 10–35。
- option_stay_still #1｜action 7 字，範圍 10–35。
- option_stay_still #2｜action 8 字，範圍 10–35。
- gap_first #1｜consequence 10 字，範圍 30–80。
- gap_first #2｜consequence 15 字，範圍 30–80。
- gap_worse #1｜consequence 13 字，範圍 30–80。
- gap_worse #2｜consequence 14 字，範圍 30–80。
- npc_opened #1｜consequence 16 字，範圍 30–80。
- npc_opened #2｜consequence 20 字，範圍 30–80。
- smoke_mild #1｜consequence 13 字，範圍 30–80。
- smoke_mild #2｜consequence 15 字，範圍 30–80。
- smoke_moderate #1｜consequence 12 字，範圍 30–80。
- smoke_moderate #2｜consequence 4 字，範圍 30–80。
- smoke_severe #1｜consequence 16 字，範圍 30–80。
- smoke_severe #2｜consequence 4 字，範圍 30–80。
- no_reply #1｜consequence 16 字，範圍 30–80。
- no_reply #2｜consequence 17 字，範圍 30–80。
- no_reply_again #1｜consequence 15 字，範圍 30–80。
- no_reply_again #2｜consequence 18 字，範圍 30–80。
- locate_room #1｜world 11 字，範圍 30–80。
- locate_room #2｜world 10 字，範圍 30–80。
- end_elevator_fatal #1｜ending 21 字，範圍 30–80。
- end_elevator_fatal #2｜ending 18 字，範圍 30–80。
- end_jump_fatal #1｜ending 10 字，範圍 30–80。
- end_jump_fatal #2｜ending 13 字，範圍 30–80。
- end_handoff_safe #1｜ending 16 字，範圍 30–80。
- end_handoff_safe #2｜ending 17 字，範圍 30–80。
- end_handoff_delayed #1｜ending 16 字，範圍 30–80。
- end_handoff_delayed #2｜ending 20 字，範圍 30–80。
- end_forced_rescue #1｜ending 18 字，範圍 30–80。
- end_forced_rescue #2｜ending 18 字，範圍 30–80。
- end_rescue_limit #1｜ending 14 字，範圍 30–80。
- end_rescue_limit #2｜ending 12 字，範圍 30–80。
- elevator_assisted #1｜ending 29 字，範圍 30–80。
- jump_assisted #2｜ending 28 字，範圍 30–80。
- climb_window_assisted #2｜ending 29 字，範圍 30–80。
- look_open #1｜world 15 字，範圍 30–80。
- look_open #2｜world 15 字，範圍 30–80。
- look_closed #1｜world 14 字，範圍 30–80。
- look_closed #2｜world 13 字，範圍 30–80。
- idle #1｜world 8 字，範圍 30–80。
- idle #2｜world 10 字，範圍 30–80。
