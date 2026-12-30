#!/usr/bin/env python3
"""Exercise a real signed APK replacement on a disposable rooted CI emulator."""
import base64
import json
import pathlib
import re
import sqlite3
import subprocess
import sys
import tempfile
import time
import xml.etree.ElementTree as ET

PKG = "com.bookgoblin"
ROOT = "/data/user/0/" + PKG
DB = ROOT + "/databases/bookgoblin.db"
PREF = ROOT + "/shared_prefs/bookgoblin.xml"
COVER = ROOT + "/files/covers/upgrade-fixture.png"
PNG = base64.b64decode("iVBORw0KGgoAAAANSUhEUgAAAAEAAAABCAQAAAC1HAwCAAAAC0lEQVR42mP8/x8AAwMCAO+jRZkAAAAASUVORK5CYII=")
BOOKS = [
    dict(id="upgrade-owned", title="Upgrade Fixture Alpha", author="Fixture Author",
         type="Book", status="Reading", progress=37, total=200, notes="Preserve these notes",
         cover=COVER, coverLocked=True, favorite=True, ownedFormats=["Paperback"],
         history=[dict(date="2026-01-01", amount=37, unit="pages")],
         journal=[dict(id="fixture-note", title="Journal", body="Keep this", reference="Page 37", tags="fixture", pinned=True, spoiler=True, updated=123456)]),
    dict(id="upgrade-wish", title="Upgrade Fixture Beta", author="Fixture Author",
         type="Book", status="Want to read", wanted=True, priority="High")
]

def add_modern_fixture():
    # A whole-book-only entity must survive exactly, but stay behind the shield.
    entity = "e6884348-54c5-45d7-b5f1-d8258fbcc900"
    BOOKS[0]["codex"] = json.dumps(dict(
        format="goblin-journal", version=1, journalId=BOOKS[0]["id"],
        records=[dict(id=entity, entityId=entity, entityName="Fixture character",
                      kind="entity", text="Fixture character", wholeBookOnly=True,
                      boundary=None, sourceLocator="", excerpt="", created=123456,
                      modified=123456, deleted=False, label="Character")]),
        separators=(",", ":"))


def adb(*args):
    return subprocess.check_output(["adb", *args], text=True).strip()

def shell(*args):
    return adb("shell", *args)

def launch():
    shell("input", "keyevent", "KEYCODE_WAKEUP")
    shell("wm", "dismiss-keyguard")
    shell("am", "start", "-W", "-n", PKG + "/.MainActivity")

def stop():
    shell("am", "force-stop", PKG)

def exists(path):
    return shell("test -f " + path + " && echo yes || echo no") == "yes"

def pull(remote, local):
    adb("pull", remote, str(local))

def write(remote, local, uid):
    adb("push", str(local), "/data/local/tmp/bookgoblin-fixture")
    shell("mkdir -p " + remote.rsplit("/", 1)[0])
    shell("cat /data/local/tmp/bookgoblin-fixture > " + remote)
    shell("chown " + uid + ":" + uid + " " + remote)
    shell("chmod 600 " + remote)
    shell("restorecon -RF " + remote.rsplit("/", 1)[0])
    shell("rm /data/local/tmp/bookgoblin-fixture")

def dump():
    path = "/sdcard/upgrade-ui.xml"
    shell("rm", "-f", path)
    shell("uiautomator", "dump", path)
    return ET.fromstring(shell("cat", path))

def bounds(node):
    coords = tuple(map(int, re.findall(r"\d+", node.get("bounds", ""))))
    if len(coords) != 4 or coords[2] <= coords[0] or coords[3] <= coords[1]:
        return None
    return coords

def app_nodes(tree):
    return [n for n in tree.iter("node") if n.get("package") == PKG and bounds(n)]

def label(node):
    return node.get("text", "") + " " + node.get("content-desc", "")

def tap(node):
    x1, y1, x2, y2 = bounds(node)
    shell("input", "tap", str((x1+x2)//2), str((y1+y2)//2))

def artwork_notice_later(nodes):
    # The notice occupies the non-scrolling library header. Dismiss only
    # this known optional artwork prompt, never unrelated dialogs.
    if not any(n.get("text", "").startswith("Missing book covers (") for n in nodes):
        return None
    if not any(n.get("text") == "Find covers" for n in nodes):
        return None
    later = [n for n in nodes if n.get("text") == "Later"]
    return later[0] if len(later) == 1 else None

def check_ui(stage):
    # Wait for the app's own window and the actual library view, not a
    # fixed startup delay or a potentially stale/system-owned XML snapshot.
    deadline = time.monotonic() + 60
    next_tap = 0.0
    last_tree = None
    last_error = ""
    while time.monotonic() < deadline:
        try:
            last_tree = dump()
        except (subprocess.CalledProcessError, ET.ParseError) as error:
            last_error = str(error)
            time.sleep(1)
            continue
        nodes = app_nodes(last_tree)
        if any("could not be opened" in label(n).lower() for n in nodes):
            capture_diagnostics(stage, last_tree)
            raise AssertionError(f"{stage}: Library failed to open")
        in_library = any(n.get("text") == "My library" for n in nodes)
        if in_library and any("Upgrade Fixture Alpha" in label(n) for n in nodes):
            print(f"{stage}: seeded book visible in library", flush=True)
            return
        if time.monotonic() >= next_tap:
            if not in_library:
                tabs = [n for n in nodes if n.get("text") == "Library" or
                        n.get("content-desc") == "Library"]
                if tabs:
                    # Prefer the bottom navigation tab over a Home shortcut.
                    tap(max(tabs, key=lambda n: bounds(n)[3]))
                    next_tap = time.monotonic() + 3
            else:
                later = artwork_notice_later(nodes)
                if later is not None:
                    print(f"{stage}: dismissing missing-cover notice", flush=True)
                    tap(later)
                    next_tap = time.monotonic() + 3
                else:
                    switch = next((n for n in nodes if n.get("content-desc") == "Switch to list view"), None)
                    if switch is not None:
                        tap(switch)
                        next_tap = time.monotonic() + 3
        time.sleep(1)
    capture_diagnostics(stage, last_tree)
    visible = [label(n).strip() for n in app_nodes(last_tree) if label(n).strip()] if last_tree is not None else []
    raise AssertionError(f"{stage}: Seeded book not visible in library; app labels={visible[:40]!r}; last dump error={last_error}")

def capture_diagnostics(stage, tree):
    folder = pathlib.Path("acceptance-diagnostics")
    folder.mkdir(exist_ok=True)
    if tree is not None:
        ET.ElementTree(tree).write(folder / (stage + "-ui.xml"), encoding="utf-8")
    for name, args in (
        ("activities", ("shell", "dumpsys", "activity", "activities")),
        ("windows", ("shell", "dumpsys", "window")),
        ("logcat", ("logcat", "-d", "-t", "1000")),
    ):
        try:
            (folder / (stage + "-" + name + ".txt")).write_text(adb(*args), encoding="utf-8")
        except subprocess.CalledProcessError:
            pass

def verify_db(work):
    pull(DB, work / "after.db")
    for suffix in ("-wal", "-shm"):
        if exists(DB + suffix):
            pull(DB + suffix, work / ("after.db" + suffix))
    with sqlite3.connect(work / "after.db") as db:
        assert db.execute("PRAGMA integrity_check").fetchone()[0] == "ok"
        actual = [json.loads(row[0]) for row in db.execute("SELECT payload FROM books ORDER BY position")]
    assert len(actual) == len(BOOKS), actual
    for expected, observed in zip(BOOKS, actual):
        for key, value in expected.items():
            assert observed.get(key) == value, (key, value, observed.get(key))
    pull(COVER, work / "after.png")
    assert (work / "after.png").read_bytes() == PNG
    pull(PREF, work / "after.xml")
    assert ET.parse(work / "after.xml").find("./int[@name='analyticsPageGoal']").get("value") == "42"

def main():
    if len(sys.argv) not in (3, 4) or (len(sys.argv) == 4 and sys.argv[3] != "--modern"):
        raise SystemExit("Usage: test_signed_upgrade.py OLD.apk NEW.apk [--modern]")
    old, candidate = sys.argv[1:3]
    assert shell("getprop", "ro.kernel.qemu") == "1" or shell("getprop", "ro.boot.qemu") == "1", "Only a disposable Android emulator is supported"
    if len(sys.argv) == 4:
        add_modern_fixture()
    adb("root")
    adb("wait-for-device")
    assert shell("id -u") == "0", "Requires disposable rootable emulator"
    assert PKG not in shell("pm list packages " + PKG), "Expected clean emulator"
    adb("install", old)
    launch()
    stop()
    uid = shell("stat -c %u " + ROOT)
    with tempfile.TemporaryDirectory() as tmp:
        work = pathlib.Path(tmp)
        # Seed the actual legacy storage, not a second application sandbox.
        prefs = ET.Element("map")
        if exists(PREF):
            pull(PREF, work / "prefs.xml")
            prefs = ET.parse(work / "prefs.xml").getroot()
        seeded_keys = {"books", "analyticsPageGoal"}
        if len(sys.argv) == 4:
            seeded_keys.add("ui_library_list")
        for node in list(prefs):
            if node.get("name") in seeded_keys:
                prefs.remove(node)
        ET.SubElement(prefs, "int", name="analyticsPageGoal", value="42")
        if len(sys.argv) == 4:
            # Compact list avoids a cover grid clipping the title on a short
            # emulator viewport. This is a real existing user preference.
            ET.SubElement(prefs, "boolean", name="ui_library_list", value="true")
        ET.SubElement(prefs, "string", name="books").text = json.dumps(BOOKS)
        ET.ElementTree(prefs).write(work / "prefs.xml", encoding="utf-8", xml_declaration=True)
        write(PREF, work / "prefs.xml", uid)
        (work / "cover.png").write_bytes(PNG)
        shell("mkdir -p " + ROOT + "/files/covers")
        shell("chown " + uid + ":" + uid + " " + ROOT + "/files/covers")
        write(COVER, work / "cover.png", uid)
        if exists(DB):
            pull(DB, work / "before.db")
            for suffix in ("-wal", "-shm"):
                if exists(DB + suffix):
                    pull(DB + suffix, work / ("before.db" + suffix))
            with sqlite3.connect(work / "before.db") as db:
                db.execute("DELETE FROM books")
                db.executemany("INSERT INTO books(id,position,payload) VALUES(?,?,?)",
                    [(book["id"], i, json.dumps(book)) for i,book in enumerate(BOOKS)])
                db.commit()
                db.execute("PRAGMA wal_checkpoint(TRUNCATE)")
                db.execute("PRAGMA journal_mode=DELETE")
            shell("rm -f " + DB + "-wal " + DB + "-shm")
            write(DB, work / "before.db", uid)
        launch()
        check_ui("baseline")
        stop()
        assert "Success" in adb("install", "-r", candidate)
        assert shell("stat -c %u " + ROOT) == uid
        shell("svc", "wifi", "disable")
        shell("svc", "data", "disable")
        launch()
        check_ui("upgraded-offline")
        stop()
        verify_db(work)
        launch()
        check_ui("relaunched-offline")
        stop()
        verify_db(work)
    print("Signed in-place upgrade preserved fixture library, journal, cover, goal and relaunch with Wi-Fi and cellular data disabled")

if __name__ == "__main__":
    main()
