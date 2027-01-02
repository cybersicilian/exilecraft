"""Turn the existing full .mrpack into a client-only content-addressed release."""
from concurrent.futures import ThreadPoolExecutor
from threading import local
from dataclasses import dataclass
from hashlib import sha256
from itertools import islice
from pathlib import Path
import sys
import json
import re
import struct
from urllib.parse import urlsplit
from zipfile import ZipFile

from pack_version import NIGHTLY_9, release_version, require_chemistry
import requests
from requests.adapters import HTTPAdapter
from urllib3.util.retry import Retry

CHANNELS = ("stable","beta","nightly")
HASH = re.compile("[0-9a-f]{64}")
SMALL = 65536
MAX = 95*1024*1024
ROOTS = {"mods","config","defaultconfigs","resourcepacks","shaderpacks",
         "moonlight-global-datapacks","dynamic-resource-pack-cache"}


def batched(items, n):
    iterator = iter(items)
    while batch := tuple(islice(iterator, n)):
        yield batch


def encode(value):
    return json.dumps(value, sort_keys=True, separators=(",",":")).encode()


def valid(path):
    parts = path.split("/")
    return path == "observable_announce" or (len(parts)>1 and parts[0] in ROOTS and
        all(p and not p.endswith((".", " ")) and ":" not in p and "\\" not in p for p in parts))


@dataclass
class Bundle:
    body: bytes
    objects: dict

    @property
    def digest(self):
        return sha256(self.body).hexdigest()


def bundle(z, label):
    index = json.loads(z.read("modrinth.index.json"))
    if (index["name"],index["game"],index["formatVersion"]) != ("Exilecraft","minecraft",1):
        raise ValueError("Expected a full Exilecraft export")
    if index["dependencies"] != {"minecraft":"1.21.1","neoforge":"21.1.267"}:
        raise ValueError("Unsupported loader or Minecraft version")
    version = release_version(index, z)
    if not re.fullmatch(r"[^\x00-\x1f]{1,80}", label):
        raise ValueError("Invalid release name")
    objects, layers, upstream = {}, {}, {}
    for item in index["files"]:
        if item.get("env",{}).get("client","required") != "required":
            continue
        path = item["path"]
        urls = [u for u in item["downloads"] if urlsplit(u).netloc == "cdn.modrinth.com" and u.startswith("https://")]
        if not valid(path) or path in upstream or not urls or not re.fullmatch("[a-f0-9]{128}",item["hashes"]["sha512"]):
            raise ValueError(f"Invalid client dependency {path}")
        upstream[path] = dict(path=path,fileSize=item["fileSize"],hashes=item["hashes"],downloads=urls)
    for prefix in ("overrides/","client-overrides/"):
        seen = set()
        for info in z.infolist():
            if info.is_dir() or not info.filename.startswith(prefix):
                continue
            path = info.filename[len(prefix):]
            if (path in seen or not valid(path) or info.file_size > MAX or
                    (path=="observable_announce" and info.file_size) or path.endswith(("exile_writer.jar","exile_lens.jar"))):
                raise ValueError(f"Unsafe, host-only or oversized entry {path}")
            seen.add(path)
            layers[path] = info
            upstream.pop(path,None)
    if "mods/exile_core.jar" not in layers:
        raise ValueError("Missing Exile Core")
    # A combined Nightly can reuse a previous archive without running export.sh.
    if version == NIGHTLY_9:
        root = Path(__file__).resolve().parents[2]
        tools = str(root / "pack/tools")
        if tools not in sys.path:
            sys.path.insert(0, tools)
        from verify_sprites import tool_resources, verify
        verify(z, tool_resources(root, version))
    records = []
    for path,info in sorted(layers.items()):
        digest = sha256(z.read(info)).hexdigest()
        objects[digest] = info
        records.append([path,digest,info.file_size])
    body = encode(dict(schema=1,versionId=version,release=label,dependencies=index["dependencies"],
                       files=[upstream[p] for p in sorted(upstream)],overrides=records))
    if len(body) > 16<<20:
        raise ValueError("Manifest too large")
    return Bundle(body, objects)


def release_items(history, version, digest):
    """Only notes explicitly written for this pack. A pinned manifest outranks a version."""
    entries=[e for e in history["entries"] if e.get("versionId")==version]
    exact=[e for e in entries if e.get("manifest")==digest]
    matches=exact or [e for e in entries if not e.get("manifest") and not e.get("archive")]
    if len(matches)>1:
        raise ValueError(f"Ambiguous release notes for {version}")
    return matches[0]["items"] if matches else []


class Publisher:
    public_notes=()
    build_tag=None

    def __init__(self, endpoint, token, ca=True):
        self.endpoint = endpoint + "/v1/"
        self.session = requests.Session()
        self.session.trust_env = False
        self.session.headers["Authorization"] = "Bearer " + token
        self.session.verify = ca
        retry = Retry(total=3,backoff_factor=0.4,status_forcelist=[429,502,503,504],
                      allowed_methods=["GET","POST","PUT"])
        self.session.mount("https://",HTTPAdapter(max_retries=retry))

    def call(self, verb, key, body=None, absent=False, headers=None):
        result = self.session.request(verb, self.endpoint + key, data=body, headers=headers, timeout=(180 if body and len(body)>SMALL else 15,180), allow_redirects=False)
        if absent and result.status_code == 404:
            return None
        if result.status_code==422 and key.startswith("channels/"):
            raise ValueError("Add player-facing gameplay notes in changes.json or with --note before publishing")
        if result.status_code not in (200,204):
            raise RuntimeError(f"{verb} {key} HTTP {result.status_code}")
        return result.content

    def pointer(self, channel):
        if channel not in CHANNELS:
            raise ValueError("Unknown channel")
        raw = self.call("GET","channels/"+channel,absent=True)
        return json.loads(raw) if raw else {"manifest":None,"previous":None}

    def stage_host(self, archive):
        # Read the same open archive as the player publisher, never a second path.
        from pathlib import Path
        if Path(__file__).with_name("server_release.py").is_file():
            from server_release import plan
        else:
            from importlib.util import spec_from_file_location, module_from_spec
            spec=spec_from_file_location("server_release",Path(__file__).resolve().parents[2]/"server/release.py")
            module=module_from_spec(spec)
            spec.loader.exec_module(module)
            plan=module.plan
        plan(archive)
        source=archive.fp
        source.seek(0)
        checksum=sha256()
        size=0
        parts=[]

        def send(block):
            key=sha256(block).hexdigest()
            client=Publisher(self.endpoint.removesuffix("/v1/"),
                             self.session.headers["Authorization"].removeprefix("Bearer "),self.session.verify)
            with client.session:
                if client.call("HEAD","host-parts/"+key,absent=True) is None:
                    client.call("PUT","host-parts/"+key,block)
            return key

        with ThreadPoolExecutor(max_workers=3) as pool:
            for group in batched(iter(lambda:source.read(16<<20),b""),3):
                if len(parts)+len(group)>32:
                    raise ValueError("Nightly server archive exceeds 512 MiB")
                for block in group:
                    checksum.update(block)
                    size+=len(block)
                parts.extend(pool.map(send,group))
                print("Staged",size,"server archive bytes",flush=True)
        return dict(sha256=checksum.hexdigest(),size=size,parts=parts)

    def switch(self, channel, digest, expected, host=None, expected_host=None):
        if channel not in CHANNELS or not HASH.fullmatch(digest):
            raise ValueError("Invalid channel or digest")
        raw = self.call("GET","manifests/"+digest)
        if sha256(raw).hexdigest() != digest:
            raise ValueError("Bad manifest readback")
        change=dict(manifest=digest,expected=expected)
        # Derive from the target on every switch, including promotion and rollback.
        target=json.loads(raw)
        version=target.get("versionId")
        if version is not None:
            require_chemistry(version, manifest=digest, checksum=host.get("sha256") if host else None)
        change["publicNotes"]=list(self.public_notes)
        if self.build_tag:
            change["buildTag"]=self.build_tag
        if (len(change["publicNotes"])>20 or len(encode(change["publicNotes"]))>4500 or
                any(not isinstance(item,str) or not item.strip() or len(item)>1000
                    for item in change["publicNotes"])):
            raise ValueError("Expected short, nonempty public changelog items")
        if version is not None:
            change["versionId"] = version
        if host:
            change.update(host=host,expectedHost=expected_host)
        self.call("PUT","channels/"+channel,encode(change))
        actual=self.pointer(channel)
        if actual["manifest"]!=digest or actual.get("host")!=host:
            raise RuntimeError("Channel changed during publication")

    def rollback(self, channel):
        current = self.pointer(channel)
        if not current["previous"]:
            raise ValueError("No previous release")
        if current.get("host") and not current.get("previousHost"):
            raise ValueError("Cannot roll back to a client-only Nightly")
        self.switch(channel,current["previous"],current["manifest"],current.get("previousHost"),
                    current.get("host",{}).get("sha256"))
        return current["previous"]

    def publish(self, z, build, channel, paired=False):
        version = json.loads(z.read("modrinth.index.json"))["versionId"]
        if json.loads(build.body)["versionId"] != version:
            raise ValueError("Mismatched publication version")
        require_chemistry(version, archive=z, manifest=build.digest)
        old = self.pointer(channel)
        if paired and channel!="nightly":
            raise ValueError("Only Nightly supplies the dedicated server")
        host=self.stage_host(z) if paired else None
        workers = local()

        def transfer(group):
            if not hasattr(workers,"client"):
                workers.client=Publisher(self.endpoint.removesuffix("/v1/"),
                    self.session.headers["Authorization"].removeprefix("Bearer "),self.session.verify)
            client=workers.client
            count = total = 0
            missing = json.loads(client.call("POST","missing",encode(group)))
            frames = bytearray()
            for h in missing:
                if h not in group:
                    raise ValueError("Unexpected missing key")
                contents = z.read(build.objects[h])
                if sha256(contents).hexdigest()!=h:
                    raise ValueError("Pack changed")
                count += 1
                total += len(contents)
                if len(contents) <= SMALL:
                    frames.extend(h.encode()+struct.pack(">I",len(contents))+contents)
                else:
                    client.call("PUT","files/"+h,contents)
            if frames:
                client.call("POST","upload",bytes(frames))
            if missing and json.loads(client.call("POST","missing",encode(group))):
                raise RuntimeError("Incomplete upload, channel unchanged")
            return count,total

        # Only immutable objects can transfer in parallel. Commit the channel once all verify.
        groups = sorted(build.objects, key=lambda h: build.objects[h].file_size > SMALL)
        count = total = 0
        with ThreadPoolExecutor(max_workers=10) as pool, ThreadPoolExecutor(max_workers=2) as large:
            jobs=[]
            for group in batched(groups,32):
                target=large if any(build.objects[h].file_size>SMALL for h in group) else pool
                jobs.append(target.submit(transfer,group))
            for index,job in enumerate(jobs,1):
                n,size=job.result()
                count += n
                total += size
                if index % 50 == 0:
                    print("Verified",index*32,"objects of",len(build.objects),flush=True)
        self.call("PUT","manifests/"+build.digest,build.body)
        self.switch(channel,build.digest,old["manifest"],host,old.get("host",{}).get("sha256"))
        if host:
            print("Verified server Nightly",host["sha256"],flush=True)
        return {"versionId":json.loads(build.body)["versionId"],"manifest":build.digest,"channel":channel,"new_objects":count,"payload_bytes":total}
