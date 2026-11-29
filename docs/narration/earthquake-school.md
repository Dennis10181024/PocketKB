# 學校地震旁白工作表

**草稿，待人工審查。** 保留核心句，供 Claude 手寫。每列是一個正式 key，改寫時維持結算資料與引用關係。

觸發欄列出資料節點與條件所在路徑。同回合欄前 6 名依狀態圖中共同結算的次數排序，次數並非真人資料。開場、觀察和單獨問同伴通常獨立顯示。字數不計空白與標點。

| key | 角色 | 何時觸發 | 同回合常出現 | 目前內容 | 目標字數 |
| --- | --- | --- | --- | --- | --- |
| `opening` | opening | initial（initial） | — | 上午上課，我坐在教室裡抄講義，同班的小維就在我隔壁。椅腳突然刮過地板，桌面上的東西也跟著往一側滑動，我這才感覺腳下正一陣一陣地晃。老師的聲音剛傳過來，就被桌椅碰撞和窗邊的聲音蓋掉。小維轉頭看我，前後幾排的同學還來不及離開座位。（103 字）<br>上午第二節課，我和同班的小維坐在相鄰的桌子旁。原本只聽得見老師的聲音，腳下卻忽然一晃，桌椅碰撞的聲音由後排一路傳到窗邊。我捏著桌緣，感覺它在指尖下移動，才發現整間教室都在搖。老師還在前面說話，小維就在我身旁，周圍同學都還在座位附近。（105 字） | 100–160 |
| `principle_cover` | action | cover（catalog.principles.0.normal） [{"when":{"fact":"shaking","eq":true}}] | `peer_proposal` | 我縮到桌下，抓住桌腳。（9 字）<br>桌腳晃得厲害，我趴低身子握住它。（14 字） | 10–35 |
| `option_cover_only` | action | cover（catalog.principles.0.cases.0.result） [{"when":{"fact":"shaking","eq":true}},{"when":{"has":{"set":"turnCues","id":"no_grip"}}}]<br>main → cover_only（decisions.0.options.3） [{"when":{"clock":{"eq":0}}}] | `peer_proposal` | 我縮到桌下。（5 字）<br>我的頭暫時有桌面遮住。（10 字） | 10–35 |
| `principle_stop_npc` | action | stop_npc（catalog.principles.1.normal） | `aftershock_event`、`still_no_cover`、`principle_reassure`、`principle_wait` | 小維縮回跨向走道的腳。（10 字）<br>小維聽到我的話，把腳收回桌邊。（13 字） | 10–35 |
| `principle_reassure` | action | reassure（catalog.principles.2.normal） | `aftershock_event`、`principle_stop_npc`、`principle_wait`、`still_no_cover` | 小維聽完，把手放回桌腳。（10 字）<br>小維點點頭，沒有離開我身邊。（12 字） | 10–35 |
| `principle_wait` | action | wait（catalog.principles.3.normal） | `aftershock_event`、`principle_reassure`、`principle_stop_npc`、`still_no_cover` | 我留在原處，聽著桌椅的聲音慢下來。（15 字）<br>我沒有往門邊移動。（8 字） | 10–35 |
| `principle_aftershock_cover` | action | aftershock_cover（catalog.principles.4.normal） [{"when":{"fact":"aftershock","eq":true}}] | `route_ready` | 我再次低下身子，穩住桌腳。（11 字）<br>桌子滑動，我護住頭頸並抓住桌腳。（14 字） | 10–35 |
| `principle_head` | action | head（catalog.principles.5.normal） [{"when":{"not":{"fact":"shaking","eq":true}}}] | `outside_event`、`principle_orderly`、`principle_stairs` | 我護著頭頸跟上隊伍。（9 字）<br>我遮護頭部，視線留在樓梯。（11 字） | 10–35 |
| `principle_orderly` | action | orderly（catalog.principles.6.normal） [{"when":{"not":{"fact":"shaking","eq":true}}}] | `outside_event`、`principle_stairs`、`principle_head` | 我和前方同學留著距離。（10 字）<br>我沿著方向走，沒有擠向前面。（12 字） | 10–35 |
| `principle_stairs` | action | stairs（catalog.principles.7.normal） [{"when":{"not":{"fact":"shaking","eq":true}}}] | `outside_event`、`principle_orderly`、`principle_head` | 我跟著班級從樓梯下樓。（10 字）<br>老師的隊伍沿這側樓梯往下，我也跟上。（16 字） | 10–35 |
| `principle_open_area` | action | open_area（catalog.principles.8.normal） | `assembly_event` | 我避開外牆和垂落的電線，往開闊處走。（16 字）<br>我繞過電線垂落的位置，走到操場空地。（16 字） | 10–35 |
| `principle_stay_group` | action | stay_group（catalog.principles.9.normal） | `gather` | 我留在班級指定位置。（9 字）<br>我走到自己的隊伍旁，保持在老師視線內。（17 字） | 10–35 |
| `principle_roll_call` | action | roll_call（catalog.principles.10.normal） | `end_delayed_exit`、`end_safe_exit` | 我回應自己的名字，說明同伴的位置。（15 字）<br>老師叫到我時，我回應並說小維在哪裡。（16 字） | 10–35 |
| `jump_window_d1_ok` | action | jump_window_d1_ok（catalog.principles.11.normal）<br>jump_window_d1 → jump_window_d1_ok（decisions.7.options.0） | — | 我維持原姿勢，喊出自己在教室窗下。（15 字） | 10–35 |
| `jump_window_d2_ok` | action | jump_window_d2_ok（catalog.principles.12.normal）<br>jump_window_d2 → jump_window_d2_ok（decisions.8.options.0） | `jump_window_assisted`、`end_jump_window_fatal` | 我留在原地，向外回報身體疼痛的情況。（16 字） | 10–35 |
| `elevator_d1_ok` | action | elevator_d1_ok（catalog.principles.13.normal）<br>elevator_d1 → elevator_d1_ok（decisions.9.options.0） | — | 我按對講鈕、喊求救，再報這部電梯位置。（16 字） | 10–35 |
| `elevator_d2_ok` | action | elevator_d2_ok（catalog.principles.14.normal）<br>elevator_d2 → elevator_d2_ok（decisions.10.options.0） | `elevator_assisted`、`end_jump_window_fatal` | 我留在轎廂內，向外回報人和位置。（14 字） | 10–35 |
| `wire_d1_ok` | action | wire_d1_ok（catalog.principles.15.normal）<br>wire_d1 → wire_d1_ok（decisions.11.options.0） | — | 我喊大家退開，請老師通報電線和位置。（16 字） | 10–35 |
| `wire_d2_ok` | action | wire_d2_ok（catalog.principles.16.normal）<br>wire_d2 → wire_d2_ok（decisions.12.options.0） | `wire_assisted`、`end_jump_window_fatal` | 我維持原姿勢，用聲音向老師報平安。（15 字） | 10–35 |
| `hazard_rush_open` | consequence | rush_open（catalog.hazards.0.normal） [{"when":{"fact":"shaking","eq":true}}] | `aftershock_event`、`peer_wrist`、`still_no_cover`、`no_cover`、`peer_proposal` | 門框旁的物品掉下來，擦過我手臂。（14 字）<br>我離開桌邊，一件掉落的物品擦到手臂。（16 字） | 30–80 |
| `rush_later` | consequence | rush_open（catalog.hazards.0.cases.0.result） [{"when":{"fact":"shaking","eq":true}},{"when":{"fact":"aftershock","eq":true}}] | `route_ready` | 地板再次晃動，滑過來的桌子撞上我的小腿。（18 字）<br>我往門邊走，桌腳移位撞到腿，落腳時一陣痛。（18 字） | 30–80 |
| `hazard_triangle` | consequence | triangle（catalog.hazards.1.normal） [{"when":{"fact":"shaking","eq":true}}] | `no_aftercover`、`route_ready`、`no_cover`、`peer_proposal` | 我留在櫃旁，頭頂沒有遮擋。（11 字）<br>櫃子晃動，我身上方沒有掩護。（12 字） | 30–80 |
| `hazard_collect` | consequence | collect（catalog.hazards.2.normal） | `gather`、`left_group` | 我停下找自己的東西，隊伍已離我更遠。（16 字）<br>我把注意力放在物品上，老師暫時看不到我。（18 字） | 30–80 |
| `hazard_pushing` | consequence | pushing（catalog.hazards.3.normal） [{"when":{"not":{"fact":"shaking","eq":true}}}] | `outside_event` | 樓梯轉角有人停下，我收不住腳，腳踝一拐。（17 字）<br>隊伍在樓梯口擠成一團，我踩空扭傷腳踝。（17 字） | 30–80 |
| `hazard_jump_window` | consequence | jump_window（catalog.hazards.4.normal） | — | 我跨出窗台後失去支撐，落到下方，已無法自行移動。（21 字） | 30–80 |
| `hazard_elevator` | consequence | elevator（catalog.hazards.5.normal） | — | 電梯停在樓層之間，門打不開。（12 字） | 30–80 |
| `hazard_wire` | consequence | wire（catalog.hazards.6.normal） | — | 我碰到下垂電線，隨即倒下，無法繼續走。（16 字） | 30–80 |
| `option_wait_peer` | consequence | send_peer_to_door（catalog.hazards.7.normal）<br>companion → wait_peer（decisions.1.options.1） [{"when":{"clock":{"eq":1}}}] | `aftershock_event`、`still_no_cover` | 小維挪到了門邊，手扶著還在晃的門框。（16 字）<br>小維離開桌旁，站到走道的門邊。（13 字） | 30–80 |
| `option_follow_wall` | consequence | stay_at_wall（catalog.hazards.8.normal）<br>outside → follow_wall（decisions.4.options.1） [{"when":{"clock":{"eq":4}}}] | `assembly_event`、`wall_scraps` | 我走近了外牆。（6 字）<br>頭頂有碎屑落下。（7 字） | 30–80 |
| `option_join_other_class` | consequence | leave_assembly（catalog.hazards.9.normal）<br>assembly → join_other_class（decisions.5.options.1） [{"when":{"clock":{"eq":5}}}] | `gather`、`left_group` | 我走到另一班。（6 字）<br>自己班的隊伍已聽不到我。（11 字） | 30–80 |
| `option_wait_roll` | consequence | miss_roll_call（catalog.hazards.10.normal）<br>roll_call → wait_roll（decisions.6.options.1） [{"when":{"clock":{"gte":6}}}] | `end_assisted_exit`、`no_roll_again`、`no_roll` | 名單上我的狀態仍待確認。（11 字）<br>老師叫了下一個名字。（9 字） | 30–80 |
| `option_go_back_after_roll` | consequence | leave_group_search（catalog.hazards.11.normal）<br>roll_call → go_back_after_roll（decisions.6.options.2） [{"when":{"clock":{"gte":6}}}] | `end_assisted_exit`、`no_roll_again`、`no_roll` | 我離開本班隊伍去找小維，老師點名時也找不到我。（21 字）<br>我走出點名隊伍去找小維，老師眼前又少了一個人。（21 字） | 30–80 |
| `jump_window_d1_myth` | consequence | jump_window_d1_myth（catalog.hazards.12.normal）<br>jump_window_d1 → jump_window_d1_myth（decisions.7.options.1） | — | 我揮動手臂、喊叫同學，再拍地面吸引注意。（17 字） | 30–80 |
| `jump_window_d1_risk` | consequence | jump_window_d1_risk（catalog.hazards.13.normal）<br>jump_window_d1 → jump_window_d1_risk（decisions.7.options.2） | — | 強行挪動受傷肢體使傷勢加重。（13 字） | 30–80 |
| `jump_window_d2_myth` | consequence | jump_window_d2_myth（catalog.hazards.14.normal）<br>jump_window_d2 → jump_window_d2_myth（decisions.8.options.1） | `end_jump_window_fatal`、`jump_window_assisted` | 我等老師走到身邊詢問我時再回答。（15 字） | 30–80 |
| `jump_window_d2_risk` | consequence | jump_window_d2_risk（catalog.hazards.15.normal）<br>jump_window_d2 → jump_window_d2_risk（decisions.8.options.2） | `end_jump_window_fatal` | 扭身及起身加重傷勢。（9 字） | 30–80 |
| `elevator_d1_myth` | consequence | elevator_d1_myth（catalog.hazards.16.normal）<br>elevator_d1 → elevator_d1_myth（decisions.9.options.1） | — | 我離開門邊、拉住同學，坐下等外面回應。（16 字） | 30–80 |
| `elevator_d1_risk` | consequence | elevator_d1_risk（catalog.hazards.17.normal）<br>elevator_d1 → elevator_d1_risk（decisions.9.options.2） | — | 強行扳門增加受傷風險。（10 字） | 30–80 |
| `elevator_d2_myth` | consequence | elevator_d2_myth（catalog.hazards.18.normal）<br>elevator_d2 → elevator_d2_myth（decisions.10.options.1） | `end_jump_window_fatal`、`elevator_assisted` | 我收起手機、坐到角落，再等同學聯絡。（15 字） | 30–80 |
| `elevator_d2_risk` | consequence | elevator_d2_risk（catalog.hazards.19.normal）<br>elevator_d2 → elevator_d2_risk（decisions.10.options.2） | `end_jump_window_fatal` | 自行扳門使情況惡化。（9 字） | 30–80 |
| `wire_d1_myth` | consequence | wire_d1_myth（catalog.hazards.20.normal）<br>wire_d1 → wire_d1_myth（decisions.11.options.1） | — | 我朝同學擺手、大聲喊老師，再敲地面求助。（17 字） | 30–80 |
| `wire_d1_risk` | consequence | wire_d1_risk（catalog.hazards.21.normal）<br>wire_d1 → wire_d1_risk（decisions.11.options.2） | — | 再次接觸電線增加感電危險。（12 字） | 30–80 |
| `wire_d2_myth` | consequence | wire_d2_myth（catalog.hazards.22.normal）<br>wire_d2 → wire_d2_myth（decisions.12.options.1） | `end_jump_window_fatal`、`wire_assisted` | 我等附近同學告訴老師我的位置。（14 字） | 30–80 |
| `wire_d2_risk` | consequence | wire_d2_risk（catalog.hazards.23.normal）<br>wire_d2 → wire_d2_risk（decisions.12.options.2） | `end_jump_window_fatal` | 靠近電線並引來同伴，使風險擴大。（14 字） | 30–80 |
| `peer_proposal` | npc | peer_proposal（beats.0.normal） [{"at":1}] | `no_cover`、`hazard_rush_open`、`hazard_triangle`、`option_cover_only`、`principle_cover` | 小維挪開椅子，說想拉開後門去叫人。（15 字）<br>我聽見小維說要出去找隔壁班。（13 字） | 10–80 |
| `aftershock_event` | world | aftershock_event（beats.1.normal） [{"at":2,"after":{"beat":"peer_proposal","turns":1}}] | `still_no_cover`、`principle_stop_npc`、`hazard_rush_open`、`option_wait_peer`、`peer_wrist`、`principle_reassure` | 主震鬆了不到一會，窗玻璃又震出一陣低聲。（18 字）<br>桌椅剛停下，腳底又傳來第二波震動。（15 字） | 30–80 |
| `route_ready` | world | route_ready（beats.2.normal） [{"at":3,"after":{"beat":"aftershock_event","turns":1}}] | `hazard_triangle`、`no_aftercover`、`principle_aftershock_cover`、`rush_later` | 地板慢慢停住，老師在門口集結班級。（15 字）<br>餘震過去後，老師指向能走的樓梯。（14 字） | 30–80 |
| `outside_event` | world | outside_event（beats.3.normal） [{"at":4,"after":{"beat":"route_ready","turns":1}}] | `principle_orderly`、`principle_stairs`、`hazard_pushing`、`principle_head` | 出口外有碎屑，前方電線低垂。（12 字）<br>亮光從出口照進來，外牆旁有一條線垂下。（17 字） | 30–80 |
| `assembly_event` | world | assembly_event（beats.4.normal） [{"at":5,"after":{"beat":"outside_event","turns":1}}] | `option_follow_wall`、`principle_open_area`、`wall_scraps` | 操場上傳來各班老師集合的聲音。（14 字）<br>幾個班在操場拉開隊伍，我聽見人喊班級。（17 字） | 30–80 |
| `gather` | world | gather（beats.5.normal） [{"at":6,"after":{"beat":"assembly_event","turns":1}}] | `left_group`、`hazard_collect`、`option_join_other_class`、`principle_stay_group` | 名單翻動，老師開始叫名字。（11 字）<br>老師清了清嗓子，按名單點名。（12 字） | 30–80 |
| `option_take_cover` | action | main → take_cover（decisions.0.options.0） [{"when":{"clock":{"eq":0}}}] | — | 我握住了桌腳。（6 字）<br>桌面遮住我的頭頸。（8 字） | 10–35 |
| `option_use_triangle` | action | main → use_triangle（decisions.0.options.1） [{"when":{"clock":{"eq":0}}}] | — | 我蹲在櫃旁。（5 字）<br>我背靠著晃動的櫃子。（9 字） | 10–35 |
| `option_rush_door` | action | main → rush_door（decisions.0.options.2） [{"when":{"clock":{"eq":0}}}] | — | 我離開了桌邊。（6 字）<br>我往教室外跑。（6 字） | 10–35 |
| `option_reassure_peer` | action | companion → reassure_peer（decisions.1.options.0） [{"when":{"clock":{"eq":1}}}] | — | 小維回到桌邊。（6 字）<br>我和小維留在原地。（8 字） | 10–35 |
| `option_watch_door` | action | companion → watch_door（decisions.1.options.2） [{"when":{"clock":{"eq":1}}}] | — | 小維跟了過來。（6 字）<br>小維也走離桌子。（7 字） | 10–35 |
| `option_stop_peer` | action | companion → stop_peer（decisions.1.options.3） [{"when":{"clock":{"eq":1}}}] | — | 小維收回腳步。（6 字）<br>他回到桌旁。（5 字） | 10–35 |
| `option_cover_aftershock` | action | aftershock → cover_aftershock（decisions.2.options.0） [{"when":{"clock":{"eq":2}}}] | — | 我維持低姿勢。（6 字）<br>我抓住桌腳等震動退去。（10 字） | 10–35 |
| `option_stand_by_desk` | action | aftershock → stand_by_desk（decisions.2.options.1） [{"when":{"clock":{"eq":2}}}] | — | 頭頂仍沒有遮擋。（7 字）<br>櫃子仍晃動。（5 字） | 10–35 |
| `option_rush_aftershock` | action | aftershock → rush_aftershock（decisions.2.options.2） [{"when":{"clock":{"eq":2}}}] | — | 我往門邊移動。（6 字）<br>我站了起來。（5 字） | 10–35 |
| `option_climb_window` | action | aftershock → climb_window（decisions.2.options.3） [{"when":{"clock":{"eq":2}}}] | — | 我的腳越過窗台。（7 字）<br>我離開了教室的地面。（9 字） | 10–35 |
| `option_orderly_stairs` | action | stairs → orderly_stairs（decisions.3.options.0） [{"when":{"clock":{"eq":3}}}] | — | 我沿著樓梯下去。（7 字）<br>我跟上班級隊伍。（7 字） | 10–35 |
| `option_rush_stairs` | action | stairs → rush_stairs（decisions.3.options.1） [{"when":{"clock":{"eq":3}}}] | — | 轉角的隊伍突然停住。（9 字）<br>我和前方的距離一下縮短。（11 字） | 10–35 |
| `option_take_elevator` | action | stairs → take_elevator（decisions.3.options.2） [{"when":{"clock":{"eq":3}}}] | — | 我按下一樓。（5 字）<br>電梯門關上了。（6 字） | 10–35 |
| `option_stairs_only` | action | stairs → stairs_only（decisions.3.options.3） [{"when":{"clock":{"eq":3}}}] | — | 我跟著隊伍走。（6 字）<br>樓梯上仍有同學。（7 字） | 10–35 |
| `option_avoid_wire` | action | outside → avoid_wire（decisions.4.options.0） [{"when":{"clock":{"eq":4}}}] | — | 我走向操場。（5 字）<br>外牆離我越來越遠。（8 字） | 10–35 |
| `option_move_wire` | action | outside → move_wire（decisions.4.options.2） [{"when":{"clock":{"eq":4}}}] | — | 我伸手碰線。（5 字）<br>我接觸到垂下的電線。（9 字） | 10–35 |
| `option_join_class` | action | assembly → join_class（decisions.5.options.0） [{"when":{"clock":{"eq":5}}}] | — | 我回到自己的班級隊伍。（10 字）<br>老師在我面前核對名單。（10 字） | 10–35 |
| `option_retrieve_phone` | action | assembly → retrieve_phone（decisions.5.options.2） [{"when":{"clock":{"eq":5}}}] | — | 我轉頭走向大樓。（7 字）<br>我離開了班級集合處。（9 字） | 10–35 |
| `option_answer_roll` | action | roll_call → answer_roll（decisions.6.options.0） [{"when":{"clock":{"gte":6}}}] | — | 老師把我和小維的位置記下。（12 字）<br>老師聽見我的回報，更新了名單。（13 字） | 10–35 |
| `no_cover` | consequence | missed_cover（consequences.0.tiers.0.result） [{"when":{"all":[{"fact":"shaking","eq":true},{"clock":{"lte":2}},{"not":{"fact":"covered","eq":true}}]}},{"fromCount":1}] | `peer_proposal`、`hazard_rush_open`、`hazard_triangle` | 有碎物擦過我的手臂。（9 字）<br>我還站在桌外，手臂被掉落的物品擦了一下。（18 字） | 30–80 |
| `still_no_cover` | consequence | missed_cover（consequences.0.tiers.1.result） [{"when":{"all":[{"fact":"shaking","eq":true},{"clock":{"lte":2}},{"not":{"fact":"covered","eq":true}}]}},{"fromCount":2}] | `aftershock_event`、`principle_stop_npc`、`hazard_rush_open`、`option_wait_peer`、`peer_wrist`、`principle_reassure` | 頭頂響了一聲，燈具碎片落到我伸手就碰得到的位置。（22 字）<br>碎片接連掉下，我往後縮，手臂又被擦到。（16 字） | 30–80 |
| `peer_wrist` | consequence | peer_followed（consequences.1.tiers.0.result） [{"when":{"has":{"set":"turnCues","id":"invite"}}},{"fromCount":1}] | `aftershock_event`、`hazard_rush_open`、`still_no_cover` | 小維跟我走出桌邊，踉蹌時用手撐住門框，手腕痛得縮了回去。（25 字）<br>小維在我後面失去平衡，撐了一下門框後握住自己的手腕。（24 字） | 30–80 |
| `no_aftercover` | consequence | missed_aftershock（consequences.2.tiers.0.result） [{"when":{"all":[{"not":{"fact":"afterCovered","eq":true}},{"not":{"has":{"set":"turnHazards","id":"rush_open"}}}]}},{"fromCount":1}] | `hazard_triangle`、`route_ready` | 桌腳突然滑動，撞到我的小腿。（12 字）<br>我還沒找到掩護，桌子就撞上小腿。（14 字） | 30–80 |
| `wall_scraps` | consequence | wall_delay（consequences.3.tiers.0.result） [{"when":{"has":{"set":"turnCues","id":"wall"}}},{"fromCount":1}] | `assembly_event`、`option_follow_wall` | 外牆落下小碎片，我只好折回再繞。（14 字）<br>牆邊響起碎石聲，我退回原來路口。（14 字） | 30–80 |
| `left_group` | consequence | left_group（consequences.4.tiers.0.result） [{"when":{"has":{"set":"turnCues","id":"leave"}}},{"fromCount":1}] | `gather`、`hazard_collect`、`option_join_other_class` | 我離開了自己班的位置，老師清點不到我。（17 字）<br>班級隊伍已在核對名單，我不在他們那一排。（18 字） | 30–80 |
| `no_roll` | consequence | missed_roll（consequences.5.tiers.0.result） [{"when":{"not":{"fact":"counted","eq":true}}},{"fromCount":1}] | `option_go_back_after_roll`、`option_wait_roll` | 老師停下點名，重新掃視隊伍。（12 字）<br>名單旁多了一個待確認記號。（12 字） | 30–80 |
| `no_roll_again` | consequence | missed_roll（consequences.5.tiers.1.result） [{"when":{"not":{"fact":"counted","eq":true}}},{"fromCount":2}] | `end_assisted_exit`、`option_go_back_after_roll`、`option_wait_roll` | 老師花時間在隊伍外找到我，才確認沒有人失聯。（20 字）<br>另一位老師過來確認我的身分，清點這才繼續。（19 字） | 30–80 |
| `end_jump_window_fatal` | ending | jump_window_fatal（endings.0） [{"phase":"fatal"}]<br>elevator_fatal（endings.1） [{"phase":"fatal"}]<br>wire_fatal（endings.2） [{"phase":"fatal"}] | `wire_d2_risk`、`wire_d2_myth`、`elevator_d2_risk`、`wire_d2_ok`、`elevator_d2_myth`、`elevator_d2_ok` | 我只能留在原處，其他人得等待救難人員確認。（19 字）<br>撤離中斷，救難人員得先確認現場狀況。（16 字） | 30–80 |
| `end_safe_exit` | ending | safe_exit（endings.3） [{"when":{"all":[{"fact":"counted","eq":true},{"not":{"fact":"delayed","eq":true}},{"fact":"group","eq":true},{"fact":"openArea","eq":true}]},"phase":"afterBeats"}] | `principle_roll_call` | 老師在我的名字旁畫了勾，我留在操場上和大家等候。（22 字）<br>班級名單核對完，我在操場和同學一起等通知。（19 字） | 30–80 |
| `end_delayed_exit` | ending | delayed_exit（endings.4） [{"when":{"fact":"counted","eq":true},"phase":"afterBeats"}] | `principle_roll_call` | 老師記下我的位置，等我跟上後完成清點。（17 字）<br>我終於回到隊伍，老師重新核對名單。（15 字） | 30–80 |
| `end_assisted_exit` | ending | assisted_exit（endings.5） [{"when":{"clock":{"gte":8}},"phase":"afterBeats"}] | `no_roll_again`、`option_go_back_after_roll`、`option_wait_roll` | 老師在集合處外找到我，叫同學過來協助，我這才和班級會合。（25 字）<br>我聽到老師在隊伍外叫我，身旁有人扶我回到集合處。（22 字） | 30–80 |
| `jump_window_assisted` | ending | jump_window_assisted（endings.6） [{"phase":"downhill"}] | `jump_window_d2_ok`、`jump_window_d2_myth` | 我留在窗下沒有再移動，老師已掌握位置與狀況，其他同學也退離窗邊。（29 字）<br>救援方已接到教室與窗下位置，我依老師指示保持回應，等待專業人員接近。（31 字） | 30–80 |
| `elevator_assisted` | ending | elevator_assisted（endings.7） [{"phase":"downhill"}] | `elevator_d2_ok`、`elevator_d2_myth` | 緊急對講已確認受困電梯與人數，大家遠離車門，依救援指示留在轎廂。（29 字）<br>我沒有自行開門，持續回報轎廂內狀況，後續由專業人員接手。（25 字） | 30–80 |
| `wire_assisted` | ending | wire_assisted（endings.8） [{"phase":"downhill"}] | `wire_d2_ok`、`wire_d2_myth` | 同學與老師都留在安全距離，現場已通報，我持續回應並等待斷電確認。（29 字）<br>沒有人再碰觸下垂電線或靠近傷者，後續由專業救援與電力人員處理。（29 字） | 30–80 |
| `look_shaking` | world | presentation.look.0（presentation.look.0） [{"when":{"fact":"shaking","eq":true}}] | — | 桌椅仍在晃，教室後門在走道另一端。（15 字）<br>我手邊有一張堅固的桌，離門還有一段路。（17 字） | 30–80 |
| `look_school` | world | presentation.look.1（presentation.look.1） | — | 我看得到老師和班級隊伍。（11 字）<br>老師正沿著隊伍一側查看。（11 字） | 30–80 |
| `companion_observation` | npc | presentation.askCompanion.0（presentation.askCompanion.0） [{"when":{"has":{"set":"seenBeats","id":"peer_proposal"}}}] | — | 小維壓低聲音：「桌腳還在晃，我們待在這裡。」（17 字）<br>我聽見小維低聲說：「桌腳還在動。」（13 字） | 10–80 |
| `ask_peer` | npc | presentation.askCompanion.1（presentation.askCompanion.1） | — | 小維說：「我聽到老師的聲音，但人有點多。」（16 字）<br>小維看向老師的方向，說他還找得到自己的班。（19 字） | 10–80 |
| `idle` | world | presentation.idle.0（presentation.idle.0） | — | 我等了一下，周圍人的腳步重新響起。（15 字）<br>我聽到旁邊有人在喊同學的名字。（14 字） | 30–80 |

## 正式 lint 尚待處理

- principle_cover #1｜action 9 字，範圍 10–35。
- option_cover_only #1｜action 5 字，範圍 10–35。
- principle_wait #2｜action 8 字，範圍 10–35。
- principle_head #1｜action 9 字，範圍 10–35。
- principle_stay_group #1｜action 9 字，範圍 10–35。
- hazard_rush_open #1｜consequence 14 字，範圍 30–80。
- hazard_rush_open #2｜consequence 16 字，範圍 30–80。
- rush_later #1｜consequence 18 字，範圍 30–80。
- rush_later #2｜consequence 18 字，範圍 30–80。
- hazard_triangle #1｜consequence 11 字，範圍 30–80。
- hazard_triangle #2｜consequence 12 字，範圍 30–80。
- hazard_collect #1｜consequence 16 字，範圍 30–80。
- hazard_collect #2｜consequence 18 字，範圍 30–80。
- hazard_pushing #1｜consequence 17 字，範圍 30–80。
- hazard_pushing #2｜consequence 17 字，範圍 30–80。
- hazard_jump_window #1｜consequence 21 字，範圍 30–80。
- hazard_elevator #1｜consequence 12 字，範圍 30–80。
- hazard_wire #1｜consequence 16 字，範圍 30–80。
- option_wait_peer #1｜consequence 16 字，範圍 30–80。
- option_wait_peer #2｜consequence 13 字，範圍 30–80。
- option_follow_wall #1｜consequence 6 字，範圍 30–80。
- option_follow_wall #2｜consequence 7 字，範圍 30–80。
- option_join_other_class #1｜consequence 6 字，範圍 30–80。
- option_join_other_class #2｜consequence 11 字，範圍 30–80。
- option_wait_roll #1｜consequence 11 字，範圍 30–80。
- option_wait_roll #2｜consequence 9 字，範圍 30–80。
- option_go_back_after_roll #1｜consequence 21 字，範圍 30–80。
- option_go_back_after_roll #2｜consequence 21 字，範圍 30–80。
- jump_window_d1_myth #1｜consequence 17 字，範圍 30–80。
- jump_window_d1_risk #1｜consequence 13 字，範圍 30–80。
- jump_window_d2_myth #1｜consequence 15 字，範圍 30–80。
- jump_window_d2_risk #1｜consequence 9 字，範圍 30–80。
- elevator_d1_myth #1｜consequence 16 字，範圍 30–80。
- elevator_d1_risk #1｜consequence 10 字，範圍 30–80。
- elevator_d2_myth #1｜consequence 15 字，範圍 30–80。
- elevator_d2_risk #1｜consequence 9 字，範圍 30–80。
- wire_d1_myth #1｜consequence 17 字，範圍 30–80。
- wire_d1_risk #1｜consequence 12 字，範圍 30–80。
- wire_d2_myth #1｜consequence 14 字，範圍 30–80。
- wire_d2_risk #1｜consequence 14 字，範圍 30–80。
- aftershock_event #1｜world 18 字，範圍 30–80。
- aftershock_event #2｜world 15 字，範圍 30–80。
- route_ready #1｜world 15 字，範圍 30–80。
- route_ready #2｜world 14 字，範圍 30–80。
- outside_event #1｜world 12 字，範圍 30–80。
- outside_event #2｜world 17 字，範圍 30–80。
- assembly_event #1｜world 14 字，範圍 30–80。
- assembly_event #2｜world 17 字，範圍 30–80。
- gather #1｜world 11 字，範圍 30–80。
- gather #2｜world 12 字，範圍 30–80。
- option_take_cover #1｜action 6 字，範圍 10–35。
- option_take_cover #2｜action 8 字，範圍 10–35。
- option_use_triangle #1｜action 5 字，範圍 10–35。
- option_use_triangle #2｜action 9 字，範圍 10–35。
- option_rush_door #1｜action 6 字，範圍 10–35。
- option_rush_door #2｜action 6 字，範圍 10–35。
- option_reassure_peer #1｜action 6 字，範圍 10–35。
- option_reassure_peer #2｜action 8 字，範圍 10–35。
- option_watch_door #1｜action 6 字，範圍 10–35。
- option_watch_door #2｜action 7 字，範圍 10–35。
- option_stop_peer #1｜action 6 字，範圍 10–35。
- option_stop_peer #2｜action 5 字，範圍 10–35。
- option_cover_aftershock #1｜action 6 字，範圍 10–35。
- option_stand_by_desk #1｜action 7 字，範圍 10–35。
- option_stand_by_desk #2｜action 5 字，範圍 10–35。
- option_rush_aftershock #1｜action 6 字，範圍 10–35。
- option_rush_aftershock #2｜action 5 字，範圍 10–35。
- option_climb_window #1｜action 7 字，範圍 10–35。
- option_climb_window #2｜action 9 字，範圍 10–35。
- option_orderly_stairs #1｜action 7 字，範圍 10–35。
- option_orderly_stairs #2｜action 7 字，範圍 10–35。
- option_rush_stairs #1｜action 9 字，範圍 10–35。
- option_take_elevator #1｜action 5 字，範圍 10–35。
- option_take_elevator #2｜action 6 字，範圍 10–35。
- option_stairs_only #1｜action 6 字，範圍 10–35。
- option_stairs_only #2｜action 7 字，範圍 10–35。
- option_avoid_wire #1｜action 5 字，範圍 10–35。
- option_avoid_wire #2｜action 8 字，範圍 10–35。
- option_move_wire #1｜action 5 字，範圍 10–35。
- option_move_wire #2｜action 9 字，範圍 10–35。
- option_retrieve_phone #1｜action 7 字，範圍 10–35。
- option_retrieve_phone #2｜action 9 字，範圍 10–35。
- no_cover #1｜consequence 9 字，範圍 30–80。
- no_cover #2｜consequence 18 字，範圍 30–80。
- still_no_cover #1｜consequence 22 字，範圍 30–80。
- still_no_cover #2｜consequence 16 字，範圍 30–80。
- peer_wrist #1｜consequence 25 字，範圍 30–80。
- peer_wrist #2｜consequence 24 字，範圍 30–80。
- no_aftercover #1｜consequence 12 字，範圍 30–80。
- no_aftercover #2｜consequence 14 字，範圍 30–80。
- wall_scraps #1｜consequence 14 字，範圍 30–80。
- wall_scraps #2｜consequence 14 字，範圍 30–80。
- left_group #1｜consequence 17 字，範圍 30–80。
- left_group #2｜consequence 18 字，範圍 30–80。
- no_roll #1｜consequence 12 字，範圍 30–80。
- no_roll #2｜consequence 12 字，範圍 30–80。
- no_roll_again #1｜consequence 20 字，範圍 30–80。
- no_roll_again #2｜consequence 19 字，範圍 30–80。
- end_jump_window_fatal #1｜ending 19 字，範圍 30–80。
- end_jump_window_fatal #2｜ending 16 字，範圍 30–80。
- end_safe_exit #1｜ending 22 字，範圍 30–80。
- end_safe_exit #2｜ending 19 字，範圍 30–80。
- end_delayed_exit #1｜ending 17 字，範圍 30–80。
- end_delayed_exit #2｜ending 15 字，範圍 30–80。
- end_assisted_exit #1｜ending 25 字，範圍 30–80。
- end_assisted_exit #2｜ending 22 字，範圍 30–80。
- jump_window_assisted #1｜ending 29 字，範圍 30–80。
- elevator_assisted #1｜ending 29 字，範圍 30–80。
- elevator_assisted #2｜ending 25 字，範圍 30–80。
- wire_assisted #1｜ending 29 字，範圍 30–80。
- wire_assisted #2｜ending 29 字，範圍 30–80。
- look_shaking #1｜world 15 字，範圍 30–80。
- look_shaking #2｜world 17 字，範圍 30–80。
- look_school #1｜world 11 字，範圍 30–80。
- look_school #2｜world 11 字，範圍 30–80。
- idle #1｜world 15 字，範圍 30–80。
- idle #2｜world 14 字，範圍 30–80。
