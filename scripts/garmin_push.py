"""⌚ Allinea il calendario Garmin al nostro programma: scrive, sposta e toglie SOLO gli allenamenti creati da qui.
Cosa fare lo dice il backend ("garmin_push": items da avere, drop da togliere); cosa abbiamo scritto sta in "garmin_pushed".
Se non c'è niente da fare esce senza nemmeno accedere a Garmin. Repo PUBBLICO: nei log solo conteggi ed esiti.
Uso: python3 scripts/garmin_push.py <file.json>"""
import datetime, json, logging, os, sys, time, urllib.request

logging.disable(logging.CRITICAL)
BASE = "https://mootlab-tv.mootlab.workers.dev/api/ext?name="
STEP = {"warmup": 1, "cooldown": 2, "interval": 3, "recovery": 4}
RUN = {"sportTypeId": 1, "sportTypeKey": "running", "displayOrder": 1}


def note(m, kind="notice"):
    print(f"::{kind} title=Calendario Garmin::{m}")


def load(name):
    req = urllib.request.Request(BASE + name, headers={"X-App-Key": os.environ["APP_KEY"].strip(), "user-agent": "MootLab-GitHub"})
    return json.load(urllib.request.urlopen(req, timeout=30)) or {}


def build(x):
    steps = []
    for i, s in enumerate(x["steps"], 1):
        hr, km = s.get("lo") and s.get("hi"), s.get("m")
        q = {"type": "ExecutableStepDTO", "stepOrder": i, "stepType": {"stepTypeId": STEP[s["k"]], "stepTypeKey": s["k"], "displayOrder": STEP[s["k"]]},
             "endCondition": {"conditionTypeId": 3, "conditionTypeKey": "distance", "displayOrder": 3, "displayable": True} if km else {"conditionTypeId": 2, "conditionTypeKey": "time", "displayOrder": 2, "displayable": True},
             "endConditionValue": float(km or s["sec"]),
             "targetType": {"workoutTargetTypeId": 4, "workoutTargetTypeKey": "heart.rate.zone", "displayOrder": 4} if hr else {"workoutTargetTypeId": 1, "workoutTargetTypeKey": "no.target", "displayOrder": 1}}
        if hr:
            q["targetValueOne"], q["targetValueTwo"] = float(s["lo"]), float(s["hi"])
        if s.get("t"):
            q["description"] = s["t"]
        steps.append(q)
    return {"workoutName": x["title"], "description": x.get("desc") or "", "sportType": RUN, "estimatedDurationInSecs": int(sum(s.get("sec") or s["m"] * 0.43 for s in x["steps"])),
            "workoutSegments": [{"segmentOrder": 1, "sportType": RUN, "workoutSteps": steps}]}


class Cal:
    """Calendario Garmin letto un mese alla volta, una volta sola."""
    def __init__(self, api):
        self.api, self.m = api, {}

    def day(self, d):
        k = d[:7]
        if k not in self.m:
            r = self.api.get_scheduled_workouts(int(d[:4]), int(d[5:7]))
            if not isinstance(r, dict) or not isinstance(r.get("calendarItems"), list):
                raise RuntimeError("calendario")
            self.m[k] = r["calendarItems"]
        return [c for c in self.m[k] if c.get("itemType") == "workout" and (c.get("date") or "")[:10] == d]


def remove(api, w):
    try:
        api.delete_workout(w)
    except Exception as e:
        if "404" not in str(e):  # già tolto a mano: va bene così
            raise


def sync(api, want, done, now=lambda: int(time.time() * 1000)):
    n = {"scritti": 0, "tolti": 0, "invariati": 0, "saltati": 0, "errori": 0}
    cal, fresh = Cal(api), []
    for i in want.get("drop") or []:
        try:
            if (done.get(i) or {}).get("w"):
                remove(api, done[i]["w"])
            done.pop(i, None)
            n["tolti"] += 1
        except Exception as e:
            n["errori"] += 1
            note(f"non tolto ({type(e).__name__})", "warning")
    ours = {str(o.get("w")) for o in done.values() if o.get("w")}
    for x in want.get("items") or []:
        o = done.get(x["id"]) or {}
        if o.get("d") == x["d"] and o.get("sig") == x["sig"]:
            continue
        wid, step = None, "lettura calendario"
        try:
            here = cal.day(x["d"])
            if o.get("w") and o.get("sig") == x["sig"] and any(str(c.get("workoutId")) == str(o["w"]) for c in here):
                done[x["id"]] = {**o, "d": x["d"], "at": now()}  # l'hai spostato tu su Garmin: è già al suo posto
                n["invariati"] += 1
                continue
            if any(str(c.get("workoutId")) not in ours for c in here):
                if o.get("w"):
                    step = "rimozione"
                    remove(api, o["w"])
                done[x["id"]] = {"w": None, "d": x["d"], "sig": x["sig"], "at": now(), "skip": True}
                n["saltati"] += 1  # quel giorno c'è un allenamento di un'altra app: non lo copro
                continue
            if o.get("w"):
                step = "rimozione"
                remove(api, o["w"])
                done.pop(x["id"], None)
            step = "creazione"
            wid = api.upload_workout(build(x)).get("workoutId")
            if not wid:
                raise RuntimeError
            step = "data sul calendario"
            api.schedule_workout(wid, x["d"])
            done[x["id"]] = {"w": wid, "s": None, "d": x["d"], "sig": x["sig"], "at": now(), "seen": False}
            ours.add(str(wid))
            fresh.append(x["id"])
            n["scritti"] += 1
        except Exception as e:
            n["errori"] += 1
            note(f"non riuscito ({step}, {type(e).__name__})", "error")
            if wid and x["id"] not in done:  # creato ma senza data: tolgo solo quello appena creato da qui
                try:
                    api.delete_workout(wid)
                except Exception:
                    note("un allenamento creato è rimasto senza data", "warning")
        time.sleep(0.7)
    if fresh:  # rileggo una volta sola e segno quelli che si vedono davvero sul calendario
        time.sleep(3)
        cal = Cal(api)
        for i in fresh:
            try:
                hit = next((c for c in cal.day(done[i]["d"]) if str(c.get("workoutId")) == str(done[i]["w"])), None)
                done[i].update({"seen": bool(hit), "s": hit.get("id") if hit else None, "at": now()})
            except Exception:
                pass
    old = (datetime.date.today() - datetime.timedelta(days=90)).isoformat()
    for i in [k for k, o in done.items() if (o.get("d") or "") < old]:
        done.pop(i)
    n["riletti"] = sum(1 for i in fresh if done[i].get("seen"))
    return n


def courses(api, want, C, now=lambda: int(time.time() * 1000)):
    """🧭 Percorsi: crea solo quelli chiesti col pulsante e toglie solo i nostri. Un tentativo per richiesta, l'esito si vede nella pagina."""
    n = {"percorsi": 0, "errori": 0}
    for i in want.get("dropCourses") or []:
        try:
            api.delete_course((C.get(i) or {}).get("c"))
            C.pop(i, None)
        except Exception as e:
            if "404" in str(e):
                C.pop(i, None)
            else:
                n["errori"] += 1
                note(f"percorso non tolto ({type(e).__name__})", "warning")
    for x in want.get("courses") or []:
        step, cid = "lettura del file", None
        path = "percorso.gpx"
        try:
            pts = "".join(f'<trkpt lat="{p[0]}" lon="{p[1]}">' + (f"<ele>{p[2]}</ele>" if p[2] is not None else "") + "</trkpt>" for p in x["pts"])
            name = x["name"].replace("&", "e").replace("<", " ").replace(">", " ")[:80]
            open(path, "w").write(f'<?xml version="1.0" encoding="UTF-8"?><gpx version="1.1" creator="MOOT LAB" xmlns="http://www.topografix.com/GPX/1/1"><trk><name>{name}</name><trkseg>{pts}</trkseg></trk></gpx>')
            d = api.import_course(path)
            d = d if isinstance(d, dict) else d.json()
            if not d.get("geoPoints"):
                raise RuntimeError("vuoto")
            step = "salvataggio"
            P0 = d["geoPoints"][0]
            d.update({"courseName": name, "rulePK": 2, "coordinateSystem": d.get("coordinateSystem") or "WGS84", "sourceTypeId": d.get("sourceTypeId") or 3,
                      "activityTypePk": 1, "startPoint": d.get("startPoint") or P0, "openStreetMap": bool(d.get("openStreetMap")), "coursePoints": d.get("coursePoints") or []})
            r = api.create_course(d)
            r = r if isinstance(r, dict) else r.json()
            cid = r.get("courseId")
            if not cid:
                raise RuntimeError("senza id")
            step = "rilettura"
            api.get_course(cid)
            if x.get("old"):
                try:
                    api.delete_course(x["old"])
                except Exception:
                    pass
            C[x["id"]] = {"c": cid, "at": now()}
            n["percorsi"] += 1
        except Exception as e:
            C[x["id"]] = {"c": cid, "at": now(), "err": step}
            n["errori"] += 1
            code = getattr(getattr(e, "response", None), "status_code", "")
            note(f"percorso non riuscito ({step}, {type(e).__name__} {code})", "error")
        finally:
            if os.path.exists(path):
                os.remove(path)
    return n


def main():
    pushed = load("garmin_pushed")
    C = pushed.get("courses") or {}
    want, done = load("garmin_push"), pushed.get("items") or {}
    if want.get("ok") is not True:
        note("programma non letto: non tocco niente", "error")
        return 1
    if not want.get("todo"):
        note("già allineato")
        return 0
    from garminconnect import Garmin
    api = Garmin(os.environ["GARMIN_EMAIL"].strip(), os.environ["GARMIN_PASSWORD"].strip())
    try:
        api.login()
    except Exception as e:
        note("accesso non riuscito (" + type(e).__name__ + ")", "error")
        return 1
    n = sync(api, want, done)
    n2 = courses(api, want, C)
    json.dump({"at": int(time.time() * 1000), "items": done, "courses": C}, open(sys.argv[1], "w"))
    note(" · ".join(f"{k} {v}" for k, v in n.items()), "warning" if n["errori"] else "notice")
    if n2["percorsi"] or n2["errori"]:
        note(" · ".join(f"{k} {v}" for k, v in n2.items()))
    return 1 if n["errori"] else 0


if __name__ == "__main__":
    sys.exit(main())
