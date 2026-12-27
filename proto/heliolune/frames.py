"""Shared astronomical reference-frame helpers."""
import math
from datetime import datetime, timezone

EARTH_RADIUS_KM = 6378.137
EARTH_FLATTENING = 1 / 298.257223563


def julian_day(dt: datetime) -> float:
    if dt.tzinfo is None:
        dt = dt.replace(tzinfo=timezone.utc)
    return dt.astimezone(timezone.utc).timestamp() / 86400.0 + 2440587.5


def gmst_degrees(jd: float) -> float:
    """Greenwich mean sidereal time, in degrees."""
    T = (jd - 2451545.0) / 36525.0
    return (
        280.46061837
        + 360.98564736629 * (jd - 2451545.0)
        + 0.000387933 * T * T
        - T ** 3 / 38710000.0
    ) % 360.0


def ecliptic_to_equatorial(lon_deg: float, lat_deg: float, obliquity_deg: float):
    """Ecliptic of date to equatorial of date. Returns (RA, Dec) in degrees."""
    lon = math.radians(lon_deg)
    lat = math.radians(lat_deg)
    eps = math.radians(obliquity_deg)
    x = math.cos(lat) * math.cos(lon)
    y = math.cos(lat) * math.sin(lon)
    z = math.sin(lat)
    ye = y * math.cos(eps) - z * math.sin(eps)
    ze = y * math.sin(eps) + z * math.cos(eps)
    ra = math.degrees(math.atan2(ye, x)) % 360.0
    dec = math.degrees(math.atan2(ze, math.hypot(x, ye)))
    return ra, dec


def horizontal_from_equatorial(latitude_deg: float, hour_angle_deg: float, declination_deg: float):
    """Geometric elevation and azimuth (from north, clockwise), no refraction."""
    phi = math.radians(latitude_deg)
    dec = math.radians(declination_deg)
    ha = math.radians(hour_angle_deg)
    cos_zen = math.sin(phi) * math.sin(dec) + math.cos(phi) * math.cos(dec) * math.cos(ha)
    cos_zen = max(-1.0, min(1.0, cos_zen))
    elevation = 90.0 - math.degrees(math.acos(cos_zen))
    east = -math.cos(dec) * math.sin(ha)
    north = math.cos(phi) * math.sin(dec) - math.sin(phi) * math.cos(dec) * math.cos(ha)
    azimuth = math.degrees(math.atan2(east, north)) % 360.0
    return elevation, azimuth


def refraction_correction(elevation_deg: float) -> float:
    """Apparent elevation gain from atmospheric refraction (Saemundsson), degrees."""
    h = max(elevation_deg, -1.0)
    return 1.02 / math.tan(math.radians(h + 10.3 / (h + 5.11))) / 60.0
