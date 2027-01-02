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
d = 3.2; u = t(d)  # vanishing: water on hot iron, tuned far down
hiss = np.zeros(len(u))
for lo, hi, at, amp in ((900,3800,0,1.0),(350,1600,.25,1.0),(90,600,.7,1.1)):   # the band slides downward
    e = np.clip((u-at)/.06,0,1)*np.exp(-np.clip(u-at,0,None)*1.9)
    hiss += band(noise(d),lo,hi)*e*amp*2
for _ in range(260):  # sizzle
    click(hiss, rng.uniform(0,1.8)**1.3, rng.uniform(250,1400), .012, rng.uniform(.03,.22))
sink = osc(110*np.exp(-u*.9))*np.exp(-u*1.2)*.5
save("vanish", hiss*env(len(u),.02,1.2)+sink, .9)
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


# ---- music: stereo, so Minecraft plays it in your ears instead of from a spot in the world ----
def save_stereo(name, left, right, peak):
    x = np.stack([left,right],1); x = x/np.max(np.abs(x))*peak
    with wave.open("/tmp/s.wav","wb") as w:
        w.setnchannels(2); w.setsampwidth(2); w.setframerate(SR); w.writeframes((x*32767).astype(np.int16).tobytes())
    subprocess.run(["ffmpeg","-y","-loglevel","error","-i","/tmp/s.wav","-c:a","libvorbis","-q:a","4",f"{OUT}/{name}.ogg"], check=True)
def add(x, at, s):  # wraps around, so the loop has no seam
    i = (int(at*SR)+np.arange(len(s))) % len(x); np.add.at(x, i, s)
def note(f, d, decay, harmonics):
    u = t(d); v = sum(a*np.sin(2*np.pi*f*h*u) for h,a in harmonics)
    return v*np.exp(-u*decay)*env(len(u),.004,d*.3)

# chase: 12 s loop at 150 bpm: pounding drum, grinding low strings, shrieking violins
L = 12.0; n = int(L*SR); l = np.zeros(n); r = np.zeros(n)
def both(at, s, pan=.5): add(l, at, s*(1-pan)*2); add(r, at, s*pan*2)
for b in range(30):
    at = b*.4; u = t(.35)
    both(at, osc(48+90*np.exp(-u*30))*np.exp(-u*11)*1.4)
    if b % 2: both(at+.2, band(noise(.12),1200,6000)*np.exp(-t(.12)*30)*.9, .4 if b%4==1 else .6)
    for k in (0,.2):
        f = (55,55,58.27,55,61.74,58.27)[(b//5)%6]; u = t(.18)
        both(at+k, np.tanh(3*(saw(np.full(len(u),f))+saw(np.full(len(u),f*1.006))))*env(len(u),.005,.09)*.45)
for at, f in ((0,880),(3.2,932),(6.4,880),(8.8,1245)):
    u = t(3.0); vib = 1+.012*np.sin(2*np.pi*6.5*u)
    for mult, pan in ((1,.2),(1.059,.8)):
        both(at, band(saw(f*mult*vib),600,6000)*env(len(u),1.6,.5)*.33, pan)
save_stereo("music_chase", l, r, .75)

# stalk: a slow, slightly out-of-tune music box over a low drone, for when it is watching
L = 11.0; n = int(L*SR); l = np.zeros(n); r = np.zeros(n)
for i, (at, f) in enumerate(((.3,659),(1.2,622),(2.1,659),(3.0,494),(4.4,523),(5.3,494),(6.4,440),(8.1,415))):
    v = note(f*(1+rng.uniform(-.012,.012)), 2.4, 2.2, ((1,1),(2.76,.35),(5.4,.12)))
    both(at, v, .25 if i%2 else .75); both(at+.33, v*.3, .75 if i%2 else .25)
u = t(L); drone = (np.sin(2*np.pi*55*u)+np.sin(2*np.pi*58.3*u)+.6*np.sin(2*np.pi*82.4*u))*env(len(u),3,3.5)*.22
both(0, drone)
save_stereo("music_stalk", l, r, .6)

# ---- voice: espeak, then slowed, doubled with a whisper, and given an echo ----
import ctypes, espeakng_loader
es = ctypes.CDLL(str(espeakng_loader.get_library_path()))
rate = es.espeak_Initialize(2, 0, str(espeakng_loader.get_data_path()).encode(), 0)
CB = ctypes.CFUNCTYPE(ctypes.c_int, ctypes.POINTER(ctypes.c_short), ctypes.c_int, ctypes.c_void_p)
chunks = []
def _got(wav, count, events):
    if wav and count > 0: chunks.append(np.ctypeslib.as_array(wav,(count,)).astype(float)/32768)
    return 0
callback = CB(_got); es.espeak_SetSynthCallback(callback)
def speak(text, voice, speed, pitch):
    chunks.clear(); es.espeak_SetVoiceByName(voice.encode())
    es.espeak_SetParameter(1, speed, 0); es.espeak_SetParameter(3, pitch, 0)
    b = text.encode()+b"\0"
    es.espeak_Synth(b, len(b), 0, 1, 0, 1, None, None); es.espeak_Synchronize()
    x = np.concatenate(chunks)
    return np.interp(np.arange(0, len(x)/rate, 1/SR), np.arange(len(x))/rate, x)
def voice(name, text, speed=105, drop=.74):
    def slow(x): return np.interp(np.arange(0,len(x)-1,drop), np.arange(len(x)), x)  # lower and longer
    low = slow(speak(text, "en+m3", speed, 18)); breath = slow(speak(text, "en+whisper", speed, 40))
    out = np.zeros(max(len(low),len(breath))+SR)
    out[:len(low)] += low; out[:len(breath)] += breath*1.3
    u = np.arange(len(out))/SR; out *= 1+.28*np.sin(2*np.pi*31*u)          # gravel in the throat
    for delay, amp in ((.035,.55),(.19,.33),(.41,.16)):
        d = int(delay*SR); out[d:] += out[:-d].copy()*amp
    save(name, band(out, 90, 5500), .9)
voice("voice_see", "I... see... you")
voice("voice_letin", "let... me... in", 95)
voice("voice_behind", "be hind you", 100, .8)
voice("voice_run", "run", 80, .68)
voice("voice_found", "found you", 95)

groups = {"breath":3,"click":3,"tap":2,"step":4}
names = ["breath","click","tap","step","giggle","jumpscare","scream","attack","hurt","vanish","heartbeat","omen",
         "music_chase","music_stalk","voice_see","voice_letin","voice_behind","voice_run","voice_found"]
sj = {n: {"subtitle": "subtitles.vigil."+n, "sounds": [f"vigil:{n}{i}" for i in range(1,groups[n]+1)] if n in groups else [f"vigil:{n}"]} for n in names}
for k in ("music_chase","music_stalk"): sj[k]["sounds"] = [{"name": sj[k]["sounds"][0], "stream": True}]
json.dump(sj, open("src/main/resources/assets/vigil/sounds.json","w"), indent=1)
os.makedirs("src/main/resources/assets/vigil/lang", exist_ok=True)
subs = {"breath":"Something breathes","click":"Wet clicking","tap":"Nails on glass","step":"Bony footsteps","giggle":"Low laughter",
        "jumpscare":"SHRIEK","scream":"The Drenched screams","attack":"The Drenched lunges","hurt":"The Drenched screeches",
        "vanish":"Something leaves","heartbeat":"Your heart pounds","omen":"Dread settles in",
        "music_chase":"Frantic music","music_stalk":"A music box plays","voice_see":"\"I see you\"",
        "voice_letin":"\"Let me in\"","voice_behind":"\"Behind you\"","voice_run":"\"Run\"","voice_found":"\"Found you\""}
lang = {"entity.vigil.vigil":"The Drenched", "item.vigil.drenched_spawn_egg":"The Drenched Spawn Egg", **{"subtitles.vigil."+k:v for k,v in subs.items()}}
json.dump(lang, open("src/main/resources/assets/vigil/lang/en_us.json","w"), indent=1)
