from datetime import date, timezone

import pytest
from astral import Observer
from astral.sun import sun

from heliolune.dem import flat_dem, gaussian_mountain_dem
from heliolune.horizon import compute_horizon_profile
from heliolune.visibility import daylight_for_date

FLAT_PROFILE = compute_horizon_profile(flat_dem(), max_distance=20000.0)

CASES = [
    (46.52, 8.10, date(2025, 6, 21)),
    (46.52, 8.10, date(2025, 12, 21)),
    (1.35, 103.82, date(2025, 3, 20)),
    (-33.87, 151.21, date(2025, 1, 15)),
]


@pytest.mark.parametrize("lat,lon,day", CASES)
def test_flat_dem_daylight_matches_astral(lat, lon, day):
    result = daylight_for_date(FLAT_PROFILE, lat, lon, day, step_seconds=60.0)
    reference = sun(Observer(lat, lon), date=day, tzinfo=timezone.utc)
    expected_minutes = (
        (reference["sunset"] - reference["sunrise"]).total_seconds() / 60.0
    ) % 1440.0
    assert abs(result.sunshine_minutes - expected_minutes) < 5.0


def test_eastern_mountain_reduces_sunshine_and_delays_sunrise():
    day = date(2025, 6, 21)
    lat, lon = 46.52, 8.10
    flat = daylight_for_date(FLAT_PROFILE, lat, lon, day, step_seconds=60.0)
    profile = compute_horizon_profile(
        gaussian_mountain_dem(base=500.0, peak_height=2000.0, peak_x=5000.0, peak_y=0.0,
                              sigma=4000.0)
    )
    mountain = daylight_for_date(profile, lat, lon, day, step_seconds=60.0)
    assert mountain.sunshine_minutes < flat.sunshine_minutes - 15.0
    assert mountain.sunrise_utc > flat.sunrise_utc


def test_full_moon_night_has_significant_moonlight():
    result = daylight_for_date(FLAT_PROFILE, 46.52, 8.10, date(2025, 1, 13), step_seconds=60.0)
    assert 0.0 <= result.moonlight_minutes <= result.moon_visible_minutes <= 1440.0
    assert result.moonlight_minutes > 360.0


def test_new_moon_night_has_almost_no_moonlight():
    result = daylight_for_date(FLAT_PROFILE, 46.52, 8.10, date(2025, 1, 29), step_seconds=60.0)
    assert result.moonlight_minutes < 30.0
