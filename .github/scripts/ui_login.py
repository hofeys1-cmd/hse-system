#!/usr/bin/env python3
"""ورود خودکار با حساب ادمین روی صفحه ورود اپ HSE (کامپوز) و بررسی داشبورد."""
import re
import subprocess
import sys
import time
import xml.etree.ElementTree as ET


def sh(*args):
    return subprocess.run(args, capture_output=True, text=True).stdout


def dump():
    sh("adb", "shell", "uiautomator", "dump", "/sdcard/ui.xml")
    sh("adb", "pull", "/sdcard/ui.xml", "ui-dump.xml")
    try:
        with open("ui-dump.xml", encoding="utf-8") as f:
            return f.read()
    except Exception:
        return ""


def nodes(xml):
    try:
        root = ET.fromstring(xml.strip())
    except Exception:
        return []
    return list(root.iter("node"))


def center(n):
    nums = list(map(int, re.findall(r"\d+", n.get("bounds", ""))))
    if len(nums) < 4:
        return None
    return ((nums[0] + nums[2]) // 2, (nums[1] + nums[3]) // 2)


def tap(n, pause=1.2):
    c = center(n)
    if not c:
        return False
    sh("adb", "shell", "input", "tap", str(c[0]), str(c[1]))
    time.sleep(pause)
    return True


def edits(xml):
    return [
        n
        for n in nodes(xml)
        if ("EditText" in (n.get("class") or "")) or (n.get("password") == "true")
    ]


def find_text(xml, substr):
    for n in nodes(xml):
        t = (n.get("text") or "") + " " + (n.get("content-desc") or "")
        if substr in t:
            return n
    return None


def find_clickable_text(xml, substr):
    try:
        root = ET.fromstring(xml.strip())
    except Exception:
        return None
    for n in root.iter("node"):
        if n.get("clickable") == "true":
            texts = "".join(
                (d.get("text") or "") + (d.get("content-desc") or "") for d in n.iter("node")
            )
            if substr in texts:
                return n
    return None


def on_dashboard(xml):
    # نکته: bool(عنصر XML بدون فرزند) در ElementTree برابر False است؛ پس صریح با is not None بررسی می‌شود
    return any(
        find_text(xml, key) is not None
        for key in ("دسترسی سریع", "خوش آمدید", "آخرین فعالیت")
    )


def wait_for(pred, attempts=10, interval=2.0, label=""):
    xml = ""
    for i in range(attempts):
        time.sleep(interval)
        xml = dump()
        if pred(xml):
            print("OK:", label, "attempt", i + 1)
            return xml
    print("TIMEOUT:", label)
    return xml


def find_clickables(xml, substr):
    try:
        root = ET.fromstring(xml.strip())
    except Exception:
        return []
    result = []
    for n in root.iter("node"):
        if n.get("clickable") == "true":
            agg = "".join(
                ((d.get("text") or "") + " " + (d.get("content-desc") or "")) for d in n.iter("node")
            )
            if substr in agg:
                result.append((n, agg))
    return result


def save_shot(name):
    with open(name, "wb") as f:
        f.write(subprocess.run(["adb", "exec-out", "screencap", "-p"], capture_output=True).stdout)
    print("saved", name)


def pdf_ready(xml):
    return ("صفحه ۱ از" in xml) and ("در حال آماده‌سازی" not in xml)


def tap_back():
    xml = dump()
    back_btn = find_clickable_text(xml, "بازگشت")
    if back_btn is not None:
        tap(back_btn, pause=1.8)
    else:
        sh("adb", "shell", "input", "keyevent", "4")
        time.sleep(1.8)


def run_instructions_flow():
    """قالب رسمی PDF → دستورالعمل در انتظار تأیید → نمایش PDF → تأیید مدیر → مهر تأیید سبز"""
    xml = dump()
    tile = None
    for key in ("دستورالعمل‌ها", "دستورالعمل ها", "دستورالعمل"):
        cands = find_clickables(xml, key)
        if cands:
            tile = cands[0][0]
            break
    if tile is None:
        sh("adb", "shell", "input", "swipe", "540", "1500", "540", "900", "300")
        time.sleep(1.5)
        xml = dump()
        cands = find_clickables(xml, "دستورالعمل")
        if cands:
            tile = cands[0][0]
    if tile is None:
        print("INSTRUCTIONS: quick tile not found")
        return
    tap(tile, pause=2.0)
    xml = wait_for(lambda x: "قالب رسمی دستورالعمل" in x, 10, 2.0, "instructions screen")
    save_shot("screenshot-instructions-list.png")

    # ۱) نمایش قالب رسمی دستورالعمل (PDF) — فقط مطالعه در برنامه
    template = find_clickable_text(xml, "قالب رسمی دستورالعمل")
    if template is None:
        print("INSTRUCTIONS: template card not found")
    else:
        tap(template, pause=2.0)
        xml = wait_for(lambda x: ("صفحه ۱ از" in x) or ("در حال آماده‌سازی" in x), 8, 1.5, "template screen")
        xml = wait_for(pdf_ready, 15, 2.0, "template pdf rendered")
        time.sleep(1.0)
        save_shot("screenshot-template.png")
        tap_back()
        xml = dump()

    def find_pending(x):
        for n, agg in find_clickables(x, "در انتظار تأیید"):
            if "INS-" in agg:
                return n
        return None

    pending = find_pending(xml)
    tries = 0
    while pending is None and tries < 6:
        sh("adb", "shell", "input", "swipe", "540", "1700", "540", "1100", "500")
        time.sleep(1.8)
        xml = dump()
        pending = find_pending(xml)
        tries += 1

    if pending is None:
        print("INSTRUCTIONS: no pending instruction found; opening approved one")
        approved = None

        def find_approved(x):
            for n, agg in find_clickables(x, "تأیید شده"):
                if "INS-" in agg:
                    return n
            return None

        approved = find_approved(xml)
        for _ in range(6):
            if approved is not None:
                break
            sh("adb", "shell", "input", "swipe", "540", "1100", "540", "1700", "500")
            time.sleep(1.5)
            xml = dump()
            approved = find_approved(xml)
        if approved is None:
            print("INSTRUCTIONS: approved card not found either")
            return
        tap(approved, pause=2.0)
        xml = wait_for(pdf_ready, 15, 2.0, "approved pdf rendered")
        time.sleep(1.0)
        save_shot("screenshot-instruction-approved.png")
        sh("adb", "shell", "input", "swipe", "540", "1750", "540", "1050", "450")
        time.sleep(2.0)
        save_shot("screenshot-instruction-approved-seal.png")
        tap_back()
        save_shot("screenshot-instructions-list.png")
        print("INSTRUCTIONS FLOW DONE (approved only)")
        return

    tap(pending, pause=2.0)
    xml = wait_for(pdf_ready, 15, 2.0, "pending pdf rendered")
    time.sleep(1.0)
    save_shot("screenshot-instruction-pending.png")

    # اسکرول در PDF پیش‌نویس برای بررسی صفحات داخلی (سربرگ، وضعیت ویرایش، فهرست)
    for i in range(1, 4):
        sh("adb", "shell", "input", "swipe", "540", "1750", "540", "950", "600")
        time.sleep(2.0)
        save_shot(f"screenshot-instruction-inner{i}.png")
    xml = dump()

    approve = None
    for n, agg in find_clickables(xml, "تأیید و انتشار"):
        if "درج مهر" in agg:
            approve = n
            break
    if approve is None:
        print("INSTRUCTIONS: approve button not found")
        return
    tap(approve, pause=1.5)
    xml = wait_for(lambda x: "تأیید و انتشار دستورالعمل" in x, 5, 1.2, "approve confirm dialog")

    confirm = None
    try:
        root = ET.fromstring(xml.strip())
        for n in root.iter("node"):
            if n.get("clickable") == "true":
                agg = "".join((d.get("text") or "") for d in n.iter("node")).strip()
                if agg == "تأیید و انتشار":
                    confirm = n
    except Exception:
        pass
    if confirm is None:
        print("INSTRUCTIONS: confirm button not found")
        return
    tap(confirm, pause=2.5)

    wait_for(lambda x: "دارای مهر تأیید سبز" in x, 10, 2.0, "approved state")
    time.sleep(3.0)
    xml = wait_for(pdf_ready, 15, 2.0, "approved pdf rendered")
    time.sleep(1.0)
    save_shot("screenshot-instruction-approved.png")

    # اسکرول داخل PDF تا پایین صفحه اول و مهر تأیید سبز نمایان شود
    sh("adb", "shell", "input", "swipe", "540", "1750", "540", "1050", "450")
    time.sleep(2.0)
    save_shot("screenshot-instruction-approved-seal.png")

    tap_back()
    xml = dump()
    print("LIST SCREEN TITLE/SAMPLE:", "دستورالعمل‌ها" in xml)
    save_shot("screenshot-instructions-list.png")
    print("INSTRUCTIONS FLOW DONE")


def main():
    xml = dump()
    if on_dashboard(xml):
        print("Already on dashboard.")
        return 0

    eds = edits(xml)
    print("EditTexts found:", len(eds))
    if len(eds) < 2:
        print("Login fields not found; UI tree sample:")
        for n in nodes(xml)[:80]:
            t = (n.get("text") or "").strip()
            cls = n.get("class", "")
            if t or "Edit" in cls:
                print("  ", cls, "|", t[:60], "|", n.get("bounds"))
        return 1

    # نام کاربری
    tap(eds[0])
    sh("adb", "shell", "input", "text", "admin")
    time.sleep(1.0)
    # بستن کیبورد تا فیلد رمز عبور دوباره در نمای صفحه قرار بگیرد
    sh("adb", "shell", "input", "keyevent", "4")
    time.sleep(1.5)

    # رمز عبور
    xml = dump()
    eds = edits(xml)
    pw = next((n for n in eds if n.get("password") == "true"), None)
    if pw is None and len(eds) > 1:
        pw = eds[1]
    if pw is None:
        print("Password field not found")
        return 1
    tap(pw)
    sh("adb", "shell", "input", "text", "Admin@123")
    time.sleep(1.0)

    # بستن کیبورد
    sh("adb", "shell", "input", "keyevent", "4")
    time.sleep(1.5)

    # دکمه ورود
    xml = dump()
    btn = find_clickable_text(xml, "ورود به سامانه") or find_clickable_text(xml, "ورود")
    print("login button found:", btn is not None)
    if btn:
        tap(btn, pause=0.5)

    # انتظار برای ورود ابری
    for i in range(8):
        time.sleep(5)
        xml = dump()
        if on_dashboard(xml):
            print("LOGIN SUCCESS on attempt", i + 1)
            break
    else:
        print("LOGIN NOT CONFIRMED")
        for n in nodes(xml):
            t = (n.get("text") or "").strip()
            if t:
                print("  text:", t[:90])

    with open("screenshot-dashboard.png", "wb") as f:
        f.write(subprocess.run(["adb", "exec-out", "screencap", "-p"], capture_output=True).stdout)
    print("dashboard screenshot saved")

    # اسکرول به پایین داشبورد: دسترسی سریع و آخرین فعالیت‌ها
    sh("adb", "shell", "input", "swipe", "540", "1900", "540", "700", "400")
    time.sleep(2.0)
    with open("screenshot-dashboard-bottom.png", "wb") as f:
        f.write(subprocess.run(["adb", "exec-out", "screencap", "-p"], capture_output=True).stdout)
    print("dashboard bottom screenshot saved")
    try:
        run_instructions_flow()
    except Exception as e:
        print("INSTRUCTIONS FLOW ERROR:", e)
    return 0


if __name__ == "__main__":
    sys.exit(main())
