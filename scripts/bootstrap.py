"""Install project-local Android tooling; never changes system PATH or JAVA_HOME."""
from pathlib import Path
import concurrent.futures, hashlib, json, os, shutil, subprocess, urllib.request, zipfile

ROOT = Path(__file__).resolve().parents[1]
TOOLS = ROOT / '.tools'
TOOLS.mkdir(exist_ok=True)

def fetch(url, path, checksum=None):
    path = Path(path)
    path.parent.mkdir(parents=True, exist_ok=True)
    if not path.exists():
        print('Downloading', path.name, flush=True)
        with urllib.request.urlopen(url, timeout=180) as response, path.with_suffix(path.suffix+'.part').open('wb') as output:
            shutil.copyfileobj(response, output)
        path.with_suffix(path.suffix+'.part').replace(path)
    if checksum and hashlib.sha256(path.read_bytes()).hexdigest() != checksum.strip():
        raise RuntimeError('Checksum mismatch: ' + str(path))
    return path

def unpack(path, target):
    target.mkdir(parents=True, exist_ok=True)
    with zipfile.ZipFile(path) as archive:
        for member in archive.infolist():
            if not (target / member.filename).resolve().is_relative_to(target.resolve()):
                raise ValueError('Unsafe archive path')
        archive.extractall(target)

def install_jdk():
    marker = TOOLS / 'jdk-home.txt'
    if marker.exists() and Path(marker.read_text()).exists():
        return Path(marker.read_text())
    try:
        with urllib.request.urlopen('https://api.adoptium.net/v3/assets/latest/17/hotspot?architecture=x64&image_type=jdk&os=windows', timeout=60) as r:
            package = json.load(r)[0]['binary']['package']
        archive = fetch(package['link'], TOOLS/'jdk17.zip', package['checksum'])
    except urllib.error.HTTPError:
        archive = fetch('https://corretto.aws/downloads/latest/amazon-corretto-17-x64-windows-jdk.zip', TOOLS/'corretto17.zip')
    unpack(archive, TOOLS/'jdk')
    home = next(p.parent.parent for p in (TOOLS/'jdk').rglob('javac.exe'))
    marker.write_text(str(home))
    return home

def install_android():
    manager = TOOLS/'android-cli/cmdline-tools/bin/sdkmanager.bat'
    if not manager.exists():
        unpack(fetch('https://dl.google.com/android/repository/commandlinetools-win-13114758_latest.zip', TOOLS/'android-cli.zip'), TOOLS/'android-cli')
    return manager

def install_wrapper():
    version = '8.9'
    base = 'https://raw.githubusercontent.com/gradle/gradle/v8.9.0/'
    checksum = urllib.request.urlopen('https://services.gradle.org/distributions/gradle-8.9-wrapper.jar.sha256', timeout=60).read().decode()
    fetch(base+'gradle/wrapper/gradle-wrapper.jar', ROOT/'gradle/wrapper/gradle-wrapper.jar', checksum)
    fetch(base+'gradlew', ROOT/'gradlew')
    fetch(base+'gradlew.bat', ROOT/'gradlew.bat')
    dist_sha = urllib.request.urlopen('https://services.gradle.org/distributions/gradle-8.9-bin.zip.sha256', timeout=60).read().decode().strip()
    (ROOT/'gradle/wrapper/gradle-wrapper.properties').write_text('distributionBase=GRADLE_USER_HOME\ndistributionPath=wrapper/dists\ndistributionUrl=https\\://services.gradle.org/distributions/gradle-8.9-bin.zip\ndistributionSha256Sum='+dist_sha+'\nnetworkTimeout=180000\nvalidateDistributionUrl=true\nzipStoreBase=GRADLE_USER_HOME\nzipStorePath=wrapper/dists\n')

def main():
    with concurrent.futures.ThreadPoolExecutor(max_workers=3) as pool:
        jdk_future = pool.submit(install_jdk)
        android_future = pool.submit(install_android)
        wrapper_future = pool.submit(install_wrapper)
        jdk = jdk_future.result()
        manager = android_future.result()
        wrapper_future.result()
    sdk = TOOLS/'android-sdk'
    env = dict(os.environ, JAVA_HOME=str(jdk), ANDROID_HOME=str(sdk))
    subprocess.run([str(manager), '--sdk_root='+str(sdk), '--licenses'], input='y\n'*100, text=True, env=env, check=True)
    subprocess.run([str(manager), '--sdk_root='+str(sdk), 'platforms;android-35', 'build-tools;35.0.0', 'platform-tools'], env=env, check=True)
    (ROOT/'local.properties').write_text('sdk.dir='+sdk.as_posix()+'\n')
    print('Tooling ready. Run powershell -File scripts/build.ps1', flush=True)

if __name__ == '__main__':
    main()
