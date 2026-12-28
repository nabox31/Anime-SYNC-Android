// Read and operate the same controls that are visible on the episode page.
// No connection to Android, no access to cross-origin frames or network traffic.
(function (episode, action, index) {
    var episodes = document.querySelector('select#selectEpisodes');
    var readers = document.querySelector('select#selectLecteurs, select#selectPlayer, select[name="player"], .selectpicker.select-server');
    var frame = document.querySelector('iframe#playerDF, .video-content iframe, .player iframe, #player iframe, iframe[allowfullscreen]');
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
    if (episodes) {
        if (action === 'init') {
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
        if (action === 'reader') choose(readers, index);
        for (var i = 0; i < Math.min(readers.options.length, 20); i++) {
            result.choices.push(readers.options[i].text.slice(0, 40));
        }
        result.current = readers.selectedIndex;
    }
    if (action === 'extract') {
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
    if (frame && (action === 'init' || action === 'reader' || action === 'focus')) {
        frame.scrollIntoView({block: 'center'});
    }
    return result;
})
