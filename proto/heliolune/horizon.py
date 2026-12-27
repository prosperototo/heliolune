"""Horizon profiles extracted from a DEM by ray marching."""
import math
from dataclasses import dataclass

import numpy as np

from .dem import DemGrid

EARTH_RADIUS_M = 6371000.0


@dataclass
class HorizonProfile:
    azimuths: np.ndarray
    angles: np.ndarray

    def angle_at(self, azimuth):
        """Interpolated horizon angle (degrees) at any azimuth."""
        az = np.asarray(azimuth, dtype=float) % 360.0
        step = float(self.azimuths[1] - self.azimuths[0])
        pos = (az - float(self.azimuths[0])) / step
        base = np.floor(pos)
        i0 = base.astype(int) % len(self.azimuths)
        i1 = (i0 + 1) % len(self.azimuths)
        frac = pos - base
        return self.angles[i0] * (1.0 - frac) + self.angles[i1] * frac


def compute_horizon_profile(
    dem: DemGrid,
    obs_x: float = 0.0,
    obs_y: float = 0.0,
    observer_height: float = 1.7,
    azimuth_step: float = 0.5,
    max_distance: float = 25000.0,
    refraction_coeff: float = 0.13,
    curvature: bool = True,
) -> HorizonProfile:
    """Max terrain elevation angle per azimuth bin, seen from the observer eye.

    Sight lines include earth curvature and a standard refraction coefficient
    (0.13). Rays leaving the grid contribute nothing; a fully unknown ray
    yields a 0 degree horizon.
    """
    n_bins = int(round(360.0 / azimuth_step))
    azimuths = (np.arange(n_bins) + 0.5) * azimuth_step
    step = max(dem.resolution / 2.0, 1.0)
    distances = np.arange(step, max_distance + step, step)
    if curvature:
        drop = distances ** 2 * (1.0 - refraction_coeff) / (2.0 * EARTH_RADIUS_M)
    else:
        drop = np.zeros_like(distances)
    eye = float(dem.height_at(obs_x, obs_y)) + observer_height
    angles = np.empty(n_bins)
    for k, az in enumerate(azimuths):
        rad = math.radians(float(az))
        xs = obs_x + distances * math.sin(rad)
        ys = obs_y + distances * math.cos(rad)
        h = dem.height_at(xs, ys)
        valid = ~np.isnan(h)
        if not valid.any():
            angles[k] = 0.0
            continue
        elev_angles = np.degrees(
            np.arctan2(h[valid] - eye - drop[valid], distances[valid])
        )
        angles[k] = float(elev_angles.max())
    return HorizonProfile(azimuths, angles)
