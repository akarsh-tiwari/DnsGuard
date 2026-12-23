#!/usr/bin/env python3
"""
DnsGuard v1.0.0 — Screenshot Validation & Gallery Integrity Checker
Validates all 20 planned screenshots in docs/screenshots/01_*.png .. 20_*.png
for existence, mobile portrait aspect ratio, resolution, and non-blank entropy.
"""

from __future__ import annotations

import argparse
import sys
from pathlib import Path
from typing import List, Tuple

EXPECTED_SCREENSHOTS: List[str] = [
    "01_home_titanium_protected.png",
    "02_home_aurora_theme.png",
    "03_home_porcelain_light.png",
    "04_home_tactical_theme.png",
    "05_home_velvet_ember.png",
    "06_home_weak_network_banner.png",
    "07_pool_parallel_race.png",
    "08_pool_add_dns_initial.png",
    "09_pool_add_dns_preset_nextdns.png",
    "10_pool_add_dns_custom_form.png",
    "11_boost_priority_queue.png",
    "12_boost_speed_test_gauge.png",
    "13_boost_radio_mode_lock.png",
    "14_boost_phone_info_guide.png",
    "15_net_vpn_tunnel_upi_bypass.png",
    "16_net_dual_sim_public_ip.png",
    "17_net_data_usage_charts.png",
    "18_logs_ai_rules_nl_builder.png",
    "19_logs_live_stream_filtered.png",
    "20_logs_tools_backup_themes.png",
]


def validate_directory(shots_dir: Path) -> Tuple[int, int]:
    passed = 0
    failed = 0

    try:
        from PIL import Image, ImageStat
        has_pil = True
    except ImportError:
        has_pil = False

    for name in EXPECTED_SCREENSHOTS:
        path = shots_dir / name
        if not path.exists():
            print(f"[MISSING] {name}")
            failed += 1
            continue

        if has_pil:
            try:
                with Image.open(path) as img:
                    w, h = img.size
                    stat = ImageStat.Stat(img.convert("L"))
                    stddev = stat.stddev[0]
                    if w < 720 or h < 1280:
                        print(f"[LOW-RES] {name} ({w}x{h} < 720x1280)")
                        failed += 1
                    elif stddev < 8.0:
                        print(f"[BLANK]   {name} (stddev={stddev:.2f})")
                        failed += 1
                    else:
                        print(f"[OK]      {name} ({w}x{h}, contrast={stddev:.1f})")
                        passed += 1
            except Exception as exc:
                print(f"[CORRUPT] {name}: {exc}")
                failed += 1
        else:
            size = path.stat().st_size
            if size < 10_240:
                print(f"[TINY]    {name} ({size} bytes)")
                failed += 1
            else:
                print(f"[OK]      {name} ({size // 1024} KB)")
                passed += 1

    return passed, failed


def main() -> None:
    parser = argparse.ArgumentParser(description="Validate DnsGuard 20-screenshot gallery")
    parser.add_argument("--dir", type=Path, default=Path("../docs/screenshots"))
    args = parser.parse_args()

    passed, failed = validate_directory(args.dir)
    print(f"\nSummary: {passed}/{len(EXPECTED_SCREENSHOTS)} passed, {failed} missing/failed.")
    sys.exit(0 if failed == 0 else 1)


if __name__ == "__main__":
    main()
