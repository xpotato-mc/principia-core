import json,zipfile,io,hashlib,urllib.request as u,concurrent.futures,pathlib,time
data=u.urlopen("https://cdn.modrinth.com/data/t1tOiUHZ/versions/k7PtqZif/Create%2B%206.0.0%20Beta%203.mrpack").read()
assert hashlib.sha512(data).hexdigest()=="0473d465e95d00d62e4397341502ce11803431542ec64361bac8d6b5e1eaa4b52b4f2868a639660e7a3c49219b9e3fa786f5a5f10e98141fb0a1c66b34693d8f"
m=json.loads(zipfile.ZipFile(io.BytesIO(data)).read("modrinth.index.json"))
jars=[j for j in m["files"] if j["path"].endswith(".jar") and j.get("env",{}).get("server")!="unsupported"]
dest=pathlib.Path("neoforge/build/gametest/mods")
dest.mkdir(exist_ok=True,parents=True)
def get(j):
 url=j["downloads"][0]
 assert url.startswith("https://cdn.modrinth.com/")
 for i in range(4):
  try:
   data=u.urlopen(url.replace(" ","%20"),timeout=45).read()
   assert hashlib.sha512(data).hexdigest()==j["hashes"]["sha512"]
   (dest/pathlib.Path(j["path"]).name).write_bytes(data)
   return
  except Exception as e:
   print(e,url)
   if i==3:raise
   time.sleep(2)
with concurrent.futures.ThreadPoolExecutor(6) as ex:
 list(ex.map(get,[j for i,j in enumerate(jars) if i not in {22,23,32,39,69,79,80,87,98,102}]))
print("EXTERNAL",len(list(dest.glob("*.jar"))))
