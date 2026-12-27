"""Build a locally signed test APK with Windows Android SDK 35 and JDK 21."""
from pathlib import Path
import os
import secrets
import subprocess
import tempfile
import zipfile

root = Path(__file__).resolve().parent
os.chdir(root)
sdk = Path(os.getenv("ANDROID_HOME", Path.home() / "AppData/Local/Android/Sdk"))
tools = sdk / "build-tools/35.0.0"
android = sdk / "platforms/android-35/android.jar"
jdk = Path(os.getenv("LIGHT_JDK", r"C:\Program Files\Android\Android Studio\jbr")) / "bin"
java = jdk / "java.exe"
signer = tools / "lib/apksigner.jar"
output = root / "build"
output.mkdir(exist_ok=True)
apk = output / "StudioLight-0.4.apk"


def run(*args):
    subprocess.run(args, check=True)


with tempfile.TemporaryDirectory() as temp:
    work = Path(temp)
    classes = work / "classes"
    classes.mkdir()
    run(jdk / "javac.exe", "-encoding", "UTF-8", "--release", "17", "-cp", android,
        "-d", classes, "MainActivity.java", "ColourWheel.java", "Light.java", "Check.java")
    run(java, "-ea", "-cp", classes, "local.studio.light.Check")
    inputs = [path for path in classes.rglob("*.class") if path.name != "Check.class"]
    run(java, "-cp", tools / "lib/d8.jar", "com.android.tools.r8.D8",
        "--lib", android, "--min-api", "33", "--output", work, *inputs)
    package = work / "base.apk"
    resources = work / "resources.zip"
    run(tools / "aapt2.exe", "compile", "--dir", "res", "-o", resources)
    run(tools / "aapt2.exe", "link", resources, "-I", android, "--manifest", "AndroidManifest.xml",
        "-o", package)
    with zipfile.ZipFile(package, "a") as archive:
        archive.write(work / "classes.dex", "classes.dex", zipfile.ZIP_DEFLATED)
    aligned = work / "aligned.apk"
    run(tools / "zipalign.exe", "4", package, aligned)

    # Keep the test identity outside the repository so subsequent builds can update in place.
    keys = root.parent / ".studio-light-local"
    keys.mkdir(exist_ok=True)
    store = keys / "test.p12"
    password = keys / "password"
    if not store.exists():
        if not password.exists():
            password.write_text(secrets.token_hex(32), encoding="ascii")
        run(jdk / "keytool.exe", "-genkeypair", "-alias", "studio", "-keystore", store,
            "-storepass:file", password, "-keyalg", "RSA", "-keysize", "3072",
            "-validity", "3650", "-dname", "CN=Studio Light Local Test")
    signed = work / "StudioLight.apk"
    run(java, "-jar", signer, "sign", "--ks", store, "--ks-pass", "file:" + str(password),
        "--v1-signing-enabled", "false", "--v4-signing-enabled", "false",
        "--out", signed, aligned)
    run(java, "-jar", signer, "verify", "--verbose", signed)
    run(tools / "aapt2.exe", "dump", "permissions", signed)
    apk.write_bytes(signed.read_bytes())
    print(apk)
