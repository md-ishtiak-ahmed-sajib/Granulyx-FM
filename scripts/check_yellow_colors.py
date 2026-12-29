"""Audit actual Compose palette declarations; no generated palette or dependency."""
import json
import re
from pathlib import Path

ROOT = Path(__file__).resolve().parents[1]
SOURCE = ROOT / 'app/src/main/kotlin/com/granulyx/fm/ui/DesignSystem.kt'

def luminance(hex_color):
    channels=[int(hex_color[n:n+2],16)/255 for n in (0,2,4)]
    linear=[x/12.92 if x<=0.04045 else ((x+0.055)/1.055)**2.4 for x in channels]
    return sum(x*y for x,y in zip(linear,(0.2126,0.7152,0.0722)))

def contrast(a,b):
    high,low=sorted((luminance(a),luminance(b)),reverse=True)
    return (high+0.05)/(low+0.05)

def main():
    text=SOURCE.read_text(encoding='utf-8')
    checks=[]
    for theme in ('Light','Dark'):
        scheme=re.search(rf'internal val Yellow{theme}Scheme = .*?\((.*?)\n\)',text,re.S).group(1)
        # Palette-role calls end at the line before the next declaration.
        block=text.split(f'internal val Yellow{theme}Roles = ResearchUiColors(',1)[1].split('\ninternal val ',1)[0].split('\nval LocalResearchUiColors',1)[0]
        declarations=(scheme+'\n'+block).replace('Color.White','Color(0xFFFFFFFF)').replace('Color.Black','Color(0xFF000000)')
        colors=dict(re.findall(r'(\w+)\s*=\s*Color\(0xFF([0-9A-Fa-f]{6})\)',declarations))
        if theme == 'Light':
            assert colors['background'] == 'F4F78B', 'The user-specified lemon background changed.'
        for ink,fill,threshold in [('onSurface','surface',4.5),('onBackground','background',4.5),('primary','surface',4.5),('primary','background',4.5),('onSurfaceVariant','surface',4.5),('onSurfaceVariant','background',4.5),('onPrimaryContainer','primaryContainer',4.5),('onSecondaryContainer','secondaryContainer',4.5),('onErrorContainer','errorContainer',4.5),('onAction','action',4.5),('onSuccessContainer','successContainer',4.5),('onWarningContainer','warningContainer',4.5),('outline','surface',3),('outline','background',3),('chartEstimate','surface',3),('chartComparison','surface',3)]:
            value=contrast(colors[ink],colors[fill])
            checks.append(dict(theme=theme,ink=ink,fill=fill,foreground='#'+colors[ink],background='#'+colors[fill],ratio=value,minimum=threshold,passed=value>=threshold))
    result=dict(checks=checks,passed=all(x['passed'] for x in checks),exactLightBackground='#F4F78B')
    output=ROOT/'output/yellow-refresh/contrast.json';output.parent.mkdir(parents=True,exist_ok=True);output.write_text(json.dumps(result,indent=2),encoding='utf-8')
    print(f"Contrast: {len(checks)} pairs; minimum text {min(x['ratio'] for x in checks if x['minimum']==4.5):.2f}:1; passed={result['passed']}")
    if not result['passed']: raise SystemExit(1)

if __name__=='__main__': main()
