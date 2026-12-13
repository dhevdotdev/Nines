#!/usr/bin/env python3
"""Inspect and drive the Nines UI on whichever target launch.sh started.

  ui.py dump                      list visible nodes: text | content-desc | clickable | bounds
  ui.py tap "<text-or-desc>"      tap the first node whose text or content-desc equals the argument
  ui.py type "<text>"             type into the focused field
  ui.py back                      press Back
  ui.py swipe X1 Y1 X2 Y2 [MS]    drag, in display pixels
  ui.py shot <file.png>           save a screenshot
"""
import sys

from target import current

match sys.argv[1:]:
    case ["dump"] | []:
        for text, desc, clickable, bounds in current().nodes():
            if text or desc:
                print(f"{text!r} | {desc!r} | clickable={clickable} | {list(bounds)}")
    case ["tap", label]:
        target = current()
        for text, desc, _, (x1, y1, x2, y2) in target.nodes():
            if label in (text, desc):
                target.tap((x1 + x2) // 2, (y1 + y2) // 2)
                break
        else:
            sys.exit(f"no node with text or content-desc {label!r}")
    case ["type", text]:
        current().type(text)
    case ["back"]:
        current().back()
    case ["swipe", *points] if len(points) in (4, 5):
        current().swipe(*points)
    case ["shot", path]:
        current().screenshot(path)
    case _:
        sys.exit(__doc__)
