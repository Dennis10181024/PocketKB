"""Offline character-token ROUGE-L/BLEU analysis. Never calls a model service."""
import argparse
import csv
import hashlib
import json
import math
import re
import statistics
import unicodedata
from collections import Counter
from pathlib import Path

HERE = Path(__file__).resolve().parent


def tokens(text):
    normalized = unicodedata.normalize("NFKC", text).lower()
    return re.findall(r"[\u3400-\u9fff]|[a-z0-9]+", normalized)


def rouge_l(hypothesis, reference):
    left, right = tokens(hypothesis), tokens(reference)
    if not left or not right:
        return 0.0
    previous = [0] * (len(right) + 1)
    for a in left:
        current = [0]
        for j, b in enumerate(right, 1):
            current.append(previous[j-1] + 1 if a == b else max(previous[j], current[-1]))
        previous = current
    return 2 * previous[-1] / (len(left) + len(right))


def corpus_bleu(pairs):
    """Unsmoothed BLEU-4, equal weights, clipped ngrams, corpus brevity penalty."""
    numerators, denominators = [0]*4, [0]*4
    hypothesis_length = reference_length = 0
    for hypothesis, reference in pairs:
        left, right = tokens(hypothesis), tokens(reference)
        hypothesis_length += len(left)
        reference_length += len(right)
        for order in range(1, 5):
            def counts(sequence):
                return Counter(tuple(sequence[i:i+order]) for i in range(len(sequence)-order+1))
            h, r = counts(left), counts(right)
            numerators[order-1] += sum((h & r).values())
            denominators[order-1] += sum(h.values())
    if not hypothesis_length or any(value == 0 for value in numerators + denominators):
        return 0.0
    penalty = min(1.0, math.exp(1-reference_length/hypothesis_length))
    return penalty * math.exp(sum(math.log(n/d) for n, d in zip(numerators, denominators))/4)


def metrics(pairs):
    return {"rouge_l_f1_macro": statistics.mean(rouge_l(h, r) for h, r in pairs),
            "bleu4_corpus_unsmoothed": corpus_bleu(pairs), "count": len(pairs)}


def read_run(path, dataset):
    with path.open(encoding="utf-8-sig", newline="") as stream:
        rows = [row for row in csv.DictReader(stream) if row.get("row_role") == "evaluation"]
    expected = {case["id"] for case in dataset["cases"]}
    by_id = {case["id"]: case for case in dataset["cases"]}
    ids = [row["case_id"] for row in rows]
    if len(ids) != 50 or set(ids) != expected:
        raise ValueError(f"{path}: require all 50 unique cases, found {len(ids)} rows, {len(set(ids))} unique IDs")
    if len({row["run_id"] for row in rows}) != 1:
        raise ValueError(f"{path}: mixed run IDs")
    for row in rows:
        if row.get("status") != "ok" or not row.get("answer", "").strip():
            raise ValueError(f"{path}: unsuccessful/empty output at {row['case_id']}")
        if hashlib.sha256(row["prompt"].encode("utf-8")).hexdigest() != row.get("prompt_sha256"):
            raise ValueError(f"{path}: prompt hash mismatch at {row['case_id']}")
        if row.get("dataset_version") != dataset["version"]:
            raise ValueError(f"{path}: dataset version mismatch")
        case = by_id[row["case_id"]]
        if row.get("question") != case["question"] or row.get("reference_answer") != case["reference_answer"]:
            raise ValueError(f"{path}: changed question/reference at {row['case_id']}")
    return {row["case_id"]: row for row in rows}


def measured(rows, field):
    values = []
    for row in rows:
        try:
            value = float(row.get(field, ""))
        except (TypeError, ValueError):
            continue
        if value > 0 and math.isfinite(value):
            values.append(value)
    return values


def write_review(rows, dataset, destination):
    if destination.exists():
        return  # Preserve annotations already entered by a reviewer.
    fields = ["run_id", "case_id", "question", "answer", "retrieved_context",
              "expected_evidence_quote", "reviewer", "unsupported_claim",
              "claim_quote", "evidence_pointer", "notes"]
    with destination.open("w", encoding="utf-8-sig", newline="") as stream:
        writer = csv.DictWriter(stream, fields)
        writer.writeheader()
        for case in dataset["cases"]:
            row = rows[case["id"]]
            writer.writerow({**{key: row.get(key, "") for key in fields},
                             "expected_evidence_quote": case["evidence_quote"]})


def review_summary(path, mobile):
    with path.open(encoding="utf-8-sig", newline="") as stream:
        reviews = list(csv.DictReader(stream))
    if len(reviews) != 50 or {row["case_id"] for row in reviews} != set(mobile):
        raise ValueError("Human review requires exactly one row per evaluation question.")
    counts = Counter()
    for review in reviews:
        original = mobile[review["case_id"]]
        if review.get("run_id") != original["run_id"] or review.get("answer") != original["answer"]:
            raise ValueError("Human review does not match this raw model output.")
        label = review.get("unsupported_claim", "").strip().lower()
        if not review.get("reviewer", "").strip() or label not in {"yes", "no", "uncertain"}:
            raise ValueError("Fill reviewer and unsupported_claim (yes/no/uncertain) for all 50 questions.")
        if label == "yes" and not (review.get("claim_quote") and review["claim_quote"] in original["answer"]):
            raise ValueError("Unsupported claim must include a verbatim quote from the generated answer.")
        if label == "no" and not review.get("evidence_pointer", "").strip():
            raise ValueError("Supported answers need an evidence pointer identifying a KB chunk/quote.")
        counts[label] += 1
    return {"reviewed_questions": 50, "unsupported_questions": counts["yes"],
            "unsupported_question_rate": counts["yes"]/50,
            "uncertain_questions": counts["uncertain"],
            "scope": "manual question-level review, not automatic fact verification"}


def compare(mobile_path, reference_path, output, annotations_path=None):
    dataset_bytes = (HERE / "dataset.json").read_bytes()
    dataset = json.loads(dataset_bytes.decode("utf-8-sig"))
    mobile = read_run(mobile_path, dataset)
    dataset_sha = hashlib.sha256(dataset_bytes).hexdigest()
    if any(row.get("dataset_sha256") != dataset_sha for row in mobile.values()):
        raise ValueError("Mobile CSV uses a different dataset snapshot.")
    cases = dataset["cases"]
    gold_pairs = [(mobile[case["id"]]["answer"], case["reference_answer"]) for case in cases]
    result = {"dataset_version": dataset["version"], "dataset_sha256": dataset_sha,
              "tokenization": "NFKC lowercase; each Han character, each Latin/digit run; punctuation dropped",
              "mobile_vs_gold": metrics(gold_pairs), "mobile_vs_reference": None,
              "claim_review_status": "PENDING_HUMAN_REVIEW", "threshold_status": "AWAITING_REFERENCE",
              "targets": {"rouge_l_f1_macro_gt": 0.70, "bleu4_corpus_gt": 0.50,
                          "decode_tokens_s_gte": 8, "ttft_ms_lt": 3000, "peak_memory_bytes_lt": 8_000_000_000}}
    rows = list(mobile.values())
    tps = measured(rows, "tokens_per_second")
    ttft = measured(rows, "ttft_ms")
    rss = measured(rows, "process_lifetime_peak_rss_bytes")
    pss = measured(rows, "peak_pss_bytes_sampled")
    result["mobile_telemetry"] = {
        "decode_tokens_s_median": statistics.median(tps) if tps else None,
        "decode_tokens_s_min": min(tps) if tps else None, "decode_coverage": len(tps),
        "ttft_ms_median": statistics.median(ttft) if ttft else None,
        "ttft_ms_max": max(ttft) if ttft else None, "ttft_coverage": len(ttft),
        "process_lifetime_peak_rss_bytes_max": max(rss) if rss else None,
        "sampled_peak_pss_bytes_max": max(pss) if pss else None,
        "memory_limit_conclusion": "SCOPED_PROCESS_MEASUREMENTS_ONLY; external/GPU allocations not established",
    }
    if reference_path:
        reference = read_run(reference_path, dataset)
        for case_id, row in mobile.items():
            other = reference[case_id]
            if row["prompt_sha256"] != other["prompt_sha256"] or row["dataset_sha256"] != other["dataset_sha256"]:
                raise ValueError(f"Unequal prompt or dataset at {case_id}.")
        comparison = metrics([(mobile[case["id"]]["answer"], reference[case["id"]]["answer"]) for case in cases])
        result["mobile_vs_reference"] = comparison
        result["reference_vs_gold"] = metrics([(reference[case["id"]]["answer"], case["reference_answer"]) for case in cases])
        real = all(row.get("run_kind") == "real" for row in rows + list(reference.values()))
        hardware = all(row.get("is_emulator", "").lower() == "false" for row in rows)
        precision = all(row.get("precision") in {"float32", "bfloat16", "float16"} for row in reference.values())
        result["synthetic_or_emulator"] = not (real and hardware)
        result["unquantized_reference"] = precision
        if real and hardware and precision and len(tps) == len(ttft) == 50:
            result["threshold_status"] = "MEASURED_COMPONENTS_REPORTED; MEMORY_AND_CLAIMS_NEED_REVIEW"
            result["measured_targets"] = {
                "rouge_l": comparison["rouge_l_f1_macro"] > 0.70,
                "bleu": comparison["bleu4_corpus_unsmoothed"] > 0.50,
                "all_50_decode_rates": min(tps) >= 8,
                "all_50_ttft": max(ttft) < 3000,
                "total_peak_memory": None,
            }
        else:
            result["threshold_status"] = "NOT_EVALUATED_SYNTHETIC_EMULATOR_OR_MISSING_TELEMETRY"
    output.mkdir(parents=True, exist_ok=True)
    if annotations_path:
        result["claim_review_status"] = "REVIEWED"
        result["human_review"] = review_summary(annotations_path, mobile)
    (output / "summary.json").write_text(json.dumps(result, ensure_ascii=False, indent=2)+"\n", encoding="utf-8-sig")
    write_review(mobile, dataset, output / "human-review.csv")
    print(json.dumps(result, ensure_ascii=False, indent=2))


def self_check():
    exact = "地震時先趴下掩護穩住"
    assert rouge_l(exact, exact) == 1
    assert rouge_l("地震", "颱風") == 0
    assert abs(corpus_bleu([(exact, exact)]) - 1) < 1e-10
    assert corpus_bleu([("地震", "颱風")]) == 0
    assert tokens("ＡＥＤ １１９，趴下") == ["aed", "119", "趴", "下"]
    assert 0 < rouge_l("趴下掩護", "趴下掩護穩住") < 1
    assert corpus_bleu([("甲乙", "甲乙")]) == 0  # No 4-grams, unsmoothed.
    print("Metric checks passed. These are synthetic fixtures, not model results.")


if __name__ == "__main__":
    parser = argparse.ArgumentParser()
    parser.add_argument("--mobile", type=Path)
    parser.add_argument("--reference", type=Path)
    parser.add_argument("--output", type=Path, default=HERE / "results")
    parser.add_argument("--self-check", action="store_true")
    parser.add_argument("--annotations", type=Path)
    args = parser.parse_args()
    if args.self_check:
        self_check()
    elif args.mobile:
        compare(args.mobile, args.reference, args.output, args.annotations)
    else:
        parser.error("--mobile or --self-check is required")
