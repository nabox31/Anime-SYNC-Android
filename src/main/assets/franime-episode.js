// One step per call, so client-side navigation and hydration can finish between steps.
(function (q) {
    if (location.protocol !== 'https:' || !['franime.fr', 'www.franime.fr'].includes(location.hostname)) return {};
    const label = e => (e.innerText || e.textContent || '').trim().replace(/\s+/g, ' ');
    const buttons = [...document.querySelectorAll('button')];
    const here = new URL(location.href);
    const exact = u => u.searchParams.get('s') === String(q.season) && u.searchParams.get('ep') === String(q.episode) &&
        u.searchParams.get('lang') === q.lang && /^\d+$/.test(u.searchParams.get('anime_id') || '');
    if (!exact(here) || location.href !== q.url) return {};
    const menu = buttons.find(b => /^lecteur\s+/i.test(label(b)) && b.hasAttribute('aria-haspopup'));
    if (!menu) return {};
    const provider = e => label(e).replace(/^lecteur\s+/i, '').trim();
    if (q.select && provider(menu) === q.select) return {selected:true};
    const options = [...document.querySelectorAll('[role="listbox"] [role="option"]')].filter(e => /^lecteur\s+/i.test(label(e)));
    if (!options.length) {
        if (menu.getAttribute('aria-expanded') !== 'true') menu.click();
        return {};
    }
    if (q.select) {
        const chosen = options.find(o => provider(o) === q.select);
        if (chosen) chosen.click();
        return {};
    }
    return {};
})
