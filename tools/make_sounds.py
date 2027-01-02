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
# ---- a throat, not a synthesizer: pulses with jitter and rasp, shaped by vowel resonances ----
def smooth(n, rate):  # slow random wobble
    return np.interp(np.arange(n), np.linspace(0,n,max(2,int(n/SR*rate))), rng.uniform(-1,1,max(2,int(n/SR*rate))))
def formants(x, vowel):
    X = np.fft.rfft(x); f = np.fft.rfftfreq(len(x),1/SR); H = 0.03
    for fc, bw, g in vowel: H = H + g/(1+((f-fc)/bw)**2)
    return np.fft.irfft(X*H, len(x))
def throat(f0, rough, breath, vowel):
    n = len(f0); f = f0*(1+.05*smooth(n,35)+.02*smooth(n,300))
    phase = np.cumsum(f)/SR % 1
    pulse = np.where(phase < .6, np.sin(np.pi*phase/.6)**2, 0.0); src = np.diff(pulse, prepend=0)*SR/np.maximum(f,50)
    u = np.arange(n)/SR
    am = 1 - rough*(.5+.5*np.sin(2*np.pi*np.cumsum(70+30*smooth(n,12))/SR))   # screams are rough at 40-100 Hz
    src = src*am*(1+rough*.6*np.sign(np.sin(np.pi*np.cumsum(f)/SR)))           # voice cracking an octave down
    air = band(noise(n/SR+.01)[:n], 900, 6000)*breath*(.6+.4*am)
    return formants(src+air, vowel)
AH = ((850,110,1.0),(1350,150,.8),(2800,250,.7),(3800,400,.4))
EE = ((650,110,.8),(2100,200,1.0),(3100,250,.8),(4300,400,.4))
HA = ((620,90,1.0),(1100,120,.6),(2500,220,.3),(3400,300,.15))
def room(x, tail=.6):
    out = np.concatenate([x, np.zeros(int(tail*SR))])
    for d, a in ((.043,.35),(.097,.25),(.173,.17),(.31,.09)):
        i = int(d*SR); out[i:] += out[:-i].copy()*a
    return out
def scream(d, lo, hi, vowel, rough=.7):
    u = t(d); p = u/d
    f0 = np.interp(p, [0,.08,.35,.7,1], [lo, hi, hi*1.08, hi*.9, lo*.8])*(1+.03*np.sin(2*np.pi*7*u))
    x = throat(f0, rough, .9, vowel) + .6*throat(f0*.503, rough, .3, AH)
    return np.tanh(norm(x,1)*3.2)*env(len(u), .02, d*.25)
save("shriek1", room(scream(2.2, 420, 1050, AH)), .97)
save("shriek2", room(scream(1.6, 600, 1500, EE, .6)), .95)
save("shriek3", room(scream(2.8, 260, 780, AH, .85)), .97)
save("shriek4", room(scream(1.3, 700, 1300, EE, .9)), .95)

def laugh(count, base, step):
    out = np.zeros(int((count*step*1.25+.8)*SR)); at = .05
    for i in range(count):
        d = step*.68*rng.uniform(.9,1.15); u = t(d); p = u/d
        f0 = base*(1-.022*i)*np.interp(p,[0,.25,1],[1.08,1.12,.82])
        x = norm(throat(f0, .28, .5, HA),1)*np.sin(np.pi*np.clip(p,0,1))**.7
        h = band(noise(.07), 700, 3500); h = norm(h,.28)*np.sin(np.pi*np.linspace(0,1,len(h)))   # the "h"
        j = int(at*SR); out[j:j+len(h)] += h; j += int(.045*SR); out[j:j+len(x)] += x*(1-.35*i/count)
        at += step*(1+.35*(i/count)**3)*rng.uniform(.92,1.08)
    return room(out)
save("giggle1", laugh(9, 250, .24), .85)
save("giggle2", laugh(13, 330, .17), .85)
save("giggle3", laugh(7, 150, .36), .9)

def knock(f, amp):  # knuckle on a pane: a dull thud plus the glass ringing briefly
    u = t(.32)
    ring = sum(a*np.sin(2*np.pi*f*r*u+rng.uniform(0,6))*np.exp(-u*dk) for r,a,dk in ((1,1,28),(2.32,.6,40),(4.25,.35,60),(6.63,.2,85)))
    thud = np.sin(2*np.pi*150*u)*np.exp(-u*45)*1.6
    return (ring+thud+band(noise(.32),1500,7000)*np.exp(-u*160)*2)*amp
for k in (1,2):  # three knocks, timed to the tapping animation
    x = np.zeros(int(1.3*SR))
    for at, a in ((.15,.8),(.45,.9),(.75,1.0)):
        i = int(at*SR); s = knock(520+90*k, a); x[i:i+len(s)] += s
    save(f"tap{k}", x, .9)

def shriek(d, base):
    u = t(d); f = base*(1+.9*np.exp(-u*9))*(1+.06*np.sin(2*np.pi*11*u)+.03*rng.standard_normal(len(u)).cumsum()/200)
    s = saw(f) + saw(f*1.414) + saw(f*2.07)*.7 + band(noise(d),900,7000)*2.5
    return np.tanh(s*1.8)*env(len(u), .008, d*.4)
s = shriek(1.4, 620); sub = osc(np.full(len(s), 48.0))*np.exp(-t(1.4)*3)
save("jumpscare", s+sub*2, .97)
save("scream", room(scream(2.6, 300, 950, AH, .85)), .97)
save("attack", room(scream(.6, 350, 800, AH, .95), .3), .9)
save("hurt", room(scream(.7, 800, 1600, EE, .6), .3), .85)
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
voice("voice_behind", "be hind you", 100, .8)

groups = {"breath":3,"click":3,"tap":2,"step":4,"giggle":3,"shriek":4}
names = ["breath","click","tap","step","giggle","jumpscare","scream","attack","hurt","vanish","heartbeat","omen",
         "shriek","voice_see","voice_behind"]
sj = {n: {"subtitle": "subtitles.vigil."+n, "sounds": [f"vigil:{n}{i}" for i in range(1,groups[n]+1)] if n in groups else [f"vigil:{n}"]} for n in names}
json.dump(sj, open("src/main/resources/assets/vigil/sounds.json","w"), indent=1)
os.makedirs("src/main/resources/assets/vigil/lang", exist_ok=True)
subs = {"breath":"Something breathes","click":"Wet clicking","tap":"Knocking on glass","step":"Bony footsteps","giggle":"It laughs",
        "jumpscare":"SHRIEK","scream":"The Drenched screams","attack":"The Drenched lunges","hurt":"The Drenched screeches",
        "vanish":"Something leaves","heartbeat":"Your heart pounds","omen":"Dread settles in",
        "shriek":"Something shrieks","voice_see":"\"I see you\"",
        "voice_behind":"\"Behind you\""}
lang = {"entity.vigil.vigil":"The Drenched", "item.vigil.drenched_spawn_egg":"The Drenched Spawn Egg", **{"subtitles.vigil."+k:v for k,v in subs.items()}}
json.dump(lang, open("src/main/resources/assets/vigil/lang/en_us.json","w"), indent=1)
