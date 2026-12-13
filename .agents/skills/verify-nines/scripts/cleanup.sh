#!/usr/bin/env bash
# On a phone, leave Nines for the home screen. In apksim, end the simulator.
exec python3 "$(dirname "$0")/target.py" stop
