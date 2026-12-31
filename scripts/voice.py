"""🎙 Registra il discorso del coach con una voce italiana libera (Kokoro, licenza Apache 2.0). Repo PUBBLICO: nei log solo durate, mai il testo.
Uso: voice.py text <voce.json>  ·  voice.py speak <voce.json> <cartella>  ·  voice.py send <voce.json> <cartella>
La chiave serve solo per leggere il testo e per spedire l'audio, non mentre gira la voce."""
import base64, json, os, re, subprocess, sys, urllib.request

BASE = "https://mootlab-tv.mootlab.workers.dev/api/ext?name="
NAMES = {"sara": "if_sara", "nicola": "im_nicola"}


def call(name, body=None):
    q = urllib.request.Request(BASE + name, data=body, method="POST" if body else "GET", headers={"X-App-Key": os.environ["APP_KEY"].strip(), "content-type": "application/json", "user-agent": "MootLab-GitHub"})
    return json.load(urllib.request.urlopen(q, timeout=60))


def speak(T, folder):
    import numpy as np
    import soundfile as sf
    from kokoro_onnx import Kokoro
    k, os_ = Kokoro("kokoro-v1.0.onnx", "voices-v1.0.bin"), os.makedirs(folder, exist_ok=True)
    for v in T["need"]:
        out, ch, n, sr = [], [], 0, 24000
        for p in T["parts"]:
            ch.append([round(n / sr, 1), p["t"]])
            for s in [x.strip() for x in re.split(r"(?<=[.!?])\s+", p["x"]) if x.strip()]:
                a, sr = k.create(s, voice=NAMES[v], speed=0.96, lang="it")
                for q in (a.astype(np.float32), np.zeros(int(sr * (0.42 if s.endswith("?") else 0.3)), np.float32)):
                    out.append(q)
                    n += len(q)
            z = np.zeros(int(sr * 0.55), np.float32)
            out.append(z)
            n += len(z)
        wav = os.path.join(folder, v + ".wav")
        sf.write(wav, np.concatenate(out), sr)
        subprocess.run(["ffmpeg", "-y", "-loglevel", "error", "-i", wav, "-af", "highpass=f=70,loudnorm=I=-16:TP=-1.5:LRA=9", "-ar", "24000", "-ac", "1", "-b:a", "40k", os.path.join(folder, v + ".mp3")], check=True)
        os.remove(wav)
        json.dump({"dur": round(n / sr), "ch": ch}, open(os.path.join(folder, v + ".json"), "w"))
        print(f"::notice title=Voce::{v}: {round(n / sr)} secondi")


def main():
    what, path = sys.argv[1], sys.argv[2]
    if what == "text":
        T = call("voice_text")
        json.dump(T, open(path, "w"))
        need = bool(T.get("need"))
        print("::notice title=Voce::" + ("da registrare" if need else "già aggiornata"))
        open(os.environ.get("GITHUB_OUTPUT", os.devnull), "a").write(f"need={'1' if need else ''}\n")
        return
    T = json.load(open(path))
    if what == "speak":
        return speak(T, sys.argv[3])
    for v in T["need"]:
        f = os.path.join(sys.argv[3], v)
        r = call("voice_audio", json.dumps({"voice": v, "sig": T["sig"], **json.load(open(f + ".json")), "b64": base64.b64encode(open(f + ".mp3", "rb").read()).decode()}).encode())
        print(f"::notice title=Voce::{v} salvata: {bool(r.get('ok'))}")


main()
