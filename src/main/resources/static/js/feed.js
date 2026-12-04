const grid=document.getElementById('postGrid'),statusLine=document.getElementById('status'),empty=document.getElementById('empty'),count=document.getElementById('postCount');
function esc(s){return String(s||'').replace(/[&<>"']/g,c=>({'&':'&amp;','<':'&lt;','>':'&gt;','"':'&quot;',"'":'&#39;'}[c]));}
function card(p){const photos=Array.isArray(p.images)?p.images:[];const avatar=p.avatar&&p.avatar.startsWith('https://')?`<img class="avatar" src="${esc(p.avatar)}" alt="" loading="lazy">`:'<div class="avatar avatar-placeholder">✦</div>';const imageBlock=photos.length?`<div class="media-placeholder" data-images="${esc(JSON.stringify(photos))}"><div class="media-icon">▧</div><div><strong>${photos.length} 张图片</strong><small>图片尚未加载</small></div><button class="load-images">点击加载图片</button></div>`:'';return `<article class="post-card"><div class="author-row">${avatar}<div class="author-meta"><strong>${esc(p.authorName)}</strong><span>@${esc(p.handle)}</span></div><a class="open-post" href="${esc(p.url)}" target="_blank" rel="noopener">↗</a></div><div class="post-text">${esc(p.text).replace(/\n/g,'<br>')}</div>${imageBlock}<div class="post-bottom"><span>${esc(p.createdAt)}</span></div></article>`;}
async function load(){grid.innerHTML='';empty.hidden=true;statusLine.textContent='正在获取…';count.textContent='加载中…';try{const r=await fetch('/api/posts');if(r.status===401){location.href='/';return;}if(!r.ok)throw new Error('HTTP '+r.status);const posts=await r.json();count.textContent=posts.length+' 条';if(!posts.length){empty.hidden=false;statusLine.textContent='没有可显示的内容';return;}grid.innerHTML=posts.map(card).join('');statusLine.textContent='已更新 · '+new Date().toLocaleString();}catch(e){statusLine.textContent='加载失败：'+e.message;count.textContent='暂不可用';}}
grid.addEventListener('click',e=>{const btn=e.target.closest('.load-images');if(!btn)return;const holder=btn.closest('.media-placeholder');let urls=[];try{urls=JSON.parse(holder.dataset.images||'[]');}catch(_){}if(!urls.length)return;const wrap=document.createElement('div');wrap.className='loaded-images';urls.forEach(url=>{if(!url.startsWith('https://'))return;const img=document.createElement('img');img.src=url;img.alt='图片';img.loading='lazy';wrap.appendChild(img);});holder.replaceWith(wrap);});
document.getElementById('refresh').addEventListener('click',load);document.getElementById('logout').addEventListener('click',async()=>{await fetch('/api/logout',{method:'POST'});location.href='/';});load();

// 搜索指定 X 用户
async function searchUser() {
    const input = document.getElementById('userSearch');
    let username = input.value.trim();
    if (!username) {
        alert('请正确输入');
        return;
    }

    const grid = document.getElementById('postGrid');
    const statusLine = document.getElementById('status');
    const empty = document.getElementById('empty');
    const count = document.getElementById('postCount');
    const button = document.getElementById('searchUser');

    grid.innerHTML = '';
    empty.hidden = true;

    button.disabled = true;
    statusLine.textContent = '正在搜索 ' + username + ' ...';
    count.textContent = '加载中…';

    try {

        const response = await fetch(
            '/api/posts?username=' + encodeURIComponent(username)
        );

        if (response.status === 401) {
            location.href = '/';
            return;
        }

        if (!response.ok) {
            throw new Error('HTTP ' + response.status);
        }

        const posts = await response.json();

        if (!Array.isArray(posts)) {
            throw new Error(posts.error || '获取失败');
        }

        count.textContent = posts.length + ' 条';

        if (posts.length === 0) {
            empty.hidden = false;
            statusLine.textContent =  username + ' 暂无';
            return;
        }

        grid.innerHTML = posts.map(card).join('');

        statusLine.textContent =
            username + ' · 已获取 ' + posts.length + ' 条';

    } catch (e) {

        statusLine.textContent = '搜索失败：' + e.message;
        count.textContent = '暂不可用';

    } finally {

        button.disabled = false;

    }
}

// 点击搜索按钮
document.getElementById('searchUser')
    .addEventListener('click', searchUser);

// 按 Enter 搜索
document.getElementById('userSearch')
    .addEventListener('keydown', function (e) {

        if (e.key === 'Enter') {
            searchUser();
        }

    });