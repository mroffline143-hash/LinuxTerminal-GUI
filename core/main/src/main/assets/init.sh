unset LD_LIBRARY_PATH LD_PRELOAD
export PATH=/usr/local/sbin:/usr/local/bin:/usr/sbin:/usr/bin:/sbin:/bin
export HOME=/root
[ -s /etc/resolv.conf ] || echo "nameserver 8.8.8.8" > /etc/resolv.conf
# Kali ke default colors
if ! grep -q color_prompt /root/.bashrc 2>/dev/null && [ -f /etc/skel/.bashrc ]; then
    cp /etc/skel/.bashrc /root/.bashrc
fi
[ -f /root/.profile ] || cp /etc/skel/.profile /root/.profile 2>/dev/null
cd "${XPWD:-$HOME}" 2>/dev/null || cd /root
if [ "$#" -eq 0 ]; then
    exec /bin/bash --login
else
    exec "$@"
fi
