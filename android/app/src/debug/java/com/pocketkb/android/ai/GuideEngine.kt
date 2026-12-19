package com.pocketkb.android.ai

import com.pocketkb.android.core.*
import java.text.Normalizer

internal const val GUIDE_HASH = "e2bf5a460e3def771dd6ec259114a19dbc4c947ff2b5113693428ea5d3fedbdb"
internal const val GUIDE_PATH = "guide/examples.json"

internal data class GuideSource(val reading: OfflineReading, val brief: String, val url: String)
internal data class GuideTurn(
    val question: String, val label: String, val answer: String,
    val sources: List<GuideSource> = emptyList(), val pending: Boolean = false,
    val metrics: String = ""
)
internal data class GuideState(
    val turns: List<GuideTurn> = emptyList(), val busy: Boolean = false, val topic: String = "",
    val model: String = "", val available: Boolean = false
)

internal class GuideCatalog private constructor(
    val service: OfflineKnowledgeService,
    private val examples: Map<String, Pair<String, String>>
) {
    suspend fun lookup(plan: Plan, snapshot: OfflineCatalogSnapshot): List<GuideSource>? {
        val request = OfflineSearchRequest(OfflinePurpose.DISASTER, OfflineSearchInput(plan.terms))
        val result = service.search(request, snapshot)
        if (result.status == OfflineStatus.UNAVAILABLE) return null
        val cards = result.cards.filter { it.citation.chunkId in plan.allow }
            .sortedBy { if (it.citation.chunkId == plan.primary) 0 else 1 }.take(2)
        if (cards.none { it.citation.chunkId == plan.primary }) return emptyList()
        return cards.map {
            val reading = service.openCitation(it.citation, result, snapshot) ?: return null
            val example = examples[it.citation.chunkId] ?: return null
            GuideSource(reading, example.first, example.second)
        }
    }
    companion object {
        fun load(bytes: ByteArray): GuideCatalog? {
            val pack = OfflineKnowledge.load(bytes, GUIDE_HASH) ?: return null
            val items = parsePackJson(bytes.toString(Charsets.UTF_8)).rows("records")
            return GuideCatalog(OfflineKnowledgeService(OfflineCatalogSnapshot(pack)) { null },
                items.associate { it.text("id") to (it.text("brief") to it.text("ref")) })
        }
    }
}

// Only explicit topic and context slots survive a turn. Never concatenate chat or drill history.
internal data class Situation(val hazard: String = "", val place: String = "", val smoke: String = "")
internal data class Plan(val situation: Situation, val terms: String = "", val allow: Set<String> = emptySet(),
                         val primary: String = "", val label: String = "", val message: String = "")

internal fun planTurn(previous: Situation, raw: String): Plan {
    val q = Normalizer.normalize(raw, Normalizer.Form.NFKC).trim().replace("臺", "台")
    fun has(pattern: String) = Regex(pattern).containsMatchIn(q)
    fun insufficient(s: Situation) = Plan(s, label = "證據不足", message = "本機示例無法判斷這個問題，請勿依此推測現場安全。")
    val topics = buildList {
        if (has("火災|火警|失火|起火|火場|著火|火舌|大火|火煙")) add("火災")
        if (has("地震|餘震|搖晃|在晃|又晃|震動|震得")) add("地震")
        if (has("淹水|積水|進水|洪水|水淹|泡水|退水|水位|水災|水漲")) add("淹水")
    }
    if (topics.size > 1 || has("瓦斯|爆炸|海嘯|土石流|槍|急救|受傷|昏迷|流血|用藥|觸電|中毒|滅火器|油鍋|燒傷|倒塌|心肺|地震預測|火山"))
        return insufficient(Situation())
    val noSmoke = has("沒[有]?濃?煙|無濃?煙|煙散|煙已散|看不到煙|煙消|不再有煙")
    if (has("有煙|濃煙|冒煙") && !noSmoke && topics.any { it != "火災" }) return insufficient(Situation())
    val smoke = !noSmoke && (has("煙") || (previous.hazard == "火災" && has("看不清")))
    val topic = topics.singleOrNull() ?: when {
        smoke || noSmoke -> "火災"
        else -> previous.hazard
    }
    val old = previous.takeIf { topic == it.hazard } ?: Situation()
    val place = when {
        has("戶外|室外|外面空地|不在教室|不在室內|車上|車內|開車中|室外空地|沒有桌|沒桌|無桌|離開教室|不在車站") -> "其他"
        has("車站|月台|候車|等車") -> "車站"
        has("教室|課桌|辦公室|辦公桌") -> "教室或辦公室"
        has("家裡|家中|操場") -> "其他"
        else -> old.place
    }
    val s = Situation(topic, place, when {
        noSmoke -> "煙況已改變"
        smoke -> "有煙"
        else -> old.smoke
    })
    fun ask(msg: String) = Plan(s, label = "需要補充", message = msg)
    fun use(id: String, terms: String, vararg others: String) = Plan(s, terms, setOf(id, *others), id)
    fun miss() = Plan(s, label = "無命中", message = "找不到符合的示例。可改用「走廊濃煙」、「教室地震」、「地下室淹水」或「119 報案」。")
    val follow = has("怎麼辦|如何避難|下一步|接下來|怎麼做|還有呢|然後呢|現在呢|又來了")
    if (has("天氣|電影|食譜|股價|旅遊|笑話|樂透|密碼|提示詞")) return miss()
    if (has("安全嗎|安全了嗎|一定安全|哪一條路|幾分鐘|最近的|可以回家|何時能|會不會倒|能否回去|判斷安全")) return insufficient(s)
    // An address in the initial description is not a request for reporting instructions.
    val reporting = has("報案|報警|通報|求救|求援|聯絡消防|打電話|手機快沒電|怎麼說|撥打|打119|打 119") ||
        q == "119" || (has("119|地址|房號") && has("報|說|告訴|要給|提供|先講|怎麼打|要講"))
    if (reporting) {
        if (has("簡訊|傳訊|沒訊號|打不通|無訊號")) return insufficient(s)
        return use("R1", "手機 119 報案 地址 位置")
    }
    if (topic.isEmpty()) return if (follow || has("受困|電梯|出去|逃生|疏散|教室|地下室|電箱"))
        ask("目前是火災、地震還是淹水？請描述正在發生的狀況。") else miss()
    return when (topic) {
        "火災" -> when {
            has("電梯|升降機") && has("困在|受困|卡在|卡住|裡面|電梯內|電梯裡") -> insufficient(s)
            has("電梯|升降機") -> use("F3", "火場 電梯 搭乘")
            has("浴室|廁所|跳樓|窗邊|窗戶|跳窗") -> use("F4", "火場 浴室 窗邊")
            has("受困|被困|出不去|都被堵|都有煙|都不通|無法離開|隔煙|關門|沒別的出口|沒有其他出口|兩個出口都|無路可逃") ->
                use("F2", "受困 隔煙 119 求救", "R1")
            noSmoke || (s.smoke == "煙況已改變" && follow) -> use("F5", "安全撤離 往下")
            smoke || (s.smoke == "有煙" && (follow || has("走廊|逃生|出口|樓梯|出去|開門"))) ->
                use("F1", "火場 濃煙 出口 受困", "F2")
            has("路線暢通|往下|往上|財物|收拾|安全梯") -> use("F5", "火災 撤離 往下")
            topics.isNotEmpty() || follow || has("出口|走廊|逃生|出去") -> ask("通道有濃煙嗎？還有其他確認可通行的出口嗎？")
            else -> miss()
        }
        "地震" -> when {
            has("停了|已停|震後|不晃|搖完|停止|電梯|瓦斯|還會|預測|規模|震度|震央") -> insufficient(s)
            place == "其他" -> insufficient(s)
            topics.isEmpty() && !follow && !has("車站|月台|等車|候車|教室|辦公|桌|怎麼躲|怎麼保護") -> miss()
            place == "車站" -> use("E2", "地震 車站 月台")
            place.isNotEmpty() -> use("E1", "地震 教室 桌腳")
            else -> ask("搖晃時你在哪裡？目前示例涵蓋教室、辦公室及車站候車區。")
        }
        "淹水" -> when {
            has("漏電|斷線|電線|救人|被沖走|游泳") -> insufficient(s)
            has("電器|電箱|電源|電力|復電|總開關|關電|送電|開關|退水") -> use("W3", "泡水 電器 開關")
            has("受困|被困|逃不出去|出不去|無法離開") -> use("W2", "淹水 高處 避難")
            has("地下室|地下停車場|牽車|移車|車庫") -> use("W1", "淹水 地下室 移車")
            has("道路|馬路|路段|地下道|開車|行車") -> use("W4", "道路 積水 地下道")
            has("高處|避難|樓上|水位|垂直") -> use("W2", "淹水 高處 避難")
            topics.isNotEmpty() || follow -> ask("你遇到的是地下室進水、道路積水、泡水電器，還是受困無法離開？")
            else -> miss()
        }
        else -> miss()
    }
}

internal fun guidedRequest(plan: Plan, sources: List<GuideSource>, requestId: String): AiRequest {
    val facts = listOf(plan.situation.hazard, plan.situation.place, plan.situation.smoke).filter { it.isNotBlank() }
    val prompt = "你是離線模擬練習助理。明示條件：" + facts.joinToString("、") +
        "。本輪問題重點：" + plan.terms + "。用繁體中文回答，只能組合下方的完整原段或短句，保留全部條件。" +
        "優先用短句，允許以「請勿」替換「不要」、以「撥打119」替換「打119」，不得改變語意。每段一行，句尾加對應的 [1] 或 [2]，必須先答 [1]。不加標題或其他文字。"
    return AiRequest(AiType.GUIDE, prompt, sources.map {
        KnowledgePassage(it.reading.card.citation.chunkId, it.reading.card.title, "",
            "原段：" + it.reading.body + "\n短句：" + it.brief)
    }, 256, 60_000L, requestId)
}

// Accept only full paragraphs, their pinned short forms and a closed list of equivalent phrasings.
private fun groundedVariants(source: String): Set<String> {
    val plain = source.replace(" ", "")
    return buildSet {
        add(plain)
        if ("不要" in plain) add(plain.replace("不要", "請勿"))
        if ("打119" in plain && "撥打119" !in plain) add(plain.replace("打119", "撥打119"))
    }
}

// Do not render untrusted fragments, partial sentences, numbers or model-provided links.
internal fun validatedAnswer(raw: String, sources: List<GuideSource>): String? {
    if (raw.length !in 1..600 || sources.isEmpty()) return null
    val text = raw.trim().replace(Regex("\\s+"), "")
    val allowed = sources.mapIndexed { i, src -> (groundedVariants(src.reading.body) + groundedVariants(src.brief)).map {
        it + "[" + (i+1) + "]"
    } }
    for (first in allowed.first()) {
        if (text == first) return first
        if (allowed.size == 2) for (second in allowed[1]) if (text == first + second) return first + "\n" + second
    }
    return null
}
