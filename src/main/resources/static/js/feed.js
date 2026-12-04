
const grid = document.getElementById('postGrid');
const statusLine = document.getElementById('status');
const empty = document.getElementById('empty');
const count = document.getElementById('postCount');

let currentUsername = '';


// HTML 特殊字符转义
function esc(s) {
    return String(s ?? '').replace(/[&<>"']/g, c => ({
        '&': '&amp;',
        '<': '&lt;',
        '>': '&gt;',
        '"': '&quot;',
        "'": '&#39;'
    }[c]));
}


// 安全检查 URL
function safeUrl(url) {
    try {
        const parsed = new URL(url);

        if (parsed.protocol !== 'https:') {
            return '';
        }

        return parsed.href;
    } catch (_) {
        return '';
    }
}


// 获取帖子创建时间
function getCreateAt(post) {
    return post.createAt || post.createdAt || '';
}


// 解析时间，用于排序
function parseCreateAt(value) {
    if (!value) {
        return 0;
    }

    const str = String(value).trim();

    // 支持 yyyyMMdd HH:mm:ss
    let match = str.match(
        /^(\d{4})(\d{2})(\d{2})[ T](\d{2}):(\d{2}):(\d{2})$/
    );

    if (match) {
        return Date.UTC(
            Number(match[1]),
            Number(match[2]) - 1,
            Number(match[3]),
            Number(match[4]),
            Number(match[5]),
            Number(match[6])
        );
    }

    // 支持 yyyy-MM-dd HH:mm:ss
    match = str.match(
        /^(\d{4})-(\d{2})-(\d{2})[ T](\d{2}):(\d{2}):(\d{2})$/
    );

    if (match) {
        return Date.UTC(
            Number(match[1]),
            Number(match[2]) - 1,
            Number(match[3]),
            Number(match[4]),
            Number(match[5]),
            Number(match[6])
        );
    }

    // 支持 ISO 8601 时间
    const timestamp = Date.parse(str);

    return Number.isNaN(timestamp) ? 0 : timestamp;
}


// 格式化时间：yyyyMMdd HH:mm:ss
function formatCreateAt(value) {
    if (!value) {
        return '';
    }

    const str = String(value).trim();

    // 后台已经是目标格式，直接显示
    if (/^\d{8} \d{2}:\d{2}:\d{2}$/.test(str)) {
        return str;
    }

    const timestamp = parseCreateAt(str);

    if (!timestamp) {
        return str;
    }

    const date = new Date(timestamp);

    const pad = n => String(n).padStart(2, '0');

    return (
        date.getFullYear() +
        pad(date.getMonth() + 1) +
        pad(date.getDate()) +
        ' ' +
        pad(date.getHours()) +
        ':' +
        pad(date.getMinutes()) +
        ':' +
        pad(date.getSeconds())
    );
}


// 按创建时间倒序排序
function sortPosts(posts) {
    return [...posts].sort((a, b) => {
        return parseCreateAt(getCreateAt(b)) -
               parseCreateAt(getCreateAt(a));
    });
}


// 生成帖子卡片
function card(p) {

    const photos = Array.isArray(p.images)
        ? p.images
        : [];

    const avatarUrl = safeUrl(p.avatar || '');

    const avatar = avatarUrl
        ? `<img class="avatar"
                src="${esc(avatarUrl)}"
                alt=""
                loading="lazy">`
        : '<div class="avatar avatar-placeholder">✦</div>';

    const imageBlock = photos.length
        ? `
            <div class="media-placeholder"
                 data-images="${esc(JSON.stringify(photos))}">

                <div class="media-icon">▧</div>

                <div>
                    <strong>${photos.length} 张图片</strong>
                    <small>图片尚未加载</small>
                </div>

                <button class="load-images">
                    点击加载图片
                </button>

            </div>
        `
        : '';

    const postUrl = safeUrl(p.url || '');

    return `
        <article class="post-card">

            <div class="author-row">

                ${avatar}

                <div class="author-meta">
                    <strong>${esc(p.authorName)}</strong>
                    <span>@${esc(p.handle)}</span>
                </div>

                ${
                    postUrl
                    ? `<a class="open-post"
                          href="${esc(postUrl)}"
                          target="_blank"
                          rel="noopener noreferrer">↗</a>`
                    : ''
                }

            </div>

            <div class="post-main">

                <div class="post-text-wrap">

                    <div class="post-text">${esc(p.text).replace(/\n/g, '<br>')}</div>

                    <button class="expand-button">
                        展开全文 ↓
                    </button>

                </div>

                ${imageBlock}

            </div>

            <div class="post-bottom">
                <span>${esc(formatCreateAt(getCreateAt(p)))}</span>
            </div>

        </article>
    `;
}


// 检查文字是否超出显示范围
function updateExpandButtons() {

    document.querySelectorAll('.post-card').forEach(card => {

        const text = card.querySelector('.post-text');
        const button = card.querySelector('.expand-button');

        if (!text || !button) {
            return;
        }

        // 判断文字是否超过默认显示行数
        const isOverflow = text.scrollHeight > text.clientHeight + 2;

        button.classList.toggle('visible', isOverflow);

    });
}


// 渲染帖子
function renderPosts(posts) {

    const sortedPosts = sortPosts(posts);

    grid.innerHTML = sortedPosts.map(card).join('');

    // 等待 DOM 布局完成后检查文字是否需要展开按钮
    requestAnimationFrame(updateExpandButtons);
}


// 请求后台帖子数据
async function fetchPosts(username = '') {

    let url = '/api/posts';

    if (username) {
        url += '?username=' + encodeURIComponent(username);
    }

    const response = await fetch(url);

    if (response.status === 401) {
        location.href = '/';
        return null;
    }

    if (!response.ok) {
        throw new Error('HTTP ' + response.status);
    }

    const posts = await response.json();

    if (!Array.isArray(posts)) {
        throw new Error(posts.error || '获取帖子失败');
    }

    return posts;
}


// 加载帖子
async function load() {

    grid.innerHTML = '';
    empty.hidden = true;

    statusLine.textContent = '正在获取…';
    count.textContent = '加载中…';

    try {

        const posts = await fetchPosts(currentUsername);

        if (posts === null) {
            return;
        }

        count.textContent = posts.length + ' 条';

        if (posts.length === 0) {

            empty.hidden = false;

            statusLine.textContent = '没有可显示的内容';

            return;
        }

        renderPosts(posts);

        statusLine.textContent =
            '已更新 · ' + new Date().toLocaleString();

    } catch (e) {

        statusLine.textContent = '加载失败：' + e.message;

        count.textContent = '暂不可用';
    }
}


// 搜索指定 X 用户
async function searchUser() {

    const input = document.getElementById('userSearch');

    const username = input.value.trim().replace(/^@/, '');

    if (!username) {
        alert('请输入 X 用户名');
        return;
    }

    if (!/^[A-Za-z0-9_]{1,15}$/.test(username)) {
        alert('X 用户名格式不正确');
        return;
    }

    const button = document.getElementById('searchUser');

    currentUsername = username;

    grid.innerHTML = '';
    empty.hidden = true;

    button.disabled = true;

    statusLine.textContent = '正在搜索 @' + username + ' ...';

    count.textContent = '加载中…';

    try {

        const posts = await fetchPosts(username);

        if (posts === null) {
            return;
        }

        count.textContent = posts.length + ' 条';

        if (posts.length === 0) {

            empty.hidden = false;

            statusLine.textContent = '@' + username + ' 暂无帖子';

            return;
        }

        renderPosts(posts);

        statusLine.textContent =
            '@' + username + ' · 已获取 ' + posts.length + ' 条';

    } catch (e) {

        statusLine.textContent = '搜索失败：' + e.message;

        count.textContent = '暂不可用';

    } finally {

        button.disabled = false;
    }
}


// 点击展开 / 收起全文
grid.addEventListener('click', e => {

    const button = e.target.closest('.expand-button');

    if (!button) {
        return;
    }

    const postCard = button.closest('.post-card');

    const expanded = postCard.classList.toggle('expanded');

    button.textContent = expanded
        ? '收起全文 ↑'
        : '展开全文 ↓';

});


// 点击加载图片
grid.addEventListener('click', e => {

    const button = e.target.closest('.load-images');

    if (!button) {
        return;
    }

    const holder = button.closest('.media-placeholder');

    let urls = [];

    try {
        urls = JSON.parse(holder.dataset.images || '[]');
    } catch (_) {
        return;
    }

    if (!urls.length) {
        return;
    }

    const wrap = document.createElement('div');

    wrap.className = 'loaded-images';

    urls.forEach(url => {

        const safeImageUrl = safeUrl(url);

        if (!safeImageUrl) {
            return;
        }

        const img = document.createElement('img');

        img.src = safeImageUrl;
        img.alt = 'X 帖子图片';
        img.loading = 'lazy';

        wrap.appendChild(img);
    });

    holder.replaceWith(wrap);

});


// 刷新按钮
document.getElementById('refresh')
    .addEventListener('click', load);


// 搜索按钮
document.getElementById('searchUser')
    .addEventListener('click', searchUser);


// 搜索框按 Enter
document.getElementById('userSearch')
    .addEventListener('keydown', e => {

        if (e.key === 'Enter') {
            searchUser();
        }

    });


// 退出登录
document.getElementById('logout')
    .addEventListener('click', async () => {

        await fetch('/api/logout', {
            method: 'POST'
        });

        location.href = '/';

    });


// 页面初始化
load();
