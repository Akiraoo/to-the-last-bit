"""在沒有啟動器的情況下，裝好指定的遊戲版本和載入器，用正式版 jar 開遊戲跑自動測試。

用法:
  python -I -X utf8 testing/mcrun.py install <組合...>          下載遊戲檔和載入器
  python -I -X utf8 testing/mcrun.py test <組合...> [--plans main,reload,terrain] [--jobs 3] [--with <設定檔資料夾>]
--add <jar;jar> 另外放進指定的模組，例如 Lithium。
--mod no 不放正式模組，用來跑對照組（只有 explosions 和 controls 可以這樣跑）。
--with 會把那個資料夾的 mods 和 config 複製過來一起測（只讀取，不寫入；Essential 會連上帳號服務，所以略過）。
組合寫成 載入器-版本，例如 fabric-1.21.11、forge-1.20.1、neoforge-1.21.1、quilt-1.21.1；也可以寫 fabric、neoforge、forge、all。

所有東西都放在 G:/Temp/to-the-last-bit（可用環境變數 TTLB_WORK 改），隨時可以刪。
平常用最新的載入器，要測舊的就把版本寫在環境變數 TTLB_LOADER，例如 0.15.0。
不使用任何帳號，離線身分只供單人測試；不會碰 .minecraft。視窗會藏起來，不會搶走滑鼠。
"""
import concurrent.futures as cf, gzip, hashlib, io, json, os, re, shutil, signal, struct, subprocess, sys, threading, time, urllib.request, zipfile
from pathlib import Path

ROOT = Path(__file__).resolve().parent.parent
WORK = Path(os.environ.get("TTLB_WORK", "G:/Temp/to-the-last-bit"))
MC = WORK / "mc"
JAVA = {17: "C:/Program Files/Java/jdk-17/bin/java.exe", 21: "C:/Program Files/Java/jdk-21.0.12/bin/java.exe"}
VERSIONS = "1.20 1.20.1 1.20.2 1.20.3 1.20.4 1.20.5 1.20.6 1.21 1.21.1 1.21.2 1.21.3 1.21.4 1.21.5 1.21.6 1.21.7 1.21.8 1.21.9 1.21.10 1.21.11".split()
COMBOS = {"fabric": VERSIONS, "neoforge": VERSIONS[1:], "forge": VERSIONS[:5], "quilt": []}
MANIFEST = "https://piston-meta.mojang.com/mc/game/version_manifest_v2.json"
lock = threading.Lock()
path_locks, verified = {}, set()  # 同一個檔只讓一個執行緒下載
running = set()  # 開著的遊戲，提早結束時要一起關掉


def say(*a):
    with lock: print(*a, flush=True)


def fetch(url):
    for i in range(4):
        try:
            with urllib.request.urlopen(urllib.request.Request(url, headers={"User-Agent": "mod-test-runner"}), timeout=90) as r: return r.read()
        except Exception as e:
            if i == 3 or "404" in str(e): raise RuntimeError(f"{url}: {e}")
            time.sleep(1 + i)


def save(url, path, sha1=None):
    path = Path(path)
    with lock: own = path_locks.setdefault(str(path), threading.Lock())
    with own:
        if path.exists() and (not sha1 or str(path) in verified or hashlib.sha1(path.read_bytes()).hexdigest() == sha1): verified.add(str(path)); return path
        data = fetch(url)
        if sha1 and hashlib.sha1(data).hexdigest() != sha1: raise RuntimeError("bad checksum " + url)
        path.parent.mkdir(parents=True, exist_ok=True)
        tmp = path.with_name(path.name + ".tmp"); tmp.write_bytes(data); os.replace(tmp, path); verified.add(str(path))
    return path


def fetch_json(url, path):
    return json.loads(save(url, path).read_text(encoding="utf-8"))


def maven_path(name):
    ext = "jar"
    if "@" in name: name, ext = name.split("@")
    g, a, v, *c = name.split(":")
    return f"{g.replace('.', '/')}/{a}/{v}/{a}-{v}{'-' + c[0] if c else ''}.{ext}"


def allowed(rules, features=()):
    if not rules: return True
    ok = False
    for r in rules:
        o = r.get("os", {})
        if any(k not in features for k in r.get("features", {})): continue
        if o.get("name", "windows") == "windows" and o.get("arch", "x86_64") in ("x86_64", "amd64"): ok = r["action"] == "allow"
    return ok


def libraries(j):
    """(相對路徑, 網址, sha1)；沒有網址的是安裝程式自己產生的檔。"""
    for l in j.get("libraries", []):
        if not allowed(l.get("rules")): continue
        a = l.get("downloads", {}).get("artifact")
        if a:
            if "arm64" in a["path"] or a["path"].endswith("natives-windows-x86.jar"): continue
            yield l["name"], a["path"], a.get("url"), a.get("sha1")
        elif "downloads" not in l:
            p = maven_path(l["name"]); yield l["name"], p, l.get("url", "https://libraries.minecraft.net/").rstrip("/") + "/" + p, l.get("sha1")


def download_all(items):
    with cf.ThreadPoolExecutor(12) as ex:
        for f in [ex.submit(save, u, MC / "libraries" / p, s) for _, p, u, s in items if u]: f.result()


def vanilla(v):
    man = fetch_json(MANIFEST, MC / "manifest.json")
    j = fetch_json(next(x["url"] for x in man["versions"] if x["id"] == v), MC / f"versions/{v}/{v}.json")
    save(j["downloads"]["client"]["url"], MC / f"versions/{v}/{v}.jar", j["downloads"]["client"]["sha1"])
    download_all(libraries(j))
    # 聲音很大又用不到，只留字型、圖示這類開遊戲一定要有的檔
    ai = j["assetIndex"]; index = fetch_json(ai["url"], MC / f"assets-full/{ai['id']}.json")["objects"]
    keep = {k: o for k, o in index.items() if not k.endswith((".ogg", ".mcmeta")) and "/lang/" not in k or k.endswith(("lang/zh_tw.json", "pack.mcmeta"))}
    target = MC / f"assets/indexes/{ai['id']}.json"; target.parent.mkdir(parents=True, exist_ok=True); target.write_text(json.dumps({"objects": keep}), encoding="utf-8")
    with cf.ThreadPoolExecutor(12) as ex:
        for f in [ex.submit(save, f"https://resources.download.minecraft.net/{o['hash'][:2]}/{o['hash']}", MC / f"assets/objects/{o['hash'][:2]}/{o['hash']}", o["hash"]) for o in keep.values()]: f.result()
    return j


def newest(items):
    return max(items, key=lambda v: [int(x) for x in re.findall(r"\d+", v)])


def loader_version(loader, v):
    if os.environ.get("TTLB_LOADER"): return os.environ["TTLB_LOADER"]
    cache = MC / "loaders.json"
    with lock:
        known = json.loads(cache.read_text()) if cache.exists() else {}
    key = f"{loader}-{v}"
    if key in known: return known[key]
    if loader == "fabric": r = next(x["version"] for x in json.loads(fetch("https://meta.fabricmc.net/v2/versions/loader")) if x["stable"])
    elif loader == "quilt": r = next(x["version"] for x in json.loads(fetch("https://meta.quiltmc.org/v3/versions/loader")) if "-" not in x["version"])
    elif loader == "forge": r = newest(json.loads(fetch("https://files.minecraftforge.net/net/minecraftforge/forge/maven-metadata.json"))[v])
    elif v == "1.20.1": r = "1.20.1-" + newest(x.split("-")[-1] for x in json.loads(fetch("https://maven.neoforged.net/api/maven/versions/releases/net/neoforged/forge"))["versions"])
    else:
        p = v.split("."); pre = f"{p[1]}.{p[2] if len(p) > 2 else 0}."
        r = newest([x for x in json.loads(fetch("https://maven.neoforged.net/api/maven/versions/releases/net/neoforged/neoforge"))["versions"] if x.startswith(pre)])
    with lock:
        known = json.loads(cache.read_text()) if cache.exists() else {}
        known[key] = r; cache.parent.mkdir(parents=True, exist_ok=True); cache.write_text(json.dumps(known, indent=1))
    return r


def install(combo):
    """回傳 (原版 JSON, 載入器 JSON, 載入器版本)。"""
    loader, v = combo.split("-", 1); t = time.time()
    base = vanilla(v); lv = loader_version(loader, v)
    done = MC / f"installed/{combo}-{lv}.json"
    if done.exists(): return base, json.loads(done.read_text(encoding="utf-8")), lv
    if loader in ("fabric", "quilt"):
        host = {"fabric": "https://meta.fabricmc.net/v2", "quilt": "https://meta.quiltmc.org/v3"}[loader]
        j = json.loads(fetch(f"{host}/versions/loader/{v}/{lv}/profile/json")); download_all(libraries(j))
    else:
        if loader == "forge": url = f"https://maven.minecraftforge.net/net/minecraftforge/forge/{lv}/forge-{lv}-installer.jar"
        elif v == "1.20.1": url = f"https://maven.neoforged.net/releases/net/neoforged/forge/{lv}/forge-{lv}-installer.jar"
        else: url = f"https://maven.neoforged.net/releases/net/neoforged/neoforge/{lv}/neoforge-{lv}-installer.jar"
        jar = save(url, MC / "installers" / url.rsplit("/", 1)[1])
        with zipfile.ZipFile(jar) as z: j = json.loads(z.read("version.json")); profile = json.loads(z.read("install_profile.json"))
        # 先把要用的檔案都抓好，安裝程式就不會各自下載同一個檔
        download_all(list(libraries(j)) + list(libraries(profile)))
        (MC / "launcher_profiles.json").write_text('{"profiles":{}}')
        log = MC / f"installers/{combo}.log"
        flag = "--installClient" if loader == "forge" or v in ("1.20.1", "1.20.2", "1.20.3", "1.20.4") else "--install-client"
        for option in (flag, "--installClient" if flag != "--installClient" else "--install-client"):
            with open(log, "wb") as f: code = subprocess.run([JAVA[21], "-jar", str(jar), option, str(MC)], cwd=MC / "installers", stdout=f, stderr=subprocess.STDOUT, timeout=400).returncode
            if code == 0: break
        if code: raise RuntimeError(f"installer failed ({code}), see {log}")
    done.parent.mkdir(parents=True, exist_ok=True); done.write_text(json.dumps(j), encoding="utf-8")
    say(f"[{combo}] installed {lv} in {time.time() - t:.0f}s")
    return base, j, lv


# ---- 測試用的世界 ----

def nbt(value, name=None):
    """Python 值 → NBT。字串、清單、字典照型別，數字用 (型別代號, 值)。"""
    def kind(x): return 8 if isinstance(x, str) else 9 if isinstance(x, list) else 10 if isinstance(x, dict) else x[0]
    def text(s): b = s.encode("utf-8"); return struct.pack(">H", len(b)) + b
    def body(x):
        if isinstance(x, str): return text(x)
        if isinstance(x, list): return bytes([kind(x[0]) if x else 0]) + struct.pack(">i", len(x)) + b"".join(map(body, x))
        if isinstance(x, dict): return b"".join(bytes([kind(y)]) + text(k) + body(y) for k, y in x.items()) + b"\0"
        return struct.pack({1: ">b", 2: ">h", 3: ">i", 4: ">q", 5: ">f", 6: ">d"}[x[0]], x[1])
    return bytes([kind(value)]) + text(name or "") + body(value)


def make_world(folder, v, flat):
    with zipfile.ZipFile(MC / f"versions/{v}/{v}.jar") as z: info = json.loads(z.read("version.json"))
    B, INT, LONG = (lambda x: (1, x)), (lambda x: (3, x)), (lambda x: (4, x))
    noise = lambda dim, src: {"type": f"minecraft:{dim}", "generator": {"type": "minecraft:noise", "settings": f"minecraft:{dim.replace('the_', '')}", "biome_source": src}}
    layers = [{"block": f"minecraft:{b}", "height": INT(h)} for b, h in (("bedrock", 1), ("dirt", 2), ("grass_block", 1))]
    over = {"type": "minecraft:overworld", "generator": {"type": "minecraft:flat", "settings": {"biome": "minecraft:plains", "features": B(0), "lakes": B(0), "layers": layers, "structure_overrides": []}}} if flat \
        else noise("overworld", {"type": "minecraft:multi_noise", "preset": "minecraft:overworld"})
    data = {"DataVersion": INT(info["world_version"]), "version": INT(19133), "Version": {"Id": INT(info["world_version"]), "Name": info["name"], "Series": "main", "Snapshot": B(0)},
            "LevelName": folder.name, "GameType": INT(1), "Difficulty": B(0), "DifficultyLocked": B(0), "hardcore": B(0), "allowCommands": B(1), "initialized": B(0), "WasModded": B(1),
            "confirmedExperimentalSettings": B(1),  # NeoForge 1.20.5 會問要不要打開「實驗性設定」的世界，先回答好
            "Time": LONG(0), "DayTime": LONG(6000), "LastPlayed": LONG(int(time.time() * 1000)), "clearWeatherTime": INT(10_000_000), "raining": B(0), "thundering": B(0),
            "DataPacks": {"Enabled": ["vanilla"], "Disabled": []},
            "WorldGenSettings": {"seed": LONG(20261224), "generate_features": B(0 if flat else 1), "bonus_chest": B(0), "dimensions": {
                "minecraft:overworld": over, "minecraft:the_nether": noise("the_nether", {"type": "minecraft:multi_noise", "preset": "minecraft:nether"}), "minecraft:the_end": noise("the_end", {"type": "minecraft:the_end"})}}}
    folder.mkdir(parents=True); (folder / "level.dat").write_bytes(gzip.compress(nbt({"Data": data})))
    return info


# ---- 執行 ----

PLANS = {"main": ("flat", ""), "reload": ("flat", "enableFarlands = true\nshardFarlands = true\ngenOffset = 5\n"), "terrain": ("normal", "enableFarlands = true\ngenOffset = 784426\n"), "farlands": ("normal2", "enableFarlands = true\n"), "explosions": ("flat", ""), "controls": ("flat", "")}


def mod_jars(loader, v):
    libs = {"fabric": "fabric/build/libs/To-the-Last-Bit-Fabric-", "quilt": "fabric/build/libs/To-the-Last-Bit-Fabric-", "forge": "forge/build/libs/To-the-Last-Bit-Forge-", "neoforge": "neoforge/build/libs/To-the-Last-Bit-NeoForge-"}
    where = "forge/build/libs/To-the-Last-Bit-NeoForge-" if (loader, v) == ("neoforge", "1.20.1") else libs[loader]
    test = {"quilt": "fabric"}.get(loader, "forge" if (loader, v) == ("neoforge", "1.20.1") else loader)
    found = [p for p in ROOT.glob(where + "*.jar") if not p.stem.endswith(("-sources", "-dev"))]
    tests = [p for p in ROOT.glob(f"{test}/build/devtest/devtest-*.jar")]
    if len(found) != 1 or len(tests) != 1: raise RuntimeError(f"jar not found: {found} {tests}")
    return found + tests


def arguments(combo, base, j, game, extra):
    loader, v = combo.split("-", 1); seen, cp = set(), []
    for name, path, _, _ in list(libraries(j)) + list(libraries(base)):
        key = ":".join(name.split("@")[0].split(":")[:2] + name.split("@")[0].split(":")[3:])
        if key in seen: continue
        seen.add(key); cp.append(str(MC / "libraries" / path).replace("\\", "/"))
    vid = j["id"] if loader in ("forge", "neoforge") else v
    # Forge 和 NeoForge 靠檔名認出原版的 jar，檔名要和版本代號相同
    client = MC / f"versions/{vid}/{vid}.jar"
    if not client.exists(): client.parent.mkdir(parents=True, exist_ok=True); os.link(MC / f"versions/{v}/{v}.jar", client)
    cp.append(str(client).replace("\\", "/"))
    subst = {"natives_directory": str(game / "natives"), "launcher_name": "devtest", "launcher_version": "1", "classpath": ";".join(cp), "version_name": vid, "library_directory": str(MC / "libraries"), "classpath_separator": ";",
             "auth_player_name": "DevTest", "game_directory": str(game), "assets_root": str(MC / "assets"), "assets_index_name": base["assetIndex"]["id"], "auth_uuid": "00000000000000000000000000000001", "auth_access_token": "0",
             "clientid": "0", "auth_xuid": "0", "user_type": "legacy", "version_type": "release", "user_properties": "{}"}
    def expand(items):
        for x in items:
            if isinstance(x, dict):
                if not allowed(x.get("rules")): continue
                x = x["value"]
            for y in x if isinstance(x, list) else [x]: yield re.sub(r"\$\{(\w+)\}", lambda m: subst.get(m[1], m[0]), y)
    merged = lambda k: list(expand(base["arguments"][k])) + list(expand(j.get("arguments", {}).get(k, [])))
    return [*extra, *merged("jvm"), j["mainClass"], *merged("game")]


def run_plan(combo, plan, limit=240, profile=None, jvm=(), nomod=False, add=()):
    loader, v = combo.split("-", 1); base, j, lv = install(combo)
    world, config = PLANS[plan]; game = WORK / "run" / f"{combo}{'-pack' if profile else ''}{'-nomod' if nomod else ''}{'' if world == 'flat' else '-' + world}"
    if profile: limit *= 2
    if plan != "reload":
        if game.exists(): shutil.rmtree(game)
        (game / "mods").mkdir(parents=True); (game / "natives").mkdir()
        if profile:
            shutil.copytree(Path(profile) / "config", game / "config")
            for p in (Path(profile) / "mods").glob("*.jar"):
                if not p.name.lower().startswith(("essential", "borderremover", "to-the-last-bit")): shutil.copy2(p, game / "mods")
        (game / "config").mkdir(exist_ok=True)
        for p in [*mod_jars(loader, v)[1 if nomod else 0:], *add]: shutil.copy2(p, game / "mods")
        info = make_world(game / "saves" / world, v, world == "flat")
        (game / "options.txt").write_text("\n".join([f"version:{info['world_version']}", "onboardAccessibility:false", "pauseOnLostFocus:false", "tutorialStep:none", "joinedFirstServer:true", "skipMultiplayerWarning:true", "soundCategory_master:0.0",
            f"renderDistance:{6 if world == 'flat' else 9}", "simulationDistance:5", "maxFps:60", "enableVsync:false", "narrator:0", "guiScale:2", "lang:en_us", "realmsNotifications:false"]) + "\n")
        if loader in ("forge", "neoforge"): (game / "config/fml.toml").write_text("earlyWindowControl = false\nversionCheck = false\n")  # 不要先跳出載入視窗
    toml = game / "config/borderremover.toml"
    if plan == "reload" and not toml.exists(): raise RuntimeError("the settings file was not created")
    if config: toml.write_text(config)
    result = game / f"devtest-output/results-{plan}.txt"; result.unlink(missing_ok=True); (game / f"stack-{plan}.txt").unlink(missing_ok=True)
    java = JAVA[17 if VERSIONS.index(v) <= 4 else 21]; args = game / f"args-{plan}.txt"
    line = arguments(combo, base, j, game, ["-Xmx5G" if profile else "-Xmx2G", f"-Dborderremover.devtest.plan={plan}", f"-Dborderremover.devtest.minecraft={v}", f"-Dborderremover.devtest.world={world}",
        # Forge 1.20.3 沒有這一項，會以為 libraries 在遊戲資料夾裡
        *([f"-DlibraryDirectory={MC}/libraries"] if loader == "forge" else []), *jvm])
    args.write_text("\n".join('"' + a.replace("\\", "/").replace('"', '\\"') + '"' for a in line), encoding="utf-8")
    t = time.time(); done_at = None
    with open(game / f"console-{plan}.log", "wb") as out:
        proc = subprocess.Popen([java, f"@{args}"], cwd=game, stdout=out, stderr=subprocess.STDOUT, stdin=subprocess.DEVNULL)
        with lock: running.add(proc)
        while (code := proc.poll()) is None:
            time.sleep(0.5)
            if done_at is None and result.exists(): done_at = time.time()
            stack = game / f"stack-{plan}.txt"
            if done_at and time.time() - done_at > 15 and not stack.exists():
                # 還沒關掉：把每個執行緒在做什麼記下來，方便查原因
                try: stack.write_bytes(subprocess.run([java.replace("java.exe", "jstack.exe"), str(proc.pid)], stdout=subprocess.PIPE, stderr=subprocess.STDOUT, timeout=8).stdout)
                except subprocess.TimeoutExpired: stack.write_text("jstack did not answer")
            if done_at and time.time() - done_at > 25: proc.kill(); proc.wait(); code = "stuck while saving"
            elif time.time() - t > limit: proc.kill(); proc.wait(); code = "timeout"
            else: continue
            break
        with lock: running.discard(proc)
    if code == "stuck while saving":
        # 原版 1.21 和 1.21.1 的問題，不裝模組也會發生；測試結束時已經先存過檔，可以直接關掉
        kept = WORK / "stuck" / f"{combo}-{plan}.txt"; kept.parent.mkdir(exist_ok=True); shutil.copy2(stack, kept)
    lines = result.read_text(encoding="utf-8").splitlines() if result.exists() else []
    fails = [l for l in lines if l.startswith("FAIL")]; passes = sum(l.startswith("PASS") for l in lines)
    if not lines or not lines[-1].startswith("DONE"): fails.append(f"no result (exit {code}), see {game / f'console-{plan}.log'}")
    text = (game / f"console-{plan}.log").read_text(encoding="utf-8", errors="replace")
    ours = sorted({re.sub(r"^\[[^\]]*\]\s*", "", l)[:220] for l in text.splitlines() if re.search(r"[/ ](WARN|ERROR|FATAL)", l) and re.search(r"borderremover|mixin", l, re.I) and not re.search(r"DEVTEST|borderremover_devtest|missing mods.toml|Reference map|JAVA_17", l)})
    say(f"[{combo} {lv} {plan}] {passes} PASS, {len(fails)} FAIL, exit {code}, {time.time() - t:.0f}s" + "".join("\n    " + f[:300] for f in fails) + "".join("\n    log: " + o for o in ours[:6]))
    return combo, plan, passes, fails, ours


def expand_combos(names):
    out = []
    for n in names:
        if n == "all": out += [f"{l}-{v}" for l in ("fabric", "neoforge", "forge") for v in COMBOS[l]]
        elif n in COMBOS: out += [f"{n}-{v}" for v in COMBOS[n]]
        else: out.append(n)
    return list(dict.fromkeys(out))


def main():
    what, args = sys.argv[1], sys.argv[2:]; opts = {"plans": "main,reload,terrain", "jobs": "3"}
    names = []
    while args:
        a = args.pop(0)
        if a.startswith("--"): opts[a[2:]] = args.pop(0)
        else: names.append(a)
    combos = expand_combos(names); jobs = int(opts["jobs"])
    if what == "install":
        # 同一個遊戲版本的安裝不要同時進行
        by_version = {}
        for c in combos: by_version.setdefault(c.split("-", 1)[1], []).append(c)
        def group(cs):
            for c in cs:
                try: install(c)
                except Exception as e: say(f"[{c}] FAILED {e}")
        with cf.ThreadPoolExecutor(jobs) as ex: list(ex.map(group, by_version.values()))
        return
    plans = opts["plans"].split(","); results = []
    def one(c):
        r = []
        for p in plans:
            try: r.append(run_plan(c, p, profile=opts.get("with"), nomod=opts.get("mod") == "no", add=opts["add"].split(";") if "add" in opts else ()))
            except Exception as e: say(f"[{c} {p}] ERROR {type(e).__name__} {e}"); r.append((c, p, 0, [str(e)], []))
            if p == "main" and any("no result" in f or "aborted" in f for f in r[-1][3]) and "reload" in plans: say(f"[{c}] skipping the restart test"); break
        return r
    with cf.ThreadPoolExecutor(jobs) as ex:
        for r in ex.map(one, combos): results += r
    bad = [x for x in results if x[3]]
    say(f"==== {len(results)} 次執行，{len(bad)} 次有問題，共 {sum(x[2] for x in results)} 項通過")
    (WORK / "summary.jsonl").open("a", encoding="utf-8").write("".join(json.dumps({"time": time.strftime("%m-%d %H:%M"), "combo": c, "plan": p, "pass": n, "fail": f, "log": o}, ensure_ascii=False) + "\n" for c, p, n, f, o in results))
    sys.exit(1 if bad else 0)


if __name__ == "__main__":
    signal.signal(signal.SIGTERM, lambda *_: sys.exit(1))
    try: main()
    finally:
        for p in list(running): p.kill()
