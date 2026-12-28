"""⌚ Mette sul calendario Garmin gli allenamenti preparati da noi (letti dal database, chiave "garmin_push").
Tocca solo quelli creati da qui, segnati in "garmin_pushed". Repo PUBBLICO: nei log solo conteggi ed esiti.
Uso: python3 scripts/garmin_push.py <file.json>"""
import json, logging, os, sys, time, urllib.request

logging.disable(logging.CRITICAL)
OUT = sys.argv[1]
BASE = "https://mootlab-tv.mootlab.workers.dev/api/ext?name="


def note(m, kind="notice"):
    print(f"::{kind} title=Calendario Garmin::{m}")


def load(name):
    req = urllib.request.Request(BASE + name, headers={"X-App-Key": os.environ["APP_KEY"].strip(), "user-agent": "MootLab-GitHub"})
    return json.load(urllib.request.urlopen(req, timeout=30)) or {}


STEP = {"warmup": 1, "cooldown": 2, "interval": 3, "recovery": 4}


def build(x):
    steps = []
    for i, s in enumerate(x["steps"], 1):
        hr = s.get("lo") and s.get("hi")
        q = {"type": "ExecutableStepDTO", "stepOrder": i, "stepType": {"stepTypeId": STEP[s["k"]], "stepTypeKey": s["k"], "displayOrder": STEP[s["k"]]},
             "endCondition": {"conditionTypeId": 2, "conditionTypeKey": "time", "displayOrder": 2, "displayable": True}, "endConditionValue": float(s["sec"]),
             "targetType": {"workoutTargetTypeId": 4, "workoutTargetTypeKey": "heart.rate.zone", "displayOrder": 4} if hr else {"workoutTargetTypeId": 1, "workoutTargetTypeKey": "no.target", "displayOrder": 1}}
        if hr:
            q["targetValueOne"], q["targetValueTwo"] = float(s["lo"]), float(s["hi"])
        if s.get("t"):
            q["description"] = s["t"]
        steps.append(q)
    sport = {"sportTypeId": 1, "sportTypeKey": "running", "displayOrder": 1}
    return {"workoutName": x["title"], "description": x.get("desc") or "", "sportType": sport, "estimatedDurationInSecs": int(sum(s["sec"] for s in x["steps"])),
            "workoutSegments": [{"segmentOrder": 1, "sportType": sport, "workoutSteps": steps}]}


def month(api, d):
    """Allenamenti in calendario quel mese. None se la lettura non riesce."""
    r = api.get_scheduled_workouts(int(d[:4]), int(d[5:7]))
    return r.get("calendarItems") if isinstance(r, dict) else None


def main():
    todo, done = load("garmin_push").get("items") or [], load("garmin_pushed").get("items") or {}
    todo = [x for x in todo if x.get("id") and x["id"] not in done]
    if not todo:
        note("niente di nuovo da scrivere")
        return 0
    from garminconnect import Garmin
    api = Garmin(os.environ["GARMIN_EMAIL"].strip(), os.environ["GARMIN_PASSWORD"].strip())
    try:
        api.login()
    except Exception as e:
        note("accesso non riuscito (" + type(e).__name__ + ")", "error")
        return 1
    ok = 0
    for x in todo[:10]:
        wid, step = None, "lettura calendario"
        try:
            cal = month(api, x["d"])
            if cal is None:
                raise RuntimeError
            if any(c.get("itemType") == "workout" and (c.get("date") or "")[:10] == x["d"] for c in cal):
                note("quel giorno c'è già un allenamento: non scrivo niente", "warning")
                continue
            step = "creazione"
            wid = api.upload_workout(build(x)).get("workoutId")
            if not wid:
                raise RuntimeError
            step = "data sul calendario"
            api.schedule_workout(wid, x["d"])
            step = "rilettura"
            time.sleep(3)
            hit = next((c for c in month(api, x["d"]) or [] if str(c.get("workoutId")) == str(wid) and (c.get("date") or "")[:10] == x["d"]), None)
            det = api.get_workout_by_id(wid) or {}
            got = [s for g in det.get("workoutSegments") or [] for s in g.get("workoutSteps") or []]
            zones = sum(1 for s in got if (s.get("targetType") or {}).get("workoutTargetTypeKey") == "heart.rate.zone" and s.get("targetValueTwo"))
            done[x["id"]] = {"w": wid, "s": hit.get("id") if hit else None, "d": x["d"], "at": int(time.time() * 1000), "seen": bool(hit), "steps": len(got), "hr": zones}
            ok += 1
            note(f"scritto · riletto sul calendario: {'sì' if hit else 'no'} · fasi {len(got)} di {len(x['steps'])} · fasi con limite di battiti {zones}", "notice" if hit else "warning")
        except Exception as e:
            note(f"non riuscito ({step}, {type(e).__name__})", "error")
            if wid and x["id"] not in done:
                if step == "rilettura":
                    done[x["id"]] = {"w": wid, "s": None, "d": x["d"], "at": int(time.time() * 1000), "seen": False}
                else:  # creato ma senza data: tolgo solo quello appena creato da qui
                    try:
                        api.delete_workout(wid)
                    except Exception:
                        note("un allenamento creato è rimasto senza data", "warning")
        time.sleep(1)
    json.dump({"at": int(time.time() * 1000), "items": done}, open(OUT, "w"))
    return 0 if ok else 1


sys.exit(main())
