#!/usr/bin/env python3
# -*- coding: utf-8 -*-
"""
Keymote 控制接收端（电脑 / 盒子侧）。
监听 TCP 5555，解析手机发来的 JSON 帧，模拟鼠标 / 键盘 / 媒体键。

依赖：pip install pynput
运行：python keymote_server.py            # 默认 0.0.0.0:5555
      python keymote_server.py --port 5555
"""

import argparse
import json
import socket
import threading

from pynput.mouse import Button, Controller as MouseController
from pynput.keyboard import Controller as KeyboardController, Key

mouse = MouseController()
keyboard = KeyboardController()

KEY_MAP = {
    "esc": Key.esc,
    "tab": Key.tab,
    "backspace": Key.backspace,
    "del": Key.delete,
    "enter": Key.enter,
    "home": Key.home,
    "pgup": Key.page_up,
    "pgdn": Key.page_down,
    "up": Key.up,
    "down": Key.down,
    "left": Key.left,
    "right": Key.right,
}

MOD_MAP = {
    "ctrl": Key.ctrl,
    "opt": Key.alt,
    "shift": Key.shift,
    "cmd": Key.cmd,
}

MEDIA_MAP = {
    "playpause": Key.media_play_pause,
    "next": Key.media_next_track,
    "prev": Key.media_previous_track,
    "volup": Key.volume_up,
    "voldown": Key.volume_down,
    "mute": Key.volume_mute,
}

BUTTON_MAP = {
    "left": Button.left,
    "middle": Button.middle,
    "right": Button.right,
}


def handle(frame: dict) -> None:
    ftype = frame.get("type")

    if ftype == "hello":
        print("[keymote] connected:", frame.get("device"))

    elif ftype == "pointer":
        dx = float(frame.get("dx", 0))
        dy = float(frame.get("dy", 0))
        pos = mouse.position
        mouse.position = (pos[0] + dx, pos[1] + dy)

    elif ftype == "scroll":
        mouse.scroll(float(frame.get("dx", 0)), float(frame.get("dy", 0)))

    elif ftype == "click":
        button = BUTTON_MAP[frame["button"]]
        action = frame["action"]
        if action == "down":
            mouse.press(button)
        elif action == "up":
            mouse.release(button)
        else:
            mouse.click(button)

    elif ftype == "key":
        code = frame["code"]
        action = frame.get("action", "click")
        key = KEY_MAP.get(code, code)
        if action == "down":
            keyboard.press(key)
        elif action == "up":
            keyboard.release(key)
        else:
            keyboard.tap(key)

    elif ftype == "modifier":
        mod = frame["mod"]
        locked = bool(frame.get("locked", False))
        key = MOD_MAP[mod]
        if locked:
            keyboard.press(key)
        else:
            keyboard.release(key)

    elif ftype == "text":
        keyboard.type(frame.get("text", ""))

    elif ftype == "media":
        key = MEDIA_MAP[frame["key"]]
        keyboard.tap(key)

    else:
        print("[keymote] unknown frame:", frame)


def serve(conn: socket.socket) -> None:
    try:
        buf = conn.makefile("r", encoding="utf-8")
        for line in buf:
            line = line.strip()
            if not line:
                continue
            try:
                handle(json.loads(line))
            except Exception as exc:  # 单帧出错不断开连接
                print("[keymote] frame error:", exc)
    finally:
        conn.close()


def main() -> None:
    parser = argparse.ArgumentParser()
    parser.add_argument("--host", default="0.0.0.0")
    parser.add_argument("--port", type=int, default=5555)
    args = parser.parse_args()

    sock = socket.socket(socket.AF_INET, socket.SOCK_STREAM)
    sock.setsockopt(socket.SOL_SOCKET, socket.SO_REUSEADDR, 1)
    sock.bind((args.host, args.port))
    sock.listen(5)
    print(f"[keymote] listening on {args.host}:{args.port}")

    while True:
        conn, addr = sock.accept()
        print("[keymote] client:", addr)
        threading.Thread(target=serve, args=(conn,), daemon=True).start()


if __name__ == "__main__":
    main()
