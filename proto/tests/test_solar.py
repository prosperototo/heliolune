from datetime import datetime, timezone

import pytest
from astral import Observer
from astral.sun import azimuth as astral_azimuth
from astral.sun import elevation as astral_elevation

from heliolune.frames import refraction_correction
from heliolune.solar import solar_position

UTC = timezone.utc

CASES = [
    (46.52, 8.10, datetime(2025, 6, 21, 12, 0, tzinfo=UTC)),
    (46.52, 8.10, datetime(2025, 12, 21, 12, 0, tzinfo=UTC)),
    (46.52, 8.10, datetime(2025, 4, 5, 6, 30, tzinfo=UTC)),
    (0.0, 0.0, datetime(2025, 3, 20, 12, 0, tzinfo=UTC)),
    (-33.87, 151.21, datetime(2025, 1, 15, 3, 0, tzinfo=UTC)),
    (64.84, -147.72, datetime(2025, 7, 1, 20, 0, tzinfo=UTC)),
    (1.35, 103.82, datetime(2025, 9, 1, 4, 0, tzinfo=UTC)),
]


@pytest.mark.parametrize("lat,lon,dt", CASES)
def test_elevation_matches_astral(lat, lon, dt):
    expected = astral_elevation(Observer(lat, lon), dt)
    geometric = solar_position(dt, lat, lon).elevation
    apparent = geometric + refraction_correction(geometric)
    assert abs(apparent - expected) < 0.02


@pytest.mark.parametrize("lat,lon,dt", CASES)
def test_azimuth_matches_astral(lat, lon, dt):
    position = solar_position(dt, lat, lon)
    if position.elevation > 85.0:
        pytest.skip("azimuth ill-defined near zenith")
    expected = astral_azimuth(Observer(lat, lon), dt)
    diff = abs(position.azimuth - expected) % 360.0
    diff = min(diff, 360.0 - diff)
    assert diff < 0.1


def test_solstice_declinations():
    june = solar_position(datetime(2025, 6, 21, 12, 0, tzinfo=UTC), 0.0, 0.0).declination
    december = solar_position(datetime(2025, 12, 21, 12, 0, tzinfo=UTC), 0.0, 0.0).declination
    assert abs(june - 23.44) < 0.1
    assert abs(december + 23.44) < 0.1


def test_equinox_declination_near_zero():
    decl = solar_position(datetime(2025, 3, 20, 12, 0, tzinfo=UTC), 0.0, 0.0).declination
    assert abs(decl) < 0.2
