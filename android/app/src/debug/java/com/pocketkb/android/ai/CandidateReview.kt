package com.pocketkb.android.ai

import com.pocketkb.android.core.DisasterCategory
import com.pocketkb.android.core.OfflineCondition
import com.pocketkb.android.core.OfflineCondition.*
import com.pocketkb.android.core.OfflineEnvironment
import com.pocketkb.android.core.OfflinePhase
import com.pocketkb.android.core.OfflineSearchInput
import java.text.Normalizer

/** Extract stated conditions. The candidate pack decides which conditions each excerpt requires. */
internal fun planCandidateTurn(previous: Situation, raw: String): Plan {
    val q = Normalizer.normalize(raw, Normalizer.Form.NFKC).trim()
    fun has(pattern: String) = Regex(pattern).containsMatchIn(q)
    fun fact(yes: String, no: String): Boolean? =
        Regex("(?<no>$no)|(?<yes>$yes)").findAll(q).lastOrNull()?.let { it.groups["yes"] != null }
    fun insufficient(state: Situation = Situation()) =
        Plan(state, label = "證據不足", message = "候選資料無法核對這個條件，請改用審查案例。")
    fun search(state: Situation, terms: String, category: DisasterCategory) =
        Plan(state, terms = terms, candidateInput = OfflineSearchInput(
            terms, category, phase = state.phase, environment = state.environment, candidateFacts = state.candidateFacts,
        ))

    if (has("用藥|診斷|急救|心肺|流血|燒傷|地震預測|即時|路線安全|安全了嗎|一定安全|安全嗎|幾公分|哪裡可以走|颱風前|來襲前|地震前|預防準備"))
        return insufficient()

    val numbers = Regex("(?<![0-9])(?:110|112|119)(?![0-9號樓房巷弄室])")
        .findAll(q).map { it.value }.distinct().toList()
    val number = numbers.singleOrNull()
    val mobile = fact("手機|行動電話", "不是(用)?手機|沒用手機|市話|簡訊|傳訊")
    val connected = fact("已(經)?接通|接通了|通了|接起來|接起(電話)?|有人接",
        "還沒(有)?接通|還未接通|沒(有)?接通|未接通|尚未接通|不通|打不通|無人接|沒人接|沒訊號|無訊號|沒電|斷線|掛斷")
    val reporting = has("報案|報警|通報|怎麼說|講什麼|如何聯絡|撥打|打電話") ||
        (numbers.isNotEmpty() && has("打|撥|接通|說|報|提供|講|求助|求救")) || q == number ||
        (previous.hazard == "求助通報" && (number != null || mobile != null || connected != null))
    if (reporting) {
        val old = previous.takeIf { it.hazard == "求助通報" } ?: Situation()
        val facts = old.candidateFacts.toMutableMap()
        if (numbers.size > 1) {
            facts.remove(CALL_119)
            facts.remove(CALL_CONNECTED)
        }
        if (number != null) {
            if (number != old.reportNumber) facts.remove(CALL_CONNECTED)
            facts[CALL_119] = number == "119"
        }
        if (mobile != null) {
            if (mobile != old.candidateFacts[MOBILE_CALL]) facts.remove(CALL_CONNECTED)
            facts[MOBILE_CALL] = mobile
        }
        if (connected != null && numbers.size <= 1) facts[CALL_CONNECTED] = connected
        return search(Situation("求助通報", phase = OfflinePhase.DURING, candidateFacts = facts,
            reportNumber = if (numbers.size > 1) null else number ?: old.reportNumber),
            "手機 119 報案 位置", DisasterCategory.PREPAREDNESS)
    }

    val flood = has("淹水|洪水|積水|水淹|水災|進水|地下室.*退水|地下道.*退水")
    val typhoon = has("颱風|風勢|風變小|風停")
    val wind = has("風勢|風變|風停|風突然|風轉|風力|颱風眼")
    val topics = buildList {
        if (has("濃煙|冒煙|煙霧|有煙|火災|火警|失火|起火|火場")) add(DisasterCategory.FIRE)
        if (has("地震|餘震|在晃|搖晃|震動")) add(DisasterCategory.EARTHQUAKE)
        if (flood) add(DisasterCategory.FLOOD)
        if (!flood && typhoon && (previous.hazard != DisasterCategory.FLOOD.label || wind))
            add(DisasterCategory.TYPHOON)
    }
    if (topics.size > 1 || has("沒有淹水|沒淹水|無積水|行動受限|玻璃桌|門把燙|觸電|瓦斯|爆炸|倒塌"))
        return insufficient()
    val category = topics.singleOrNull() ?: DisasterCategory.entries.firstOrNull { it.label == previous.hazard }
    if (category == null) {
        if (has("電梯|升降機|地下室|地下道|教室"))
            return Plan(Situation(), label = "需要補充", message = "請先說明災種及正在發生的情況。")
        return Plan(Situation(), label = "無命中", message = "找不到相關候選來源。")
    }

    val old = previous.takeIf { it.hazard == category.label } ?: Situation()
    val environment = when {
        has("戶外|室外|操場|屋外|不在室內|離開室內|離開教室") -> OfflineEnvironment.OUTDOOR
        has("車站|月台|搭車|車上|車內|捷運|火車") -> OfflineEnvironment.TRANSIT
        has("室內|教室|辦公室|家裡|家中|書桌") -> OfflineEnvironment.INDOOR
        else -> old.environment
    }
    val phase = when {
        has("震後|震完|停止搖晃|搖晃停止|不再搖|退水|雨停|災後|事後") -> OfflinePhase.AFTER
        has("還在晃|在晃|搖晃|震動|地震時|地震來時|地震警報|趴下|火場|火災|火警|失火|淹水|洪水|積水|進水|颱風|濃煙|有煙|冒煙|起火") ->
            OfflinePhase.DURING
        else -> old.phase
    }
    val facts = old.candidateFacts.toMutableMap()
    fun update(condition: OfflineCondition, value: Boolean?) {
        if (value != null) facts[condition] = value
    }
    val terms = when (category) {
        DisasterCategory.EARTHQUAKE -> {
            if (environment != old.environment) facts.remove(STURDY_TABLE)
            update(STURDY_TABLE, fact("穩固|堅固|結實", "沒(有)?(合適的?|穩固的?|堅固的?)桌|無桌|桌子不(穩|牢)|不穩固|不堅固"))
            if (has("教室|室內|桌|地震|搖晃|趴|保護|掩護")) "地震 搖晃 掩護 頭頸" else q
        }
        DisasterCategory.FIRE -> {
            update(SMOKE_BLOCKS_ESCAPE, fact("出口受阻|煙.*(出不去|堵住|無法逃生|阻斷)|出口都.*有煙",
                "沒有煙|沒濃煙|濃煙已散|路線暢通|出口可(走|通行)|仍可逃生"))
            update(EVACUATION_AHEAD, fact("(可不可以|可以|能否|要不要|能不能|該不該).{0,5}(搭|乘|坐).{0,4}(電梯|升降機)|撤離.*(電梯|升降機)|(電梯|升降機).*逃生",
                "(困在|卡在|已在|已經進入|在).{0,3}(電梯|升降機)(內|裡)?|電梯內受困"))
            when {
                has("電梯|升降機") -> "電梯"
                has("濃煙|冒煙|煙霧|有煙|出不去|逃生路徑|出口受阻") -> "濃煙"
                else -> q
            }
        }
        DisasterCategory.FLOOD -> {
            update(TYPHOON_ACTIVE, fact("颱風(期間|時|來了|來襲|正在|中)", "沒有颱風|颱風已(過|走)|颱風過後"))
            update(OUTSIDE_BASEMENT, fact("(不|沒)在地下(室|停車場)|地下(室|停車場)(外面|外頭|外部|外)|還沒(有)?(下去|進地下室)|尚未(下去|進地下室)|沒下去|在樓上",
                "在地下(室|停車場)(?!外)|困在地下(室|停車場)|地下(室|停車場)(裡|內)|已(經)?(下去|進地下室)"))
            update(BEFORE_UNDERPASS, fact("還沒(有)?(開|駛)進|尚未(開|駛)入|地下道入口|地下道外",
                "(已|已經|剛)(開|駛)(進|入)|在地下道(裡|內)|困在地下道"))
            when {
                has("地下道|低窪道路") -> "地下道"
                has("地下室|地下停車場|牽車|取車|樓上") -> "地下室 牽車"
                old.candidateTarget.isNotEmpty() && has("還沒|尚未|進去|下去|颱風") -> old.candidateTarget
                else -> q
            }.also {
                if (has("受困|被困|出不去|無法離開")) {
                    if (it == "地下道") facts[BEFORE_UNDERPASS] = false
                    if (it == "地下室 牽車") facts[OUTSIDE_BASEMENT] = false
                }
            }
        }
        DisasterCategory.TYPHOON -> {
            update(WIND_WEAKENED, fact("風(勢)?(突然)?(變小|變弱|減弱|停了)|風停", "風沒有變小|風勢沒(有)?減弱|風(更大|變強)"))
            if (wind) "風勢突然減弱" else q
        }
        else -> q
    }
    val state = Situation(category.label, phase = phase, environment = environment, candidateFacts = facts,
        candidateTarget = terms.takeIf { it == "地下道" || it == "地下室 牽車" }.orEmpty())
    return search(state, terms, category)
}
