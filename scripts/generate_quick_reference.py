"""Reproducible vector references and synthetic fixtures. No physical validation claims."""
from pathlib import Path
import sys
import cv2
import numpy as np

ROOT = Path(__file__).resolve().parents[1]
sys.path.append(str(ROOT / '.tools/python-packages'))
from reportlab.pdfgen import canvas
from reportlab.lib.units import mm

DICTIONARY = cv2.aruco.getPredefinedDictionary(cv2.aruco.DICT_4X4_50)


def create_pdf(path, dark):
    c = canvas.Canvas(str(path), pagesize=(210*mm, 297*mm), invariant=1)
    c.setTitle('Granulyx FM Quick Reference v1 - ' + ('dark' if dark else 'light'))
    c.setFillColorRGB(.08, .25, .38)
    c.setFont('Helvetica-Bold', 18)
    c.drawString(20*mm, 272*mm, 'GRANULYX FM')
    c.setFont('Helvetica-Bold', 12)
    c.drawString(20*mm, 260*mm, 'QUICK PHOTO REFERENCE CARDS / v1')
    c.setFont('Helvetica', 10)
    c.drawString(20*mm, 250*mm, 'Experimental research. Coarse stones about 4.75-20 mm.')
    c.drawString(20*mm, 238*mm, '1. Print at actual size / 100%. Turn off fit-to-page.')
    c.drawString(20*mm, 230*mm, '2. Measure the 100 mm bar and BOTH axes of each marker.')
    c.drawString(20*mm, 222*mm, '3. Record your actual ruler readings in Settings.')
    for marker_id, x in [(10, 30), (11, 120)]:
        c.setStrokeColorRGB(.65, .65, .65); c.setLineWidth(.2*mm)
        c.setDash(2*mm, 1*mm)
        c.rect(x*mm, 157*mm, 40*mm, 40*mm)
        c.setDash()
        c.setFillColorRGB(0, 0, 0)
        bits = cv2.aruco.generateImageMarker(DICTIONARY, marker_id, 6)
        for row in range(6):
            for col in range(6):
                if bits[row, col] == 0:
                    c.rect((x+5+col*5)*mm, (162+(5-row)*5)*mm, 5*mm, 5*mm, fill=1, stroke=0)
        c.setFont('Helvetica-Bold', 11)
        c.drawCentredString((x+20)*mm, 147*mm, f'Marker {marker_id}')
        c.setFont('Helvetica', 9)
        c.drawCentredString((x+20)*mm, 140*mm, '30 mm black outer edge')
    c.setStrokeColorRGB(0, 0, 0); c.setLineWidth(.3*mm)
    c.line(40*mm, 122*mm, 140*mm, 122*mm)
    for x in (40, 140): c.line(x*mm, 120*mm, x*mm, 124*mm)
    c.setFont('Helvetica', 10)
    c.drawString(40*mm, 113*mm, '100 mm between end ticks - measure before cutting')
    lines = [
        'Cut on the dashed lines. Keep the 5 mm white margins.',
        'Use a plain ' + ('dark' if dark else 'light') + ' matte background that contrasts with your stones.',
        'Put one card on each opposite side of the sample area.',
        'Both cards and stones must rest on the SAME flat surface.',
        'Use dry stones in one layer, with gaps. Hold the phone parallel.',
        'Do not use the curved plate rim as a measuring surface.',
        'Confirm the stone area after taking or importing your photo.',
        'Mass is a geometric estimate. Fine material and pan are unknown.',
        'FM is unavailable. Check results with physical sieve testing.',
    ]
    for i, line in enumerate(lines): c.drawString(20*mm, (96-i*7)*mm, line)
    c.setFont('Helvetica', 8)
    c.drawString(20*mm, 19*mm, 'DICT_4X4_50 | two 40 x 40 mm cards | verified printing is not accuracy evidence')
    c.showPage(); c.save()


def fixture():
    image = np.full((1400, 2200, 3), 240, np.uint8)
    for marker_id, x in [(10, 100), (11, 1800)]:
        image[550:850, x:x+300] = cv2.cvtColor(cv2.aruco.generateImageMarker(DICTIONARY, marker_id, 300), cv2.COLOR_GRAY2BGR)
    for x, y, radius in [(750, 450, 40), (1100, 700, 60), (1400, 1000, 80)]:
        cv2.circle(image, (x,y), radius, (35,40,45), -1)
    return image


def main():
    output=ROOT/'output/quick-photo'; output.mkdir(parents=True,exist_ok=True)
    assets=ROOT/'app/src/main/assets/trays'; assets.mkdir(parents=True,exist_ok=True)
    for dark in (False,True):
        name=f'granulyx-quick-reference-{"dark" if dark else "light"}-v1.pdf'
        create_pdf(output/name,dark); (assets/name).write_bytes((output/name).read_bytes())
    image=fixture()
    _, ids, _ = cv2.aruco.ArucoDetector(DICTIONARY).detectMarkers(image)
    assert set(ids.ravel()) == {10,11}
    cv2.imwrite(str(ROOT/'core/cv/src/androidTest/assets/synthetic-quick.jpg'),image)
    print('Generated two vector reference PDFs and one synthetic quick fixture.')


if __name__ == '__main__': main()
