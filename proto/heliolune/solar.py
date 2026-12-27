"""Sun position after NOAA's general solar position calculations."""
import math
from dataclasses import dataclass
from datetime import datetime, timezone

from .frames import horizontal_from_equatorial, julian_day

SUN_RADIUS_KM = 696000.0
AU_KM = 149597870.7


@dataclass
class SolarPosition:
    elevation: float
    azimuth: float
    declination: float
    equation_of_time: float
    distance_au: float
    ecliptic_longitude: float
    semi_diameter: float


def solar_position(dt: datetime, latitude: float, longitude: float) -> SolarPosition:
    """Geometric (no refraction) sun position; longitude positive east."""
    jd = julian_day(dt)
    T = (jd - 2451545.0) / 36525.0
    L0 = (280.46646 + T * (36000.76983 + 0.0003032 * T)) % 360.0
    M = 357.52911 + T * (35999.05029 - 0.0001537 * T)
    e = 0.016708634 - T * (0.000042037 + 0.0000001267 * T)
    M_r = math.radians(M)
    C = (
        math.sin(M_r) * (1.914602 - T * (0.004817 + 0.000014 * T))
        + math.sin(2 * M_r) * (0.019993 - 0.000101 * T)
        + math.sin(3 * M_r) * 0.000289
    )
    true_long = L0 + C
    true_anomaly = M + C
    omega = 125.04 - 1934.136 * T
    lam = true_long - 0.00569 - 0.00478 * math.sin(math.radians(omega))
    e0 = 23.0 + (26.0 + (21.448 - T * (46.815 + T * (0.00059 - T * 0.001813))) / 60.0) / 60.0
    eps = e0 + 0.00256 * math.cos(math.radians(omega))
    decl = math.degrees(math.asin(math.sin(math.radians(eps)) * math.sin(math.radians(lam))))
    y = math.tan(math.radians(eps) / 2.0) ** 2
    L0_r = math.radians(L0)
    eot = 4.0 * math.degrees(
        y * math.sin(2 * L0_r)
        - 2.0 * e * math.sin(M_r)
        + 4.0 * e * y * math.sin(M_r) * math.cos(2 * L0_r)
        - 0.5 * y * y * math.sin(4 * L0_r)
        - 1.25 * e * e * math.sin(2 * M_r)
    )
    utc = dt.astimezone(timezone.utc)
    minutes_utc = (
        utc.hour * 60 + utc.minute + utc.second / 60.0 + utc.microsecond / 60000000.0
    )
    true_solar_time = (minutes_utc + eot + 4.0 * longitude) % 1440.0
    hour_angle = true_solar_time / 4.0 - 180.0
    if hour_angle < -180.0:
        hour_angle += 360.0
    elevation, azimuth = horizontal_from_equatorial(latitude, hour_angle, decl)
    distance_au = 1.000001018 * (1.0 - e * e) / (
        1.0 + e * math.cos(math.radians(true_anomaly))
    )
    semi_diameter = math.degrees(math.asin(SUN_RADIUS_KM / (distance_au * AU_KM)))
    return SolarPosition(
        elevation=elevation,
        azimuth=azimuth,
        declination=decl,
        equation_of_time=eot,
        distance_au=distance_au,
        ecliptic_longitude=lam % 360.0,
        semi_diameter=semi_diameter,
    )
