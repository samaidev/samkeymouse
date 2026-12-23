#!/usr/bin/env python3
# -*- coding: utf-8 -*-
"""
音箱发送端（电脑侧）。
采集本机音频，经 UDP 发到手机（手机 Speaker 页 5556 端口接收播放）。

依赖：pip install sounddevice numpy
运行：python speaker_sender.py 192.168.1.20
      python speaker_sender.py 192.168.1.20 --device 2

注意：要把“电脑播放的声音”发出去，需采集回采（loopback）设备：
- Windows：开启“立体声混音”，或用 VB-Cable / SoundWire 虚拟回采设备；
- Linux：PulseAudio 用 module-null-sink + loopback；
- macOS：BlackHole 等虚拟音频设备。
"""

import argparse
import socket

import sounddevice as sd

SAMPLE_RATE = 16000


def main() -> None:
    parser = argparse.ArgumentParser()
    parser.add_argument("host", help="手机 IP 地址")
    parser.add_argument("--port", type=int, default=5556)
    parser.add_argument("--device", default=None, help="采集设备名或序号（可选）")
    args = parser.parse_args()

    sock = socket.socket(socket.AF_INET, socket.SOCK_DGRAM)

    def callback(indata, frames, time, status):
        sock.sendto(bytes(indata), (args.host, args.port))

    with sd.InputStream(
        samplerate=SAMPLE_RATE,
        channels=1,
        dtype="int16",
        device=args.device,
        callback=callback,
    ):
        print(f"[speaker] streaming to {args.host}:{args.port}, Ctrl+C 停止")
        sd.sleep(10_000_000)


if __name__ == "__main__":
    main()
