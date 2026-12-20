package com.pocketkb.android.ai

import com.pocketkb.android.core.DisasterCategory
import com.pocketkb.android.core.OfflineEnvironment
import com.pocketkb.android.core.OfflinePhase
import com.pocketkb.android.core.OfflineSearchInput
import java.text.Normalizer

/** Keep only recognized situation fields between review questions. */
internal fun planCandidateTurn(previous: Situation, raw: String): Plan {
    val q = Normalizer.normalize(raw, Normalizer.Form.NFKC)
    fun has(pattern: String) = Regex(pattern).containsMatchIn(q)
    fun explain(label: String, message: String, situation: Situation = Situation()) =
        Plan(situation, label = label, message = message)
    fun insufficient() = explain("證據不足", "候選資料無法核對這個條件，請改用審查案例。")

    if (has("用藥|診斷|急救|心肺|流血|燒傷|地震預測|即時|路線安全|安全了嗎|一定安全|安全嗎|幾公分|哪裡可以走|已經退水|颱風前|來襲前|地震前|預防準備"))
        return insufficient()

    val reporting = has("報案|報警|通報|求助|求救|怎麼說|講什麼|撥打\\s*119|打\\s*119") || q.trim() == "119" || (has("119") && has("說什麼|講什麼|提供"))
    if (reporting) {
        if (has("簡訊|沒訊號|無訊號|打不通|未接通|市話|電話沒電|打112|打 112")) return insufficient()
        val mobile = has("手機|行動電話") || previous.place == "行動電話"
        val state = Situation("求助通報", place = if (mobile) "行動電話" else "", phase = OfflinePhase.DURING)
        if (!mobile) return explain("需要補充", "這個候選來源適用於使用手機接通 119 時。請確認報案方式。", state)
        return Plan(state, terms = q, candidateInput = OfflineSearchInput(
            q, DisasterCategory.PREPAREDNESS, phase = state.phase,
        ))
    }

    val flood = has("淹水|洪水|積水|水淹|水災|進水")
    val topics = buildList {
        if (has("濃煙|冒煙|煙霧|有煙|火災|火警|失火|起火|火場")) add(DisasterCategory.FIRE)
        if (has("地震|餘震|在晃|搖晃|震動")) add(DisasterCategory.EARTHQUAKE)
        if (flood) add(DisasterCategory.FLOOD)
        if (!flood && has("颱風|颱風眼|颱風警報")) add(DisasterCategory.TYPHOON)
    }
    if (topics.size > 1 || has("沒有煙|沒有濃煙|濃煙已散|看不到煙|沒有淹水|受困|被困|困在|卡在|無法離開|沒桌|沒有桌|無桌|玻璃桌|門把燙|按門把|觸電|瓦斯|爆炸|倒塌"))
        return insufficient()

    val category = topics.singleOrNull() ?: DisasterCategory.entries.firstOrNull { it.label == previous.hazard }
    if (category == null) {
        if (has("電梯|升降機|地下室|地下道|教室"))
            return explain("需要補充", "請先說明災種及正在發生的情況。")
        if (previous.hazard == "求助通報" && has("手機|行動電話")) {
            return Plan(Situation("求助通報", "行動電話", phase = OfflinePhase.DURING), terms = "手機報案",
                candidateInput = OfflineSearchInput("手機報案", DisasterCategory.PREPAREDNESS, phase = OfflinePhase.DURING))
        }
        return explain("無命中", "找不到相關候選來源。")
    }

    if (category == DisasterCategory.FLOOD && has("在地下室裡|已在地下室|人在地下室|已經進入|已開進|電箱|泡水電器"))
        return insufficient()

    val old = previous.takeIf { it.hazard == category.label } ?: Situation()
    val environment = when {
        has("戶外|室外|操場|屋外|不在室內|離開室內|離開教室") -> OfflineEnvironment.OUTDOOR
        has("車站|月台|搭車|車上|車內|捷運|火車") -> OfflineEnvironment.TRANSIT
        has("室內|教室|辦公室|家裡|家中|書桌") -> OfflineEnvironment.INDOOR
        else -> old.environment
    }
    val phase = when {
        has("震後|震完|停止搖晃|搖晃停止|不再搖|已退水|雨停|災後|事後") -> OfflinePhase.AFTER
        has("還在晃|在晃|搖晃|震動|地震時|地震來時|趴下|火場|火災|火警|失火|淹水|洪水|積水|進水|颱風|濃煙|有煙|冒煙|起火") ->
            OfflinePhase.DURING
        else -> old.phase
    }
    val state = Situation(category.label, phase = phase, environment = environment)
    if (category == DisasterCategory.EARTHQUAKE && (phase == OfflinePhase.AFTER ||
            environment == OfflineEnvironment.OUTDOOR || environment == OfflineEnvironment.TRANSIT)) {
        return explain("證據不足", "目前的地震候選只涵蓋搖晃時的室內桌下掩護條件。", state)
    }
    val search = OfflineSearchInput(q, category, phase = phase, environment = environment)
    return Plan(state, terms = q, candidateInput = search)
}
