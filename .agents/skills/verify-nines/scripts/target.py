#!/usr/bin/env python3
"""Where verify-nines runs Nines: an attached Android device, or Google's apksim on this machine.

  target.py which                 print the target the other scripts will use
  target.py launch <apk> [--apksim]
                                  install and start Nines on an attached device, else in apksim
  target.py pull-db <dir>         copy the Room database into <dir>
  target.py stop                  leave Nines on a device, end it in apksim

launch records its target and every other script uses only that one, so a crash in apksim
never redirects taps to an attached phone. With several devices attached, set ANDROID_SERIAL.
"""
import json, os, re, shutil, sqlite3, subprocess, sys, tempfile, time, xml.etree.ElementTree as ET
from pathlib import Path

PKG = "dev.dhev.nines"
ACTIVITY = f"{PKG}/.MainActivity"
DB_FILES = ("nines.db", "nines.db-wal", "nines.db-shm")
STATE = Path.home() / ".nines-verify"
LAUNCHED = STATE / "target"
SDK = Path(os.environ.get("ANDROID_HOME") or Path.home() / "Library/Android/sdk")


class Device:
    adb_path = os.environ.get("ADB") or str(SDK / "platform-tools/adb")

    @classmethod
    def serials(cls):
        if not Path(cls.adb_path).exists():
            return []
        out = subprocess.run([cls.adb_path, "devices"], capture_output=True, text=True, check=True).stdout
        return [l.split()[0] for l in out.splitlines()[1:] if l.split()[1:2] == ["device"]]

    @classmethod
    def choose(cls):
        serials = cls.serials()
        wanted = os.environ.get("ANDROID_SERIAL")
        if not wanted and len(serials) > 1:
            sys.exit(f"{len(serials)} devices attached: {' '.join(serials)}. Set ANDROID_SERIAL to one.")
        return cls(wanted or serials[0])

    def __init__(self, name):
        if name not in self.serials():
            sys.exit(f"device {name} is not attached")
        self.name = name

    def adb(self, *args, text=True, check=True):
        r = subprocess.run([self.adb_path, "-s", self.name, *args], capture_output=True, text=text)
        if check and r.returncode:
            sys.exit(f"adb {' '.join(args)} failed: {r.stderr or r.stdout}")
        return r.stdout

    def launch(self, apk):
        installed = f"package:{PKG}\n" in self.adb("shell", "pm", "list", "packages", PKG)
        if installed and DB_FILES[0] not in self.databases():
            sys.exit(
                "Nines is already on this device and its habits cannot be read, as with a release build. "
                "Nothing on the device changed. Run launch.sh --apksim instead."
            )
        try:
            if installed:
                self.back_up()
            self.install(apk)
        except BaseException:
            self.open(check=False)
            raise
        self.open()

    def open(self, check=True):
        """Opening Nines also reschedules its reminders, which Android cancels on a force-stop."""
        self.adb("shell", "am", "start", "-W", "-n", ACTIVITY, check=check)

    def install(self, apk):
        r = subprocess.run([self.adb_path, "-s", self.name, "install", "-r", apk], capture_output=True, text=True)
        if r.returncode:
            sys.exit(
                f"install failed, the installed Nines is unchanged: {(r.stderr or r.stdout).strip()}\n"
                "Uninstalling Nines would delete its habits: run launch.sh --apksim instead."
            )

    def back_up(self):
        self.adb("shell", "am", "force-stop", PKG)
        STATE.mkdir(mode=0o700, exist_ok=True)
        dest = tempfile.mkdtemp(prefix=f"backup-{time.strftime('%Y%m%d-%H%M%S')}-", dir=STATE)
        try:
            self.pull_db(dest)
        except SystemExit as e:
            shutil.rmtree(dest)
            sys.exit(f"Nothing was installed, because the backup failed: {e}. Run launch.sh --apksim instead.")
        print(f"backed up the device's habits to {dest}")

    def databases(self):
        return self.adb("shell", "run-as", PKG, "ls", "databases", check=False).split()

    def pull_db(self, dest):
        present = self.databases()
        if DB_FILES[0] not in present:
            sys.exit(f"no readable {DB_FILES[0]} on {self.name}")
        for f in DB_FILES:
            if f in present:
                (Path(dest) / f).write_bytes(self.adb("exec-out", "run-as", PKG, "cat", f"databases/{f}", text=False))
        try:
            with tempfile.TemporaryDirectory() as check:
                shutil.copytree(dest, check, dirs_exist_ok=True)
                intact = sqlite3.connect(Path(check) / DB_FILES[0]).execute("PRAGMA quick_check").fetchone() == ("ok",)
        except sqlite3.DatabaseError:
            intact = False
        if not intact or not (Path(dest) / DB_FILES[0]).stat().st_size:
            sys.exit(f"the copy of {DB_FILES[0]} from {self.name} is damaged")

    def nodes(self):
        self.adb("shell", "uiautomator", "dump", "/sdcard/ui.xml")
        for n in ET.fromstring(self.adb("exec-out", "cat", "/sdcard/ui.xml")).iter("node"):
            bounds = tuple(map(int, re.findall(r"\d+", n.get("bounds"))))
            yield n.get("text", ""), n.get("content-desc", ""), n.get("clickable") == "true", bounds

    def tap(self, x, y):
        self.adb("shell", "input", "tap", str(x), str(y))

    def swipe(self, *points):
        self.adb("shell", "input", "swipe", *points)

    def type(self, text):
        self.adb("shell", "input", "text", text.replace(" ", "%s"))

    def back(self):
        self.adb("shell", "input", "keyevent", "4")

    def screenshot(self, path):
        Path(path).write_bytes(self.adb("exec-out", "screencap", "-p", text=False))

    def stop(self):
        self.adb("shell", "input", "keyevent", "KEYCODE_HOME")


class Apksim:
    name = "apksim"
    instance = "nines-verify"
    home = Path.home() / ".apksim/run" / instance
    env = {**os.environ, "ANDROID_CLI_APKSIM": "1"}
    base = ["android", "apksim", "--"]

    @classmethod
    def available(cls):
        if not shutil.which("android"):
            return False
        r = subprocess.run(["android", "--help"], env=cls.env, capture_output=True, text=True)
        return bool(re.search(r"^\s+apksim\s", r.stdout + r.stderr, re.M))

    @classmethod
    def running(cls):
        if not shutil.which("android") or not (cls.home / "control.sock").exists():
            return False
        return cls.call("ctl", cls.instance, "ping", check=False).returncode == 0

    @classmethod
    def call(cls, *args, check=True):
        r = subprocess.run([*cls.base, *args], env=cls.env, capture_output=True, text=True)
        if check and r.returncode:
            sys.exit(f"apksim {' '.join(args)} failed: {r.stderr or r.stdout}")
        return r

    def start(self, *args):
        self.stop()
        log_path = Path(os.environ.get("TMPDIR", "/tmp")) / "nines-apksim.log"
        with open(log_path, "w") as log:
            p = subprocess.Popen(
                [*self.base, *args, "--instance", self.instance, "--headless"],
                env=self.env, stdin=subprocess.DEVNULL, stdout=log, stderr=log, start_new_session=True,
            )
        deadline = time.time() + 600
        while not (self.running() and any(t or d for t, d, _, _ in self.nodes())):
            if p.poll() is not None or time.time() > deadline:
                sys.exit(f"apksim did not start Nines, see {log_path}")
            time.sleep(0.5)

    def launch(self, apk):
        self.start(apk, "--fresh")

    def restart(self):
        self.start("run", PKG)

    def databases(self):
        return self.home / "data/data" / PKG / "databases"

    def pull_db(self, dest):
        for f in DB_FILES:
            if (self.databases() / f).exists():
                shutil.copy(self.databases() / f, dest)

    def nodes(self):
        out = self.call("ctl", self.instance, "dump-views", check=False).stdout
        if "{" not in out:
            return
        windows = json.loads(out[out.index("{"):])["windows"]

        def walk(n):
            if n.get("shown"):
                yield n.get("text") or "", n.get("desc") or "", n.get("clickable", False), tuple(n["bounds"])
            for child in n.get("children", []):
                yield from walk(child)

        for w in windows:
            if w["focused"]:
                yield from walk(w["root"])

    def tap(self, x, y):
        self.call("input", self.instance, "tap", str(x), str(y))

    def swipe(self, *points):
        self.call("input", self.instance, "swipe", *points)

    def type(self, text):
        self.call("input", self.instance, "text", text)

    def back(self):
        self.call("input", self.instance, "key", "BACK")

    def screenshot(self, path):
        self.call("screenshot", self.instance, str(Path(path).resolve()))

    def stop(self):
        if self.running():
            self.call("ctl", self.instance, "quit")
            deadline = time.time() + 15
            while self.running():
                if time.time() > deadline:
                    sys.exit("apksim did not quit")
                time.sleep(0.2)


def current():
    if not LAUNCHED.exists():
        sys.exit("Nines is not running anywhere: run scripts/launch.sh")
    name = LAUNCHED.read_text()
    if name != Apksim.name:
        return Device(name)
    if not Apksim.running():
        sys.exit("Nines stopped running in apksim: look for a crash in nines-apksim.log, then run scripts/launch.sh")
    return Apksim()


def launch(apk, force_apksim):
    Apksim().stop()
    LAUNCHED.unlink(missing_ok=True)
    if Device.serials() and not force_apksim:
        target = Device.choose()
    elif Apksim.available():
        target = Apksim()
    else:
        sys.exit("No device attached and no apksim. Attach a phone with USB debugging, or run `android update`.")
    target.launch(apk)
    STATE.mkdir(mode=0o700, exist_ok=True)
    LAUNCHED.write_text(target.name)
    print(f"ready on {target.name}")


def stop():
    if LAUNCHED.exists() and LAUNCHED.read_text() != Apksim.name:
        Device(LAUNCHED.read_text()).stop()
    Apksim().stop()
    LAUNCHED.unlink(missing_ok=True)


if __name__ == "__main__":
    match sys.argv[1:]:
        case ["which"]:
            print(current().name)
        case ["launch", apk]:
            launch(apk, False)
        case ["launch", apk, "--apksim"]:
            launch(apk, True)
        case ["pull-db", dest]:
            current().pull_db(dest)
        case ["stop"]:
            stop()
        case _:
            sys.exit(__doc__)
