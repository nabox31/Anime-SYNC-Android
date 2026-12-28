// Read and operate the same controls that are visible on the episode page.
// No connection to Android, no access to cross-origin frames or network traffic.
(function (episode, action, index) {
    var voir = /^(www\.)?voiranime\.rip$/i.test(location.hostname);
    var menu = voir && document.querySelector('select#epLecteurSelect');
    var episodes = document.querySelector(menu ? 'select#episodeSelector' : 'select#selectEpisodes');
    var readers = menu || document.querySelector('select#selectLecteurs, select#selectPlayer, select[name="player"], .selectpicker.select-server');
    var frame = menu ? document.querySelector('iframe#videoPlayer') : document.querySelector('iframe#playerDF, .video-content iframe, .player iframe, #player iframe, iframe[allowfullscreen]');
    var result = { choices: [], current: -1, links: [], episode: null };
    function choose(menu, i) {
        if (menu && menu.options[i] && !menu.options[i].disabled && menu.selectedIndex !== i) {
            menu.selectedIndex = i;
            menu.dispatchEvent(new Event('change', {bubbles: true}));
        }
    }
    function number(option) {
        var m = /^\s*[eé]pisode\s+0*(\d{1,4})\s*$/i.exec(option.text);
        return m ? Number(m[1]) : 0;
    }
    function usable(option) {
        if (!option || option.disabled || option.closest('optgroup[disabled]')) return false;
        if (!menu) return true;
        var flag = option.getAttribute('data-restricted');
        if (menu.disabled || (flag !== null && !/^(false|0)$/i.test(flag.trim()))) return false;
        try {
            var url = new URL(option.value, document.baseURI);
            return !!option.value.trim() && url.protocol === 'https:' && !url.username && !url.password &&
                !url.port && url.hostname.indexOf('.') > 0;
        } catch (e) { return false; }
    }
    if (episodes) {
        if (action === 'init' && !menu) {
            for (var n = 0; n < episodes.options.length; n++) {
                if (number(episodes.options[n]) === episode) {
                    choose(episodes, n);
                    break;
                }
            }
        }
        var option = episodes.options[episodes.selectedIndex];
        result.episode = option ? number(option) : 0;
    }
    if (readers && readers.options) {
        if ((action === 'reader' || (menu && action === 'init' && index >= 0)) &&
                (!menu || result.episode === null || result.episode === episode) &&
                usable(readers.options[index])) {
            // Operate only the reader explicitly selected in the app. Do not visit all hosts.
            var button = menu && document.querySelector('#vrReaderButtons button[data-ep-reader="' + index + '"]');
            if (button && !button.disabled) button.click();
            else choose(readers, index);
        }
        for (var i = 0; i < Math.min(readers.options.length, 32); i++) {
            result.choices.push(usable(readers.options[i]) ? readers.options[i].text.slice(0, 40) : null);
        }
        result.current = readers.selectedIndex;
    }
    if (action === 'extract' && (!menu || usable(menu.options[menu.selectedIndex]))) {
        var nodes = document.querySelectorAll('video, video source');
        for (var j = 0; j < Math.min(nodes.length, 12); j++) {
            var url = nodes[j].currentSrc || nodes[j].src;
            if (url && /^https:\/\//i.test(url) && url.length <= 4096) {
                result.links.push({url: url, type: (nodes[j].type || 'video/*').slice(0, 80)});
            }
        }
        if (frame && /^https:\/\//i.test(frame.src) && frame.src.length <= 4096) {
            result.links.push({url: frame.src, type: ''});
        }
    }
    var target = (menu && document.querySelector('#epPlayerWrap')) || frame;
    if (target && (action === 'init' || action === 'reader' || action === 'focus')) {
        target.scrollIntoView({block: 'center'});
    }
    return result;
})
