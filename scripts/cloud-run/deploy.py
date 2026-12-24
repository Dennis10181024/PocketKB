"""Run from a private Google Cloud Shell terminal, in a dedicated test project."""
import argparse
import getpass
import hashlib
import json
from pathlib import Path
import re
import secrets
import shutil
import subprocess
import sys
import tempfile
import time
import urllib.error
import urllib.request

REGION = "asia-east1"
SERVICE = "pocketkb-images"
API_SECRET = "pocketkb-gemini"
TEAM_SECRET = "pocketkb-invites"
SCRIPTS = Path(__file__).resolve().parent.parent


def stage(out):
    """Explicit allowlist. Never upload the project root or local credentials."""
    (out / "cloud-run").mkdir()
    shutil.copyfile(SCRIPTS / "opening-image.js", out / "opening-image.js")
    for name in ("quota.js", "service.js"):
        shutil.copyfile(SCRIPTS / "cloud-run" / name, out / "cloud-run" / name)
    shutil.copyfile(SCRIPTS / "cloud-run/Dockerfile", out / "Dockerfile")


class NoRedirect(urllib.request.HTTPRedirectHandler):
    def redirect_request(self, *args):
        return None


def probe(url, token):
    # Only a HEAD, no JPEG, no Gemini charge. Never place an invitation in a URL.
    req = urllib.request.Request(url + "/opening-image", method="HEAD",
        headers={"X-Play-Code": token, "X-Scenario": "drill_fire_dorm"})
    client = urllib.request.build_opener(NoRedirect())
    for attempt in range(5):
        try:
            with client.open(req, timeout=30) as res:
                if res.status == 204 and res.headers.get("X-Photo-Remaining", "").isdigit():
                    return int(res.headers["X-Photo-Remaining"])
        except urllib.error.HTTPError as err:
            if err.code == 429 and err.headers.get("X-Photo-Remaining") == "0":
                return 0
            if attempt == 4:
                raise RuntimeError("配對測試失敗，HTTP " + str(err.code)) from None
        except urllib.error.URLError:
            pass
        time.sleep(4)
    raise RuntimeError("無法驗證 Cloud Run，請確認網址、網路與 IAM。")


def deploy(project, replace_key=False):
    if not re.fullmatch(r"[a-z][a-z0-9-]{4,28}[a-z0-9]", project):
        raise ValueError("請輸入 Google Cloud 專案 ID，不是專案名稱或數字編號。")

    def gc(*args, data=None, stream=False, exists=False):
        cmd = ["gcloud", "--quiet", "--project", project, *args]
        result = subprocess.run(cmd, input=data, text=True, check=not exists,
                                stdout=None if stream else subprocess.PIPE,
                                stderr=subprocess.DEVNULL if exists else None)
        if exists:
            return result.returncode == 0
        return (result.stdout or "").strip()

    number = gc("projects", "describe", project, "--format=value(projectNumber)")
    if not re.fullmatch(r"[1-9][0-9]{4,19}", number):
        raise RuntimeError("無法確認專案編號。")
    if gc("billing", "projects", "describe", project, "--format=value(billingEnabled)").lower() != "true":
        raise RuntimeError("請先在同一個專案啟用帳單，再重新執行。")
    print(f"專案 {project} / {number}，台灣區。會建立可公開連線、需邀請碼的服務、兩個服務帳戶、建置資源、密鑰與私有計數儲存桶。可能產生費用。")
    if input("請確認是 PocketKB 專用專案，再輸入一次專案 ID 繼續：").strip() != project:
        raise RuntimeError("已取消，未建立資源。")
    gc("services", "enable", "run.googleapis.com", "cloudbuild.googleapis.com",
       "artifactregistry.googleapis.com", "iam.googleapis.com", "secretmanager.googleapis.com",
       "storage.googleapis.com", "generativelanguage.googleapis.com", stream=True)
    if gc("run", "services", "describe", SERVICE, "--region", REGION, exists=True):
        owner = gc("run", "services", "describe", SERVICE, "--region", REGION,
                   "--format=value(metadata.labels.pocketkb)")
        if owner != "images":
            raise RuntimeError("指定名稱已有其他服務，已停止。請使用新的專案。")

    def account(name):
        email = name + "@" + project + ".iam.gserviceaccount.com"
        if not gc("iam", "service-accounts", "describe", email, exists=True):
            gc("iam", "service-accounts", "create", name)
        return email

    runtime = account("pocketkb-photo")
    builder = account("pocketkb-builder")
    gc("projects", "add-iam-policy-binding", project, "--condition=None",
       "--member=serviceAccount:" + builder, "--role=roles/run.builder", "--format=none")
    bucket = "pocketkb-usage-" + number
    uri = "gs://" + bucket
    if not gc("storage", "buckets", "describe", uri, exists=True):
        gc("storage", "buckets", "create", uri, "--location", REGION,
           "--uniform-bucket-level-access", "--public-access-prevention")
        gc("storage", "cp", "-", uri + "/usage.json", "--if-generation-match=0",
           data='{"version":1,"used":{}}')
    else:
        bucket_info = json.loads(gc("storage", "buckets", "describe", uri, "--raw", "--format=json"))
        if (str(bucket_info.get("projectNumber")) != number or
                bucket_info.get("iamConfiguration", {}).get("publicAccessPrevention") != "enforced"):
            raise RuntimeError("請確認計數儲存桶屬於此專案且禁止公開存取。")
        gc("storage", "objects", "describe", uri + "/usage.json")
    gc("storage", "buckets", "add-iam-policy-binding", uri,
       "--member=serviceAccount:" + runtime, "--role=roles/storage.objectUser", "--format=none")

    def write_secret(name, value, exists):
        cmd = ["versions", "add", name] if exists else ["create", name, "--replication-policy=automatic"]
        gc("secrets", *cmd, "--data-file=-", data=value)

    existing = gc("secrets", "describe", API_SECRET, exists=True)
    if not existing or replace_key:
        key = getpass.getpass("請貼上 Gemini API 金鑰，輸入時不顯示：").strip()
        if len(key) < 20 or any(c.isspace() for c in key):
            raise ValueError("金鑰格式異常，未儲存。")
        write_secret(API_SECRET, key, existing)
        del key
    gc("secrets", "add-iam-policy-binding", API_SECRET,
       "--member=serviceAccount:" + runtime, "--role=roles/secretmanager.secretAccessor", "--format=none")
    if not gc("secrets", "describe", TEAM_SECRET, exists=True):
        write_secret(TEAM_SECRET, json.dumps([secrets.token_hex(16) for _ in range(2)]), False)
    codes = json.loads(gc("secrets", "versions", "access", "latest", "--secret", TEAM_SECRET))
    if len(codes) != 2 or not all(re.fullmatch("[a-f0-9]{32}", code) for code in codes):
        raise RuntimeError("邀請碼資料格式不符。")
    tokens = [f"PK14.{number}.{code}" for code in codes]
    hashes = ".".join(hashlib.sha256(t.encode()).hexdigest() for t in tokens)
    with tempfile.TemporaryDirectory() as tmp:
        stage(Path(tmp))
        gc("run", "deploy", SERVICE, "--source", tmp, "--region", REGION, "--port", "8080",
           "--update-labels=pocketkb=images", "--no-invoker-iam-check", "--min=0", "--max=2",
           "--concurrency=1", "--cpu=1", "--memory=512Mi", "--timeout=90s",
           "--service-account", runtime, "--build-service-account",
           f"projects/{project}/serviceAccounts/{builder}", "--set-secrets=GEMINI_API_KEY=" + API_SECRET + ":latest",
           "--set-env-vars=PK_TOTAL=10,PK_PER_INVITE=5,PK_BUCKET=" + bucket + ",PK_INVITES=" + hashes,
           stream=True)
    url = f"https://{SERVICE}-{number}.{REGION}.run.app"
    left = [probe(url, token) for token in tokens]
    print("已完成服務配對檢查，尚未付費生成。請勿公開邀請碼或分享終端機截圖。")
    for i, token in enumerate(tokens):
        print(f"第 {i+1} 組（剩餘 {left[i]} 次）  {token}")


if __name__ == "__main__":
    parser = argparse.ArgumentParser(description="PocketKB 私人試玩用圖片服務")
    parser.add_argument("project", nargs="?")
    parser.add_argument("--replace-key", action="store_true", help="建立 Gemini 金鑰新版本")
    args = parser.parse_args()
    try:
        if not sys.stdin.isatty() or not shutil.which("gcloud"):
            raise RuntimeError("請在 Google Cloud Shell 互動終端機執行。")
        deploy(args.project or input("請輸入剛才建立的 Google Cloud 專案 ID：").strip(), args.replace_key)
    except (ValueError, RuntimeError, subprocess.CalledProcessError, OSError) as err:
        sys.exit(f"部署未完成。{err}")
