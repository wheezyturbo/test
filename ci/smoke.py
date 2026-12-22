"""Installs every release APK on the running emulator, walks through it and saves screenshots.

Fails if an app crashes or an expected label never appears.
"""
import re
import subprocess
import sys
import time
import xml.etree.ElementTree as ET
from pathlib import Path

OUT = Path(sys.argv[1])
OUT.mkdir(parents=True, exist_ok=True)


def adb(*args, binary=False):
    done = subprocess.run(["adb", *args], capture_output=True, timeout=120)
    return done.stdout if binary else done.stdout.decode(errors="replace")


def nodes():
    adb("shell", "rm", "-f", "/sdcard/ui.xml")
    said = adb("shell", "uiautomator", "dump", "/sdcard/ui.xml", "2>&1")
    text = adb("exec-out", "cat", "/sdcard/ui.xml")
    if "<hierarchy" not in text:
        print("No screen contents:", said.strip()[-200:], flush=True)
        return []
    return list(ET.fromstring(text[text.index("<hierarchy"):]).iter("node"))


def find(label, last=False, wait=90):
    """Centre of the first node whose text or description equals the label, then of one starting with it.

    The wait is long because build machines can be slow. It ends as soon as the label shows up.
    """
    seen = []
    end = time.time() + wait
    while time.time() < end:
        everything = nodes()
        for exact in (True, False):
            hits = []
            for n in everything:
                for value in (n.get("text"), n.get("content-desc")):
                    if value and (value == label if exact else value.startswith(label)):
                        hits.append(n)
                        break
            if hits:
                x1, y1, x2, y2 = map(int, re.findall(r"\d+", hits[-1 if last else 0].get("bounds")))
                return (x1 + x2) // 2, (y1 + y2) // 2
        seen = [n.get("text") or n.get("content-desc") for n in everything]
        time.sleep(1)
    raise AssertionError(f"'{label}' not on screen. Visible: {[s for s in seen if s]}")


def tap(label, last=False, at=None):
    """Taps a label. [at] is its place on screen, for when constant animation hides the screen contents."""
    try:
        x, y = find(label, last, 30 if at else 90)
    except AssertionError:
        if not at:
            raise
        w, h = screen()
        x, y = int(at[0] * w), int(at[1] * h)
    adb("shell", "input", "tap", str(x), str(y))
    time.sleep(1.2)


def hold(label, ms):
    x, y = find(label)
    adb("shell", "input", "swipe", str(x), str(y), str(x), str(y), str(ms))
    time.sleep(1.5)


def showing(label):
    return any(label in (n.get("text") or "", n.get("content-desc") or "") for n in nodes())


def fill(label, text):
    """Types into a field and waits for all of it to land, which takes a while on a slow machine."""
    tap(label)
    adb("shell", "input", "text", text.replace(" ", "%s").replace("'", "\\'"))
    end = time.time() + 60
    while time.time() < end:
        time.sleep(1)
        if any(text in (n.get("text") or "") for n in nodes()):
            return
    raise AssertionError(f"'{text}' did not land in '{label}'")


def keys(digits):
    for d in digits:
        tap(d, last=True)


def back():
    adb("shell", "input", "keyevent", "4")
    time.sleep(1.2)


def screen():
    return map(int, re.findall(r"(\d+)x(\d+)", adb("shell", "wm", "size"))[-1])


def swipe(x1, y1, x2, y2, ms=300):
    w, h = screen()
    adb("shell", "input", "swipe", *(str(int(v)) for v in (x1 * w, y1 * h, x2 * w, y2 * h, ms)))
    time.sleep(1.5)


count = 0


def shot(name):
    global count
    time.sleep(0.8)
    count += 1
    (OUT / f"{app}-{count:02d}-{name}.png").write_bytes(adb("exec-out", "screencap", "-p", binary=True))


def tally():
    shot("empty")
    for who, phone in (("Priya Nair", "5550101"), ("Marco Rossi", "5550102"), ("Lena Fischer", "")):
        tap("Add customer")
        fill("Name", who)
        if phone:
            fill("Phone (optional)", phone)
        tap("Add customer", last=True)
        find("You gave")
        entries = {"P": [("You gave", "1250", "Rice and oil"), ("You got", "400", "Part payment")],
                   "M": [("You gave", "860", "Paint order")], "L": [("You got", "300", "Advance")]}[who[0]]
        for side, amount, note in entries:
            tap(side, last=True)
            keys(amount)
            fill("What for? (optional)", note)
            if who[0] == "P" and side == "You gave":
                shot("entry")
            tap("Save entry")
        if who[0] == "P":
            shot("account")
            tap("Remind")
            shot("reminder")
            back()
        tap("Back")
    shot("home")
    dark(True); shot("home-dark"); dark(False)


def evenly():
    shot("setup")
    fill("Money you have right now", "2400")
    tap("Show my week")
    tap("Bills")
    tap("Add bill")
    fill("Name, such as Rent", "Rent")
    fill("Amount (", "900")
    fill("Day it is due", "28")
    tap("Save bill")
    shot("bills")
    tap("Week")
    tap("I got paid")
    keys("640")
    fill("Who paid you? (optional)", "Studio job")
    shot("paid")
    tap("Save", last=True)
    tap("I spent")
    keys("85")
    fill("What for? (optional)", "Groceries")
    tap("Save", last=True)
    shot("week")
    swipe(.5, .8, .5, .3)
    shot("week-below")
    tap("Activity")
    shot("activity")
    tap("Week")
    dark(True); shot("week-dark"); dark(False)


def vital():
    shot("empty")
    tap("Edit card")
    fill("Full name", "Sam Rivera")
    tap("O+")
    fill("Allergies", "Penicillin")
    fill("Conditions", "Asthma")
    shot("edit")
    swipe(.5, .8, .5, .2)
    fill("Medicines and doses", "Salbutamol inhaler")
    tap("Save details")
    shot("card")
    tap("Add person")
    fill("Name", "Alex Rivera")
    fill("Phone", "5550100")
    fill("Relation, such as Sister", "Partner")
    tap("Save person")
    swipe(.5, .8, .5, .2)
    shot("contacts")
    dark(True); swipe(.5, .3, .5, .9); shot("card-dark"); dark(False)


def easy():
    shot("empty")
    tap("Set up")
    for who, phone in (("Mum", "5550110"), ("Ben", "5550111"), ("Doctor", "5550112"), ("Sara", "5550113")):
        tap("Add person")
        fill("Name on the button, such as Mum", who)
        fill("Phone", phone)
        tap("Save person")
    shot("setup")
    tap("Back")
    shot("home")
    tap("Mum")
    shot("call")
    tap("No, go back")
    hold("Settings. Hold for two seconds.", 2600)
    find("People to call")
    tap("Back")
    swipe(.5, .8, .5, .2)
    adb("shell", "pm", "grant", "com.wheezyturbo.easy", "android.permission.CAMERA")
    tap("Magnifier")
    time.sleep(3)
    shot("magnifier")
    back()
    dark(True); shot("home-dark"); dark(False)


def recall():
    shot("empty")
    tap("Try world capitals")
    shot("home")
    tap("World capitals")
    shot("deck")
    tap("Study")
    shot("question")
    tap("Show answer")
    shot("answer")
    tap("Knew it")
    for grade in ("Easy", "Missed", "Knew it"):
        tap("Show answer")
        tap(grade)
    shot("later")
    back()
    back()
    shot("home-after")
    dark(True); shot("home-dark"); dark(False)


def lumen():
    time.sleep(2)
    shot("moods")
    for _ in range(4):
        swipe(.8, .55, .2, .55, 900)
        if showing("Start Ember"):
            break
        if showing("Begin"):  # the swipe was taken as a tap
            tap("Close")
    shot("moods-2")
    tap("Start Ember")
    tap("Begin")
    find("Pause")
    time.sleep(26)
    shot("session")
    tap("Close")
    time.sleep(1)
    tap("Pulse", at=(.7, .92))
    time.sleep(2)
    shot("pulse")
    find("6 to a full week")
    tap("Flow", at=(.5, .92))
    time.sleep(2)
    shot("flow")


def drape():
    shot("profile")
    swipe(.5, .85, .5, .45)
    shot("profile-below")
    tap("See my looks")
    shot("look")
    for i in (2, 3):
        swipe(.8, .55, .2, .55)
        shot(f"look-{i}")
    tap("Save look")
    for occasion in ("Work", "Date", "Party", "Wedding"):
        tap(occasion)
        shot(occasion.lower())
    tap("Cold")
    shot("wedding-cold")
    tap("Find this look")
    shot("pieces")
    tap("Main piece")
    time.sleep(10)
    shot("web")
    tap("Back to looks")
    dark(True); shot("look-dark"); dark(False)


def reach(label):
    """Taps a label further down a sheet, scrolling to it first."""
    for _ in range(5):
        if any((n.get("text") or "") == label for n in nodes()):
            break
        swipe(.5, .55, .5, .25)
    tap(label)


def kinspace():
    shot("welcome")
    tap("Join my family")
    shot("join")
    back()
    tap("Start a family")
    fill("Family name", "Silva")
    fill("Your name", "Ana")
    tap("Create")
    shot("home-empty")
    for who, relation in (("Ben", "Son"), ("Rosa", "Grandma")):
        reach("Add person")
        fill("Name", who)
        fill("Relation, such as Grandma", relation)
        reach("Save person")
    # A photo of an insurance card, added through the system photo picker.
    adb("push", "ci/fixtures/insurance.png", "/sdcard/Pictures/insurance.png")
    adb("shell", "content", "call", "--uri", "content://media", "--method", "scan_volume", "--arg", "external_primary")
    time.sleep(4)
    tap("Add document")
    shot("add")
    tap("Choose photos")
    time.sleep(4)
    shot("picker")
    tap("Photo taken")
    tap("Add")
    find("Check the details", wait=300)  # text reading is slow without a phone's processor
    shot("details")
    reach("Save document")
    time.sleep(1)
    adb("shell", "pm", "grant", "com.wheezyturbo.kinspace", "android.permission.POST_NOTIFICATIONS")
    time.sleep(1)
    if any((n.get("text") or "") == "Allow" for n in nodes()):
        tap("Allow")
    tap("Add document")
    tap("Just write the details")
    fill("Title", "School trip form")
    tap("School")
    reach("Save document")
    shot("home")
    fill("Search, such as", "rosa insurance")
    shot("search")
    tap("Files")
    shot("files")
    tap("Harbour")
    shot("document")
    tap("Back")
    tap("Dates")
    shot("dates")
    tap("Home")
    tap("Family and sync")
    tap("Start syncing")
    time.sleep(2)
    shot("family")
    tap("Stop")
    tap("Back")
    dark(True)
    shot("home-dark")
    dark(False)


def prepare():
    """Makes the emulator light enough for a small build machine and keeps pop-ups away from taps."""
    # Same layout as the full-size phone with a quarter of the pixels, because graphics run on the processor here.
    adb("shell", "wm", "size", "540x1200")
    adb("shell", "wm", "density", "210")
    adb("shell", "settings", "put", "secure", "show_ime_with_hard_keyboard", "0")
    adb("shell", "settings", "put", "global", "hide_error_dialogs", "1")
    # Moving backgrounds take every processor core here and starve typing and taps.
    for scale in ("window_animation_scale", "transition_animation_scale", "animator_duration_scale"):
        adb("shell", "settings", "put", "global", scale, "0")
    time.sleep(20)


def dark(on):
    adb("shell", "cmd", "uimode", "night", "yes" if on else "no")
    time.sleep(2.5)


prepare()
failed = []
for app in ("tally", "evenly", "vital", "easy", "recall", "lumen", "drape", "kinspace"):
    apk = Path(f"apks/{app}.apk")
    if not apk.exists():
        continue
    count = 0
    package = f"com.wheezyturbo.{app}"
    print(f"== {app}", flush=True)
    print(adb("install", "-r", str(apk)).strip())
    adb("logcat", "-c")
    adb("shell", "am", "start", "-W", "-n", f"{package}/.MainActivity")
    time.sleep(3)
    try:
        globals()[app]()
    except Exception as e:  # keep going, so one run reports every app
        failed.append(f"{app}: {e}")
        shot("failure")
        events = adb("logcat", "-d", "-b", "events,crash").splitlines()
        print("\n".join([e[:300] for e in events if package in e][-40:]), flush=True)
        dark(False)
    crash = adb("logcat", "-d", "-b", "crash")
    if package in crash:
        failed.append(f"{app} crashed:\n{crash[:5000]}")
    adb("shell", "am", "force-stop", package)

print("\n\n".join(failed) or "All apps passed")
sys.exit(bool(failed))
