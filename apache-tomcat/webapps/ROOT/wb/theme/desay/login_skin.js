/**
 * 登录页高保真皮肤 (Login Skin)
 * ------------------------------------------------------------------
 * 参考"数字管理平台"登录页：动态渐变背景 + 白色毛玻璃卡片
 * + 立方体图标 + 中英文标题 + 主题切换 + 底部管理数据库。
 *
 * 设计原则：只做外观，不碰登录逻辑。
 * 框架原登录表单(Wb.createLoginPanel 生成)整体搬入新卡片，
 * 事件监听随 DOM 迁移保留；账号校验/会话/ajax 全部走原逻辑。
 */
(function () {
  'use strict';

  var KEY = 'wb.login.theme';
  var inited = false;

  function safe(fn) { try { return fn(); } catch (e) { return undefined; } }

  function el(cls, tag) {
    var e = document.createElement(tag || 'div');
    if (cls) e.className = cls;
    return e;
  }

  /** 背景层：粒子团/网格/光晕/尘埃/几何形状/网络连线/节点/涟漪 */
  function buildBackground(host) {
    var bg = el('lk-bg');

    var particles = el('lk-particles'); bg.appendChild(particles);

    var grid = el('lk-grid'); bg.appendChild(grid);

    ['top', 'mid', 'bottom', 'edge'].forEach(function (n) {
      bg.appendChild(el('lk-glow lk-glow-' + n));
    });

    var dust = el('lk-dust');
    for (var i = 0; i < 20; i++) dust.appendChild(el('lk-dust-i lk-dust-i-' + (i + 1)));
    bg.appendChild(dust);

    var shapes = el('lk-shapes');
    ['hex', 'tri', 'circle', 'diamond', 'square', 'pentagon', 'cross', 'ring'].forEach(function (n) {
      shapes.appendChild(el('lk-shape lk-shape-' + n));
    });
    bg.appendChild(shapes);

    var net = el('lk-network');
    net.innerHTML =
      '<svg width="100%" height="100%" preserveAspectRatio="none">' +
      '<line class="lk-line lk-line1" x1="12%" y1="28%" x2="28%" y2="18%"/>' +
      '<line class="lk-line lk-line2" x1="28%" y1="18%" x2="38%" y2="42%"/>' +
      '<line class="lk-line lk-line3" x1="38%" y1="42%" x2="62%" y2="35%"/>' +
      '<line class="lk-line lk-line4" x1="62%" y1="35%" x2="78%" y2="22%"/>' +
      '<line class="lk-line lk-line5" x1="78%" y1="22%" x2="70%" y2="55%"/>' +
      '<line class="lk-line lk-line6" x1="70%" y1="55%" x2="55%" y2="72%"/>' +
      '<line class="lk-line lk-line7" x1="55%" y1="72%" x2="30%" y2="65%"/>' +
      '<line class="lk-line lk-line8" x1="30%" y1="65%" x2="18%" y2="50%"/>' +
      '</svg>';
    bg.appendChild(net);

    var nodes = el('lk-nodes');
    for (var j = 1; j <= 6; j++) {
      var node = el('lk-node lk-node-' + j);
      node.appendChild(el('lk-node-dot'));
      nodes.appendChild(node);
    }
    bg.appendChild(nodes);

    bg.appendChild(el('lk-ripple'));
    var ripple2 = el('lk-ripple lk-ripple-delay');
    bg.appendChild(ripple2);

    host.insertBefore(bg, host.firstChild);
    return bg;
  }

  /** 品牌区：立方体图标 + 标题 + 英文副标题 + 分隔线 */
  function buildBrand() {
    var wrap = el('lk-brand');
    var icon = el('lk-icon');
    var logoImg = document.createElement('img');
    logoImg.src = 'wb/theme/desay/desay-logo.png';
    logoImg.setAttribute('alt', 'DESAY');
    logoImg.setAttribute('style', 'display:block;width:48px;height:auto;max-height:48px;object-fit:contain;');
    icon.appendChild(logoImg);
    wrap.appendChild(icon);

    var title = el('lk-title', 'h2');
    title.textContent = '德赛数字化';
    wrap.appendChild(title);

    var sub = el('lk-subtitle', 'p');
    sub.textContent = 'Enterprise Resource Planning System';
    wrap.appendChild(sub);

    var divider = el('lk-divider');
    divider.appendChild(el('lk-divider-line'));
    wrap.appendChild(divider);
    return wrap;
  }

  /** 底部：管理数据库 */
  function buildFooter() {
    var footer = el('lk-footer');
    var link = el('lk-db-link', 'a');
    link.href = 'javascript:void(0)';
    link.innerHTML = '<span class="lk-db-ico">▤</span><span>管理数据库</span>';
    link.title = '管理数据库';
    // 不绑任何跳转逻辑，仅保留视觉占位（点击不刷新登录页）
    link.addEventListener('click', function (e) { e.preventDefault(); });
    footer.appendChild(link);
    return footer;
  }

  /** 主题切换按钮（日/夜） */
  function buildThemeToggle() {
    var btn = el('lk-theme-toggle', 'button');
    btn.type = 'button';
    btn.title = '切换白天/夜晚主题';
    btn.innerHTML = '<span class="lk-moon">☾</span>';
    var night = safe(function () { return localStorage.getItem(KEY) === 'night'; });
    if (!night) {
      var h = new Date().getHours();
      night = (h < 6 || h >= 18);
    }
    applyTheme(night);
    btn.addEventListener('click', function () {
      var cur = document.documentElement.classList.contains('lk-night');
      applyTheme(!cur);
      safe(function () { localStorage.setItem(KEY, !cur ? 'night' : 'day'); });
    });
    return btn;
  }

  function applyTheme(night) {
    var root = document.documentElement;
    root.classList.toggle('lk-night', !!night);
    root.classList.toggle('lk-day', !night);
  }

  /** 找到框架登录面板的根 DOM。
   *  关键：createLoginPanel 把 panel apply 成 div.w-login，框架里并没有 <form> 标签！
   *  旧版找 form.w-form 永远找不到，导致皮肤从未启动。这里改认 div.w-login。
   *  结构：viewport1 > panel1(div.w-login) > 字段 + .w-btn-bar
   */
  function findForm(app) {
    var form = null;
    // 1) 组件引用：panel1 的 el/wrapEl 本身就是 .w-login（createLoginPanel apply 的结果）
    safe(function () {
      var p = app && app.panel1;
      var host = p && (p.el || p.wrapEl);
      if (!host) return;
      if (host.classList && host.classList.contains('w-login')) form = host;
      else if (host.querySelector) form = host.querySelector('.w-login');
    });
    if (form) return form;
    // 2) 全局唯一登录面板（div.w-login）
    form = document.querySelector('.w-login');
    if (form) return form;
    // 3) 兼容其它版本：真 form 标签
    return document.querySelector('form.w-form') || document.querySelector('form');
  }

  /** 主流程：搭建卡片外壳，把原表单搬进去 */
  function start(app) {
    if (inited) return;
    if (!app) return;

    var form = findForm(app);
    if (!form) return; // 表单未就绪，交给延时重试

    // 给根打标，供 CSS 命中
    safe(function () { document.documentElement.classList.add('lk-page'); });

    // 独立全屏容器，覆盖原登录页（不依赖框架 viewport 的 DOM 引用）
    var viewport = el('lk-viewport');
    document.body.appendChild(viewport);

    buildBackground(viewport);

    var stage = el('lk-stage');
    var outer = el('lk-card-outer');
    var card = el('lk-card');

    card.appendChild(buildThemeToggle());
    card.appendChild(buildBrand());

    // 把框架原登录面板整体搬入卡片（DOM 移动不破坏组件引用与事件绑定）
    form.classList.add('lk-form');
    // 清掉 createLoginPanel 带来的 fit/固定宽度等默认样式，避免卡片里布局错乱
    safe(function () {
      form.style.setProperty('width', '100%', 'important');
      form.style.setProperty('height', 'auto', 'important');
      form.style.setProperty('display', 'flex', 'important');
      form.classList.remove('w-limit-width');
    });
    card.appendChild(form);

    // 按钮栏（登录/重置）在 panel 的独立 .w-btn-bar 里，不在 FORM 内，
    // 一并搬入卡片，否则登录按钮会丢失。事件绑定随 DOM 迁移保留。
    var bar = null;
    safe(function () {
      var p = app.panel1;
      var host = p && (p.el || p.wrapEl);
      bar = host && host.querySelector('.w-btn-bar');
      if (!bar) bar = document.querySelector('.w-login .w-btn-bar') || document.querySelector('.w-btn-bar');
    });
    if (bar) {
      bar.classList.add('lk-btn-bar');
      bar.style.display = '';
      card.appendChild(bar);
    }

    card.appendChild(buildFooter());
    outer.appendChild(card);
    stage.appendChild(outer);
    viewport.appendChild(stage);

    // 隐藏原框架登录页的其它可见内容（表单已搬走）
    safe(function () {
      var old = document.querySelectorAll('.w-login, .w-limit-width');
      for (var i = 0; i < old.length; i++) {
        if (old[i] !== form && !old[i].contains(form)) {
          old[i].style.setProperty('display', 'none', 'important');
        }
      }
    });

    inited = true;
  }

  function launch(app) {
    if (inited) return;
    if (!app) return;
    Wb.whenReady(function () { return inited || !!findForm(app); }, function () {
      if (!inited) start(app);
    }, 40, 150);
  }

  window.WbLoginSkin = { start: launch, applyTheme: applyTheme };
})();
