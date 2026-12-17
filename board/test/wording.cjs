const assert = require('node:assert/strict');

module.exports = async function checkWording(page) {
  assert.match(await page.title(), / · Mirror$/);
  assert.equal(await page.locator('#file-head .wordmark').textContent(), 'Mirror');
  const ui = await page.evaluate(() => {
    const elements = [...document.querySelectorAll('button, [title], [aria-label]')]
      .filter(el => el.getClientRects().length);
    // A preview's own semantics can include a "Close" button.
    const walker = document.createTreeWalker(document.body, NodeFilter.SHOW_TEXT);
    const copy = [];
    while (walker.nextNode()) {
      const parent = walker.currentNode.parentElement;
      if (parent.getClientRects().length && !parent.closest('[data-sem]')) copy.push(walker.currentNode.textContent);
    }
    const text = copy.join(' ');
    // "Close inspector" is an action, separate from the old Close grade.
    const labels = elements.flatMap(el => {
      const label = el.getAttribute('aria-label');
      return el.matches('.panel-head button.close') && /^Close (inspector|comments)$/.test(label)
        ? [el.title] : [el.title,label];
    });
    return [text,...labels].join('\n');
  });
  assert.doesNotMatch(ui, /\b(?:JVM|live|match|close|differs|real images)\b/i);
  assert.equal(await page.locator('#real-images, #live, #open-live, #interact, #zoom, #zoom-menu, #capture-status, .feature-count, .grade, .tile-views:visible').count(), 0);
  assert.match(await page.locator('#board-surface').getAttribute('src'), /[?&]images=proxy(?:&|$)/);
};
