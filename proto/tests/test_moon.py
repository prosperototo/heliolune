import math
from datetime import datetime, timezone

import ephem
import pytest

from heliolune.moon import moon_position

UTC = timezone.utc
LAT, LON = 46.52, 8.10

CASES = [
    datetime(2025, 1, 13, 22, 0, tzinfo=UTC),
    datetime(2025, 1, 29, 12, 0, tzinfo=UTC),
    datetime(2025, 4, 5, 6, 30, tzinfo=UTC),
    datetime(2025, 6, 21, 12, 0, tzinfo=UTC),
    datetime(2025, 9, 1, 4, 0, tzinfo=UTC),
    datetime(2025, 12, 21, 12, 0, tzinfo=UTC),
]


def _angular_diff(a: float, b: float) -> float:
    diff = abs(a - b) % 360.0
    return min(diff, 360.0 - diff)


def _observer(dt):
    obs = ephem.Observer()
    obs.lat = str(LAT)
    obs.lon = str(LON)
    obs.elevation = 0.0
    obs.pressure = 0.0
    obs.date = dt
    return obs


@pytest.mark.parametrize("dt", CASES)
def test_geocentric_position_matches_pyephem(dt):
    reference = ephem.Moon(dt)
    mine = moon_position(dt, LAT, LON)
    ra_ref = math.degrees(float(reference.ra))
    dec_ref = math.degrees(float(reference.dec))
    assert _angular_diff(mine.ra_geocentric, ra_ref) < 0.3
    assert abs(mine.dec_geocentric - dec_ref) < 0.3


@pytest.mark.parametrize("dt", CASES)
def test_topocentric_position_matches_pyephem(dt):
    reference = ephem.Moon(_observer(dt))
    alt_ref = math.degrees(float(reference.alt))
    az_ref = math.degrees(float(reference.az))
    mine = moon_position(dt, LAT, LON)
    assert abs(mine.elevation - alt_ref) < 0.5
    if alt_ref < 85.0:
        assert _angular_diff(mine.azimuth, az_ref) < 0.5


@pytest.mark.parametrize("dt", CASES)
def test_illuminated_fraction_matches_pyephem(dt):
    reference = ephem.Moon(_observer(dt))
    mine = moon_position(dt, LAT, LON)
    assert abs(mine.illuminated_fraction - reference.phase / 100.0) < 0.02


def test_full_moon_january_2025():
    mine = moon_position(datetime(2025, 1, 13, 22, 27, tzinfo=UTC), LAT, LON)
    assert mine.illuminated_fraction > 0.98


def test_new_moon_january_2025():
    mine = moon_position(datetime(2025, 1, 29, 12, 36, tzinfo=UTC), LAT, LON)
    assert mine.illuminated_fraction < 0.02
