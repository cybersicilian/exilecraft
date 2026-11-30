import os as _os, sys as _sys
_sys.path.insert(0, _os.path.join(_os.path.dirname(_os.path.abspath(__file__)), '../..'))
from repo_paths import CONTENT_INDEX as _IDX, index_json as _index_json  # noqa: E402  (#1042)
import json,glob,os,collections
IDX=_IDX
JARS=["create-1.21.1-6.0.10","create_connected-1.3.4-mc1.21.1","GnKinetics-1.21.1-1.0m","petrolsparts-1.21.1-1.3.8","petrolpark-1.21.1-1.5.14","Create_Encased-1.21.1-1.10.1-fix1","create_mixed_casing-1.21.1-1.1.1","create_power_loader-2.0.5-mc1.21.1","create_mobile_packages-1.21.1-0.7.8","create-frogport-reworked-1.0.1","create_pattern_schematics-2.0.10","createschematicchecker-3.30.63-6.0-neoforge-1.21.1","smart_bounds-1.0.0","create-extended-wrenches-1.21.1-2.0.2","create_things_and_misc-4.1.1-neoforge-1.21.1","CreateDragonsPlus-1.11.9","createcobblestone-1.5.1+neoforge-1.21.1-160","create_ultimate_factory-2.2.4-neoforge-1.21.1","mechanicals-1.21.1-1.1.6","struts-1.3.1"]
NS=["create","create_connected","gnkinetics","petrolsparts","petrolpark","createcasing","create_mixed_casing","create_power_loader","create_mobile_packages","frogport_overhaul","create_pattern_schematics","createschematicchecker","smart_bounds","extendedwrenches","create_things_and_misc","create_dragons_plus","createcobblestone","create_ultimate_factory","mechanicals","struts"]
def load(j):
    return _index_json(j, IDX)
def flat(d,acc=None,path=""):
    if acc is None: acc=[]
    acc.append((path,d))
    for k,s in d.get("jarjar",{}).items(): flat(s,acc,path+"/"+k)
    return acc
