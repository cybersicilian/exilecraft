"""Publish native wrappers only for the currently signed launcher."""
from hashlib import sha256
from io import BytesIO
import json
import struct
from zipfile import ZipFile

import requests
from signing import metadata

PLAYTEST = "Exilecraft-Windows-Playtest.exe"
FILES = ("Exilecraft-Mac-Apple-Silicon.zip", "Exilecraft-Mac-Intel.zip", "Exilecraft-Windows.exe")


def has_manifest(raw, pe):
    # The Go HTTPS client can push resources beyond the old fixed search window.
    count=struct.unpack_from("<H",raw,pe+6)[0]
    table=pe+24+struct.unpack_from("<H",raw,pe+20)[0]
    if count>96 or table+40*count>len(raw):
        return False
    for section in range(table,table+count*40,40):
        if raw[section:section+8]==b".rsrc\0\0\0":
            length,start=struct.unpack_from("<II",raw,section+16)
            return start+length<=len(raw) and b'level="asInvoker"' in raw[start:start+length]
    return False


def validate(name, raw, jar):
    if name not in (*FILES, PLAYTEST) or not 0<len(raw)<=95*1024*1024:
        raise ValueError("Invalid native file")
    windows=name.endswith(".exe")
    root="Exilecraft.app/Contents/"
    prefix="" if windows else root+"Resources/"
    required={prefix+"Exilecraft.jar"}
    if windows:
        pe=struct.unpack_from("<I",raw,60)[0]
        if (raw[:2]!=b"MZ" or raw[pe:pe+6]!=b"PE\0\0\x64\x86" or
                struct.unpack_from("<H",raw,pe+24+68)[0]!=2 or not has_manifest(raw,pe)):
            raise ValueError("Expected an x64 Windows GUI program")
        required.add("hashes.json")
        if name == PLAYTEST:
            required.add("trial.json")
    else:
        required.update(root+s for s in ("MacOS/Exilecraft", "Info.plist", "Resources/Exilecraft.icns",
                                         "_CodeSignature/CodeResources"))
    with ZipFile(BytesIO(raw)) as z:
        if windows and z.comment != (b"Exilecraft Windows playtest v2" if name == PLAYTEST else b""):
            raise ValueError("Wrong Windows launcher edition")
        files={e.filename for e in z.infolist() if not e.is_dir()}
        if (len(z.infolist())!=len(set(z.namelist())) or z.read(prefix+"Exilecraft.jar")!=jar or
                {n for n in files if not n.startswith(prefix+"runtime/")}!=required or
                any(".." in n.split("/") or "\\" in n or n.endswith((".key",".pem",".mrpack")) for n in files)):
            raise ValueError("Unexpected package contents or outdated launcher")
        if windows:
            hashes=json.loads(z.read("hashes.json"))
            if (files-{"hashes.json"}!=hashes.keys() or
                any(sha256(z.read(path)).hexdigest()!=digest for path,digest in hashes.items()) or
                not {"runtime/bin/java.exe","runtime/bin/javaw.exe"}<=files):
                raise ValueError("Invalid embedded runtime")
        else:
            arch=0x1000007 if "Intel" in name else 0x100000C
            for path in (root+"MacOS/Exilecraft",prefix+"runtime/Contents/Home/bin/java"):
                if not z.getinfo(path).external_attr>>16 & 0o111 or struct.unpack_from("<I",z.read(path),4)[0]!=arch:
                    raise ValueError("Wrong Mac architecture or permissions")
            if z.testzip():
                raise ValueError("Corrupt app")


def publish_art(pub,endpoint,home,file):
    archive=file.read_bytes()
    with ZipFile(BytesIO(archive)) as z:
        jar=z.read("Exilecraft/Exilecraft.jar")
    from publish import Publisher
    reader=Publisher(endpoint,(home/"launcher-read.key").read_text().strip())
    if reader.call("GET","updates/latest").decode()!=metadata(home,archive,jar):
        raise ValueError("Use the currently signed player ZIP for the download page")
    with ZipFile(BytesIO(jar)) as z:
        for name in ("exilecraft_title.jpg","exilecraft_logo.png","favicon.ico","apple-touch-icon.png"):
            raw=z.read(name)
            pub.call("PUT","native/"+name,raw,headers={"X-Content-SHA256":sha256(raw).hexdigest()})
            print("Published",name)


def publish_desktop(pub, endpoint, home, folder, playtest=False):
    base=endpoint+"/get/"+(home/"launcher-link.key").read_text().strip()
    with requests.Session() as anon:
        anon.trust_env=False
        def read(path):
            result=anon.get(base+"/"+path,timeout=180,allow_redirects=False)
            if result.status_code!=200 or "no-store" not in result.headers.get("Cache-Control",""):
                raise RuntimeError("Download unavailable")
            return result.content
        archive=read("Exilecraft-Player.zip")
        with ZipFile(BytesIO(archive)) as z:
            jar=z.read("Exilecraft/Exilecraft.jar")
        with ZipFile(BytesIO(jar)) as z:
            if json.loads(z.read("launcher-access.json"))!=json.loads((home/"launcher-access.json").read_text()):
                raise ValueError("Wrong launcher service")
        signed=metadata(home,archive,jar)
        from publish import Publisher
        reader=Publisher(endpoint,(home/"launcher-read.key").read_text().strip())
        if reader.call("GET","updates/latest").decode()!=signed:
            raise ValueError("Launcher signature mismatch")
        builds={}
        if playtest:
            with ZipFile(BytesIO(jar)) as z:
                if b"EXILECRAFT_OBSERVER" not in z.read("exile/PlayReports.class"):
                    raise ValueError("Signed launcher lacks playtest support")
        for name in ((PLAYTEST,) if playtest else FILES):
            raw=(folder/name).read_bytes()
            validate(name,raw,jar)
            if playtest:
                with ZipFile(BytesIO(raw)) as wrapper:
                    if json.loads(wrapper.read("trial.json")) != dict(endpoint=endpoint,token=(home/"trial-write.key").read_text().strip()):
                        raise ValueError("Wrong startup receiver or trial key")
            builds[name]=raw
        page=read("")
        for name,raw in builds.items():
            if name != PLAYTEST and name.encode() not in page:
                raise RuntimeError("Download page missing native build")
            digest=sha256(raw).hexdigest()
            pub.call("PUT","native/"+name,raw,headers={"X-Content-SHA256":digest})
            if read(name)!=raw:
                raise RuntimeError("Download verification failed")
            print("Verified",name,digest,flush=True)
        print(base+"/" + (PLAYTEST if playtest else ""))
