#!/usr/bin/env python3
"""بارگذاری کتابخانه دستورالعمل‌های استاندارد در Cloud Firestore.

- دستورالعمل‌ها با وضعیت PENDING (در انتظار تأیید مدیر) و published=false ثبت می‌شوند؛
  مهر تأیید سبز فقط پس از تأیید واقعی مدیر در برنامه درج می‌شود.
- کدهایی که از قبل در Firestore وجود دارند (با همان code) هرگز بازنویسی نمی‌شوند.
- از REST API گوگل با توکن ورود مدیر (بدون کلید ادمین) استفاده می‌شود.
"""
import base64
import io
import json
import os
import re
import sys
import time
import urllib.error
import urllib.parse
import urllib.request

sys.stdout = io.TextIOWrapper(sys.stdout.buffer, encoding="utf-8")

FILES = [
    "app/src/main/java/ir/hse/system/core/instructions/InstructionLibrary.kt",
    "app/src/main/java/ir/hse/system/core/instructions/InstructionLibraryPart2.kt",
    "app/src/main/java/ir/hse/system/core/instructions/InstructionLibraryPart3.kt",
    "app/src/main/java/ir/hse/system/core/instructions/InstructionLibraryPart4.kt",
]
REQUIRED = [
    "code", "title", "category", "keywords", "summary", "purpose", "scope",
    "referencesText", "definitionsText", "responsibilitiesText", "procedureText", "attachmentsText",
]
FIELD_RE = re.compile(r'(\w+)\s*=\s*"')
ESCAPES = {"n": "\n", "t": "\t", '"': '"', "\\": "\\", "$": "$", "'": "'"}


def parse_library(path):
    with open(path, encoding="utf-8") as f:
        src = f.read()
    items, pos = [], 0
    while True:
        start = src.find("LibraryInstruction(", pos)
        if start < 0:
            break
        i = start + len("LibraryInstruction(")
        fields = {}
        while True:
            m = FIELD_RE.search(src, i)
            close = src.find(")", i)
            if m is None or (close != -1 and close < m.start()):
                break
            key, j, buf = m.group(1), m.end(), []
            while j < len(src):
                ch = src[j]
                if ch == "\\":
                    buf.append(ESCAPES.get(src[j + 1], src[j + 1]))
                    j += 2
                elif ch == '"':
                    j += 1
                    break
                else:
                    buf.append(ch)
                    j += 1
            fields[key] = "".join(buf)
            i = j
        if fields:
            items.append(fields)
        pos = max(i, start + len("LibraryInstruction("))
    return items


def load_library():
    items = []
    for path in FILES:
        items.extend(parse_library(path))
    for it in items:
        missing = [k for k in REQUIRED if not it.get(k)]
        if missing:
            raise SystemExit(f"Library item {it.get('code')} missing fields: {missing}")
    if len(items) != 28:
        raise SystemExit(f"Expected 28 library instructions, parsed {len(items)}")
    return items


def http_json(method, url, token=None, body=None):
    data = json.dumps(body, ensure_ascii=False).encode("utf-8") if body is not None else None
    req = urllib.request.Request(url, data=data, method=method)
    req.add_header("Content-Type", "application/json; charset=utf-8")
    if token:
        req.add_header("Authorization", f"Bearer {token}")
    try:
        with urllib.request.urlopen(req, timeout=60) as res:
            return json.loads(res.read().decode("utf-8") or "{}")
    except urllib.error.HTTPError as e:
        detail = e.read().decode("utf-8", "replace")[:1500]
        raise RuntimeError(f"HTTP {e.code} {method} {url}\n{detail}") from None


def service_config():
    raw = (os.environ.get("GOOGLE_SERVICES_JSON") or "").strip()
    if not raw:
        raise SystemExit("Secret GOOGLE_SERVICES_JSON is not set")
    if not raw.startswith("{"):
        raw = base64.b64decode(raw).decode("utf-8")
    cfg = json.loads(raw)
    project_id = cfg["project_info"]["project_id"]
    api_key = cfg["client"][0]["api_key"][0]["current_key"]
    return project_id, api_key


def jwt_claims(token):
    payload = token.split(".")[1]
    payload += "=" * (-len(payload) % 4)
    return json.loads(base64.urlsafe_b64decode(payload).decode("utf-8"))


def sign_in(api_key, email, password):
    url = f"https://identitytoolkit.googleapis.com/v1/accounts:signInWithPassword?key={api_key}"
    res = http_json("POST", url, body={"email": email, "password": password, "returnSecureToken": True})
    return res["idToken"], res.get("localId", "")


def docs_base(project_id):
    return f"https://firestore.googleapis.com/v1/projects/{project_id}/databases/(default)/documents/instructions"


def list_docs(project_id, token):
    docs, page_token = [], None
    while True:
        url = docs_base(project_id) + "?pageSize=300"
        if page_token:
            url += "&pageToken=" + urllib.parse.quote(page_token)
        res = http_json("GET", url, token=token)
        docs.extend(res.get("documents", []))
        page_token = res.get("nextPageToken")
        if not page_token:
            return docs


def to_fs_fields(d):
    out = {}
    for k, v in d.items():
        if isinstance(v, bool):
            out[k] = {"booleanValue": v}
        elif isinstance(v, int):
            out[k] = {"integerValue": str(v)}
        else:
            out[k] = {"stringValue": v}
    return out


def doc_code(doc):
    try:
        return doc["fields"]["code"]["stringValue"]
    except Exception:
        return ""


def doc_status(doc):
    try:
        f = doc["fields"]
        st = f.get("approvalStatus", {}).get("stringValue", "?")
        pub = f.get("published", {}).get("booleanValue", False)
        return f"{st}{' (منتشرشده)' if pub else ''}"
    except Exception:
        return "?"


def main():
    items = load_library()
    project_id, api_key = service_config()
    email = (os.environ.get("HSE_ADMIN_EMAIL") or "admin@hse.local").strip()
    password = os.environ.get("HSE_ADMIN_PASSWORD") or "Admin@123"
    print(f"Project: {project_id} | Admin: {email}")

    token, uid = sign_in(api_key, email, password)
    claims = jwt_claims(token)
    role = claims.get("role", "")
    print(f"Signed in uid={uid} role={role or '(none)'}")
    if role not in ("SUPER_ADMIN", "HSE_MANAGER", "DOC_CONTROL"):
        raise SystemExit(f"Admin token role '{role}' is not allowed by Firestore rules to write instructions")

    existing = list_docs(project_id, token)
    existing_codes = {doc_code(d) for d in existing if doc_code(d)}
    existing_ids = {d["name"].rsplit("/", 1)[-1] for d in existing}
    print(f"Existing instructions: {len(existing)} -> {sorted(existing_codes)}")

    now = int(time.time() * 1000)
    created, skipped, failed = [], [], []
    for it in items:
        doc_id = "lib-" + it["code"].lower()
        if it["code"] in existing_codes or doc_id in existing_ids:
            skipped.append(it["code"])
            print(f"SKIP   {it['code']} (already exists)")
            continue
        doc = {
            "id": doc_id,
            "code": it["code"],
            "title": it["title"],
            "category": it["category"],
            "docVersion": "۱.۰",
            "validUntil": 0,
            "summary": it["summary"],
            "body": it["procedureText"],
            "filePath": "",
            "fileUrl": "",
            "published": False,
            "keywords": it["keywords"],
            "purpose": it["purpose"],
            "scope": it["scope"],
            "referencesText": it["referencesText"],
            "definitionsText": it["definitionsText"],
            "responsibilitiesText": it["responsibilitiesText"],
            "procedureText": it["procedureText"],
            "attachmentsText": it["attachmentsText"],
            "revisionNote": "ایجاد مدرک",
            "approvalStatus": "PENDING",
            "approvedBy": "",
            "approvedById": "",
            "approvedAt": 0,
            "createdAt": now,
            "updatedAt": now,
            "createdBy": "کتابخانه استاندارد HSE",
            "syncState": "SYNCED",
            "version": 1,
        }
        url = docs_base(project_id) + "?documentId=" + urllib.parse.quote(doc_id)
        try:
            http_json("POST", url, token=token, body={"fields": to_fs_fields(doc)})
            created.append(it["code"])
            print(f"CREATE {it['code']} -> {doc_id}")
        except RuntimeError as e:
            if "ALREADY_EXISTS" in str(e):
                skipped.append(it["code"])
                print(f"SKIP   {it['code']} (already exists)")
            else:
                failed.append(it["code"])
                print(f"FAIL   {it['code']}: {e}")

    final = list_docs(project_id, token)
    print(f"\nCloud instructions now ({len(final)}):")
    for d in sorted(final, key=doc_code):
        print(f"  {doc_code(d)} | {d['name'].rsplit('/', 1)[-1]} | {doc_status(d)}")
    print(f"\nCreated: {len(created)} | Skipped: {len(skipped)} | Failed: {len(failed)}")
    if failed:
        raise SystemExit(1)


if __name__ == "__main__":
    main()
