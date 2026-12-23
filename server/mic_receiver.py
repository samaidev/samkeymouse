#!/usr/bin/env python3
# -*- coding: utf-8 -*-
"""
无线麦克风接收端（电脑侧）。
UDP 5557 接收手机发来的 PCM16 单声道 16kHz，本机播放。

依赖：pip install sounddevice numpy
运行：python mic_receiver.py
      python mic_receiver.py --port 5557
"""

import argparse
import socket

import sounddevice as sd

SAMPLE_RATE = 16000


def main() -> None:
    parser = argparse.ArgumentParser()
    parser.add_argument("--host", default="0.0.0.0")
    parser.add_argument("--port", type=int, default=5557)
    args = parser.parse_args()

    sock = socket.socket(socket.AF_INET, socket.SOCK_DGRAM)
    sock.bind((args.host, args.port))

    stream = sd.RawOutputStream(samplerate=SAMPLE_RATE, channels=1, dtype="int16")
    stream.start()
    print(f"[mic] listening UDP {args.host}:{args.port}")

    while True:
        data, _ = sock.recvfrom(3200)
        if data:
            stream.write(data)


if __name__ == "__main__":
    main()
