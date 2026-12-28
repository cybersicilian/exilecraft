"""Local signing for the distribution JAR. Only the verification key travels with players."""
import base64
from hashlib import sha256
from io import BytesIO
import json
import os
from pathlib import Path
from zipfile import ZipFile
from cryptography.hazmat.primitives.asymmetric.ed25519 import Ed25519PrivateKey
from cryptography.hazmat.primitives.serialization import Encoding, PublicFormat


def key(home):
    path=home/"launcher-signing.key"
    if path.stat().st_mode & 0o077:
        raise PermissionError("Keep the signing key private")
    return Ed25519PrivateKey.from_private_bytes(path.read_bytes())


def public(signer):
    return base64.b64encode(signer.public_key().public_bytes(Encoding.DER,PublicFormat.SubjectPublicKeyInfo)).decode()


def metadata(home, archive, jar):
    signer=key(home)
    with ZipFile(BytesIO(jar)) as z:
        if z.read("update.pub").decode().strip()!=public(signer):
            raise ValueError("Launcher verification key mismatch")
        build=json.loads(z.read("changes.json"))["build"]
    if type(build)!=int or not 0<build<2**31:
        raise ValueError("Invalid build number")
    payload=f"Exilecraft/1 {build} {sha256(jar).hexdigest()} {sha256(archive).hexdigest()}"
    return payload+" "+base64.b64encode(signer.sign(payload.encode("ascii"))).decode()


if __name__=="__main__":
    import sys
    os.umask(0o077)
    home=Path(sys.argv[1]).resolve().parent
    with (home/"launcher-signing.key").open("xb") as f:
        f.write(Ed25519PrivateKey.generate().private_bytes_raw())
    print(public(key(home)))
