from pathlib import Path
from playwright.sync_api import sync_playwright
with sync_playwright() as pw:
    browser = pw.chromium.launch(args=['--no-sandbox'])
    page = browser.new_page(viewport={'width':360,'height':780})
    page.set_default_timeout(2000)
    page.on('pageerror',lambda e:print(e))
    page.goto(Path('src/main/assets/index.html').resolve().as_uri())
    for i in range(3):
        page.click('#add')
        page.locator('#chips button').first.click()
        page.click('form .action')
    page.reload()
    assert '1 over' in page.inner_text('main')
    page.get_by_text('Edit',exact=True).first.click()
    page.locator('#chips button').last.click()
    page.click('form .action')
    assert 'Porotta, Soft drink' in page.inner_text('main')
    page.get_by_text('Edit',exact=True).first.click()
    page.click('#delete')
    assert 'over' not in page.inner_text('main')
    page.get_by_text('Undo removal').click()
    page.get_by_text('Settings').click()
    page.click('#plus')
    page.click('#motion')
    page.click('#spending')
    page.get_by_text('Month',exact=True).click()
    assert page.locator('body.still').count()==1
    assert '₹' not in page.inner_text('main')
    assert page.locator('nav [aria-current=page]').inner_text()=='Month'
    page.get_by_text('Settings').click()
    page.click('#motion')
    page.click('#spending')
    page.get_by_text('Year',exact=True).click()
    page.click('#prev')
    page.locator('.grid button').first.click()
    assert '0 of 2' in page.inner_text('main')
    page.get_by_text('Back to this month').click()
    assert '3 of 3' in page.inner_text('main')
    assert page.evaluate('document.documentElement.scrollWidth')==360
    page.click('#earlier')
    page.click('#later')
    assert '3 of 3' in page.inner_text('main')
    for width in [320,360,412,600]:
        page.set_viewport_size({'width':width,'height':740})
        assert page.locator('.hero svg').bounding_box()['y'] + page.locator('.hero svg').bounding_box()['height'] <= page.locator('.track').bounding_box()['y']
        assert page.evaluate('document.documentElement.scrollWidth') == width
    page.click('#daily')
    page.reload()
    assert page.is_disabled('#daily')
    assert '10 XP' in page.inner_text('.game')
    page.click('#shelf')
    assert 'Earned' in page.inner_text('#badges')
    page.evaluate('goBack()')
    page.evaluate('window.Phone={shareCard:s=>window.image=s}')
    page.click('#share')
    images=set()
    for option in page.locator('#styles button').all():
        option.click()
        page.click('#sendCard')
        assert page.evaluate("window.image.startsWith('data:image/png;base64,') && window.image.length<4000000")
        images.add(page.evaluate('window.image'))
    assert len(images)==3
    assert page.evaluate("document.querySelector('canvas').width===1080 && document.querySelector('canvas').height===1350")
    page.evaluate('goBack()')
    page.evaluate('window.Phone={version:()=>"test",updateState:()=>JSON.stringify({message:"Downloading",busy:true,total:2048,received:1024})}')
    page.get_by_text('Settings').click()
    assert page.is_disabled('#update')
    assert '50%' in page.inner_text('#bytes')
    assert page.locator('#download').evaluate('p=>p.position') == 0.5
    page.emulate_media(reduced_motion='reduce')
    for width in [320,360,412,600]:
        page.set_viewport_size({'width':width,'height':400})
        for tab in page.locator('nav button').all():
            tab.click()
            assert page.evaluate('''()=>{
                const active=document.querySelector('nav .active svg').getBoundingClientRect()
                const dot=document.querySelector('#contour circle').getBoundingClientRect()
                return Math.abs(active.x+active.width/2-dot.x-dot.width/2)<1
            }''')
            nav=page.locator('nav').bounding_box()
            path=page.locator('#contour path').get_attribute('d')
            feed=page.locator('#feed')
            feed.evaluate('el=>el.scrollTop=el.scrollHeight')
            assert feed.evaluate('el=>el.scrollTop')>0
            assert page.evaluate('window.scrollY')==0
            assert page.locator('nav').bounding_box()==nav
            assert page.locator('#contour path').get_attribute('d')==path
    print('PASS')
