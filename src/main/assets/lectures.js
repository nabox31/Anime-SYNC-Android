'use strict';
const params = new URLSearchParams(location.search);
const entrySlug = params.get('entry');
document.documentElement.dataset.theme = params.get('theme') || 'original';
document.documentElement.classList.toggle('day', params.get('light') === '1');
const app = document.querySelector('#app');
const titles = new Map(catalogue.map(row => [row[0], row]));
const novels = [["Re:Zero", "Tappei Nagatsuki", "Tome 1 · Lire un extrait", "https://actualitte.com/livres/61001/extraits/re-zero-re-vivre-dans-un-autre-monde-a-partir-de-zero-tome-1-tappei-nagatsuki-shinichirou-otsuka-9782373020304"], ["Re:Zero", "Tappei Nagatsuki", "Tome 2 · Voir la fiche", "https://actualitte.com/livres/61002/extraits/re-zero-re-vivre-dans-un-autre-monde-a-partir-de-zero-tome-2-tappei-nagatsuki-shinichirou-otsuka-9782373020311"], ["Spice & Wolf", "Isuna Hasekura", "Lire un extrait", "https://actualitte.com/livres/812546/extraits/spice-wolf-isuna-hasekura-ayakura-jyuu-9782373021325"]].map(([name, author, volume, url]) => ({ name, author, volume, url }));
const norm = text => String(text).normalize('NFD').replace(/[\u0300-\u036f]/g, '').toLowerCase().replace(/[^a-z0-9]+/g, ' ').trim();
const get = (key, fallback) => { try { return JSON.parse(localStorage.getItem(key)) ?? fallback } catch { return fallback } };
const put = (key, value) => { try { localStorage.setItem(key, JSON.stringify(value)) } catch {} };
const favorites = new Set(get('stars', []));
let query = '', section = 'Tout', limit = 36, epoch = 0, chapterLimit = 60, chapterSearch = '', reverse = false;
let reading = null, observer, libraryTop = 0;

function node(tag, cls = '', text = '') {
  const element = document.createElement(tag);
  element.className = cls;
  element.textContent = text;
  return element;
}
function btn(label, action, cls = '') {
  const button = node('button', cls, label);
  button.onclick = action;
  return button;
}
function input(label, value, change) {
  const field = node('input');
  field.type = 'search';
  field.placeholder = label;
  field.setAttribute('aria-label', label);
  field.value = value;
  field.oninput = () => change(field.value);
  return field;
}
function cover(slug, cls) {
  const holder = node('span', 'poster ' + cls);
  holder.setAttribute('aria-hidden', 'true');
  const letters = titles.get(slug)[1].trim().split(/\s+/).slice(0, 2).map(word => word[0]).join('');
  holder.dataset.initials = letters.toLocaleUpperCase('fr');
  const img = node('img');
  img.alt = '';
  img.loading = 'lazy';
  img.onerror = () => { img.hidden = true };
  img.src = 'https://cdn.jsdelivr.net/gh/Anime-Sama/IMG@img/contenu/thumb/' + slug + '.webp';
  holder.append(img);
  return holder;
}
function go(parts) { location.hash = parts.map(encodeURIComponent).join('/') }
function goBack() {
  const parts = location.hash.slice(1).split('/').map(decodeURIComponent);
  if (!titles.has(parts[0])) return false;
  if (!parts[2] && entrySlug === parts[0]) return false;
  go(parts[2] ? parts.slice(0, 2) : []);
  return true;
}
function mast() {
  const header = node('header', 'mast');
  header.append(node('b', '', 'Anime-SYNC'), node('span', '', 'Lectures'));
  return header;
}
function library() {
  app.append(mast(), node('h1', '', 'Bibliothèque'));
  const recent = get('recent', null);
  const resume = recent && titles.has(recent.slug);
  const featured = resume ? recent.slug : 'lecteur-omniscient';
  const story = btn('', () => {
    libraryTop = scrollY;
    go(resume ? [featured, recent.group, recent.id] : [featured]);
  }, 'feature');
  const copy = node('section');
  const mark = resume && get('progress:' + featured + ':' + recent.group, null);
  const position = mark && mark.id === recent.id ? ' · p. ' + mark.page : '';
  copy.append(node('small', '', resume ? 'Reprendre' : 'À découvrir'),
    node('strong', '', titles.get(featured)[1]),
    node('span', '', resume ? recent.label + position + ' →' : 'Voir les chapitres →'));
  story.append(cover(featured, ''), copy);
  const tabs = node('nav', 'tabs');
  tabs.setAttribute('aria-label', 'Filtrer les lectures');
  for (const name of ['Tout', 'Manhwas', 'Light novels', 'Favoris']) {
    tabs.append(btn(name, () => { section = name; limit = 36; draw() }));
  }
  const search = input('Titre, série ou auteur…', query, value => { query = value; limit = 36; draw() });
  const count = node('p', 'count');
  count.setAttribute('role', 'status');
  const grid = node('div', 'grid'), books = node('div');
  const more = btn('Afficher plus de séries', () => { limit += 36; draw() }, 'more');
  app.append(story, tabs, search, count, books, grid, more);

  function draw() {
    const terms = norm(query).split(' ').filter(Boolean);
    const matches = text => terms.every(term => norm(text).includes(term));
    const series = section === 'Light novels' ? [] : catalogue.filter(([slug, title]) =>
      (section !== 'Favoris' || favorites.has(slug)) && matches(title + ' ' + slug));
    const volumes = section === 'Manhwas' || section === 'Favoris' ? [] : novels.filter(book =>
      matches(book.name + ' ' + book.author + ' ' + book.volume));
    story.hidden = terms.length > 0 || section !== 'Tout';
    for (const tab of tabs.children) {
      const active = tab.textContent === section;
      tab.classList.toggle('active', active);
      tab.setAttribute('aria-pressed', String(active));
    }
    const label = (n, singular, plural) => n + ' ' + (n === 1 ? singular : plural);
    count.textContent = [series.length && label(series.length, 'série', 'séries'),
      volumes.length && label(volumes.length, 'tome', 'tomes')].filter(Boolean).join(' · ');
    books.replaceChildren();
    grid.replaceChildren();
    if (volumes.length) {
      const group = node('details');
      group.open = section === 'Light novels' || terms.length > 0;
      group.append(node('summary', '', 'Light novels en français'));
      for (const book of volumes) {
        const link = node('a', 'novel'), text = node('div');
        link.href = book.url;
        text.append(node('strong', '', book.name), node('small', '', book.author + ' · ' + book.volume));
        link.append(text, node('b', '', '↗'));
        group.append(link);
      }
      books.append(group);
    }
    for (const [slug, title, vf] of series.slice(0, limit)) {
      const tile = btn('', () => { libraryTop = scrollY; go([slug]) }, 'tile');
      tile.append(cover(slug, ''), node('strong', '', title),
        node('small', '', [favorites.has(slug) ? '★ Favori' : '', vf ? 'VF' : 'Anime-Sama'].filter(Boolean).join(' · ')));
      grid.append(tile);
    }
    more.hidden = limit >= series.length;
    if (!series.length && !volumes.length) {
      count.textContent = section === 'Favoris' && !query ? 'Ajoute une série aux favoris depuis sa fiche.' : 'Aucun titre trouvé.';
      if (query) books.append(btn('Effacer la recherche', () => { search.value = ''; query = ''; draw(); search.focus() }));
    }
  }
  draw();
  requestAnimationFrame(() => { if (!location.hash.slice(1)) scrollTo(0, libraryTop) });
}

// The previous single-series reader shipped this VF chapter index with the app.
const includedPages = [3,6,4,7,6,5,7,5,7,5,8,6,5,5,6,8,8,5,7,7,7,8,7,6,7,7,6,6,6,6,7,7,7,7,8,7,7,7,9,8,8,8,10,8,9,8,8,8,7,7,7,8,9,9,11,9,7,7,9,8,8,9,8,9,10,9,7,9,7,8,4,8,8,8,8,8,7,8,9,8,9,9,8,8,9,8,8,9,8,6,5,7,8,6,8,6,8,7,8,7,7,11,6,6,8,7,5,5,6,5,5,6,6,5,4,7,8,4,6,5,5,5,5,6,6,6,7,8,7,8,7,9,8,7,9,8,8,6,7,5,7,6,8,6,5,6,6,6,7,8,8,8,8,8,8,8,8,7,6,7,7,9,9,8,9,8,7,6,8,9,7,8,9,8,8,8,9,11,8,10,9,7,8,7,7,14,11,11,11,12,12,13,11,12,16,11,11,10,13,11,12,13,13,11,10,9,7,11,14,9,8,9,9,7,9,11,6,10,9,8,13,8,8,11,10,7,9,7,8,7,10,12,9,9,9,9,9,10,10,13,8,10,10,12,10,11,10,11,11,11,11,10,10,11,8,9,12,11,10,8,12,17,15,9,8,11,10,10,14,14,12,10,9,15,8,13,11,10,10,12,12,15,12,4,3,4,3,4,4,4,4,5,5,5,5,14,11,18,11,25,17,17,21,15,15,13,15,12,11,14,15,11,13,13,13,13,13,12,12,11,11];
function included(path) {
  if (path === '/fiche?s=lecteur-omniscient') {
    return {summary: '', genres: [], groups: [['VF', 'scan/vf']], bundled: true};
  }
  if (path === '/chapitres?s=lecteur-omniscient&g=scan%2Fvf') {
    return {name: 'Lecteur Omniscient', bundled: true, chapters: includedPages.map((pages, i) =>
      [i + 1, 'Chapitre ' + i, pages])};
  }
  return null;
}
async function load(path, field) {
  const key = 'meta:' + path, cached = get(key, null);
  if (cached && Date.now() - cached.time < 6 * 3600000) return cached.value;
  try {
    const response = await fetch(path);
    if (!response.ok) throw Error();
    const value = await response.json();
    if (!Array.isArray(value[field])) throw Error();
    put(key, {time: Date.now(), value});
    return value;
  } catch (error) {
    if (cached) return cached.value;
    const fallback = included(path);
    if (fallback) return fallback;
    throw error;
  }
}
function loading(text){const e=node('p','muted',text);e.setAttribute('role','status');app.append(e);return e}
function fail(area){area.replaceChildren(node('p','empty','Source indisponible. Vérifie ta connexion puis réessaie.'),btn('Réessayer',route))}
async function detail(slug,requested,id,myEpoch){
 const title=titles.get(slug)[1],base='/fiche?s='+slug;
 if(!id){app.append(mast(),btn(entrySlug===slug?'‹ Catalogue':'‹ Bibliothèque',()=>{if(entrySlug===slug)location.assign('/catalogue');else go([])},'back'));const hero=node('div','hero'),label=node('div');hero.append(cover(slug,'cover'),label);
 label.append(node('small','','Anime-Sama'),node('h1','',title));const star=btn('',()=>{if(favorites.has(slug))favorites.delete(slug);else favorites.add(slug);put('stars',[...favorites]);star.textContent=favorites.has(slug)?'★ En favoris':'☆ Favori'});star.textContent=favorites.has(slug)?'★ En favoris':'☆ Favori';label.append(star);app.append(hero)}
 const pending=loading('Chargement de la fiche…');
 try{
 const info=await load(base,'groups');if(epoch!==myEpoch)return;
 const groups=info.groups;const recent=get('recent',null);
 const preferred=requested || (recent?.slug===slug ? recent.group : '');
 const chosen=groups.find(g=>g[1]===preferred)||groups[0];
 if(!id){if(info.genres.length)pending.before(node('p','muted',info.genres.join(' · ')));
 if(info.summary){const d=node('details');d.append(node('summary','','Synopsis'),node('p','',info.summary));pending.before(d)}
 if(groups.length>1){const select=node('select');select.setAttribute('aria-label','Partie de la série');for(const [label,path] of groups){const o=node('option','',label);o.value=path;o.selected=chosen[1]===path;select.append(o)}select.onchange=()=>{chapterSearch='';chapterLimit=60;go([slug,select.value])};pending.before(select)}}
 if(!chosen){pending.textContent='Aucun chapitre VF référencé sur cette fiche.';return}
 const group=chosen[1];pending.textContent='Chargement des chapitres…';
 const data=await load('/chapitres?s='+slug+'&g='+encodeURIComponent(group),'chapters');if(epoch!==myEpoch)return;
 const rows=data.chapters;if(!rows.length){pending.textContent='Aucune page disponible dans cette partie.';return}
 pending.remove();const key='progress:'+slug+':'+group,progress=get(key,null);
 const index=rows.findIndex(x=>x[0]===Number(id));
 if(id){
   if(index>=0 && (!requested || group===requested))reader(slug,group,data,index,key);
   else app.append(node('p','empty','Ce chapitre est indisponible.'),btn('Voir les chapitres',()=>go([slug,group])));
   return;
 }
 if(data.bundled)app.append(node('p','muted','Liste de chapitres incluse dans l’application. Les images nécessitent une connexion.'));
 const last=rows.find(x=>x[0]===progress?.id),start=last||rows[0];app.append(btn(last?'Reprendre · '+last[1]:'Lire · '+start[1],()=>go([slug,group,start[0]]),'primary start'),node('h2','',rows.length+' chapitres'));
 const tools=node('div','controls'),list=node('div'),more=btn('Afficher la suite',()=>{chapterLimit+=60;draw()},'more');
 const order=btn(reverse?'Récents ↓':'Premiers ↑',()=>{reverse=!reverse;order.textContent=reverse?'Récents ↓':'Premiers ↑';draw()});tools.append(input('Trouver un chapitre',chapterSearch,v=>{chapterSearch=v;chapterLimit=60;draw()}),order);app.append(tools,list,more);
 function draw(){list.replaceChildren();let filtered=rows.filter(x=>norm(x[1]).includes(norm(chapterSearch)));if(reverse)filtered=filtered.reverse();for(const [cid,label,n] of filtered.slice(0,chapterLimit)){const current=progress?.id===cid;const b=btn('',()=>go([slug,group,cid]),current?'row current':'row');b.append(node('strong','',label),node('small','',current?'Reprendre p. '+progress.page:n+' p. ›'));list.append(b)}more.style.display=filtered.length>chapterLimit?'':'none';if(!filtered.length)list.append(node('p','empty','Aucun chapitre correspondant.'))}draw();
 }catch{if(epoch===myEpoch)fail(pending)}
}
function reader(slug, group, data, idx, key) {
  const chapters = data.chapters, [id, label, total] = chapters[idx];
  const single = get('mode', 'strip') === 'page';
  const mark = get(key, {});
  let page = Math.max(1, Math.min(total, mark.id === id ? Number(mark.page) || 1 : 1));
  let active = true;
  document.body.classList.add('reading');
  app.replaceChildren();
  const bar = node('header', 'readbar'), caption = node('div');
  const menu = node('section', 'reader-menu');
  menu.id = 'reader-options';
  menu.hidden = true;
  const settings = btn('Options', () => {
    menu.hidden = !menu.hidden;
    settings.setAttribute('aria-expanded', String(!menu.hidden));
  });
  settings.setAttribute('aria-controls', menu.id);
  settings.setAttribute('aria-expanded', 'false');
  const pageInfo = node('small');
  caption.append(node('b', '', label), pageInfo);
  bar.append(btn('‹ Fiche', () => go([slug, group])), caption, settings);
  const stack = node('div', 'reader-head');
  const meter = node('progress', 'meter');
  meter.max = total;
  meter.setAttribute('aria-label', 'Progression dans le chapitre');
  const mode = node('select'), jump = node('select');
  const control = (label, field) => {
    const wrap = node('label', '', label);
    wrap.append(field);
    return wrap;
  };
  for (const [value, name] of [['strip','Défilement vertical'], ['page','Page par page']]) {
    const opt = node('option', '', name);
    opt.value = value;
    mode.append(opt);
  }
  mode.value = single ? 'page' : 'strip';
  mode.onchange = () => { put('mode', mode.value); route() };
  for (let n = 1; n <= total; n++) {
    const opt = node('option', '', 'Page ' + n);
    opt.value = n;
    jump.append(opt);
  }
  jump.onchange = () => {
    menu.hidden = true;
    settings.setAttribute('aria-expanded', 'false');
    remember(Number(jump.value));
    if (single) showPage();
    else strip.children[page - 1].scrollIntoView();
  };
  menu.append(control('Affichage', mode), control('Aller à', jump));
  stack.append(bar, menu, meter);
  const strip = node('div', 'strip'), end = node('nav', 'end'), foot = node('p', 'read-foot');
  app.append(stack, strip, foot, end);

  function remember(n) {
    if (!active) return;
    page = n;
    put(key, {id, page});
    jump.value = String(n);
    meter.value = n;
    pageInfo.textContent = titles.get(slug)[1] + ' · ' + n + '/' + total;
  }
  function panel(n) {
    const frame = node('figure'), image = node('img');
    frame.dataset.page = n;
    image.loading = single || n === page ? 'eager' : 'lazy';
    image.alt = label + ' · Page ' + n;
    const url = 'https://anime-sama.tv/s2/scans/' + encodeURIComponent(data.name) + '/' + id + '/' + n + '.jpg';
    image.onload = () => { frame.style.minHeight = '0' };
    image.onerror = () => {
      const retry = btn('Page ' + n + ' · Réessayer', () => { frame.replaceChildren(image); image.src = url });
      frame.replaceChildren(retry);
    };
    image.src = url;
    frame.append(image);
    return frame;
  }
  function move(direction) {
    const next = page + direction;
    if (single && next > 0 && next <= total) {
      remember(next);
      showPage();
    } else if (chapters[idx + direction]) {
      go([slug, group, chapters[idx + direction][0]]);
    }
  }
  function buttons() {
    const prev = btn(single && page > 1 ? '← Page' : '← Chapitre', () => move(-1));
    prev.disabled = idx === 0 && (!single || page === 1);
    const next = btn(single && page < total ? 'Page →' : 'Chapitre suivant →', () => move(1), 'primary');
    if (idx === chapters.length - 1 && (!single || page === total)) {
      next.textContent = 'Retour aux chapitres';
      next.onclick = () => go([slug, group]);
    }
    end.replaceChildren(prev, next);
  }
  function showPage() {
    strip.replaceChildren(panel(page));
    foot.textContent = 'Page ' + page + ' sur ' + total;
    buttons();
    scrollTo(0, 0);
  }
  put('recent', {slug, group, id, label});
  remember(page);
  if (single) showPage();
  else {
    for (let n = 1; n <= total; n++) {
      const frame = panel(n);
      frame.style.minHeight = '65vh';
      strip.append(frame);
    }
    if (page > 1) strip.children[page - 1].scrollIntoView();
    observer = new IntersectionObserver(entries => {
      const at = entries.find(entry => entry.isIntersecting);
      if (at) remember(Number(at.target.dataset.page));
    }, {rootMargin:'-18% 0px -65% 0px'});
    for (const frame of strip.children) observer.observe(frame);
    foot.textContent = 'Fin du ' + label.toLowerCase();
    buttons();
  }
  strip.onclick = event => {
    if (event.target.tagName !== 'IMG') return;
    menu.hidden = true;
    settings.setAttribute('aria-expanded', 'false');
    document.body.classList.toggle('hidebar');
  };
  reading = () => { active = false; if (observer) observer.disconnect() };
}

let priorSlug='';
function route(){if(reading)reading();reading=null;const myEpoch=++epoch;document.body.className='';app.replaceChildren();scrollTo(0,0);
 const parts=location.hash.slice(1).split('/').map(decodeURIComponent),slug=parts[0];if(slug!==priorSlug){chapterSearch='';chapterLimit=60;priorSlug=slug}
 if(!titles.has(slug)){library();return}detail(slug,parts[1],parts[2],myEpoch);}
onhashchange=route;route();
