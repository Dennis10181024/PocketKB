"""Build a versioned 50-item dataset from the checked-in Android pocket KB."""
import hashlib
import json
import re
from pathlib import Path

ROOT = Path(__file__).resolve().parents[2]
HERE = Path(__file__).resolve().parent

# Each reference is a literal local-KB excerpt, not a new disaster recommendation.
CASES = [
    ("eq_001", "地震強烈搖晃時第一個反應是什麼？", "趴下、掩護、穩住"),
    ("eq_001", "地震搖晃時應保護哪個身體部位？", "保護頭頸"),
    ("eq_001", "地震時有哪些掉落物和區域要避開？", "避開窗戶、吊燈、櫃子與可能掉落物"),
    ("eq_002", "地震搖晃停止後，撤離前先確認什麼？", "先確認自身傷勢與出口安全"),
    ("eq_002", "地震後撤離可以搭電梯嗎？", "撤離時走樓梯，不搭電梯"),
    ("eq_003", "地震後受困，可以用哪些方式求救？", "使用哨子、敲擊管線或傳訊息求救"),
    ("eq_003", "受困時為什麼不要一直大量喊叫？", "避免大量喊叫造成缺氧"),
    ("ty_001", "颱風前，門窗與陽台要如何準備？", "固定門窗與陽台物品"),
    ("ty_001", "颱風來臨前要準備哪些物資？", "準備飲水、食物、手電筒、行動電源與常備藥"),
    ("ty_002", "大雨的二十四小時與一小時雨量標準是什麼？", "大雨為 24 小時 80 毫米以上或 1 小時 40 毫米以上"),
    ("ty_002", "豪雨的二十四小時與三小時雨量標準是什麼？", "豪雨為 24 小時 200 毫米以上或 3 小時 100 毫米以上"),
    ("ty_002", "豪雨時應避免進入哪些危險地點？", "不要進入地下道、溪床、河堤、邊坡或水深不明道路"),
    ("ty_003", "收到土石流、淹水或撤離警戒後應何時往哪裡移動？", "要提早往高處或官方避難所移動，不要等到夜間雨勢變大才撤離"),
    ("fi_001", "滅火器 PASS 的四個動作是什麼？", "拉開安全插銷、瞄準火源底部、壓握把、左右掃射"),
    ("fi_001", "使用滅火器時應瞄準哪裡？", "瞄準火源底部"),
    ("fi_001", "火勢變大或出現濃煙時應怎麼做？", "先逃生再報案"),
    ("fi_002", "火災時可以收拾財物或搭電梯嗎？", "不收拾財物、不搭電梯"),
    ("fi_002", "火災逃生路線沒有濃煙時應如何移動？", "立刻往下往外逃"),
    ("fi_002", "火災門把燙手或門外有濃煙時應先怎麼做？", "立即關門阻煙、塞門縫"),
    ("fi_002", "火災無法逃生時應如何求救待援？", "靠窗打 119 等待救援"),
    ("fi_003", "油鍋起火可以潑水嗎？", "油鍋起火不可潑水"),
    ("fi_003", "油鍋起火時可以用哪些方法隔絕氧氣？", "先關火，蓋上鍋蓋或使用滅火毯隔絕氧氣"),
    ("ma_001", "人潮壓迫時手臂要怎麼放？", "保持手臂在胸前形成呼吸空間"),
    ("ma_001", "在人潮推擠中應如何離開？", "順著人流斜向離開，不逆向硬擠"),
    ("ma_001", "人潮推擠中跌倒應怎麼辦？", "蜷縮護頭並盡快起身"),
    ("ma_002", "發現可疑包裹時有哪些事不要做？", "不觸碰、不移動、不拍近距離照片"),
    ("ma_002", "發現可疑物品時應通知誰？", "保持距離並通知現場人員或 110"),
    ("co_001", "地震後聞到瓦斯味，口訣是什麼？", "禁、關、推、離"),
    ("co_001", "聞到瓦斯味時可以開關電器嗎？", "禁止開關任何電器或火源"),
    ("co_002", "豪雨停電應使用哪種照明？", "使用手電筒，不使用明火照明"),
    ("co_002", "豪雨停電時對泡水插座和電器應注意什麼？", "避免接觸泡水插座與電器"),
    ("fa_001", "民眾版 CPR 口訣是什麼？", "叫、叫、壓、電"),
    ("fa_001", "CPR 胸外按壓的速度與深度是多少？", "按壓速度每分鐘 100 到 120 下、深度約 5 到 6 公分"),
    ("fa_001", "無反應且無正常呼吸時應如何處理？", "請人打 119、拿 AED，立即胸外按壓"),
    ("fa_002", "大量出血時可以用什麼材料直接加壓？", "使用乾淨紗布或布料"),
    ("fa_002", "止血時為什麼不要反覆掀開檢查？", "以免破壞凝血"),
    ("pfa_001", "心理急救的 Look、Listen、Link 分別做什麼？", "先看現場安全與急迫需求，再傾聽需求、協助穩定情緒，最後連結家人、服務、資訊與實際資源"),
    ("pfa_001", "心理急救時應要求對方詳細回憶創傷嗎？", "不要逼迫對方詳細回憶創傷"),
    ("bs_001", "防災士協助別人前的第一原則是什麼？", "先保護自身性命"),
    ("bs_001", "大型災害中為什麼鄰里互助重要？", "政府越難即時抵達"),
    ("bs_002", "防災士在政府與民眾之間扮演什麼角色？", "政府與民眾之間的橋樑"),
    ("bs_003", "災害管理的四個階段有哪些？", "減災、整備、應變、復原重建"),
    ("bs_003", "災害管理的整備階段包含什麼？", "通訊、物資、避難收容與演練"),
    ("bs_004", "災後收到未證實災情訊息應注意什麼？", "不要轉傳未證實訊息，也不要佔用救災優先通信線路"),
    ("bs_005", "居家防震對大型家具和高處重物應怎麼準備？", "大型家具應固定，重物不要放在高處"),
    ("bs_005", "居家避難路線平時應如何整理？", "減少生活空間雜物，確保房門、走廊與避難路線暢通"),
    ("bs_006", "緊急避難包至少多久檢查一次？", "至少每半年檢查一次"),
    ("bs_006", "防災物資如何做到滾動儲備？", "平時消耗、用完補足"),
    ("bs_007", "DIG 圖上訓練要標示哪些風險和資源？", "危險場所、防災資源、弱勢民眾、地下道、邊坡、土石流潛勢溪流與避難收容處所"),
    ("bs_008", "避難收容場所空間配置應考量哪些需求？", "家庭、弱勢族群、孕婦、嬰幼兒、長者、隱私與醫務需求"),
]


def build():
    path = ROOT / "android/app/src/main/java/com/pocketkb/android/core/KnowledgeBase.kt"
    text = path.read_text(encoding="utf-8-sig")
    sources = {}
    for match in re.finditer(r'private val (source\w+) = KnowledgeSource\((.*?)\n    \)', text, re.S):
        fields = dict(re.findall(r'(agency|title|url) = "([^"\n]*)"', match[2]))
        sources[match[1]] = fields
    chunks = {}
    for match in re.finditer(r'KnowledgeChunk\(\s*id = "([^"]+)",(.*?)\n        \)', text, re.S):
        body = match[2]
        fields = dict(re.findall(r'(title|content) = "([^"\n]*)"', body))
        source_id = re.search(r'source = (source\w+)', body)[1]
        chunks[match[1]] = {"id": match[1], **fields, "source": sources[source_id]}
    assert len(CASES) == 50
    cases = []
    for i, (chunk_id, question, answer) in enumerate(CASES, 1):
        chunk = chunks[chunk_id]
        assert answer in chunk["content"], (chunk_id, answer)
        cases.append({"id": f"rq1-{i:03d}", "question": question, "reference_answer": answer,
                      "evidence_chunk_ids": [chunk_id], "evidence_quote": answer,
                      "source_review_status": "LOCAL_KB_EXCERPT_PENDING_EXPERT_REVIEW"})
    result = {"version": "rq1-kb-50-v1", "status": "DEVELOPMENT_SET_NOT_HELD_OUT",
              "kb_source_sha256": hashlib.sha256(path.read_bytes()).hexdigest(),
              "prompt_version": "rq1-grounded-qa-v1", "cases": cases,
              "corpus": list(chunks.values())}
    output = HERE / "dataset.json"
    output.write_text(json.dumps(result, ensure_ascii=False, indent=2) + "\n", encoding="utf-8-sig")
    print(f"Prepared {len(cases)} cases from {len(chunks)} local knowledge chunks.")


if __name__ == "__main__":
    build()
