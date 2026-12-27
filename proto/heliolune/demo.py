"""Command-line demo of the HelioLune phase 1 prototype."""
import argparse
from datetime import date

import numpy as np

from .dem import DemGrid, flat_dem, gaussian_mountain_dem
from .horizon import compute_horizon_profile
from .visibility import daylight_for_date


def _format_minutes(minutes: float) -> str:
    hours = int(minutes // 60)
    return f"{hours}h {int(round(minutes - hours * 60)):02d}m"


def main():
    parser = argparse.ArgumentParser(description="HelioLune phase 1 prototype")
    parser.add_argument("--lat", type=float, required=True)
    parser.add_argument("--lon", type=float, required=True)
    parser.add_argument("--date", required=True, help="UTC date, YYYY-MM-DD")
    parser.add_argument(
        "--dem", choices=["flat", "mountain-east", "mountain-north"], default="flat"
    )
    parser.add_argument("--ascii-grid", help="ESRI ASCII grid (overrides --dem)")
    parser.add_argument("--step", type=int, default=60, help="integration step, seconds")
    parser.add_argument("--max-distance", type=float, default=25000.0)
    args = parser.parse_args()

    if args.ascii_grid:
        dem = DemGrid.from_ascii_grid(args.ascii_grid)
        obs_x = dem.x0 + dem.ncols * dem.resolution / 2.0
        obs_y = dem.y0 + dem.nrows * dem.resolution / 2.0
        dem_label = f"ESRI ASCII grid {args.ascii_grid}"
    elif args.dem == "flat":
        dem = flat_dem()
        obs_x = obs_y = 0.0
        dem_label = "flat synthetic DEM (500 m)"
    elif args.dem == "mountain-east":
        dem = gaussian_mountain_dem(peak_x=5000.0, peak_y=0.0)
        obs_x = obs_y = 0.0
        dem_label = "synthetic DEM, 2000 m gaussian mountain 5 km east"
    else:
        dem = gaussian_mountain_dem(peak_x=0.0, peak_y=5000.0)
        obs_x = obs_y = 0.0
        dem_label = "synthetic DEM, 2000 m gaussian mountain 5 km north"

    day = date.fromisoformat(args.date)
    profile = compute_horizon_profile(dem, obs_x, obs_y, max_distance=args.max_distance)
    result = daylight_for_date(profile, args.lat, args.lon, day, step_seconds=args.step)

    print(f"HelioLune prototype - {args.lat}N {args.lon}E, {day} (UTC day)")
    print(f"DEM: {dem_label}")
    print(
        f"Horizon profile: min {np.min(profile.angles):.2f} deg, "
        f"max {np.max(profile.angles):.2f} deg "
        f"(at azimuth {profile.azimuths[int(np.argmax(profile.angles))]:.1f} deg)"
    )
    print(f"Sunshine: {_format_minutes(result.sunshine_minutes)}")
    if result.sunrise_utc and result.sunset_utc:
        print(
            f"  first direct sun {result.sunrise_utc:%H:%M} UTC, "
            f"last {result.sunset_utc:%H:%M} UTC"
        )
    print(f"Moon above horizon: {_format_minutes(result.moon_visible_minutes)}")
    print(f"Moonlight (fraction-weighted, night only): {_format_minutes(result.moonlight_minutes)}")

    try:
        from astral import Observer
        from astral.sun import sun
        from datetime import timezone

        reference = sun(Observer(args.lat, args.lon), date=day, tzinfo=timezone.utc)
        day_length = (reference["sunset"] - reference["sunrise"]).total_seconds() / 60.0
        print(f"Reference day length (astral, flat horizon): {_format_minutes(day_length)}")
    except ImportError:
        pass


if __name__ == "__main__":
    main()
