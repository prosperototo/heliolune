import numpy as np

from heliolune.dem import DemGrid, flat_dem


def test_bilinear_interpolation_and_bounds():
    dem = flat_dem(height=500.0, extent=1000.0, resolution=25.0)
    assert float(dem.height_at(0.0, 0.0)) == 500.0
    assert float(dem.height_at(12.5, -12.5)) == 500.0
    assert np.isnan(dem.height_at(100000.0, 0.0))


def test_ascii_grid_round_trip(tmp_path):
    dem = flat_dem(height=500.0, extent=1000.0, resolution=25.0)
    path = tmp_path / "sample.asc"
    with open(path, "w") as f:
        f.write(f"ncols {dem.ncols}\nnrows {dem.nrows}\n")
        f.write(f"xllcorner {dem.x0}\nyllcorner {dem.y0}\n")
        f.write(f"cellsize {dem.resolution}\nNODATA_value -9999\n")
        np.savetxt(f, dem.heights, fmt="%.1f")
    loaded = DemGrid.from_ascii_grid(str(path))
    assert loaded.ncols == dem.ncols
    assert loaded.nrows == dem.nrows
    assert loaded.resolution == dem.resolution
    assert loaded.x0 == dem.x0
    assert loaded.y0 == dem.y0
    assert float(loaded.height_at(0.0, 0.0)) == 500.0
