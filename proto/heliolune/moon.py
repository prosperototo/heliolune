"""Moon position after Paul Schlyter's low-precision model (accuracy of a few
arcminutes), with topocentric parallax and illuminated fraction."""
import math
from dataclasses import dataclass
from datetime import datetime

from .frames import (
    EARTH_FLATTENING,
    EARTH_RADIUS_KM,
    ecliptic_to_equatorial,
    gmst_degrees,
    horizontal_from_equatorial,
    julian_day,
)
from .solar import AU_KM, solar_position

MOON_RADIUS_KM = 1737.4
EARTH_RADIUS_SCHLYTER_KM = 6378.14
MOON_INCLINATION_DEG = 5.1454


@dataclass
class MoonPosition:
    elevation: float
    azimuth: float
    distance_km: float
    illuminated_fraction: float
    phase_angle: float
    semi_diameter: float
    ra_geocentric: float
    dec_geocentric: float


def _sin(deg: float) -> float:
    return math.sin(math.radians(deg))


def _cos(deg: float) -> float:
    return math.cos(math.radians(deg))


def moon_geocentric_ecliptic(dt: datetime):
    """Geocentric ecliptic longitude, latitude (degrees) and distance (km)."""
    d = julian_day(dt) - 2451543.5
    N = 125.1228 - 0.0529538083 * d
    w = 318.0634 + 0.1643573223 * d
    Mm = (115.3654 + 13.0649929509 * d) % 360.0
    Ms = (356.0470 + 0.9856002585 * d) % 360.0
    ws = 282.9404 + 4.70935e-5 * d
    Ls = Ms + ws
    Lm = N + w + Mm
    D = Lm - Ls
    F = Lm - N

    e = 0.054900
    a = 60.2666
    E = Mm + math.degrees(e * _sin(Mm) * (1.0 + e * _cos(Mm)))
    for _ in range(10):
        delta = (E - math.degrees(e * _sin(E)) - Mm) / (1.0 - e * _cos(E))
        E -= delta
        if abs(delta) < 1e-10:
            break
    xv = a * (_cos(E) - e)
    yv = a * math.sqrt(1.0 - e * e) * _sin(E)
    v = math.degrees(math.atan2(yv, xv))
    r = math.hypot(xv, yv)

    lonecl = v + w
    xeclip = r * (_cos(N) * _cos(lonecl) - _sin(N) * _sin(lonecl) * _cos(MOON_INCLINATION_DEG))
    yeclip = r * (_sin(N) * _cos(lonecl) + _cos(N) * _sin(lonecl) * _cos(MOON_INCLINATION_DEG))
    zeclip = r * _sin(lonecl) * _sin(MOON_INCLINATION_DEG)
    lon = math.degrees(math.atan2(yeclip, xeclip))
    lat = math.degrees(math.atan2(zeclip, math.hypot(xeclip, yeclip)))

    lon += (
        -1.274 * _sin(Mm - 2 * D)
        + 0.658 * _sin(2 * D)
        - 0.186 * _sin(Ms)
        - 0.059 * _sin(2 * Mm - 2 * D)
        - 0.057 * _sin(Mm - 2 * D + Ms)
        + 0.053 * _sin(Mm + 2 * D)
        + 0.046 * _sin(2 * D - Ms)
        + 0.041 * _sin(Mm - Ms)
        - 0.035 * _sin(D)
        - 0.031 * _sin(Mm + Ms)
        - 0.015 * _sin(2 * F - 2 * D)
        + 0.011 * _sin(Mm - 4 * D)
    )
    lat += (
        -0.173 * _sin(F - 2 * D)
        - 0.055 * _sin(Mm - F - 2 * D)
        - 0.046 * _sin(Mm + F - 2 * D)
        + 0.033 * _sin(F + 2 * D)
        + 0.017 * _sin(2 * Mm + F)
    )
    r += -0.58 * _sin(Mm - 2 * D) - 0.46 * _sin(2 * D)

    return lon % 360.0, lat, r * EARTH_RADIUS_SCHLYTER_KM


def moon_position(
    dt: datetime, latitude: float, longitude: float, observer_height_m: float = 0.0
) -> MoonPosition:
    """Topocentric moon position; longitude positive east."""
    jd = julian_day(dt)
    lon_ecl, lat_ecl, dist_km = moon_geocentric_ecliptic(dt)
    d = jd - 2451543.5
    eps = 23.4393 - 3.563e-7 * d
    ra, dec = ecliptic_to_equatorial(lon_ecl, lat_ecl, eps)

    theta = math.radians((gmst_degrees(jd) + longitude) % 360.0)
    phi = math.radians(latitude)
    e2 = 2 * EARTH_FLATTENING - EARTH_FLATTENING ** 2
    h_km = observer_height_m / 1000.0
    prime_vertical = EARTH_RADIUS_KM / math.sqrt(1.0 - e2 * math.sin(phi) ** 2)
    obs = (
        (prime_vertical + h_km) * math.cos(phi) * math.cos(theta),
        (prime_vertical + h_km) * math.cos(phi) * math.sin(theta),
        (prime_vertical * (1.0 - e2) + h_km) * math.sin(phi),
    )
    ra_r = math.radians(ra)
    dec_r = math.radians(dec)
    moon_vec = (
        dist_km * math.cos(dec_r) * math.cos(ra_r),
        dist_km * math.cos(dec_r) * math.sin(ra_r),
        dist_km * math.sin(dec_r),
    )
    topo = tuple(m - o for m, o in zip(moon_vec, obs))
    dist_topo = math.sqrt(sum(c * c for c in topo))
    ra_t = math.degrees(math.atan2(topo[1], topo[0])) % 360.0
    dec_t = math.degrees(math.atan2(topo[2], math.hypot(topo[0], topo[1])))
    hour_angle = (math.degrees(theta) - ra_t + 180.0) % 360.0 - 180.0
    elevation, azimuth = horizontal_from_equatorial(latitude, hour_angle, dec_t)

    sun = solar_position(dt, latitude, longitude)
    sun_distance_km = sun.distance_au * AU_KM
    cos_psi = _cos(lat_ecl) * _cos(lon_ecl - sun.ecliptic_longitude)
    cos_psi = max(-1.0, min(1.0, cos_psi))
    sin_psi = math.sqrt(max(0.0, 1.0 - cos_psi * cos_psi))
    phase_angle = math.degrees(
        math.atan2(sun_distance_km * sin_psi, dist_km - sun_distance_km * cos_psi)
    )
    illuminated_fraction = (1.0 + _cos(phase_angle)) / 2.0
    semi_diameter = math.degrees(math.asin(MOON_RADIUS_KM / dist_topo))

    return MoonPosition(
        elevation=elevation,
        azimuth=azimuth,
        distance_km=dist_topo,
        illuminated_fraction=illuminated_fraction,
        phase_angle=phase_angle,
        semi_diameter=semi_diameter,
        ra_geocentric=ra,
        dec_geocentric=dec,
    )
