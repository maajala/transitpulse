"""Match live GTFS-realtime route ids to published route names by comparing the stops they serve.

Guelph Transit's live feed uses newer route ids than its public schedule zip, so ids can't be
joined directly. Stop ids are stable, so each live route is matched to the published route whose
stops overlap most (Jaccard similarity). Prints CSV rows for src/main/resources/routes/.

    pip install gtfs-realtime-bindings requests
    python3 scripts/match_route_names.py
"""
import collections
import csv
import io
import sys
import zipfile

import requests
from google.transit import gtfs_realtime_pb2 as rt

TRIP_UPDATES = "https://glphprdtmgtfs.glphtrpcloud.com/tmgtfsrealtimewebservice/tripupdate/tripupdates.pb"
SCHEDULE_ZIP = "https://gismaps.guelph.ca/Pages/GTFS/google_transit.zip"
MIN_OVERLAP = 0.5  # below this, leave the route unnamed rather than guess

feed = rt.FeedMessage()
feed.ParseFromString(requests.get(TRIP_UPDATES, timeout=20).content)
live = collections.defaultdict(set)
for entity in feed.entity:
    trip_update = entity.trip_update
    if trip_update.trip.route_id:
        live[trip_update.trip.route_id] |= {s.stop_id for s in trip_update.stop_time_update}

schedule = zipfile.ZipFile(io.BytesIO(requests.get(SCHEDULE_ZIP, timeout=60).content))
read = lambda name: csv.DictReader(io.TextIOWrapper(schedule.open(name), "utf-8-sig"))
routes = {r["route_id"]: r for r in read("routes.txt")}
trip_route = {r["trip_id"]: r["route_id"] for r in read("trips.txt")}
published = collections.defaultdict(set)
for row in read("stop_times.txt"):
    published[trip_route[row["trip_id"]]].add(row["stop_id"])

def overlap(a, b):
    return len(a & b) / len(a | b) if a | b else 0.0

out = csv.writer(sys.stdout)
out.writerow(["route_id", "short_name", "long_name"])
for route_id, stops in sorted(live.items()):
    best = max(published, key=lambda p: overlap(stops, published[p]))
    score = overlap(stops, published[best])
    if score < MIN_OVERLAP:
        print(f"# {route_id}: no confident match ({score:.0%})", file=sys.stderr)
        continue
    out.writerow([route_id, routes[best]["route_short_name"], routes[best]["route_long_name"]])
