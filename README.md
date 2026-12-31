# Linux Terminal

An Android terminal app that runs **Kali Linux (NetHunter minimal rootfs)** without root, using proot, with a built-in X11 screen and a lite XFCE desktop.

Based on [ReTerminal](https://github.com/RohitKushvaha01/ReTerminal) by Rohit Kushvaha.

> Experimental project. Without GPU acceleration and under proot, the desktop can be slow.

## Download
Get the APK from the [Releases](../../releases/latest) page. It is a debug build, signed with a public test key.

It uses the same package ID as ReTerminal (`com.rk.terminal`), so the two cannot be installed side by side.

## Features
- Terminal with multiple sessions and virtual keys
- Kali Linux userland, no root needed
- GUI button starts XFCE on the built-in X11 screen (first run downloads packages)
- **Back** returns to the terminal, **GUI** returns to the desktop

## Logs
Inside Kali: `/tmp/xfce.log` and `/tmp/x11.log`.

## Build
Push to GitHub and the `Build APK` workflow builds the APK (artifact `LinuxTerminal`).

## License
The ReTerminal code is under the MIT License (see `LICENSE`). The built APK includes Termux:X11, which is GPL-3.0, so the APK as a whole is distributed under **GPL-3.0** (see `COPYING`).

## Thanks and sources used
| Project | Used for | License |
|---|---|---|
| [ReTerminal](https://github.com/RohitKushvaha01/ReTerminal) by **Rohit Kushvaha** and contributors | Base app: UI, sessions, virtual keys, rootfs setup | MIT |
| [Termux](https://github.com/termux/termux-app) | TerminalView and terminal emulator libraries | see project |
| [Termux:X11](https://github.com/termux/termux-x11) v1.03.06 | X11 server and display screen, patched by `.github/patch-x11.py` | GPL-3.0 |
| [Termux proot](https://github.com/termux/proot) | Running Linux without root (bundled by the build when available) | GPL-2.0 |
| [talloc](https://talloc.samba.org/) | Library needed by proot | LGPL-3.0 |
| [libandroid-shmem](https://github.com/termux/libandroid-shmem) | Shared memory support for proot | BSD-3-Clause |
| [Karbon-PackagesX](https://github.com/Xed-Editor/Karbon-PackagesX) | Fallback proot and talloc binaries | see project |
| [termux-play-store packages](https://github.com/termux-play-store/termux-packages) | proot loader (fallback builds) | see project |
| [Kali NetHunter](https://www.kali.org/get-kali/#kali-mobile) | Minimal rootfs, downloaded on first run | various |
| [XFCE](https://www.xfce.org/) | Desktop environment, installed inside Kali | GPL / LGPL |

This project is not affiliated with or endorsed by any of the projects above.
