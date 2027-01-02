"""Synthesizes every sound as mono OGG Vorbis (mono so Minecraft can place it in 3D)."""
import numpy as np, subprocess, os, wave, json
SR = 44100; rng = np.random.default_rng(7)
OUT = "src/main/resources/assets/vigil/sounds"; os.makedirs(OUT, exist_ok=True)
def t(d): return np.arange(int(d*SR))/SR
def noise(d): return rng.uniform(-1,1,int(d*SR))
def band(x, lo, hi):
    X = np.fft.rfft(x); f = np.fft.rfftfreq(len(x), 1/SR)
    X *= 1/(1+(lo/np.maximum(f,1))**4) * 1/(1+(f/hi)**4); return np.fft.irfft(X, len(x))
def osc(freq): return np.sin(2*np.pi*np.cumsum(freq)/SR)
def saw(freq): return 2*((np.cumsum(freq)/SR) % 1)-1
def env(n, a, r):
    e = np.ones(n); a, r = int(a*SR), int(r*SR)
    e[:a] = np.linspace(0,1,a); e[-r:] *= np.linspace(1,0,r)**2; return e
def norm(x, peak): return x/np.max(np.abs(x))*peak
def save(name, x, peak=.85):
    x = norm(x*env(len(x), .005, .05), peak)
    with wave.open("/tmp/s.wav","wb") as w:
        w.setnchannels(1); w.setsampwidth(2); w.setframerate(SR); w.writeframes((x*32767).astype(np.int16).tobytes())
    subprocess.run(["ffmpeg","-y","-loglevel","error","-i","/tmp/s.wav","-c:a","libvorbis","-q:a","4",f"{OUT}/{name}.ogg"], check=True)
def click(x, at, f, dur, amp):
    n = int(dur*SR); i = int(at*SR); s = np.sin(2*np.pi*f*t(dur)) + band(noise(dur), f*.5, f*3)*2
    s *= np.exp(-t(dur)*8/dur); n = min(n, len(x)-i); x[i:i+n] += amp*s[:n]

for k in (1,2,3):  # breathing near the player
    d = 2.6; u = t(d)
    shape = np.clip(np.sin(np.pi*u/1.1),0,1)*(u<1.1) + 1.3*np.clip(np.sin(np.pi*(u-1.3)/1.2),0,1)*(u>1.3)
    b = band(noise(d), 250+60*k, 1800)*shape*(1+.35*np.sin(2*np.pi*(23+3*k)*u))
    save(f"breath{k}", env(len(b),.1,.3)*b, .55)
for k in (1,2,3):  # wet throat clicks
    x = np.zeros(int(1.8*SR)); at = .05
    for i in range(22):
        click(x, at, 500+rng.uniform(-150,500)+60*k, .025, rng.uniform(.4,1)); at += .02+.09*(i/22)**2*rng.uniform(.5,1.4)
        if at > 1.7: break
    save(f"click{k}", x, .6)
for k in (1,2):  # fingernails on glass
    x = np.zeros(int(2.2*SR))
    for start in (.05, .8+.2*k):
        d = .55; u = t(d); s = osc(2600+500*k+900*u+140*np.sin(2*np.pi*31*u)) + .5*band(noise(d),3000,9000)
        i = int(start*SR); x[i:i+len(u)] += s*env(len(u),.08,.2)*(.6+.4*np.sin(2*np.pi*47*u))
    for at in (1.6,1.78,1.9): click(x, at, 1900, .04, 1.4)
    save(f"tap{k}", x, .6)
d = 4.0; u = t(d)  # a low, wrong giggle
x = np.zeros(len(u))
for i in range(11):
    at = .2+i*.27+rng.uniform(-.03,.03); n = int(.2*SR); s = int(at*SR); v = t(.2)
    f = (210-i*7)*(1+.25*np.exp(-v*20))
    x[s:s+n] += (saw(f)+saw(f*1.503)*.5)*np.sin(np.pi*v/.2)**2
x = band(x, 150, 2400); echo = np.zeros_like(x); echo[int(.17*SR):] = x[:-int(.17*SR)]*.45
save("giggle", x+echo, .7)
def shriek(d, base):
    u = t(d); f = base*(1+.9*np.exp(-u*9))*(1+.06*np.sin(2*np.pi*11*u)+.03*rng.standard_normal(len(u)).cumsum()/200)
    s = saw(f) + saw(f*1.414) + saw(f*2.07)*.7 + band(noise(d),900,7000)*2.5
    return np.tanh(s*1.8)*env(len(u), .008, d*.4)
s = shriek(1.4, 620); sub = osc(np.full(len(s), 48.0))*np.exp(-t(1.4)*3)
save("jumpscare", s+sub*2, .97)
save("scream", band(shriek(2.2, 430), 120, 6000), .9)
save("attack", band(shriek(.55, 230), 80, 4000), .85)
save("hurt", band(shriek(.4, 760), 300, 7000), .7)
d = 3.5; u = t(d)  # dying / vanishing: falling moan
save("vanish", band(saw(230*np.exp(-u*.8))+noise(d)*.5, 40, 900)*env(len(u),.2,2.0), .7)
for k in (1,2,3,4):  # bare bony footfall
    x = np.zeros(int(.35*SR)); u = t(.25)
    x[:len(u)] += osc(np.full(len(u), 70.0+8*k))*np.exp(-u*22)*1.5
    click(x, .01, 900+150*k, .05, .25); click(x, .07, 1500, .02, .15)
    save(f"step{k}", x, .8)
x = np.zeros(int(1.1*SR))  # heartbeat, played only to the hunted player
for at, a in ((.02,1),(.28,.7)):
    u = t(.22); i = int(at*SR); x[i:i+len(u)] += a*osc(55*np.exp(-u*3))*np.exp(-u*18)
save("heartbeat", x, .9)
d = 9.0; u = t(d)  # omen drone
x = sum(osc(np.full(len(u),f)) for f in (41.2,43.6,61.7,116.5))*(.7+.3*np.sin(2*np.pi*.23*u)) + band(noise(d),80,400)
save("omen", x*env(len(u),3,4), .6)

groups = {"breath":3,"click":3,"tap":2,"step":4}
names = ["breath","click","tap","step","giggle","jumpscare","scream","attack","hurt","vanish","heartbeat","omen"]
sj = {n: {"subtitle": "subtitles.vigil."+n, "sounds": [f"vigil:{n}{i}" for i in range(1,groups[n]+1)] if n in groups else [f"vigil:{n}"]} for n in names}
json.dump(sj, open("src/main/resources/assets/vigil/sounds.json","w"), indent=1)
os.makedirs("src/main/resources/assets/vigil/lang", exist_ok=True)
subs = {"breath":"Something breathes","click":"Wet clicking","tap":"Nails on glass","step":"Bony footsteps","giggle":"Low laughter",
        "jumpscare":"SHRIEK","scream":"The Drenched screams","attack":"The Drenched lunges","hurt":"The Drenched screeches",
        "vanish":"Something leaves","heartbeat":"Your heart pounds","omen":"Dread settles in"}
lang = {"entity.vigil.vigil":"The Drenched", "item.vigil.drenched_spawn_egg":"The Drenched Spawn Egg", **{"subtitles.vigil."+k:v for k,v in subs.items()}}
json.dump(lang, open("src/main/resources/assets/vigil/lang/en_us.json","w"), indent=1)
