import urllib.request, re, json
for kind, pid in [("playlist","37i9dQZF1DXcBWIGoYBM5M"),("album","4aawyAB9vmqN3uQ7FjRGTy")]:
    req=urllib.request.Request(f"https://open.spotify.com/embed/{kind}/{pid}",headers={"User-Agent":"Mozilla/5.0 (Windows NT 10.0; Win64; x64; rv:140.0) Gecko/20100101 Firefox/140.0"})
    html=urllib.request.urlopen(req,timeout=20).read().decode("utf8","replace")
    m=re.search(r'<script id="__NEXT_DATA__" type="application/json">(.*?)</script>',html,re.S)
    print(kind,"len",len(html),"next_data",bool(m))
    if not m: continue
    d=json.loads(m.group(1))
    e=d["props"]["pageProps"]["state"]["data"]["entity"]
    print("keys",list(e.keys()))
    print("name",e.get("name"),e.get("title"))
    tl=e.get("trackList",[])
    print("tracks",len(tl))
    for t in tl[:3]: print(json.dumps(t)[:300])
    print("cover",json.dumps(e.get("coverArt"))[:300])
