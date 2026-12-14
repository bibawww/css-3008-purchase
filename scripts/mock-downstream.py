#!/usr/bin/env python3
"""Dev-only stand-in for the budget system on port 9090 (POST /budget/check).

  python3 scripts/mock-downstream.py          answers 204 (budget ok)
  python3 scripts/mock-downstream.py 503      answers 503 (unavailable)
  python3 scripts/mock-downstream.py 400      answers 400 (rejected)
  python3 scripts/mock-downstream.py slow     waits 5 seconds (timeout, app gives up at 2s)
"""
import sys
import time
from http.server import BaseHTTPRequestHandler, ThreadingHTTPServer

MODE = sys.argv[1] if len(sys.argv) > 1 else "204"


class Handler(BaseHTTPRequestHandler):
    def do_POST(self):
        length = int(self.headers.get("Content-Length", 0))
        self.rfile.read(length)
        print("budget check, X-Correlation-Id=%s" % self.headers.get("X-Correlation-Id"), flush=True)
        if MODE == "slow":
            time.sleep(5)
            status = 204
        else:
            status = int(MODE)
        self.send_response(status)
        self.send_header("Content-Length", "0")
        self.end_headers()

    def log_message(self, *args):
        pass


print("mock budget service on port 9090, mode=%s" % MODE, flush=True)
ThreadingHTTPServer(("0.0.0.0", 9090), Handler).serve_forever()
