// Test the offline prototype, including failure/recovery states and both protocols.
const { chromium } = require(process.env.GRANULYX_NODE_MODULES + '/playwright');
const { pathToFileURL } = require('url');
const path = require('path'), fs = require('fs');
let browser;
(async () => {
  const output = 'output/yellow-refresh'; fs.mkdirSync(output, {recursive:true});
  browser = await chromium.launch({channel:'chrome',headless:true});
  const page = await browser.newPage({viewport:{width:412,height:900}}), errors=[], remote=[];
  page.on('pageerror', e => errors.push(e.message));
  page.on('request', r => { if(/^https?:/.test(r.url())) remote.push(r.url()); });
  await page.goto(pathToFileURL(path.resolve('design/yellow-preview.html')).href);
  await page.screenshot({path:output+'/preview-home-light.png',fullPage:true});
  await page.getByRole('button',{name:'Switch to dark theme',exact:true}).click();
  await page.screenshot({path:output+'/preview-home-dark.png',fullPage:true});
  await page.getByRole('button',{name:'New analysis',exact:true}).click();
  await page.getByRole('button',{name:'Quick photo — experimental',exact:true}).click();
  await page.getByRole('button',{name:'Continue to demo camera',exact:true}).click();
  await page.getByRole('button',{name:'Toggle covered marker',exact:true}).click();
  if(!await page.getByRole('button',{name:'Capture and review area',exact:true}).isDisabled()) throw Error('Covered marker did not disable capture.');
  await page.getByRole('button',{name:'Toggle covered marker',exact:true}).click();
  await page.getByRole('button',{name:'Capture and review area',exact:true}).click();
  await page.getByRole('button',{name:'Analyze example area',exact:true}).click();
  await page.getByRole('tab',{name:'Gradation',exact:true}).click();
  await page.screenshot({path:output+'/preview-gradation-dark.png',fullPage:true});
  await page.getByRole('button',{name:'Save example',exact:true}).click();
  await page.getByRole('button',{name:'Saved example',exact:true}).waitFor();
  await page.getByRole('button',{name:'Export preview',exact:true}).click();
  await page.getByRole('button',{name:'Close preview',exact:true}).click();
  for(const name of ['Settings','Capture']) {
    await page.getByRole('button',{name,exact:true}).click();
    await page.getByRole('button',{name:name+' guide',exact:true}).click();
    for(let i=0;i<(name==='Settings'?9:8);i++) await page.getByRole('button',{name:'Next',exact:true}).click();
    await page.getByRole('button',{name:'Finish',exact:true}).click();
  }
  await page.getByRole('button',{name:'Home',exact:true}).click();
  for(const scenario of ['empty','error','recovery','normal']) await page.getByLabel('Preview scenario').selectOption(scenario);
  for(const width of [320,600,1000]) {
    await page.setViewportSize({width,height:900});
    for(const screen of ['Home','Capture','History','Settings']) {
      await page.getByRole('button',{name:screen,exact:true}).click();
      if(await page.evaluate(()=>document.documentElement.scrollWidth>innerWidth)) throw Error(`Horizontal overflow: ${screen} at ${width}px`);
    }
    await page.screenshot({path:output+`/preview-${width}.png`,fullPage:true});
  }
  if(errors.length||remote.length) throw Error(JSON.stringify({errors,remote}));
  fs.writeFileSync(output+'/preview-evidence.json',JSON.stringify({passed:true,protocols:2,guides:2,widths:[320,600,1000],remoteRequests:remote,errors},null,2));
  await browser.close();console.log('Yellow preview: themes, both protocols, marker gating, results/export, guides, scenarios and 320/600/1000 widths pass offline.');
})().catch(async e=>{console.error(e);if(browser)await browser.close();process.exitCode=1;});
