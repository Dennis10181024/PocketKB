'use strict';

module.exports = {
  'fire-dorm': {
    opening: [
      '夜深了，我和小岑還在 A 棟五樓 503 室。宿舍警報突然響起，半開的房門外已看不清走廊，灰黑的煙正沿著門口往房內飄。小岑站在門邊，手還靠近門把；我聽得見警報持續響著，也知道我們此刻仍在同一間房裡。',
      '我和小岑人在 A 棟五樓 503 室，外頭的警報聲把夜裡的安靜切開。房門半開，門外走廊已被濃煙遮住，煙一陣一陣飄進房內。小岑望著門外，像是想確認其他房間；我必須先根據眼前看得到的狀況做決定。'
    ],
    companions: {
      success: ['小岑點點頭：「好，我先不開門，跟你一起確認房號。」', '小岑退離門邊：「我留在這裡，照你說的做。」'],
      failure: ['小岑仍握著門把：「可是隔壁的人怎麼辦？」', '小岑沒有得到明確任務，視線一直停在房門上。']
    },
    coping: {
      decisionId: 'roommate',
      safeWhy: '先承認小岑的擔心，再給她核對房號的具體工作，可同時阻止再次開門並維持合作。',
      good: '安撫情緒、阻止開門、交付一件當下可完成的小任務。',
      bad: {
        follow: '順著同伴的衝動開門。',
        ignore: '不回應同伴，自己離開可對外聯絡的位置。',
        blame: '責備同伴，卻省略安全理由與可執行的下一步。'
      }
    },
    options: {
      answer_rescuer: { text: '我立刻應聲，清楚喊出「503、兩人」，留在門內等指示。', actions: 3, tone: '果斷' },
      wait_rescuer: { text: '我先貼近門邊聽，示意小岑安靜，等對方再喊一次。', actions: 2, tone: '中立' },
      pack_rescuer: { text: '我先抓好房卡和手機，收妥東西後再回應門外。', actions: 2, tone: '果斷' },
      close_warn: { text: '我立刻關緊房門，明確請小岑退回房裡。', actions: 2, tone: '果斷' },
      peek: { text: '我拉開房門探看走廊，想先找出煙比較淡的方向。', actions: 1, tone: '中立' },
      elevator: { text: '我直接出門去搭還亮著燈的電梯，先離開五樓。', actions: 2, tone: '果斷' },
      close_only: { text: '我先把房門關緊，暫時不處理小岑的動作。', actions: 1, tone: '中立' },
      help_roommate: { text: '我說：「我知道你擔心。先別開門，陪我確認 503 房號。」', actions: 3, tone: '果斷' },
      open_together: { text: '我順著小岑的想法，陪她把門開一道縫看看。', actions: 1, tone: '中立' },
      bathroom: { text: '我不回應她，自己帶著手機進浴室等候。', actions: 2, tone: '中立' },
      warn_only: { text: '我說：「別添亂，離門遠一點。」只要求她停下。', actions: 1, tone: '果斷' },
      full_call: { text: '我立刻打 119，一次報清地址、房號、兩人受困和煙況。', actions: 2, tone: '果斷' },
      signal_only: { text: '我先在窗內揮衣呼救，請樓下的人代為報案。', actions: 2, tone: '果斷' },
      pack_first: { text: '我先翻出房卡和證件，全部拿好後再打電話。', actions: 2, tone: '果斷' },
      partial_call: { text: '我打 119，先說宿舍地址和受困人數。', actions: 2, tone: '中立' },
      seal_gap: { text: '我把門帶緊，再用手邊的布把門縫塞實。', actions: 2, tone: '果斷' },
      grab_handle: { text: '我直接握住門把拉緊，順手摸門底找漏縫。', actions: 2, tone: '果斷' },
      reopen: { text: '我把房門開一道縫，探頭確認焦味從哪裡來。', actions: 1, tone: '中立' },
      close_again: { text: '我把房門重新拉緊，退到窗邊觀察外面。', actions: 2, tone: '中立' },
      window_signal: { text: '我先看清窗外煙況，再留在窗內揮衣示意。', actions: 2, tone: '果斷' },
      climb_out: { text: '我踩上窗外架子，在外牆邊向樓下揮手。', actions: 2, tone: '果斷' },
      jump_out: { text: '我直接翻過窗台，跳往下方平台避開濃煙。', actions: 2, tone: '果斷' },
      look_window: { text: '我靠近窗內確認外面煙況，先找樓下人影。', actions: 1, tone: '中立' },
      keep_line: { text: '我再打 119 補報 503 房號，並保持這支電話暢通。', actions: 2, tone: '果斷' },
      phone_only: { text: '我關掉耗電程式、調暗螢幕，再把手機收起來。', actions: 3, tone: '果斷' },
      bathroom_phone: { text: '我帶手機進浴室關門，想在裡面重新找訊號。', actions: 2, tone: '中立' },
      keep_room: { text: '我留在房內，把不用的程式關掉以節省電量。', actions: 2, tone: '中立' },
      stay_ready: { text: '我維持房門關閉，留在房內注意可辨認的救援喊聲。', actions: 2, tone: '果斷' },
      bathroom_wait: { text: '我進浴室關門，靠牆等走廊的煙自己退去。', actions: 2, tone: '中立' },
      walk_smoke: { text: '我趁外面安靜立刻開門，沿牆去找樓梯。', actions: 2, tone: '果斷' },
      stay_still: { text: '我待在房內窗旁，仔細聽門外是否有人喊話。', actions: 2, tone: '中立' }
    },
    downhill: {
      elevator: {
        title: '電梯停在樓層之間',
        rounds: [
          {
            prompt: '轎廂停住、門打不開，緊急對講設備仍在。我先怎麼做？',
            options: [
              { text: '我按下緊急對講，報告受困和電梯位置。', actions: 2, tone: '果斷', narration: ['我按下緊急對講，清楚說明有人受困，並依設備資訊回報這部電梯的位置。', '對講接通後，我先說明人數與所在電梯，讓管理或救援人員能確認受困位置。'], why: '先建立對外聯絡，救援人員才知道哪一部電梯有人。', tip: '使用轎廂緊急對講或可用電話報位置，不自行開門。' },
              { text: '我退離電梯門，保持安靜等候設備回音。', actions: 2, tone: '中立', narration: ['我離開門縫附近，讓自己站穩，但對講設備尚未收到我的受困資訊。', '我先與門保持距離等待，轎廂情況沒有惡化，對外聯絡仍需要完成。'], why: '退離門邊能避免干擾門體，但沒有通報仍會延後定位。', tip: '站穩後立即使用緊急對講，清楚說明受困。' },
              { text: '我用手機打 119，報告受困於宿舍電梯。', actions: 2, tone: '果斷', narration: ['手機接通後，我回報宿舍電梯受困；接線員繼續詢問可辨識的位置資訊。', '我用手機說明電梯停住和受困人數，等待接線員協助確認位置與後續指示。'], why: '手機可作備援通報，但仍要提供可辨識的電梯位置。', tip: '優先使用緊急對講；無回應時再用電話通報並依指示等待。' }
            ]
          },
          {
            prompt: '救援人員已回應，要求我留在轎廂內。我接下來怎麼做？',
            options: [
              { text: '我照指示留在轎廂，持續回報人數與身體狀況。', actions: 2, tone: '果斷', narration: ['我留在轎廂內，不碰車門，並把兩人的狀況持續回報給救援人員。', '我依照對講指示等待，簡短更新受困人數和狀況，讓外面掌握轎廂內情形。'], why: '依專業人員指示等待可避免進入未知的井道或樓層空隙。', tip: '不自行脫困；維持聯絡並回報狀況。' },
              { text: '我坐穩、節省手機電量，等救援人員再聯絡。', actions: 2, tone: '中立', narration: ['我在轎廂內坐穩並降低手機耗電，保留後續聯絡能力等待下一次指示。', '我不再操作車門，先節省電量與體力，讓可用通訊維持到救援人員到達。'], why: '維持體力和通訊有助於等待，但仍要回應救援詢問。', tip: '保持可聯絡，聽到詢問時立刻回應。' },
              { text: '我提醒小岑遠離門縫，一起聽對講指示。', actions: 2, tone: '果斷', narration: ['我請小岑和門保持距離，兩人安靜聽清楚對講傳來的每一項救援指示。', '我們退離車門，確認彼此都聽得到外面回應，不再自行嘗試打開轎廂門。'], why: '讓同伴一起遵守指示可減少慌亂操作。', tip: '把注意力放在通訊和救援指令，不碰門體。' }
            ]
          }
        ],
        mitigatedTitle: '完成電梯受困待援',
        mitigatedLines: ['我沒有再碰車門，緊急對講持續連線，救援人員已知道受困電梯與人數。', '兩人留在轎廂內依指示等待，位置與狀況已回報，後續交由救援人員處理。']
      },
      jump: {
        title: '跌落後無法繼續移動',
        rounds: [
          {
            prompt: '我落在下方平台，無法自行回房。此刻先做什麼？',
            options: [
              { text: '我停止移動，用手機通報位置和受傷狀況。', actions: 2, tone: '果斷', narration: ['我不再嘗試攀爬，改用手機說明跌落位置與目前無法移動的狀況。', '我留在原處通報，清楚說明自己位於窗下平台，等待救援方確認位置。'], why: '跌落後繼續移動可能加重傷勢，也可能再次墜落。', tip: '停止攀爬，通報精確位置與身體狀況。' },
              { text: '我留在平台內側，大聲向房內和樓下呼救。', actions: 2, tone: '果斷', narration: ['我遠離平台邊緣，朝房內和樓下呼喊，讓附近的人知道我仍在這裡。', '我不再靠近外緣，持續用聲音示意位置，希望房內或樓下的人能代為通報。'], why: '留在內側可避免再次墜落，呼救有助於被定位。', tip: '能使用電話時仍應優先報出位置。' },
              { text: '我保持不動，先確認自己是否能清楚說話。', actions: 2, tone: '中立', narration: ['我先停止動作，確認意識與呼吸仍能維持，但救援方還不知道我的位置。', '我留在原處評估自己能否說話和求援，避免在不知道傷勢時勉強移動。'], why: '先停止動作是安全起點，但仍需要儘快求援。', tip: '確認能通訊後，立即報位置和傷勢。' }
            ]
          },
          {
            prompt: '救援方已接到訊息，要求我不要移動。我如何配合？',
            options: [
              { text: '我留在平台內側，持續回應救援方的詢問。', actions: 2, tone: '果斷', narration: ['我依指示留在平台內側，每次聽到詢問就回應，讓救援方持續確認意識。', '我不再移動，只以聲音或手機更新狀況，讓外面知道我仍可回應。'], why: '持續回應可協助救援方監測狀況與定位。', tip: '不要嘗試自行返回窗戶，依指示等待。' },
              { text: '我保留手機電量，約定只在被詢問時回報。', actions: 2, tone: '中立', narration: ['我把手機留在手邊並降低耗電，依約在救援方詢問時簡短更新狀況。', '我停止不必要操作，保留通訊能力，等到對方呼叫時立即回答目前狀態。'], why: '節省電量可維持聯絡，但不能錯過救援詢問。', tip: '保持手機可聽見並依約回報。' },
              { text: '我請小岑在房內向救援人員指認窗戶位置。', actions: 1, tone: '果斷', narration: ['我請房內的小岑從安全位置協助說明是哪一扇窗，自己仍留在平台內側。', '小岑在房內協助指認位置，我沒有再攀爬，等待救援人員接近平台。'], why: '由安全位置的同伴協助定位，可避免我再次移動。', tip: '同伴不要跨出窗外，只需在室內協助指認。' }
            ]
          }
        ],
        mitigatedTitle: '停止移動並完成定位',
        mitigatedLines: ['我留在平台內側，沒有再次攀爬；位置和身體狀況已由電話與房內同伴回報。', '救援方已知道我在窗下平台，我依指示保持不動，等待專業人員接近。']
      },
      climb_window: {
        title: '外牆滑落後停在低處',
        rounds: [
          {
            prompt: '我滑落後無法回到房間，外牆也沒有穩固落腳點。我怎麼做？',
            options: [
              { text: '我停止攀爬，抓穩現有支撐並立刻呼救。', actions: 2, tone: '果斷', narration: ['我不再尋找下一個落腳點，只抓穩目前支撐並大聲說明自己滑落的位置。', '我停止沿外牆移動，維持現有支撐，同時用聲音讓房內和樓下知道位置。'], why: '繼續攀爬會增加再次滑落風險。', tip: '停止移動、維持支撐並讓外界定位。' },
              { text: '我保持原姿勢，用手機報出宿舍和窗戶位置。', actions: 2, tone: '果斷', narration: ['我維持身體不動，以手機回報宿舍、樓層房號和自己位於窗外的狀況。', '我沒有再試著返回，先讓接線員知道 503 窗外有人需要專業救援。'], why: '精確通報能讓救援人員從正確位置接近。', tip: '回報房號和窗外位置，依指示等待。' },
              { text: '我先穩住呼吸，等房內有人注意到我。', actions: 1, tone: '中立', narration: ['我暫停動作並穩住呼吸，避免立刻再滑落，但外界尚未收到清楚求援。', '我先維持現有姿勢等待，沒有繼續移動；接下來仍需用聲音或電話通報。'], why: '停止動作較安全，但被動等待可能延誤定位。', tip: '能呼救或通話時，儘快讓外界知道位置。' }
            ]
          },
          {
            prompt: '房內與救援方都已聽到我。我接下來如何降低風險？',
            options: [
              { text: '我依指示維持不動，不自行嘗試回到窗內。', actions: 1, tone: '果斷', narration: ['我照救援人員要求維持姿勢，不再伸手尋找窗框或嘗試自行返回房內。', '我停止所有攀爬動作，只在被詢問時回應，等專業人員完成接近與固定。'], why: '自行返回可能造成二次滑落。', tip: '讓專業人員處理接近與固定。' },
              { text: '我簡短回報意識和疼痛狀況，保留力氣。', actions: 2, tone: '中立', narration: ['我用短句回報自己仍清醒和疼痛位置，之後保留力氣等待下一項指示。', '我不再長時間呼喊，只在需要時更新狀況，讓救援方知道我仍能回應。'], why: '精簡回報可維持聯絡並減少額外動作。', tip: '持續讓救援方掌握意識與身體狀況。' },
              { text: '我請小岑留在室內，向救援方指認這扇窗。', actions: 1, tone: '果斷', narration: ['我提醒小岑不要跨出窗外，只在房內協助救援方確認 503 的窗戶位置。', '小岑留在安全的室內指認窗戶，我則保持不動，等待外部救援接手。'], why: '同伴在室內協助可增加定位資訊而不新增受困者。', tip: '同伴不得跟著爬出，只做定位和通報。' }
            ]
          }
        ],
        mitigatedTitle: '維持支撐並等待專業救援',
        mitigatedLines: ['我停止沿外牆移動，位置已被房內同伴和救援方確認，接下來依指示保持不動。', '我沒有再次攀爬，救援人員已知道 503 窗外有人，正在接手後續處理。']
      },
      smoke: {
        title: '在濃煙中失去方向',
        rounds: [
          {
            prompt: '走廊能見度消失，我已找不到原本房門。此刻先怎麼做？',
            options: [
              { text: '我停止盲目前進，立刻用手機通報受困位置。', actions: 2, tone: '果斷', narration: ['我不再往濃煙深處移動，改用手機說明自己在五樓走廊失去方向。', '我停下腳步並撥出求援電話，清楚回報宿舍、樓層與無法辨路的狀況。'], why: '繼續前進會讓方向和退路更難確認。', tip: '停止盲目移動，通報最後可辨識位置與現況。' },
              { text: '我留在原處呼喊，請房內或救援人員回應。', actions: 1, tone: '果斷', narration: ['我不再摸索前進，改在原處持續呼喊，希望用回應聲確認房間或救援方向。', '我停在原地以聲音求援，避免在看不見的走廊裡繼續走離原本位置。'], why: '聲音可能協助定位，且比繼續亂走更能保留原位置。', tip: '能用手機時仍應同時通報，並依接線員指示。' },
              { text: '我先停下來，確認手機是否還能使用。', actions: 1, tone: '中立', narration: ['我停止移動並查看手機是否還能通話，沒有再往看不清的方向前進。', '我先保留原位檢查通訊能力，走廊狀況沒有改善，但也沒有繼續深入。'], why: '確認通訊是合理準備，但應儘快完成求援。', tip: '手機可用就立即報出樓層和失去方向的狀況。' }
            ]
          },
          {
            prompt: '接線員已知道我在五樓走廊，要求我不要再移動。我如何配合？',
            options: [
              { text: '我留在原處持續回應，等救援人員用聲音定位。', actions: 2, tone: '果斷', narration: ['我依指示不再移動，每次聽到呼喊就清楚回應，讓救援人員縮小搜尋範圍。', '我停在原地保持通話，並用聲音回應救援人員，不再靠猜測尋找出口。'], why: '固定位置和持續回應有助於救援定位。', tip: '不要再嘗試穿越濃煙，依通訊指示等待。' },
              { text: '我節省說話和手機電量，約定固定時間回應。', actions: 2, tone: '中立', narration: ['我依接線員安排減少不必要通話，在約定詢問時簡短回報自己仍能回應。', '我保留電量與體力，不再四處摸索，等待救援方下一次確認位置。'], why: '節省資源可延長聯絡，但必須遵守已約定的回報方式。', tip: '不要自行中斷聯絡安排。' },
              { text: '我告知小岑不要開門，只從房內回應位置。', actions: 1, tone: '果斷', narration: ['我透過電話提醒小岑留在房內，從安全位置回應救援方，不要為找我打開房門。', '小岑留在隔煙房內協助說明 503 位置，我則保持原地等待專業人員接近。'], why: '避免同伴為救人再次暴露於濃煙。', tip: '同伴只做通報和定位，不進入走廊。' }
            ]
          }
        ],
        mitigatedTitle: '停止深入並完成走廊定位',
        mitigatedLines: ['我沒有再往濃煙深處走，五樓走廊的受困位置已通報，救援人員正用聲音確認。', '我留在原處保持回應，小岑也留在隔煙房內，沒有再增加一名走廊受困者。']
      }
    }
  },

  'earthquake-school': {
    opening: [
      '上午上課時，我坐在教室裡，小維就在隔壁桌。椅腳忽然刮過地板，桌腳跟著滑動，窗邊連續傳來碰撞聲。老師似乎正在說話，聲音卻被整間教室的桌椅撞擊蓋住；搖晃還沒停，我得先處理眼前能控制的動作。',
      '我和小維正在教室上課，下一秒地板開始劇烈晃動，桌椅同時移位，窗邊也不斷作響。老師的聲音斷斷續續，幾乎聽不清楚；同學們都還在自己的座位附近，我必須先決定搖晃當下怎麼保護自己。'
    ],
    companions: {
      success: ['小維縮回桌下：「好，我先陪你等搖晃停。」', '小維抓住桌腳：「我留在這裡，幫你一起聽老師指示。」'],
      failure: ['小維仍盯著後門，身體已經往外移。', '小維沒有得到明確工作，又把手伸向門邊。']
    },
    coping: {
      decisionId: 'companion',
      safeWhy: '承認小維想提醒他人的心情，再給他留在桌下、一起聽指示的工作，可避免搖晃中移動。',
      good: '安撫、停止危險移動、交付聽指示的具體工作。',
      bad: { follow: '跟著同伴跑向門口。', ignore: '把同伴留在門邊而不介入。', blame: '命令或責備同伴，卻省略可執行的下一步。' }
    },
    options: {
      take_cover: { text: '我立刻趴到桌下護住頭頸，抓牢桌腳。', actions: 3, tone: '果斷' },
      use_triangle: { text: '我迅速蹲進櫃子旁的空隙，扶住櫃子。', actions: 2, tone: '果斷' },
      rush_door: { text: '我扶著桌沿站起來，直接跑向開著的教室門。', actions: 2, tone: '果斷' },
      cover_only: { text: '我縮進桌下，用雙手抱住頭頸。', actions: 2, tone: '中立' },
      reassure_peer: { text: '我說：「我知道你想提醒人。先留在桌下，陪我聽老師指示。」', actions: 3, tone: '果斷' },
      wait_peer: { text: '我不阻止他，叫他先到門邊扶住門框等候。', actions: 2, tone: '中立' },
      watch_door: { text: '我同意他的想法，招手帶他一起跑到門邊查看。', actions: 2, tone: '果斷' },
      stop_peer: { text: '我說：「別添亂，回桌下。」只要求小維停下。', actions: 1, tone: '果斷' },
      cover_aftershock: { text: '我立刻趴回桌下護頭頸，再抓牢桌腳。', actions: 3, tone: '果斷' },
      stand_by_desk: { text: '我移到櫃旁蹲低，扶著櫃子等搖晃變小。', actions: 2, tone: '中立' },
      rush_aftershock: { text: '我趁空檔站起來，直接衝出教室。', actions: 2, tone: '果斷' },
      climb_window: { text: '我翻過窗台，沿外側低處平台避開落物。', actions: 2, tone: '果斷' },
      orderly_stairs: { text: '我護住頭頸，和前隊保持距離走樓梯。', actions: 3, tone: '中立' },
      rush_stairs: { text: '我貼著扶手快步下樓，先超過前面的隊伍。', actions: 2, tone: '果斷' },
      take_elevator: { text: '我改走電梯，直接按一樓去外面集合。', actions: 2, tone: '果斷' },
      stairs_only: { text: '我跟著班級走樓梯，和前方保持距離。', actions: 2, tone: '中立' },
      avoid_wire: { text: '我繞開外牆碎片和下垂電線，走向操場空地。', actions: 2, tone: '果斷' },
      follow_wall: { text: '我貼著外牆走，沿牆繞過前方的電線。', actions: 2, tone: '中立' },
      move_wire: { text: '我直接抓住下垂電線，把它挪開替同學開路。', actions: 2, tone: '果斷' },
      join_class: { text: '我找到本班老師，回到原班位置等候。', actions: 2, tone: '中立' },
      join_other_class: { text: '我先去朋友班上，站到他們隊尾等點名。', actions: 2, tone: '中立' },
      retrieve_phone: { text: '我立刻離隊回教室拿手機，再趕回操場。', actions: 3, tone: '果斷' },
      answer_roll: { text: '我立刻應聲到場，再回報小維的位置和傷勢。', actions: 2, tone: '果斷' },
      wait_roll: { text: '我先和同學核對名單，等老師再叫一次。', actions: 2, tone: '中立' },
      go_back_after_roll: { text: '我離開隊伍去找小維，找到後再一起回報。', actions: 2, tone: '果斷' }
    },
    downhill: {
      jump_window: {
        title: '窗外跌落後無法移動',
        rounds: [
          { prompt: '我跌落在窗下，無法自行移動。現在先怎麼做？', options: [
            { text: '我停止移動，大聲呼救並說明在教室窗下。', actions: 2, tone: '果斷', narration: ['我不再嘗試起身，改用聲音說明自己在教室窗下，讓老師和同學能定位。', '我保持原處呼救，清楚喊出所在教室的窗下位置，避免在未知傷勢下再移動。'], why: '跌落後勉強移動可能加重傷勢。', tip: '保持不動並讓師長或救援人員知道位置。' },
            { text: '我護住頭頸，等待老師或同學回應。', actions: 2, tone: '中立', narration: ['我留在原處護住頭頸，沒有再攀爬；附近是否已聽到求援仍需確認。', '我先保護頭頸並停止動作，等待上方有人回應，避免再次跌落或碰撞。'], why: '保護頭頸合理，但仍需要主動讓外界定位。', tip: '能出聲時清楚呼救並說明位置。' },
            { text: '我請看見我的同學立刻通知老師和 119。', actions: 1, tone: '果斷', narration: ['我請窗邊看見我的同學不要靠近窗外，立刻把位置交給老師並通報救援。', '同學留在室內向老師說明窗下有人，我保持不動，等待專業救援接手。'], why: '由安全位置的同學代為通報，可避免新增受傷者。', tip: '同學不要翻窗，只負責通報與指認。' }
          ]},
          { prompt: '老師已知道位置並要求我不要動。我如何配合？', options: [
            { text: '我保持原姿勢，每次被詢問就回報意識與疼痛。', actions: 2, tone: '果斷', narration: ['我不再嘗試移動，只在老師詢問時說明自己仍清醒和疼痛的位置。', '我保持原姿勢持續回應，讓老師和救援人員掌握意識與身體狀況。'], why: '持續回應能幫助外界監測狀況。', tip: '依指示等待，不自行起身或攀回。' },
            { text: '我留在原處保留體力，等救援人員接近。', actions: 1, tone: '中立', narration: ['我停止不必要的動作和呼喊，保留體力，同時保持能聽見老師的詢問。', '我沒有再起身，只留意上方與周圍聲音，等待救援人員從安全路線接近。'], why: '保留體力有助於等待，但仍需回應救援方。', tip: '聽到詢問時立即回答。' },
            { text: '我請老師讓其他同學遠離窗邊，保持救援空間。', actions: 1, tone: '果斷', narration: ['我提醒老師讓同學留在室內並遠離窗邊，避免有人為查看而再次發生跌落。', '窗邊同學退開後，現場保留給師長和救援人員處理，我仍保持不動。'], why: '管制窗邊可避免次生事故和干擾救援。', tip: '由老師統一指揮，不讓同學自行靠近。' }
          ]}
        ],
        mitigatedTitle: '停止移動並完成窗下定位',
        mitigatedLines: ['我留在窗下沒有再移動，老師已掌握位置與狀況，其他同學也退離窗邊。', '救援方已接到教室與窗下位置，我依老師指示保持回應，等待專業人員接近。']
      },
      elevator: {
        title: '震後受困電梯',
        rounds: [
          { prompt: '電梯停在樓層間，門無法打開。我先怎麼做？', options: [
            { text: '我按緊急對講，報告受困人數和電梯位置。', actions: 2, tone: '果斷', narration: ['我按下轎廂緊急對講，清楚回報受困人數，並依設備資訊說明這部電梯的位置。', '對講接通後，我先讓管理或救援人員知道有人受困，再回答位置確認問題。'], why: '救援人員需要知道哪一部電梯有人。', tip: '使用緊急對講，不自行打開車門。' },
            { text: '我退離車門，先讓所有人站穩等待。', actions: 2, tone: '中立', narration: ['我請大家離開門縫並站穩，轎廂暫時沒有更多動作，但對外通報仍未完成。', '我們先穩住身體、不碰車門；下一步仍要使用緊急設備讓外界定位。'], why: '遠離門邊有幫助，但被動等待會延誤定位。', tip: '站穩後立刻用緊急對講通報。' },
            { text: '我用手機聯絡 119，說明學校電梯受困。', actions: 2, tone: '果斷', narration: ['手機接通後，我說明學校電梯停住與受困人數，等待接線員確認更精確位置。', '我用電話通報受困狀況，並依接線員問題補充校舍與電梯位置。'], why: '電話可作備援，但位置資訊必須足夠。', tip: '優先緊急對講；必要時用手機補充通報。' }
          ]},
          { prompt: '對講已回應，要求所有人留在轎廂。接下來怎麼做？', options: [
            { text: '我依指示留在轎廂，持續回報人數和身體狀況。', actions: 2, tone: '果斷', narration: ['我不碰車門，依對講要求留在轎廂，並簡短更新每個人的狀況。', '大家留在原位等待，我持續回應救援方詢問，讓外面掌握轎廂內情形。'], why: '依專業指示等待可避免進入電梯井或未知樓層空隙。', tip: '不自行脫困，維持聯絡。' },
            { text: '我讓同學坐穩並節省手機電量，安靜等待。', actions: 2, tone: '中立', narration: ['我請同學坐穩、降低不必要的手機耗電，轎廂內保持安靜等待下一次指示。', '大家不再操作車門，先保留體力和通訊能力，等救援人員完成處理。'], why: '維持秩序和通訊有助於等待。', tip: '仍要注意並回應對講詢問。' },
            { text: '我提醒同學遠離門縫，一起聽清楚救援指示。', actions: 2, tone: '果斷', narration: ['我讓所有人與門保持距離，集中聽對講內容，不讓任何人自行扳門。', '同學退離車門後一起確認指示，轎廂內沒有再出現自行脫困的動作。'], why: '共同遵守指示可降低慌亂操作。', tip: '把注意力放在對講和救援人員指令。' }
          ]}
        ],
        mitigatedTitle: '完成震後電梯待援',
        mitigatedLines: ['緊急對講已確認受困電梯與人數，大家遠離車門，依救援指示留在轎廂。', '我沒有自行開門，持續回報轎廂內狀況，後續由專業人員接手。']
      },
      wire: {
        title: '接觸下垂電線後倒地',
        rounds: [
          { prompt: '我倒在電線附近但仍能出聲，周圍同學想靠近。我先說什麼？', options: [
            { text: '我大聲叫大家別靠近，立刻通知老師和救援人員。', actions: 2, tone: '果斷', narration: ['我立刻警告同學遠離電線與我所在區域，並請他們通知老師和專業救援。', '周圍同學聽到警告後停下腳步，改由安全距離通報老師與救援人員。'], why: '電線是否仍帶電未知，旁人靠近可能造成更多傷者。', tip: '不要接觸傷者或電線，先隔離並通報專業人員。' },
            { text: '我請同學留在遠處，用聲音告訴老師我的位置。', actions: 2, tone: '中立', narration: ['我讓同學保持距離，只用聲音把我的位置傳給老師，不碰觸電線或身體。', '同學留在安全位置向老師回報，我沒有要求任何人穿越電線附近的區域。'], why: '保持距離並通報能避免同學進入可能帶電區。', tip: '由師長聯絡專業單位處理。' },
            { text: '我保持不動，提醒旁人看清電線位置再後退。', actions: 2, tone: '果斷', narration: ['我不再移動，清楚提醒同學注意下垂電線的位置並沿原路退回安全處。', '同學辨認到電線後退開，我留在原處等待具備安全條件的專業救援。'], why: '明確指出危險物可防止旁人誤入。', tip: '不要叫人徒手移線或拉動傷者。' }
          ]},
          { prompt: '老師已管制周圍並完成通報。我接下來怎麼配合？', options: [
            { text: '我維持不動，持續回應老師確認意識。', actions: 2, tone: '果斷', narration: ['我留在原處不再接觸周圍物件，聽到老師詢問時就清楚回應。', '我保持不動並持續出聲，讓老師知道我仍有意識，等待專業人員確認安全。'], why: '未知電力狀態下不應自行或由旁人搬動。', tip: '等專業人員確認斷電與現場安全。' },
            { text: '我用短句說明疼痛和能否呼吸，避免多餘動作。', actions: 2, tone: '中立', narration: ['我以短句回報疼痛位置和呼吸狀況，不做額外動作，讓老師轉告救援人員。', '我保持身體不動，只提供必要的身體狀況資訊，等待現場確認安全後處置。'], why: '必要資訊能協助救援評估，且不增加接觸風險。', tip: '不要自行起身或要求同學靠近。' },
            { text: '我提醒大家維持警戒線，不碰任何下垂線路。', actions: 1, tone: '果斷', narration: ['我再次提醒周圍同學保持距離，沒有人跨入老師劃出的警戒範圍。', '下垂電線周圍維持淨空，旁人不再嘗試靠近或移動任何線路。'], why: '持續管制可避免次生感電。', tip: '交由電力與救援專業人員處理。' }
          ]}
        ],
        mitigatedTitle: '隔離電線區並等待專業處置',
        mitigatedLines: ['同學與老師都留在安全距離，現場已通報，我持續回應並等待斷電確認。', '沒有人再碰觸下垂電線或靠近傷者，後續由專業救援與電力人員處理。']
      }
    }
  },

  'flood-low-home-draft': {
    opening: [
      '天色快暗了，我和阿哲在低窪街道旁的一樓租屋聽著大雨。外面排水口持續發出啵啵聲，巷口路燈的光在水面晃動；門外帶進一股濕泥味。阿哲捏著地下車庫的車鑰匙，視線一直往坡道方向移。',
      '我和阿哲待在一樓住家，雨點敲得窗框發響。屋外排水聲越來越明顯，巷口路面已反出路燈的水光，空氣裡也有濕泥味。阿哲翻出地下車庫的車鑰匙，擔心再晚一步，車子就會被進水困住。'
    ],
    companions: {
      success: ['阿哲握著鑰匙點頭：「好，我先留在乾的梯口。」', '阿哲退到我身邊：「車先不管，我幫你看樓梯。」'],
      failure: ['阿哲盯著車庫坡道：「現在下去也許還來得及。」', '阿哲沒有停下，車鑰匙仍緊握在手裡。']
    },
    coping: {
      decisionId: 'flood_basement',
      safeWhy: '承認阿哲擔心車子，再請他退到乾處並留意樓梯，可把注意力從財物轉回人身安全。',
      good: '安撫損失焦慮、阻止下到車庫、交付留意安全路線的工作。',
      bad: { follow: '陪同下車庫移車。', ignore: '自己留在乾處卻讓同伴下去。', blame: '責怪同伴顧車，卻省略安全的下一步。' }
    },
    options: {
      flood_power_ok: { text: '我先確認手、地板和開關區乾燥，再切斷總電源。', actions: 2, tone: '中立' },
      flood_power_myth: { text: '我立刻搬高延長線，再逐一整理所有插頭。', actions: 2, tone: '果斷' },
      flood_power_risk: { text: '我維持電器運轉，先把重要物品全部收好。', actions: 2, tone: '果斷' },
      flood_wet_panel_ok: { text: '我立刻避開電箱與積水，沿乾側退到梯口。', actions: 2, tone: '果斷' },
      flood_wet_panel_myth: { text: '我先在玄關鋪毛巾，再用拖把把進水吸乾。', actions: 2, tone: '中立' },
      flood_wet_panel_risk: { text: '我踩過積水靠近電箱，直接確認開關位置。', actions: 2, tone: '果斷' },
      flood_basement_ok: { text: '我說：「我知道你擔心車。先退到乾處，幫我留意樓梯。」', actions: 3, tone: '果斷' },
      flood_basement_myth: { text: '我不陪他下去，只叫阿哲先去車庫看一眼。', actions: 1, tone: '中立' },
      flood_basement_risk: { text: '我同意他的判斷，陪他下車庫立刻移車。', actions: 2, tone: '果斷' },
      flood_road_ok: { text: '我留在乾側，直接尋找仍可通行的樓梯。', actions: 2, tone: '果斷' },
      flood_road_myth: { text: '我站在門邊觀察，等別的車先試過積水。', actions: 2, tone: '中立' },
      flood_road_risk: { text: '我立刻開車，沿前車的路線穿過積水。', actions: 2, tone: '果斷' },
      flood_vertical_ok: { text: '我沿乾燥樓梯直接走上二樓，不再停留。', actions: 2, tone: '果斷' },
      flood_vertical_myth: { text: '我先停在半層觀察，等水勢變化後再上樓。', actions: 2, tone: '中立' },
      flood_vertical_risk: { text: '我回到門口，找東西墊高後留在一樓。', actions: 2, tone: '果斷' },
      flood_call_ok: { text: '我立刻打 119，報出地址和兩人在二樓受困。', actions: 2, tone: '果斷' },
      flood_call_myth: { text: '我先拍下水位傳給房東，等回覆後再通話。', actions: 2, tone: '中立' },
      flood_call_risk: { text: '我把積水影片貼上社群，請看到的人代為轉報。', actions: 2, tone: '果斷' },
      flood_signal_ok: { text: '我留在二樓安全窗內，立即向外回應示意。', actions: 2, tone: '果斷' },
      flood_signal_myth: { text: '我往樓下走，先確認外面是誰在喊我。', actions: 2, tone: '中立' },
      flood_signal_risk: { text: '我直接回到地面入口，準備在門口接應。', actions: 2, tone: '果斷' },
      flood_recovery_ok: { text: '我保持設備原狀，等合格電工檢查後再處理。', actions: 2, tone: '中立' },
      flood_recovery_myth: { text: '我確認插座表面乾了，就請房東先恢復供電。', actions: 2, tone: '果斷' },
      flood_recovery_risk: { text: '我直接插回延長線，測試樓下是否已經有電。', actions: 2, tone: '果斷' }
    },
    downhill: {
      flood_wet_panel_act_risk: {
        title: '積水電箱旁無法移動',
        rounds: [
          { prompt: '我已在積水電箱旁失去行動能力，阿哲仍在乾側。我先怎麼提醒他？', options: [
            { text: '我叫阿哲別靠近，沿乾側退到樓梯並立刻求援。', actions: 3, tone: '果斷', narration: ['我立刻阻止阿哲踏入積水，請他沿乾側退到樓梯並從安全位置通報救援。', '阿哲停在積水外，照我的話退往乾側梯口，沒有再靠近可能帶電的區域。'], why: '積水是否帶電未知，旁人靠近可能造成第二名傷者。', tip: '不要碰觸傷者、積水或電箱；先退到乾處通報。' },
            { text: '我叫阿哲保持距離，只用聲音確認我的狀況。', actions: 2, tone: '中立', narration: ['阿哲留在乾地，以聲音確認我仍能回應，沒有踏入電箱前的積水。', '我讓阿哲停在安全距離，周圍沒有新增接觸，但專業救援仍需立即通報。'], why: '保持距離可避免次生感電，但仍要完成求援。', tip: '在乾燥安全處撥打 119 並說明疑似感電。' },
            { text: '我請阿哲警告鄰居遠離，再請房東聯絡專業人員。', actions: 2, tone: '果斷', narration: ['阿哲在乾側阻止鄰居靠近，並請房東聯絡救援與電力專業人員處理。', '積水電箱周圍開始保持淨空，沒有人再嘗試踩水靠近或操作開關。'], why: '隔離區域能降低更多人進入可能帶電的積水。', tip: '以 119 為優先，並由專業人員確認電力安全。' }
          ]},
          { prompt: '阿哲已在乾側通報，救援方要求維持現場淨空。我如何配合？', options: [
            { text: '我保持不動，持續用聲音回應自己的意識狀況。', actions: 2, tone: '果斷', narration: ['我不再嘗試移動，只在被詢問時回應，讓乾側的阿哲轉告我的意識狀況。', '我維持原位避免更多接觸，持續出聲讓外面知道我仍能回應。'], why: '未知帶電狀態下自行或由旁人移動都可能增加危險。', tip: '等待專業人員確認斷電與接近條件。' },
            { text: '我提醒阿哲不要操作總開關，只等專業人員。', actions: 1, tone: '果斷', narration: ['我提醒阿哲不要跨水接近總開關，所有電力處置都留給到場的專業人員。', '阿哲留在乾側，沒有再碰電箱或任何浸水設備，現場持續等待救援。'], why: '濕區操作電力設備可能造成次生感電。', tip: '不要為斷電而穿越積水。' },
            { text: '我請阿哲守住乾側入口，不讓其他人靠近。', actions: 1, tone: '中立', narration: ['阿哲留在乾側入口提醒其他住戶繞開，積水與電箱附近維持淨空。', '其他人沒有再踏進一樓濕區，救援通道和危險區界線都保持清楚。'], why: '管制入口可避免更多人誤入。', tip: '由安全位置警告他人，不進入濕區。' }
          ]}
        ],
        mitigatedTitle: '隔離可能帶電的積水區',
        mitigatedLines: ['阿哲和鄰居都留在乾側，沒有人再碰電箱或積水，專業救援已接到通報。', '一樓濕區維持淨空，我持續回應意識狀況，等待斷電與安全接近確認。']
      },
      flood_basement_act_risk: {
        title: '受困進水的地下車庫',
        rounds: [
          { prompt: '回到坡道的方向已被水擋住，我和阿哲仍在車庫。我們先做什麼？', options: [
            { text: '我們放棄車輛，退離持續進水處並立刻通報位置。', actions: 3, tone: '果斷', narration: ['我和阿哲不再靠近車輛，改往較遠離進水聲的位置退開，並立刻通報受困車庫。', '我們放棄移車，先離開持續湧水的一側，用手機說明地下車庫受困位置。'], why: '財物不能優先於離開進水區與求援。', tip: '停止移車，遠離進水方向並通報精確位置。' },
            { text: '我們留在一起，先用手機確認能否通話。', actions: 2, tone: '中立', narration: ['我和阿哲沒有再分開或深入，先確認手機仍可使用，準備向外說明受困位置。', '兩人停在一起檢查通訊，沒有回到車旁；下一步仍要立即完成求援。'], why: '保持同行與確認通訊合理，但不能只停在準備階段。', tip: '手機可用就立刻通報地下車庫和可辨識位置。' },
            { text: '我們大聲呼救，請樓上住戶不要再下車庫。', actions: 2, tone: '果斷', narration: ['我們朝坡道方向呼喊受困，也警告樓上住戶別再進入持續進水的地下空間。', '聲音傳向樓上，我們提醒其他人留在高處，避免再有人為車輛走進車庫。'], why: '呼救可協助定位，也能防止更多人進入。', tip: '有通訊時仍需直接報 119。' }
          ]},
          { prompt: '通報已接通，救援方要我們留在遠離進水處的位置。我們怎麼配合？', options: [
            { text: '我們依指示留在一起，持續回報水勢與身體狀況。', actions: 2, tone: '果斷', narration: ['我和阿哲留在較遠離進水的位置，依接線員詢問簡短更新水勢與身體狀況。', '兩人沒有再往坡道或車旁移動，持續讓救援方掌握地下車庫內的變化。'], why: '固定位置和持續回報有助於救援安排。', tip: '不再嘗試穿越看不清深度的水。' },
            { text: '我們保留手機電量，約定固定時間回報。', actions: 2, tone: '中立', narration: ['我把手機留在手邊並降低耗電，依約在固定詢問時回報兩人的狀況。', '我們停止不必要通話和移動，保留電量等待救援方下一次確認。'], why: '節省電量可維持通訊，但須遵守回報安排。', tip: '不要自行中斷聯絡或改變位置。' },
            { text: '我請阿哲留意進水方向，但不要靠近查看。', actions: 1, tone: '果斷', narration: ['阿哲從現有位置留意水聲和水勢，不再靠近坡道或車輛查看。', '我們只觀察能安全看到的變化，沒有為確認水深而往進水處移動。'], why: '安全距離觀察可提供資訊，不應為觀察而再次暴露。', tip: '只回報可見變化，不探測水深。' }
          ]}
        ],
        mitigatedTitle: '放棄車輛並完成車庫定位',
        mitigatedLines: ['我和阿哲不再移車，留在一起遠離進水處，地下車庫受困位置已完成通報。', '兩人依救援指示保持原位，持續回報水勢，沒有再穿越看不清深度的積水。']
      },
      flood_road_act_risk: {
        title: '車輛停在流動積水中',
        rounds: [
          { prompt: '車已無法前進，水流正在推動車身。我先怎麼做？', options: [
            { text: '我立刻通報車輛受困位置，依接線員指示行動。', actions: 2, tone: '果斷', narration: ['我不再嘗試駕車前進，立刻通報所在巷道與車輛受困水流中的狀況。', '電話接通後，我說明車輛已停住且水流正在推動車身，等待明確救援指示。'], why: '水深和路面不可見，擅自移動可能讓車輛進入更危險位置。', tip: '先通報位置與水勢，依專業指示決定下一步。' },
            { text: '我停止加速，打開警示燈讓外界看見車輛。', actions: 2, tone: '果斷', narration: ['我不再踩油門，讓車輛停止額外動作，並以警示燈增加受困位置的可見度。', '車輛沒有再嘗試穿越積水，警示燈亮起；接下來仍需直接通報受困。'], why: '停止前進可避免駛入未知深度，但警示燈不能取代求援。', tip: '立即聯絡 119 並報位置。' },
            { text: '我和阿哲留在一起，先確認手機與車門狀況。', actions: 2, tone: '中立', narration: ['我和阿哲沒有分開，先確認手機可通話以及目前是否仍能操作車門。', '兩人保持冷靜檢查通訊和出口狀態，沒有再駕車深入；下一步需要求援指示。'], why: '確認可用通訊與出口是準備，但不應延誤通報。', tip: '不要只觀察水勢，儘快報出位置。' }
          ]},
          { prompt: '接線員已知道位置，要求我們依當下車況等待進一步指示。我們怎麼做？', options: [
            { text: '我保持通話，持續回報水位和車身變化。', actions: 2, tone: '果斷', narration: ['我依接線員要求維持聯絡，只回報看得到的水位和車身變化，不自行猜測水深。', '電話保持接通，我更新車輛是否移動與水勢狀況，讓救援方判斷後續處置。'], why: '水勢會變化，持續資訊有助於救援決策。', tip: '只描述可觀察事實，依指示行動。' },
            { text: '我讓阿哲一起聽指示，避免兩人做不同決定。', actions: 1, tone: '果斷', narration: ['我開啟讓阿哲也能聽清楚的通話方式，兩人依同一套救援指示行動。', '阿哲不再自行判斷下車或移車，我們共同聽取接線員的下一步安排。'], why: '共同接收指令可避免在壓力下各自行動。', tip: '以救援方指示為準，不跟隨旁車。' },
            { text: '我節省手機電量，保持電話可隨時回應。', actions: 2, tone: '中立', narration: ['我關閉不必要功能並把手機留在手邊，確保救援方回撥時能立刻接聽。', '我不再拍攝或上傳影片，保留通訊電量，等待下一次位置或狀況確認。'], why: '保留通訊比拍攝與上傳更重要。', tip: '不要中斷已建立的救援聯絡。' }
          ]}
        ],
        mitigatedTitle: '停止闖水並保持救援聯絡',
        mitigatedLines: ['車輛不再嘗試前進，受困位置與水勢已回報，我和阿哲依接線員指示等待。', '我保留通訊並持續說明車身與水位變化，不再跟隨其他車穿越未知積水。']
      }
    }
  },

  'metro-attack-draft': {
    opening: [
      '晚間，我和小宇站在板南線車廂裡，背靠著扶手。後方突然傳來尖叫，原本站著的人群迅速往車廂中間推移；小宇下意識轉頭想看。前方車廂的聲音較小，仍留有能夠移動的空間，我必須先判斷怎麼拉開距離。',
      '我和小宇正在板南線列車上，後方聲音忽然變得混亂，幾個人匆忙往前移動，人群也跟著擠向車廂中央。小宇站在我身旁，視線朝騷動方向轉去；前方還有一條空出的路，列車此刻仍在行駛。'
    ],
    companions: {
      success: ['小宇轉回前方：「好，我跟著你走，幫你看前面哪裡能通過。」', '小宇收起視線：「先拉開距離，我留意前面的空位。」'],
      failure: ['小宇仍回頭張望，腳步慢了下來。', '小宇停在原地，想先弄清楚後面發生什麼。']
    },
    coping: {
      decisionId: 'metro_distance',
      safeWhy: '承認小宇想確認狀況，再請他一起往前並留意安全空間，可把注意力轉向撤離。',
      good: '簡短安撫、拉開距離、交付觀察前方空間的具體工作。',
      bad: { follow: '陪同朝騷動靠近。', ignore: '自己拍攝或停留，忽略帶同伴離開。', blame: '責怪同伴好奇，卻省略安全方向。' }
    },
    options: {
      metro_distance_ok: { text: '我說：「先別回頭，跟我往前，幫我看前面空位。」', actions: 3, tone: '果斷' },
      metro_distance_myth: { text: '我留在扶手旁拍下後方，先保存現場畫面。', actions: 2, tone: '果斷' },
      metro_distance_risk: { text: '我直接朝騷動走去，想當場讓衝突停下。', actions: 2, tone: '果斷' },
      metro_intercom_ok: { text: '我用車廂對講機，清楚回報所在車廂和現況。', actions: 2, tone: '果斷' },
      metro_intercom_myth: { text: '我先把影片傳給朋友，等他看完後代為回報。', actions: 2, tone: '中立' },
      metro_intercom_risk: { text: '我立刻走回後方，大聲找其他人幫忙通報。', actions: 2, tone: '果斷' },
      metro_doors_ok: { text: '我留在扶手旁站穩，專心等停車廣播指示。', actions: 2, tone: '中立' },
      metro_doors_myth: { text: '我直接卡在車門邊，準備一開門就先出去。', actions: 2, tone: '果斷' },
      metro_doors_risk: { text: '我嘗試自行開車門，打算從軌道旁繞過。', actions: 2, tone: '果斷' },
      metro_platform_ok: { text: '我叫小宇別停，和他順著人流走到月台。', actions: 2, tone: '果斷' },
      metro_platform_myth: { text: '我停在門邊替小宇撿耳機，拿到後再離開。', actions: 2, tone: '中立' },
      metro_platform_risk: { text: '我直接擠到前排，推開較慢的人先出去。', actions: 2, tone: '果斷' },
      metro_hide_ok: { text: '我退到厚牆後，關閉手機聲音並保持安靜。', actions: 3, tone: '果斷' },
      metro_hide_myth: { text: '我靠牆打開擴音，請旁人接著向外報案。', actions: 2, tone: '果斷' },
      metro_hide_risk: { text: '我立刻擠向樓梯口，要求前方人群讓出通道。', actions: 2, tone: '果斷' },
      metro_barrier_ok: { text: '我和旁人一起用隨身包包維持安全距離。', actions: 2, tone: '中立' },
      metro_barrier_myth: { text: '我放下包包，側身往堵住的出口擠過去。', actions: 2, tone: '果斷' },
      metro_barrier_risk: { text: '我直接朝聲音走去，大聲要求對方停止。', actions: 2, tone: '果斷' },
      metro_report_ok: { text: '我在站外安全區打 110，回報站名和現場狀況。', actions: 2, tone: '果斷' },
      metro_report_myth: { text: '我先上傳影片，等轉發的人替我聯絡警方。', actions: 2, tone: '中立' },
      metro_report_risk: { text: '我立刻返回月台找站務，查清楚後再報警。', actions: 2, tone: '果斷' }
    },
    downhill: {
      metro_distance_act_risk: {
        title: '靠近騷動後失去順向退路',
        rounds: [
          { prompt: '我已落在騷動一側，前方空隙縮小。現在怎麼防守性撤離？', options: [
            { text: '我停止靠近，立刻沿仍可通行方向拉開距離。', actions: 2, tone: '果斷', narration: ['我不再朝聲音前進，轉向仍有空間的一側移動，先和騷動拉開距離。', '我停止介入，沿可通行方向離開原位置，讓自己重新接近順向人流。'], why: '靠近會增加暴露並失去安全路線。', tip: '有安全路線時先遠離，不介入或停留拍攝。' },
            { text: '我退到扶手旁站穩，先用對講設備通報。', actions: 2, tone: '中立', narration: ['我退到較穩定的位置，不再向後走，並使用附近設備說明車廂與現況。', '我停下靠近的動作，抓穩扶手後完成通報，等待司機員或行控指示。'], why: '停止接近並通報，可讓系統端掌握狀況。', tip: '回報位置後依司機員或站務人員指示。' },
            { text: '我和小宇一起退開，請他只留意前方可走空間。', actions: 2, tone: '果斷', narration: ['我帶小宇一起往安全方向退，不再回頭觀察，請他協助留意前方空位。', '兩人停止接近騷動，把注意力放在前方可通行空間，逐步拉開距離。'], why: '讓同伴有明確觀察工作可減少回頭與停留。', tip: '結伴遠離，但不為等待同伴而停在威脅側。' }
          ]},
          { prompt: '我們已退到較安靜的車廂，廣播要求留在原位等停車。我們怎麼做？', options: [
            { text: '我們抓穩扶手，依廣播留在原位等待指示。', actions: 2, tone: '中立', narration: ['我和小宇抓穩扶手，沒有再自行穿越車廂，專心等列車停妥與下一次廣播。', '兩人留在較安靜的一側，不靠近車門或騷動，依行控廣播等待。'], why: '列車仍在運行時自行移動或開門會增加風險。', tip: '依司機員與站務人員指示疏散。' },
            { text: '我保持手機靜音，準備在安全後向警方回報。', actions: 2, tone: '中立', narration: ['我關閉手機聲音並保留通訊，等到達安全區後再向警方提供站名與觀察。', '手機保持安靜可用，我不再拍攝或傳播，先依廣播完成撤離流程。'], why: '現階段先避免暴露位置並遵循疏散指令。', tip: '安全後再向 110 提供可確認資訊。' },
            { text: '我提醒小宇不要回頭，和我一起聽清廣播。', actions: 2, tone: '果斷', narration: ['我請小宇面向前方，兩人一起確認廣播內容，不再停下查看後方騷動。', '小宇把注意力轉回疏散方向，我們依同一項廣播指令等待列車停妥。'], why: '共同聽取正式指示可避免各自行動。', tip: '不要依人群傳言改變路線。' }
          ]}
        ],
        mitigatedTitle: '重新拉開距離並回到指揮流程',
        mitigatedLines: ['我和小宇停止靠近騷動，退到較安靜車廂，依廣播等待列車停妥。', '車廂位置與現況已回報，我們不再介入或拍攝，後續聽從司機員與站務指示。']
      },
      metro_doors_act_risk: {
        title: '試圖離車後停在行車區旁',
        rounds: [
          { prompt: '我沒有到達月台，列車旁的行車空間不安全。我先怎麼做？', options: [
            { text: '我停止前進，立刻用緊急設備回報所在位置。', actions: 2, tone: '果斷', narration: ['我不再沿行車區移動，立即透過可用緊急設備說明自己停在列車旁。', '我停止自行找路，先讓行控或站務知道我的位置，等待明確指示。'], why: '行車區有未知電力、列車和路線風險。', tip: '不自行沿軌道移動，立刻聯絡行控或站務。' },
            { text: '我留在原處呼喊，請車內乘客通知司機員。', actions: 2, tone: '果斷', narration: ['我沒有再往前走，改用聲音請車內乘客透過緊急設備通知司機員。', '乘客聽見後開始通報，我維持原位置，沒有繼續進入未知行車空間。'], why: '由車內乘客通報可協助行控定位。', tip: '避免靠近軌道設備，等待正式指示。' },
            { text: '我貼近列車外側停下，等待站務人員回應。', actions: 1, tone: '中立', narration: ['我停止移動並留在列車旁，沒有再嘗試穿越行車區，但尚需主動完成通報。', '我先固定位置等待，沒有沿軌道找出口；下一步仍是讓行控知道所在位置。'], why: '停止前進較安全，但被動等待可能延誤定位。', tip: '可用任何緊急通訊立即回報。' }
          ]},
          { prompt: '行控已回應，要求我保持原位等站務接近。我如何配合？', options: [
            { text: '我依指示不再移動，持續回應位置確認。', actions: 2, tone: '果斷', narration: ['我保持原位，每次聽到行控或站務詢問就回應，不再自行尋找月台方向。', '我不碰周圍設備，只持續說明位置，等待站務人員從安全路線接近。'], why: '固定位置能讓行控控制風險並安排接近。', tip: '不要因看見出口就自行移動。' },
            { text: '我讓小宇留在車內，請他依對講指示等待。', actions: 1, tone: '果斷', narration: ['我請小宇不要跟著離車，留在車內依司機員指示，避免再增加一名行車區受困者。', '小宇留在車廂內等待正式疏散，我則保持原位回應站務人員。'], why: '阻止同伴跟出可避免擴大受困。', tip: '車內乘客依廣播，不自行離車。' },
            { text: '我保持手機可聯絡，停止拍攝與上傳。', actions: 2, tone: '中立', narration: ['我把手機保留給必要通訊，不再拍攝或上傳，專心聽行控與站務指示。', '通訊保持可用，我沒有被影片或訊息分散注意，等待站務接近。'], why: '保留注意力與通訊比即時分享更重要。', tip: '只向警方或站務提供可確認資訊。' }
          ]}
        ],
        mitigatedTitle: '停止進入行車區並完成定位',
        mitigatedLines: ['我沒有再沿軌道移動，行控已掌握位置，小宇也留在車內依廣播等待。', '站務人員正從安全路線接近，我保持原位與通訊，不再自行尋找月台。']
      }
    }
  },

  'earthquake-fire-draft': {
    opening: [
      '傍晚，我到怡安租屋的大樓套房自習，房門朝向內側走道。屋裡的燈先晃了一下，桌上的水杯接著撞上書本，腳下開始連續搖動；門邊掛勾也不停作響。怡安就在房內，我們還沒離開原本的位置。',
      '我和怡安待在她租屋的套房裡，桌面突然傳出快速碰撞聲，水杯在書本旁滑動。地板左右晃起來，房門旁的掛勾也跟著擺動；這扇門通往大樓內側走道，眼前還是搖晃當下，我得先保護自己。'
    ],
    companions: {
      success: ['怡安把手收回：「好，我不開燈，幫你看前側哪裡沒有煙。」', '怡安退回來：「我跟著無煙的一側走，不碰任何開關。」'],
      failure: ['怡安的手仍停在開關旁，等我給明確回答。', '怡安想確認廚房狀況，視線一直朝有氣味的方向。']
    },
    coping: {
      decisionId: 'quakefire_gas',
      safeWhy: '承認怡安想看清楚，再阻止操作開關並請她留意無煙動線，可減少火花與深入風險。',
      good: '簡短安撫、阻止開關、交付觀察安全動線的工作。',
      bad: { follow: '照同伴要求開燈查看。', ignore: '自己深入廚房，把同伴留在原地。', blame: '責怪同伴碰開關，卻省略安全方向。' }
    },
    options: {
      quakefire_cover_ok: { text: '我立刻躲到堅固桌下護頭，抓穩桌腳。', actions: 3, tone: '果斷' },
      quakefire_cover_myth: { text: '我伸手接住滑落的杯子，再叫怡安過來幫忙。', actions: 2, tone: '果斷' },
      quakefire_cover_risk: { text: '我扶著牆直接跑向門口，叫怡安拿上鑰匙。', actions: 2, tone: '果斷' },
      quakefire_assess_ok: { text: '我留在較清楚的位置，查看煙況、人員和可用動線。', actions: 3, tone: '中立' },
      quakefire_assess_myth: { text: '我留在門邊，叫怡安走近焦味處確認。', actions: 2, tone: '中立' },
      quakefire_assess_risk: { text: '我先回房內找手機，再和怡安走出去查看。', actions: 2, tone: '果斷' },
      quakefire_gas_ok: { text: '我說：「我知道你想看清楚。先別開燈，幫我看前側無煙動線。」', actions: 3, tone: '果斷' },
      quakefire_gas_myth: { text: '我同意她的做法，請她開廚房燈查看爐子。', actions: 2, tone: '中立' },
      quakefire_gas_risk: { text: '我不回應她，自己走進廚房查清氣味來源。', actions: 2, tone: '果斷' },
      quakefire_route_ok: { text: '我走向看得清的樓梯入口，沿途持續確認煙況。', actions: 2, tone: '中立' },
      quakefire_route_myth: { text: '我直接走熟悉的內側路線，趁還認得路離開。', actions: 2, tone: '果斷' },
      quakefire_route_risk: { text: '我留在樓梯口研究舊圖，再和怡安討論方向。', actions: 2, tone: '中立' },
      quakefire_smoke_ok: { text: '我立刻退回較清楚的房內，把門帶緊隔煙。', actions: 2, tone: '果斷' },
      quakefire_smoke_myth: { text: '我留在樓梯邊等候，看看濃煙會不會變薄。', actions: 2, tone: '中立' },
      quakefire_smoke_risk: { text: '我直接貼著牆走進濃煙，摸索著往下一層。', actions: 2, tone: '果斷' },
      quakefire_after_ok: { text: '我立刻就地伏低護住頭頸，抓穩桌腳。', actions: 3, tone: '果斷' },
      quakefire_after_myth: { text: '我走到玻璃窗旁，拉怡安一起看樓下。', actions: 2, tone: '中立' },
      quakefire_after_risk: { text: '我先打亮手機，快速尋找屋內需要帶走的東西。', actions: 2, tone: '果斷' },
      quakefire_call_ok: { text: '我立刻打 119，報出地址、房號和兩人受困。', actions: 2, tone: '果斷' },
      quakefire_call_myth: { text: '我先傳訊給朋友，請他替我查看樓下動靜。', actions: 2, tone: '中立' },
      quakefire_call_risk: { text: '我繼續觀察走道煙況，和怡安一起等變化。', actions: 2, tone: '中立' }
    },
    downhill: {
      quakefire_smoke_act_risk: {
        title: '在樓梯間濃煙中失去方向',
        rounds: [
          { prompt: '前後都看不見，我也找不到原先的門。此刻先怎麼做？', options: [
            { text: '我停止深入，立刻用手機通報樓梯間受困。', actions: 2, tone: '果斷', narration: ['我不再沿牆往下摸索，立即用手機回報大樓、樓層與樓梯間失去方向。', '我停下腳步，改向 119 說明自己在濃煙樓梯間受困，等待定位指示。'], why: '繼續前進會讓退路和可呼吸環境更難確認。', tip: '停止盲目移動，通報最後可辨識位置與現況。' },
            { text: '我留在原處呼喊，請怡安不要進來找我。', actions: 2, tone: '果斷', narration: ['我不再移動，朝後方呼喊怡安留在隔煙房內，不要再進入樓梯間。', '我用聲音示意自己仍在樓梯間，同時阻止怡安為找我進入同一片濃煙。'], why: '阻止同伴進入可避免增加受困者。', tip: '同伴應留在可隔煙處通報和協助定位。' },
            { text: '我先停下來確認手機是否仍能通話。', actions: 1, tone: '中立', narration: ['我停止移動並查看手機訊號，沒有再深入，但救援方尚未收到受困位置。', '我先保留原位確認通訊能力，樓梯間仍看不清；下一步需要立刻完成求援。'], why: '確認通訊合理，但不能停留在準備階段。', tip: '手機可用就立刻撥 119 並報位置。' }
          ]},
          { prompt: '119 已接通，要求我保持原位並持續回應。我如何配合？', options: [
            { text: '我不再移動，持續用聲音和電話回應定位。', actions: 2, tone: '果斷', narration: ['我依指示停在原處，每次聽到詢問就回答，讓救援人員逐步確認樓梯間位置。', '我不再靠猜測找路，保持通話與聲音回應，等待專業人員接近。'], why: '固定位置和持續回應有助於定位。', tip: '不要再次穿越濃煙或自行改變樓層。' },
            { text: '我請怡安留在房內，向救援方回報房號和門的位置。', actions: 1, tone: '果斷', narration: ['怡安留在隔煙房內，向救援方說明房號和我最後離開的門口位置。', '她沒有走進濃煙，只從安全位置補充定位資訊，我則維持原位回應。'], why: '安全位置的同伴可提供最後可辨識位置。', tip: '同伴只做通報，不進樓梯間尋人。' },
            { text: '我保留手機電量，依約在被詢問時簡短回報。', actions: 2, tone: '中立', narration: ['我降低不必要耗電，手機留在手邊，依接線員詢問簡短回報意識與呼吸狀況。', '我不再使用手機做其他事，只保留救援聯絡，等待下一次位置確認。'], why: '節省電量可延長聯絡，但必須遵守回報安排。', tip: '不要自行掛斷已建立的救援通話。' }
          ]}
        ],
        mitigatedTitle: '停止深入並完成樓梯間定位',
        mitigatedLines: ['我沒有再往濃煙裡走，樓梯間受困位置已通報，怡安也留在隔煙房內。', '我維持原位和電話回應，救援方正依房號與最後可辨識門口資訊接近。']
      }
    }
  }
};

// Counts are hand-annotated visible actions, not the number of engine steps.
// Each decision deliberately mixes shorter and longer action sequences so the
// safest answer cannot be inferred from the action badge alone.
const actionBalance = {
  'fire-dorm': {
    answer_rescuer: 3, wait_rescuer: 2, pack_rescuer: 4,
    close_warn: 2, peek: 1, elevator: 3, close_only: 1,
    help_roommate: 3, open_together: 4, bathroom: 2, warn_only: 1,
    full_call: 2, signal_only: 1, pack_first: 3, partial_call: 2,
    seal_gap: 2, grab_handle: 1, reopen: 3, close_again: 2,
    window_signal: 2, climb_out: 3, jump_out: 2, look_window: 1,
    keep_line: 2, phone_only: 3, bathroom_phone: 2, keep_room: 1,
    stay_ready: 2, bathroom_wait: 1, walk_smoke: 3, stay_still: 1
  },
  'earthquake-school': {
    take_cover: 3, use_triangle: 2, rush_door: 4, cover_only: 1,
    reassure_peer: 3, wait_peer: 4, watch_door: 2, stop_peer: 1,
    cover_aftershock: 2, stand_by_desk: 1, rush_aftershock: 3, climb_window: 2,
    orderly_stairs: 2, rush_stairs: 3, take_elevator: 1, stairs_only: 2,
    avoid_wire: 2, follow_wall: 1, move_wire: 3,
    join_class: 2, join_other_class: 1, retrieve_phone: 3,
    answer_roll: 2, wait_roll: 1, go_back_after_roll: 3
  },
  'flood-low-home-draft': {
    flood_power_ok: 2, flood_power_myth: 1, flood_power_risk: 3,
    flood_wet_panel_ok: 2, flood_wet_panel_myth: 1, flood_wet_panel_risk: 3,
    flood_basement_ok: 3, flood_basement_myth: 4, flood_basement_risk: 2,
    flood_road_ok: 2, flood_road_myth: 1, flood_road_risk: 3,
    flood_vertical_ok: 2, flood_vertical_myth: 1, flood_vertical_risk: 3,
    flood_call_ok: 2, flood_call_myth: 1, flood_call_risk: 3,
    flood_signal_ok: 2, flood_signal_myth: 1, flood_signal_risk: 3,
    flood_recovery_ok: 2, flood_recovery_myth: 1, flood_recovery_risk: 3
  },
  'metro-attack-draft': {
    metro_distance_ok: 2, metro_distance_myth: 4, metro_distance_risk: 1,
    metro_intercom_ok: 2, metro_intercom_myth: 1, metro_intercom_risk: 3,
    metro_doors_ok: 2, metro_doors_myth: 1, metro_doors_risk: 3,
    metro_platform_ok: 2, metro_platform_myth: 1, metro_platform_risk: 3,
    metro_hide_ok: 2, metro_hide_myth: 1, metro_hide_risk: 3,
    metro_barrier_ok: 2, metro_barrier_myth: 1, metro_barrier_risk: 3,
    metro_report_ok: 2, metro_report_myth: 1, metro_report_risk: 3
  },
  'earthquake-fire-draft': {
    quakefire_cover_ok: 2, quakefire_cover_myth: 1, quakefire_cover_risk: 3,
    quakefire_assess_ok: 2, quakefire_assess_myth: 1, quakefire_assess_risk: 3,
    quakefire_gas_ok: 3, quakefire_gas_myth: 4, quakefire_gas_risk: 2,
    quakefire_route_ok: 2, quakefire_route_myth: 1, quakefire_route_risk: 3,
    quakefire_smoke_ok: 2, quakefire_smoke_myth: 1, quakefire_smoke_risk: 3,
    quakefire_after_ok: 2, quakefire_after_myth: 1, quakefire_after_risk: 3,
    quakefire_call_ok: 2, quakefire_call_myth: 1, quakefire_call_risk: 3
  }
};

for (const [packId, optionActions] of Object.entries(actionBalance)) {
  for (const [optionId, actions] of Object.entries(optionActions)) {
    module.exports[packId].options[optionId].actions = actions;
  }
}

Object.assign(module.exports['fire-dorm'].options.close_only, {
  text: '我把房門關緊，接著站在門邊觀察小岑。'
});
Object.assign(module.exports['fire-dorm'].options.warn_only, {
  text: '我叫小岑離門遠一點，接著站在原地看她反應。'
});
Object.assign(module.exports['earthquake-school'].options.stop_peer, {
  text: '我叫小維回桌下，接著待在原位看他反應。'
});
Object.assign(module.exports['flood-low-home-draft'].options.flood_basement_myth, {
  text: '我叫阿哲拿鑰匙、下樓、查看車位，再回來告訴我。'
});
Object.assign(module.exports['flood-low-home-draft'].options.flood_vertical_ok, {
  text: '我沿乾燥樓梯走上二樓，和阿哲留在高處。'
});

const textBalance = {
  'fire-dorm': {
    answer_rescuer: '我立刻應聲，喊出「503、兩人」，留在門內等指示。',
    wait_rescuer: '我貼近門邊聽，示意小岑安靜，等對方再喊後回應。',
    pack_rescuer: '我抓好房卡和手機，收妥桌上物品，再回應門外。',
    help_roommate: '我說：「我知道你擔心。先別開門，陪我確認 503。」',
    open_together: '我拿起手機、走到門邊、開一道縫，再陪她探看。',
    bathroom: '我轉身離開小岑，帶著手機進浴室關門等候。',
    warn_only: '我喝令小岑退回房內角落，接著看她反應。',
    full_call: '我打 119，報清地址、房號、受困人數和煙況。',
    signal_only: '我留在窗內揮衣呼救，請樓下的人代為報案。',
    pack_first: '我翻出房卡、收好證件，再拿起手機準備報案。',
    partial_call: '我打 119，先說宿舍地址和受困人數再等詢問。',
    keep_line: '我再打 119 補報 503，並保持這支電話暢通。',
    phone_only: '我關掉程式、調暗螢幕，再把手機收進口袋。',
    bathroom_phone: '我帶手機進浴室關門，接著重新尋找訊號。',
    keep_room: '我留在房內，把手機程式關掉後收進口袋。',
    stay_ready: '我關著房門留在房內，注意可辨認的救援喊聲。',
    bathroom_wait: '我進浴室關門，靠牆等待走廊煙霧自行散去。',
    walk_smoke: '我立刻開門、走進煙裡，再沿牆尋找樓梯。',
    stay_still: '我留在窗旁，仔細聽門外是否出現救援喊聲。'
  },
  'earthquake-school': {
    cover_only: '我縮進桌下抱住頭頸，留在原處。',
    reassure_peer: '我說：「我知道你想提醒人。留在桌下，幫我聽指示。」',
    wait_peer: '我叫小維起身、走到門邊、扶住門框，再等候回應。',
    watch_door: '我同意他的想法，帶他一起到門邊查看走廊。',
    stop_peer: '我喝令小維回到桌下，接著觀察他的反應。'
  },
  'flood-low-home-draft': {
    flood_power_myth: '我立刻把延長線搬到桌上，覺得這樣就夠了。',
    flood_power_risk: '我維持電器運轉、收好物品，再搬開地面電線。',
    flood_wet_panel_myth: '我先在玄關鋪毛巾，等它吸水。',
    flood_wet_panel_risk: '我踩過積水、靠近電箱，再伸手確認開關。',
    flood_basement_myth: '我叫阿哲拿鑰匙、下樓、查看車位，再回來報告。',
    flood_basement_risk: '我同意他的判斷，陪他下樓並立刻移車。',
    flood_road_myth: '我站在門邊，等別車試水。',
    flood_road_risk: '我發動車子、跟上前車，再穿過積水路段。',
    flood_vertical_myth: '我停在半層，繼續觀察水勢。',
    flood_vertical_risk: '我回到門口、搬來椅子，再站上去留在一樓。',
    flood_call_myth: '我先拍下水位傳給房東，等他的回覆。',
    flood_call_risk: '我拍下積水、貼上社群，再請網友代為轉報。',
    flood_signal_myth: '我往樓下走，查看喊聲來源。',
    flood_signal_risk: '我走回地面、打開入口，再站在門邊接應。',
    flood_recovery_myth: '我看插座表面乾了，就請房東恢復供電。',
    flood_recovery_risk: '我插回延長線、接上電器，再打開開關測試。'
  },
  'metro-attack-draft': {
    metro_distance_myth: '我拿出手機、靠近後方、拍下畫面，再大聲詢問。',
    metro_distance_risk: '我直接朝騷動走去，想當面要求眾人停下。',
    metro_intercom_myth: '我把影片傳給朋友，等他回覆。',
    metro_intercom_risk: '我走回後方、呼喊旁人，再請他們代為通報。',
    metro_doors_myth: '我站到車門邊，等待開門。',
    metro_doors_risk: '我拉動車門、踏向外側，再沿軌道旁移動。',
    metro_platform_myth: '我停在門邊替小宇撿耳機，再一起離開。',
    metro_platform_risk: '我擠向前排、推開人群，再搶先走出車門。',
    metro_barrier_myth: '我放下包包，往出口縫隙擠。',
    metro_barrier_risk: '我走向聲音、靠近現場，再大聲要求停止。',
    metro_report_myth: '我上傳影片，等轉發者替我聯絡警方。',
    metro_report_risk: '我返回月台、尋找站務，再查問現況後報警。'
  },
  'earthquake-fire-draft': {
    quakefire_assess_myth: '我留在門邊，叫怡安走近焦味處仔細查看。',
    quakefire_assess_risk: '我回房找手機、走出房門，再和怡安查看來源。',
    quakefire_gas_myth: '我同意她的做法，請她走進廚房、開燈、查看爐子。',
    quakefire_gas_risk: '我離開怡安，自己走進廚房查清氣味來源。',
    quakefire_route_myth: '我走熟悉的內側路線，想趁早離開大樓。',
    quakefire_route_risk: '我留在樓梯口、研究舊圖，再和怡安討論方向。',
    quakefire_smoke_myth: '我留在樓梯邊，等待濃煙變薄。',
    quakefire_smoke_risk: '我貼牆走進濃煙、摸索方向，再走向下一層。',
    quakefire_call_myth: '我傳訊給朋友，等他查看樓下動靜。',
    quakefire_call_risk: '我觀察走道、和怡安討論，再留在原處等變化。'
  }
};

for (const [packId, optionTexts] of Object.entries(textBalance)) {
  for (const [optionId, optionText] of Object.entries(optionTexts)) {
    module.exports[packId].options[optionId].text = optionText;
  }
}

const finalTextTuning = {
  'fire-dorm': {
    open_together: '我拿起手機、走到門邊、開一道縫，再陪她向外探看。',
    bathroom: '我轉身離開小岑，帶著手機進浴室關門等候，想避開爭執。',
    warn_only: '我喝令小岑退回房內角落，接著看她反應，等她照做。',
    phone_only: '我關掉程式、調暗螢幕，再把手機收進口袋等待消息。',
    bathroom_phone: '我帶手機進浴室關門，接著重新尋找訊號並等候。',
    keep_room: '我留在房內，把手機程式關掉後收進口袋等待。'
  },
  'earthquake-school': {
    cover_only: '我縮進桌下抱住頭頸，留在原處等候。',
    wait_peer: '我叫小維起身、走到門邊、扶住門框，再等候老師回應。',
    watch_door: '我同意他的想法，帶他一起到門邊查看走廊情況。',
    stop_peer: '我喝令小維回到桌下，接著觀察他的後續反應。'
  },
  'flood-low-home-draft': {
    flood_wet_panel_myth: '我先在玄關鋪毛巾，等它慢慢吸收進水。',
    flood_basement_myth: '我叫阿哲拿鑰匙、穿鞋、下樓、查看車位，再回來報告。',
    flood_basement_risk: '我同意他的判斷，陪他下樓並立刻把車開走。',
    flood_road_myth: '我站在門邊觀察，等別車先試水。',
    flood_vertical_myth: '我停在半層原地，繼續觀察水勢變化。',
    flood_call_myth: '我先拍下水位傳給房東，留在原地等他的回覆。',
    flood_call_risk: '我拍下積水、貼上社群，再請網友代為轉報消息。',
    flood_signal_myth: '我往樓下走，查看外面喊聲來源。',
    flood_signal_risk: '我走回地面、打開入口，再站在門邊接應來人。'
  },
  'metro-attack-draft': {
    metro_intercom_myth: '我把影片傳給朋友，留在原地等他回覆。',
    metro_intercom_risk: '我走回後方、呼喊旁人，再請他們代為完成通報。',
    metro_doors_myth: '我站到車門旁邊，留在原地等待開門。',
    metro_doors_risk: '我拉動車門、踏向外側，再沿著軌道旁邊移動。',
    metro_barrier_myth: '我放下包包，往前方出口縫隙擠。',
    metro_report_myth: '我上傳影片，留在站外等轉發者替我聯絡警方。',
    metro_report_risk: '我返回月台、尋找站務，再查問現況後決定報警。'
  },
  'earthquake-fire-draft': {
    quakefire_gas_myth: '我同意她的做法，請她走進廚房、打開電燈、查看爐子情況。',
    quakefire_gas_risk: '我離開怡安，自己走進廚房仔細查清氣味來源。',
    quakefire_smoke_myth: '我留在樓梯邊原地，等待濃煙逐漸變薄。',
    quakefire_call_myth: '我傳訊給朋友，留在房內等他查看樓下動靜。',
    quakefire_call_risk: '我觀察走道、和怡安討論，再留在原處等待變化。'
  }
};

for (const [packId, optionTexts] of Object.entries(finalTextTuning)) {
  for (const [optionId, optionText] of Object.entries(optionTexts)) {
    module.exports[packId].options[optionId].text = optionText;
  }
}

const blindTestTuning = {
  'fire-dorm': {
    pack_rescuer: '我抓好房卡和手機，收妥桌上物品，再回應門外人員。',
    bathroom: '我轉身離開小岑，帶著手機進浴室關門先等候，想避開爭執。',
    pack_first: '我翻出房卡、收好證件，再拿起手機準備稍後報案。',
    phone_only: '我關掉程式、調暗螢幕，再把手機收進口袋安靜等待消息。',
    keep_room: '我留在房內，把手機程式關掉後收進口袋等待消息。',
    bathroom_wait: '我進浴室關門，靠牆安靜等待走廊煙霧自行散去。'
  },
  'earthquake-school': {
    cover_only: '我縮進桌下抱住頭頸，停在原處。',
    wait_peer: '我叫小維起身、走到門邊、扶住門框，再等候老師明確回應。',
    stop_peer: '我喝令小維回到桌下，接著觀察他的反應。',
    move_wire: '我直接抓住下垂電線，把它挪開替同學清出道路。',
    go_back_after_roll: '我離開隊伍去找小維，找到後再一起回來回報。'
  },
  'flood-low-home-draft': {
    flood_power_risk: '我維持電器運轉、收好物品，再搬開地面的電線。',
    flood_wet_panel_risk: '我踩過積水、靠近電箱，再伸手確認總開關。',
    flood_basement_myth: '我叫阿哲拿鑰匙、穿鞋、下樓、查看車位，再回來向我報告。',
    flood_basement_risk: '我同意他的判斷，陪他下樓並立刻把車開到外面。',
    flood_call_risk: '我拍下積水、貼上社群，再請網友代為轉報現場消息。',
    flood_signal_myth: '我往樓下走，仔細查看外面喊聲來源。',
    flood_recovery_risk: '我插回延長線、接上電器，再打開總開關測試。'
  },
  'earthquake-fire-draft': {
    quakefire_assess_myth: '我留在門邊，叫怡安走近焦味處查看情況。',
    quakefire_assess_risk: '我回房找手機、走出房門，再和怡安仔細查看來源。',
    quakefire_gas_myth: '我同意她的做法，請她走進廚房、打開電燈、仔細查看爐子情況。',
    quakefire_gas_risk: '我離開怡安，自己走進廚房仔細查清楚氣味來源。',
    quakefire_route_risk: '我留在樓梯口、研究舊圖，再和怡安反覆討論方向。',
    quakefire_call_risk: '我觀察走道、和怡安討論，再留在原處繼續等待變化。'
  }
};

for (const [packId, optionTexts] of Object.entries(blindTestTuning)) {
  for (const [optionId, optionText] of Object.entries(optionTexts)) {
    module.exports[packId].options[optionId].text = optionText;
  }
}

const lastBlindTestAdjustments = {
  'fire-dorm': {
    pack_first: '我翻出房卡、收好證件，再拿起手機準備晚點報案。'
  },
  'earthquake-school': {
    cover_only: '我縮進桌下抱住頭頸，先停在原處。',
    stop_peer: '我喝令小維回到桌下，接著留在原地觀察他的反應。',
    follow_wall: '我貼著外牆慢慢走，沿牆繞過前方的電線。'
  },
  'flood-low-home-draft': {
    flood_basement_risk: '我同意他的判斷，陪他下樓並立刻把車開到屋外。'
  },
  'earthquake-fire-draft': {
    quakefire_gas_myth: '我同意她的做法，請她走進廚房、打開電燈、仔細查看整個爐子情況。',
    quakefire_gas_risk: '我離開怡安，自己走進廚房仔細查清楚氣味的來源位置。',
    quakefire_route_myth: '我走熟悉的內側路線，想趁早直接離開大樓。'
  }
};

for (const [packId, optionTexts] of Object.entries(lastBlindTestAdjustments)) {
  for (const [optionId, optionText] of Object.entries(optionTexts)) {
    module.exports[packId].options[optionId].text = optionText;
  }
}

module.exports['fire-dorm'].options.pack_first.text =
  '我翻出房卡、收好證件，再拿起手機，準備稍後報案。';
module.exports['earthquake-school'].options.watch_door.text =
  '我同意他的想法，帶他一起到門邊查看走廊的情況。';
module.exports['flood-low-home-draft'].options.flood_basement_risk.text =
  '我同意他的判斷，陪他下樓並立刻把車開到戶外空地。';
module.exports['earthquake-fire-draft'].options.quakefire_gas_risk.text =
  '我離開怡安，自己走進廚房仔細查清楚氣味的確切來源位置。';

// The engine displays only one variant at a time.  Keep every standalone beat
// long enough to read as a complete moment rather than a terse status toast.
const openingTails = [
  '我知道現在每個選擇都可能改變我和身邊人的安全，必須先看清楚眼前線索，再決定下一個動作。',
  '我提醒自己不要被第一個念頭帶著走，要先確認周遭變化，再做出能讓自己和同伴更安全的選擇。'
];
const narrationTails = [
  '我把注意力放回眼前可控的下一步，也持續留意身邊是否出現新的危險。',
  '我先穩住呼吸，確認這個動作完成後，再根據現場變化決定下一步。'
];

for (const pack of Object.values(module.exports)) {
  pack.opening = pack.opening.map((line, index) =>
    line.length < 100 ? `${line}${openingTails[index % openingTails.length]}` : line
  );

  for (const downhill of Object.values(pack.downhill)) {
    downhill.rounds.forEach((round, roundIndex) => {
      round.options.forEach((option, optionIndex) => {
        option.narration = option.narration.map((line, variantIndex) =>
          line.length < 40
            ? `${line}${narrationTails[(roundIndex + optionIndex + variantIndex) % narrationTails.length]}`
            : line
        );
      });
    });
    downhill.mitigatedLines = downhill.mitigatedLines.map((line, index) =>
      line.length < 40 ? `${line}${narrationTails[index % narrationTails.length]}` : line
    );
  }
}
