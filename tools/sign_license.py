#!/usr/bin/env python3
"""Issue an offline Job Mod Ed25519 license. Requires OpenSSL with Ed25519 support."""
import argparse
import base64
import json
import subprocess
import tempfile
import time
import uuid
from pathlib import Path

def main():
    p = argparse.ArgumentParser(description="Sign a Job Mod license without putting the private key in the repository.")
    p.add_argument("--private-key", required=True, help="Path to the issuer's Ed25519 private PEM file")
    p.add_argument("--installation-id", required=True, help="Value from config/job_mod/installation.id")
    p.add_argument("--owner", required=True)
    p.add_argument("--days", type=int, default=365)
    p.add_argument("--output", default="license.json")
    args = p.parse_args()
    if not 1 <= args.days <= 3650:
        raise SystemExit("--days must be between 1 and 3650")
    try:
        install_id = str(uuid.UUID(args.installation_id))
    except ValueError:
        raise SystemExit("--installation-id must be a UUID")

    now = int(time.time())
    payload = json.dumps({
        "license_id": str(uuid.uuid4()),
        "owner": args.owner,
        "installation_id": install_id,
        "issued_at_epoch": now,
        "expires_at_epoch": now + args.days * 86400,
    }, separators=(",", ":"), sort_keys=True).encode("utf-8")

    with tempfile.TemporaryDirectory(prefix="jobmod-license-") as tmp:
        payload_file = Path(tmp) / "payload.json"
        signature_file = Path(tmp) / "signature.bin"
        payload_file.write_bytes(payload)
        subprocess.run([
            "openssl", "pkeyutl", "-sign", "-inkey", args.private_key,
            "-rawin", "-in", str(payload_file), "-out", str(signature_file)
        ], check=True)
        envelope = {
            "payload": base64.b64encode(payload).decode("ascii"),
            "signature": base64.b64encode(signature_file.read_bytes()).decode("ascii"),
        }

    Path(args.output).write_text(json.dumps(envelope, indent=2) + "\n", encoding="utf-8")
    print(f"License written to {args.output}")
    print("Keep the private key offline. Send only license.json to the licensed server.")

if __name__ == "__main__":
    main()
