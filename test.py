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
        page.get_by_text('Porotta',exact=True).last.click() if not i else page.locator('#chips button').first.click()
        page.click('form .action')
    page.reload()
    assert '1 over' in page.inner_text('main')
    page.get_by_text('Remove').first.click()
    assert 'over' not in page.inner_text('main')
    page.get_by_text('Undo removal').click()
    page.get_by_text('Settings').click()
    page.click('#plus')
    page.get_by_text('Year',exact=True).click()
    page.click('#prev')
    page.locator('.grid button').first.click()
    assert '0 of 2' in page.inner_text('main')
    page.get_by_text('Back to this month').click()
    assert '3 of 3' in page.inner_text('main')
    assert page.evaluate('document.documentElement.scrollWidth')==360
    print('PASS')
