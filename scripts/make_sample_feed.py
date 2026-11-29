"""Generate a small, realistic GTFS-realtime TripUpdates snapshot for TransitPulse.

Streetcar/bus route ids modelled on Toronto. Includes edge cases the parser must skip:
a cancelled trip, a skipped stop, and a stop with a predicted time but no delay.
"""
import random, sys
from google.transit import gtfs_realtime_pb2 as rt

random.seed(7)
FEED_TS = 1795887000  # 2026-11-28T17:30:00Z

feed = rt.FeedMessage()
feed.header.gtfs_realtime_version = "2.0"
feed.header.incrementality = rt.FeedHeader.FULL_DATASET
feed.header.timestamp = FEED_TS

routes = {"501": (90, 240), "504": (60, 420), "505": (-30, 150), "510": (30, 360), "29": (-90, 120), "36": (120, 600)}
n = 0
for route, (lo, hi) in routes.items():
    for t in range(3):
        n += 1
        e = feed.entity.add(); e.id = f"tu-{n}"
        tu = e.trip_update
        tu.trip.trip_id = f"{route}-trip-{t+1}"
        tu.trip.route_id = route
        for s in range(4):
            stu = tu.stop_time_update.add()
            stu.stop_sequence = s + 1
            stu.stop_id = f"{route}{s+1:03d}"
            stu.arrival.delay = random.randint(lo, hi)

# Edge case 1: cancelled trip (whole trip ignored)
e = feed.entity.add(); e.id = "tu-cancelled"
e.trip_update.trip.trip_id = "504-trip-cancelled"; e.trip_update.trip.route_id = "504"
e.trip_update.trip.schedule_relationship = rt.TripDescriptor.CANCELED
s = e.trip_update.stop_time_update.add(); s.stop_id = "504001"; s.arrival.delay = 999

# Edge case 2: skipped stop + stop with time only (no delay) + one valid stop with departure delay only
e = feed.entity.add(); e.id = "tu-mixed"
e.trip_update.trip.trip_id = "501-trip-mixed"; e.trip_update.trip.route_id = "501"
s = e.trip_update.stop_time_update.add(); s.stop_id = "501010"; s.schedule_relationship = rt.TripUpdate.StopTimeUpdate.SKIPPED
s = e.trip_update.stop_time_update.add(); s.stop_id = "501011"; s.arrival.time = FEED_TS + 120
s = e.trip_update.stop_time_update.add(); s.stop_id = "501012"; s.departure.delay = 75

out = sys.argv[1]
open(out, "wb").write(feed.SerializeToString())
valid = sum(1 for e in feed.entity if e.trip_update.trip.schedule_relationship != rt.TripDescriptor.CANCELED
            for s in e.trip_update.stop_time_update
            if s.schedule_relationship != rt.TripUpdate.StopTimeUpdate.SKIPPED and (s.arrival.HasField("delay") or s.departure.HasField("delay")))
print("wrote", out, "entities", len(feed.entity), "valid delays", valid)
