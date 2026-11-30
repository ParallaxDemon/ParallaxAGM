#!/usr/bin/env python3
"""Full smoke test for the ParallaxAGM RE model endpoint.

Usage:
  python3 scripts/test_parallax_re_endpoint.py http://192.168.29.194:8080/

Tests health, model discovery, plain chat, streaming chat and phone tool calls.
Uses only the Python standard library.
"""
import json
import re
import sys
import urllib.request

BASE = (sys.argv[1] if len(sys.argv) > 1 else "http://192.168.29.194:8080/").rstrip("/")
MODEL = "qwen-defiant-q4"


def get(path, timeout=15):
    with urllib.request.urlopen(BASE + path, timeout=timeout) as r:
        return r.status, r.read().decode("utf-8", "replace")


def post_chat(payload, timeout=120):
    req = urllib.request.Request(
        BASE + "/api/chat",
        data=json.dumps(payload).encode(),
        headers={"Content-Type": "application/json"},
        method="POST",
    )
    with urllib.request.urlopen(req, timeout=timeout) as r:
        return r.status, r.read().decode("utf-8", "replace")


def main():
    ok = True

    status, body = get("/health")
    health = json.loads(body)
    ok &= status == 200 and health.get("ok") is True
    print(f"[1/5] health: {status} {health}")

    status, root = get("/")
    found = re.findall(r"model\s*:\s*['\"]([^'\"]+)['\"]", root, re.I)
    print(f"[2/5] page model(s): {found or 'none'} (using {MODEL})")
    ok &= bool(found)

    payload = {
        "model": MODEL,
        "messages": [{"role": "user", "content": "Reply with exactly OK"}],
        "stream": False,
        "think": False,
        "options": {"temperature": 0.1, "num_predict": 24},
    }
    status, body = post_chat(payload, timeout=90)
    msg = json.loads(body).get("message", {})
    answer = msg.get("content", "")
    print(f"[3/5] plain chat: HTTP {status}, answer={answer!r}")
    ok &= status == 200 and "OK" in answer.upper()

    payload["messages"] = [{"role": "user", "content": "Say STREAM_OK briefly"}]
    payload["stream"] = True
    payload["options"]["num_predict"] = 32
    status, body = post_chat(payload, timeout=90)
    chunks = [line[5:].strip() for line in body.splitlines() if line.startswith("data:") and "[DONE]" not in line]
    streamed = "".join(
        json.loads(c).get("message", {}).get("content", "") for c in chunks if c
    )
    print(f"[4/5] stream: HTTP {status}, chunks={len(chunks)}, text={streamed!r}")
    ok &= status == 200 and "STREAM_OK" in streamed.replace(" ", "")

    payload = {
        "model": MODEL,
        "messages": [{"role": "user", "content": "Use the shell tool now. Command: echo TOOL_OK"}],
        "stream": False,
        "think": False,
        "tools": [{
            "type": "function",
            "function": {
                "name": "shell",
                "description": "Run one shell command",
                "parameters": {
                    "type": "object",
                    "properties": {"command": {"type": "string"}},
                    "required": ["command"],
                },
            },
        }],
        "options": {"temperature": 0.1, "num_predict": 40},
    }
    status, body = post_chat(payload, timeout=120)
    tcs = json.loads(body).get("message", {}).get("tool_calls") or []
    print(f"[5/5] tool call: HTTP {status}, calls={json.dumps(tcs)[:300]}")
    ok &= status == 200 and any(
        tc.get("function", {}).get("name") == "shell" for tc in tcs
    )

    print("\nRESULT:", "ALL OK" if ok else "FAILED")
    return 0 if ok else 1


if __name__ == "__main__":
    raise SystemExit(main())
