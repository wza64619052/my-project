/**
 * 仿德赛顶部工具栏：版本徽章 + 系统名 | 公司名（环境标识）
 * ------------------------------------------------------------------
 * 注入到首页顶部 Toolbar，logo 图标之后、原 titleLabel 位置。
 * 全部用内联样式 + !important，不依赖 body class / CSS 文件加载，
 * 避免之前字体样式因选择器不命中而失效的问题。
 */
(function () {
  'use strict';

  var KEY = '__wbDesayTopbarInit';
  if (window[KEY]) return;
  window[KEY] = true;

  /* ==== 文案配置（要改文字直接改这里） ==== */
  var CFG = {
    logoEn: 'DESAY',
    logoCn: '鞋业全链条管理',
    badge: '本地copy版',
    system: '数字化智能平台',
    company: '德赛集团'
  };

  /* 从组件实例取真实 DOM（兼容多种属性名） */
  function getEl(comp) {
    if (!comp) return null;
    return comp.el || comp.contentEl || (comp.view && comp.view.el) || null;
  }

  /* 当前登录用户名：优先显示名，回退登录名 */
  function getUserName(app) {
    var W = window.Wb || {};
    return (app && (app.dispname || app.username)) || W.dispname || W.username || '';
  }

  /* 右侧工具按钮图标的实际字号：运行时读取，保证用户名与图标一样大 */
  function getToolIconFontSize(app, toolbar) {
    var btn = getEl(app && app.linkItem)
      || getEl(app && app.homeItem)
      || getEl(app && app.backItem)
      || toolbar.querySelector('.w-home-tbtn');
    var fs = '';
    try {
      var icon = btn && btn.querySelector ? btn.querySelector('.w-icon') : null;
      if (icon) fs = window.getComputedStyle(icon).fontSize;
      if ((!fs || fs === '0px') && btn) fs = window.getComputedStyle(btn).fontSize;
    } catch (e) {}
    return fs && fs !== '0px' ? fs : '12px';
  }

  /* 用户名号：在右侧图标字号基础上再缩小 1px（最小 9px） */
  function userNameFontSize(app, toolbar) {
    var fs = parseFloat(getToolIconFontSize(app, toolbar)) || 12;
    return Math.max(9, fs - 1) + 'px';
  }

  /* 右上角：用户头像(与文字等高) + 用户名，置于工具栏最右端 */
  function injectUsername(app, toolbar) {
    var name = getUserName(app);
    if (!name) return;
    var el = toolbar.querySelector('.desay-topbar-user');
    if (!el) {
      el = document.createElement('span');
      el.className = 'desay-topbar-user';
      /* 头像：1em 尺寸，跟随字号，与用户名称高度一致 */
      var avatar = document.createElement('span');
      avatar.className = 'desay-topbar-avatar';
      avatar.setAttribute('style', 'display:inline-flex;align-items:center;width:1em;height:1em;margin-right:4px;');
      avatar.innerHTML = '<svg width="100%" height="100%" viewBox="0 0 16 16" xmlns="http://www.w3.org/2000/svg" style="display:block;">'
        + '<circle cx="8" cy="5.2" r="3" fill="#fff"/>'
        + '<path d="M2.3 14c0-3.1 2.5-5.2 5.7-5.2s5.7 2.1 5.7 5.2z" fill="#fff"/>'
        + '</svg>';
      el.appendChild(avatar);
      var nameSpan = document.createElement('span');
      nameSpan.className = 'desay-topbar-uname';
      el.appendChild(nameSpan);
      toolbar.appendChild(el);
    }
    var label = el.querySelector('.desay-topbar-uname');
    label.textContent = name;
    el.setAttribute('title', '当前用户：' + name);
    el.setAttribute('style', [
      'display:inline-flex', 'align-items:center',
      'color:#fff', 'font-size:' + userNameFontSize(app, toolbar),
      'font-weight:400', 'line-height:1',
      'white-space:nowrap', 'vertical-align:middle',
      'margin-left:8px', 'margin-right:6px'
    ].join(';'));
    /* 左键点击用户名：弹出与菜单图标相同的框架菜单（app.menuItem.menu） */
    if (!el.__desayMenuBound) {
      el.__desayMenuBound = true;
      el.addEventListener('click', function (e) {
        var menu = app && app.menuItem && app.menuItem.menu;
        if (!menu) return;
        var W = window.Wb || {};
        try { if (W.Menu && W.Menu.hideMenus) W.Menu.hideMenus(); } catch (er) {}
        menu.contextTarget$ = e.target || e.srcElement;
        menu.owner = app.menuItem;
        menu.menuButton = app.menuItem;
        menu.renderEl = document.body;
        menu.showAt(e.x != null ? e.x : e.clientX, e.y != null ? e.y : e.clientY);
        if (e.stopEvent) e.stopEvent(); else if (e.stopPropagation) e.stopPropagation();
      });
    }
    /* 鼠标手型，提示可点击 */
    el.style.setProperty('cursor', 'pointer', 'important');
    /* 始终置于工具栏最右端（框架后续追加元素也不会把它挤到中间） */
    toolbar.appendChild(el);
  }

  /* 顶部栏拉高一半：用上下 padding 增加高度（内容自然垂直居中，不遮挡下方）
     缓存原值避免重复放大。改用 padding 而非固定 height，避免内容被裁切/盖住下面。 */
  function resizeToolbar(toolbar) {
    try {
      /* 关键：向上定位真正的顶部栏根 .w-toolbar（titleLabel 的父节点只是内部 item，
         撑高它会溢出盖住下方内容）。对根节点撑高，flex 布局会自动下推内容。 */
      var root = toolbar;
      if (root.closest) {
        var tbar = root.closest('.w-toolbar');
        if (tbar) root = tbar;
      }
      var orig = root.__desayOrigH;
      if (!orig || orig < 20) {
        orig = root.getBoundingClientRect().height || root.offsetHeight;
        if (!orig || orig < 20) return;   // 尚未渲染稳定，等下一轮
        root.__desayOrigH = orig;
      }
      var extra = Math.round(orig * 0.5);        // 拉高一半 = 原高 * 0.5
      var pad = Math.round(extra / 2);            // 上下各分一半
      root.style.setProperty('height', 'auto', 'important');
      root.style.setProperty('min-height', orig + 'px', 'important');
      root.style.setProperty('padding-top', pad + 'px', 'important');
      root.style.setProperty('padding-bottom', pad + 'px', 'important');
      root.style.setProperty('align-items', 'center', 'important');
    } catch (e) {}
  }

  /* 构建德赛品牌 logo：德赛翅膀盾牌图形 + 英文 + 中文两行 */
  function buildBrandLogo() {
    var logo = document.createElement('span');
    logo.className = 'desay-topbar-logo';
    logo.setAttribute('style', [
      'display:inline-flex', 'align-items:center', 'gap:7px',
      'height:24px', 'margin-left:10px', 'vertical-align:middle', 'white-space:nowrap'
    ].join(';'));

    /* 图形标识：德赛翅膀盾牌 logo（从工牌实物抠图并扶正，base64 内嵌，无额外请求） */
    var img = document.createElement('img');
    img.className = 'desay-tb-logo-img';
    img.setAttribute('alt', 'DESAY');
    img.setAttribute('src', 'wb/theme/desay/desay-logo.png');
    img.setAttribute('style', 'display:block;height:24px;width:auto;flex:0 0 auto;');
    logo.appendChild(img);

    /* 文字：英文(粗) + 中文(细、字距) */
    var txt = document.createElement('span');
    txt.setAttribute('style', 'display:inline-flex;flex-direction:column;line-height:1;');

    var en = document.createElement('span');
    en.className = 'desay-tb-logo-en';
    en.textContent = CFG.logoEn;
    en.setAttribute('style', 'color:#fff;font-size:15px;font-weight:800;letter-spacing:1px;line-height:15px;');

    var cn = document.createElement('span');
    cn.className = 'desay-tb-logo-cn';
    cn.textContent = CFG.logoCn;
    cn.setAttribute('style', 'color:#fff;font-size:9px;letter-spacing:3px;line-height:11px;');

    txt.appendChild(en);
    txt.appendChild(cn);
    logo.appendChild(txt);
    return logo;
  }

  /* 隐藏菜单里指定的项（保存/重置页面、保存/重置默认桌面、顶部导航栏） */
  function hideDesktopMenuItems(app) {
    var targets = {
      saveDesktopItem: 1, resetDesktopItem: 1,
      saveAsDefaultDesktopItem: 1, resetDefaultDesktopItem: 1,
      topNavItem: 1, divider2: 1
    };
    var done = {};
    var menu = app && app.menuItem && app.menuItem.menu;
    /* 方式1：遍历菜单项，按 cid 命中后隐藏 */
    try {
      if (menu && typeof menu.each === 'function') {
        menu.each(function (it) {
          if (it && targets[it.cid] && !done[it.cid]) {
            it.setVisible(false);
            done[it.cid] = 1;
          }
        });
      }
    } catch (e) {}
    /* 方式2：cid 组件通常挂在 app 上，兜底隐藏 */
    Object.keys(targets).forEach(function (cid) {
      if (done[cid]) return;
      var it = app && app[cid];
      if (it && typeof it.setVisible === 'function') {
        try { it.setVisible(false); done[cid] = 1; } catch (e) {}
      }
    });
    /* 兜底：菜单每次弹出前再隐藏一次 + 收窄菜单宽度，防止框架重建后恢复 */
    try {
      if (menu && !menu.__desayHideBound) {
        menu.__desayHideBound = true;
        menu.on('beforeshow', function () {
          if (menu && typeof menu.each === 'function') {
            menu.each(function (it) {
              if (it && targets[it.cid] && typeof it.setVisible === 'function') {
                it.setVisible(false);
              }
            });
          }
          applyMenuWidth(app, menu);
        });
      }
    } catch (e) {}
    applyMenuWidth(app, menu);
  }

  /* 注入右上角用户菜单专用样式：字号调小、菜单项文字与快捷键完整显示，不被省略号截断 */
  function injectUserMenuCss() {
    try {
      Wb.injectStyle('desay-user-menu-css', [
        '.desay-user-menu{width:230px!important;min-width:230px!important;max-width:230px!important;font-size:12px!important;}',
        '.desay-user-menu .w-menu-item{font-size:12px!important;min-width:0!important;padding:.32em .6em!important;}',
        '.desay-user-menu .w-menu-item span{font-size:12px!important;overflow:visible!important;text-overflow:clip!important;white-space:nowrap!important;}',
        '.desay-user-menu .w-menu-item *{font-size:12px!important;}'
      ].join('\n'));
    } catch (e) {}
  }

  /* 收窄右上角菜单宽度 + 打专属 class，交由全局 CSS 精确控制 */
  function applyMenuWidth(app, menu) {
    try {
      var el = getEl(menu);
      if (!el) return;
      if (el.classList && !el.classList.contains('desay-user-menu')) el.classList.add('desay-user-menu');
      el.style.setProperty('font-size', '12px', 'important');
      /* 压缩字体大小所在行（slider + 重置按钮），避免它把菜单撑宽 */
      var c1 = app && app.container1;
      var c1el = getEl(c1);
      if (c1el) {
        c1el.style.setProperty('width', '100%', 'important');
        c1el.style.setProperty('min-width', '0', 'important');
      }
      var slider = app && app.fsSlider;
      var sel = getEl(slider);
      if (sel) sel.style.setProperty('min-width', '0', 'important');
    } catch (e) {}
  }

  /* ===== 修改密码 ===== */
  function changePwdTip(msg, cb) { try { Wb.warn(msg, cb); } catch (e) { alert(msg); } }
  function changePwdSucc(msg) { try { Wb.toastSucc(msg); } catch (e) {} }

  /* 在界面方案下方插入修改密码菜单项（只插入一次） */
  function insertChangePwdMenu(app) {
    var menu = app && app.menuItem && app.menuItem.menu;
    if (!menu) return;
    /* 已存在则不重复插入 */
    var exists = false;
    try { menu.each(function (it) { if (it && it.cid === 'changePwdItem') exists = true; }); } catch (e) {}
    if (exists) return;
    var items = menu.items || [];
    var idx = -1;
    for (var i = 0; i < items.length; i++) {
      if (items[i] && items[i].cid === 'uiThemeItem') { idx = i; break; }
    }
    var cfg = {
      cid: 'changePwdItem', icon: 'key', text: '修改密码',
      handler: function () { openChangePwdDialog(app); }
    };
    try {
      if (idx >= 0) menu.insert(idx + 1, cfg);
      else menu.insert(0, cfg);
    } catch (e) {}
  }

  /* 打开修改密码弹窗：第一步验证旧密码，第二步设置新密码 */
  function openChangePwdDialog(app) {
    openPwdWindow([{
      cname: 'displayField', icon: 'info', value: '请输入当前密码以验证身份',
      cls: 'w-change-pwd-hint'
    }, {
      cname: 'text', cid: 'oldPwd', icon: 'lock', password: true,
      eyeButton: true, required: true, placeholder: '旧密码'
    }], function (win) {
      var W = window.Wb || {};
      var oldPwd = win.down('oldPwd').value;
      if (!oldPwd) return;
      W.ajax({
        url: xpathOf(app) + '/verify-old-password',
        params: { password: oldPwd }, json: true,
        success: function (resp) {
          if (!resp || !resp.ok) {
            changePwdTip('旧密码错误，请重新输入', function () {
              try { win.down('oldPwd').focus(false, true); } catch (e) {}
            });
            return;
          }
          win.close();
          openNewPwdDialog(app);
        },
        failure: function () { changePwdTip('旧密码错误，请重新输入'); }
      });
    }, 'oldPwd', '继续', 'nextBtn');
  }

  /* 第二步：输入新密码 + 确认密码 */
  function openNewPwdDialog(app) {
    openPwdWindow([{
      cname: 'displayField', icon: 'info', value: '请输入新密码',
      cls: 'w-change-pwd-hint'
    }, {
      cname: 'text', cid: 'newPwd', icon: 'lock', password: true,
      eyeButton: true, required: true, placeholder: '新密码'
    }, {
      cname: 'text', cid: 'confirmPwd', icon: 'lock', password: true,
      eyeButton: true, required: true, placeholder: '确认密码'
    }], function (win) {
      var W = window.Wb || {};
      var p1 = win.down('newPwd').value;
      var p2 = win.down('confirmPwd').value;
      if (p1 !== p2) {
        changePwdTip('两次密码不一致，请重新输入', function () {
          try { win.down('newPwd').focus(false, true); } catch (e) {}
        });
        return;
      }
      W.ajax({
        url: xpathOf(app) + '/change-password',
        params: { password: p1 }, json: true,
        success: function () {
          win.close();
          changePwdSucc('密码修改成功');
        },
        failure: function () { changePwdTip('密码修改失败，请重试'); }
      });
    }, 'newPwd');
  }

  /* 取当前 home 模块的框架 xpath（XWL 里 xpath 变量的值为 m?xwl=sys/portal/home） */
  function xpathOf(app) {
    return 'm?xwl=sys/portal/home';
  }

  /* 改密弹窗公共构造：两步共用同一套 Window 外观、确定/取消按钮与自动聚焦。
     参数：fields(字段数组)、okHandler(确定回调，收 win)、focusCid(初始聚焦字段cid)、
           okText/okCid(确定按钮文案与cid，默认 确定/okBtn) */
  function openPwdWindow(fields, okHandler, focusCid, okText, okCid) {
    var W = window.Wb || {};
    var win = new W.Window({
      title: '修改密码', icon: 'key', modal: true, dialog: true,
      layout: 'grid1', width: '28em', closeAction: 'destroy',
      buttonAlign: 'center', minButtonWidth: '7em'
    });
    win.add(fields);
    win.buttons = [
      { text: okText || '确定', cid: okCid || 'okBtn', type: 'primary', handler: function () { okHandler(win); } },
      { text: '取消', handler: function () { win.close(); } }
    ];
    win.show();
    try { win.down(focusCid).focus(false, true); } catch (e) {}
    return win;
  }

  /* 注入徽章 + 标题；返回是否成功 */
  function inject(app) {
    injectUserMenuCss();
    hideDesktopMenuItems(app);
    insertChangePwdMenu(app);
    var titleEl = getEl(app.titleLabel);
    var logoEl = getEl(app.logoIcon);

    /* 定位顶部 Toolbar：优先 titleLabel/logoIcon 的父容器 */
    var toolbar = (titleEl && titleEl.parentNode) || (logoEl && logoEl.parentNode);

    /* 兜底：页面第一个 w-toolbar 容器 */
    if (!toolbar) toolbar = document.querySelector('.w-toolbar');

    if (!toolbar || !toolbar.parentNode) return false;

    /* 拉高顶部栏一半 */
    resizeToolbar(toolbar);

    /* 已注入则只同步文案，不重复添加 */
    var badge = toolbar.querySelector('.desay-topbar-badge');
    var title = toolbar.querySelector('.desay-topbar-title');
    if (badge && title) {
      badge.textContent = CFG.badge;
      title.querySelector('.desay-tb-sys').textContent = CFG.system;
      title.querySelector('.desay-tb-com').textContent = CFG.company;
      var en = toolbar.querySelector('.desay-tb-logo-en');
      var cn = toolbar.querySelector('.desay-tb-logo-cn');
      if (en) en.textContent = CFG.logoEn;
      if (cn) cn.textContent = CFG.logoCn;
      injectUsername(app, toolbar);
      return true;
    }

    /* 隐藏原框架标题和图标，避免与自定义元素重叠 */
    if (titleEl) titleEl.style.setProperty('display', 'none', 'important');
    if (logoEl) logoEl.style.setProperty('display', 'none', 'important');

    /* === 品牌 logo === */
    var brandLogo = buildBrandLogo();

    /* === 版本徽章 === */
    badge = document.createElement('span');
    badge.className = 'desay-topbar-badge';
    badge.textContent = CFG.badge;
    badge.setAttribute('style', [
      'display:inline-block',
      'padding:2px 10px',
      'border-radius:5px',
      'background:linear-gradient(135deg,#f0638b 0%,#a259f0 100%)',
      'color:#fff',
      'font-size:14px',
      'font-weight:600',
      'line-height:20px',
      'white-space:nowrap',
      'margin-left:10px',
      'vertical-align:middle'
    ].join(';'));

    /* === 系统名 | 公司名（环境） === */
    title = document.createElement('span');
    title.className = 'desay-topbar-title';
    title.setAttribute('style', [
      'display:inline-flex',
      'align-items:center',
      'color:#fff',
      'font-size:15px',
      'white-space:nowrap',
      'margin-left:18px',
      'vertical-align:middle'
    ].join(';'));

    var sys = document.createElement('span');
    sys.className = 'desay-tb-sys';
    sys.textContent = CFG.system;
    sys.setAttribute('style', 'color:#fff;font-size:15px;');

    var sep = document.createElement('span');
    sep.textContent = '|';
    sep.setAttribute('style', 'margin:0 22px;color:rgba(255,255,255,.65);font-weight:300;');

    var com = document.createElement('span');
    com.className = 'desay-tb-com';
    com.textContent = CFG.company;
    com.setAttribute('style', 'color:#ffe08a;font-size:15px;');

    title.appendChild(sys);
    title.appendChild(sep);
    title.appendChild(com);

    /* 定位插入点：优先原 logo 位置，其次原标题位置，最后 toolbar 最前。
       顺序为 [logo][徽章][标题]，依次 insertBefore 到同一 anchor 前。 */
    var anchor = null;
    if (logoEl && logoEl.parentNode === toolbar) anchor = logoEl;
    else if (titleEl && titleEl.parentNode === toolbar) anchor = titleEl;

    if (anchor) {
      toolbar.insertBefore(brandLogo, anchor);
      toolbar.insertBefore(badge, anchor);
      toolbar.insertBefore(title, anchor);
    } else {
      toolbar.insertBefore(title, toolbar.firstChild);
      toolbar.insertBefore(badge, toolbar.firstChild);
      toolbar.insertBefore(brandLogo, toolbar.firstChild);
    }

    /* === 右上角当前用户名 === */
    injectUsername(app, toolbar);
    return true;
  }

  /* 等组件渲染就绪后再注入 */
  function start(app, n) {
    if (!app) return;
    if (inject(app)) return;
    if (n > 60) return;              // 约 9 秒放弃
    setTimeout(function () { start(app, n + 1); }, 150);
  }

  window.WbDesayTopbar = { start: start };
})();
