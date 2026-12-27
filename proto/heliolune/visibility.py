"""Daily sunshine and moonlight duration integration over a horizon profile."""
from dataclasses import dataclass
from datetime import date, datetime, time, timedelta, timezone

from .frames import refraction_correction
from .horizon import HorizonProfile
from .moon import moon_position
from .solar import solar_position


@dataclass
class StepRecord:
    time_utc: datetime
    sun_elevation: float
    sun_azimuth: float
    sun_visible: bool
    moon_elevation: float
    moon_azimuth: float
    moon_visible: bool
    moon_fraction: float


@dataclass
class DayLightResult:
    day: date
    latitude: float
    longitude: float
    step_seconds: float
    sunshine_minutes: float
    moon_visible_minutes: float
    moonlight_minutes: float
    records: list

    @property
    def sunrise_utc(self):
        visible = [r.time_utc for r in self.records if r.sun_visible]
        return min(visible) if visible else None

    @property
    def sunset_utc(self):
        visible = [r.time_utc for r in self.records if r.sun_visible]
        return max(visible) if visible else None


def daylight_for_date(
    profile: HorizonProfile,
    latitude: float,
    longitude: float,
    day: date,
    step_seconds: float = 60.0,
    observer_height_m: float = 0.0,
    include_semi_diameter: bool = True,
    moon_night_only: bool = True,
) -> DayLightResult:
    """Integrate visibility over one UTC day.

    An astre is visible when its apparent elevation (refraction + semi-diameter)
    exceeds the horizon angle at its azimuth. Moonlight is the visible time
    weighted by the illuminated fraction; with moon_night_only it only counts
    while the sun is below the astronomical horizon.
    """
    start = datetime.combine(day, time.min, tzinfo=timezone.utc)
    n_steps = int(86400 / step_seconds)
    minutes_per_step = step_seconds / 60.0
    records = []
    sunshine = 0.0
    moon_visible = 0.0
    moonlight = 0.0
    for i in range(n_steps):
        t = start + timedelta(seconds=i * step_seconds)
        sun = solar_position(t, latitude, longitude)
        sun_apparent = sun.elevation + refraction_correction(sun.elevation)
        if include_semi_diameter:
            sun_apparent += sun.semi_diameter
        sun_visible = bool(sun_apparent > float(profile.angle_at(sun.azimuth)))

        moon = moon_position(t, latitude, longitude, observer_height_m)
        moon_apparent = moon.elevation + refraction_correction(moon.elevation)
        if include_semi_diameter:
            moon_apparent += moon.semi_diameter
        moon_up = bool(moon_apparent > float(profile.angle_at(moon.azimuth)))

        if sun_visible:
            sunshine += minutes_per_step
        if moon_up:
            moon_visible += minutes_per_step
            sun_below_horizon = sun.elevation + refraction_correction(sun.elevation) < 0.0
            if not moon_night_only or sun_below_horizon:
                moonlight += minutes_per_step * moon.illuminated_fraction

        records.append(
            StepRecord(
                time_utc=t,
                sun_elevation=sun.elevation,
                sun_azimuth=sun.azimuth,
                sun_visible=sun_visible,
                moon_elevation=moon.elevation,
                moon_azimuth=moon.azimuth,
                moon_visible=moon_up,
                moon_fraction=moon.illuminated_fraction,
            )
        )
    return DayLightResult(
        day=day,
        latitude=latitude,
        longitude=longitude,
        step_seconds=step_seconds,
        sunshine_minutes=sunshine,
        moon_visible_minutes=moon_visible,
        moonlight_minutes=moonlight,
        records=records,
    )
