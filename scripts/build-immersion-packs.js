'use strict';

const fs = require('node:fs');
const path = require('node:path');
const { execFileSync } = require('node:child_process');
const { createHash } = require('node:crypto');
const content = require('./immersion-content');
const downhillOptions = require('./immersion-downhill-options');
const { createRuntime } = require('../web-pwa/choice-runtime');

const prefix = 'web-pwa/scenarios/choice/';
const baseline = process.argv[2];
if (!baseline || !/^[a-f0-9]{7,40}$/i.test(baseline)) throw Error('指定產生時用的基線 Git 版本。');
const read = name => JSON.parse(execFileSync('git', ['show', baseline + ':' + name], { encoding: 'utf8' }));
const write = (name, data) => fs.writeFileSync(path.resolve(__dirname, '..', name), JSON.stringify(data, null, 2) + '\n');
const sha = name => createHash('sha256').update(fs.readFileSync(path.resolve(__dirname, '..', name))).digest('hex');
const authored = read('online-coach/test/step51b-option-audit.json');
const catalog = read(prefix + 'manifest.json');
const vectors = read(prefix + 'test-vectors.json');
const always = { always: true };
const elevatorSource = {id:'elevator-assistance',title:'花蓮縣消防局：電梯受困的通報方式與應變',
  url:'https://www.hlcfd.gov.tw/News_Content.aspx?n=5624&s=104953'};
const openings = {
  'fire-dorm': [
    '晚上十一點，我和同校的室友小岑都還在宿舍 A 棟五樓 503 室。我剛放下手邊的東西，走廊上的警報就一聲接一聲響起，焦味從半開的門縫飄進來。門外的走道很快變得灰暗，原本看得清的牆角只剩一片影子。小岑站在門邊，手還靠著門把，轉過臉來看我。',
    '深夜，我在 A 棟五樓的 503 宿舍房裡和室友小岑說話。走廊的警報猛然響起，聲音隔著半開的門板傳進來，尖得讓我一時聽不清她在說什麼。門外灰煙把走廊的燈光遮得模糊，空氣裡多了一股嗆鼻的焦味。小岑還站在房門旁，視線一直往外，手停在門把附近。',
  ],
  'earthquake-school': [
    '上午上課，我坐在教室裡抄講義，同班的小維就在我隔壁。椅腳突然刮過地板，桌面上的東西也跟著往一側滑動，我這才感覺腳下正一陣一陣地晃。老師的聲音剛傳過來，就被桌椅碰撞和窗邊的聲音蓋掉。小維轉頭看我，前後幾排的同學還來不及離開座位。',
    '上午第二節課，我和同班的小維坐在相鄰的桌子旁。原本只聽得見老師的聲音，腳下卻忽然一晃，桌椅碰撞的聲音由後排一路傳到窗邊。我捏著桌緣，感覺它在指尖下移動，才發現整間教室都在搖。老師還在前面說話，小維就在我身旁，周圍同學都還在座位附近。',
  ],
  'flood-low-home-draft': [
    '天快黑了，我和合租的阿哲還待在低窪街道旁的一樓住家。大雨敲得窗框喀喀響，外頭的排水口也不時冒出水聲，巷口路燈在水上抖成幾條光線。我走到玄關旁，聞見從門外飄來的濕泥味，屋內這側目前還是乾的。阿哲在我旁邊攥著車庫鑰匙，目光一直停在坡道入口。',
    '傍晚下起大雨，我和阿哲剛好都在合租處的一樓。雨點沿著窗框落成一串細響，門外的水聲卻比平常近，巷口路燈照出一片晃動的反光。我站在乾燥的地板上，門外帶進一點濕泥味，光看水面分不出那裡到底有多深。阿哲從身上翻出鑰匙，擔心停在地下車庫的車子。',
  ],
  'metro-attack-draft': [
    '晚上回家，我和朋友小宇站在板南線車廂裡，背靠著扶手，腳下感覺得到列車在移動。後方忽然傳來一聲呼喊，幾個乘客往前擠，原本站在走道中間的人也開始讓開。我朝前方看，車廂之間還留著一段能走動的空間。小宇就在我左邊，身體往前移了半步，視線仍朝著後方。',
    '晚上搭車回去，我和小宇站在板南線列車裡，離扶手一步遠。我本來聽著輪聲，後方忽然有呼喊和急促的腳步聲，一些人匆忙往前，聲音在車廂裡混成一片。車還在走，前方車廂仍有能移動的空間。小宇靠近我站著，原本握著扶手的那隻手鬆了一下，他轉過頭想看發生什麼事。',
  ],
  'earthquake-fire-draft': [
    '傍晚，我到同學怡安租住的套房一起自習，房門外是這棟樓的內側走道。燈光忽然晃過桌面，水杯撞上書本，我的腳接著感到地板不停地左右搖動。我聽見門邊掛勾急促敲打，杯底也沿著桌子滑出一陣細聲。怡安就在我旁邊，兩個人都還留在桌邊，走道和門口在我們視線前方。',
    '傍晚，我把講義攤在同學怡安租屋處的桌上，和她一起趕作業。套房的門通往大樓內側走道，門邊的掛勾忽然左右亂響，水杯緊接著碰到書本。我感覺椅子在腳下滑了一下，才發現地板正一陣一陣地晃。怡安的手還停在桌面，我看見門和桌子間的距離沒有變，眼前卻一直晃動。',
  ],
};
const polishedOptions = {
  answer_rescuer:'我立刻高聲應答：「503、兩人」，留在門內等指示。',
  pack_rescuer:'我先抓好房卡和手機，收妥桌上物品，再回應門外人員。',
  close_warn:'我立刻把房門關緊，明確請小岑退回房裡。',
  help_roommate:'我說：「我知道你擔心。先別開門，陪我確認房號。」',
  open_together:'我拿起手機、走到門邊、開一道縫，再靠近陪她向外探看。',
  bathroom:'我轉身帶著手機進浴室關門，想先冷靜避開爭執。',
  signal_only:'我留在窗內大力揮衣，請樓下的人代為通報。',
  full_call:'我打 119，報清宿舍地址、房號、人數及煙況。',
  seal_gap:'我把房門重新拉緊，再拿手邊的布塞實門縫。',
  grab_handle:'我握住門把拉緊，順手摸門底找漏縫。',
  keep_line:'我再打 119 補報 503 房號，並保持電話暢通。',
  flood_power_risk:'我維持電器運轉、收好物品，再把地上的電線搬開。',
  flood_wet_panel_risk:'我踩過門口積水、靠近電箱，再伸手確認總開關。',
  flood_basement_myth:'我讓阿哲帶鑰匙去查看，自己先整理背包、拿手機等他。',
  flood_road_myth:'我站在門邊仔細觀察，讓前面的車先試水。',
  flood_road_risk:'我發動車子、跟上前車，再穿過有積水的路段。',
  flood_vertical_risk:'我折回玄關、搬來高椅，再站上去留在一樓。',
  flood_recovery_myth:'我看插座表面已經乾了，就請房東恢復供電。',
  flood_recovery_risk:'我插回延長線、接上電器，再打開總開關測試。',
  metro_barrier_myth:'我放下手上包包，側身往前方的出口縫隙擠。',
  quakefire_cover_myth:'我伸手接住杯子，再叫怡安一起過來。',
  quakefire_gas_risk:'我扔下手上的東西，自己先走進那間廚房查看氣味的確切來源。',
  quakefire_call_myth:'我傳訊給朋友，留在房內等他到樓下看。',
  quakefire_call_risk:'我直接查看走道、和怡安討論，再照原計畫等候。',
};
const length = value => [...value.replace(/[\s\p{P}]/gu, '')].length;
const closing = {
  fire: ['我仔細分辨傳來的聲音，忍住一口氣就做完所有事的衝動，把注意力拉回眼前。', '我順著眼前的光線和聲音找線索，手停了片刻，把注意力收回現在能確定的事。'],
  earthquake: ['我聽著近處的聲音，注意手腳碰到的地方，一時不敢讓視線離開眼前。', '周圍的聲音一時分不清遠近，我把注意力拉回身邊能確認的地方。'],
  flood: ['潮濕的空氣貼著皮膚，我停了一拍，想分辨剛才聽見的聲音來自哪裡。', '我循著眼前的光影分辨近處的輪廓，空氣裡那股濕冷一直散不去。'],
  manmade: ['我留意近處和遠處傳來的聲音，試著分辨眼前能確認的動靜。', '我聽著周遭的聲音，視線稍停了一下，努力看清眼前的變化。'],
  earthquake_fire: ['我聽著近處的聲音，肩膀繃得發緊，注意力仍留在眼前能確認的範圍。', '光線打在近處的輪廓上，我把注意力拉回腳邊和身旁傳來的聲音。'],
};
const sensory = /響|聲|聽|氣味|焦味|聞|冷|熱|燙|溫|光|影|滑|觸|刺|濕|灰|顫|緊|抖/u;
const note = {
  earthquake_school: ['小維壓低聲音：「桌腳還在晃，我們待在這裡。」', '我聽見小維低聲說：「桌腳還在動。」'],
  drill_fire_dorm: ['小岑往門底看了一眼：「這邊好像還在冒煙。」', '我聽見小岑指著門底說：「這裡還看得到煙。」'],
  flood_low_home_draft: ['阿哲指向樓上：「那一階還沒濕，樓梯能走。」', '我聽見阿哲提醒：「樓梯往上的幾階還是乾的。」'],
};
const simulatedInjuries = {
  'fire-dorm': {
    jump:['fall_platform','墜落後疑似四肢傷勢','MODERATE'],
    climb_window:['fall_outside','外牆滑落後疑似挫傷','MODERATE'],
    smoke:['smoke_breath','濃煙吸入後呼吸不適','MODERATE'],
  },
  'earthquake-school': {
    jump_window:['fall_school','墜落後疑似四肢傷勢','MODERATE'],
    wire:['power_contact','感電後需醫療評估','MODERATE'],
  },
  'flood-low-home-draft': {
    flood_wet_panel_act_risk:['flood_electric_contact','感電後需醫療評估','MODERATE'],
  },
  'earthquake-fire-draft': {
    quakefire_smoke_act_risk:['smoke_stairwell','濃煙吸入後呼吸不適','MODERATE'],
  },
};
const secondPrompts = {
  'fire-dorm': {
    elevator:'轎廂仍停在樓層之間，聲音隔著門板傳來。我接下來怎麼做？',
    jump:'平台上沒人能直接靠過來，樓下偶爾傳來人聲。我接下來怎麼做？',
    climb_window:'外側的支撐仍不穩，室內還有聲音。我接下來怎麼做？',
    smoke:'煙遮住了走道的視線，遠近還聽得見一些聲音。我接下來怎麼做？',
  },
  'earthquake-school': {
    jump_window:'我還在教室窗下，周圍有人聲傳過來。我接下來怎麼做？',
    elevator:'轎廂內的人已站穩，樓層仍不清楚。我接下來怎麼做？',
    wire:'電線仍在附近，我聽見老師和同學的聲音。我接下來怎麼配合？',
  },
  'flood-low-home-draft': {
    flood_wet_panel_act_risk:'水聲還在腳邊，阿哲仍在乾側。我接下來怎麼做？',
    flood_basement_act_risk:'我和阿哲仍在車庫，入口方向的水聲愈來愈近。我們接下來怎麼做？',
    flood_road_act_risk:'車子還動不了，水還在拍打車身。我們接下來怎麼做？',
  },
  'metro-attack-draft': {
    metro_distance_act_risk:'列車還在行駛，廣播蓋過一部分車廂聲音。我和小宇接下來怎麼做？',
    metro_doors_act_risk:'我還沒有到月台，周圍傳來列車和車廂的聲音。我接下來怎麼配合？',
  },
  'earthquake-fire-draft': {
    quakefire_smoke_act_risk:'煙還擋著視線，樓梯間的聲音斷斷續續。我接下來怎麼做？',
  },
};
const sceneEnd = /。[」』]?$/u;

const senses = [
  [/門把|門板|門縫/u,['我的視線落在那片門板上，門邊的輪廓很清楚','我轉向門邊，把注意力留在伸手可及的地方']],
  [/電梯|對講/u,['近處傳來的聲音在狹窄空間裡格外清楚','聲音貼著四周傳來，我先分辨它的方向']],
  [/電話|手機|接線|回報|通報/u,['我側耳分辨近處傳來的聲音','周圍的聲音離得很近，我把聲音和眼前的動靜分開']],
  [/窗|外牆|操場|集合/u,['光線落在眼前，我先讓視線停在看得清楚的地方','我看向近處的輪廓，眼睛一時還沒適應光線']],
  [/桌|頭頸|掩護/u,['我能聽見離身體最近的動靜','近處的聲音每響一下，我都聽得很清楚']],
  [/煙|焦味|灰/u,['空氣貼著臉頰，我注意著眼前還能辨認的輪廓','我循著眼前的光影辨認近處的輪廓']],
  [/水|濕|雨/u,['空氣帶著濕意，我循著光辨認腳邊的輪廓','濕冷貼在皮膚上，我聽著身邊傳來的聲音']],
  [/走|靠近|退|停/u,['我聽著身邊的動靜，肩膀還繃著','我的衣料擦過皮膚，近處的聲音也變得清楚']],
  [/小維|小岑|阿哲|小宇|怡安/u,['我朝身邊看去，先分辨近處聲音的方向','我側過頭，注意聲音和旁邊的動靜']],
];

function narration(pack, original, index, id) {
  if (id === pack.initial.openingNarration) {
    return length(original) >= 100 ? original : original + (index === 0
      ? '我一時還沒弄清楚剛才的變化，先留意身邊看得見、聽得到的線索。'
      : '我聽著周遭的動靜，把注意力收回身旁，辨認能確定的事。');
  }
  const core = original.replace(/我把注意力放回眼前可控的下一步，也持續留意身邊是否出現新的危險。$|我先穩住呼吸，確認這個動作完成後，再根據現場變化決定下一步。$/u,'')
    .replace(/[。！？]+$/u,'');
  const clauses = core.split(/[。！？]+(?![」』])/u).filter(Boolean);
  if (clauses.length >= 2 && clauses.length <= 3 && length(core)>=40 && length(core)<=70 && sensory.test(clauses[0])) return core+'。';
  const alternatives = senses.find(([pattern])=>pattern.test(core))?.[1]??closing[pack.meta.hazard];
  const lead = alternatives[index%2].replace(/[。！？]+$/u,'');
  const first = length(lead)+length(core)>70 ? (index%2?'我側耳聽著':'我循聲看去') : lead;
  const main = clauses.join('，');
  const ending = /[。！？][」』]$/u.test(main)?'':'。';
  let full = first+'。'+main+ending;
  if (!sensory.test(first)) full = full.replace(first,index%2?'我的視線停在近處的光影':'我聽著身旁的動靜');
  if (length(full)<40) {
    const echo = index%2?'其餘動靜還混在一塊，我盯著眼前的輪廓，慢慢分辨聲音遠近。':
      '我一時還能清楚聽見自己的呼吸聲，注意力停在離自己最近的地方。';
    full += echo;
  }
  return full;
}

function addRoutes(pack, authoredRoutes, name) {
  const sheet = pack.presentation.narration;
  const wording = line => name==='metro-attack-draft'?line.replaceAll('行控','站務人員'):line;
  const fatalHazards = pack.catalog.hazards.filter(hazard => hazard.fatalEndingId);
  for (const hazard of fatalHazards) {
    const route = authoredRoutes[hazard.id];
    if (!route || !route.rounds.length || route.rounds.length > 2) throw Error('缺少下坡路線：' + hazard.id);
    if (route.approach) sheet[hazard.normal.narration] = route.approach;
    const injury = simulatedInjuries[name]?.[hazard.id];
    if (injury) {
      const [id,label,severity] = injury;
      hazard.normal.effect.injuries = [...(hazard.normal.effect.injuries??[]),{id,label,severity,subject:'player'}];
    }
    const target = hazard.id + '_assisted';
    const keys = route.rounds.map((_, index) => hazard.id + '_d' + (index + 1));
    hazard.downhill = { decisions: keys, mitigatedEndingId: target };
    sheet[target] = route.mitigatedLines.map(wording);
    pack.endings.push({ id: target, type:'DELAYED_RESCUE', phase:'downhill', when:always, injury:'fromInjuries',
      narration:target, labels:[{when:always,text:route.mitigatedTitle}],
      summaries:[{when:always,text:route.mitigatedSummary ?? '先前的錯誤使我受困，後續求援或減少暴露讓我得到協助。'}] });
    for (const [index, round] of route.rounds.entries()) {
      const id = keys[index];
      const options = round.options.map((item, offset) => {
        const kind = offset === 0 ? 'principle' : 'hazard';
        const suffix = ['ok', 'myth', 'risk'][offset];
        const optionId = id + '_' + suffix;
        const className = ['correct', 'misconception', 'risk_or_delay'][offset];
        const alternatives = downhillOptions[name][id];
        if (!alternatives) throw Error('缺少下坡選項複核：' + id);
        const [text, actions] = alternatives[offset];
        const tip = wording(offset===0?item.tip:'當下可以改成「'+alternatives[0][0]+'」'+round.options[0].why);
        const review = { why:wording(item.why ?? tip), tip, eligibleWhen:always, priority:offset === 0 ? 1 : 2 };
        const sourceIds = item.sourceIds ?? (hazard.id==='elevator'
          ? [...hazard.sourceIds,elevatorSource.id]:hazard.sourceIds);
        const response=text.replace(sceneEnd,'');
        sheet[optionId] = offset===0&&index===0?item.narration.map(wording):offset===0?[
          '近處的聲音忽然清楚了一些。'+response+'，我留意外面能不能聽清楚。',
          '我側耳分辨四周的聲音。'+response+'，把視線留在自己所在的位置。',
        ]:[
          '近處的聲音壓過遠處的動靜。'+response+'，周圍還沒有傳來新的救援訊息。',
          '眼前的輪廓一時分不清楚。'+response+'，我還得等周圍的人確認我的位置。',
        ];
        pack.catalog[kind + 's'].push({ id:optionId, sourceIds, when:always, review,
          normal:{ effect:{}, narration:optionId } });
        authored[pack.meta.id+':'+optionId] = {text, visibleActions:actions, tone:offset===1?'果斷':item.tone};
        return {id:optionId,text,class:className,safety:offset === 0?'safe':'unsafe',
          sourceIds,steps:[{kind,id:optionId}],cues:[],effect:{},narration:optionId};
      });
      pack.decisions.push({id,prompt:index===1?secondPrompts[name][hazard.id]:wording(round.prompt),when:always,options});
    }
  }
}

function applyCompanion(pack, guide) {
  const decision = pack.decisions.find(item => item.id === guide.coping?.decisionId);
  if (!decision) return;
  const safe = decision.options.find(option => option.class === 'correct');
  const principleId = safe.steps.filter(step=>step.kind === 'principle').at(-1).id;
  pack.catalog.principles.find(row=>row.id===principleId).review.why = guide.coping.safeWhy;
  pack.review.companion = {
    principleId,
    safe:guide.companions.success[0],
    unsafe:guide.companions.failure[0],
  };
  if (pack.meta.hazard==='flood') {
    const id='flood_basement_partial';
    const text='我斥責阿哲：「別下車庫。」自己抓著扶手往乾處退。';
    const sourceIds=safe.sourceIds;
    pack.catalog.principles.push({id,sourceIds,when:always,bonus:true,review:{
      why:'先遠離進水區能保護自己。',
      tip:'把話說清楚，給同伴一件能在乾處完成的事。',
      eligibleWhen:always,priority:1,
    },normal:{effect:{},narration:id}});
    pack.presentation.narration[id]=[
      '濕冷貼在我的掌心。我抓住扶手退開，喊阿哲別再往下看，他手裡還抓著鑰匙。',
      '坡道底下的水聲一陣一陣傳來。我抓著扶手讓出路，朝阿哲喊了一句，他還站在入口附近。',
    ];
    authored[id]={text,visibleActions:2,tone:'果斷'};
    decision.options.push({id,text,class:'partial',safety:'safe',sourceIds,steps:[{id,kind:'principle'}],
      cues:[],effect:{},missingStep:'勸停後接住阿哲對車子的擔心，請他一起回到乾處並留意樓梯。',narration:id});
  }
  if (note[pack.meta.id]) {
    const id = 'companion_observation';
    const loc = pack.beats.find(beat=>beat.decisionId === guide.coping.decisionId);
    const feedbackKey = loc?.normal?.narration;
    if (feedbackKey) {
      const scene = pack.presentation.narration[feedbackKey];
      pack.presentation.narration[feedbackKey] = scene.map((line,index) =>
        line.replace(/[。！？]$/u,'。') + note[pack.meta.id][index%2]);
    }
    pack.presentation.narration[id] = note[pack.meta.id];
    pack.presentation.askCompanion.unshift({
      when:loc ? {has:{set:'seenBeats',id:loc.id}} : always,narration:id,
    });
  }
}

function updateVectors(pack, bundle) {
  function options(optionId) {
    return pack.decisions.find(row=>row.options.some(option=>option.id===optionId)).options.find(option=>option.id===optionId);
  }
  let sample = null;
  for (const row of bundle.cases) {
    if (!row.retry && row.expected?.ending !== 'CRITICAL_FAILURE') continue;
    const trigger = options(row.choices.at(-1));
    const route = pack.catalog.hazards.find(hazard=>hazard.downhill&&trigger.steps.some(step=>step.kind==='hazard'&&step.id===hazard.id));
    if (!route) throw Error('終止向量缺少下坡：' + pack.meta.id + ' ' + row.id);
    if (row.id === 'fatal') sample = {choices:[...row.choices],route,expected:row.expected};
    row.choices.push(...route.downhill.decisions.map(id=>id+'_risk'));
    if (row.expected) row.expected.clock += route.downhill.decisions.length;
  }
  const {choices,route,expected} = sample;
  const injury = ['MILD','MODERATE','SEVERE'].findLast(level=>pack.catalog.hazards
    .find(row=>row.id===route.id).normal.effect.injuries?.some(item=>item.subject==='player'&&item.severity===level));
  bundle.cases.push({id:'downhill-assisted',choices:[...choices,...route.downhill.decisions.map(id=>id+'_ok')],
    expected:{clock:expected.clock,ending:'DELAYED_RESCUE',injury:injury??'NONE',exposure:expected.exposure,
      endingId:route.downhill.mitigatedEndingId}});
}

for (const [name, guide] of Object.entries(content)) {
  const entry = catalog.packs.find(row=>row.file===name+'.json');
  const filename = prefix+entry.file;
  const pack = read(filename);
  pack.meta.version = pack.meta.version.replace(/[0-9]+$/, patch=>String(Number(patch)+1));
  pack.meta.status = entry.status = ['metro-attack-draft','earthquake-fire-draft'].includes(name)?'practice_review':'pending_review';
  if (guide.downhill.elevator) pack.meta.sources.push(elevatorSource);
  pack.presentation.narration[pack.initial.openingNarration]=openings[name];
  for (const decision of pack.decisions) for (const option of decision.options) {
    const rewrite = guide.options[option.id];
    if (rewrite) option.text = polishedOptions[option.id]??rewrite.text;
    authored[option.id] = { text:option.text, visibleActions:rewrite?.actions??authored[option.id].visibleActions,
      tone:option.id==='quakefire_call_risk'?'果斷':rewrite?.tone??(option.class==='correct'||option.class==='risk_or_delay'?'果斷':'中立') };
  }
  applyCompanion(pack,guide);
  addRoutes(pack,guide.downhill,name);
  for (const [id, lines] of Object.entries(pack.presentation.narration)) {
    pack.presentation.narration[id] = lines.map((line,index)=>narration(pack,line,index,id));
  }
  createRuntime(pack).verifyReachability({consistentInjury:true});
  write(filename,pack);
  entry.sha256=sha(filename);
  const bundle=vectors.scenarios.find(row=>row.file===entry.file);
  bundle.packSha256=entry.sha256;
  updateVectors(pack,bundle);
}
write(prefix+'manifest.json',catalog);
write(prefix+'test-vectors.json',vectors);
write('online-coach/test/step51b-option-audit.json',authored);
