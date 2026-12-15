/**
 * 首页工作台 (Home Workbench)
 * ------------------------------------------------------------------
 * 把所有一级菜单的 Icon 按左侧导航顺序排列，分页展示；点击 Icon 打开
 * 对应功能/展开对应目录。纯前端覆盖层实现，不改 XWL 布局结构，
 * 不影响原有 Tab 与三级悬浮导航。
 *
 * 数据源：app.moduleTree 的一级菜单数组（服务端注入，与左侧导航同源同序）
 * 挂载点：主内容区 moduleTab 的根元素内，绝对定位覆盖空白区
 */
(function () {
  'use strict';

  var PAGE_SIZE = 20;                 // 每页图标数
  var INIT_KEY = '__wbWorkbenchInit';
  var panelRef = null;                // 当前面板，供 cardchange 显隐

  function safe(fn) { try { fn(); } catch (e) {} }

  /**
   * 取一级菜单列表：优先用服务端注入的初始数组（顺序最准、无子项混入），
   * 兜底从已渲染的树节点读取。
   */
  function collectTopMenus(app) {
    var tree = app.moduleTree;
    if (!tree) return [];

    var raw = null;
    safe(function () { raw = tree.data; });
    if (raw && raw.length) return raw.slice(0);

    var out = [], seen = {};
    safe(function () {
      tree.cascade(function (item) {
        var d = item.data;
        if (!d || !d.text) return;
        var key = (d.path || '') + '||' + d.text;
        if (!seen[key]) { seen[key] = 1; out.push(d); }
      });
    });
    return out;
  }

  /** 点击图标：叶节点直接打开模块；目录节点展开左侧树并定位。 */
  function openMenu(app, data) {
    if (!data) return;
    safe(function () {
      if (app.treeItem) app.treeItem.visible = true;
      if (app.moduleTree) app.moduleTree.visible = true;
    });
    if (data._leaf) {
      safe(function () {
        if (typeof app.doOpenModule === 'function') app.doOpenModule(data);
        else if (typeof app.openModule === 'function') app.openModule(data);
      });
      return;
    }
    // 目录：展开左侧树到该节点
    safe(function () {
      var tree = app.moduleTree;
      if (tree && typeof tree.selectPath === 'function') {
        tree.selectPath(data.path || data.text, function (node) {
          if (node && node.expanded === false && typeof node.toggleExpand === 'function')
            node.toggleExpand();
        }, 'path');
      }
      if (tree && typeof tree.load === 'function' && data.path)
        tree.load({ params: { path: data.path } });
    });
  }

  /** 生成单个图标元素，复用框架字体图标 / 图片图标样式。 */
  function buildIcon(data) {
    var wrap = document.createElement('div');
    wrap.className = 'wb-wb-icon';
    if (data._img) {
      var img = document.createElement('div');
      img.className = 'w-img';
      img.style.backgroundImage = 'url(' + Wb.getImagePath(data._img) + ')';
      wrap.appendChild(img);
    } else {
      var i = document.createElement('div');
      i.className = 'w-icon icon-' + (data._icon || 'module');
      wrap.appendChild(i);
    }
    return wrap;
  }

  /** 构建工作台面板（标题 + 图标网格 + 分页栏）。 */
  function buildPanel(app, menus) {
    var panel = document.createElement('div');
    panel.className = 'wb-workbench';

    var head = document.createElement('div');
    head.className = 'wb-wb-head';
    var title = document.createElement('span');
    title.className = 'wb-wb-title';
    title.textContent = '工作台';
    var sub = document.createElement('span');
    sub.className = 'wb-wb-sub';
    sub.textContent = '全部功能 · 按导航顺序';
    head.appendChild(title);
    head.appendChild(sub);
    panel.appendChild(head);

    var grid = document.createElement('div');
    grid.className = 'wb-wb-grid';
    panel.appendChild(grid);

    var pager = document.createElement('div');
    pager.className = 'wb-wb-pager';
    panel.appendChild(pager);

    var page = 0;
    var pages = Math.max(1, Math.ceil(menus.length / PAGE_SIZE));

    function render() {
      grid.innerHTML = '';
      var start = page * PAGE_SIZE;
      var list = menus.slice(start, start + PAGE_SIZE);
      list.forEach(function (m) {
        var card = document.createElement('div');
        card.className = 'wb-wb-card';
        card.title = m.text;
        card.appendChild(buildIcon(m));
        var label = document.createElement('div');
        label.className = 'wb-wb-label';
        var text = m.text || '';
        label.textContent = text.length > 4 ? text.substring(0, 4) + '...' : text;
        card.appendChild(label);
        card.addEventListener('click', function () { openMenu(app, m); });
        grid.appendChild(card);
      });

      pager.innerHTML = '';
      if (pages <= 1) return;

      function pageBtn(text, disabled, fn, cls) {
        var b = document.createElement('button');
        b.type = 'button';
        b.className = 'wb-wb-page-btn' + (cls ? ' ' + cls : '');
        b.textContent = text;
        b.disabled = !!disabled;
        if (fn) b.addEventListener('click', fn);
        return b;
      }
      pager.appendChild(pageBtn('‹', page === 0, function () { if (page > 0) { page--; render(); } }));
      for (var i = 0; i < pages; i++) {
        (function (n) {
          pager.appendChild(pageBtn(String(n + 1), false, function () { page = n; render(); },
            n === page ? 'wb-wb-page-on' : ''));
        })(i);
      }
      pager.appendChild(pageBtn('›', page >= pages - 1, function () { if (page < pages - 1) { page++; render(); } }));
      var info = document.createElement('span');
      info.className = 'wb-wb-page-info';
      info.textContent = (page + 1) + ' / ' + pages + ' 页 · 共 ' + menus.length + ' 项';
      pager.appendChild(info);
    }

    render();
    return panel;
  }

  /** 挂载到主内容区。成功返回 true。 */
  function mount(app) {
    if (window[INIT_KEY]) return true;
    var tab = app.moduleTab;
    if (!tab) return false;

    // 主内容区根元素：moduleTab.el（Tab 组件根节点）
    var host = tab.el || tab.contentEl || (tab.view && tab.view.el);
    if (!host) return false;

    var menus = collectTopMenus(app);
    if (!menus.length) return false;   // 菜单未就绪，等下一轮

    safe(function () { host.classList.add('wb-workbench-host'); });
    var panel = buildPanel(app, menus);
    host.appendChild(panel);
    panelRef = panel;
    window[INIT_KEY] = true;

    // 打开功能模块时隐藏工作台；回到无卡片状态时重新显示
    safe(function () {
      if (typeof tab.on === 'function') {
        tab.on('cardchange', function (card) {
          if (!panelRef) return;
          if (card && card.moduleUrl) panelRef.classList.add('wb-wb-hidden');
          else panelRef.classList.remove('wb-wb-hidden');
        });
      }
    });
    return true;
  }

  function start(app) {
    if (window[INIT_KEY]) return;
    if (!app) return;
    Wb.whenReady(function () { return mount(app); }, null, 60, 150);
  }

  window.WbWorkbench = { start: start, mount: mount };
})();
