"""Install the downloaded API 35 image after checking Google's archive metadata.

Download the index and archive from dl.google.com/android/repository/sys-img/
google_apis/ into .tools/downloads. The Android CLI discovers source.properties
and creates local package metadata when the image is first used.
"""
from pathlib import Path
import hashlib
import xml.etree.ElementTree as ET
import zipfile

ROOT = Path(__file__).resolve().parents[1]
DOWNLOADS = ROOT / '.tools/downloads'
ARCHIVE = DOWNLOADS / 'x86_64-35_r09.zip'
DESTINATION = ROOT / '.tools/android-sdk/system-images/android-35/google_apis'


def main():
    index = ET.parse(DOWNLOADS / 'google-apis-index.xml').getroot()
    package = next(p for p in index.iter('remotePackage')
                   if p.get('path') == 'system-images;android-35;google_apis;x86_64')
    complete = package.find('archives/archive/complete')
    if ARCHIVE.name != complete.findtext('url'):
        raise ValueError('Archive name does not match the official package index')
    if ARCHIVE.stat().st_size != int(complete.findtext('size')):
        raise ValueError('Incomplete system-image download')
    with ARCHIVE.open('rb') as stream:
        digest = hashlib.file_digest(stream, 'sha1').hexdigest()
    if digest != complete.findtext('checksum'):
        raise ValueError('System-image checksum mismatch')
    print('Official archive size and SHA-1 verified', flush=True)
    with zipfile.ZipFile(ARCHIVE) as archive:
        for member in archive.infolist():
            target = (DESTINATION / member.filename).resolve()
            if not target.is_relative_to(DESTINATION.resolve()):
                raise ValueError('Unsafe archive path')
        archive.extractall(DESTINATION)
    print(f'Installed image in {DESTINATION / "x86_64"}', flush=True)


if __name__ == '__main__':
    main()
