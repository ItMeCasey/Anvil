#!/usr/bin/env python3
"""A world to play in, with Anvil and every mod in bench/mods.  play.py world  makes it once (a server starts and stops); play.py  starts the game in it."""
import gzip
import os
import secrets
import shutil
import socket
import struct
import subprocess
import sys
import time
from pathlib import Path

sys.path.insert(0, str(Path(__file__).resolve().parent))
from server import MODS, MODULE, gradle  # noqa: E402

FOLDER = "runs/play"
GAME = MODULE / FOLDER
ENV = {**os.environ, "ANVIL_RUN_DIR": FOLDER, "ANVIL_PLAY": "1"}


def prepare():
    shutil.rmtree(GAME / "mods", ignore_errors=True)
    (GAME / "mods").mkdir(parents=True)
    for jar in MODS.glob("*.jar"):
        shutil.copy(jar, GAME / "mods")
    (GAME / "config").mkdir(exist_ok=True)
    common = GAME / "config" / "forge-common.toml"
    if not common.exists():  # see BENCHMARKS.md: all studio mods together go over the default
        common.write_text("[general]\n\tchannelListLimit = 65536\n")


def stop(password):
    """Asks the server to save and stop."""
    with socket.create_connection(("127.0.0.1", 8774), 10) as link:
        for number, kind, text in ((1, 3, password), (2, 2, "stop")):
            body = struct.pack("<ii", number, kind) + text.encode() + b"\0\0"
            link.sendall(struct.pack("<i", len(body)) + body)
            link.recv(4096)


def world():
    if (GAME / "saves" / "play").exists():
        sys.exit("the play world is there already")
    prepare()
    password = secrets.token_hex(8)
    (GAME / "eula.txt").write_text("eula=true\n")
    (GAME / "server.properties").write_text("online-mode=false\ngamemode=creative\nserver-ip=127.0.0.1\nserver-port=8773\nenable-rcon=true\nrcon.port=8774\n"
                                            f"rcon.password={password}\nlevel-name=saves/play\n")
    log = GAME / "make-world.log"
    with open(log, "w", encoding="utf-8") as out:
        server = subprocess.Popen(gradle("runServer", "--offline"), cwd=MODULE, env=ENV, stdout=out, stderr=subprocess.STDOUT, stdin=subprocess.DEVNULL)
        while server.poll() is None and "RCON running" not in log.read_text(encoding="utf-8", errors="replace"):
            time.sleep(1)
        if server.poll() is not None:
            sys.exit(f"the server did not start; see {log}")
        stop(password)
        server.wait(120)
    (GAME / "server.properties").unlink()
    level = GAME / "saves" / "play" / "level.dat"
    data = gzip.decompress(level.read_bytes())
    off = b"\x01\x00\x0dallowCommands\x00"
    if data.count(off) != 1:
        sys.exit("commands could not be turned on")
    level.write_bytes(gzip.compress(data.replace(off, off[:-1] + b"\x01")))
    print("world made")


def play():
    prepare()
    subprocess.run([sys.executable, str(Path.home() / ".claude" / "tools" / "showcase-options.py"), str(GAME)], check=True)
    sys.exit(subprocess.run(gradle("runClient", "--offline"), cwd=MODULE, env=ENV, stdin=subprocess.DEVNULL).returncode)


if __name__ == "__main__":
    world() if sys.argv[1:] == ["world"] else play()
