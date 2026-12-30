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
    return 0


if __name__ == "__main__":
    sys.exit(main())
