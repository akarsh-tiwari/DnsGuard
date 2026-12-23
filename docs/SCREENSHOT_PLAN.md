# DnsGuard v1.0.0 — 20-Screenshot Capture Plan (`docs/SCREENSHOT_PLAN.md`)

Capture all 20 portrait screenshots at `>= 1080x2400` (or `>= 720x1280` minimum) into `docs/screenshots/`, then validate with:

```bash
python3 ml_pipeline/validate_screenshots.py --dir docs/screenshots
```

| # | Filename | Tab / Route | Exact UI State to Capture |
| :-: | :--- | :--- | :--- |
| 01 | `01_home_titanium_active.png` | Home | Default **Titanium** theme, Radar Shield Orb PROTECTED, Radio pill `AUTO`, Live Network Flow active |
| 02 | `02_home_aurora_theme.png` | Home | Switch top swatch to **Aurora** theme, Radar Shield Orb glowing violet |
| 03 | `03_home_porcelain_light.png` | Home | Switch top swatch to **Porcelain** light theme, crisp gallery cards |
| 04 | `04_home_tactical_theme.png` | Home | Switch top swatch to **Tactical** theme, radar jade green accents |
| 05 | `05_home_ember_theme.png` | Home | Switch top swatch to **Velvet Ember** theme, coral & warm gold accents |
| 06 | `06_home_weak_signal_boost.png` | Home | Set Area Condition to `High Packet Loss` in Boost, return to Home showing amber Weak-Network Auto-Boost banner |
| 07 | `07_pool_parallel_race.png` | Pool | `Parallel Race` selected, monogram resolver cards with signal bars & live ms pings after `Race All` |
| 08 | `08_add_dns_initial_custom_top.png` | Pool → Modal | Initial Add DNS sheet: `+ Add your custom DNS` strictly at top, Preset dropdown collapsed, form fields hidden |
| 09 | `09_add_dns_preset_dropdown.png` | Pool → Modal | Expanded searchable grouped Preset DNS catalog dropdown (Ad-Blocking & Privacy, Speed & Anycast, Security & Family) |
| 10 | `10_add_dns_selected_fields.png` | Pool → Modal | Select `NextDNS` preset (or `+ Add your custom DNS`), disclosing live Profile ID / Display Name / Endpoint / Protocol / AI Role fields |
| 11 | `11_boost_priority_queue.png` | Boost (Top) | Weak-Network Auto-Boost ON, `Crowded Tower` active, App Priority Queue with expanded honest Carrier Tower & Wi-Fi SQM note |
| 12 | `12_boost_auto_speedtest.png` | Boost (Mid) | Auto Speed Test Scheduler showing animated Speedometer Gauge, live `MM:SS` countdown, sparkline chart & history |
| 13 | `13_boost_force_5g_lock.png` | Boost (Bottom) | Force 5G / Force LTE card with `Force 5G (NR_ONLY)` selected, Strict Fallback-Blocked indicator, VoNR & No-5G warning |
| 14 | `14_boost_force_lte_guide.png` | Boost (Bottom) | `Force LTE (LTE_ONLY)` selected + expanded copyable Step-by-Step Guide under `Open Phone Info (*#*#4636#*#*)` |
| 15 | `15_net_vpn_tunnel.png` | Net (Top) | Built-in VPN Tunnel ON, Kill Switch ON, UPI/Banking split-tunnel bypass chips & Single-VPN slot notice |
| 16 | `16_net_dual_sim_ip.png` | Net (Mid) | Dual-SIM (SIM 1 5G NR / SIM 2 4G+) & Wi-Fi 6E selectable cards + Public IPv4/IPv6 card |
| 17 | `17_net_data_usage_charts.png` | Net (Bottom) | Today's Data Usage: daily cap progress bar, hourly bar chart, Donut chart, per-app Priority/Throttle toggles |
| 18 | `18_logs_ai_rules.png` | Logs → AI Rules | Natural-language rule input populated + structured rule builder + active AI routing rules list |
| 19 | `19_logs_live_stream.png` | Logs → Live Stream | Left-accent query feed with `All` / `Radio` / `Blocked` / `AI` chips visible after fast-path domain probe |
| 20 | `20_logs_tools_backup_security.png` | Logs → Tools | Theme Studio (5 themes), DNS/WebRTC Leak Test, Wi-Fi ↔ 5G Switch Guard, AES-256-GCM Encrypted Backup/Restore |
