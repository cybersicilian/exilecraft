"""Operator entry point. Every live command checks Ian's pinned personal account first."""
import argparse
import base64
from hashlib import sha256
from io import BytesIO
from pathlib import Path
import json
import os
import re
import secrets
import shutil
import subprocess
import sys
import tempfile
import time
from uuid import UUID
from zipfile import ZipFile

import requests
from publish import bundle, Publisher, CHANNELS, encode, release_items

ROOT = Path(__file__).resolve().parent
NAME = "exilecraft-friends"
BUCKET = NAME+"-builds"
DATABASE = NAME+"-access"
API = "https://api.cloudflare.com/client/v4"


def check_owner(pin, user, account, memberships=()):
    email = pin["email"].lower()
    account_id = pin["account_id"]
    if not re.fullmatch(r"[a-z0-9.]+@gmail\.com",email) or not re.fullmatch("[a-f0-9]{32}",account_id):
        raise ValueError("Expected Ian's pinned personal Gmail address and account ID")
    names = {email+"'s account",email,"ian caltabiano's account","ian caltabiano"}
    # Cloudflare OAuth /user may omit verified. Require a separate accepted membership then.
    accepted=any(m.get("status")=="accepted" and m["account"].get("id")==account_id
                 and m["account"].get("name")==account.get("name") for m in memberships)
    confirmed=user.get("verified") is True or (
        "verified" not in user and user.get("suspended") is False and accepted)
    if (user.get("email","").lower()!=email or not confirmed or user.get("suspended")
            or account.get("id")!=account_id or account.get("name","").lower() not in names):
        raise PermissionError("Cloudflare identity, personal account name or account ID mismatch")
    if pin["mode"] in ("locked","launcher") and pin["client"] is None:
        return
    if (pin["mode"] not in ("minecraft","microsoft") or not isinstance(pin["client"],str)
            or str(UUID(pin["client"]))!=pin["client"]):
        raise ValueError("Invalid Microsoft registration or access mode")


def private(bucket,managed,custom):
    if (bucket.get("name")!=BUCKET or bucket.get("storage_class",bucket.get("storageClass"))!="Standard"
            or managed.get("enabled") is not False or custom.get("domains")!=[]):
        raise PermissionError("Expected a private Standard bucket with no public or custom domains")


def api_call(session, path, body=None, absent=False):
    res=session.request("GET" if body is None else "POST", API+path, json=body,
                        timeout=30,allow_redirects=False)
    if absent and res.status_code==404:
        return None
    if res.status_code not in (200,201) or not res.json().get("success"):
        raise RuntimeError(f"Cloudflare request failed for {path} (HTTP {res.status_code})")
    return res.json()["result"]


def wrangler(args, account, cwd, capture=False):
    binary = ROOT/"node_modules/.bin/wrangler"
    cmd = str(binary) if binary.is_file() else shutil.which("wrangler")
    if not cmd:
        raise RuntimeError("Install the pinned Wrangler package in delivery/")
    env={k:v for k,v in os.environ.items() if not k.startswith(("CF_","CLOUDFLARE_","WRANGLER_"))}
    env.update(CLOUDFLARE_ACCOUNT_ID=account,WRANGLER_SEND_METRICS="false",CLOUDFLARE_LOAD_DEV_VARS_FROM_DOT_ENV="false")
    if os.environ.get("CLOUDFLARE_API_TOKEN"):
        env["CLOUDFLARE_API_TOKEN"]=os.environ["CLOUDFLARE_API_TOKEN"]
    result=subprocess.run([cmd,*args],env=env,cwd=cwd,check=True,stdout=subprocess.PIPE if capture else None)
    if capture:
        return json.loads(result.stdout)


def verify(pin):
    account=pin["account_id"]
    if not re.fullmatch("[a-f0-9]{32}",account):
        raise ValueError("Missing personal Cloudflare account ID")
    with tempfile.TemporaryDirectory() as tmp:
        identity=wrangler(["whoami","--json"],account,tmp,True)
        email=pin["email"].lower()
        if not identity.get("loggedIn") or (identity.get("email") or "").lower()!=email or not email.endswith("@gmail.com"):
            raise PermissionError("Wrong login. Use Ian's personal Gmail identity only.")
        match=next((a for a in identity["accounts"] if a["id"]==account),None)
        if not match:
            raise PermissionError("Pinned personal account is not available")
        check_owner(pin,{"email":email,"verified":True},match)
        auth=wrangler(["auth","token","--json"],account,tmp,True)
    session=requests.Session()
    session.trust_env=False
    session.headers["Authorization"]="Bearer "+auth["token"]
    prefix="/accounts/"+account
    user=api_call(session,"/user")
    memberships=api_call(session,"/memberships") if "verified" not in user else ()
    check_owner(pin,user,api_call(session,prefix),memberships)
    if pin.get("public_host"):
        host,zone=site(pin)
        active=api_call(session,"/zones/"+zone)
        if (active["account"]["id"]!=account or active["status"]!="active" or
                host!="mc."+active["name"]):
            raise PermissionError("Public hostname outside the pinned personal zone")
        routes=api_call(session,f"/zones/{zone}/workers/routes")
        if any(r.get("script")!=NAME and r["pattern"]==host+"/*" for r in routes):
            raise PermissionError("Existing route belongs to another service")
    return lambda path,*a,**kw: api_call(session,prefix+path,*a,**kw)


def site(pin):
    host=pin.get("public_host")
    zone=pin.get("zone_id","")
    if host!="mc.iancaltabiano.com" or not re.fullmatch("[0-9a-f]{32}",zone):
        raise ValueError("Expected the personal Minecraft hostname and explicit zone ID")
    return host,zone


def ensure_private(api,create=False):
    base="/r2/buckets/"+BUCKET
    bucket=api(base,absent=True)
    if bucket is None and create:
        api("/r2/buckets",{"name":BUCKET,"storageClass":"Standard"})
        bucket=api(base)
    if not bucket:
        raise RuntimeError("Missing bucket")
    private(bucket,api(base+"/domains/managed"),api(base+"/domains/custom"))


def config(pin, database):
    # Browser functions served via toString() must not reference Wrangler’s Worker-only __name helper.
    result=dict(name=NAME,main="worker.mjs",account_id=pin["account_id"],compatibility_date="2025-09-01",
                keep_names=False,
                workers_dev=True,preview_urls=False,observability={"enabled":False},
                vars=dict(OWNER_ID=pin["account_id"],MS_CLIENT_ID=pin["client"] or "",IDENTITY_MODE=pin["mode"]),
                d1_databases=[dict(binding="DB",database_name=DATABASE,database_id=database)],
                r2_buckets=[dict(binding="PACK",bucket_name=BUCKET)])
    if pin.get("website_sign_in") is True:
        if pin["mode"]!="launcher" or not pin.get("public_host") or pin.get("server_channel")!="nightly":
            raise ValueError("Website sign-in requires the paired public Nightly host")
        result["vars"]["WEBSITE_ENABLED"]="1"
    if pin.get("public_host"):
        host,zone=site(pin)
        result["routes"]=[dict(pattern=host+"/*",zone_id=zone)]
        result["vars"]["PUBLIC_HOST"]=host
    return result


def launcher_access(keys):
    # A copyable, read-only capability. Never distribute the operator secret file.
    path=keys.with_name("launcher-read.key")
    if not path.exists():
        with path.open("x") as f:
            f.write(secrets.token_urlsafe(48))
    token=path.read_text().strip()
    if not re.fullmatch("[a-zA-Z0-9_-]{64}",token) or token in json.loads(keys.read_text()).values():
        raise ValueError("Invalid launcher read key")
    return token


def server_access(keys,filename="server-read.key"):
    path=keys.with_name(filename)
    if not path.exists():
        with path.open("x") as stream:
            stream.write(secrets.token_urlsafe(48))
    value=path.read_text().strip()
    if (path.stat().st_mode & 0o077 or not re.fullmatch("[a-zA-Z0-9_-]{64}",value)
            or value in json.loads(keys.read_text()).values() or value==launcher_access(keys)):
        raise ValueError("Expected a separate private server key")
    return value


def download_id(home):
    path=home/"launcher-link.key"
    if not path.exists():
        with path.open("x") as f:
            f.write(secrets.token_urlsafe(24))
    value=path.read_text().strip()
    if not re.fullmatch("[a-zA-Z0-9_-]{32}",value):
        raise ValueError("Invalid launcher link")
    return value


def launcher_notes(changes):
    version=changes["version"]
    entry=next((item for item in changes["entries"] if item["name"]=="Launcher "+version),None)
    if not entry or not entry.get("items"):
        raise ValueError("Add release notes for Launcher "+version+" to changes.json")
    payload=dict(version=version,build=changes["build"],items=entry["items"])
    return base64.b64encode(encode(payload)).decode("ascii")


def share(pub,endpoint,home,file,*,public=False,source=None):
    if not 0<file.stat().st_size<=8<<20:
        raise ValueError("Expected a small player ZIP")
    raw=file.read_bytes()
    names={"Exilecraft/Exilecraft."+ext for ext in ("command","bat","jar")}
    with ZipFile(BytesIO(raw)) as player:
        if len(player.namelist())!=3 or set(player.namelist())!=names or player.testzip():
            raise ValueError("Expected the player JAR and two start scripts only")
        binary=player.read("Exilecraft/Exilecraft.jar")
        with ZipFile(BytesIO(binary)) as jar:
            access=json.loads(jar.read("launcher-access.json"))
            changes=json.loads(jar.read("changes.json"))
            notes=launcher_notes(changes)
    if (access!=json.loads((home/"launcher-access.json").read_text()) or
            access.get("endpoint")!=endpoint or access.get("mode")!="launcher" or
            access.get("read")!=(home/"launcher-read.key").read_text().strip()):
        raise ValueError("Wrong player build for this service")
    link=endpoint+"/get/"+(home/"launcher-link.key").read_text().strip()+"/Exilecraft-Player.zip"
    checksum=sha256(raw).hexdigest()
    from signing import metadata
    signed=metadata(home,raw,binary)
    if public:
        from build_tags import ensure_tag
        payload=json.loads(base64.b64decode(notes))
        payload["tag"]=ensure_tag(payload["version"],checksum,payload["items"],
                                  build=payload["build"],source=source)
        notes=base64.b64encode(encode(payload)).decode("ascii")
    pub.call("PUT","launcher/"+checksum,raw,headers={"X-Launcher-Update":signed,"X-Release-Notes":notes})
    with requests.Session() as anon:
        anon.trust_env=False
        result=anon.get(link,timeout=60,allow_redirects=False)
        if result.status_code!=200 or result.content!=raw:
            raise RuntimeError("Anonymous download verification failed")
    print("Verified player ZIP",checksum)
    print(link)


def deploy(pin,api,keys):
    ensure_private(api,True)
    data=api("/d1/database?name="+DATABASE)
    db=next((d for d in data if d["name"]==DATABASE),None)
    if not db:
        db=api("/d1/database",{"name":DATABASE})
    uuid=str(UUID(db["uuid"]))
    for command in (ROOT/"schema.sql").read_text().split(";"):
        if command.strip():
            result=api("/d1/database/"+uuid+"/query",{"sql":command})
            if not all(row["success"] for row in result):
                raise RuntimeError("Schema setup failed")
    if not keys.exists():
        if api("/workers/scripts/"+NAME+"/settings",absent=True) is not None:
            raise RuntimeError("Existing Worker. Supply its original private operator key file.")
        with keys.open("x") as f:
            json.dump({name:secrets.token_urlsafe(48) for name in ("PUBLISH_TOKEN","ADMIN_TOKEN")},f)
    if keys.stat().st_mode & 0o077:
        raise PermissionError("The operator secret file must be private")
    with tempfile.TemporaryDirectory() as tmp:
        folder=Path(tmp)
        for file in ("worker.mjs","account.mjs","account_ui.mjs","startup.mjs","friends.mjs","host.mjs","downloads.mjs","releases.mjs","release_archive.mjs","page.mjs","world.mjs","economy.mjs","finance.mjs","finance_history.mjs","desk_art.mjs","desk_view.mjs","finance_reports.mjs","finance_style.mjs","trade_routes.mjs","almanac.mjs","atlas.mjs","map_menu.mjs","map_tools.mjs","map_plan.mjs","map_routing.mjs","map_photos.mjs","map_assets.mjs","map_trade.mjs","atlas_style.mjs","map_players.mjs","territory.mjs","map_history.mjs"):
            shutil.copy(ROOT/file,folder/file)
        # The local Worker and the live simulation viewer share one replay engine.
        shared = "../../libs/exile-sim/view/js/"
        for asset in ("observatory.mjs", "observatory-engine.mjs"):
            shutil.copy(ROOT/shared/asset,folder/("sim-"+asset))
        (folder/"observatory.mjs").write_text((ROOT/"observatory.mjs").read_text().replace(shared,"./sim-"))
        (folder/"wrangler.json").write_bytes(encode(config(pin,uuid)))
        bundle=keys.resolve()
        if pin["mode"]=="launcher":
            bundle=folder/"bindings.json"
            bindings=json.loads(keys.read_text()) | {"LAUNCHER_READ":launcher_access(keys),
                "DOWNLOAD_ID":download_id(keys.parent)}
            if pin.get("server_channel")=="nightly":
                bindings["SERVER_READ"]=server_access(keys)
                if pin.get("public_host"):
                    bindings["WORLD_WRITE"]=server_access(keys,"world-write.key")
                    if bindings["SERVER_READ"]==bindings["WORLD_WRITE"]:
                        raise ValueError("Use a distinct world publisher key")
                    if pin.get("website_sign_in") is True:
                        issuer=server_access(keys,"website-issuer.key")
                        if issuer in bindings.values():
                            raise ValueError("Use a dedicated Minecraft website issuer key")
                        bindings["WEBSITE_ISSUER"]=issuer
            trial=server_access(keys,"trial-write.key")
            if trial in bindings.values():
                raise ValueError("Use a dedicated playtest write key")
            bindings["TRIAL_WRITE"]=trial
            bundle.write_bytes(encode(bindings))
        wrangler(["deploy","--config","wrangler.json","--secrets-file",str(bundle)],pin["account_id"],folder)


def commands():
    parser=argparse.ArgumentParser(description=__doc__)
    parser.add_argument("--owner",required=True,type=Path,help="Private path to the personal owner.json")
    sub=parser.add_subparsers(dest="verb",required=True)
    for name in ("check","deploy","list"):
        sub.add_parser(name)
    sub.add_parser("trials",help="Private Windows startup reports").add_argument("session",nargs="?")
    sub.add_parser("art").add_argument("file",type=Path)
    native = sub.add_parser("native")
    native.add_argument("folder",type=Path)
    native.add_argument("--playtest", action="store_true", help="Publish only the invitation-only Windows playtest")
    def tag_option(action):
        action.add_argument("--push-tag-from",metavar="COMMIT",help="Push a public build tag from an exact commit SHA")
    share_cmd=sub.add_parser("share")
    share_cmd.add_argument("file",type=Path)
    tag_option(share_cmd)
    for name in ("publish","rollback"):
        action=sub.add_parser(name)
        action.add_argument("channel",choices=CHANNELS)
        if name=="publish":
            action.add_argument("file",type=Path)
            action.add_argument("label")
            tag_option(action)
            action.add_argument("--note",action="append",default=[],help="Public changelog item, repeatable")
    for name in ("add-java","add-microsoft","revoke-java","revoke-microsoft"):
        sub.add_parser(name).add_argument("value")
    return parser.parse_args()


def main():
    os.umask(0o077)
    args=commands()
    home=args.owner.resolve().parent
    repo = ROOT.parent.parent
    if ROOT in (home,*home.parents) or ((repo/".git").exists() and repo in (home,*home.parents)):
        raise ValueError("Keep operator state outside the repository")
    pin=json.loads(args.owner.read_text())
    api=verify(pin)
    print("Verified personal Cloudflare account",pin["account_id"])
    subdomain=api("/workers/subdomain")["subdomain"]
    if not re.fullmatch("[a-z0-9-]+",subdomain):
        raise ValueError("Invalid workers.dev hostname")
    endpoint=f"https://{NAME}.{subdomain}.workers.dev"
    if args.verb=="check":
        return
    keys=home/"operator-secrets.json"
    if args.verb=="deploy":
        deploy(pin,api,keys)
    ensure_private(api)
    secrets_=json.loads(keys.read_text())
    pub=Publisher(endpoint,secrets_["PUBLISH_TOKEN"])
    # Newly enabled workers.dev routes can briefly return a 404 during propagation.
    for attempt in range(7):
        result=pub.call("GET","identity",absent=args.verb=="deploy")
        if result is not None:
            break
        if attempt==6:
            raise RuntimeError("Worker route not ready. Recheck before publishing.")
        time.sleep(5)
    if json.loads(result)["account"]!=pin["account_id"]:
        raise PermissionError("Worker account mismatch")
    if args.verb=="deploy":
        if pin["mode"]=="locked":
            print("Private publisher ready. Player access locked pending registration.")
            return
        if pin["mode"]=="launcher":
            first=pin.get("channel","stable")
            token=launcher_access(keys)
            reader=Publisher(endpoint,token)
            if not reader.pointer(first)["manifest"]:
                raise RuntimeError("Publish the initial channel before packaging the launcher")
            (home/"launcher-access.json").write_bytes(encode(dict(
                endpoint=endpoint,mode="launcher",channel=first,read=token)))
            print("Launcher read access checked for",first)
            return
        (home/"delivery.json").write_bytes(encode(dict(endpoint=endpoint,client=pin["client"],mode=pin["mode"])))
        return
    if args.verb=="trials":
        if args.session and not re.fullmatch("[0-9a-f]{16}",args.session):
            raise ValueError("Expected the 16-digit trial ID")
        reports=json.loads(pub.call("GET","trials"+("/"+args.session if args.session else "")))
        from datetime import datetime, timezone
        print("Received UTC         Trial             Build         #   Sec Phase       RAM MiB  Peak MiB  Free MiB   Low MiB  Heap MiB Limit MiB  Exit")
        def mib(v):
            return "-" if v<0 else str(round(v/1048576))
        for r in reports:
            stamp=datetime.fromtimestamp(r["received"],timezone.utc).strftime("%Y-%m-%d %H:%M:%S")
            memory=" ".join(f"{mib(r[k]):>9}" for k in ("working","peak","free","minFree","heap","heapMax"))
            code="-" if r["exit"]<0 else hex(r["exit"])
            print(f"{stamp}  {r['session']}  {r['build'][:12]} {r['seq']:3} {r['seconds']:5} {r['state']:<8} {memory}  {code}")
        return
    if args.verb=="art":
        if pin["mode"]!="launcher":
            raise ValueError("Sharing requires launcher mode")
        from desktop import publish_art
        return publish_art(pub,endpoint,home,args.file)
    if args.verb=="native":
        if pin["mode"]!="launcher":
            raise ValueError("Sharing requires launcher mode")
        from desktop import publish_desktop
        return publish_desktop(pub,endpoint,home,args.folder,args.playtest)
    if args.verb=="share":
        if pin["mode"]!="launcher":
            raise ValueError("Sharing requires launcher mode")
        return share(pub,endpoint,home,args.file,public=bool(pin.get("public_host")),source=args.push_tag_from)
    if args.verb=="publish":
        with args.file.open("rb") as archive, ZipFile(archive) as z:
            paired=args.channel=="nightly" and pin.get("server_channel")=="nightly"
            build=bundle(z,args.label)
            # Validate the final client layers even when .7 was assembled from a previous archive (#3726).
            if paired and json.loads(build.body)["versionId"] == "0.1.0-alpha.20261227.7":
                verifier = ROOT.parents[1] / "pack/tools/verify_sprites.py"
                subprocess.run([sys.executable, "-B", verifier, args.file], check=True)
            pub.public_notes=args.note
            history=ROOT.parent/"changes.json"
            if not args.note and history.is_file():
                pub.public_notes=release_items(json.loads(history.read_text()),json.loads(build.body)["versionId"],build.digest)
            if pin.get("public_host"):
                from build_tags import ensure_tag
                from hashlib import file_digest
                archive.seek(0)
                checksum=file_digest(archive,"sha256").hexdigest()
                pub.build_tag=ensure_tag(json.loads(build.body)["versionId"],checksum,pub.public_notes,
                                         manifest=build.digest,source=args.push_tag_from)
            print(pub.publish(z,build,args.channel,paired=paired))
        return
    if args.verb=="rollback":
        print(pub.rollback(args.channel))
        return
    control=Publisher(endpoint,secrets_["ADMIN_TOKEN"])
    if args.verb=="list":
        print(json.loads(control.call("GET","admin/list")))
        return
    op,kind=args.verb.split("-")
    body={"kind":"minecraft" if kind=="java" else "microsoft"}
    body["name" if args.verb=="add-java" else "subject"]=args.value
    print(json.loads(control.call("POST","admin/"+op,encode(body))))


if __name__=="__main__":
    main()
