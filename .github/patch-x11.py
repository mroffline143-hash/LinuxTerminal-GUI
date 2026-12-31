import pathlib, re

def sub(path, old, new):
    p = pathlib.Path(path)
    s = p.read_text()
    assert old in s, f"patch fail: {path}: {old}"
    p.write_text(s.replace(old, new, 1))

G = "termux-x11/lorie/build.gradle"
p = pathlib.Path(G)
s = p.read_text()
# Linux Terminal ke Kotlin/AGP ke hisaab se versions
s = re.sub(r"kotlin-stdlib-jdk8:[\d.]+", "kotlin-stdlib-jdk8:2.1.10", s)
s = re.sub(r"lifecycle-viewmodel-ktx:[\d.]+", "lifecycle-viewmodel-ktx:2.8.7", s)
p.write_text(s)
sub(G, "        minSdkVersion 24\n", "        minSdkVersion 24\n        ndk { abiFilters 'arm64-v8a' }\n")

# Native lib compressed packaging mein APK ke andar se load nahi hoti, isliye path env se
sub("termux-x11/lorie/src/main/java/com/termux/x11/CmdEntryPoint.java",
    'String libPath = res != null ? res.getFile().replace("file:", "") : null;',
    'String libPath = System.getenv("XLORIE_LIB") != null ? System.getenv("XLORIE_LIB")\n'
    '                : res != null ? res.getFile().replace("file:", "") : null;')

# Back dabane par Linux Terminal ki terminal screen wapas lao
sub("termux-x11/lorie/src/main/java/com/termux/x11/MainActivity.java",
    "    @Override\n    public void onBackPressed() {",
    """    @Override
    public boolean dispatchKeyEvent(android.view.KeyEvent e) {
        if (e.getKeyCode() == android.view.KeyEvent.KEYCODE_BACK
                && (e.getSource() & android.view.InputDevice.SOURCE_MOUSE) != android.view.InputDevice.SOURCE_MOUSE) {
            if (e.getAction() == android.view.KeyEvent.ACTION_UP)
                startActivity(new android.content.Intent()
                        .setClassName(this, "com.rk.terminal.ui.activities.terminal.MainActivity")
                        .addFlags(android.content.Intent.FLAG_ACTIVITY_REORDER_TO_FRONT));
            return true;
        }
        return super.dispatchKeyEvent(e);
    }

    @Override
    public void onBackPressed() {""")
