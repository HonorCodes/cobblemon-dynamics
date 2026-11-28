#!/usr/bin/env python3
"""Clean NeoForge 1.21.1 test servers with only the mods a scenario needs. Never the COHO pack.

Usage: py scripts/testpack/testpack.py {resolve,deps,compat,client,<scenario>}   (python3 on Linux)
Everything is built under run/testpack/. Downloads are verified against mods.json and cached in
run/testpack/cache/. Each scenario_<name> function below is a command. `smoke` is the first one.
"""
from __future__ import annotations

import argparse
import hashlib
import json
import os
import pathlib
import re
import secrets
import shutil
import socket
import struct
import subprocess
import sys
import time
import urllib.error
import urllib.parse
import urllib.request
import zipfile
from collections.abc import Callable
from typing import NamedTuple, Self

ROOT = pathlib.Path(__file__).resolve().parents[2]
PACK = ROOT / "run" / "testpack"
CACHE = PACK / "cache"
BASES = PACK / "base"
PINS_FILE = pathlib.Path(__file__).with_name("mods.json")
PINS = json.loads(PINS_FILE.read_text(encoding="utf-8"))
UA = {"User-Agent": "testpack-script/1.0"}
MODRINTH = "https://api.modrinth.com/v2"
NEOFORGE_MAVEN = "https://maven.neoforged.net/releases/net/neoforged/neoforge"
# A pin with "source": "local" names a jar that no download site serves byte for byte. The script copies it once from the first
# folder of this variable that holds it. The variable holds one folder, or several separated by os.pathsep (";" on Windows).
LOCAL_JARS = "TESTPACK_LOCAL_JARS"
MOD_ID = "cobblemon_dynamics"
ARGS_FILE = "win_args.txt" if os.name == "nt" else "unix_args.txt"
BOOT_TIMEOUT = 300
STOP_TIMEOUT = 120
INSTALL_TIMEOUT = 900
RELOAD_TIMEOUT = 120
DONE = r"Done \("
OUR_MOD_LOADING = r"Cobblemon Dynamics .* loading"
# Vanilla's recipe manager logs this on every data pack load: at start and after each /reload.
RECIPES_LOADED = r"Loaded \d+ recipes"
SKIPPED_ROLE = r"Skipping role file"
CLAIMS_EMPTY = "No claims and no leash bindings"
# CD-CFG-08: a world data pack replaces the Stoker's role file with one that names a handler nobody registers. The role
# registry logs one line for that role after the next /reload.
STOKER_FILE = ROOT / "src/main/resources/data/cobblemon_dynamics/cobblemon_dynamics/roles/stoker.json"
PROBE_PACK = "cd_reload_probe"
PROBE_HANDLER = "cobblemon_dynamics:reload_probe"
PROBE_APPLIED = rf"Role cobblemon_dynamics:stoker is disabled: handler {re.escape(PROBE_HANDLER)} is not registered"
DATA_PACK_FORMAT = 48  # Minecraft 1.21.1
# CD-CFG-01: the server config file and the keys of the CD-CFG-01 test in ConfigTest, which checks that both lists match.
SERVER_CONFIG = pathlib.Path("config", f"{MOD_ID}-server.toml")
SERVER_CONFIG_KEYS = (
    "workArea.horizontalRadius", "workArea.maxHorizontalRadius", "workArea.verticalRadius", "engine.scanIntervalTicks",
    "engine.maxBlockChecksPerTick", "engine.travelTimeoutTicks", "engine.retryWaitTicks",
    "engine.standbyMoveTicks", "engine.effectBroadcastRadius", "workMode.toggleCooldownTicks",
    "leash.pendingSelectionTicks", "logistics.maxWorkersPerContainer", "quickWork.enabled", "quickWork.targetRange",
    "quickWork.leashRange",
    "stamina.ticksPerLevel", "stamina.healerRecoveryMinutesAtLevel1", "stamina.healerRecoveryMinutesAtLevel100",
    "stamina.flushIntervalTicks", "beds.speedFactors", "heal.cost", "heal.lowStaminaThreshold", "roles.disabled",
    "compat.cobbleworkers", "compat.cobblebase", "experienceCollector.capacity",
    "archaeologySite.regenTicks",
    "progression.shinyMultiplier", "progression.alphaMultiplier", "progression.majesticMultiplier",
    "progression.moveMasteryMultiplier", "progression.mateMultiplier", "progression.friendshipMultiplier",
    "progression.workXpEnabled", "progression.friendshipEnabled", "progression.baseSlackChance", "progression.slackCheckTicks",
    "progression.slackDurationTicks",
)
# CD-WHL-07, CD-CRK-08: Create's water wheel and hand crank carry our drive behaviour, which saves the turn direction with
# the block entity under this key. Both blocks sit in the force-loaded chunk 0, 0, in the air above the flat floor.
DRIVE_DIRECTION = "cd_direction"
DRIVES = {"create:water_wheel": (2, -50, 2), "create:hand_crank": (6, -50, 2)}
BLOCK_DATA = r"has the following block data: (-?\d+)"
DRIVE_TIMEOUT = 30
# FML ModSorter headers for a required dependency, and for an installed optional one, outside the range.
# Lines of the form "Mod ID: '<id>', Requested by: '<mod>', Expected range: '<range>'" follow them.
REJECTED = r"Missing or unsupported mandatory dependencies:|Unsupported installed optional dependencies:"
SERVER_PROPERTIES = {
    "online-mode": "false",
    "server-ip": "127.0.0.1",
    "enable-rcon": "true",
    "level-type": "minecraft\\:flat",
    # Explicit layers, because a flat world with empty generator-settings logs an ERROR on every start.
    "generator-settings": '{"biome":"minecraft:plains","layers":[{"block":"minecraft:bedrock","height":1},'
                          '{"block":"minecraft:dirt","height":2},{"block":"minecraft:grass_block","height":1}]}',
    "spawn-protection": "0",
    "max-players": "4",
    "motd": "testpack",
    "view-distance": "4",
    "simulation-distance": "4",
}


class TestpackError(Exception):
    """A failure with a one-line reason. main() prints it as '<COMMAND> FAIL: <reason>'."""


def say(message: str) -> None:
    print(message, flush=True)


def rel(path: pathlib.Path) -> str:
    return path.relative_to(ROOT).as_posix() if path.is_relative_to(ROOT) else str(path)


def java() -> str:
    """The java of JAVA_HOME. The java on the PATH can be older than 21 (Java 8 on the dev box)."""
    home = os.environ.get("JAVA_HOME", "")
    exe = pathlib.Path(home, "bin", "java.exe" if os.name == "nt" else "java")
    if not home or not exe.is_file():
        raise TestpackError(f"JAVA_HOME must point at a JDK 21 (no java at {exe})")
    return str(exe)


# Downloads and pins


def http_get(url: str):
    return urllib.request.urlopen(urllib.request.Request(url, headers=UA), timeout=60)


def sha512_of(path: pathlib.Path) -> str:
    digest = hashlib.sha512()
    with path.open("rb") as f:
        while chunk := f.read(1 << 20):
            digest.update(chunk)
    return digest.hexdigest()


def fetch(url: str, dest: pathlib.Path, sha512: str) -> pathlib.Path:
    """Download url to dest unless dest already has this SHA-512. A download with another hash is an error."""
    if dest.is_file() and sha512_of(dest) == sha512:
        return dest
    dest.parent.mkdir(parents=True, exist_ok=True)
    part = dest.with_name(dest.name + ".part")
    digest = hashlib.sha512()
    with http_get(url) as response, part.open("wb") as out:
        while chunk := response.read(1 << 20):
            digest.update(chunk)
            out.write(chunk)
    if digest.hexdigest() != sha512:
        part.unlink()
        raise TestpackError(f"deleted the download of {url}: its SHA-512 does not match mods.json")
    os.replace(part, dest)
    return dest


def pin_name(pin: dict) -> str:
    if pin.get("source") in ("maven", "local"):
        return pin["filename"]
    return f"{pin.get('project', 'neoforge')} {pin['version']}"


def copy_local(pin: dict) -> pathlib.Path:
    """Copy a local pin from a folder of TESTPACK_LOCAL_JARS into the cache, unless the cache already has it.

    The script only reads those folders. A copy with another SHA-512 is an error, as a download is.
    """
    dest = CACHE / pin["filename"]
    if dest.is_file() and sha512_of(dest) == pin["sha512"]:
        return dest
    folders = [folder for folder in os.environ.get(LOCAL_JARS, "").split(os.pathsep) if folder]
    if not folders:
        raise TestpackError(f"{pin['filename']} has no download URL. Set {LOCAL_JARS} to a folder that holds it.")
    source = next((path for folder in folders if (path := pathlib.Path(folder, pin["filename"])).is_file()), None)
    if source is None:
        raise TestpackError(f"{pin['filename']} is not in {os.pathsep.join(folders)}, the folders of {LOCAL_JARS}")
    dest.parent.mkdir(parents=True, exist_ok=True)
    part = dest.with_name(dest.name + ".part")
    shutil.copyfile(source, part)
    if sha512_of(part) != pin["sha512"]:
        part.unlink()
        raise TestpackError(f"deleted the copy of {source}: its SHA-512 does not match mods.json")
    os.replace(part, dest)
    return dest


def fetch_pin(pin: dict) -> pathlib.Path:
    if pin.get("source") == "local":
        return copy_local(pin)
    if not pin.get("url"):
        raise TestpackError(f"{pin_name(pin)} has no file in mods.json. Run the resolve command.")
    return fetch(pin["url"], CACHE / pin["filename"], pin["sha512"])


def modrinth_versions(project: str) -> list[dict]:
    query = urllib.parse.urlencode({
        "loaders": json.dumps(["neoforge"]),
        "game_versions": json.dumps([PINS["minecraft"]]),
        "include_changelog": "false",
    })
    with http_get(f"{MODRINTH}/project/{project}/version?{query}") as response:
        return json.load(response)


def names_version(pin: str, version_number: str) -> bool:
    """True when a Modrinth version number names the pinned version.

    Projects decorate their numbers, so the pin also matches as a whole dotted token: 1.8.4 matches
    1.8.4NF and 6.0.10 matches 6.0.10+mc1.21.1, but 6.0.1 does not match 6.0.10. A trailing .x
    matches any last component: 19.1.x matches 19.1.3-beta.
    """
    if version_number == pin:
        return True
    pattern = re.escape(pin.removesuffix(".x")) + (r"\.\d+" if pin.endswith(".x") else "")
    return re.search(rf"(?<![\d.]){pattern}(?![\d.])", version_number) is not None


def resolve_modrinth(pin: dict, versions: list[dict]) -> str:
    exact = [v for v in versions if v["version_number"] == pin["version"]]
    named = exact or [v for v in versions if names_version(pin["version"], v["version_number"])]
    chosen = max(named, key=lambda v: v["date_published"], default=None)
    if chosen is None:
        pin.update(version_number=None, filename=None, url=None, sha512=None)
        return f"{pin_name(pin)}: no NeoForge {PINS['minecraft']} release on Modrinth, recorded null"
    file = next((f for f in chosen["files"] if f["primary"]), chosen["files"][0])
    pin.update(version_number=chosen["version_number"], filename=file["filename"], url=file["url"],
               sha512=file["hashes"]["sha512"])
    return f"{pin_name(pin)}: {file['filename']} (Modrinth version {chosen['version_number']})"


def resolve_neoforge(pin: dict) -> str:
    filename = f"neoforge-{pin['version']}-installer.jar"
    url = f"{NEOFORGE_MAVEN}/{pin['version']}/{filename}"
    try:
        with http_get(url + ".sha512") as response:
            sha512 = response.read().decode("ascii").split()[0]
    except urllib.error.HTTPError as error:
        if error.code != 404:
            raise
        pin.update(filename=None, url=None, sha512=None)
        return f"{pin_name(pin)}: not on the NeoForge maven, recorded null"
    pin.update(filename=filename, url=url, sha512=sha512)
    return f"{pin_name(pin)}: {filename}"


def resolve() -> None:
    """Fill the file name, URL and SHA-512 of every pin in mods.json and write the file back.

    The crops pins stay as written: each one is the exact jar of COHO 2.5.0 that crops_expected was counted from. So do the
    optional pins of the case mods: each one is the exact file of COHO pack 2.7.0, or of the 1.2 plan for a mod outside the pack.
    """
    versions: dict[str, list[dict]] = {}
    for pin in [PINS["neoforge"], *PINS["mods"].values(), *PINS["demo_versions"].values(), *PINS["compat"].values()]:
        if pin.get("source") == "maven":
            # FTB and LDTTeam publish on their own Maven repositories, not on Modrinth, so such a pin stays as written.
            say(f"{pin_name(pin)}: a Maven pin, left as it is")
            continue
        if "project" not in pin:
            say(resolve_neoforge(pin))
            continue
        if pin["project"] not in versions:
            versions[pin["project"]] = modrinth_versions(pin["project"])
        say(resolve_modrinth(pin, versions[pin["project"]]))
    PINS_FILE.write_text(json.dumps(PINS, indent=2) + "\n", encoding="utf-8", newline="\n")


# Profiles


def clear(folder: pathlib.Path) -> None:
    if folder.exists():
        try:
            shutil.rmtree(folder)
        except OSError as error:
            raise TestpackError(f"cannot clear {rel(folder)} ({error}). A server from an earlier run can lock it.")


def link_or_copy(src, dst):
    """Hard-link where the file system allows it, so profiles share the large jars."""
    try:
        os.link(src, dst)
    except OSError:
        shutil.copy2(src, dst)
    return dst


def args_file(folder: pathlib.Path, version: str) -> pathlib.Path:
    return folder / "libraries" / "net" / "neoforged" / "neoforge" / version / ARGS_FILE


def server_base(pin: dict) -> pathlib.Path:
    """A NeoForge server installed once per version under run/testpack/base/. Profiles copy it."""
    version = pin["version"]
    base = BASES / f"neoforge-{version}"
    if args_file(base, version).is_file():
        return base
    installer = fetch_pin(pin)
    work = base.with_name(base.name + ".part")
    clear(base)
    clear(work)
    work.mkdir(parents=True)
    say(f"installing the NeoForge {version} server into {rel(base)} (once per version)")
    output = work / "installer-output.log"
    try:
        with output.open("wb") as out:
            code = subprocess.run([java(), "-jar", str(installer), "--installServer", str(work)], cwd=work,
                                  stdout=out, stderr=subprocess.STDOUT, timeout=INSTALL_TIMEOUT, check=False).returncode
    except subprocess.TimeoutExpired:
        raise TestpackError(f"the NeoForge {version} installer did not finish in {INSTALL_TIMEOUT}s. "
                            f"See {rel(output)}.")
    if code != 0 or not args_file(work, version).is_file():
        raise TestpackError(f"the NeoForge {version} installer failed with exit code {code}. See {rel(output)}.")
    work.rename(base)
    return base


def mod_set(overrides: dict[str, dict | None] | None = None) -> list[dict]:
    """The pinned mods, with overrides applied (see install)."""
    mods = {**PINS["mods"], **(overrides or {})}
    return [pin for pin in mods.values() if pin is not None]


def mod_jar() -> pathlib.Path:
    """The newest build/libs/cobblemon_dynamics-*.jar that is not a sources or dev jar."""
    jars = [jar for jar in (ROOT / "build" / "libs").glob(f"{MOD_ID}-*.jar")
            if not re.search(r"-(sources|dev|javadoc)\.jar$", jar.name)]
    if not jars:
        raise TestpackError("no mod jar in build/libs. Run ./gradlew build first.")
    return max(jars, key=lambda jar: jar.stat().st_mtime)


def free_ports(count: int) -> list[int]:
    sockets = [socket.socket() for _ in range(count)]
    try:
        for s in sockets:
            s.bind(("127.0.0.1", 0))
        return [s.getsockname()[1] for s in sockets]
    finally:
        for s in sockets:
            s.close()


def read_properties(path: pathlib.Path) -> dict[str, str]:
    lines = path.read_text(encoding="utf-8").splitlines()
    return dict(line.split("=", 1) for line in lines if "=" in line and not line.startswith("#"))


def install(profile: str, overrides: dict[str, dict | None] | None = None,
            neoforge: dict | None = None) -> pathlib.Path:
    """Build run/testpack/<profile>/ from scratch and return it.

    The profile gets a NeoForge server (the pinned version, or the pin in neoforge), eula.txt,
    server.properties with a random RCON password and free ports, the pinned mods and the built jar.
    overrides maps a mod key of mods.json to a replacement pin, or to None to leave that mod out.
    """
    folder = PACK / profile
    base = server_base(neoforge or PINS["neoforge"])
    clear(folder)
    shutil.copytree(base, folder, copy_function=link_or_copy)
    (folder / "eula.txt").write_text("eula=true\n", encoding="utf-8")
    server_port, rcon_port = free_ports(2)
    properties = {**SERVER_PROPERTIES, "server-port": server_port, "rcon.port": rcon_port,
                  "rcon.password": secrets.token_hex(16)}
    lines = [f"{key}={value}\n" for key, value in properties.items()]
    (folder / "server.properties").write_text("".join(lines), encoding="utf-8")
    mods = folder / "mods"
    mods.mkdir()
    for pin in mod_set(overrides):
        link_or_copy(fetch_pin(pin), mods / pin["filename"])
    jar = mod_jar()
    shutil.copy2(jar, mods / jar.name)  # a copy, because the next build rewrites build/libs in place
    names = ", ".join(sorted(p.name for p in mods.iterdir()))
    say(f"installed {rel(folder)}: NeoForge {(neoforge or PINS['neoforge'])['version']}, mods: {names}")
    return folder


# Server control


class Rcon:
    """Minecraft RCON: little-endian int32 length, request id and type, then the payload and two NUL bytes.

    The server reads each packet with a single 1460-byte read, so send one packet at a time, wait for
    its reply, and keep commands under about 1400 bytes.
    """

    LOGIN, COMMAND = 3, 2
    MAX_REPLY_PACKET = 4096  # longer replies arrive split over several packets

    def __init__(self, host: str, port: int, password: str, timeout: float = 30):
        try:
            self.sock = socket.create_connection((host, port), timeout=timeout)
        except OSError as error:
            raise TestpackError(f"RCON connect to {host}:{port} failed: {error}")
        self.timeout = timeout
        self.next_id = 0
        try:
            if self._exchange(self.LOGIN, password)[0] == -1:
                raise TestpackError("RCON login rejected")
        except BaseException:
            self.close()
            raise

    def __enter__(self) -> Self:
        return self

    def __exit__(self, *exc) -> None:
        self.close()

    def close(self) -> None:
        self.sock.close()

    def command(self, text: str) -> str:
        return self._exchange(self.COMMAND, text)[1]

    def _exchange(self, kind: int, payload: str) -> tuple[int, str]:
        self.next_id += 1
        body = struct.pack("<ii", self.next_id, kind) + payload.encode("utf-8") + b"\0\0"
        self.sock.sendall(struct.pack("<i", len(body)) + body)
        request_id, data = self._read_packet()
        parts = [data]
        self.sock.settimeout(1)
        try:
            while len(parts[-1]) >= self.MAX_REPLY_PACKET:
                parts.append(self._read_packet()[1])
        except TimeoutError:
            pass  # the reply was exactly one full packet long
        finally:
            self.sock.settimeout(self.timeout)
        return request_id, b"".join(parts).decode("utf-8", "replace")

    def _read_packet(self) -> tuple[int, bytes]:
        (length,) = struct.unpack("<i", self._recv(4))
        packet = self._recv(length)
        request_id, _kind = struct.unpack("<ii", packet[:8])
        return request_id, packet[8:-2]

    def _recv(self, size: int) -> bytes:
        data = b""
        while len(data) < size:
            chunk = self.sock.recv(size - len(data))
            if not chunk:
                raise ConnectionError("RCON connection closed by the server")
            data += chunk
        return data


class Server:
    """The server of one profile folder from install().

    Use it as a context manager, so a failed scenario never leaves a java process running.
    Log searches always cover logs/latest.log from its first line.
    """

    def __init__(self, folder: pathlib.Path):
        self.folder = folder
        self.log = folder / "logs" / "latest.log"
        self.console = folder / "console.log"
        properties = read_properties(folder / "server.properties")
        self.rcon_port = int(properties["rcon.port"])
        self.rcon_password = properties["rcon.password"]
        self.process: subprocess.Popen | None = None
        self.lines: list[str] = []
        self._read_bytes = 0

    def __enter__(self) -> Self:
        return self

    def __exit__(self, *exc) -> None:
        if self.process and self.process.poll() is None:
            self.process.kill()
            self.process.wait()

    def start(self, jvm_args: list[str] | None = None) -> None:
        """Start the server headless. Its stdout and stderr go to console.log in the profile folder."""
        args = sorted(self.folder.glob(f"libraries/net/neoforged/neoforge/*/{ARGS_FILE}"))
        if len(args) != 1:
            raise TestpackError(f"expected one NeoForge {ARGS_FILE} in {rel(self.folder)}, found {len(args)}")
        command = [java(), "-Xmx3G", *(jvm_args or []), "@user_jvm_args.txt",
                   "@" + args[0].relative_to(self.folder).as_posix(), "nogui"]
        with self.console.open("wb") as console:
            self.process = subprocess.Popen(command, cwd=self.folder, stdin=subprocess.DEVNULL, stdout=console,
                                            stderr=subprocess.STDOUT)
        say(f"started the server in {rel(self.folder)} (pid {self.process.pid})")

    def _read_log(self) -> None:
        """Append the complete lines written to latest.log since the last call to self.lines."""
        if not self.log.is_file():
            return
        with self.log.open("rb") as f:
            f.seek(self._read_bytes)
            data = f.read()
        end = data.rfind(b"\n") + 1
        self.lines += data[:end].decode("utf-8", "replace").splitlines()
        self._read_bytes += end

    def find_log(self, pattern: str) -> str | None:
        """The first line of latest.log so far that matches the regular expression pattern."""
        self._read_log()
        regex = re.compile(pattern)
        return next((line for line in self.lines if regex.search(line)), None)

    def count_log(self, pattern: str) -> int:
        """The number of lines of latest.log so far that match the regular expression pattern."""
        self._read_log()
        regex = re.compile(pattern)
        return sum(1 for line in self.lines if regex.search(line))

    def first_error(self) -> str | None:
        line = self.find_log(r"/(ERROR|FATAL)\]")
        return line and line.strip()

    def wait_log(self, pattern: str, timeout: float, count: int = 1) -> str:
        """Wait until count lines of latest.log match pattern and return the last of them.

        Fails when timeout seconds pass or the server exits first.
        """
        deadline = time.monotonic() + timeout
        regex = re.compile(pattern)
        while True:
            exited = self.process.poll() is not None  # checked before the read, so the last lines are seen
            self._read_log()
            matches = [line for line in self.lines if regex.search(line)]
            if len(matches) >= count:
                return matches[count - 1]
            if exited:
                raise TestpackError(f"the server exited with code {self.process.returncode} before {pattern!r} "
                                    f"appeared in {rel(self.log)}. First error: {self.first_error()}")
            if time.monotonic() > deadline:
                raise TestpackError(f"no {pattern!r} in {rel(self.log)} after {timeout:.0f}s")
            time.sleep(1)

    def rcon(self, command: str) -> str:
        """Run a console command over RCON and return the reply. Waits for RCON to come up first."""
        self.wait_log(r"RCON running on ", BOOT_TIMEOUT)
        with Rcon("127.0.0.1", self.rcon_port, self.rcon_password) as client:
            return client.command(command)

    def wait_exit(self, timeout: float) -> int:
        """Wait for the server process to end and return its exit code. Kills it and fails after timeout."""
        try:
            return self.process.wait(timeout)
        except subprocess.TimeoutExpired:
            self.process.kill()
            self.process.wait()
            raise TestpackError(f"the server did not exit in {timeout:.0f}s. The script killed it.")

    def stop(self) -> int:
        """Send stop over RCON and wait for the process to end. Returns the exit code."""
        if self.process.poll() is None:
            try:
                self.rcon("stop")
            except ConnectionError:
                pass  # the server can close RCON while it stops, before the reply arrives
        return self.wait_exit(STOP_TIMEOUT)

    def restart(self) -> None:
        """Stop the server and start it again in the same folder, as an owner does.

        The first run's logs/latest.log and console.log become before-restart.log beside them, so the log
        methods read only the new run, from its first line.
        """
        code = self.stop()
        if code != 0:
            raise TestpackError(f"the server exited with code {code} at the restart. See {rel(self.log)}.")
        for path in (self.log, self.console):
            if path.is_file():
                os.replace(path, path.with_name("before-restart.log"))
        self.lines = []
        self._read_bytes = 0
        self.start()


# Scenarios: each scenario_<name>(server) is the command <name>. It runs on a fresh profile with the
# pinned mod set, after start() and before stop().


COBBLEBASE_MIXINS = ("AmbientBehaviorMixin", "BaseManagerMixin", "NavigationHelperMixin", "PassiveXpMixin")
# The three INFO lines at load of the pinned set, each exactly once (CD-CMP-08 to CD-CMP-10).
LOAD_LINES = (
    # CD-CMP-08: the 3 vanilla and the 5 Create mixins applied, and the stats mixin of Apothic Enchanting, the 4 Cobblebase
    # mixins, the menu mixins of Easy Magic and Enchanting Infuser, the mill mixins of Immersive Engineering, the cauldron
    # mixin of Iron's Spells 'n Spellbooks, the Wind Generator mixin of Mekanism Generators, the Stoker's mixins of the Egg
    # Incubator and the Clibano, the Superheater's mixin of the Liquid Blaze Burner and the compressor mixin of
    # PneumaticCraft skipped because their mods are absent.
    re.escape("Mixins: 8 applied [create.AirCurrentMixin, create.BlazeBurnerBlockEntityMixin, create.ItemUseOverridesMixin, "
              "create.WaterWheelBlockEntityMixin, create.WindmillBearingBlockEntityMixin, vanilla.EnchantmentMenuAccess, "
              "vanilla.EnchantmentMenuMixin, vanilla.WorkerPushMixin], 15 skipped ["
              "compat.apothic.EnchantmentTableStatsMixin (apothic_enchanting absent), ")
    + re.escape(", ".join(f"compat.cobblebase.{name} (cobblebase absent)" for name in COBBLEBASE_MIXINS))
    + re.escape(", compat.cobblemon_incubator.EggIncubatorMixin (cobblemon_incubator absent), "
                "compat.createaddition.LiquidBlazeBurnerMixin (createaddition absent), "
                "compat.easymagic.ModEnchantmentMenuMixin (easymagic absent), "
                "compat.enchantinginfuser.InfuserMenuMixin (enchantinginfuser absent), "
                "compat.forbidden_arcanus.ClibanoMixin (forbidden_arcanus absent), "
                "compat.immersiveengineering.WatermillBlockEntityMixin (immersiveengineering absent), "
                "compat.immersiveengineering.WindmillBlockEntityMixin (immersiveengineering absent), "
                "compat.irons_spellbooks.AlchemistCauldronMixin (irons_spellbooks absent), "
                "compat.mekanismgenerators.WindGeneratorMixin (mekanismgenerators absent), "
                "compat.pneumaticcraft.AirCompressorMixin (pneumaticcraft absent)")
    + re.escape("], 0 applied with no injection [], 0 not applied yet []"),
    # CD-CMP-09: the payload version and the nine payloads by direction.
    re.escape("Payloads, version 4: 3 to the client [cobblemon_dynamics:pasture_panel_state, cobblemon_dynamics:leash_overview, "
              "cobblemon_dynamics:area_bounds], 6 to the server [cobblemon_dynamics:work_mode_toggle, "
              "cobblemon_dynamics:pasture_settings, cobblemon_dynamics:pasture_panel_open, "
              "cobblemon_dynamics:pasture_panel_close, cobblemon_dynamics:leash_overview_request, "
              "cobblemon_dynamics:area_watch]"),
    # CD-CMP-10: every role file loads and is active: the 24 with no condition and the AE2 Crank's, beside AE2.
    re.escape("Roles: 26 loaded, 26 active, 0 disabled []"),
)
# CD-CMP-10: without Create and AE2, the 7 roles of Create's handlers are disabled, each with its reason.
CREATE_ROLES = ("cranker", "fan_catalyst_fire", "fan_catalyst_ghost", "fan_catalyst_water", "superheater", "tailwind",
                "wheel_driver")
ROLES_WITHOUT_CREATE = (re.escape("Roles: 25 loaded, 18 active, 7 disabled [")
                        + ", ".join(re.escape(f"cobblemon_dynamics:{role} (handler ") + r"[a-z_:]+ is not registered\)"
                                    for role in CREATE_ROLES)
                        + re.escape("]"))


def once(server: Server, pattern: str) -> str | None:
    """None when exactly one line of the log matches pattern, or the problem."""
    count = server.count_log(pattern)
    return None if count == 1 else f"{count} lines of {rel(server.log)} match {pattern!r}, not 1"


def scenario_smoke(server: Server) -> None:
    """The built jar loads beside the pinned mods, logs its three load lines once, and the server answers over RCON."""
    server.wait_log(DONE, BOOT_TIMEOUT)
    if server.find_log(OUR_MOD_LOADING) is None:
        raise TestpackError(f"no {OUR_MOD_LOADING!r} line in {rel(server.log)}")
    problems = [problem for pattern in LOAD_LINES if (problem := once(server, pattern)) is not None]
    if problems:
        raise TestpackError("; ".join(problems))
    reply = server.rcon("list")
    if "players online" not in reply:
        raise TestpackError(f"unexpected reply to list: {reply!r}")


def reload_data(server: Server) -> None:
    """Run /reload and wait until it ends."""
    loads = server.count_log(RECIPES_LOADED)
    server.rcon("reload")
    # The data pack reload ends on the server thread after the command has replied, so its own log line marks the end.
    server.wait_log(RECIPES_LOADED, RELOAD_TIMEOUT, count=loads + 1)


def write_probe_pack(folder: pathlib.Path) -> pathlib.Path:
    """A world data pack whose Stoker file is the built-in one with PROBE_HANDLER. /reload enables a new world pack."""
    pack = folder / "world" / "datapacks" / PROBE_PACK
    role = json.loads(STOKER_FILE.read_text(encoding="utf-8"))
    role["handler"] = PROBE_HANDLER
    roles = pack / "data" / "cobblemon_dynamics" / "cobblemon_dynamics" / "roles"
    roles.mkdir(parents=True)
    meta = {"pack": {"pack_format": DATA_PACK_FORMAT, "description": "Cobblemon Dynamics reload probe"}}
    (pack / "pack.mcmeta").write_text(json.dumps(meta, indent=2) + "\n", encoding="utf-8", newline="\n")
    (roles / "stoker.json").write_text(json.dumps(role, indent=2) + "\n", encoding="utf-8", newline="\n")
    return pack


def scenario_reload(server: Server) -> None:
    """The claims command answers on the console (CD-UI-14), and /reload applies a changed role file (CD-CFG-08)."""
    server.wait_log(DONE, BOOT_TIMEOUT)
    reply = server.rcon("cobblemondynamics claims")
    if CLAIMS_EMPTY not in reply:
        raise TestpackError(f"unexpected reply to cobblemondynamics claims: {reply!r}")
    reload_data(server)
    if server.find_log(PROBE_APPLIED) is not None:
        raise TestpackError(f"the Stoker names {PROBE_HANDLER} before the probe pack exists")
    pack = write_probe_pack(server.folder)
    reload_data(server)
    skipped = server.find_log(SKIPPED_ROLE)
    if skipped is not None:
        raise TestpackError(f"a role file did not load: {skipped.strip()}")
    if server.find_log(PROBE_APPLIED) is None:
        raise TestpackError(f"CD-CFG-08: after /reload the role registry still uses the old Stoker file, not {rel(pack)}")
    say(f"CD-CFG-08: /reload applied the Stoker file of {rel(pack)}")


def has_key(table: dict, dotted: str) -> bool:
    for part in dotted.split("."):
        if not isinstance(table, dict) or part not in table:
            return False
        table = table[part]
    return True


def check_server_config(folder: pathlib.Path) -> None:
    """CD-CFG-01: after the first start, the server's config folder holds the server config with every key."""
    # Here, not at the top: super-linter's ruff sorts tomllib as third-party and newer ruff as standard library.
    import tomllib

    path = folder / SERVER_CONFIG
    if not path.is_file():
        raise TestpackError(f"CD-CFG-01: no {rel(path)} after the first start")
    try:
        config = tomllib.loads(path.read_text(encoding="utf-8"))
    except tomllib.TOMLDecodeError as error:
        raise TestpackError(f"CD-CFG-01: {rel(path)} is not TOML: {error}")
    missing = [key for key in SERVER_CONFIG_KEYS if not has_key(config, key)]
    if missing:
        raise TestpackError(f"CD-CFG-01: {rel(path)} lacks {', '.join(missing)}")
    say(f"CD-CFG-01: {rel(path)} holds all {len(SERVER_CONFIG_KEYS)} keys")


def coordinates(pos: tuple[int, int, int]) -> str:
    return " ".join(str(c) for c in pos)


def drive_direction(server: Server, pos: tuple[int, int, int]) -> int | None:
    """The saved turn direction of the block entity at pos, or None while it has none, as before its first tick."""
    match = re.search(BLOCK_DATA, server.rcon(f"data get block {coordinates(pos)} {DRIVE_DIRECTION}"))
    return int(match.group(1)) if match else None


def wait_drive(server: Server, block: str, pos: tuple[int, int, int], expected: int) -> None:
    """Wait until the block entity at pos reads the direction expected. Create attaches behaviours on the first tick."""
    deadline = time.monotonic() + DRIVE_TIMEOUT
    while (value := drive_direction(server, pos)) != expected:
        if time.monotonic() > deadline:
            raise TestpackError(f"the {block} at {coordinates(pos)} reads direction {value}, not {expected}")
        time.sleep(0.5)


def scenario_restart(server: Server) -> None:
    """A real restart: the server config file (CD-CFG-01), the turn direction that a wheel and a crank save with their block
    entities (CD-WHL-07, CD-CRK-08), and an empty claim registry after the restart (CD-CLM-07).

    Pasturing needs a player, which the test pack has not got, so the restart checks that need a worker (the claims, bindings,
    flips, beds and Work Stamina of CD-CLM-07, CD-LSH-07, CD-WHL-07, CD-CRK-08, CD-BED-14 and CD-STA-04) stay in the GameTests.
    """
    server.wait_log(DONE, BOOT_TIMEOUT)
    check_server_config(server.folder)  # before the first restart, so the file is the one that the first start wrote
    server.rcon("forceload add 0 0")
    for block, pos in DRIVES.items():
        reply = server.rcon(f"setblock {coordinates(pos)} {block}")
        if "Changed the block" not in reply:
            raise TestpackError(f"setblock {block} failed: {reply!r}")
    for block, pos in DRIVES.items():
        wait_drive(server, block, pos, 1)  # a new target turns forward
        server.rcon(f"data merge block {coordinates(pos)} {{{DRIVE_DIRECTION}:-1}}")
        wait_drive(server, block, pos, -1)
    server.restart()
    server.wait_log(DONE, BOOT_TIMEOUT)
    for block, pos in DRIVES.items():
        value = drive_direction(server, pos)
        if value != -1:
            raise TestpackError(f"CD-WHL-07, CD-CRK-08: the {block} turns {value} after the restart, -1 before it")
    say("CD-WHL-07, CD-CRK-08: the wheel and the crank kept direction -1 through the restart")
    reply = server.rcon("cobblemondynamics claims")
    if CLAIMS_EMPTY not in reply:
        raise TestpackError(f"CD-CLM-07: the registry is not empty after the restart: {reply!r}")
    error = server.find_log(r"/(ERROR|FATAL)\].*(cobblemon_?dynamics|codes\.honor)")
    if error is not None:
        raise TestpackError(f"the restarted server logged an error of ours: {error.strip()}")


# CD-CRP-05: beside the crop mods of COHO 2.5.0 (the "crops" pins), a data load logs one line for each farming role:
# "Farming: <role> <total> blocks [<adapter> <count>, ...], no adapter [<block id>, ...]".
CROPS_BOOT_TIMEOUT = 600  # the crop mods and their libraries add 25 jars to the pinned set
# Vanilla's TagLoader logs these when a tag file does not parse, or when a required entry of a tag is missing. The tags are
# those that the farming lines read.
TAG_LOAD_FAILED = (r"Couldn't (read tag list|load tag) "
                   r"(minecraft:(crops|saplings)|cobblemon:(berries|mints|apricorns)|cobblemon_dynamics:\S+) ")
# The blocks of the two target tags in the crops case, by family, from the table "The crop families of COHO 2.5.0" of
# ADR-0015 and the tag files of the pinned jars. Each row gives the blocks, their number, and the adapter of the Cultivator
# and of the Harvester, or None when that role's target tag does not hold them. The rows sum to crops_expected in mods.json.
# The Cultivator's tag also holds #minecraft:saplings (CD-LUM-23), whose rows close the table: Minecraft's 10 saplings and those
# that the saplings tag files of the case's jars add, each a BonemealableBlock that the growth adapter reads.
CROP_FAMILIES = (
    # Minecraft 1.21.1: its #minecraft:crops, then the explicit entries of our target tags
    ("minecraft: wheat, carrots, potatoes, beetroots", 4, "growth", "crop"),
    ("minecraft: melon_stem, pumpkin_stem, torchflower_crop, pitcher_crop", 4, "growth", "never"),
    ("minecraft: sweet_berry_bush", 1, "growth", "pick_to_age_1"),
    ("minecraft: cave_vines, cave_vines_plant", 2, "growth", "cave_vines"),
    ("minecraft: cocoa", 1, "growth", "break_and_replant"),
    ("minecraft: nether_wart", 1, None, "break_and_replant"),
    ("minecraft: attached_melon_stem, attached_pumpkin_stem", 2, None, "gourd"),
    # Cobblemon 1.8.4: #cobblemon:berries and #cobblemon:mints, then its explicit entries
    ("cobblemon: the berry trees of #cobblemon:berries", 70, "growth", "berry_tree"),
    ("cobblemon: the 6 mints of #cobblemon:mints, revival_herb, medicinal_leek, vivichoke_seeds", 9, "growth", "crop"),
    ("cobblemon: hearty_grains", 1, "growth", "upper_half"),
    ("cobblemon: galarica_nut_bush", 1, "growth", "pick_to_age_1"),
    # Farmer's Delight 1.3.4: its #minecraft:crops, then rice
    ("farmersdelight: cabbages, onions, rice_panicles", 3, "growth", "crop"),
    ("farmersdelight: tomatoes, tomatoes_on_rope", 2, "growth", "pick_to_age_0"),
    ("farmersdelight: budding_tomatoes", 1, "growth", "never"),
    ("farmersdelight: rice", 1, "growth", None),
    # Expanded Delight 0.1.4 and Miner's Delight 1.4.5
    ("expandeddelight: asparagus_crop, sweet_potato_crop, chili_pepper_crop, peanut_crop", 4, "growth", "crop"),
    ("expandeddelight: cranberry_plant", 1, "growth", "pick_to_age_1"),
    ("minersdelight: cave_carrots", 1, "growth", "crop"),
    # Supplementaries 4.0.2, which registers its two tomato blocks only beside Farmer's Delight
    ("supplementaries: flax", 1, "growth", "crop"),
    ("supplementaries: rope_tomatoes, stick_tomatoes", 2, "growth", "never"),
    # Immersive Engineering 12.4.2-194
    ("immersiveengineering: hemp", 1, "growth", "upper_half"),
    # The Aether 1.5.10 and Deep Aether 1.1.5.1
    ("aether: berry_bush_stem", 1, "growth", None),
    ("aether: berry_bush", 1, None, "break_and_replant"),
    ("deep_aether: squash_stem", 1, "growth", "never"),
    ("deep_aether: attached_squash_stem", 1, None, "gourd"),
    ("deep_aether: golden_vines, golden_vines_plant (ADR-0020)", 2, "growth", "cave_vines_tag"),
    # Oh The Biomes We've Gone 2.6.3
    ("biomeswevegone: pale_pumpkin_stem", 1, "growth", "never"),
    ("biomeswevegone: attached_pale_pumpkin_stem", 1, None, "gourd"),
    ("biomeswevegone: blueberry_bush, oddion_crop", 2, "growth", "pick_to_age_1"),
    ("biomeswevegone: apple_fruit, green_apple_fruit, baobab_fruit, yucca_fruit, soul_fruit (ADR-0020)", 5, "growth",
     "pick_to_age_0"),
    ("biomeswevegone: white_puffball (ADR-0020)", 1, "growth", "pick_to_age_1"),
    # The Undergarden 0.9.6
    ("undergarden: underbean_bush, blisterberry_bush", 2, "growth", "pick_to_age_1"),
    ("undergarden: gloomgourd_stem", 1, "growth", "never"),
    ("undergarden: gloomgourd_stem_attached", 1, None, "gourd"),
    ("undergarden: ditchbulb_plant (ADR-0020)", 1, "growth", "pick_to_age_0"),
    # Ars Nouveau 5.13.5 and Occultism 1.227.0
    ("ars_nouveau: magebloom_crop", 1, "growth", "crop"),
    ("ars_nouveau: sourceberry_bush", 1, "growth", "pick_to_age_1"),
    ("ars_nouveau: bastion_pod, bombegranate_pod, frostaya_pod, mendosteen_pod (ADR-0020)", 4, "growth", "break_and_replant"),
    ("occultism: datura", 1, "growth", "crop"),
    # Regions Unexplored 0.6.3
    ("regions_unexplored: salmonberry_bush", 1, "growth", "pick_to_age_1"),
    ("regions_unexplored: duskmelon", 1, "growth", "pick_to_age_0"),
    # Pam's HarvestCraft 2 Crops and Trees 1.0.9
    ("pamhc2crops: the pam<crop>crop blocks of its #minecraft:crops", 97, "growth", "crop"),
    ("pamhc2trees: the 47 hanging fruits and 3 log fruits, pam<fruit>", 50, "growth", "pick_to_age_0"),
    # #minecraft:saplings, the Cultivator's only (Task 3 of the 1.2 plan)
    ("minecraft: the 6 wood saplings, cherry_sapling, mangrove_propagule, azalea, flowering_azalea", 10, "growth", None),
    ("cobblemon: the 7 apricorn saplings, saccharine_sapling", 8, "growth", None),
    ("aether: skyroot_sapling, golden_oak_sapling", 2, "growth", None),
    ("deep_aether: the roseroot, blue roseroot, yagroot, cruderoot, conberry and sunroot saplings", 6, "growth", None),
    ("expandeddelight: cinnamon_sapling", 1, "growth", None),
    ("biomeswevegone: the <wood>_sapling blocks of its #minecraft:saplings", 44, "growth", None),
    ("undergarden: smogstem_sapling, wigglewood_sapling, grongle_sapling", 3, "growth", None),
    ("ars_nouveau: the blue, green, purple and red archwood saplings", 4, "growth", None),
    ("occultism: otherworld_sapling, otherworld_sapling_natural", 2, "growth", None),
    ("regions_unexplored: the 34 <wood>_sapling blocks and saguaro_cactus_flower of its #minecraft:saplings", 35, "growth", None),
    ("pamhc2trees: the 50 <fruit>_sapling blocks", 50, "growth", None),
)


def crop_family_counts() -> dict[str, dict[str, int]]:
    """The sums of CROP_FAMILIES by role and adapter, in the form of crops_expected in mods.json."""
    counts: dict[str, dict[str, int]] = {"cultivator": {}, "harvester": {}}
    for _blocks, number, *adapters in CROP_FAMILIES:
        for by_adapter, adapter in zip(counts.values(), adapters, strict=True):
            if adapter is not None:
                by_adapter[adapter] = by_adapter.get(adapter, 0) + number
    return {role: dict(sorted(by_adapter.items())) for role, by_adapter in counts.items()}


def farming_line(role: str) -> str:
    return rf"Farming: {re.escape(role)} (\d+) blocks \[([^\]]*)\], no adapter \[([^\]]*)\]"


def adapter_counts(listed: str) -> dict[str, int]:
    """The adapters of a farming line with their counts: 'crop 1, pick_to_age_1 1' gives {'crop': 1, 'pick_to_age_1': 1}."""
    pairs = [part.rsplit(" ", 1) for part in listed.split(", ") if part]
    return {adapter: int(count) for adapter, count in pairs}


def scenario_crops(server: Server) -> None:
    """CD-CRP-05: beside the crop mods of COHO 2.5.0, each farming line names no block without an adapter, and each adapter
    counts the blocks that crops_expected in mods.json gives it. The Cultivator's growth count holds the saplings of
    #minecraft:saplings (CD-LUM-23, CD-CRP-01)."""
    expected = PINS["crops_expected"]
    if (families := crop_family_counts()) != expected:
        raise TestpackError(f"CROP_FAMILIES of testpack.py sums to {families}, but mods.json expects {expected}")
    server.wait_log(DONE, CROPS_BOOT_TIMEOUT)
    problems = []
    failed = server.find_log(TAG_LOAD_FAILED)
    if failed is not None:
        problems.append(failed.strip())
    for role, counts in expected.items():
        pattern = farming_line(role)
        if (problem := once(server, pattern)) is not None:
            problems.append(problem)
            continue
        _total, listed, unadapted = re.search(pattern, server.find_log(pattern)).groups()
        if unadapted:
            problems.append(f"the {role} line names blocks with no adapter: {unadapted}")
        actual = adapter_counts(listed)
        wrong = [f"{adapter} {actual.get(adapter, 0)} instead of {counts.get(adapter, 0)}"
                 for adapter in sorted(actual.keys() | counts.keys()) if actual.get(adapter, 0) != counts.get(adapter, 0)]
        if wrong:
            problems.append(f"the {role} line counts {', '.join(wrong)}")
    if problems:
        raise TestpackError("; ".join(problems))
    say(f"CD-CRP-05: both farming lines name no block without an adapter and count {expected}")


# CD-OPT-15: beside the pinned set, the case mods installs every mod of the table of ADR-0016 that Modrinth or the folders of
# TESTPACK_LOCAL_JARS hold, with their libraries: the "optional" pins of mods.json. Each is the file of COHO pack 2.7.0 where the
# pack has the mod, and the 1.2 plan's pin otherwise. Its kotlinforforge pin replaces the pinned 5.10.0 with the pack's 5.13.0.
MODS_BOOT_TIMEOUT = 900
# CD-OPT-11 (R92): the adapters of each mod of compat/OptionalMods.kt that has a compat package, which logs one compat line for each
# of these mods that is loaded. A mod that tags and data maps alone support logs no line. TestpackModsCaseTest keeps the two in step.
COMPAT_ADAPTERS = {
    "immersiveengineering": ("ie_furnace", "ie_watermill", "ie_windmill"),
    "mekanism": ("fuelwood_heater", "mekanism_heat"),
    "mekanismgenerators": ("wind_generator",),
    "railcraft": ("railcraft_fuel", "railcraft_firebox"),
    "pneumaticcraft": ("pnc_compressor", "pnc_heat", "pnc_air"),
    "botanypots": ("pot_cultivator", "pot_harvester"),
    "ironfurnaces": ("iron_furnace",),
    "cookingforblockheads": ("cfb_oven",),
    "forbidden_arcanus": ("clibano",),
    "cobblemon_incubator": ("egg_incubator",),
    "ars_nouveau": ("volcanic_sourcelink",),
    "createaddition": ("liquid_burner",),
    "create_connected": ("crank_wheel",),
    "create_enchantment_industry": ("muse_infuser",),
    "irons_spellbooks": ("alchemist_cauldron",),
    "easymagic": ("muse_table",),
    "enchantinginfuser": ("muse_infusers",),
    "experiencelib": ("collector_xp",),
    "dynamictrees": ("lumberjack_fell",),
    "apothic_enchanting": ("muse_quanta",),
    "ae2": ("ae2_crank",),
    "jade": ("jade_plugin",),
}
COMPAT_LINE = r"Compat: (\S+) (\S+) \[([^\]]*)\]"
ROLES_LINE = r"Roles: \d+ loaded, \d+ active, \d+ disabled \["
MIXINS_LINE = r"Mixins: \d+ applied \["
# CD-OPT-04: the role files that their conditions skipped. Beside every supported mod, none is.
SKIPPED_ROLES_LINE = r"Roles not loaded, their mods are absent: "
NO_SKIPPED_ROLES_LINE = "Roles not loaded, their mods are absent: 0 []"
# The mixins of Cobblebase, which is no mod of the table of ADR-0016, so the case does not install it.
COBBLEBASE_PACKAGE = "compat.cobblebase."
OUR_ERROR = r"/(ERROR|FATAL)\].*(cobblemon_dynamics|codes\.honor\.cobblemondynamics)"
# CD-FRM-03: a harvest_loot entry that names a loot table that did not load ends the harvester's farming line with this list.
UNKNOWN_LOOT_TABLE = r"Farming: harvester .*, unknown loot table \["


def installed_mods(folder: pathlib.Path) -> dict[str, str]:
    """The mod id and version of every mod in the profile's mods folder, from each jar's neoforge.mods.toml."""
    import tomllib  # a module new in Python 3.11, imported here for the import order of CI's ruff (see CLAUDE.md)

    mods = {}
    for jar in sorted((folder / "mods").glob("*.jar")):
        with zipfile.ZipFile(jar) as zf:
            if "META-INF/neoforge.mods.toml" not in zf.namelist():
                continue
            toml = tomllib.loads(zf.read("META-INF/neoforge.mods.toml").decode("utf-8"))
        for mod in toml.get("mods", []):
            mods[mod["modId"]] = str(mod.get("version", ""))
    return mods


def jar_roles_and_mixins(folder: pathlib.Path) -> tuple[int, list[str]]:
    """The number of role files in the profile's copy of the built jar, and the mixins of its config for both sides."""
    jar = next((folder / "mods").glob(f"{MOD_ID}-*.jar"))
    with zipfile.ZipFile(jar) as zf:
        roles = [n for n in zf.namelist() if re.fullmatch(rf"data/{MOD_ID}/{MOD_ID}/roles/[^/]+\.json", n)]
        mixins = json.loads(zf.read(f"{MOD_ID}.mixins.json"))["mixins"]
    return len(roles), mixins


def expected_mixins_line(mixins: list[str]) -> str:
    """CD-CMP-08: every mixin of the common config applied, except Cobblebase's, which skip because the case leaves it out."""
    applied = sorted(name for name in mixins if not name.startswith(COBBLEBASE_PACKAGE))
    skipped = sorted(f"{name} (cobblebase absent)" for name in mixins if name.startswith(COBBLEBASE_PACKAGE))
    return (f"Mixins: {len(applied)} applied [{', '.join(applied)}], {len(skipped)} skipped [{', '.join(skipped)}], "
            "0 applied with no injection [], 0 not applied yet []")


def exact_line_problem(server: Server, expected: str, actual: str) -> str | None:
    """None when exactly one line of the log ends with the message expected, else the problem with the first line that matches
    the pattern actual, which finds the line that the message should have been."""
    count = server.count_log(re.escape(expected) + "$")
    if count == 1:
        return None
    line = server.find_log(actual)
    return f"{count} lines end with the expected {expected[:40]}..., not 1; the log has: {line.split(']: ', 1)[-1] if line else 'none'}"


def compat_line_problems(server: Server, installed: dict[str, str]) -> list[str]:
    """CD-OPT-11: one compat line for each installed mod of COMPAT_ADAPTERS, with each of its adapters found."""
    lines: dict[str, list[re.Match]] = {}
    for line in server.lines:
        if match := re.search(COMPAT_LINE, line):
            lines.setdefault(match.group(1), []).append(match)
    problems = [f"a compat line for {mod}, which is no mod of COMPAT_ADAPTERS" for mod in lines if mod not in COMPAT_ADAPTERS]
    for mod, adapters in COMPAT_ADAPTERS.items():
        found = lines.get(mod, [])
        if mod not in installed:
            problems.append(f"the case installs no {mod}")
        elif len(found) != 1:
            problems.append(f"{len(found)} compat lines for {mod}, not 1")
        elif (listed := found[0].group(3)) != ", ".join(f"{adapter} found" for adapter in sorted(adapters)):
            problems.append(f"Compat: {mod} {found[0].group(2)} [{listed}]")
    return problems


# CD-FRM-08: beside every crop mod of the table of ADR-0020, a farming line names a block without an adapter only for a mod of
# the default #cobblemon_dynamics:cultivator/never, whose crops the Cultivator never grows (CD-FIX-04).
NEVER_GROWN = {"cultivator": ("mysticalagriculture",), "harvester": ()}


def farming_line_problems(server: Server) -> list[str]:
    """CD-FRM-08: one farming line for each role, and no block without an adapter outside the mods of NEVER_GROWN."""
    problems = []
    for role, never_grown in NEVER_GROWN.items():
        pattern = farming_line(role)
        if (problem := once(server, pattern)) is not None:
            problems.append(problem)
            continue
        unadapted = re.search(pattern, server.find_log(pattern)).group(3)
        stray = [block for block in unadapted.split(", ") if block and block.split(":", 1)[0] not in never_grown]
        if stray:
            problems.append(f"the {role} line names blocks with no adapter: {', '.join(stray)}")
    return problems


def scenario_mods(server: Server) -> None:
    """CD-OPT-15: beside every mod of the table of ADR-0016 and the default config (CD-OPT-01), each compat line names every adapter
    as found (CD-OPT-11), the roles line names every role file of the jar as active (CD-CMP-10), no role file is skipped (CD-OPT-04),
    the mixins line names every mixin as applied, except Cobblebase's (CD-CMP-08), and each crop family has an adapter (CD-FRM-08)."""
    server.wait_log(DONE, MODS_BOOT_TIMEOUT)
    problems = []
    if server.find_log(OUR_MOD_LOADING) is None:
        problems.append(f"no {OUR_MOD_LOADING!r} line")
    installed = installed_mods(server.folder)
    problems += compat_line_problems(server, installed)
    problems += farming_line_problems(server)
    role_files, mixins = jar_roles_and_mixins(server.folder)
    expected = (
        (f"Roles: {role_files} loaded, {role_files} active, 0 disabled []", ROLES_LINE),
        (NO_SKIPPED_ROLES_LINE, SKIPPED_ROLES_LINE),
        (expected_mixins_line(mixins), MIXINS_LINE),
    )
    problems += [problem for line, actual in expected if (problem := exact_line_problem(server, line, actual)) is not None]
    for pattern in (OUR_ERROR, MIXIN_FAILURE, UNKNOWN_LOOT_TABLE, TAG_LOAD_FAILED):
        if (line := server.find_log(pattern)) is not None:
            problems.append(line.strip())
    if problems:
        raise TestpackError("; ".join(problems))
    say(f"CD-OPT-15: {len(installed)} mods loaded; {len([m for m in COMPAT_ADAPTERS if m in installed])} compat lines with every "
        f"adapter found; {role_files} roles active; every mixin applied but Cobblebase's; every crop family with an adapter")


def scenarios() -> dict[str, Callable[[Server], None]]:
    return {name.removeprefix("scenario_"): fn for name, fn in globals().items() if name.startswith("scenario_")}


# A scenario named here also installs the pins of the mods.json section that it names, beside the pinned set. A pin of that
# section whose key is a key of the pinned set replaces that pin.
SCENARIO_SECTIONS = {"crops": "crops", "mods": "optional"}
# The heap of a scenario whose server needs more than the default of start(). The machine's rule caps a test server at 4 GB.
SCENARIO_HEAP = {"mods": "-Xmx4G"}


def run_scenario(name: str) -> None:
    section = SCENARIO_SECTIONS.get(name)
    folder = install(name, PINS[section] if section else None)
    with Server(folder) as server:
        server.start([SCENARIO_HEAP[name]] if name in SCENARIO_HEAP else None)
        scenarios()[name](server)
        code = server.stop()
    if code != 0:
        raise TestpackError(f"the server exited with code {code} after stop. See {rel(server.log)}.")


# Dependency-range demos


class Case(NamedTuple):
    """One dependency-range case.

    swap maps a mod key of mods.json to a demo_versions key to install instead, or to None to leave the
    mod out. neoforge is the demo_versions key of another NeoForge version. reject is the mod id and
    range that FML must reject, or None when the server must load. log is a pattern that one line of a
    loaded server's log must match, such as the roles line of CD-CMP-10.
    """

    name: str
    swap: dict[str, str | None]
    neoforge: str | None = None
    reject: tuple[str, str] | None = None
    log: str | None = None


DEPS_CASES = [
    # The floor loads the whole set: the stamina_view attachment uses NeoForge's attachment sync (CD-PLAT-01).
    Case("neoforge-floor", {}, neoforge="neoforge_floor"),
    Case("neoforge-below-floor", {}, neoforge="neoforge_below_floor", reject=("neoforge", "[21.1.219,)")),
    Case("cobblemon-below-floor", {"cobblemon": "cobblemon_below_floor"}, reject=("cobblemon", "[1.8.4,1.9)")),
    Case("create-below-floor", {"create": "create_below_floor"}, reject=("create", "[6.0.10,6.1)")),
    Case("ae2-below-floor", {"ae2": "ae2_below_floor"}, reject=("ae2", "[19.2,20)")),
    Case("without-create-ae2", {"create": None, "ae2": None, "guideme": None}, log=ROLES_WITHOUT_CREATE),
    Case("kff-floor", {}),  # the pinned set already uses kotlinforforge 5.10.0, the floor of [5.10,)
]


def run_case(case: Case) -> tuple[str, str]:
    demo = PINS["demo_versions"]
    overrides = {mod: demo[key] if key else None for mod, key in case.swap.items()}
    neoforge = demo[case.neoforge] if case.neoforge else None
    for pin in [*overrides.values(), neoforge]:
        if pin is not None and not pin.get("url"):
            return "SKIPPED", f"{pin_name(pin)} has no NeoForge {PINS['minecraft']} release"
    with Server(install(f"deps-{case.name}", overrides, neoforge)) as server:
        server.start()
        first = server.wait_log(f"{DONE}|{REJECTED}", BOOT_TIMEOUT)
        loaded = re.search(DONE, first) is not None
        if loaded:
            server.stop()
        else:
            server.wait_exit(STOP_TIMEOUT)  # FML ends the server itself after a rejection
    if case.reject is None:
        if not loaded:
            return "FAIL", f"FML rejected the set: {first.strip()}"
        if server.find_log(OUR_MOD_LOADING) is None:
            return "FAIL", f"server loaded without a {OUR_MOD_LOADING!r} line"
        if case.log is not None and (problem := once(server, case.log)) is not None:
            return "FAIL", problem
        return "PASS", f"loaded: {first.split(']: ', 1)[-1].strip()}"
    mod, version_range = case.reject
    if loaded:
        return "FAIL", f"the server loaded, but FML must reject {mod} {version_range}"
    expected = rf"Mod ID: '{re.escape(mod)}', Requested by: '{MOD_ID}', Expected range: '{re.escape(version_range)}'"
    line = server.find_log(expected)
    if line is None:
        return "FAIL", f"FML did not reject {mod} {version_range} for {MOD_ID}. See {rel(server.log)}."
    return "PASS", line.strip()


def deps_demo() -> bool:
    """Run every dependency-range case, print one CASE line each, and return True when none failed."""
    results = []
    for case in DEPS_CASES:
        say(f"deps case {case.name}")
        try:
            status, detail = run_case(case)
        except (TestpackError, OSError) as error:
            status, detail = "FAIL", str(error)
        say(f"  -> {status}")
        results.append((case.name, status, detail))
    for name, status, detail in results:
        say(f"CASE {name}: {status} {detail}")
    ran = [status for _, status, _ in results if status != "SKIPPED"]
    return bool(ran) and all(status == "PASS" for status in ran)


# Compatibility with Cobbleworkers and Cobblebase


class CompatCase(NamedTuple):
    """One neighbour mod beside the pinned set.

    mods holds the keys under "compat" in mods.json to install: the neighbour first, then the libraries
    it needs. The server logs every class it loads: present names a class of ours that must load, which
    shows that the log sees our classes, and absent holds the class name prefixes of the other mod's
    compat code, which must never load (CD-CMP-06, CD-CMP-07).
    """

    name: str
    mods: tuple[str, ...]
    present: str
    absent: tuple[str, ...]


OUR_PACKAGE = "codes.honor.cobblemondynamics."
FTB_CHUNKS = OUR_PACKAGE + "compat.ftbchunks."
OPAC = OUR_PACKAGE + "compat.opac."
MINECOLONIES = OUR_PACKAGE + "compat.minecolonies."
COMPAT_CASES = [
    # Cobblebase 2.0.1 needs Cloth Config at run time, although its neoforge.mods.toml does not list it.
    CompatCase("compat_cobblebase", ("cobblebase", "cloth_config"), OUR_PACKAGE + "compat.CobblebaseHooks",
               (OUR_PACKAGE + "compat.Cobbleworkers", FTB_CHUNKS, OPAC, MINECOLONIES)),
    CompatCase("compat_cobbleworkers", ("cobbleworkers",), OUR_PACKAGE + "compat.CobbleworkersCompat",
               (OUR_PACKAGE + "compat.Cobblebase", OUR_PACKAGE + "mixin.compat.cobblebase.", FTB_CHUNKS, OPAC, MINECOLONIES)),
    # CD-QWK-33, CD-LND-13: each claim mod loads only its own compat package.
    CompatCase("compat_ftbchunks", ("ftbchunks", "ftbteams", "ftblibrary", "architectury"), FTB_CHUNKS + "FtbChunksCompat",
               (OPAC, MINECOLONIES)),
    CompatCase("compat_opac", ("openpartiesandclaims",), OPAC + "OpacCompat", (FTB_CHUNKS, MINECOLONIES)),
    CompatCase("compat_minecolonies", ("minecolonies", "structurize", "blockui", "domum_ornamentum", "multipiston"),
               MINECOLONIES + "MineColoniesCompat", (FTB_CHUNKS, OPAC)),
]
CLASS_LOG = "classload.log"
# CobblebaseHooks logs this once when a Cobblebase hook did not apply (CD-CMP-05).
HOOKS_MISSING = r"Cobblebase hooks .* did not apply"
MIXIN_FAILURE = r"Mixin apply failed|InvalidInjectionException|InjectionError|cobblemon_dynamics\.mixins\.json.*(ERROR|failed)"


def loaded_classes(log: pathlib.Path) -> set[str]:
    """The class names in a -Xlog:class+load log: '[0.123s][info][class,load] a.b.C source: ...'."""
    if not log.is_file():
        raise TestpackError(f"no class load log at {rel(log)}")
    names = set()
    with log.open(encoding="utf-8", errors="replace") as f:
        for line in f:
            match = re.search(r"\[class,load\] (\S+)", line)
            if match:
                names.add(match.group(1))
    return names


def run_compat_case(case: CompatCase) -> tuple[str, str]:
    pins = {mod: PINS["compat"][mod] for mod in case.mods}
    pin = pins[case.mods[0]]
    for extra in pins.values():
        if not extra.get("url"):
            return "SKIPPED", f"{pin_name(extra)} has no NeoForge {PINS['minecraft']} release"
    folder = install(case.name, pins)
    problems = []
    with Server(folder) as server:
        server.start([f"-Xlog:class+load=info:file={CLASS_LOG}"])
        server.wait_log(DONE, BOOT_TIMEOUT)
        if server.find_log(OUR_MOD_LOADING) is None:
            problems.append(f"no {OUR_MOD_LOADING!r} line")
        for prefix in case.absent:
            error = server.find_log(rf"/(ERROR|FATAL)\].*{re.escape(prefix)}")
            if error is not None:
                problems.append(f"an error names {prefix}: {error.strip()}")
        for pattern in (HOOKS_MISSING, MIXIN_FAILURE):
            line = server.find_log(pattern)
            if line is not None:
                problems.append(line.strip())
        code = server.stop()
    if code != 0:
        problems.append(f"the server exited with code {code} after stop")
    classes = loaded_classes(folder / CLASS_LOG)
    if case.present not in classes:
        problems.append(f"{case.present} never loaded")
    for prefix in case.absent:
        loaded = sorted(name for name in classes if name.startswith(prefix))
        if loaded:
            problems.append(f"loaded {', '.join(loaded)}")
    if problems:
        return "FAIL", "; ".join(problems)
    return "PASS", f"{pin_name(pin)}: started and stopped, {case.present} loaded, none of {', '.join(case.absent)} loaded"


def compat_demo() -> bool:
    """Run each compat case, print one CASE line each, and return True when none failed."""
    results = []
    for case in COMPAT_CASES:
        say(f"compat case {case.name}")
        try:
            status, detail = run_compat_case(case)
        except (TestpackError, OSError) as error:
            status, detail = "FAIL", str(error)
        say(f"  -> {status}")
        results.append((case.name, status, detail))
    for name, status, detail in results:
        say(f"CASE {name}: {status} {detail}")
    ran = [status for _, status, _ in results if status != "SKIPPED"]
    return bool(ran) and all(status == "PASS" for status in ran)


# Client mods folder


def client() -> pathlib.Path:
    """Fill run/testpack/client/mods/ with the pinned mods and the built jar, for a manual play-test."""
    mods = PACK / "client" / "mods"
    clear(mods)
    mods.mkdir(parents=True)
    for pin in mod_set():
        shutil.copy2(fetch_pin(pin), mods / pin["filename"])
    jar = mod_jar()
    shutil.copy2(jar, mods / jar.name)
    return mods


def main() -> int:
    sys.stdout.reconfigure(errors="replace")
    parser = argparse.ArgumentParser(description=__doc__.splitlines()[0])
    parser.add_argument("command", choices=["resolve", "deps", "compat", "client", *scenarios()])
    command = parser.parse_args().command
    try:
        if command == "resolve":
            resolve()
            return 0
        if command == "client":
            say(str(client()))
            say(f"Point the mods folder of a clean NeoForge {PINS['neoforge']['version']} launcher instance at "
                "this folder (never an existing modpack instance).")
            return 0
        if command == "deps":
            passed = deps_demo()
            say("DEPS PASS" if passed else "DEPS FAIL")
            return 0 if passed else 1
        if command == "compat":
            passed = compat_demo()
            say("COMPAT PASS" if passed else "COMPAT FAIL")
            return 0 if passed else 1
        run_scenario(command)
    except (TestpackError, OSError) as error:
        say(f"{command.upper()} FAIL: {error}")
        return 1
    say(f"{command.upper()} PASS")
    return 0


if __name__ == "__main__":
    sys.exit(main())
