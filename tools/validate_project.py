#!/usr/bin/env python3
"""Small offline source/provenance sanity checks for the starter project."""
from pathlib import Path
import sys
import xml.etree.ElementTree as ET

ROOT = Path(__file__).resolve().parents[1]
APP = ROOT / "app/src/main"
errors = []

for xml_file in APP.rglob("*.xml"):
    try:
        ET.parse(xml_file)
    except ET.ParseError as exc:
        errors.append(f"Invalid XML: {xml_file.relative_to(ROOT)}: {exc}")

manifest = APP / "AndroidManifest.xml"
manifest_root = ET.parse(manifest).getroot()
ns = {"a": "http://schemas.android.com/apk/res/android"}
application = manifest_root.find("application")
activity = application.find("activity") if application is not None else None
if application is None or activity is None:
    errors.append("Manifest must declare an application and launcher activity")
else:
    if activity.get("{" + ns["a"] + "}exported") != "true":
        errors.append("Launcher/theme activity must be explicitly exported")

appfilter_asset = APP / "assets/appfilter.xml"
appfilter_resource = APP / "res/xml/appfilter.xml"
try:
    asset_root = ET.parse(appfilter_asset).getroot()
    resource_root = ET.parse(appfilter_resource).getroot()
    asset_items = [(e.get("component"), e.get("drawable")) for e in asset_root.findall("item")]
    resource_items = [(e.get("component"), e.get("drawable")) for e in resource_root.findall("item")]
    asset_calendars = [(e.get("component"), e.get("prefix")) for e in asset_root.findall("calendar")]
    resource_calendars = [(e.get("component"), e.get("prefix")) for e in resource_root.findall("calendar")]
    if asset_items != resource_items or asset_calendars != resource_calendars:
        errors.append("assets/appfilter.xml and res/xml/appfilter.xml are out of sync")
    drawable_dirs = (APP / "res/drawable", APP / "res/drawable-nodpi")
    for component, drawable in asset_items:
        if not component or not drawable:
            errors.append("Every appfilter item needs component and drawable attributes")
            continue
        if not any((directory / f"{drawable}.xml").exists() or any(directory.glob(f"{drawable}.*")) for directory in drawable_dirs):
            errors.append(f"Missing drawable '{drawable}' referenced by appfilter.xml")
    catalog_file = APP / "assets/icon_catalog.txt"
    catalog = [line.strip() for line in catalog_file.read_text(encoding="utf-8").splitlines() if line.strip()]
    for name in catalog:
        if not (APP / "res/drawable-nodpi" / f"{name}.png").exists():
            errors.append(f"Missing icon catalog image '{name}.png'")
    if len(catalog) != len(set(catalog)):
        errors.append("Icon catalog contains duplicate entries")
    category_file = APP / "assets/icon_categories.tsv"
    category_rows = [line.split("\t", 2) for line in category_file.read_text(encoding="utf-8").splitlines() if line.strip()]
    if any(len(row) != 3 for row in category_rows):
        errors.append("Every icon_categories.tsv line needs category key, label, and drawable name")
    all_category_names = {row[2] for row in category_rows if len(row) == 3 and row[0] == "all_icons"}
    if all_category_names != set(catalog):
        errors.append("All Icons category does not match icon_catalog.txt")
    for row in category_rows:
        if len(row) == 3 and not (APP / "res/drawable-nodpi" / f"{row[2]}.png").exists():
            errors.append(f"Missing category image '{row[2]}.png'")
    for component, prefix in asset_calendars:
        if not component or not prefix:
            errors.append("Every calendar mapping needs component and prefix attributes")
            continue
        for day in range(1, 32):
            if not (APP / "res/drawable-nodpi" / f"{prefix}{day}.png").exists():
                errors.append(f"Missing dynamic calendar asset '{prefix}{day}.png'")
except (OSError, ET.ParseError) as exc:
    errors.append(f"Could not validate appfilter resources: {exc}")

if errors:
    print("Source validation failed:")
    for error in errors:
        print(f" - {error}")
    sys.exit(1)

print(f"Source validation passed: {len(list(APP.rglob('*.xml')))} XML files; "
      f"{len(asset_items)} appfilter mappings; all mapping drawables exist.")
