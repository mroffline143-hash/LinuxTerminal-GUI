#!/bin/bash
# Linux Terminal GUI: pehli baar XFCE install, phir start
rm -f /tmp/.gui-ready /tmp/.gui-failed
export DEBIAN_FRONTEND=noninteractive

# proot fixes: udevadm band, bwrap bina sandbox
dpkg-divert --local --rename --add /usr/bin/udevadm >/dev/null
ln -sf /bin/true /usr/bin/udevadm
dpkg-divert --local --rename --add /usr/bin/bwrap >/dev/null
cat > /usr/bin/bwrap <<'EOF'
#!/bin/bash
while [ $# -gt 0 ]; do
  case "$1" in
    --ro-bind|--ro-bind-try|--bind|--bind-try|--dev-bind|--dev-bind-try|--symlink|--setenv|--file|--bind-data|--ro-bind-data) shift 3 ;;
    --chdir|--dev|--proc|--tmpfs|--dir|--seccomp|--unsetenv|--args|--perms|--size) shift 2 ;;
    --*) shift ;;
    *) break ;;
  esac
done
exec "$@"
EOF
chmod +x /usr/bin/bwrap

if [ ! -f /root/.gui-installed ] || ! command -v startxfce4 >/dev/null; then
    echo "[GUI] XFCE install ho raha hai (bada download, internet on rakho)..."
    dpkg --configure -a
    if apt-get update && apt-get install -y --no-install-recommends xfce4-session xfce4-panel xfwm4 xfdesktop4 xfce4-settings xfconf thunar dbus-bin dbus-daemon adwaita-icon-theme fonts-dejavu-core dbus-x11 xkb-data x11-xserver-utils xfce4-terminal; then
        touch /root/.gui-installed
    else
        echo "[GUI] Install fail hua. GUI button dobara dabao."
        touch /tmp/.gui-failed
        exit 1
    fi
fi

touch /tmp/.gui-ready
echo "[GUI] X11 server ka wait..."
ok=0
for i in $(seq 60); do
    if command -v xset >/dev/null; then
        DISPLAY=:0 xset q >/dev/null 2>&1 && ok=1
    else
        [ -S /tmp/.X11-unix/X0 ] && sleep 5 && ok=1
    fi
    [ $ok = 1 ] && break
    sleep 1
done
if [ $ok = 0 ]; then
    echo "[GUI] X server start nahi hua. Log: /tmp/x11.log"
    exit 1
fi

export DISPLAY=:0
export XDG_RUNTIME_DIR=/tmp/runtime-root
mkdir -p "$XDG_RUNTIME_DIR" && chmod 700 "$XDG_RUNTIME_DIR"
echo "[GUI] XFCE start ho raha hai. Terminal use kar sakte ho."
cat > /root/.gui-session.sh <<'EOF'
#!/bin/bash
# Sirf pehli baar: halki settings
if [ ! -f /root/.gui-tuned ]; then
(
    sleep 10
    set_bool() { xfconf-query -c "$1" -p "$2" -n -t bool -s "$3"; }
    set_bool xfwm4 /general/use_compositing false
    set_bool xfwm4 /general/box_move true
    set_bool xfwm4 /general/box_resize true
    set_bool xsettings /Net/EnableAnimations false
    for p in $(xfconf-query -c xfce4-desktop -l | grep '/image-style$'); do
        xfconf-query -c xfce4-desktop -p "$p" -s 0
    done
    touch /root/.gui-tuned
) &
fi
exec startxfce4
EOF
nohup dbus-run-session bash /root/.gui-session.sh >/tmp/xfce.log 2>&1 &
