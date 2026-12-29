"""Présence Anime-SYNC par USB. Voir le guide dans ce dossier."""
import argparse
import json
import socket
import subprocess
import time

from pypresence import Presence


def activity(port):
    try:
        with socket.create_connection(("127.0.0.1", port), timeout=2) as stream:
            with stream.makefile("rb") as reader:
                raw = reader.read(16385)
            if len(raw) > 16384:
                return None
            value = json.loads(raw)
            return value["title"], value["episode"]
    except (OSError, ValueError, KeyError):
        return None


def main():
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("application_id", help="Application ID public du portail Discord")
    parser.add_argument("--serial", help="Téléphone à utiliser si plusieurs sont branchés")
    args = parser.parse_args()
    if not args.application_id.isdecimal():
        parser.error("L’Application ID doit être numérique.")
    adb = ["adb"] + (["-s", args.serial] if args.serial else [])
    port = int(subprocess.check_output(adb + ["forward", "tcp:0", "localabstract:animesync_beta_presence"], text=True).strip())
    rpc = Presence(args.application_id)
    try:
        rpc.connect()
        previous = None
        while True:
            current = activity(port)
            if current != previous:
                if current:
                    rpc.update(details=current[0][:128], state=current[1][:128])
                else:
                    rpc.clear()
                previous = current
            time.sleep(5)
    except KeyboardInterrupt:
        pass
    finally:
        try:
            rpc.close()
        finally:
            subprocess.run(adb + ["forward", "--remove", f"tcp:{port}"], check=False)


if __name__ == "__main__":
    main()
