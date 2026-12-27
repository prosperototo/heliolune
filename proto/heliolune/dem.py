"""Digital elevation model grids in a local east/north metric frame (meters)."""
from dataclasses import dataclass

import numpy as np


@dataclass
class DemGrid:
    heights: np.ndarray
    resolution: float
    x0: float
    y0: float

    def __post_init__(self):
        self.heights = np.asarray(self.heights, dtype=float)
        if self.heights.ndim != 2:
            raise ValueError("heights must be a 2D array, row 0 = northernmost")

    @property
    def ncols(self) -> int:
        return self.heights.shape[1]

    @property
    def nrows(self) -> int:
        return self.heights.shape[0]

    def height_at(self, x, y):
        """Bilinear interpolation (x east, y north); NaN outside the grid."""
        x = np.asarray(x, dtype=float)
        y = np.asarray(y, dtype=float)
        fx = (x - self.x0) / self.resolution - 0.5
        fy = (self.y0 + self.nrows * self.resolution - y) / self.resolution - 0.5
        ix = np.floor(fx).astype(int)
        iy = np.floor(fy).astype(int)
        dx = fx - ix
        dy = fy - iy
        valid = (ix >= 0) & (iy >= 0) & (ix + 1 < self.ncols) & (iy + 1 < self.nrows)
        ix = np.clip(ix, 0, self.ncols - 2)
        iy = np.clip(iy, 0, self.nrows - 2)
        h00 = self.heights[iy, ix]
        h01 = self.heights[iy, ix + 1]
        h10 = self.heights[iy + 1, ix]
        h11 = self.heights[iy + 1, ix + 1]
        h = (
            h00 * (1 - dx) * (1 - dy)
            + h01 * dx * (1 - dy)
            + h10 * (1 - dx) * dy
            + h11 * dx * dy
        )
        return np.where(valid, h, np.nan)

    @classmethod
    def from_ascii_grid(cls, path: str) -> "DemGrid":
        """Load an ESRI ASCII grid (ncols/nrows/xll*/yll*/cellsize/NODATA_value)."""
        with open(path) as f:
            header = {}
            for _ in range(6):
                key, value = f.readline().split()
                header[key.lower()] = float(value)
            data = np.loadtxt(f)
        cell = header["cellsize"]
        x0 = header.get("xllcorner", header.get("xllcenter", 0.0) - cell / 2.0)
        y0 = header.get("yllcorner", header.get("yllcenter", 0.0) - cell / 2.0)
        nodata = header.get("nodata_value", -9999.0)
        data = np.where(data == nodata, np.nan, data)
        expected = (int(header["nrows"]), int(header["ncols"]))
        if data.shape != expected:
            raise ValueError(f"grid shape {data.shape} != header {expected}")
        return cls(data, cell, x0, y0)


def dem_from_function(func, extent: float = 25000.0, resolution: float = 25.0) -> DemGrid:
    """Build a grid centered on (0, 0) from func(x_east, y_north) -> height."""
    xs = np.arange(-extent, extent + resolution, resolution)
    ys = np.arange(extent, -extent - resolution, -resolution)
    xx, yy = np.meshgrid(xs, ys)
    heights = func(xx, yy)
    return DemGrid(heights, resolution, xs[0] - resolution / 2.0, ys[-1] - resolution / 2.0)


def flat_dem(height: float = 500.0, extent: float = 30000.0, resolution: float = 25.0) -> DemGrid:
    return dem_from_function(lambda x, y: np.full_like(x, height), extent, resolution)


def gaussian_mountain_dem(
    base: float = 500.0,
    peak_height: float = 2000.0,
    peak_x: float = 5000.0,
    peak_y: float = 0.0,
    sigma: float = 2000.0,
    extent: float = 25000.0,
    resolution: float = 25.0,
) -> DemGrid:
    def func(x, y):
        return base + peak_height * np.exp(
            -((x - peak_x) ** 2 + (y - peak_y) ** 2) / (2.0 * sigma ** 2)
        )

    return dem_from_function(func, extent, resolution)
