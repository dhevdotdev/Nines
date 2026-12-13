#!/usr/bin/env bash
# Stop the app and uninstall nothing. In apksim this also ends the simulator.
exec python3 "$(dirname "$0")/target.py" stop
