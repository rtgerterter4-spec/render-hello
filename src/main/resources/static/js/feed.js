
const grid = document.getElementById('postGrid');
const statusLine = document.getElementById('status');
const empty = document.getElementById('empty');
const count = document.getElementById('postCount');

let currentUsername = '';

const passwordInput = document.getElementById('decryptPassword');
const decryptButton = document.getElementById('decryptButton');
const unlockMessage = document.getElementById('unlockMessage');

// 图片放大预览元素
const imageViewer = document.getElementById('imageViewer');
const imageViewerImg = document.getElementById('imageViewerImg');
const imageViewerClose = document.getElementById('imageViewerClose');

// 保存后台返回的密文，不保存明文帖子
let encryptedPayload = null;

// 当前页面内存中缓存成功使用的密钥
let cachedDecryptPassword = '';

// 防止快速连续搜索导致旧请求覆盖新请求
let requestId = 0;


// =========================
// 图片放大预览功能
// =========================

// 打开图片预览
function openImageViewer(img) {

    if (!img || !img.src) {
        return;
    }

    imageViewerImg.src = img.src;
    imageViewer.classList.add('active');

    // 防止预览时页面滚动
    document.body.style.overflow = 'hidden';
}

// 关闭图片预览
function closeImageViewer() {

    imageViewer.classList.remove('active');

    // 清除预览图片引用
    imageViewerImg.removeAttribute('src');

    // 恢复页面滚动
    document.body.style.overflow = '';
}

// 点击右上角 × 关闭
imageViewerClose.addEventListener('click', closeImageViewer);

// 点击黑色背景关闭
imageViewer.addEventListener('click', event => {

    if (event.target === imageViewer) {
        closeImageViewer();
    }

});

// 点击放大的图片本身不关闭
imageViewerImg.addEventListener('click', event => {
    event.stopPropagation();
});

// 按 Esc 关闭
document.addEventListener('keydown', event => {

    if (
        event.key === 'Escape' &&
        imageViewer.classList.contains('active')
    ) {
        closeImageViewer();
    }

});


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


// 释放页面中已经创建的 Blob URL
function revokeImageUrls() {

    // 先关闭可能正在显示的图片预览
    closeImageViewer();

    document.querySelectorAll('.loaded-images img[data-object-url]')
        .forEach(img => {

            URL.revokeObjectURL(img.dataset.objectUrl);

            delete img.dataset.objectUrl;
        });
}


// 清空帖子
function clearPosts() {
    revokeImageUrls();
    grid.innerHTML = '';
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

// =========================
// 渲染热门评论
// =========================

function renderComments(comments) {

    if (!Array.isArray(comments) || comments.length === 0) {
        return '';
    }

    const commentItems = comments.slice(0, 10).map(comment => {

        const avatarUrl = safeUrl(comment.avatar || '');

        const avatar = avatarUrl
            ? `<img class="comment-avatar"
                    src="${esc(avatarUrl)}"
                    alt=""
                    loading="lazy">`
            : `<div class="comment-avatar comment-avatar-placeholder">✦</div>`;

        return `
            <div class="comment-item">

                ${avatar}

                <div class="comment-content">

                    <div class="comment-author">
                        <strong>${esc(comment.authorName || '未知用户')}</strong>
                        <span class="comment-handle">
                            @${esc(comment.handle || '')}
                        </span>
                    </div>

                    <div class="comment-text">
                        ${esc(comment.text || '').replace(/\n/g, '<br>')}
                    </div>

                    <div class="comment-bottom">

                        <span class="comment-likes">
                            ♥ ${Number(comment.likes) || 0}
                        </span>

                        <span>
                            ${esc(formatCreateAt(comment.createdAt || ''))}
                        </span>

                    </div>

                </div>

            </div>
        `;
    }).join('');

    return `
        <div class="comments-section">

            <div class="comments-title">
                <span>🔥 热门评论</span>
                <span>${Math.min(comments.length, 10)} 条</span>
            </div>

            <div class="comments-list">
                ${commentItems}
            </div>

            <button class="comments-expand-button" type="button">
                展开评论 ↓
            </button>

        </div>
    `;
}
// 生成帖子卡片
function card(p) {

    const photos = Array.isArray(p.images)
        ? p.images
        : [];
    // 新增：获取后台返回的热门评论
    const commentBlock = renderComments(p.comments);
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

    return `
        <article class="post-card">

            <div class="author-row">

                ${avatar}

                <div class="author-meta">
                    <strong>${esc(p.authorName)}</strong>
                    <span>@${esc(p.handle)}</span>
                </div>

            </div>

            <div class="post-main">

                <div class="post-text-wrap">

                    <div class="post-text">${esc(p.text).replace(/\n/g, '<br>')}</div>

                    <button class="expand-button">
                        展开全文 ↓
                    </button>

                </div>

                ${imageBlock}
                ${commentBlock}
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

        const isOverflow = text.scrollHeight > text.clientHeight + 2;

        button.classList.toggle('visible', isOverflow);

    });
}


// 渲染解密后的帖子
function renderPosts(posts) {

    if (!Array.isArray(posts)) {
        throw new Error('数据格式不正确');
    }

    // 清理上一批图片的 Blob URL
    clearPosts();

    const sortedPosts = sortPosts(posts);

    grid.innerHTML = sortedPosts.map(card).join('');

    count.textContent = sortedPosts.length + ' 条';

    empty.hidden = sortedPosts.length !== 0;

    if (sortedPosts.length === 0) {
        statusLine.textContent = '没数据';
    } else {
        statusLine.textContent =
            '已显示 ' + sortedPosts.length + ' 条';
    }

    requestAnimationFrame(updateExpandButtons);
}


// Base64 转 Uint8Array
function base64ToBytes(base64) {

    const binary = atob(base64);
    const bytes = new Uint8Array(binary.length);

    for (let i = 0; i < binary.length; i++) {
        bytes[i] = binary.charCodeAt(i);
    }

    return bytes;
}


// 使用 PBKDF2 派生 AES-256 密钥
async function deriveAesKey(password, salt, iterations) {

    const encoder = new TextEncoder();

    const passwordKey = await crypto.subtle.importKey(
        'raw',
        encoder.encode(password),
        'PBKDF2',
        false,
        ['deriveKey']
    );

    return crypto.subtle.deriveKey(
        {
            name: 'PBKDF2',
            salt: salt,
            iterations: iterations,
            hash: 'SHA-256'
        },
        passwordKey,
        {
            name: 'AES-GCM',
            length: 256
        },
        false,
        ['decrypt']
    );
}


// 解密后台返回的帖子数据
async function decryptPayload(payload, password) {

    const salt = base64ToBytes(payload.salt);
    const iv = base64ToBytes(payload.iv);
    const ciphertext = base64ToBytes(payload.ciphertext);

    const iterations = Number(payload.iterations);

    if (!iterations || iterations < 1) {
        throw new Error('参数不正确');
    }

    const aesKey = await deriveAesKey(
        password,
        salt,
        iterations
    );

    const plaintext = await crypto.subtle.decrypt(
        {
            name: 'AES-GCM',
            iv: iv,
            tagLength: 128
        },
        aesKey,
        ciphertext
    );

    const jsonText = new TextDecoder().decode(plaintext);

    return JSON.parse(jsonText);
}


// 解密后台返回的图片数据
async function decryptImagePayload(payload, password) {

    if (
        !payload ||
        !payload.salt ||
        !payload.iv ||
        !payload.ciphertext ||
        !payload.iterations
    ) {
        throw new Error('图片加密数据格式不正确');
    }

    const salt = base64ToBytes(payload.salt);
    const iv = base64ToBytes(payload.iv);
    const ciphertext = base64ToBytes(payload.ciphertext);

    const iterations = Number(payload.iterations);

    if (!iterations || iterations < 1) {
        throw new Error('图片解密参数不正确');
    }

    const aesKey = await deriveAesKey(
        password,
        salt,
        iterations
    );

    // 解密得到原始图片二进制数据
    const decryptedBytes = await crypto.subtle.decrypt(
        {
            name: 'AES-GCM',
            iv: iv,
            tagLength: 128
        },
        aesKey,
        ciphertext
    );

    const contentType = payload.contentType || 'image/jpeg';

    if (!/^image\/(jpeg|png|gif|webp|avif)$/i.test(contentType)) {
        throw new Error('不支持的图片格式');
    }

    return new Blob(
        [decryptedBytes],
        { type: contentType }
    );
}


// 请求并解密单张图片
async function loadEncryptedImage(img, imageUrl) {

    if (!cachedDecryptPassword) {
        showImageError(img, '请先输入解密密钥');
        return;
    }

    const password = cachedDecryptPassword;

    img.alt = '图片解密加载中...';

    try {

        // 1. 请求 Java 图片代理接口
        const response = await fetch(
            '/api/image?url=' + encodeURIComponent(imageUrl),
            {
                method: 'GET',
                cache: 'no-store'
            }
        );

        if (!response.ok) {
            throw new Error('图片请求失败：HTTP ' + response.status);
        }

        // 2. 获取加密 JSON
        const payload = await response.json();

        // 3. 使用缓存的密码解密图片
        const blob = await decryptImagePayload(
            payload,
            password
        );

        // 如果图片元素已经被移除，不再创建 Blob URL
        if (!img.isConnected) {
            return;
        }

        // 4. 创建浏览器本地图片地址
        const objectUrl = URL.createObjectURL(blob);

        // 释放之前的 Blob URL
        if (img.dataset.objectUrl) {
            URL.revokeObjectURL(img.dataset.objectUrl);
        }

        img.dataset.objectUrl = objectUrl;

        // 5. 展示解密后的图片
        img.src = objectUrl;
        img.alt = '图片';

    } catch (error) {

        console.error('图片解密失败：', error);

        if (img.isConnected) {
            showImageError(img, '图片加载或解密失败');
        }
    }
}


// 图片加载失败提示
function showImageError(img, message) {

    const errorText = document.createElement('div');

    errorText.className = 'image-error';
    errorText.textContent = message;

    img.replaceWith(errorText);
}


// 点击 DE 后执行和渲染
async function decryptAndRender() {

    if (!encryptedPayload) {
        unlockMessage.textContent = '请先搜索';
        unlockMessage.className = 'unlock-message error';
        return;
    }

    const password = passwordInput.value;

    if (!password) {
        unlockMessage.textContent = '请输入DE';
        unlockMessage.className = 'unlock-message error';
        passwordInput.focus();
        return;
    }

    decryptButton.disabled = true;

    unlockMessage.textContent = '正在DE…';
    unlockMessage.className = 'unlock-message';

    try {

        const posts = await decryptPayload(
            encryptedPayload,
            password
        );

        // 只有 DE 成功后才缓存密码
        cachedDecryptPassword = password;

        renderPosts(posts);

        unlockMessage.textContent = 'DE成功';
        unlockMessage.className = 'unlock-message success';

    } catch (error) {

        console.error('DE failed:', error);

        unlockMessage.textContent = 'DE失败';
        unlockMessage.className = 'unlock-message error';

        // 解密失败不显示帖子
        clearPosts();
        count.textContent = '等待DE';
        empty.hidden = true;

        // 不缓存错误密钥
        cachedDecryptPassword = '';

    } finally {

        decryptButton.disabled = false;
    }
}


// 请求后台
async function fetchPosts(username) {

    const url = '/api/posts?username=' +
        encodeURIComponent(username);

    const response = await fetch(url, {
        cache: 'no-store'
    });

    if (response.status === 401) {
        location.href = '/';
        return null;
    }

    if (!response.ok) {
        throw new Error('HTTP ' + response.status);
    }

    const payload = await response.json();

    if (
        !payload ||
        !payload.salt ||
        !payload.iv ||
        !payload.ciphertext ||
        !payload.iterations
    ) {
        throw new Error(payload.error || '返回数据格式不正确');
    }

    return payload;
}


// 加载当前搜索用户
async function load() {

    if (!currentUsername) {
        clearPosts();
        empty.hidden = true;

        statusLine.textContent = '请输入开始查询';
        count.textContent = '等待查询';

        unlockMessage.textContent = '';

        return;
    }

    const thisRequestId = ++requestId;

    clearPosts();
    empty.hidden = true;

    encryptedPayload = null;

    statusLine.textContent = '正在获取…';
    count.textContent = '加载中…';

    unlockMessage.textContent = '';

    try {

        const payload = await fetchPosts(currentUsername);

        if (thisRequestId !== requestId) {
            return;
        }

        if (payload === null) {
            return;
        }

        encryptedPayload = payload;

        statusLine.textContent =
            currentUsername + ' 查询成功';

        count.textContent = '等待DE';

        // 如果已经成功输入过 DE，自动 DE
        if (cachedDecryptPassword) {

            passwordInput.value = cachedDecryptPassword;

            await decryptAndRender();

        } else {

            unlockMessage.textContent =
                '查询成功，请输入DE';

            unlockMessage.className = 'unlock-message';

            passwordInput.focus();
        }

    } catch (error) {

        if (thisRequestId !== requestId) {
            return;
        }

        statusLine.textContent = '加载失败：' + error.message;
        count.textContent = '暂不可用';
    }
}


// 搜索
async function searchUser() {

    const input = document.getElementById('userSearch');

    const username = input.value.trim().replace(/^@/, '');

    if (!/^[A-Za-z0-9_]{1,15}$/.test(username)) {
        unlockMessage.textContent = '请输入正确的 X 用户名';
        unlockMessage.className = 'unlock-message error';
        return;
    }

    currentUsername = username;

    await load();
}


// 点击解密按钮
decryptButton.addEventListener('click', decryptAndRender);


// 在密码框按 Enter 也可以解密
passwordInput.addEventListener('keydown', event => {

    if (event.key === 'Enter') {
        decryptAndRender();
    }
});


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

// =========================
// 点击展开 / 收起热门评论
// =========================

grid.addEventListener('click', e => {

    const button = e.target.closest('.comments-expand-button');

    if (!button) {
        return;
    }

    const commentsSection = button.closest('.comments-section');

    if (!commentsSection) {
        return;
    }

    const expanded = commentsSection.classList.toggle('comments-expanded');

    button.textContent = expanded
        ? '收起评论 ↑'
        : '展开评论 ↓';

});

// =========================
// 双击图片打开大图
// =========================

grid.addEventListener('dblclick', event => {

    const img = event.target.closest('.loaded-images img');

    if (!img) {
        return;
    }

    // 图片必须已经解密并成功加载
    if (
        !img.dataset.objectUrl ||
        !img.complete ||
        img.naturalWidth === 0
    ) {
        return;
    }

    openImageViewer(img);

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

    // 必须先成功解密帖子，才能加载图片
    if (!cachedDecryptPassword) {
        button.textContent = '请先输入解密密钥';
        return;
    }

    // 防止用户重复点击
    button.disabled = true;
    button.textContent = '正在加载…';

    const wrap = document.createElement('div');
    wrap.className = 'loaded-images';

    urls.forEach(url => {

        const img = document.createElement('img');

        img.alt = '图片解密加载中...';
        img.loading = 'lazy';
        img.referrerPolicy = 'no-referrer';

        // 请求加密图片并在浏览器端解密
        loadEncryptedImage(img, url);

        wrap.appendChild(img);
    });

    holder.replaceWith(wrap);

});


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


// 页面初始化
load();
