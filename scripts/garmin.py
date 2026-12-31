"""Garmin Connect → backend (D1, privato). Scarica i dati di salute degli ultimi giorni e li unisce allo storico.
Repo PUBBLICO: nei log solo conteggi ed esiti, MAI valori, nomi o errori con dettagli.
Serve: GARMIN_EMAIL, GARMIN_PASSWORD, APP_KEY (secrets GitHub).
Uso: python3 scripts/garmin.py <file.json>"""
import datetime, json, logging, os, sys, time, urllib.request
from track import track

logging.disable(logging.CRITICAL)  # niente log della libreria nei log pubblici

OUT = sys.argv[1]
OUT_ACTS = sys.argv[2] if len(sys.argv) > 2 else None  # dettaglio completo delle ultime 2 attività
OUT_RUNS = sys.argv[3] if len(sys.argv) > 3 else None
KEY = os.environ.get("GARMIN_KEY", "garmin_ext")  # garmin_ext = Cri, garmin2_ext = Giulia
URL = "https://mootlab-tv.mootlab.workers.dev/api/ext?name=" + KEY
URL_RUNS = "https://mootlab-tv.mootlab.workers.dev/api/ext?name=" + KEY.replace("_ext", "_runs_ext")
URL_ACTS = "https://mootlab-tv.mootlab.workers.dev/api/ext?name=" + KEY.replace("_ext", "_acts_ext")
OUT_LIFE = sys.argv[4] if len(sys.argv) > 4 else None  # tutta la storia delle attività, solo righe riassuntive
URL_LIFE = "https://mootlab-tv.mootlab.workers.dev/api/ext?name=" + KEY.replace("_ext", "_life_ext")
TRACKS = []  # piste già riconosciute: centro e orientamento
RUN_V = 3  # aumenta quando cambia il formato dei dettagli: le attività già salvate vengono riscaricate poche alla volta
KEEP = 400  # giorni di storico


def note(t, m):
    print(f"::notice title={t}::{m}")


def shoe_history(api):
    """👟 Tutte le scarpe registrate, anche ritirate, con le attività fatte con ognuna."""
    pk = g(safe(api.get_user_profile), "id") or g(safe(api.get_device_last_used), "userProfileNumber")
    out = []
    for x in (safe(api.get_gear, pk) or []) if pk else []:
        if "shoe" not in str(x.get("gearTypeName") or "").lower() or not x.get("uuid"):
            continue
        st = safe(api.get_gear_stats, x["uuid"]) or {}
        ids = [a["activityId"] for a in (safe(api.get_gear_activities, x["uuid"]) or []) if isinstance(a, dict) and a.get("activityId")]
        out.append({"n": x.get("displayName") or x.get("customMakeModel") or "Scarpa", "model": x.get("customMakeModel") or "", "off": str(x.get("gearStatusName") or "").lower() == "retired",
                    "from": (x.get("dateBegin") or "")[:10], "km": round((st.get("totalDistance") or 0) / 1000, 1), "max": round((x.get("maximumMeters") or 0) / 1000) or None, "ids": ids})
        time.sleep(0.5)
    return out


def prev_history(url=None):
    try:
        req = urllib.request.Request(url or URL, headers={"X-App-Key": os.environ["APP_KEY"].strip(), "user-agent": "MootLab-GitHub"})
        return json.load(urllib.request.urlopen(req, timeout=30)) or {}
    except Exception:
        return {}


def g(o, *path, default=None):
    for p in path:
        if isinstance(o, list):
            o = o[p] if isinstance(p, int) and len(o) > p else None
        elif isinstance(o, dict):
            o = o.get(p)
        else:
            return default
        if o is None:
            return default
    return o


def safe(fn, *a):
    try:
        return fn(*a)
    except Exception:
        return None


def hhmm(ts):
    """timestamp locale in ms → 'HH:MM'"""
    if not ts:
        return None
    return datetime.datetime.utcfromtimestamp(ts / 1000).strftime("%H:%M")


def day(api, d):
    s = safe(api.get_stats, d) or {}
    hrv = g(safe(api.get_hrv_data, d), "hrvSummary") or {}
    sl = safe(api.get_sleep_data, d) or {}
    dto = sl.get("dailySleepDTO") or {}
    tr = safe(api.get_training_readiness, d)
    tr = tr[0] if isinstance(tr, list) and tr else (tr if isinstance(tr, dict) else {})
    o = {
        "date": d,
        "rhr": s.get("restingHeartRate"), "hrMin": s.get("minHeartRate"), "hrMax": s.get("maxHeartRate"),
        "steps": s.get("totalSteps"), "stress": s.get("averageStressLevel"), "stressMax": s.get("maxStressLevel"),
        "restStress": round((s.get("restStressDuration") or 0) / 60) or None, "highStress": round((s.get("highStressDuration") or 0) / 60) or None,
        "bbHigh": s.get("bodyBatteryHighestValue"), "bbLow": s.get("bodyBatteryLowestValue"), "bbCharged": s.get("bodyBatteryChargedValue"), "bbDrained": s.get("bodyBatteryDrainedValue"),
        "modMin": s.get("moderateIntensityMinutes"), "vigMin": s.get("vigorousIntensityMinutes"),
        "kcal": s.get("totalKilocalories"), "activeKcal": s.get("activeKilocalories"), "floors": round(s.get("floorsAscended") or 0) or None,
        "spo2": s.get("averageSpo2"), "spo2Low": s.get("lowestSpo2"), "resp": s.get("avgWakingRespirationValue"),
        "sedentaryMin": round((s.get("sedentarySeconds") or 0) / 60) or None,
        "hrv": hrv.get("lastNightAvg"), "hrv5": hrv.get("lastNight5MinHigh"), "hrvWeek": hrv.get("weeklyAvg"),
        "hrvLow": g(hrv, "baseline", "balancedLow"), "hrvHigh": g(hrv, "baseline", "balancedUpper"), "hrvStatus": hrv.get("status"),
        "sleepSec": dto.get("sleepTimeSeconds"), "deep": dto.get("deepSleepSeconds"), "light": dto.get("lightSleepSeconds"), "rem": dto.get("remSleepSeconds"), "awake": dto.get("awakeSleepSeconds"),
        "bed": hhmm(dto.get("sleepStartTimestampLocal")), "wake": hhmm(dto.get("sleepEndTimestampLocal")),
        "sleepScore": g(dto, "sleepScores", "overall", "value"), "sleepResp": dto.get("averageRespirationValue"), "sleepStress": dto.get("avgSleepStress"),
        "sleepHr": sl.get("restingHeartRate"),
        "ready": tr.get("score"), "readyLevel": tr.get("level"),
        "awakeCount": dto.get("awakeCount"),
    }
    # risvegli e battito della notte (utile per capire se qualcosa disturba il sonno, es. reflusso)
    try:
        off = (dto.get("sleepStartTimestampLocal") or 0) - (dto.get("sleepStartTimestampGMT") or 0)
        def gmt_ms(x):
            v = x.get("startGMT")
            if isinstance(v, (int, float)):
                return v
            return int(datetime.datetime.strptime(str(v)[:19], "%Y-%m-%dT%H:%M:%S").replace(tzinfo=datetime.timezone.utc).timestamp() * 1000)
        wakes = []
        for lv in sl.get("sleepLevels") or []:
            if (lv.get("activityLevel") or 0) >= 3:
                start = gmt_ms(lv) + off
                end = int(datetime.datetime.strptime(str(lv.get("endGMT"))[:19], "%Y-%m-%dT%H:%M:%S").replace(tzinfo=datetime.timezone.utc).timestamp() * 1000) + off
                if end - start >= 3 * 60000:  # risvegli di almeno 3 minuti
                    wakes.append([hhmm(start), round((end - start) / 60000)])
        if wakes:
            o["wakes"] = wakes[:8]
        hrs = [x for x in (sl.get("sleepHeartRate") or []) if x.get("value")]
        if hrs:
            pk = max(hrs, key=lambda x: x["value"])
            o["nightHrPeak"] = pk["value"]
            o["nightHrPeakAt"] = hhmm(gmt_ms(pk) + off)
            o["nightHrAvg"] = round(sum(x["value"] for x in hrs) / len(hrs))
    except Exception:
        pass
    return {k: v for k, v in o.items() if v is not None}


# ---------- dettaglio completo di un'attività (tutta la pagina statistiche di Garmin) ----------
def num_fields(o):
    """Tiene tutti i valori numerici/testuali semplici (niente liste e oggetti), così non perdo nessun dato."""
    return {k: v for k, v in (o or {}).items() if isinstance(v, (int, float, str, bool)) and v not in (None, "") and not k.lower().endswith(("uuid", "pk"))}


SERIES = {"directHeartRate": "hr", "directSpeed": "speed", "directElevation": "alt", "directRunCadence": "cad", "directDoubleCadence": "cad2",
          "directPower": "pow", "directVerticalOscillation": "vo", "directGroundContactTime": "gct", "directStrideLength": "stride",
          "directVerticalRatio": "vr", "sumDistance": "dist", "sumDuration": "t", "sumElapsedDuration": "te", "directAirTemperature": "temp",
          "directGradeAdjustedSpeed": "gap", "directRespirationRate": "resp", "directBodyBattery": "bb", "directPerformanceCondition": "pc",
          "directLatitude": "lat", "directLongitude": "lon",
          "directAvailableStamina": "sta", "directPotentialStamina": "pot", "directGroundContactBalanceLeft": "bal"}
FULL_V = 2  # aumenta quando si aggiungono dati: le attività già salvate vengono riscaricate


def athlete_before(api, start):
    """🧍 Com'era l'atleta prima dell'attività e cosa consiglia Garmin dopo (letture del giorno, non di oggi)."""
    d = start[:10]
    ts0 = start.replace(" ", "T")[:19]
    prev = (datetime.date.fromisoformat(d) - datetime.timedelta(days=1)).isoformat()
    b, after = {}, {}
    tr = safe(api.get_training_readiness, d)
    tr = sorted([x for x in (tr if isinstance(tr, list) else [tr]) if isinstance(x, dict) and x.get("timestampLocal")], key=lambda x: x["timestampLocal"])
    pre = [x for x in tr if x["timestampLocal"][:19] <= ts0]
    post = [x for x in tr if x["timestampLocal"][:19] > ts0]
    if pre:
        p = pre[-1]
        b.update({"ready": p.get("score"), "readyLevel": p.get("level"), "readyAt": p["timestampLocal"][11:16], "recMin": p.get("recoveryTime")})
    if post:
        after = {"recMin": post[0].get("recoveryTime"), "ready": post[0].get("score")}
    ts = safe(api.get_training_status, prev) or {}
    st = next(iter((g(ts, "mostRecentTrainingStatus", "latestTrainingStatusData") or {}).values()), {}) or {}
    b.update({"status": st.get("trainingStatusFeedbackPhrase") or st.get("trainingStatus"), "statusDay": prev, "acute": g(st, "acuteTrainingLoadDTO", "dailyTrainingLoadAcute"),
              "chronic": g(st, "acuteTrainingLoadDTO", "dailyTrainingLoadChronic"), "acwr": g(st, "acuteTrainingLoadDTO", "dailyAcuteChronicWorkloadRatio")})
    b["vo2"] = g(ts, "mostRecentVO2Max", "generic", "vo2MaxPreciseValue") or g(ts, "mostRecentVO2Max", "generic", "vo2MaxValue")
    clean = lambda o: {k: v for k, v in o.items() if v is not None}
    return clean(b), clean(after)


def best_efforts(rows, idx, kind):
    """⚡ Migliori sforzi continui dai dati pieni: velocità e potenza per durata, tempo migliore per distanza."""
    it, idd, ip = idx.get("sumDuration"), idx.get("sumDistance"), idx.get("directPower")
    if it is None or idd is None or "run" not in (kind or ""):
        return None
    P = [(r[it], r[idd], r[ip] if ip is not None and ip < len(r) else None) for r in rows if max(it, idd) < len(r) and isinstance(r[it], (int, float)) and isinstance(r[idd], (int, float))]
    P = [p for i, p in enumerate(P) if i == 0 or p[0] > P[i - 1][0]]
    if len(P) < 60:
        return None
    E = [0.0]  # lavoro accumulato, per la potenza media
    for a, b in zip(P, P[1:]):
        E.append(E[-1] + (b[2] or 0) * (b[0] - a[0]))
    v, w, d = {}, {}, {}
    for D in (30, 60, 180, 300, 600, 1200, 1800, 3600):
        j, bv, bw = 0, 0, 0
        for i in range(len(P)):
            while P[i][0] - P[j + 1][0] >= D if j + 1 < i else False:
                j += 1
            t = P[i][0] - P[j][0]
            if D <= t <= D * 1.15 + 4:
                s = (P[i][1] - P[j][1]) / t
                bv, bw = max(bv, s if s < 7.5 else 0), max(bw, (E[i] - E[j]) / t)
        if bv:
            v[str(D)] = round(bv, 3)
        if bw > 50:
            w[str(D)] = round(bw)
    for M in (400, 1000, 1609, 3000, 5000, 10000):
        j, bt = 0, None
        for i in range(len(P)):
            while j + 1 < i and P[i][1] - P[j + 1][1] >= M:
                j += 1
            m = P[i][1] - P[j][1]
            if M <= m <= M * 1.1 + 20:
                t = (P[i][0] - P[j][0]) * M / m
                bt = t if bt is None or t < bt else bt
        if bt and M / bt < 7.5:
            d[str(M)] = round(bt)
    return {k: x for k, x in (("v", v), ("w", w), ("d", d)) if x} or None


def activity_full(api, a):
    aid = a.get("activityId")
    out = {"id": aid, "name": a.get("activityName"), "type": g(a, "activityType", "typeKey"), "start": a.get("startTimeLocal"),
           "location": a.get("locationName"), "device": g(a, "deviceId") and None}
    det = safe(api.get_activity, aid) or {}
    out["summary"] = num_fields(det.get("summaryDTO") or {})
    out["meta"] = num_fields({**a, **{k: v for k, v in det.items() if not isinstance(v, (dict, list))}})
    out["location"] = out["location"] or det.get("locationName")
    sp = safe(api.get_activity_splits, aid) or {}
    out["laps"] = [num_fields(l) for l in (sp.get("lapDTOs") or [])][:120]
    tz = safe(api.get_activity_hr_in_timezones, aid) or []
    out["zones"] = [{"z": z.get("zoneNumber"), "sec": z.get("secsInZone"), "from": z.get("zoneLowBoundary")} for z in tz if isinstance(z, dict)]
    pz = safe(api.get_activity_power_in_timezones, aid) or []
    out["pzones"] = [{"z": z.get("zoneNumber"), "sec": z.get("secsInZone"), "from": z.get("zoneLowBoundary")} for z in pz if isinstance(z, dict)]
    w = safe(api.get_activity_weather, aid) or {}
    out["weather"] = {k: v for k, v in {"temp": w.get("temp"), "feels": w.get("apparentTemp"), "hum": w.get("relativeHumidity"), "wind": w.get("windSpeed"),
                                       "windDir": w.get("windDirectionCompassPoint"), "desc": g(w, "weatherTypeDTO", "desc")}.items() if v not in (None, "")}
    gear = []
    for gg in safe(api.get_activity_gear, aid) or []:
        st = safe(api.get_gear_stats, gg.get("uuid")) if gg.get("uuid") else {}
        gear.append({k: v for k, v in {"name": gg.get("displayName") or gg.get("customMakeModel"), "model": gg.get("customMakeModel"), "type": g(gg, "gearTypeName"),
                                       "totalKm": round((st or {}).get("totalDistance", 0) / 1000, 1) or None, "acts": (st or {}).get("totalActivities"),
                                       "maxKm": round((gg.get("maximumMeters") or 0) / 1000) or None}.items() if v})
    out["gear"] = gear
    # grafici: una serie per metrica, ridotta a ~1 punto ogni 10 secondi (max 900 punti)
    d = safe(api.get_activity_details, aid, 4000, 4000) or {}
    idx = {m.get("key"): m.get("metricsIndex") for m in (d.get("metricDescriptors") or [])}
    rows = [r.get("metrics") or [] for r in (d.get("activityDetailMetrics") or [])]
    if rows:
        out["best"] = best_efforts(rows, idx, out.get("type"))
        it, ia, io = idx.get("sumDuration"), idx.get("directLatitude"), idx.get("directLongitude")
        if "run" in (out.get("type") or "") and None not in (it, ia, io):
            try:
                out["trk"] = track([(r[it], r[ia], r[io]) for r in rows if max(it, ia, io) < len(r) and r[it] is not None], [l.get("duration") or 0 for l in out["laps"]], TRACKS)
            except Exception as e:
                note("Garmin", "conteggio giri di pista non riuscito (" + type(e).__name__ + ")")
        step = max(1, len(rows) // 900)
        rows = rows[::step]
        ser = {}
        for k, short in SERIES.items():
            i = idx.get(k)
            if i is None:
                continue
            vals = [(r[i] if i < len(r) else None) for r in rows]
            if any(v is not None for v in vals):
                ser[short] = [round(v, 5 if short in ("lat", "lon") else 2) if isinstance(v, (int, float)) else None for v in vals]
        out["series"] = ser
    return {k: v for k, v in out.items() if v not in (None, [], {})}


def compact(x):
    """🔎 Un'attività in formato leggero (circa 160 punti per grafico) per aprirla dall'elenco."""
    S = x.get("series") or {}
    n = len(S.get("dist") or S.get("hr") or [])
    st = max(1, -(-n // 160))
    pick = lambda v, d=1: [round(q, d) if isinstance(q, (int, float)) else None for q in v[::st]]
    c = {k: pick(S[k], d) for k, d in (("hr", 0), ("alt", 0), ("pow", 0), ("vo", 1), ("gct", 0), ("stride", 0), ("temp", 0), ("resp", 0), ("bb", 0), ("pc", 0)) if S.get(k)}
    if S.get("dist"):
        c["km"] = [round(q / 1000, 2) if isinstance(q, (int, float)) else None for q in S["dist"][::st]]
    if S.get("speed"):
        c["spd"] = pick(S["speed"], 2)
    cad = S.get("cad2") or S.get("cad")
    if cad:
        c["cad"] = [None if q is None else round(q * (2 if q < 120 and "run" in (x.get("type") or "") else 1)) for q in cad[::st]]
    path = [[a, o] for a, o in zip((S.get("lat") or [])[::st], (S.get("lon") or [])[::st]) if a is not None and o is not None]
    laps = [{k: round(l[k], 2) if isinstance(l[k], float) else l[k] for k in ("distance", "duration", "averageHR", "elevationGain", "averageRunCadence", "averagePower") if l.get(k) is not None} for l in (x.get("laps") or [])[:60]]
    su = x.get("summary") or {}
    more = {k: su.get(j) for k, j in (("vo2", "vO2MaxValue"), ("sweat", "waterEstimated"), ("bbDiff", "differenceBodyBattery"), ("stamina0", "beginPotentialStamina"), ("stamina1", "endPotentialStamina"), ("maxSpd", "maxSpeed"), ("steps", "steps"), ("tempAvg", "averageTemperature"), ("st0", "startStress"), ("st1", "endStress"), ("respAvg", "avgRespirationRate")) if su.get(j) is not None}
    return {k: v for k, v in {"chart": c, "path": path, "laps": laps, "zones": x.get("zones"), "weather": x.get("weather"), "gear": x.get("gear"), "more": more, "best": x.get("best"), "trk": x.get("trk"), "rv": RUN_V}.items() if v}


def plan_calendar(api, old, today):
    """🗓 Allenamenti in programma sul calendario Garmin (anche quelli scritti da Runna o altre app): questo mese e il prossimo."""
    first = today.replace(day=1)
    nxt = (first + datetime.timedelta(days=32)).replace(day=1)
    end = (nxt + datetime.timedelta(days=32)).replace(day=1) - datetime.timedelta(days=1)
    fn = getattr(api, "get_scheduled_workouts", None)
    raw = []
    for m in (first, nxt):
        r = safe(fn, m.year, m.month) if fn else None
        if not isinstance(r, dict) or not isinstance(r.get("calendarItems"), list):
            return old  # lettura non riuscita: tengo quello di prima, così non sparisce niente
        raw += r["calendarItems"]
    seen = {x.get("w"): x for x in ((old or {}).get("items") or []) if x.get("w")}
    items = {}
    for c in raw:
        if c.get("itemType") not in ("workout", "fbtAdaptiveWorkout") or not c.get("id") or not c.get("date"):
            continue
        w = c.get("workoutId")
        x = {"id": str(c["id"]), "w": w, "d": c["date"][:10], "t": (c.get("title") or "Allenamento")[:80], "s": c.get("sportTypeKey") or ""}
        prev = seen.get(w)
        if prev and prev.get("t") == x["t"]:
            x.update({k: prev[k] for k in ("km", "min", "n", "s") if prev.get(k)})
        elif w:
            det = safe(api.get_workout_by_id, w) or {}
            x["km"] = round((det.get("estimatedDistanceInMeters") or 0) / 1000, 1) or None
            x["min"] = round((det.get("estimatedDurationInSecs") or 0) / 60) or None
            x["n"] = " ".join((det.get("description") or "").split())[:200] or None
            x["s"] = g(det, "sportType", "sportTypeKey") or x["s"]
            time.sleep(0.4)
        items[x["id"]] = {k: v for k, v in x.items() if v not in (None, "")}
    return {"from": first.isoformat(), "to": end.isoformat(), "items": sorted(items.values(), key=lambda x: x["d"])[:200]}


def main():
    email, pw = os.environ.get("GARMIN_EMAIL", "").strip(), os.environ.get("GARMIN_PASSWORD", "").strip()
    if not email or not pw:
        note("Garmin", "credenziali non impostate: salto")
        return 0
    from garminconnect import Garmin
    api = Garmin(email, pw)
    try:
        api.login()
    except Exception as e:
        note("Garmin", "login non riuscito (" + type(e).__name__ + "): se hai la verifica in due passaggi va spenta per questo collegamento")
        return 1

    old = prev_history()
    days = {x["date"]: x for x in (old.get("days") or []) if x.get("date")}
    today = datetime.date.today()
    back = 10 if len(days) > 30 else 90  # primo giro: 3 mesi di storico
    n = 0
    for i in range(back):
        d = (today - datetime.timedelta(days=i)).isoformat()
        x = day(api, d)
        if len(x) > 1:
            days[d] = {**days.get(d, {}), **x}
            n += 1
        time.sleep(0.6)

    # peso e composizione corporea
    start = (today - datetime.timedelta(days=back + 5)).isoformat()
    bc = safe(api.get_body_composition, start, today.isoformat()) or {}
    weights = {w["date"]: w for w in (old.get("weights") or [])}
    for w in bc.get("dateWeightList") or []:
        d = w.get("calendarDate")
        if d and w.get("weight"):
            weights[d] = {k: v for k, v in {"date": d, "kg": round(w["weight"] / 1000, 2), "bmi": w.get("bmi"), "fat": w.get("bodyFat"), "muscle": round((w.get("muscleMass") or 0) / 1000, 1) or None, "water": w.get("bodyWater")}.items() if v}

    # attività (corsa, bici, palestra, camminata, escursione…)
    acts = {a["id"]: a for a in (old.get("activities") or [])}
    # la prima volta riprendo 4 mesi di attività per avere anche andatura, cadenza e potenza delle vecchie
    astart = start if any("spd" in x or "cad" in x for x in acts.values()) else (today - datetime.timedelta(days=120)).isoformat()
    for a in safe(api.get_activities_by_date, astart, today.isoformat()) or []:
        acts[a.get("activityId")] = {k: v for k, v in {
            "id": a.get("activityId"), "name": a.get("activityName"), "type": g(a, "activityType", "typeKey"), "start": a.get("startTimeLocal"),
            "min": round((a.get("duration") or 0) / 60, 1), "km": round((a.get("distance") or 0) / 1000, 2) or None, "hr": a.get("averageHR"), "hrMax": a.get("maxHR"),
            "kcal": a.get("calories"), "elev": a.get("elevationGain"), "te": a.get("aerobicTrainingEffect"), "teAn": a.get("anaerobicTrainingEffect"),
            "load": a.get("activityTrainingLoad"), "z": [round((a.get(f"hrTimeInZone_{z}") or 0) / 60, 1) for z in range(1, 6)],
            # 🏅 profilo atleta: andatura e tecnica di corsa, potenza, quota
            "spd": round(a["averageSpeed"], 3) if a.get("averageSpeed") else None,
            "cad": round(a.get("averageRunningCadenceInStepsPerMinute") or a.get("averageBikingCadenceInRevPerMinute") or 0) or None,
            "stride": round(a["avgStrideLength"]) if a.get("avgStrideLength") else None,
            "gct": round(a["avgGroundContactTime"]) if a.get("avgGroundContactTime") else None,
            "vo": round(a["avgVerticalOscillation"], 1) if a.get("avgVerticalOscillation") else None,
            "vr": round(a["avgVerticalRatio"], 1) if a.get("avgVerticalRatio") else None,
            "pw": round(a["avgPower"]) if a.get("avgPower") else None, "np": round(a["normPower"]) if a.get("normPower") else None,
            "loss": a.get("elevationLoss"), "altMax": a.get("maxElevation"),
            "label": a.get("trainingEffectLabel"), "vo2a": a.get("vO2MaxValue"),
            "sets": (acts.get(a.get("activityId")) or {}).get("sets")}.items() if v not in (None, "", 0)}
        # 🏋️ palestra: esercizi, serie, ripetizioni e carichi (solo la prima volta per ogni seduta)
        x = acts[a.get("activityId")]
        if "strength" in (x.get("type") or "") and "sets" not in x and hasattr(api, "get_activity_exercise_sets"):
            es = safe(api.get_activity_exercise_sets, a.get("activityId")) or {}
            agg = {}
            for st_ in es.get("exerciseSets") or []:
                if st_.get("setType") != "ACTIVE":
                    continue
                ex = (st_.get("exercises") or [{}])[0]
                name = (ex.get("name") or ex.get("category") or "ALTRO").replace("_", " ").lower()
                cat = (ex.get("category") or "").replace("_", " ").lower()
                k = agg.setdefault(name, {"ex": name, "cat": cat, "sets": 0, "reps": 0, "kg": 0})
                k["sets"] += 1
                k["reps"] += st_.get("repetitionCount") or 0
                k["kg"] = max(k["kg"], round((st_.get("weight") or 0) / 1000, 1))
            x["sets"] = list(agg.values())[:20] or [{"ex": "nessun esercizio registrato", "sets": 0}]
            time.sleep(0.5)

    # profilo, VO2max, età fitness, stato allenamento
    prof = g(safe(api.get_userprofile_settings), "userData") or g(safe(api.get_user_profile), "userData") or {}
    if not prof.get("height"):
        prof = {**prof, **(g(safe(api.get_user_profile), "userData") or {})}
    t = today.isoformat()
    mm = safe(api.get_max_metrics, t)
    mm = mm[0] if isinstance(mm, list) and mm else (mm or {})
    fa = safe(api.get_fitnessage_data, t) or {}
    ts = safe(api.get_training_status, t) or {}
    st = next(iter((g(ts, "mostRecentTrainingStatus", "latestTrainingStatusData") or {}).values()), {}) or {}
    lb = next(iter((g(ts, "mostRecentTrainingLoadBalance", "metricsTrainingLoadBalanceDTOMap") or {}).values()), {}) or {}
    rp = safe(api.get_race_predictions) or {}
    if isinstance(rp, list):
        rp = rp[-1] if rp else {}
    # 🏅 punteggi Garmin di resistenza e salite, soglia, record personali (se la libreria li offre)
    def opt(name, *a):
        fn = getattr(api, name, None)
        return safe(fn, *a) if fn else None
    d28 = (today - datetime.timedelta(days=28)).isoformat()
    es_ = opt("get_endurance_score", d28, t) or {}
    hs_ = opt("get_hill_score", d28, t) or {}
    lt_ = opt("get_lactate_threshold") or {}
    prs = opt("get_personal_record") or []
    rec = []
    for r_ in prs if isinstance(prs, list) else []:
        if r_.get("typeId") in (1, 2, 3, 4, 5, 6, 7, 8) and r_.get("value"):
            rec.append({"t": r_["typeId"], "v": round(r_["value"], 1), "d": (r_.get("actStartDateTimeInGMTFormatted") or r_.get("prStartTimeGmtFormatted") or "")[:10], "id": r_.get("activityId")})
    extra = {k: v for k, v in {
        "endurance": g(es_, "overallScore") or g(es_, "enduranceScoreDTO", "overallScore"),
        "enduranceCls": g(es_, "enduranceScoreDTO", "classification") or g(es_, "classification"),
        "hill": g(hs_, "overallScore") or g(hs_, "hillScoreDTOList", 0, "overallScore"),
        "hillStr": g(hs_, "strengthScore") or g(hs_, "hillScoreDTOList", 0, "strengthScore"),
        "hillEnd": g(hs_, "enduranceScore") or g(hs_, "hillScoreDTOList", 0, "enduranceScore"),
        "ltSpeed": g(lt_, "speed_and_heart_rate", "speed") or prof.get("lactateThresholdSpeed"),
        "ltHr": g(lt_, "speed_and_heart_rate", "heartRate"),
        "ftp": g(lt_, "power", "functionalThresholdPower") or prof.get("functionalThresholdPower"),
        "maxHr": prof.get("maxHeartRate") or None,
        "records": rec or None,
    }.items() if v not in (None, "", 0)}
    # 🌡 acclimatazione a caldo e quota (Fenix 7): se l'orologio non la dà ancora, resta vuota
    ac = opt("get_heat_altitude_acclimation", t)
    ac = (ac[-1] if ac else {}) if isinstance(ac, list) else (ac or {})
    ac = ac.get("heatAltitudeAcclimationDTO") or ac.get("heatAltitudeAcclimation") or ac
    if not any(ac.get(k) is not None for k in ("heatAcclimationPercentage", "altitudeAcclimation")):
        ac = g(ts, "mostRecentVO2Max", "heatAltitudeAcclimation") or {}
    acc = {k: v for k, v in {
        "d": ac.get("calendarDate") or ac.get("heatAltitudeAcclimationDate") or ac.get("altitudeAcclimationDate"),
        "heat": ac.get("heatAcclimationPercentage"), "heatPrev": ac.get("previousHeatAcclimationPercentage"), "heatTrend": ac.get("heatTrend"),
        "alt": ac.get("altitudeAcclimation"), "altPrev": ac.get("previousAltitudeAcclimation"), "altTrend": ac.get("altitudeTrend"),
        "cur": ac.get("currentAltitude"),
    }.items() if v is not None}
    print("acclimatazione: campi trovati", sorted(acc))
    birth = prof.get("birthDate")
    age = None
    if birth:
        b = datetime.date.fromisoformat(birth[:10])
        age = today.year - b.year - ((today.month, today.day) < (b.month, b.day))
    profile = {k: v for k, v in {
        "age": age, "sex": prof.get("gender"), "heightCm": round(prof["height"]) if prof.get("height") else (old.get("profile") or {}).get("heightCm"),
        "vo2": g(mm, "generic", "vo2MaxPreciseValue") or g(mm, "generic", "vo2MaxValue") or prof.get("vo2MaxRunning"),
        "vo2Bike": g(mm, "cycling", "vo2MaxValue"),
        "fitnessAge": fa.get("fitnessAge"), "lthr": prof.get("lactateThresholdHeartRate"),
        "trainStatus": st.get("trainingStatusFeedbackPhrase") or st.get("trainingStatus"),
        "acute": g(st, "acuteTrainingLoadDTO", "dailyTrainingLoadAcute"), "chronic": g(st, "acuteTrainingLoadDTO", "dailyTrainingLoadChronic"),
        "acwr": g(st, "acuteTrainingLoadDTO", "dailyAcuteChronicWorkloadRatio"),
        "pred": {k: v for k, v in {"5k": g(rp, "time5K"), "10k": g(rp, "time10K"), "half": g(rp, "timeHalfMarathon"), "full": g(rp, "timeMarathon")}.items() if v},
        **extra, "acc": acc or None,
        "loadAerobicLow": lb.get("monthlyLoadAerobicLow"), "loadAerobicHigh": lb.get("monthlyLoadAerobicHigh"), "loadAnaerobic": lb.get("monthlyLoadAnaerobic"),
    }.items() if v is not None}

    # 📋 le ultime 2 attività, complete (solo se sono cambiate, per non stressare Garmin)
    if OUT_ACTS:
        last = sorted(safe(api.get_activities, 0, 2) or [], key=lambda x: x.get("startTimeLocal") or "", reverse=True)[:2]
        prev = prev_history(URL_ACTS)
        have = {x.get("id"): x for x in (prev.get("list") or [])}
        lst, changed = [], False
        for a in last:
            aid = a.get("activityId")
            x = have.get(aid)
            if not (x and x.get("summary") and x.get("v") == FULL_V):
                x = {**activity_full(api, a), "v": FULL_V}
                changed = True
            # il recupero consigliato può arrivare più tardi: riprovo per un giorno
            if "before" not in x or ("recMin" not in (x.get("after") or {}) and (x.get("start") or "") > (datetime.datetime.now() - datetime.timedelta(hours=26)).isoformat(" ")):
                bf, af = athlete_before(api, x.get("start") or a.get("startTimeLocal"))
                if bf != x.get("before") or af != (x.get("after") or {}):
                    x = {**x, "before": bf, "after": af}
                    changed = True
            lst.append(x)
            time.sleep(0.5)
        if lst and [x.get("id") for x in lst] != [x.get("id") for x in (prev.get("list") or [])] or (lst and changed):
            json.dump({"at": int(time.time() * 1000), "list": lst}, open(OUT_ACTS, "w"))
            note("Garmin", f"dettaglio attività aggiornato ({len(lst)})")

    # 🔎 dettagli delle ultime 50 attività: pochi alla volta, per non stressare Garmin
    if OUT_RUNS:
        pr = (prev_history(URL_RUNS).get("list")) or {}
        TRACKS[:] = [x["trk"]["c"] for x in sorted((v for v in pr.values() if (v or {}).get("trk")), key=lambda v: -v["trk"]["n"])][:6]
        want = [a for a in sorted(acts.values(), key=lambda q: q.get("start") or "", reverse=True) if (a.get("min") or 0) >= (3 if any(k in (a.get("type") or "") for k in ("breath", "yoga", "medit", "pilates")) else 6)][:50]
        # prima le nuove, poi (poche alla volta) le corse salvate con un formato vecchio
        todo = [a for a in want if str(a["id"]) not in pr][:6]
        if len(todo) < 6 and KEY == "garmin_ext":
            todo += [a for a in want if str(a["id"]) in pr and "run" in (a.get("type") or "") and (pr[str(a["id"])] or {}).get("rv") != RUN_V][:8 - len(todo)]
        for a in todo:
            try:
                nu = compact(activity_full(api, {"activityId": a["id"], "activityName": a.get("name"), "activityType": {"typeKey": a.get("type")}, "startTimeLocal": a.get("start")}))
                old_ = pr.get(str(a["id"])) or {}
                if nu.get("chart") or not old_.get("chart"):  # se Garmin risponde a metà tengo quello che c'era
                    pr[str(a["id"])] = nu
            except Exception as e:
                note("Garmin", "dettaglio non riuscito (" + type(e).__name__ + ")")
            time.sleep(0.8)
        if todo:
            keep = {str(a["id"]) for a in want}
            json.dump({"at": int(time.time() * 1000), "list": {k: v for k, v in pr.items() if k in keep}}, open(OUT_RUNS, "w"))
            note("Garmin", f"attività apribili: {len(pr)} (nuove {len(todo)})")

    # 📜 tutta la storia: una riga per attività, riletta una volta a settimana (cento alla volta, poche richieste)
    if OUT_LIFE:
        lf = prev_history(URL_LIFE)
        if time.time() * 1000 - (lf.get("at") or 0) > 7 * 864e5 or "shoes" not in lf:
            life, ok = {}, True
            for st_ in range(0, 6000, 100):
                page = safe(api.get_activities, st_, 100)
                if not isinstance(page, list):
                    ok = False
                    break
                for a in page:
                    if not a.get("activityId") or not a.get("startTimeLocal"):
                        continue
                    r = lambda k, n=0: (round(a[k], n) if n else round(a[k])) if isinstance(a.get(k), (int, float)) else None
                    life[a["activityId"]] = {k: v for k, v in {"id": a["activityId"], "start": a["startTimeLocal"], "type": g(a, "activityType", "typeKey"), "name": (a.get("activityName") or "")[:60], "km": round((a.get("distance") or 0) / 1000, 2) or None, "min": round((a.get("duration") or 0) / 60, 1),
                        "hr": r("averageHR"), "hrMax": r("maxHR"), "elev": r("elevationGain"), "loss": r("elevationLoss"), "load": r("activityTrainingLoad"), "pw": r("avgPower"), "cad": r("averageRunningCadenceInStepsPerMinute"), "gct": r("avgGroundContactTime"), "vo": r("avgVerticalOscillation", 1), "stride": r("avgStrideLength"), "vo2a": a.get("vO2MaxValue")}.items() if v not in (None, "", 0)}
                if len(page) < 100:
                    break
                time.sleep(0.8)
            if ok and len(life) >= len(lf.get("list") or []) * 0.9:
                json.dump({"at": int(time.time() * 1000), "shoes": shoe_history(api) or lf.get("shoes") or [], "list": sorted(life.values(), key=lambda x: x["start"])}, open(OUT_LIFE, "w"))
                note("Garmin", f"storia attività: {len(life)}")

    cut = (today - datetime.timedelta(days=KEEP)).isoformat()
    cal = plan_calendar(api, old.get("calendar"), today)
    out = {"at": int(time.time() * 1000), "profile": profile, "calendar": cal,
           "days": sorted([x for x in days.values() if x["date"] >= cut], key=lambda x: x["date"]),
           "weights": sorted([w for w in weights.values() if w["date"] >= cut], key=lambda x: x["date"]),
           "activities": sorted([a for a in acts.values() if (a.get("start") or "") >= cut], key=lambda x: x.get("start") or "")[-300:]}
    json.dump(out, open(OUT, "w"))
    note("Garmin", f"giorni aggiornati {n}, storico {len(out['days'])} giorni, pesate {len(out['weights'])}, attività {len(out['activities'])}, in programma {len((cal or {}).get('items') or [])}")
    return 0


if __name__ == "__main__":
    sys.exit(main())
