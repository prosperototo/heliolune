import numpy as np

from heliolune.dem import flat_dem, gaussian_mountain_dem
from heliolune.horizon import compute_horizon_profile


def test_flat_dem_horizon_near_zero():
    dem = flat_dem(height=500.0)
    profile = compute_horizon_profile(dem, max_distance=20000.0)
    assert np.all(np.abs(profile.angles) < 0.1)


def test_eastern_mountain_blocks_east_only():
    dem = gaussian_mountain_dem(base=500.0, peak_height=2000.0, peak_x=5000.0, peak_y=0.0,
                                sigma=1000.0)
    profile = compute_horizon_profile(dem)
    east = float(profile.angle_at(90.0))
    west = float(profile.angle_at(270.0))
    assert 5.0 < east < 30.0
    assert abs(west) < 0.1
    best_azimuth = float(profile.azimuths[int(np.argmax(profile.angles))])
    assert abs(best_azimuth - 90.0) < 15.0


def test_northern_mountain_profile_is_symmetric():
    dem = gaussian_mountain_dem(base=500.0, peak_height=2000.0, peak_x=0.0, peak_y=5000.0,
                                sigma=1000.0)
    profile = compute_horizon_profile(dem)
    for az in (10.0, 30.0, 60.0, 120.0):
        assert abs(float(profile.angle_at(az)) - float(profile.angle_at(360.0 - az))) < 1e-6
    assert float(profile.angle_at(0.0)) > 5.0
    assert abs(float(profile.angle_at(180.0))) < 0.1


def test_observer_height_lowers_nearby_terrain():
    dem = flat_dem(height=500.0)
    low = compute_horizon_profile(dem, observer_height=1.7, max_distance=20000.0)
    high = compute_horizon_profile(dem, observer_height=100.0, max_distance=20000.0)
    assert float(np.max(high.angles)) <= float(np.max(low.angles)) + 1e-9
