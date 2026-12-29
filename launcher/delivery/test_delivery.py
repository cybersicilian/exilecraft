"""Run real Worker code against local R2 and the Java launcher with disposable HTTPS trust."""
from contextlib import contextmanager
from pathlib import Path
from tempfile import TemporaryDirectory
from zipfile import ZipFile
import hashlib
import json
import secrets
import subprocess
import sys

from cloud import launcher_notes
from publish import Publisher, bundle, encode, CHANNELS, release_items

ROOT = Path(__file__).resolve().parent


@contextmanager
def worker(path,mode,server="",world="",issuer=""):
    cert, key = path/"cert.pem", path/"key.pem"
    subprocess.run(["openssl","req","-x509","-newkey","rsa:2048","-nodes","-days","1","-subj","/CN=localhost",
                    "-addext","subjectAltName=IP:127.0.0.1,DNS:localhost","-out",cert,"-keyout",key],
                    stderr=subprocess.PIPE,check=True)
    admin,write = secrets.token_urlsafe(32),secrets.token_urlsafe(32)
    client = "00000000-aaaa-aaaa-aaaa-000000000000"
    cfg = path/"local.json"
    read=secrets.token_urlsafe(48)
    cfg.write_bytes(encode(dict(issuer=issuer,world=world,server=server,read=read,cert=str(cert),key=str(key),admin=admin,write=write,client=client,mode=mode)))
    with subprocess.Popen(["node","local.mjs",cfg],cwd=ROOT,stdin=subprocess.PIPE,stdout=subprocess.PIPE,text=True) as p:
        try:
            url = p.stdout.readline().strip()
            assert url.startswith("https://127.0.0.1:"),url
            (path/"delivery.json").write_bytes(encode(dict(endpoint=url,client=client,mode=mode)))
            publisher = Publisher(url,write,str(cert))
            control = Publisher(url,admin,str(cert))
            if mode=="launcher":
                reader=Publisher(url,read,str(cert))
                assert reader.session.get(reader.endpoint+"auth/config").status_code==403
                assert reader.session.get(reader.endpoint+"admin/list").status_code==403
                assert reader.session.put(reader.endpoint+"channels/nightly",data=b"{}").status_code==403
                assert reader.session.post(reader.endpoint+"upload",data=b"x").status_code==404
                assert reader.session.get(reader.endpoint+"channels/nightly",headers={"Authorization":"Bearer "+read[::-1]}).status_code==401
                link=url+"/get/"+"x"*32+"/Exilecraft-Player.zip"
                from requests import Session
                with Session() as anon:
                    anon.verify=str(cert)
                    assert anon.get(link).status_code==404
                    for value in [b"PK-first",b"PK-replacement"]:
                        key="launcher/"+hashlib.sha256(value).hexdigest()
                        assert reader.session.put(reader.endpoint+key,data=value).status_code==404
                        build=1 if value==b"PK-first" else 2
                        digest=key.split("/")[1]
                        meta=f"Exilecraft/1 {build} {digest} {digest} "+("x"*86)+"=="
                        def changes(n):
                            encoded=launcher_notes(dict(build=n,version=f"1.2.{n}",entries=[
                                dict(name=f"Launcher 1.2.{n}",items=[f"Fix {n} <tag> & café"],archive="private-archive")]))
                            import base64
                            payload=json.loads(base64.b64decode(encoded))
                            payload["tag"]=f"launcher-v1.2.{n}-b{n}"
                            return base64.b64encode(encode(payload)).decode("ascii")
                        headers={"X-Launcher-Update":meta}
                        bad=headers|{"X-Release-Notes":changes(build+1)}
                        assert publisher.session.put(publisher.endpoint+key,data=value,headers=bad).status_code==400
                        assert f"Build {build}" not in anon.get(url+"/").text
                        headers["X-Release-Notes"]=changes(build)
                        publisher.call("PUT",key,value,headers=headers)
                        publisher.call("PUT",key,value,headers=headers)
                        visible=anon.get(url+"/download").text
                        assert f'href="https://github.com/cybersicilian/exilecraft/tree/launcher-v1.2.{build}-b{build}"' in visible
                        assert f"Launcher 1.2.{build} · Build {build}" in visible.split("</header>")[1].split("</div>")[0]
                        assert visible.count(f"Fix {build} &lt;tag&gt; &amp; café")==1
                        assert digest not in visible and "private-archive" not in visible
                        assert reader.call("GET","updates/latest").decode()==meta
                        assert reader.call("GET","updates/"+digest)==value
                        assert anon.get(reader.endpoint+"updates/latest").status_code==401
                        assert reader.session.put(reader.endpoint+key, data=value,headers={"X-Launcher-Update":meta}).status_code==404
                        response=anon.get(link)
                        assert response.content==value and response.headers["Content-Type"]=="application/zip"
                        assert "attachment" in response.headers["Content-Disposition"]
                        assert "no-store" in response.headers["Cache-Control"]
                        assert anon.head(link).status_code==200
                    assert publisher.session.put(publisher.endpoint+key,data=value,
                        headers={"X-Launcher-Update":meta.replace("/1 2 ","/1 1 ")}).status_code==409
                    assert anon.post(link).status_code==405
                    assert anon.get(link.replace("x"*32,"z"*32)).status_code==404
                    assert anon.get(link.replace("Player","Operator")).status_code==404
                    assert anon.get(reader.endpoint+"channels/nightly").status_code==401
                    assert publisher.session.put(publisher.endpoint+key,data=b"PK-broken").status_code==400
                    assert anon.get(link).content==value
                    from desktop import FILES
                    base=link.rsplit("/",1)[0]
                    page=anon.get(base)
                    assert page.status_code==200 and "no-store" in page.headers["Cache-Control"]
                    public=anon.get(url+"/")
                    assert public.status_code==200 and "127.0.0.1" in public.text
                    assert "x"*32 not in public.text and read not in public.text
                    assert anon.get(url+"/download").text==public.text
                    icons={"favicon.ico":"image/x-icon","apple-touch-icon.png":"image/png"}
                    for html,prefix in ((public.text,"/download"),(page.text,"/get/"+"x"*32)):
                        for target in ("downloads","requirements","wiki","changelog"):
                            root="" if prefix=="/download" else prefix
                            path=f"{root}/{target}"
                            assert f'href="{path}"' in html and html.count(f'id="{target}"')==1
                            single=anon.get(url+path)
                            assert single.ok and f'href="{path}" aria-current="page"' in single.text
                            for name in icons:
                                tag=f'href="{root}/{name}"'
                                assert tag in html and tag in single.text
                            assert single.text.count("<section ")==1 and f'id="{target}"' in single.text
                            if target=="wiki":
                                for slug in ("guide","controls","section-camp","section-kitchen","section-machines","section-rites","trials"):
                                    field_link=f'href="https://cybersicilian.github.io/exilecraft/field-{slug}.html"'
                                    assert html.count(field_link)==single.text.count(field_link)==1
                            if target=="requirements":
                                for text in ("16 GB or more recommended","Experimental for multiplayer only",
                                             "8 GB PC · Experimental","4 GiB","8 GiB","additional RAM"):
                                    assert text in single.text and text in html
                            if target=="downloads":
                                assert "16 GB RAM recommended · 8 GB multiplayer (experimental)" in single.text
                            assert anon.head(url+path).status_code==200 and anon.post(url+path).status_code==405
                            if root:
                                assert anon.get(url+path.replace("x"*32,"z"*32)).status_code==404
                            else:
                                assert anon.get(url+path,headers={"Host":"unrelated.example"}).status_code==404
                                assert anon.get(url+path+"/").text==single.text
                                assert anon.get(url+"/download"+path).status_code==404
                        assert 'href="https://cybersicilian.github.io/exilecraft/advancements.html"' in html
                        assert f'href="{prefix}/Exilecraft-Player.zip"' in html
                        assert 'action="https://cybersicilian.github.io/exilecraft/search.html"' in html
                        assert 'name="q"' in html and html.count('href="https://cybersicilian.github.io/exilecraft/guide-')==6
                        assert ('id="address"' in html)==(prefix=="/download")
                        assert ('src="/copy.js"' in html)==(prefix=="/download")
                        assert '<article class="launcher">' in html and '<article class="pack">' not in html
                        assert "16 GB" in html and "Java 21" in html and "8 GB" in html
                        assert "Launcher 1.2.2 · Build 2" in html and "Nightly · " not in html
                        assert "Launcher 1.2.1 · Build 1" in html.split("<details>")[1]
                    assert anon.get(url+"/copy.js").status_code==200
                    assert anon.get(url+"/download/Exilecraft-Operator.zip").status_code==404
                    assert anon.get(url+"/",headers={"Host":"unrelated.example"}).status_code==404
                    for name in (*FILES,*icons):
                        route="native/"+name
                        path=base+"/"+name
                        content=b"desktop-build"
                        headers={"X-Content-SHA256":hashlib.sha256(content).hexdigest()}
                        assert name in page.text and anon.get(path).status_code==404
                        assert reader.session.put(reader.endpoint+route,data=content,headers=headers).status_code==404
                        assert publisher.session.put(publisher.endpoint+route,data=content).status_code==400
                        publisher.call("PUT",route,content,headers=headers)
                        if name in icons:
                            icon=anon.get(url+"/"+name)
                            assert icon.content==content and icon.headers["Content-Type"]==icons[name]
                            assert anon.head(url+"/"+name).status_code==200
                            assert anon.post(url+"/"+name).status_code==405
                        else:
                            assert "/download/"+name in public.text
                        assert anon.get(url+"/download/"+name).content==content
                        assert anon.head(path).status_code==200 and anon.get(path).content==content
                        assert anon.get(path.replace("x"*32,"z"*32)).status_code==404
                        assert anon.post(path).status_code==405
                        assert anon.put(publisher.endpoint+route,data=b"bad",headers={**headers,"Authorization":"Bearer "+write}).status_code>=400
                        assert anon.get(path).content==content
                    assert anon.get(link).content==value
                    print("PASS native links, publisher restriction, integrity and ZIP isolation")
                    print("PASS unlisted ZIP, same link replacement, tamper and wrong path denial")
                reader.local_process=p
                if not issuer:
                    assert 'href="/world#account"' not in public.text
                    assert reader.session.get(url+"/v1/account/me").status_code==404
                yield publisher,reader
                return
            def exchange(code):
                return control.session.post(control.endpoint+"auth/exchange",json=dict(
                    code=code,port=12345,verifier="v"*43,uuid="a"*32,username="Example"),headers={"Authorization":""})
            assert exchange("approved").status_code==403
            assert exchange("forged").status_code==401
            grant = dict(kind=mode,name="Example",subject="b"*16)
            info=json.loads(control.call("POST","admin/add",encode(grant)))
            assert info["subject"]==("b"*16 if mode=="microsoft" else "a"*32)
            if mode=="minecraft":
                assert exchange("nojava").status_code==401
                assert exchange("unlisted").status_code==403
            def player():
                return Publisher(url,exchange("approved").json()["token"],str(cert))
            reader=player()
            assert reader.session.get(reader.endpoint+"admin/list").status_code==401
            assert reader.session.get(reader.endpoint+"channels/stable").status_code==404
            p.stdin.write("expire\n")
            p.stdin.flush()
            assert p.stdout.readline().strip()=="expired"
            assert reader.session.get(reader.endpoint+"channels/stable").status_code==401
            reader=player()
            reader.call("POST","auth/logout",b"{}")
            assert reader.session.get(reader.endpoint+"channels/beta").status_code==401
            reader=player()
            yield publisher, reader
            control.call("POST","admin/revoke",encode(info))
            for key in ["channels/stable","channels/beta","channels/nightly","files/"+"a"*64,"manifests/"+"a"*64]:
                assert reader.session.get(reader.endpoint+key).status_code==401
            assert reader.session.post(reader.endpoint+"batch",json=["a"*64]).status_code==401
            assert exchange("approved").status_code==403
            print("PASS",mode,"verified provider fixtures, unlisted, forged, expired, logout and revoked access")
        finally:
            if p.poll() is None:
                p.stdin.write("stop\n")
                p.stdin.flush()
                p.wait(timeout=12)


def upload(publisher, path, label, channel, extra=b"old", body=b"x"*70000):
    f = path/"test.mrpack"
    deps = {"minecraft":"1.21.1","neoforge":"21.1.267"}
    dep = dict(path="mods/pinned.jar",fileSize=3,downloads=["https://cdn.modrinth.com/data/test/pinned.jar"],
               hashes={"sha512":hashlib.sha512(b"mod").hexdigest()})
    with ZipFile(f,"w") as z:
        z.writestr("modrinth.index.json",encode(dict(game="minecraft",name="Exilecraft",
                   versionId=f'0.{label}.0',dependencies=deps,formatVersion=1,files=[dep])))
        z.writestr("overrides/mods/exile_core.jar",body)
        z.writestr("overrides/config/test",extra)
        z.writestr("overrides/config/duplicate",extra)
        z.writestr("overrides/config/zero",b"")
        z.writestr("server-overrides/mods/exile_writer.jar",b"skip")
    with ZipFile(f) as z:
        build=bundle(z,label)
        publisher.public_notes=[f"Find the new camp near gate {label}."]
        outcome = publisher.publish(z,build,channel)
        publisher.public_notes=[]
    print(outcome,flush=True)
    return outcome


def check(tmp, admin, player, classes):
    endpoint = admin.endpoint.removesuffix("/v1/")
    anon = Publisher(endpoint,"x"*40,str(tmp/"cert.pem"))
    assert anon.session.get(anon.endpoint+"channels/stable").status_code==401
    assert player.session.put(player.endpoint+"channels/stable",data=b"{}").status_code==403
    assert player.session.get(player.endpoint+"channels/unknown").status_code==404
    assert admin.session.put(admin.endpoint+"manifests/"+"a"*64,data=b"invalid").status_code==400
    base = upload(admin,tmp,"1","stable")
    assert base["new_objects"]==3
    for key in ["files/"+hashlib.sha256(b"old").hexdigest(),"manifests/"+base["manifest"]]:
        assert anon.session.get(anon.endpoint+key).status_code==401
        assert player.session.get(player.endpoint+key).status_code==200
    assert player.session.get(endpoint+"/files/"+hashlib.sha256(b"old").hexdigest()).status_code==404
    assert admin.session.get(admin.endpoint+"files/"+hashlib.sha256(b"old").hexdigest()).status_code==403
    assert anon.session.post(anon.endpoint+"batch",json=[hashlib.sha256(b"old").hexdigest()]).status_code==401
    assert upload(admin,tmp,"1","stable")["new_objects"]==0
    beta = upload(admin,tmp,"2","beta",extra=b"revised")
    assert beta["payload_bytes"]==7 and beta["new_objects"]==1
    nightly = upload(admin,tmp,"3","nightly",extra=b"revised",body=b"y"*70000)
    assert nightly["payload_bytes"]==70000
    assert all(player.pointer(c)["manifest"]==r["manifest"] for c,r in zip(CHANNELS,[base,beta,nightly]))
    def page():
        return anon.session.get(endpoint+"/download").text
    public=page()
    if 'id="changelog"' in public:
        # A new release without gameplay notes cannot displace the one on the site.
        candidate=json.loads(admin.call("GET","manifests/"+nightly["manifest"]))
        candidate.update(versionId="0.4.0",release="internal label")
        raw=encode(candidate)
        digest=hashlib.sha256(raw).hexdigest()
        admin.call("PUT","manifests/"+digest,raw)
        for bad in ([],["This release contains 14,047 pack files."],["Updated 2 configuration files."],
                    ["Added 1 mod, 2 resource packs.","Removed 1 other file."]):
            body=encode(dict(manifest=digest,expected=beta["manifest"],publicNotes=bad))
            assert admin.session.put(admin.endpoint+"channels/beta",data=body).status_code==422
        assert page()==public and admin.pointer("beta")["manifest"]==beta["manifest"]
        # An older publisher can promote an exact known release without duplicating the notes.
        admin.call("PUT","channels/beta",encode(dict(manifest=base["manifest"],expected=beta["manifest"])))
        assert "Beta · 0.1.0" in page().split("<details>")[0] and page().count("Find the new camp near gate 1.")==2
        admin.switch("beta",beta["manifest"],base["manifest"])
    admin.public_notes=["Town hall <doors> & windows","Updated 2 configuration files."]
    admin.switch("stable",beta["manifest"],base["manifest"])
    admin.public_notes=[]
    if 'id="changelog"' in public:
        promoted=page()
        assert '<article class="pack">' in promoted
        assert "Stable · 0.2.0" in promoted.split("<details>")[0]
        assert "Town hall &lt;doors&gt; &amp; windows" in promoted
        assert "Updated 2 configuration files." not in promoted and "pack files" not in promoted
        assert base["manifest"] not in promoted and "config/test" not in promoted
    assert admin.session.put(admin.endpoint+"channels/stable",data=encode(dict(
        manifest=nightly["manifest"],expected=base["manifest"]))).status_code==409
    if 'id="changelog"' in public:
        assert page()==promoted
    assert player.pointer("stable")["versionId"]=="0.2.0"
    assert admin.rollback("stable")==base["manifest"]
    assert player.pointer("stable")["versionId"]=="0.1.0"
    if 'id="changelog"' in public:
        restored=page()
        assert "Stable · 0.1.0" in restored.split("<details>")[0]
        assert "Find the new camp near gate 1." in restored.split("<details>")[0]
        assert "Restored this release." in restored and "Stable · 0.2.0" in restored.split("<details>")[1]
    # Exercise multiple concurrent batches, including a separate large file.
    multi=tmp/"parallel.mrpack"
    with ZipFile(tmp/"test.mrpack") as old, ZipFile(multi,"w") as out:
        for name in old.namelist():
            out.writestr(name,old.read(name))
        for i in range(131):
            out.writestr(f"overrides/config/batch/{i}",f"unique-{i}".encode())
        out.writestr("overrides/config/large",b"L"*90000)
    with ZipFile(multi) as z:
        grouped=bundle(z,"batch")
        admin.public_notes=["The north gate now opens at dawn."]
        assert admin.publish(z,grouped,"beta")["new_objects"]==132
        admin.public_notes=[]
        assert admin.publish(z,grouped,"beta")["new_objects"]==0
        assert admin.rollback("beta")==beta["manifest"]
    if classes:
        store = tmp/"trust.p12"
        subprocess.run(["keytool","-importcert","-noprompt","-alias","loopback","-keystore",store,"-file",tmp/"cert.pem",
                        "-storepass","changeit"],check=True)
        # Deliberately wrong length for one object exercises staged recovery in the launcher.
        bad = json.loads(admin.call("GET","manifests/"+nightly["manifest"]))
        bad["overrides"][-1][-1] += 1
        raw = encode(bad)
        digest = hashlib.sha256(raw).hexdigest()
        admin.call("PUT","manifests/"+digest,raw)
        admin.public_notes=["The innkeeper now offers a spare map."]
        admin.switch("nightly",digest,nightly["manifest"])
        extra = []
        if len(sys.argv)==4:
            with ZipFile(sys.argv[2]) as z:
                build = bundle(z,"BC27 private preview")
                print("Delivering",len(build.objects),"objects",flush=True)
                print(admin.publish(z,build,"stable"),flush=True)
            extra = [sys.argv[3]]
        subprocess.run(["java","-ea","-Djavax.net.ssl.trustStore="+str(store),"-Djavax.net.ssl.trustStorePassword=changeit",
                        "-cp",classes,"exile.CheckDelivery",tmp,*extra],check=True)
    print("PASS private Worker, R2 deduplication, stale promotion rejection, all channels, rollback",flush=True)


def paired_check(tmp):
    key=secrets.token_urlsafe(48)
    with worker(tmp,"launcher",key) as (admin,player):
        host=Publisher(admin.endpoint.removesuffix("/v1/"),key,str(tmp/"cert.pem"))
        route="host/release.json"
        assert host.call("GET",route,absent=True) is None
        assert host.session.get(host.endpoint+"channels/nightly").status_code==401
        assert host.session.put(host.endpoint+route,data=b"x").status_code==405
        for client in [player,admin]:
            assert client.session.get(client.endpoint+route).status_code==401
        for client in [player,host]:
            assert client.session.put(client.endpoint+"host-parts/"+"a"*64,data=b"x").status_code==403
        archive=tmp/"test.mrpack"
        upload(admin,tmp,"3","beta")
        with ZipFile(archive) as z:
            try: admin.publish(z,bundle(z,"bad"),"nightly",paired=True)
            except ValueError as e: assert "Missing data pack" in str(e)
            else: raise AssertionError("Incomplete server export")
        with ZipFile(archive,"a") as z:
            for name in ("exile-ores","exile-progression","exile-tags","exile-world"):
                z.writestr("overrides/moonlight-global-datapacks/"+name+"/pack.mcmeta",b"{}")
            z.writestr("server-overrides/config/large",b"p"*(16<<20))
        with ZipFile(archive) as z:
            build=bundle(z,"Paired preview")
            record=dict(versionId="0.3.0",items=["Meet the harbor master on the pier."])
            assert release_items({"entries":[record|{"manifest":"f"*64}]},"0.3.0",build.digest)==[]
            admin.public_notes=release_items({"entries":[record]},"0.3.0",build.digest)
            admin.build_tag="modpack-v0.3.0"
            admin.publish(z,build,"nightly",paired=True)
            admin.publish(z,build,"nightly",paired=True)
        ptr=json.loads(host.call("GET",route))
        assert ptr["sha256"]==hashlib.sha256(archive.read_bytes()).hexdigest()
        assert host.call("GET","host/"+ptr["file"])==archive.read_bytes()
        assert player.session.get(player.endpoint+"host/"+ptr["file"]).status_code==401
        assert set(player.pointer("nightly"))=={"manifest","previous","versionId"}
        before=admin.pointer("nightly")
        public=player.session.get(player.endpoint.removesuffix("/v1/")+"/download").text
        assert public.count("Meet the harbor master on the pier.")==1 and "pack files" not in public and "Nightly · 0.3.0" in public
        assert ptr["sha256"] not in public and "Paired preview" not in public
        for changed,code in [({"expectedHost":None},409),({"host":None},400),
                             ({"host":dict(sha256="c"*64,size=1,parts=["f"*64])},400)]:
            payload=dict(manifest=build.digest,expected=build.digest,host=before["host"],expectedHost=ptr["sha256"])
            assert admin.session.put(admin.endpoint+"channels/nightly",data=encode(payload|changed)).status_code==code
        assert admin.pointer("nightly")==before
        with ZipFile(archive,"a") as z:
            z.writestr("server-overrides/config/second",b"host-only")
        with ZipFile(archive) as z:
            admin.build_tag=None
            admin.public_notes=["Boats can dock at the west pier."]
            admin.publish(z,bundle(z,"Next"),"nightly",paired=True)
            admin.public_notes=[]
        assert host.call("GET","host/"+ptr["file"],absent=True) is None
        assert admin.rollback("nightly")==build.digest
        assert json.loads(host.call("GET",route))==ptr
        log=player.session.get(player.endpoint.removesuffix("/v1/")+"/changelog").text
        assert "Meet the harbor master" in log.split("<details>")[0]
        assert '/tree/modpack-v0.3.0"' in log.split("<details>")[0]
        assert '/tree/modpack-v0.3.0"' not in log.split("<details>")[1]
        assert "Boats can dock" in log.split("<details>")[1]
        assert ptr["sha256"] not in log
        print("PASS paired Nightly, multi-part download, retry, missing part, stale pointer, rollback and role separation")


if __name__=="__main__":
    with TemporaryDirectory() as folder:
        paired_check(Path(folder))
    with TemporaryDirectory() as folder, worker(Path(folder),"launcher") as clients:
        check(Path(folder),*clients,None)
        print("PASS possession grants reads only, wrong key, admin and publishing denied")
    with TemporaryDirectory() as folder, worker(Path(folder),"microsoft"):
        pass
    with TemporaryDirectory() as folder, worker(Path(folder),"minecraft") as clients:
        check(Path(folder),*clients,sys.argv[1] if len(sys.argv)>1 else None)
