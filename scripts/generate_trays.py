"""Generate the fixed v1 tray and clearly synthetic CV fixtures, never lab evidence."""
from pathlib import Path
import sys
import cv2
import numpy as np

ROOT = Path(__file__).resolve().parents[1]
sys.path.append(str(ROOT / '.tools/python-packages'))
from reportlab.pdfgen import canvas
from reportlab.lib.units import mm

ORIGINS = [(10, 10), (257, 10), (257, 170), (10, 170)]
DICTIONARY = cv2.aruco.getPredefinedDictionary(cv2.aruco.DICT_4X4_50)


def create_pdf(path, dark):
    c = canvas.Canvas(str(path), pagesize=(297*mm, 210*mm))
    c.setTitle('Granulyx FM A4 four-marker tray v1 - ' + ('dark' if dark else 'light'))
    c.setFillColorRGB(1, 1, 1); c.rect(0, 0, 297*mm, 210*mm, fill=1, stroke=0)
    for marker_id, (x, y) in enumerate(ORIGINS):
        bits = cv2.aruco.generateImageMarker(DICTIONARY, marker_id, 6)
        c.setFillColorRGB(0, 0, 0)
        for row in range(6):
            for col in range(6):
                if bits[row, col] == 0:
                    c.rect((x+col*5)*mm, (210-y-(row+1)*5)*mm, 5*mm, 5*mm, fill=1, stroke=0)
    # A very light gray keeps the ROI visibly distinct from the white sheet in print and in PDF viewers.
    c.setFillColorRGB(*((.08, .08, .08) if dark else (.94, .94, .94)))
    c.rect(58.5*mm, 50*mm, 180*mm, 110*mm, fill=1, stroke=0)
    c.setStrokeColorRGB(.45, .45, .45); c.setLineWidth(.2*mm)
    c.rect(58.3*mm, 49.8*mm, 180.4*mm, 110.4*mm, fill=0, stroke=1)
    c.setFillColorRGB(.07, .20, .29); c.setFont('Helvetica-Bold', 13)
    c.drawCentredString(148.5*mm, 191*mm, 'GRANULYX FM  /  RESEARCH TRAY v1')
    c.setFont('Helvetica', 8)
    c.drawCentredString(148.5*mm, 184*mm, 'A4 landscape | Print actual size / 100% | No fit-to-page')
    c.drawCentredString(148.5*mm, 177*mm, 'DICT_4X4_50 | IDs 0-3 clockwise from top left | 30 mm markers')
    c.drawCentredString(148.5*mm, 43*mm, 'SAMPLE ROI 180 x 110 mm | ' + ('DARK' if dark else 'LIGHT') + ' matte background')
    c.drawCentredString(148.5*mm, 37*mm, 'Dry coarse particles, 4.75-20 mm. Separate particles; keep inside the ROI.')
    c.setStrokeColorRGB(0, 0, 0); c.setLineWidth(.3*mm)
    c.line(98.5*mm, 20*mm, 198.5*mm, 20*mm)
    for x in (98.5, 198.5): c.line(x*mm, 18*mm, x*mm, 22*mm)
    c.drawCentredString(148.5*mm, 25*mm, '100 mm print-scale check - measure between the end ticks')
    c.drawCentredString(148.5*mm, 12*mm, 'Verify the scale and 30 mm marker edges with a ruler before use.')
    c.showPage(); c.save()


def board(dark=True):
    image = np.full((2100, 2970, 3), 255, np.uint8)
    for marker_id, (x, y) in enumerate(ORIGINS):
        marker = cv2.aruco.generateImageMarker(DICTIONARY, marker_id, 300)
        image[y*10:(y+30)*10, x*10:(x+30)*10] = cv2.cvtColor(marker, cv2.COLOR_GRAY2BGR)
    image[500:1600, 585:2385] = 20 if dark else 240
    for x, y, radius in [(85, 80, 4), (120, 100, 6), (180, 120, 8)]:
        cv2.circle(image, (x*10, y*10), radius*10, (190, 195, 200) if dark else (40, 45, 50), -1)
    return image


def main():
    destination = ROOT / 'output/pdf'; destination.mkdir(parents=True, exist_ok=True)
    assets = ROOT / 'app/src/main/assets/trays'; assets.mkdir(parents=True, exist_ok=True)
    fixtures = ROOT / 'core/cv/src/androidTest/assets'; fixtures.mkdir(parents=True, exist_ok=True)
    for dark in (True, False):
        variant = 'dark' if dark else 'light'
        path = destination / f'granulyx-tray-{variant}-v1.pdf'
        create_pdf(path, dark)
        (assets / path.name).write_bytes(path.read_bytes())
        image = board(dark)
        corners, ids, _ = cv2.aruco.ArucoDetector(DICTIONARY).detectMarkers(image)
        assert set(ids.ravel()) == {0, 1, 2, 3}
        assert cv2.imwrite(str(fixtures / f'synthetic-{variant}.jpg'), image)
    print('Generated two A4 trays and synthetic four-marker fixtures; not physical validation.')


if __name__ == '__main__': main()
