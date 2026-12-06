#!/usr/bin/env python3
"""Exercise a real signed APK replacement on a disposable rooted CI emulator."""
import base64
import json
import pathlib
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
         cover=COVER, coverLocked=True, favorite=True, ownedFormats=["Physical"],
         history=[dict(date="2026-01-01", amount=37, unit="pages")],
         journal=[dict(id="fixture-note", title="Journal", body="Keep this", updated=123456)]),
    dict(id="upgrade-wish", title="Upgrade Fixture Beta", author="Fixture Author",
         type="Book", status="Want to read", wanted=True, priority="High")
]

def adb(*args):
    return subprocess.check_output(["adb", *args], text=True).strip()

def shell(*args):
    return adb("shell", *args)

def launch():
    shell("am", "start", "-W", "-n", PKG + "/.MainActivity")
    time.sleep(4)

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
    shell("uiautomator", "dump", "/sdcard/upgrade-ui.xml")
    return ET.fromstring(shell("cat", "/sdcard/upgrade-ui.xml"))

def check_ui():
    tree = dump()
    assert not any("could not be opened" in n.get("text", "") for n in tree.iter()), "Library failed to open"
    for n in tree.iter():
        if n.get("text") == "Library":
            import re
            x1,y1,x2,y2 = map(int,re.findall(r"\d+", n.get("bounds","")))
            shell("input", "tap", str((x1+x2)//2), str((y1+y2)//2))
            time.sleep(2)
            break
    tree = dump()
    assert any("Upgrade Fixture Alpha" in (n.get("text","") + n.get("content-desc","")) for n in tree.iter()), "Seeded book not visible in library"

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
    old, candidate = sys.argv[1:]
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
        for node in list(prefs):
            if node.get("name") in ("books", "analyticsPageGoal"):
                prefs.remove(node)
        ET.SubElement(prefs, "int", name="analyticsPageGoal", value="42")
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
        check_ui()
        stop()
        assert "Success" in adb("install", "-r", candidate)
        assert shell("stat -c %u " + ROOT) == uid
        launch()
        check_ui()
        stop()
        verify_db(work)
        launch()
        check_ui()
        stop()
        verify_db(work)
    print("Signed in-place upgrade preserved fixture library, cover, goal and relaunch")

if __name__ == "__main__":
    main()
