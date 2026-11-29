"""Run the same mobile-exported prompts against local, unquantized Gemma weights.

Weights and Python dependencies must already be installed. No API or inference
server is contacted, and local_files_only prevents implicit model downloads.
"""
import argparse
import csv
import hashlib
import json
import os
import platform
import time
import uuid
from pathlib import Path

from score import HERE, read_run


def run(args):
    import torch
    import transformers
    from transformers import AutoModelForMultimodalLM, AutoProcessor
    from transformers.generation.streamers import BaseStreamer

    dataset_bytes = (HERE / "dataset.json").read_bytes()
    dataset = json.loads(dataset_bytes.decode("utf-8-sig"))
    mobile = read_run(args.mobile, dataset)
    if args.output.exists():
        raise FileExistsError("Choose a new output CSV so existing measurements remain intact.")
    if any(row.get("dataset_sha256") != hashlib.sha256(dataset_bytes).hexdigest() for row in mobile.values()):
        raise ValueError("Input CSV does not match this dataset snapshot.")
    model_path = args.model.resolve(strict=True)
    config = json.loads((model_path / "config.json").read_text(encoding="utf-8"))
    if config.get("model_type") != "gemma4" or config.get("quantization_config"):
        raise ValueError("Reference requires an unquantized Gemma 4 checkpoint.")
    text_config = config.get("text_config", {})
    if text_config.get("hidden_size") != 1536 or text_config.get("num_hidden_layers") != 35:
        raise ValueError("Reference checkpoint config does not match Gemma 4 E2B.")
    os.environ["HF_HUB_OFFLINE"] = "1"
    os.environ["TRANSFORMERS_OFFLINE"] = "1"
    processor = AutoProcessor.from_pretrained(model_path, local_files_only=True)
    started = time.perf_counter()
    model = AutoModelForMultimodalLM.from_pretrained(
        model_path, local_files_only=True, dtype=getattr(torch, args.dtype), device_map=args.device_map)
    model.eval()
    if getattr(model, "is_quantized", False):
        raise ValueError("A quantized reference cannot be labeled unquantized.")
    load_ms = (time.perf_counter()-started)*1000
    run_id = "reference-"+uuid.uuid4().hex[:12]
    fields = list(next(iter(mobile.values())).keys())
    fields += [field for field in ("reference_checkpoint_revision",) if field not in fields]
    metadata = {"run_id": run_id, "run_kind": "real", "model_path": str(model_path),
                "checkpoint_revision": args.checkpoint_revision, "precision": args.dtype,
                "load_ms": load_ms, "transformers": transformers.__version__, "torch": torch.__version__,
                "device_map": args.device_map, "status": "RUNNING", "completed": 0,
                "checkpoint_note": "Operator must verify that this local snapshot matches the supplied upstream revision.",
                "generation": "greedy; max_new_tokens=256; thinking disabled; warmup=1"}
    args.output.parent.mkdir(parents=True, exist_ok=True)
    metadata_path = args.output.with_suffix(".json")
    def save_metadata():
        metadata_path.write_text(json.dumps(metadata, ensure_ascii=False, indent=2)+"\n", encoding="utf-8-sig")

    class FirstTokenStreamer(BaseStreamer):
        def __init__(self):
            self.prompt_received = False
            self.first = None

        def put(self, value):
            if not self.prompt_received:
                self.prompt_received = True
            elif self.first is None:
                if torch.cuda.is_available():
                    torch.cuda.synchronize()
                self.first = time.perf_counter()

        def end(self):
            pass

    save_metadata()
    try:
        with args.output.open("x", encoding="utf-8-sig", newline="") as stream:
            writer = csv.DictWriter(stream, fields)
            writer.writeheader()
            ordered = list(mobile.values())
            for index, source in enumerate([ordered[0]]+ordered):
                prompt = source["prompt"]
                messages = [{"role": "user", "content": prompt}]
                inputs = processor.apply_chat_template(messages, tokenize=True, return_dict=True,
                    return_tensors="pt", add_generation_prompt=True, enable_thinking=False).to(model.device)
                tracker = FirstTokenStreamer()
                if torch.cuda.is_available():
                    torch.cuda.synchronize()
                    torch.cuda.reset_peak_memory_stats()
                t0 = time.perf_counter()
                with torch.inference_mode():
                    generated = model.generate(**inputs, max_new_tokens=256, do_sample=False,
                                               streamer=tracker)
                if torch.cuda.is_available():
                    torch.cuda.synchronize()
                ended = time.perf_counter()
                ids = generated[0][inputs["input_ids"].shape[-1]:]
                answer = processor.decode(ids, skip_special_tokens=True)
                count = int(ids.shape[-1])
                elapsed = ended-t0
                ttft_ms = (tracker.first-t0)*1000 if tracker.first is not None else None
                tps = (count-1)/(ended-tracker.first) if tracker.first is not None and count > 1 else None
                row = {**source, "run_id": run_id, "run_kind": "real",
                       "row_role": "warmup" if index == 0 else "evaluation",
                       "model": "google/gemma-4-E2B-it", "model_sha256": "",
                       "reference_checkpoint_revision": args.checkpoint_revision,
                       "precision": args.dtype, "runtime": f"transformers {transformers.__version__}",
                       "backend": str(model.hf_device_map), "device": platform.platform(),
                       "is_emulator": "false", "status": "ok", "answer": answer,
                       "duration_ms": elapsed*1000, "ttft_ms": ttft_ms,
                       "first_fragment_ms": "", "output_tokens": count, "tokens_per_second": tps,
                       "peak_pss_bytes_sampled": "", "process_lifetime_peak_rss_bytes": "",
                       "memory_scope": "reference GPU allocation only; host memory not measured", "error": ""}
                writer.writerow(row)
                stream.flush()
                if index:
                    metadata["completed"] = index
                if torch.cuda.is_available():
                    metadata["cuda_max_memory_allocated_bytes_last_question"] = torch.cuda.max_memory_allocated()
                save_metadata()
                print(f"{index}/50 {'warmup' if index == 0 else source['case_id']}", flush=True)
        metadata["status"] = "COMPLETE"
    except BaseException:
        metadata["status"] = "FAILED_OR_INTERRUPTED"
        raise
    finally:
        save_metadata()


if __name__ == "__main__":
    parser = argparse.ArgumentParser()
    parser.add_argument("--mobile", type=Path, required=True, help="Unmodified 50-item Android CSV export.")
    parser.add_argument("--model", type=Path, required=True, help="Local google/gemma-4-E2B-it snapshot directory.")
    parser.add_argument("--checkpoint-revision", required=True, help="Pinned upstream commit/revision of this local snapshot.")
    parser.add_argument("--dtype", choices=("float32", "bfloat16", "float16"), default="bfloat16")
    parser.add_argument("--device-map", default="auto")
    parser.add_argument("--output", type=Path, required=True)
    run(parser.parse_args())
