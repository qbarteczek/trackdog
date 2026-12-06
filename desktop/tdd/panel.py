"""Main screen rules (Panel.kt in the Android app), checked against shared/vectors.json ("panel").

Battery, temperature and satellites come from the last report that has them: firmware trk9 sends them in
every 10th report only. The data is live when the radio is connected and the last report is fresh; SNR
belongs to live reception, so it is not shown for old data.
"""
import math
from dataclasses import dataclass

FRESH_MS = 10 * 60_000
# a report stamped this much before the connection started still counts (tracker and computer clocks differ)
SKEW_MS = 2 * 60_000

LI_ION = [(4200, 100), (4100, 90), (4000, 79), (3900, 66), (3800, 51),
          (3700, 36), (3600, 21), (3500, 10), (3400, 4), (3300, 0)]


@dataclass
class Model:
    live: bool
    snr: float | None
    batt: object        # Report with the battery, or None
    batt_age: int | None    # ms; None = the battery is from the last report itself
    temp: object
    temp_age: int | None
    sats: object
    sats_age: int | None


def _age(rep, last, now):
    return None if rep is None or rep.time == last.time else now - rep.time


def build(last, batt, temp, sats, link_up, now):
    if last is None:
        return Model(False, None, None, None, None, None, None, None)
    live = bool(link_up) and now - last.time < FRESH_MS
    return Model(live, last.snr if live else None, batt, _age(batt, last, now), temp, _age(temp, last, now),
                 sats, _age(sats, last, now))


def visible_from(link_up, demo, session_start):
    """The main screen shows only reports of the current connection: none without a connection, none from an
    earlier one, none the radio kept in its queue from before. The oldest report time to show, None = nothing.
    session_start: when the connection to the radio chosen now began (ms, 0 = none)."""
    if demo:
        return 0
    if not link_up or session_start <= 0:
        return None
    return session_start - SKEW_MS


def li_ion_pct(mv):
    """rough charge of a single Li-ion cell (the companion radio's battery) from its voltage, the bridge's curve"""
    if mv >= LI_ION[0][0]:
        return 100
    for (v1, p1), (v2, p2) in zip(LI_ION, LI_ION[1:]):
        if mv >= v2:
            return int(math.floor(p2 + (p1 - p2) * (mv - v2) / (v1 - v2) + 0.5))
    return 0
