"""Garmin Connect → backend (D1, privato). Scarica i dati di salute degli ultimi giorni e li unisce allo storico.
Repo PUBBLICO: nei log solo conteggi ed esiti, MAI valori, nomi o errori con dettagli.
Serve: GARMIN_EMAIL, GARMIN_PASSWORD, APP_KEY (secrets GitHub).
Uso: python3 scripts/garmin.py <file.json>"""
import datetime, json, logging, os, sys, time, urllib.request

logging.disable(logging.CRITICAL)  # niente log della libreria nei log pubblici

OUT = sys.argv[1]
KEY = os.environ.get("GARMIN_KEY", "garmin_ext")  # garmin_ext = Cri, garmin2_ext = Giulia
URL = "https://mootlab-tv.mootlab.workers.dev/api/ext?name=" + KEY
KEEP = 400  # giorni di storico


def note(t, m):
    print(f"::notice title={t}::{m}")


def prev_history():
    try:
        req = urllib.request.Request(URL, headers={"X-App-Key": os.environ["APP_KEY"].strip(), "user-agent": "MootLab-GitHub"})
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
    for a in safe(api.get_activities_by_date, start, today.isoformat()) or []:
        acts[a.get("activityId")] = {k: v for k, v in {
            "id": a.get("activityId"), "name": a.get("activityName"), "type": g(a, "activityType", "typeKey"), "start": a.get("startTimeLocal"),
            "min": round((a.get("duration") or 0) / 60, 1), "km": round((a.get("distance") or 0) / 1000, 2) or None, "hr": a.get("averageHR"), "hrMax": a.get("maxHR"),
            "kcal": a.get("calories"), "elev": a.get("elevationGain"), "te": a.get("aerobicTrainingEffect"), "teAn": a.get("anaerobicTrainingEffect"),
            "load": a.get("activityTrainingLoad"), "z": [round((a.get(f"hrTimeInZone_{z}") or 0) / 60, 1) for z in range(1, 6)]}.items() if v not in (None, "", 0)}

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
        "loadAerobicLow": lb.get("monthlyLoadAerobicLow"), "loadAerobicHigh": lb.get("monthlyLoadAerobicHigh"), "loadAnaerobic": lb.get("monthlyLoadAnaerobic"),
    }.items() if v is not None}

    cut = (today - datetime.timedelta(days=KEEP)).isoformat()
    out = {"at": int(time.time() * 1000), "profile": profile,
           "days": sorted([x for x in days.values() if x["date"] >= cut], key=lambda x: x["date"]),
           "weights": sorted([w for w in weights.values() if w["date"] >= cut], key=lambda x: x["date"]),
           "activities": sorted([a for a in acts.values() if (a.get("start") or "") >= cut], key=lambda x: x.get("start") or "")[-300:]}
    json.dump(out, open(OUT, "w"))
    note("Garmin", f"giorni aggiornati {n}, storico {len(out['days'])} giorni, pesate {len(out['weights'])}, attività {len(out['activities'])}")
    return 0


if __name__ == "__main__":
    sys.exit(main())
